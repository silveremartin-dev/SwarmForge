/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.ecology;

import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.simulation.TunnelNetwork;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages water simulation including surface flow and tunnel flooding.
 * Uses a simplified cellular automata for surface water and graph flow for
 * tunnels.
 */
public class WaterGrid {

    private final Terrarium terrarium;
    private final int width;
    private final int height;
    private final float[] surfaceWater; // 1D array for 2D grid [x + y * width]

    // Tunnel water levels (0.0 to 1.0) and cached node positions for subterranean queries
    private final Map<UUID, Float> tunnelWaterLevels = new ConcurrentHashMap<>();
    private final Map<UUID, float[]> tunnelNodePositions = new ConcurrentHashMap<>();

    public WaterGrid(Terrarium terrarium) {
        this.terrarium = terrarium;
        this.width = (int) terrarium.getWidth(); // Assuming grid resolution matches 1 unit
        this.height = (int) terrarium.getHeight();
        this.surfaceWater = new float[width * height];
    }

    /**
     * Clear all water (surface and subterranean tunnels).
     */
    public void clear() {
        java.util.Arrays.fill(surfaceWater, 0f);
        tunnelWaterLevels.clear();
        tunnelNodePositions.clear();
    }

    /**
     * Add rain to the surface.
     * 
     * @param amount Amount of water to add uniformly.
     */
    public void addRain(float amount) {
        for (int i = 0; i < surfaceWater.length; i++) {
            surfaceWater[i] += amount;
        }
    }

    /**
     * Update water physics (flow and infiltration).
     */
    public void tick(Iterable<TunnelNetwork> tunnelNetworks) {
        tick(tunnelNetworks, 0.05f); // 20 FPS default tick duration (0.05s)
    }

    public void tick(Iterable<TunnelNetwork> tunnelNetworks, float deltaSeconds) {
        float effectiveDelta = Math.max(0.001f, Math.min(1.0f, deltaSeconds));

        // 1. Surface Flow (Simplified Diffusion)
        // In a real sim, we'd check terrain height, but for now just diffuse

        // 2. Infiltration to Tunnels
        if (tunnelNetworks != null) {
            for (TunnelNetwork tunnelNetwork : tunnelNetworks) {
                if (tunnelNetwork == null) continue;
                for (TunnelNetwork.TunnelNode node : tunnelNetwork.getNodes()) {
                    if (node.type() == TunnelNetwork.ChamberType.ENTRANCE) {
                        int gx = (int) node.x();
                        int gy = (int) node.y();

                        if (isValid(gx, gy)) {
                            int idx = gx + gy * width;
                            if (surfaceWater[idx] > 0.1f) {
                                // Water enters tunnel scaled by time
                                float inflow = Math.min(surfaceWater[idx], 10.0f * effectiveDelta);
                                surfaceWater[idx] -= inflow;
                                addTunnelWater(node.id(), inflow);
                            }
                        }
                    }
                }

                // 3. Tunnel Flow (Gravity down connected edges)
                processTunnelFlow(tunnelNetwork, effectiveDelta);
            }
        }

        // 4. Tunnel Evaporation (time-based rate per second = 0.10f)
        float tunnelEvapRate = 0.10f * effectiveDelta;
        tunnelWaterLevels.replaceAll((k, v) -> Math.max(0, v - tunnelEvapRate));

        // 5. Surface Evaporation & Soil Infiltration/Drainage (time-based rate per second = 0.04f)
        float surfaceDrainRate = 0.04f * effectiveDelta;
        for (int i = 0; i < surfaceWater.length; i++) {
            surfaceWater[i] = Math.max(0, surfaceWater[i] - surfaceDrainRate);
        }
    }

    private void processTunnelFlow(TunnelNetwork network, float deltaSeconds) {
        if (network == null) return;
        float flowFraction = Math.min(0.5f, 0.8f * deltaSeconds);
        for (TunnelNetwork.TunnelEdge edge : network.getEdges()) {
            TunnelNetwork.TunnelNode n1 = network.getNode(edge.fromNode());
            TunnelNetwork.TunnelNode n2 = network.getNode(edge.toNode());
            if (n1 == null || n2 == null) continue;
            tunnelNodePositions.computeIfAbsent(n1.id(), k -> new float[]{n1.x(), n1.y(), n1.z(), Math.max(1.5f, n1.radiusX() * 1.5f)});
            tunnelNodePositions.computeIfAbsent(n2.id(), k -> new float[]{n2.x(), n2.y(), n2.z(), Math.max(1.5f, n2.radiusX() * 1.5f)});

            TunnelNetwork.TunnelNode higher = (n1.z() >= n2.z()) ? n1 : n2;
            TunnelNetwork.TunnelNode lower = (n1.z() >= n2.z()) ? n2 : n1;
            float highLevel = tunnelWaterLevels.getOrDefault(higher.id(), 0.0f);
            if (highLevel > 0.01f && higher.z() > lower.z()) {
                float transfer = highLevel * flowFraction;
                tunnelWaterLevels.put(higher.id(), highLevel - transfer);
                addTunnelWater(lower.id(), transfer);
            }
        }
    }

    public void addTunnelWater(UUID nodeId, float amount) {
        tunnelWaterLevels.merge(nodeId, amount, (a, b) -> a + b);
    }

    public float getTunnelWaterLevel(UUID nodeId) {
        return tunnelWaterLevels.getOrDefault(nodeId, 0f);
    }

    public float getSurfaceWaterAt(int x, int y) {
        if (!isValid(x, y))
            return 0f;
        return surfaceWater[x + y * width];
    }

    public float getWaterAt(float x, float y, float z) {
        float surfaceZ = terrarium != null ? terrarium.getSurfaceElevation(x, y) : 16.0f;
        if (z >= surfaceZ) {
            return getSurfaceWaterAt((int) x, (int) y);
        }
        if (tunnelWaterLevels.isEmpty()) {
            return 0.0f;
        }
        float maxSubWater = 0.0f;
        for (Map.Entry<UUID, Float> entry : tunnelWaterLevels.entrySet()) {
            float lvl = entry.getValue();
            if (lvl <= maxSubWater) continue;
            float[] pos = tunnelNodePositions.get(entry.getKey());
            if (pos != null) {
                float dx = x - pos[0];
                float dy = y - pos[1];
                float dz = z - pos[2];
                float r = pos[3];
                if (dx * dx + dy * dy + dz * dz <= r * r) {
                    maxSubWater = lvl;
                }
            }
        }
        return maxSubWater;
    }

    private boolean isValid(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }
}
