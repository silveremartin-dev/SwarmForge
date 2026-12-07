/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.swarmforge.core.engine.CompactDodEntityBuffer;
import org.swarmforge.core.engine.DodCognitiveStateBuffer;
import org.swarmforge.core.engine.DodEntityMetadataBuffer;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Handles pure DOD entity spawning, death reaping with O(1) swap-with-last compaction,
 * and lifecycle listener notifications for {@link Colony}.
 */
public final class ColonyPopulationHelper {

    private ColonyPopulationHelper() {}

    /** Spawns a single entity directly into the colony's 3 contiguous SoA buffers and returns its {@link EntityRef}. */
    public static EntityRef spawnEntity(Colony colony, UUID explicitId, long explicitNumber,
                                        Caste caste, Job job, float x, float y, float z,
                                        List<ColonyListener> listeners) {
        CompactDodEntityBuffer dod = colony.getDodBuffer();
        DodCognitiveStateBuffer cog = colony.getCognitiveBuffer();
        DodEntityMetadataBuffer meta = colony.getMetadataBuffer();

        Job resolvedJob = (job != null) ? job : Job.IDLE;
        int entityId = dod.spawn(colony.getId(), caste, resolvedJob, x, y, z);
        int slot = dod.resolveSlot(entityId);
        cog.initSlot(slot, 0.0f, LifeStage.ADULT, 0.0f, 0.0f, colony.getNestX(), colony.getNestY(), colony.getNestZ());
        Random entityRng = new Random(colony.getRandom().nextLong());
        meta.initSlot(slot, colony.getId(), explicitId, explicitNumber, colony.getSpecies(), entityRng);
        colony.registerEntityUuid(meta.getUuid(slot), entityId);

        EntityRef ref = new EntityRef(colony, entityId);
        ref.applyBiologicalCasteStats();
        colony.incrementTotalBorn();
        for (ColonyListener l : listeners) {
            l.onBirth(colony, ref);
        }
        return ref;
    }

    /**
     * Reaps all dead slots directly from the colony's SoA buffers in O(1) per dead entity via
     * swap-with-last compaction (zero temporary lists or full-buffer rebuilds).
     */
    public static int removeDeadEntities(Colony colony, List<ColonyListener> listeners) {
        CompactDodEntityBuffer dod = colony.getDodBuffer();
        DodCognitiveStateBuffer cog = colony.getCognitiveBuffer();
        DodEntityMetadataBuffer meta = colony.getMetadataBuffer();
        var infections = colony.getInfectionRegistry();
        int removed = 0;

        for (int slot = dod.getCount() - 1; slot >= 0; slot--) {
            if (dod.alive[slot] == 0) {
                int entityId = dod.slotToEntityId[slot];
                UUID uuid = meta.getUuid(slot);
                EntityRef deadRef = new EntityRef(colony, entityId);
                for (ColonyListener l : listeners) {
                    l.onDeath(colony, deadRef);
                }
                if (infections != null) {
                    infections.remove(uuid);
                }
                colony.unregisterEntity(uuid, entityId);
                dod.removeSlotSwapWithLast(slot, cog, meta);
                removed++;
            }
        }
        if (removed > 0) {
            colony.addTotalDied(removed);
        }
        return removed;
    }

    /** Removes a single entity (e.g. cross-terrarium migration) in O(1) via swap-with-last compaction. */
    public static boolean removeEntity(Colony colony, EntityRef ref) {
        if (ref == null || ref.colony() != colony) return false;
        int slot = ref.slot();
        if (slot < 0) return false;
        UUID uuid = colony.getMetadataBuffer().getUuid(slot);
        colony.unregisterEntity(uuid, ref.entityId());
        colony.getDodBuffer().removeSlotSwapWithLast(slot, colony.getCognitiveBuffer(), colony.getMetadataBuffer());
        return true;
    }

    /** No-op in pure DOD mode: SoA buffers are always the single source of truth; compacts any dead slots. */
    public static void syncDodBuffer(Colony colony) {
        CompactDodEntityBuffer dod = colony.getDodBuffer();
        DodCognitiveStateBuffer cog = colony.getCognitiveBuffer();
        DodEntityMetadataBuffer meta = colony.getMetadataBuffer();
        if (dod == null) return;
        for (int s = dod.getCount() - 1; s >= 0; s--) {
            if (dod.alive[s] == 0) {
                int eid = dod.slotToEntityId[s];
                UUID uuid = meta.getUuid(s);
                colony.unregisterEntity(uuid, eid);
                dod.removeSlotSwapWithLast(s, cog, meta);
            }
        }
    }
}
