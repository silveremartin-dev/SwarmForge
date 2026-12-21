/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.world;

/**
 * Underground water table simulation.
 * Water level rises during rain and can flood tunnels.
 *
 * @author Gemini AI Assistant
 */
public class WaterTable {

    private final int depth;
    private float baseLevel; // Default water level (as percentage of depth)
    private float currentLevel; // Current water level
    private float saturation; // Soil saturation 0-1
    private float drainageRate = 0.001f;
    private float absorptionRate = 0.01f;

    public WaterTable(int width, int depth) {
        this.depth = depth;
        this.baseLevel = depth * 0.3f; // Default 30% depth
        this.currentLevel = baseLevel;
        this.saturation = 0.3f;
    }

    /**
     * Process one simulation tick (default 1 hour equivalent for legacy callers).
     */
    public void tick(float rainfall, float evaporation) {
        tick(rainfall, evaporation, 1.0f);
    }

    /**
     * Process one simulation tick scaled by elapsed hours.
     */
    public void tick(float rainfall, float evaporation, float deltaHours) {
        float dt = Math.max(1e-5f, deltaHours);
        // Add rainfall (mm/h * h) to saturation
        saturation += rainfall * absorptionRate * dt;
        saturation -= evaporation * 0.001f * dt;
        saturation = Math.max(0, Math.min(1, saturation));

        // Water level rises with saturation
        float targetLevel = baseLevel + (saturation * depth * 0.5f);

        // Gradual change scaled by time
        float riseFactor = Math.min(1.0f, 0.01f * dt);
        float drainFactor = Math.min(1.0f, drainageRate * dt);
        if (currentLevel < targetLevel) {
            currentLevel += (targetLevel - currentLevel) * riseFactor;
        } else {
            currentLevel -= (currentLevel - targetLevel) * drainFactor;
        }

        currentLevel = Math.max(0, Math.min(depth * 0.9f, currentLevel));
    }

    /**
     * Check if a position is flooded.
     */
    public boolean isFlooded(int x, int y, int z) {
        // z is depth, lower z = deeper
        return z < currentLevel;
    }

    /**
     * Get water depth at a position.
     */
    public float getWaterDepth(int z) {
        if (z < currentLevel) {
            return currentLevel - z;
        }
        return 0;
    }

    /**
     * Get current water level as position.
     */
    public float getCurrentLevel() {
        return currentLevel;
    }

    /**
     * Get saturation level (0-1).
     */
    public float getSaturation() {
        return saturation;
    }

    /**
     * Set base water level.
     */
    public void setBaseLevel(float level) {
        this.baseLevel = level;
        this.currentLevel = level;
    }

    /**
     * Trigger flood event (e.g., from heavy rain).
     */
    public void triggerFlood(float intensity) {
        saturation = Math.min(1.0f, saturation + intensity);
    }

    /**
     * Drain water (e.g., during drought).
     */
    public void drain(float amount) {
        currentLevel = Math.max(0, currentLevel - amount);
        saturation = Math.max(0, saturation - amount * 0.1f);
    }
}
