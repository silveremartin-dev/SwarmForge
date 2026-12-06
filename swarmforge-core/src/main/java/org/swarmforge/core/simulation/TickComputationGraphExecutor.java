/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Deterministic DAG &amp; Common Subexpression Elimination (CSE) Computation Graph Compiler and Executor.
 *
 * <p>Compiles shared intra-tick biophysical variables declared by multiple simulation subsystems into
 * a flat, topologically ordered, zero-allocation register array ({@code float[]}).
 *
 * <p>Compile-time optimizations performed by {@link #compile()} / {@link #compile(Set)}:
 * <ol>
 *   <li><b>Common Subexpression Elimination (CSE)</b>: identical canonical expression keys registered
 *       by distinct subsystems are coalesced onto a single physical register slot, guaranteeing each
 *       shared physical quantity is computed at most once per tick.</li>
 *   <li><b>Dead-Code Elimination (DCE)</b>: when a required output set is specified, unreferenced
 *       intermediate nodes are pruned prior to execution.</li>
 *   <li><b>Kahn Topological Scheduling &amp; Cycle Detection</b>: guarantees every dependency is
 *       evaluated before its dependents and rejects cyclic graphs deterministically.</li>
 * </ol>
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public final class TickComputationGraphExecutor {

    /**
     * Functional evaluator for a single graph node reading upstream registers in O(1).
     */
    @FunctionalInterface
    public interface NodeEvaluator {
        float evaluate(TickFrameCache frame, float[] registers, int[] depSlots);
    }

    private record NodeSpec(
            String name,
            String canonicalKey,
            List<String> dependencies,
            NodeEvaluator evaluator
    ) {}

    private final Map<String, NodeSpec> declaredNodes = new LinkedHashMap<>();
    private final Map<String, Integer> nameToSlot = new HashMap<>();

    private NodeEvaluator[] compiledEvaluators = new NodeEvaluator[0];
    private int[][] compiledDepSlots = new int[0][];
    private int[] executionOrder = new int[0];
    private float[] registers = new float[0];

    private boolean compiled = false;
    private long lastExecutedTick = Long.MIN_VALUE;
    private int eliminatedDuplicateCount = 0;
    private int prunedDeadNodeCount = 0;

    /**
     * Registers a leaf input variable (zero upstream graph dependencies).
     */
    public TickComputationGraphExecutor registerInput(String name, String canonicalKey, NodeEvaluator evaluator) {
        return registerDerived(name, canonicalKey, List.of(), evaluator);
    }

    /**
     * Registers a derived biophysical variable with explicit upstream dependencies and a canonical CSE key.
     */
    public TickComputationGraphExecutor registerDerived(String name, String canonicalKey,
                                                        List<String> dependencies, NodeEvaluator evaluator) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Variable name must not be blank");
        }
        if (evaluator == null) {
            throw new IllegalArgumentException("Evaluator must not be null for variable " + name);
        }
        String key = (canonicalKey == null || canonicalKey.isBlank()) ? name : canonicalKey;
        List<String> deps = (dependencies == null) ? List.of() : List.copyOf(dependencies);
        declaredNodes.put(name, new NodeSpec(name, key, deps, evaluator));
        compiled = false;
        return this;
    }

    /**
     * Compiles all declared nodes with CSE deduplication and topological scheduling.
     */
    public void compile() {
        compile(declaredNodes.keySet());
    }

    /**
     * Compiles the computation graph for the specified required output variables,
     * applying CSE deduplication, dead-code elimination, and Kahn topological sorting.
     *
     * @param requiredOutputs Set of variable names consumed by active subsystems.
     */
    public void compile(Set<String> requiredOutputs) {
        nameToSlot.clear();
        eliminatedDuplicateCount = 0;
        prunedDeadNodeCount = 0;
        lastExecutedTick = Long.MIN_VALUE;

        // 1. Dead-Code Elimination (backward reachability from requiredOutputs)
        Set<String> liveNames = new HashSet<>();
        Queue<String> dceQueue = new ArrayDeque<>();
        for (String out : requiredOutputs) {
            if (!declaredNodes.containsKey(out)) {
                throw new IllegalArgumentException("Unknown required output variable: " + out);
            }
            if (liveNames.add(out)) {
                dceQueue.add(out);
            }
        }
        while (!dceQueue.isEmpty()) {
            String cur = dceQueue.poll();
            NodeSpec spec = declaredNodes.get(cur);
            for (String dep : spec.dependencies()) {
                if (!declaredNodes.containsKey(dep)) {
                    throw new IllegalStateException("Variable '" + cur + "' depends on undeclared variable '" + dep + "'");
                }
                if (liveNames.add(dep)) {
                    dceQueue.add(dep);
                }
            }
        }
        prunedDeadNodeCount = declaredNodes.size() - liveNames.size();

        // 2. Common Subexpression Elimination (CSE) by canonicalKey
        Map<String, Integer> keyToSlot = new HashMap<>();
        List<NodeSpec> uniqueSpecs = new ArrayList<>();
        for (NodeSpec spec : declaredNodes.values()) {
            if (!liveNames.contains(spec.name())) {
                continue;
            }
            Integer existingSlot = keyToSlot.get(spec.canonicalKey());
            if (existingSlot != null) {
                nameToSlot.put(spec.name(), existingSlot);
                eliminatedDuplicateCount++;
            } else {
                int slot = uniqueSpecs.size();
                keyToSlot.put(spec.canonicalKey(), slot);
                nameToSlot.put(spec.name(), slot);
                uniqueSpecs.add(spec);
            }
        }

        int n = uniqueSpecs.size();
        compiledEvaluators = new NodeEvaluator[n];
        compiledDepSlots = new int[n][];
        registers = new float[n];

        // 3. Build DAG adjacency & in-degree counts over deduplicated slots
        List<List<Integer>> dependents = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            dependents.add(new ArrayList<>());
        }
        int[] inDegree = new int[n];

        for (int slot = 0; slot < n; slot++) {
            NodeSpec spec = uniqueSpecs.get(slot);
            compiledEvaluators[slot] = spec.evaluator();
            List<String> deps = spec.dependencies();
            compiledDepSlots[slot] = new int[deps.size()];
            Set<Integer> seenDepSlots = new HashSet<>();
            for (int d = 0; d < deps.size(); d++) {
                int depSlot = nameToSlot.get(deps.get(d));
                if (depSlot == slot) {
                    throw new IllegalStateException("Self-cycle detected in tick computation graph at variable: " + spec.name());
                }
                compiledDepSlots[slot][d] = depSlot;
                if (seenDepSlots.add(depSlot)) {
                    dependents.get(depSlot).add(slot);
                    inDegree[slot]++;
                }
            }
        }

        // 4. Kahn's Topological Sort + Cycle Detection
        Queue<Integer> ready = new ArrayDeque<>();
        for (int i = 0; i < n; i++) {
            if (inDegree[i] == 0) {
                ready.add(i);
            }
        }

        executionOrder = new int[n];
        int cursor = 0;
        while (!ready.isEmpty()) {
            int slot = ready.poll();
            executionOrder[cursor++] = slot;
            for (int next : dependents.get(slot)) {
                if (--inDegree[next] == 0) {
                    ready.add(next);
                }
            }
        }

        if (cursor != n) {
            throw new IllegalStateException("Cycle detected in tick computation graph (" + (n - cursor) + " cyclic nodes)");
        }

        compiled = true;
    }

    /**
     * Executes the compiled computation graph once for {@code currentTick} with zero heap allocations.
     * Subsequent calls for the same {@code currentTick} are O(1) no-ops.
     */
    public void executeTick(long currentTick, TickFrameCache frame) {
        if (!compiled) {
            compile();
        }
        if (this.lastExecutedTick == currentTick) {
            return;
        }
        this.lastExecutedTick = currentTick;

        final int[] order = this.executionOrder;
        final NodeEvaluator[] evals = this.compiledEvaluators;
        final int[][] depSlots = this.compiledDepSlots;
        final float[] regs = this.registers;

        for (int i = 0; i < order.length; i++) {
            int slot = order[i];
            regs[slot] = evals[slot].evaluate(frame, regs, depSlots[slot]);
        }
    }

    /**
     * Resolves a variable name to its compiled physical register slot for O(1) hot-loop reads.
     */
    public int resolveSlot(String name) {
        Integer slot = nameToSlot.get(name);
        return slot != null ? slot : -1;
    }

    /**
     * Reads the computed float value of a compiled register slot in O(1).
     */
    public float readSlot(int slot) {
        return (slot >= 0 && slot < registers.length) ? registers[slot] : 0.0f;
    }

    /**
     * Reads the computed float value of a named variable.
     */
    public float get(String name) {
        return readSlot(resolveSlot(name));
    }

    public int getRegisteredCount() { return declaredNodes.size(); }
    public int getUniqueCompiledCount() { return executionOrder.length; }
    public int getEliminatedDuplicateCount() { return eliminatedDuplicateCount; }
    public int getPrunedDeadNodeCount() { return prunedDeadNodeCount; }
    public boolean isCompiled() { return compiled; }
    public Map<String, Integer> getSlotMappingView() { return Collections.unmodifiableMap(nameToSlot); }
}
