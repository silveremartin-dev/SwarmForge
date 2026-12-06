/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation.gpu;

import java.util.stream.IntStream;

/**
 * Multi-threaded CPU fallback for 3D Pheromone grid diffusion and evaporation.
 * Guarantees high-performance tick calculation when GPU / TornadoVM / OpenCL hardware is unavailable.
 */
public class PheromoneCpuFallback {

    /**
     * Process 3D pheromone grid diffusion and evaporation using parallel CPU streams.
     *
     * @param width           Grid width (X)
     * @param height          Grid height (Y)
     * @param depth           Grid depth (Z)
     * @param pheromoneTypes  Number of interleaved pheromone channels per cell
     * @param pheromones      Input matrix
     * @param newPheromones   Output matrix (result)
     * @param diffusionRate   Diffusion coefficient
     * @param evaporationRate Evaporation decay per tick
     */
    public static void process(int width, int height, int depth, int pheromoneTypes,
                               float[] pheromones, float[] newPheromones,
                               float diffusionRate, float evaporationRate) {
        int totalCells = width * height * depth;
        int layerCells = width * height;
        int strideY = width * pheromoneTypes;
        int strideZ = layerCells * pheromoneTypes;
        float retainFactor = 1.0f - diffusionRate;

        IntStream.range(0, totalCells).parallel().forEach(cellIdx -> {
            int x = cellIdx % width;
            int y = (cellIdx / width) % height;
            int z = cellIdx / layerCells;
            int base = cellIdx * pheromoneTypes;

            boolean hasXm = x > 0;
            boolean hasXp = x < width - 1;
            boolean hasYm = y > 0;
            boolean hasYp = y < height - 1;
            boolean hasZm = z > 0;
            boolean hasZp = z < depth - 1;
            int count = (hasXm ? 1 : 0) + (hasXp ? 1 : 0)
                    + (hasYm ? 1 : 0) + (hasYp ? 1 : 0)
                    + (hasZm ? 1 : 0) + (hasZp ? 1 : 0);
            float invCount = count > 0 ? (1.0f / count) : 0.0f;

            for (int t = 0; t < pheromoneTypes; t++) {
                int idx = base + t;
                float sum = 0.0f;
                if (hasXm) sum += pheromones[idx - pheromoneTypes];
                if (hasXp) sum += pheromones[idx + pheromoneTypes];
                if (hasYm) sum += pheromones[idx - strideY];
                if (hasYp) sum += pheromones[idx + strideY];
                if (hasZm) sum += pheromones[idx - strideZ];
                if (hasZp) sum += pheromones[idx + strideZ];

                float diffused = retainFactor * pheromones[idx] + diffusionRate * (sum * invCount);
                newPheromones[idx] = Math.max(0.0f, diffused - evaporationRate);
            }
        });
    }
}
