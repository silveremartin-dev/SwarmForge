/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;

import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.event.SimulationEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

/**
 * Coordinates single-tick execution across spatial indexing, biological entity lifecycles,
 * physical engine stepping, and macro-foraging.
 */
public final class SimulationTickExecutor {

    private SimulationTickExecutor() {}

    static void executeTick(
            Simulation sim,
            long currentTick,
            float simulationStepSeconds,
            double accumulatedSimulationSeconds,
            Queue<SimulationEvent> eventQueue,
            SimulationEntityUpdater entityUpdater,
            SimulationTimeMachine timeMachine
    ) {
        // Compute shared environmental scalars once per tick (single-pass deduplication across all subsystems)
        TickFrameCache frame = sim.getTickFrameCache();
        frame.refreshForTick(currentTick, sim.getWeather(), sim.getSoilHydricCoupling(), sim.getDayNightCycle());

        // Pre-populate spatial index for individuals before brain decision processing
        var spatialIndex = sim.getSpatialIndex();
        spatialIndex.clear();
        for (Colony colony : sim.getColonies()) {
            List<EntityRef> inds = colony.getIndividuals();
            synchronized (inds) {
                for (int i = 0; i < inds.size(); i++) {
                    EntityRef ind = inds.get(i);
                    if (ind.isAlive()) {
                        if (spatialIndex instanceof org.swarmforge.core.spatial.SpatialHashMap<EntityRef> shm) {
                            shm.insertBulk(ind, ind.getX(), ind.getY(), ind.getZ());
                        } else {
                            spatialIndex.insert(ind, ind.getX(), ind.getY(), ind.getZ());
                        }
                    }
                }
            }
        }

        // Rebuild food index and process depleted sources
        entityUpdater.updateFoodSources(
                sim.getMutableFoodSources(),
                sim.getFoodIndex(),
                currentTick,
                accumulatedSimulationSeconds,
                eventQueue
        );

        if (currentTick % 60 == 0) {
            for (Colony colony : sim.getColonies()) {
                colony.getStatistics().record(
                        currentTick,
                        colony.getPopulation(),
                        colony.getFoodStored(),
                        colony.getWaterStored(),
                        colony.getTotalDied(),
                        colony.getTotalBorn()
                );
            }
        }

        // Reuse cached SimulationContext (zero per-tick allocation)
        SimulationContext context = sim.getSharedContext();
        Map<Colony, org.swarmforge.core.structure.ConstructionManager> cmMap = sim.getConstructionManagers();

        for (Colony colony : sim.getColonies()) {
            org.swarmforge.core.structure.ConstructionManager cm = cmMap != null ? cmMap.get(colony) : null;
            int entityCount = colony.getDodBuffer().getCount();
            for (int slot = 0; slot < entityCount; slot++) {
                EntityRef ref = colony.entityAtSlot(slot);
                if (ref != null) {
                    entityUpdater.updateIndividual(
                            ref, colony, cm, context, simulationStepSeconds, currentTick, eventQueue
                    );
                }
            }
            colony.removeDeadIndividuals();
            colony.tick(); // Update internal state (Fungus Gardens, Consumption)
            colony.tickPhysicalEngines(
                    frame.getAmbientTemperatureC(),
                    frame.getAmbientCo2Ppm(),
                    frame.getWindSpeedMs(),
                    frame.getSurfaceMoistureRatio(),
                    simulationStepSeconds,
                    sim.getRandom()
            );
        }

        // Only allocate lookup maps when macro-foraging trips are actively in flight
        if (sim.getMacroForagingSystem().getActiveForagersCount() > 0) {
            Map<UUID, EntityRef> indMap = new HashMap<>();
            Map<UUID, Colony> colMap = new HashMap<>(sim.getColonies().size() * 2);
            for (Colony col : sim.getColonies()) {
                colMap.put(col.getId(), col);
                List<EntityRef> inds = col.getIndividuals();
                synchronized (inds) {
                    for (int i = 0, n = inds.size(); i < n; i++) {
                        EntityRef ind = inds.get(i);
                        if (ind.isAlive()) {
                            indMap.put(ind.getId(), ind);
                        }
                    }
                }
            }
            sim.getMacroForagingSystem().update(simulationStepSeconds, indMap, colMap);
        }
        sim.getSymbiosisSystem().tick();

        while (eventQueue.size() > 1000) {
            eventQueue.poll();
        }

        // Auto periodic checkpoint creation every autoCheckpointInterval ticks (default 50,000) for live checkpoint manager
        if (currentTick > 0 && currentTick % timeMachine.getAutoCheckpointInterval() == 0) {
            timeMachine.createCheckpoint("Auto-Snapshot (Tick #" + currentTick + ")");
        }

        // Record history snapshot periodically
        timeMachine.getHistory().recordIfNeeded(sim);
    }
}
