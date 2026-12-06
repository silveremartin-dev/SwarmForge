/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.swarmforge.core.world.WeatherSystem;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive verification suite for {@link TickComputationGraphExecutor} and {@link TickFrameCache}.
 *
 * <p>Validates Common Subexpression Elimination (CSE), Kahn topological scheduling, cycle rejection,
 * Dead-Code Elimination (DCE), per-tick idempotence, and biophysical formula accuracy.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public class TickComputationGraphExecutorTest {

    @Test
    @DisplayName("CSE Deduplication: 3 subsystems sharing an expression evaluate exactly once per tick")
    void testCommonSubexpressionElimination() {
        TickComputationGraphExecutor graph = new TickComputationGraphExecutor();
        AtomicInteger tempEvals = new AtomicInteger(0);
        AtomicInteger q10Evals = new AtomicInteger(0);

        graph.registerInput("T", "input:T", (f, r, d) -> {
            tempEvals.incrementAndGet();
            return 30.0f;
        });

        // Three distinct subsystems declare the same Q10 expression under different variable names
        String canonicalQ10 = "expr:pow(2,(T-20)/10)";
        graph.registerDerived("metabolismQ10", canonicalQ10, List.of("T"), (f, r, d) -> {
            q10Evals.incrementAndGet();
            return (float) Math.pow(2.0, (r[d[0]] - 20.0) / 10.0);
        });
        graph.registerDerived("foragingQ10", canonicalQ10, List.of("T"), (f, r, d) -> {
            q10Evals.incrementAndGet();
            return (float) Math.pow(2.0, (r[d[0]] - 20.0) / 10.0);
        });
        graph.registerDerived("broodQ10", canonicalQ10, List.of("T"), (f, r, d) -> {
            q10Evals.incrementAndGet();
            return (float) Math.pow(2.0, (r[d[0]] - 20.0) / 10.0);
        });

        graph.compile();

        assertEquals(4, graph.getRegisteredCount());
        assertEquals(2, graph.getUniqueCompiledCount(), "Only T and 1 deduplicated Q10 slot should remain");
        assertEquals(2, graph.getEliminatedDuplicateCount(), "2 duplicate Q10 nodes must be eliminated by CSE");

        int s1 = graph.resolveSlot("metabolismQ10");
        int s2 = graph.resolveSlot("foragingQ10");
        int s3 = graph.resolveSlot("broodQ10");
        assertEquals(s1, s2, "Aliased variables must share the exact same physical register slot");
        assertEquals(s2, s3);

        TickFrameCache frame = new TickFrameCache();
        graph.executeTick(1L, frame);

        assertEquals(1, tempEvals.get(), "Input T must be evaluated once");
        assertEquals(1, q10Evals.get(), "Deduplicated Q10 must be evaluated ONCE across all 3 subsystems");
        assertEquals(2.0f, graph.get("metabolismQ10"), 1e-5f);
        assertEquals(2.0f, graph.get("foragingQ10"), 1e-5f);
        assertEquals(2.0f, graph.get("broodQ10"), 1e-5f);

        // Idempotence: second call on the same tick performs zero additional evaluations
        graph.executeTick(1L, frame);
        assertEquals(1, tempEvals.get(), "Same-tick re-execution must be a no-op");
        assertEquals(1, q10Evals.get(), "Same-tick re-execution must be a no-op");

        // Advancing to tick 2 evaluates each unique node once more
        graph.executeTick(2L, frame);
        assertEquals(2, tempEvals.get());
        assertEquals(2, q10Evals.get());
    }

    @Test
    @DisplayName("Topological Scheduling: Out-of-order registration evaluates strictly in dependency order")
    void testTopologicalOrdering() {
        TickComputationGraphExecutor graph = new TickComputationGraphExecutor();
        List<String> order = new ArrayList<>();

        // Register in reverse order: C depends on B, B depends on A
        graph.registerDerived("C", "expr:C", List.of("B"), (f, r, d) -> {
            order.add("C");
            return r[d[0]] * 3.0f;
        });
        graph.registerDerived("B", "expr:B", List.of("A"), (f, r, d) -> {
            order.add("B");
            return r[d[0]] + 5.0f;
        });
        graph.registerInput("A", "input:A", (f, r, d) -> {
            order.add("A");
            return 10.0f;
        });

        graph.compile();
        graph.executeTick(1L, new TickFrameCache());

        assertEquals(List.of("A", "B", "C"), order, "Kahn topological sort must execute A -> B -> C");
        assertEquals(10.0f, graph.get("A"), 1e-6f);
        assertEquals(15.0f, graph.get("B"), 1e-6f);
        assertEquals(45.0f, graph.get("C"), 1e-6f);
    }

    @Test
    @DisplayName("Cycle Detection: Cyclic dependencies throw IllegalStateException during compile")
    void testCycleDetection() {
        TickComputationGraphExecutor cyclic = new TickComputationGraphExecutor();
        cyclic.registerDerived("A", "kA", List.of("B"), (f, r, d) -> r[d[0]] + 1.0f);
        cyclic.registerDerived("B", "kB", List.of("A"), (f, r, d) -> r[d[0]] + 1.0f);
        assertThrows(IllegalStateException.class, cyclic::compile, "Mutual cycle must be rejected");

        TickComputationGraphExecutor selfCycle = new TickComputationGraphExecutor();
        selfCycle.registerDerived("X", "kX", List.of("X"), (f, r, d) -> r[d[0]]);
        assertThrows(IllegalStateException.class, selfCycle::compile, "Self-cycle must be rejected");
    }

    @Test
    @DisplayName("Dead-Code Elimination: Unreachable variables are pruned and never evaluated")
    void testDeadCodeElimination() {
        TickComputationGraphExecutor graph = new TickComputationGraphExecutor();
        AtomicInteger deadEvals = new AtomicInteger(0);

        graph.registerInput("liveIn", "in:live", (f, r, d) -> 4.0f);
        graph.registerDerived("liveOut", "out:live", List.of("liveIn"), (f, r, d) -> r[d[0]] * 2.0f);
        graph.registerInput("deadIn", "in:dead", (f, r, d) -> {
            deadEvals.incrementAndGet();
            return 99.0f;
        });
        graph.registerDerived("deadOut", "out:dead", List.of("deadIn"), (f, r, d) -> {
            deadEvals.incrementAndGet();
            return r[d[0]] + 1.0f;
        });

        graph.compile(Set.of("liveOut"));

        assertEquals(2, graph.getPrunedDeadNodeCount(), "2 unreachable nodes must be pruned by DCE");
        assertEquals(2, graph.getUniqueCompiledCount());

        graph.executeTick(1L, new TickFrameCache());
        assertEquals(0, deadEvals.get(), "Pruned dead nodes must never be evaluated");
        assertEquals(8.0f, graph.get("liveOut"), 1e-6f);
    }

    @Test
    @DisplayName("TickFrameCache: Biophysical DAG outputs (Q10, Tetens VPD, Volatility, Thermal Stress)")
    void testTickFrameCacheBiophysicalOutputs() {
        TickFrameCache cache = new TickFrameCache();
        WeatherSystem weather = new WeatherSystem(0.0, 0.0);
        weather.setTemperature(30.0f);
        weather.setWindSpeed(10.0f); // km/h

        cache.refreshForTick(1L, weather, null, null);

        assertEquals(1L, cache.getCachedTick());
        assertEquals(30.0f, cache.getAmbientTemperatureC(), 1e-4f);
        assertEquals(2.0f, cache.getQ10MetabolicFactor(), 1e-4f, "Q10 at 30°C must equal 2.0");
        assertTrue(cache.getVaporPressureDeficitKPa() > 0.0f, "Tetens VPD must be positive at 30°C");
        assertTrue(cache.getPheromoneVolatilityFactor() > 2.0f, "Volatility must combine Q10 and wind shear");
        assertEquals(5.0f / 15.0f, cache.getThermalStressIndex(), 1e-4f, "Thermal stress at 30°C vs 25°C optimum");

        // Same-tick refresh is cached
        weather.setTemperature(5.0f);
        cache.refreshForTick(1L, weather, null, null);
        assertEquals(30.0f, cache.getAmbientTemperatureC(), 1e-4f, "Same-tick refresh must return cached value");

        // Next tick picks up updated temperature (20°C -> Q10 = 1.0)
        weather.setTemperature(20.0f);
        cache.refreshForTick(2L, weather, null, null);
        assertEquals(1.0f, cache.getQ10MetabolicFactor(), 1e-4f, "Q10 at 20°C must equal 1.0");
    }

    @Test
    @DisplayName("SoA EntityCursor Census: Zero-allocation caste counts match heap Colony population 1:1")
    void testSoaEntityCursorCensusParity() {
        var species = org.swarmforge.core.species.SpeciesRegistry.getInstance().getSpecies("formica-rufa");
        var colony = new org.swarmforge.core.domain.Colony(species, 50.0f, 50.0f, 0.0f);
        colony.addIndividual(new org.swarmforge.core.domain.Individual(colony.getId(), org.swarmforge.core.domain.Individual.Caste.QUEEN, 50.0f, 50.0f, 0.0f));
        for (int i = 0; i < 5; i++) {
            colony.addIndividual(new org.swarmforge.core.domain.Individual(colony.getId(), org.swarmforge.core.domain.Individual.Caste.WORKER, 50.0f + i, 50.0f, 0.0f));
        }
        for (int i = 0; i < 2; i++) {
            colony.addIndividual(new org.swarmforge.core.domain.Individual(colony.getId(), org.swarmforge.core.domain.Individual.Caste.SOLDIER, 50.0f, 50.0f + i, 0.0f));
        }
        colony.syncDodBuffer();

        assertTrue(org.swarmforge.core.domain.ColonyCensusTracker.hasLivingQueenSoA(colony.getDodBuffer()));
        assertEquals(1, org.swarmforge.core.domain.ColonyCensusTracker.countByCasteSoA(colony.getDodBuffer(), org.swarmforge.core.domain.Individual.Caste.QUEEN));
        assertEquals(5, org.swarmforge.core.domain.ColonyCensusTracker.countByCasteSoA(colony.getDodBuffer(), org.swarmforge.core.domain.Individual.Caste.WORKER));
        assertEquals(2, org.swarmforge.core.domain.ColonyCensusTracker.countByCasteSoA(colony.getDodBuffer(), org.swarmforge.core.domain.Individual.Caste.SOLDIER));
        assertEquals(colony.getPopulation(), colony.getDodBuffer().getAliveCount());
    }
}
