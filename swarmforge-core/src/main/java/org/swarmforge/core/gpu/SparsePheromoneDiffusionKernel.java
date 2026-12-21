/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.gpu;

import org.swarmforge.core.spatial.Morton3D;

import java.util.HashMap;
import java.util.Map;

/**
 * Handles 3D anisotropic advection (wind-coupled) and isotropic molecular diffusion across the
 * chunked flat SoA {@link SparsePheromoneGrid}.
 */
public final class SparsePheromoneDiffusionKernel {

    private SparsePheromoneDiffusionKernel() {}

    static void diffuse(SparsePheromoneGrid grid) {
        var chunks = grid.getChunks();
        if (chunks.isEmpty()) return;

        Map<Long, float[]> deltas = new HashMap<>(1024);
        final float curWindVx = grid.getWindVx();
        final float curWindVy = grid.getWindVy();
        final float windSpeed = (float) Math.sqrt(curWindVx * curWindVx + curWindVy * curWindVy);
        final long currentTick = grid.getCurrentTick();
        final float[] diffRates = grid.getDiffusionRates();

        long[] sortedChunkKeys = new long[chunks.size()];
        int kIdx = 0;
        for (Long key : chunks.keySet()) {
            if (kIdx < sortedChunkKeys.length) sortedChunkKeys[kIdx++] = key;
        }
        java.util.Arrays.sort(sortedChunkKeys, 0, kIdx);

        for (int ci = 0; ci < kIdx; ci++) {
            SparsePheromoneGrid.PheromoneChunk chunk = chunks.get(sortedChunkKeys[ci]);
            if (chunk == null || chunk.activeCount == 0) continue;
            for (int w = 0; w < chunk.activeBitmask.length; w++) {
                long bits = chunk.activeBitmask[w];
                while (bits != 0L) {
                    int bitIdx = Long.numberOfTrailingZeros(bits);
                    bits &= (bits - 1L);
                    int local = (w << 6) | bitIdx;
                    int x = chunk.baseX + (local & SparsePheromoneGrid.CHUNK_MASK);
                    int y = chunk.baseY + ((local >>> 4) & SparsePheromoneGrid.CHUNK_MASK);
                    int z = chunk.baseZ + (local >>> 8);

                    float surfaceZ = grid.getTerrarium() != null ? grid.getTerrarium().getSurfaceElevation(x, y) : 16.0f;
                    int base = local * SparsePheromoneGrid.PHEROMONE_TYPES;

                    for (int t = 0; t < SparsePheromoneGrid.PHEROMONE_TYPES; t++) {
                        float conc = grid.computeDecayInternal(
                                chunk.concentrations[base + t], chunk.lastUpdatedTick[base + t], t, x, y, z);
                        if (conc < 0.001f) continue;

                        boolean cLeft  = grid.isPassable(x - 1, y, z, t);
                        boolean cRight = grid.isPassable(x + 1, y, z, t);
                        boolean cDown  = grid.isPassable(x, y - 1, z, t);
                        boolean cUp    = grid.isPassable(x, y + 1, z, t);
                        boolean cBelow = grid.isPassable(x, y, z - 1, t);
                        boolean cAbove = grid.isPassable(x, y, z + 1, t);
                        int cPassable = (cLeft ? 1 : 0) + (cRight ? 1 : 0) + (cDown ? 1 : 0)
                                + (cUp ? 1 : 0) + (cBelow ? 1 : 0) + (cAbove ? 1 : 0);
                        if (cPassable == 0) continue;

                        float spreadAmount = conc * diffRates[t];
                        if (z >= surfaceZ && windSpeed > 0.01f) {
                            float advectionStrength = Math.min(0.6f, windSpeed * 0.08f);
                            float wLeft  = cLeft  ? Math.max(0.05f, 1.0f - curWindVx * advectionStrength) : 0f;
                            float wRight = cRight ? Math.max(0.05f, 1.0f + curWindVx * advectionStrength) : 0f;
                            float wDown  = cDown  ? Math.max(0.05f, 1.0f - curWindVy * advectionStrength) : 0f;
                            float wUp    = cUp    ? Math.max(0.05f, 1.0f + curWindVy * advectionStrength) : 0f;
                            float wBelow = cBelow ? 1.0f : 0f;
                            float wAbove = cAbove ? 1.0f : 0f;

                            float sumW = wLeft + wRight + wDown + wUp + wBelow + wAbove;
                            if (sumW > 0.0001f) {
                                float invSumW = spreadAmount / sumW;
                                if (wLeft > 0f)  accumulatePassable(deltas, x - 1, y, z, t, wLeft * invSumW);
                                if (wRight > 0f) accumulatePassable(deltas, x + 1, y, z, t, wRight * invSumW);
                                if (wDown > 0f)  accumulatePassable(deltas, x, y - 1, z, t, wDown * invSumW);
                                if (wUp > 0f)    accumulatePassable(deltas, x, y + 1, z, t, wUp * invSumW);
                                if (wBelow > 0f) accumulatePassable(deltas, x, y, z - 1, t, wBelow * invSumW);
                                if (wAbove > 0f) accumulatePassable(deltas, x, y, z + 1, t, wAbove * invSumW);
                                chunk.concentrations[base + t] = Math.max(0.0f, conc - spreadAmount);
                                chunk.lastUpdatedTick[base + t] = currentTick;
                            }
                        } else {
                            float amountPerNeighbor = spreadAmount / cPassable;
                            if (amountPerNeighbor >= 1e-5f) {
                                if (cLeft)  accumulatePassable(deltas, x - 1, y, z, t, amountPerNeighbor);
                                if (cRight) accumulatePassable(deltas, x + 1, y, z, t, amountPerNeighbor);
                                if (cDown)  accumulatePassable(deltas, x, y - 1, z, t, amountPerNeighbor);
                                if (cUp)    accumulatePassable(deltas, x, y + 1, z, t, amountPerNeighbor);
                                if (cBelow) accumulatePassable(deltas, x, y, z - 1, t, amountPerNeighbor);
                                if (cAbove) accumulatePassable(deltas, x, y, z + 1, t, amountPerNeighbor);
                                chunk.concentrations[base + t] = Math.max(0.0f, conc - spreadAmount);
                                chunk.lastUpdatedTick[base + t] = currentTick;
                            }
                        }
                    }
                }
            }
        }

        // Apply accumulated deltas directly into flat chunk SoA arrays (deterministic sequential write)
        for (var e : deltas.entrySet()) {
            long key = e.getKey();
            float[] amounts = e.getValue();
            int x = Morton3D.decodeX(key);
            int y = Morton3D.decodeY(key);
            int z = Morton3D.decodeZ(key);
            SparsePheromoneGrid.PheromoneChunk chunk = grid.getOrCreateChunk(x, y, z);
            int local = SparsePheromoneGrid.localIdx(x, y, z);
            int base = local * SparsePheromoneGrid.PHEROMONE_TYPES;
            boolean updated = false;
            for (int t = 0; t < SparsePheromoneGrid.PHEROMONE_TYPES; t++) {
                if (amounts[t] > 0f && grid.isPassable(x, y, z, t)) {
                    float decayed = grid.computeDecayInternal(
                            chunk.concentrations[base + t], chunk.lastUpdatedTick[base + t], t, x, y, z);
                    chunk.concentrations[base + t] = Math.min(1.0f, decayed + amounts[t]);
                    chunk.lastUpdatedTick[base + t] = currentTick;
                    updated = true;
                }
            }
            if (updated) {
                chunk.markActive(local);
            }
        }
    }

    private static void accumulatePassable(Map<Long, float[]> deltas, int x, int y, int z, int type, float amount) {
        long key = Morton3D.encode(x, y, z);
        float[] v = deltas.get(key);
        if (v == null) {
            v = new float[SparsePheromoneGrid.PHEROMONE_TYPES];
            deltas.put(key, v);
        }
        v[type] += amount;
    }
}
