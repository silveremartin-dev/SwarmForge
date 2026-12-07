/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Handles individual registration, bulk operations, death reaping, and population queries for {@link Colony}.
 */
public final class ColonyPopulationHelper {

    private ColonyPopulationHelper() {}

    public static void addIndividual(Colony colony, List<Individual> individuals, Individual individual, List<ColonyListener> listeners) {
        if (individual == null) return;
        org.swarmforge.core.engine.CompactDodEntityBuffer dod = colony.getDodBuffer();
        if (individual.isDodBoundTo(dod) || individuals.contains(individual)) return;
        if (individual.getSpecies() == null && colony.getSpecies() != null) {
            individual.setSpecies(colony.getSpecies());
        }
        individual.setRandom(new Random(colony.getRandom().nextLong()));
        individuals.add(individual);
        org.swarmforge.core.engine.DodCognitiveStateBuffer cog = colony.getCognitiveBuffer();
        if (dod != null && individual.isAlive()) {
            int slot = dod.spawn(colony.getId(), individual.getCaste(), individual.getJob(),
                    individual.getX(), individual.getY(), individual.getZ());
            individual.bindDodSlot(dod, cog, slot);
        }
        colony.incrementTotalBorn();
        for (ColonyListener l : listeners) {
            l.onBirth(colony, individual);
        }
    }

    public static void addIndividualsBulk(Colony colony, List<Individual> individuals, Collection<Individual> batch) {
        if (batch == null || batch.isEmpty()) return;
        List<Individual> toAdd;
        if (individuals.isEmpty()) {
            toAdd = batch.stream().filter(Objects::nonNull).toList();
        } else {
            Set<Individual> existing = new HashSet<>(individuals);
            toAdd = batch.stream().filter(ind -> ind != null && !existing.contains(ind)).toList();
        }
        if (toAdd.isEmpty()) return;
        toAdd.forEach(ind -> {
            if (colony.getSpecies() != null && ind.getSpecies() == null) {
                ind.setSpecies(colony.getSpecies());
            }
            ind.setRandom(new Random(colony.getRandom().nextLong()));
        });
        individuals.addAll(toAdd);
        org.swarmforge.core.engine.CompactDodEntityBuffer dod = colony.getDodBuffer();
        org.swarmforge.core.engine.DodCognitiveStateBuffer cog = colony.getCognitiveBuffer();
        if (dod != null) {
            dod.ensureCapacity(dod.getCount() + toAdd.size());
            if (cog != null) cog.ensureCapacity(dod.getCount() + toAdd.size());
            java.util.UUID cid = colony.getId();
            for (int i = 0, n = toAdd.size(); i < n; i++) {
                Individual ind = toAdd.get(i);
                if (ind.isAlive()) {
                    int slot = dod.spawnUnchecked(cid, ind.getCaste(), ind.getJob(), ind.getX(), ind.getY(), ind.getZ());
                    ind.bindDodSlot(dod, cog, slot);
                }
            }
        }
        colony.addTotalBorn(toAdd.size());
    }

    public static int removeDeadIndividuals(Colony colony, List<Individual> individuals, List<ColonyListener> listeners) {
        List<Individual> dead = null;
        synchronized (individuals) {
            int writeIdx = 0;
            int n = individuals.size();
            for (int i = 0; i < n; i++) {
                Individual ind = individuals.get(i);
                if (ind.isAlive()) {
                    if (writeIdx != i) {
                        individuals.set(writeIdx, ind);
                    }
                    writeIdx++;
                } else {
                    if (dead == null) dead = new ArrayList<>();
                    dead.add(ind);
                }
            }
            if (writeIdx < n) {
                individuals.subList(writeIdx, n).clear();
            }
        }
        if (dead == null || dead.isEmpty()) return 0;

        colony.addTotalDied(dead.size());
        org.swarmforge.core.engine.CompactDodEntityBuffer dod = colony.getDodBuffer();
        org.swarmforge.core.engine.DodCognitiveStateBuffer cog = colony.getCognitiveBuffer();
        var infections = colony.getInfectionRegistry();
        for (Individual ind : dead) {
            if (dod != null && ind.isDodBoundTo(dod)) {
                int deadSlot = ind.getDodSlot();
                ind.unbindDodSlot();
                dod.removeSlotSwapWithLast(deadSlot, cog);
            }
            if (infections != null) {
                infections.remove(ind.getId());
            }
            for (ColonyListener l : listeners) {
                l.onDeath(colony, ind);
            }
        }
        return dead.size();
    }

    /**
     * Incrementally synchronizes living entities with {@link org.swarmforge.core.engine.CompactDodEntityBuffer}
     * in O(1) per dead/unbound entity via swap-with-last compaction (zero full-buffer rebuilds or temporary arrays).
     */
    public static void syncDodBuffer(java.util.UUID colonyId, List<Individual> individuals,
                                     org.swarmforge.core.engine.CompactDodEntityBuffer dodBuffer,
                                     org.swarmforge.core.engine.DodCognitiveStateBuffer cognitiveBuffer) {
        if (dodBuffer == null) return;
        synchronized (individuals) {
            int n = individuals.size();
            if (n == 0) {
                dodBuffer.clear();
                return;
            }
            // 1. O(1) swap-with-last compaction of any dead slots still present in the SoA buffer
            for (int s = dodBuffer.getCount() - 1; s >= 0; s--) {
                if (dodBuffer.alive[s] == 0) {
                    dodBuffer.removeSlotSwapWithLast(s, cognitiveBuffer);
                }
            }
            // 2. Bind any living individuals that are not yet attached to this SoA buffer
            dodBuffer.ensureCapacity(n);
            if (cognitiveBuffer != null) cognitiveBuffer.ensureCapacity(n);
            for (int i = 0; i < n; i++) {
                Individual ind = individuals.get(i);
                if (ind != null && ind.isAlive() && !ind.isDodBoundTo(dodBuffer)) {
                    int slot = dodBuffer.spawnUnchecked(colonyId, ind.getCaste(), ind.getJob(),
                            ind.getX(), ind.getY(), ind.getZ());
                    ind.bindDodSlot(dodBuffer, cognitiveBuffer, slot);
                }
            }
        }
    }
}
