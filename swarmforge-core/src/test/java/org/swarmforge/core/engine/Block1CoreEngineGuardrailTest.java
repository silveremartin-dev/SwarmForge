/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.engine;

import org.junit.jupiter.api.Test;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.Job;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.domain.TerrariumCell;
import org.swarmforge.core.gpu.SparsePheromoneGrid;
import org.swarmforge.core.simulation.gpu.GpuComputeDispatcher;
import org.swarmforge.core.simulation.gpu.PheromoneVectorFallback;
import org.swarmforge.core.spatial.AStarPathfinder;
import org.swarmforge.core.spatial.SpatialHashMap;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guardrail tests locking Block 1 fixes (SIMD bounds, SoA dead-entity freeze, slot recycling,
 * A* heap/cache integrity, pheromone wall passability, and compute tier selection).
 */
public class Block1CoreEngineGuardrailTest {

    @Test
    public void testSimdEvaporationDecayNoOutOfBounds() {
        int[] lengths = {1, 7, 8, 9, 15, 16, 17, 64, 100};
        for (int len : lengths) {
            float[] arr = new float[len];
            for (int i = 0; i < len; i++) {
                arr[i] = 1.0f;
            }
            PheromoneVectorFallback.applyEvaporationAndDecaySimd(arr, 0.9f, 0.05f);
            for (int i = 0; i < len; i++) {
                assertEquals(0.85f, arr[i], 1e-5f, "Length " + len + " index " + i);
            }
        }
    }

    @Test
    public void testDeadEntitiesRemainFrozenInCompactDodBuffer() {
        CompactDodEntityBuffer buf = new CompactDodEntityBuffer(16);
        UUID col = UUID.randomUUID();
        int eid1 = buf.spawn(col, Caste.WORKER, Job.FORAGER, 10.0f, 10.0f, 5.0f);
        int slot1 = buf.resolveSlot(eid1);
        buf.velX[slot1] = 2.5f;
        buf.velY[slot1] = -1.5f;
        buf.velZ[slot1] = 0.5f;
        assertTrue(buf.despawn(eid1));

        for (int t = 0; t < 100; t++) {
            buf.step(0.1f, 64.0f, 64.0f, 32.0f);
        }
        assertEquals(10.0f, buf.posX[slot1], 1e-6f);
        assertEquals(10.0f, buf.posY[slot1], 1e-6f);
        assertEquals(5.0f, buf.posZ[slot1], 1e-6f);
    }

    @Test
    public void testJavaEcsEngineDespawnCompactsSlots() {
        JavaEcsEngine engine = new JavaEcsEngine();
        engine.initialize(32, 32, 16, new SparsePheromoneGrid(32, 32, 16));
        UUID col = UUID.randomUUID();
        for (int i = 0; i < 500; i++) {
            int id = engine.spawnAnt(col, Caste.WORKER, Job.FORAGER, 5f, 5f, 5f, null);
            assertTrue(engine.despawnEntity(id));
        }
        assertEquals(0, engine.getActiveEntityCount());
    }

    @Test
    public void testSpatialHashMapRecyclesSlotsWithoutLeak() {
        SpatialHashMap<String> map = new SpatialHashMap<>(2.0f);
        for (int i = 0; i < 20_000; i++) {
            String key = "ent_" + (i % 5);
            map.insert(key, (i % 10), (i % 7), 1.0f);
            if (i % 2 == 1) {
                map.remove(key);
            }
        }
        assertTrue(map.size() <= 5);
    }

    @Test
    public void testSparsePheromoneGridRespectsSolidWallAndLowConcDiffusion() {
        Terrarium terrarium = new Terrarium(16, 16, 16);
        // Build an impermeable rock wall at x = 8 across all y, z
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                terrarium.setCell(TerrariumCell.earth(8, y, z));
            }
        }
        SparsePheromoneGrid grid = new SparsePheromoneGrid(16, 16, 16);
        grid.setTerrarium(terrarium);
        grid.deposit(7, 8, 5, 0, 1.0f);
        // Deposit into rock wall must be rejected
        grid.deposit(8, 8, 5, 0, 1.0f);
        assertEquals(0.0f, grid.read(8, 8, 5, 0), 1e-6f);

        for (int t = 0; t < 15; t++) {
            grid.tick();
        }
        // Zero leakage across solid wall
        assertEquals(0.0f, grid.read(9, 8, 5, 0), 1e-6f);

        // Low concentration (0.05f) in windless air still diffuses to passable neighbors
        SparsePheromoneGrid openGrid = new SparsePheromoneGrid(16, 16, 16);
        openGrid.deposit(5, 5, 5, 1, 0.05f);
        openGrid.diffuse();
        assertTrue(openGrid.read(6, 5, 5, 1) > 0.0f,
                "Low-concentration pheromone should diffuse in zero wind");
    }

    @Test
    public void testGpuComputeDispatcherHonorsCpuScalarPreference() {
        GpuComputeDispatcher.ComputeTier prev = GpuComputeDispatcher.getPreferredTier();
        try {
            GpuComputeDispatcher.setPreferredTier(GpuComputeDispatcher.ComputeTier.CPU_SCALAR);
            float[] in = new float[4 * 4 * 4 * 8];
            float[] out = new float[4 * 4 * 4 * 8];
            GpuComputeDispatcher.ComputeTier used = GpuComputeDispatcher.dispatchPheromoneCompute(
                    4, 4, 4, 8, in, out, 0.1f, 0.01f);
            assertEquals(GpuComputeDispatcher.ComputeTier.CPU_SCALAR, used);
        } finally {
            GpuComputeDispatcher.setPreferredTier(prev);
        }
    }

    @Test
    public void testAStarPathfinderOptimalPathAndNoCacheCollision() {
        Terrarium terrarium = new Terrarium(16, 16, 8);
        AStarPathfinder pf = new AStarPathfinder(terrarium).setAllowDiagonals(false);
        List<int[]> p1 = pf.findPath(1, 1, 2, 5, 1, 2);
        List<int[]> p2 = pf.findPath(1, 3, 2, 5, 3, 2);
        assertFalse(p1.isEmpty());
        assertFalse(p2.isEmpty());
        assertEquals(1, p1.get(0)[1]);
        assertEquals(3, p2.get(0)[1]);
        assertEquals(5, p1.size());
    }
}
