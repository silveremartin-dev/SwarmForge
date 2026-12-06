/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.gpu;

import org.swarmforge.core.spatial.Morton3D;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles 3D anisotropic advection (wind-coupled) and isotropic molecular diffusion across the sparse pheromone grid.
 */
public final class SparsePheromoneDiffusionKernel {

    private SparsePheromoneDiffusionKernel() {}

    static void diffuse(SparsePheromoneGrid grid) {
        ConcurrentHashMap<Long, float[]> deltas = new ConcurrentHashMap<>();
        final float curWindVx = grid.getWindVx();
        final float curWindVy = grid.getWindVy();
        final float windSpeed = (float) Math.sqrt(curWindVx * curWindVx + curWindVy * curWindVy);

        grid.getGrid().entrySet().parallelStream().forEach(e -> {
            Long key = e.getKey();
            SparsePheromoneGrid.PheromoneEntry entry = e.getValue();
            int[] coords = Morton3D.decode(key);
            int x = coords[0], y = coords[1], z = coords[2];

            float surfaceZ = grid.getTerrarium() != null ? grid.getTerrarium().getSurfaceElevation(x, y) : 16.0f;

            // Precompute 6-neighbor passability once per active cell instead of repeating 8x per pheromone channel
            boolean pLeft  = grid.isPassable(x - 1, y, z, 0);
            boolean pRight = grid.isPassable(x + 1, y, z, 0);
            boolean pDown  = grid.isPassable(x, y - 1, z, 0);
            boolean pUp    = grid.isPassable(x, y + 1, z, 0);
            boolean pBelow = grid.isPassable(x, y, z - 1, 0);
            boolean pAbove = grid.isPassable(x, y, z + 1, 0);
            int passable = (pLeft ? 1 : 0) + (pRight ? 1 : 0) + (pDown ? 1 : 0)
                    + (pUp ? 1 : 0) + (pBelow ? 1 : 0) + (pAbove ? 1 : 0);
            if (passable == 0) {
                return;
            }

            for (int t = 0; t < SparsePheromoneGrid.PHEROMONE_TYPES; t++) {
                float conc = grid.computeDecayInternal(entry.getConcentration(t), entry.getLastUpdatedTick(t), t, x, y, z);
                if (conc < 0.001f)
                    continue;

                float spreadAmount = conc * grid.getDiffusionRates()[t];

                if (z >= surfaceZ && windSpeed > 0.01f) {
                    float advectionStrength = Math.min(0.6f, windSpeed * 0.08f);
                    float wLeft  = pLeft  ? Math.max(0.05f, 1.0f - curWindVx * advectionStrength) : 0f;
                    float wRight = pRight ? Math.max(0.05f, 1.0f + curWindVx * advectionStrength) : 0f;
                    float wDown  = pDown  ? Math.max(0.05f, 1.0f - curWindVy * advectionStrength) : 0f;
                    float wUp    = pUp    ? Math.max(0.05f, 1.0f + curWindVy * advectionStrength) : 0f;
                    float wBelow = pBelow ? 1.0f : 0f;
                    float wAbove = pAbove ? 1.0f : 0f;

                    float sumW = wLeft + wRight + wDown + wUp + wBelow + wAbove;
                    if (sumW > 0.0001f) {
                        if (wLeft > 0f)  accumulatePassable(deltas, x - 1, y, z, t, spreadAmount * (wLeft / sumW));
                        if (wRight > 0f) accumulatePassable(deltas, x + 1, y, z, t, spreadAmount * (wRight / sumW));
                        if (wDown > 0f)  accumulatePassable(deltas, x, y - 1, z, t, spreadAmount * (wDown / sumW));
                        if (wUp > 0f)    accumulatePassable(deltas, x, y + 1, z, t, spreadAmount * (wUp / sumW));
                        if (wBelow > 0f) accumulatePassable(deltas, x, y, z - 1, t, spreadAmount * (wBelow / sumW));
                        if (wAbove > 0f) accumulatePassable(deltas, x, y, z + 1, t, spreadAmount * (wAbove / sumW));
                        entry.update(t, Math.max(0.0f, conc - spreadAmount), grid.getCurrentTick());
                    }
                } else {
                    float amountPerNeighbor = spreadAmount / passable;
                    if (amountPerNeighbor >= 0.001f) {
                        if (pLeft)  accumulatePassable(deltas, x - 1, y, z, t, amountPerNeighbor);
                        if (pRight) accumulatePassable(deltas, x + 1, y, z, t, amountPerNeighbor);
                        if (pDown)  accumulatePassable(deltas, x, y - 1, z, t, amountPerNeighbor);
                        if (pUp)    accumulatePassable(deltas, x, y + 1, z, t, amountPerNeighbor);
                        if (pBelow) accumulatePassable(deltas, x, y, z - 1, t, amountPerNeighbor);
                        if (pAbove) accumulatePassable(deltas, x, y, z + 1, t, amountPerNeighbor);
                        entry.update(t, Math.max(0.0f, conc - spreadAmount), grid.getCurrentTick());
                    }
                }
            }
        });

        deltas.entrySet().parallelStream().forEach(e -> {
            long key = e.getKey();
            float[] amounts = e.getValue();
            int[] pos = Morton3D.decode(key);
            for (int t = 0; t < SparsePheromoneGrid.PHEROMONE_TYPES; t++) {
                if (amounts[t] > 0) {
                    grid.deposit(pos[0], pos[1], pos[2], t, amounts[t]);
                }
            }
        });
    }

    private static void accumulatePassable(ConcurrentHashMap<Long, float[]> deltas, int x, int y, int z, int type, float amount) {
        long key = Morton3D.encode(x, y, z);
        deltas.compute(key, (k, v) -> {
            if (v == null)
                v = new float[SparsePheromoneGrid.PHEROMONE_TYPES];
            v[type] += amount;
            return v;
        });
    }
}
