/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation.disasters;

import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.simulation.Simulation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Random;

/**
 * Severe thunderstorm disaster.
 * Wind speed and heavy rain wash away surface pheromones and infiltrate top soil over duration.
 */
public class StormDisaster implements DisasterEvent {

    private static final Logger LOG = LoggerFactory.getLogger(StormDisaster.class);

    private final float intensity;
    private final int durationTicks;
    private int remainingTicks;

    public StormDisaster(float intensity, int durationTicks) {
        this.intensity = Math.min(1.0f, Math.max(0.1f, intensity));
        this.durationTicks = Math.max(10, durationTicks);
        this.remainingTicks = this.durationTicks;
    }

    public StormDisaster(float intensity) {
        this(intensity, (int) (60 + intensity * 180));
    }

    public StormDisaster() {
        this(0.5f);
    }

    @Override
    public float getIntensity() {
        return intensity;
    }

    @Override
    public int getDurationTicks() {
        return durationTicks;
    }

    @Override
    public int getRemainingTicks() {
        return remainingTicks;
    }

    @Override
    public boolean isFinished() {
        return remainingTicks <= 0;
    }

    @Override
    public String getName() {
        return "Severe Thunderstorm (Tempête Violente)";
    }

    @Override
    public String getSeverity() {
        if (intensity > 0.8f) return "CATASTROPHIC";
        if (intensity > 0.5f) return "MAJOR";
        return "MINOR";
    }

    @Override
    public void trigger(Simulation simulation, Terrarium terrarium) {
        LOG.warn("DISASTER TRIGGER: {} (Severity: {} | Duration: {} ticks)", getName(), getSeverity(), durationTicks);
        this.remainingTicks = durationTicks;
        tick(simulation, terrarium);
    }

    @Override
    public void tick(Simulation simulation, Terrarium terrarium) {
        if (remainingTicks <= 0) {
            if (simulation != null && simulation.getPheromoneGrid() != null) {
                simulation.getPheromoneGrid().setEvaporationMultiplier(1.0f);
            }
            return;
        }
        remainingTicks--;

        if (simulation != null) {
            var weather = simulation.getWeather();
            if (remainingTicks <= 0) {
                if (simulation.getPheromoneGrid() != null) {
                    simulation.getPheromoneGrid().setEvaporationMultiplier(1.0f);
                }
                if (weather != null) {
                    weather.setRainfall(0.0f);
                    weather.setWindSpeed(5.0f);
                }
                return;
            }
            if (weather != null) {
                weather.setRainfall(15.0f * intensity);
                weather.setWindSpeed(intensity * 90.0f);
            }

            // Washes away surface pheromones (accelerated pheromone decay over storm duration)
            if (simulation.getPheromoneGrid() != null) {
                simulation.getPheromoneGrid().setEvaporationMultiplier(1.0f + intensity * 3.0f);
            }
        }

        // Localized surface flash flooding
        if (terrarium != null) {
            Random rand = (simulation != null && simulation.getRandom() != null) ? simulation.getRandom() : new Random(1337L);
            int count = (int) (3 + intensity * 10);
            for (int i = 0; i < count; i++) {
                int x = rand.nextInt(terrarium.getWidth());
                int y = rand.nextInt(terrarium.getHeight());
                float surfaceElev = terrarium.getSurfaceElevation(x, y);
                int surfaceZ = (int) Math.floor(surfaceElev);
                int waterZ = surfaceZ + 1;
                if (waterZ >= 0 && waterZ < terrarium.getDepth()) {
                    terrarium.setCell(new org.swarmforge.core.domain.TerrariumCell(
                            x, y, waterZ,
                            org.swarmforge.core.domain.TerrariumCell.Material.WATER,
                            new float[org.swarmforge.core.domain.TerrariumCell.PHEROMONE_TYPES],
                            14f, 100f));
                }
            }
        }
    }
}
