/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;

import org.swarmforge.core.domain.TerrariumCell;
import org.swarmforge.core.world.DayNightCycle;
import org.swarmforge.core.world.SoilHydricCoupling;
import org.swarmforge.core.world.WeatherSystem;

/**
 * Zero-allocation per-tick precomputed frame cache for shared environmental and physical scalars.
 *
 * <p>Evaluated exactly once at the start of each simulation tick (single-pass deduplication)
 * and read by all downstream engines and subsystems (hydrology, water table, colony ventilation,
 * stability analysis, and pheromone climate coupling) without redundant recomputation.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public final class TickFrameCache {

    private long cachedTick = -1L;
    private float ambientTemperatureC = 20.0f;
    private float surfaceMoistureRatio = 0.2f;
    private float windSpeedMs = 1.0f;
    private float windSpeedKmh = 3.6f;
    private float rainfallMm = 0.0f;
    private float snowfallMm = 0.0f;
    private boolean raining = false;
    private float solarLightLevel = 0.8f;
    private float ambientCo2Ppm = TerrariumCell.DEFAULT_CO2;

    /**
     * Recomputes all shared per-tick scalars once if {@code currentTick} has advanced.
     *
     * @param currentTick Current simulation tick index.
     * @param weather Active weather system (nullable).
     * @param soilHydricCoupling Active soil hydrology model (nullable).
     * @param dayNightCycle Active solar cycle (nullable).
     */
    public void refreshForTick(long currentTick,
                               WeatherSystem weather,
                               SoilHydricCoupling soilHydricCoupling,
                               DayNightCycle dayNightCycle) {
        if (this.cachedTick == currentTick) {
            return;
        }
        this.cachedTick = currentTick;

        if (weather != null) {
            this.ambientTemperatureC = weather.getTemperature();
            this.windSpeedMs = weather.getWindSpeedMs();
            this.windSpeedKmh = weather.getWindSpeed();
            this.rainfallMm = weather.getRainfall();
            this.snowfallMm = weather.getSnowfall();
            this.raining = weather.isRaining();
        } else {
            this.ambientTemperatureC = 20.0f;
            this.windSpeedMs = 1.0f;
            this.windSpeedKmh = 3.6f;
            this.rainfallMm = 0.0f;
            this.snowfallMm = 0.0f;
            this.raining = false;
        }

        if (soilHydricCoupling != null) {
            this.surfaceMoistureRatio = soilHydricCoupling.getMoistureAtDepth(0) / 100.0f;
        } else if (weather != null) {
            this.surfaceMoistureRatio = weather.getSoilHumidityAtDepth(0) / 100.0f;
        } else {
            this.surfaceMoistureRatio = 0.2f;
        }

        this.solarLightLevel = (dayNightCycle != null) ? dayNightCycle.getLightLevel() : 0.8f;
        this.ambientCo2Ppm = TerrariumCell.DEFAULT_CO2;
    }

    public long getCachedTick() { return cachedTick; }
    public float getAmbientTemperatureC() { return ambientTemperatureC; }
    public float getSurfaceMoistureRatio() { return surfaceMoistureRatio; }
    public float getWindSpeedMs() { return windSpeedMs; }
    public float getWindSpeedKmh() { return windSpeedKmh; }
    public float getRainfallMm() { return rainfallMm; }
    public float getSnowfallMm() { return snowfallMm; }
    public boolean isRaining() { return raining; }
    public float getSolarLightLevel() { return solarLightLevel; }
    public float getAmbientCo2Ppm() { return ambientCo2Ppm; }
}
