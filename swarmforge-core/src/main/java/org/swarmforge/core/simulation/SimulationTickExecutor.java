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

        // Pre-populate spatial index directly from contiguous SoA buffers (zero ArrayList allocation)
        var spatialIndex = sim.getSpatialIndex();
        spatialIndex.clear();
        for (Colony colony : sim.getColonies()) {
            var dod = colony.getDodBuffer();
            int n = dod.getCount();
            if (spatialIndex instanceof org.swarmforge.core.spatial.SpatialHashMap<EntityRef> shm) {
                for (int s = 0; s < n; s++) {
                    if (dod.alive[s] != 0) {
                        shm.insertBulk(new EntityRef(colony, dod.slotToEntityId[s]), dod.posX[s], dod.posY[s], dod.posZ[s]);
                    }
                }
            } else {
                for (int s = 0; s < n; s++) {
                    if (dod.alive[s] != 0) {
                        spatialIndex.insert(new EntityRef(colony, dod.slotToEntityId[s]), dod.posX[s], dod.posY[s], dod.posZ[s]);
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

        // Only allocate lookup maps when macro-foraging trips are actively in flight; still cure stored nectar when idle
        if (sim.getMacroForagingSystem().getActiveForagersCount() > 0) {
            Map<UUID, EntityRef> indMap = new HashMap<>();
            Map<UUID, Colony> colMap = new HashMap<>(sim.getColonies().size() * 2);
            for (Colony col : sim.getColonies()) {
                colMap.put(col.getId(), col);
                var dod = col.getDodBuffer();
                var meta = col.getMetadataBuffer();
                for (int s = 0, n = dod.getCount(); s < n; s++) {
                    if (dod.alive[s] != 0) {
                        indMap.put(meta.getUuid(s), new EntityRef(col, dod.slotToEntityId[s]));
                    }
                }
            }
            sim.getMacroForagingSystem().update(simulationStepSeconds, indMap, colMap);
        } else if (sim.getMacroForagingSystem().hasStoredNectar()) {
            sim.getMacroForagingSystem().update(simulationStepSeconds, null, null);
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
