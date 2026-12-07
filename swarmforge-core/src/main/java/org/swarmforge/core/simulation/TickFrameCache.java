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

import java.util.List;

/**
 * Zero-allocation per-tick precomputed frame cache for shared environmental and biophysical scalars.
 *
 * <p>Backed by a compiled {@link TickComputationGraphExecutor} (DAG + CSE deduplication),
 * all shared environmental inputs and derived biophysical quantities (Q10 metabolic scaling,
 * Tetens saturation vapor pressure deficit, pheromone volatility, and thermal stress index)
 * are evaluated exactly once per simulation tick and read in O(1) by all downstream subsystems.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public final class TickFrameCache {

    public static final String VAR_AMBIENT_TEMP_C = "ambientTemperatureC";
    public static final String VAR_SURFACE_MOISTURE = "surfaceMoistureRatio";
    public static final String VAR_WIND_SPEED_MS = "windSpeedMs";
    public static final String VAR_SOLAR_LIGHT = "solarLightLevel";
    public static final String VAR_Q10_METABOLIC = "q10MetabolicFactor";
    public static final String VAR_VPD_KPA = "vaporPressureDeficitKPa";
    public static final String VAR_PHEROMONE_VOLATILITY = "pheromoneVolatilityFactor";
    public static final String VAR_THERMAL_STRESS = "thermalStressIndex";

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

    private TickComputationGraphExecutor graph;

    public TickFrameCache() {
    }

    private TickComputationGraphExecutor buildComputationGraph() {
        TickComputationGraphExecutor g = new TickComputationGraphExecutor();
        g.registerInput(VAR_AMBIENT_TEMP_C, "input:ambientTempC", (f, r, d) -> f.ambientTemperatureC);
        g.registerInput(VAR_SURFACE_MOISTURE, "input:surfaceMoisture", (f, r, d) -> f.surfaceMoistureRatio);
        g.registerInput(VAR_WIND_SPEED_MS, "input:windSpeedMs", (f, r, d) -> f.windSpeedMs);
        g.registerInput(VAR_SOLAR_LIGHT, "input:solarLight", (f, r, d) -> f.solarLightLevel);
        g.registerDerived(VAR_Q10_METABOLIC, "expr:pow(2,(T-20)/10)", List.of(VAR_AMBIENT_TEMP_C),
                (f, r, d) -> (float) Math.pow(2.0, (r[d[0]] - 20.0) / 10.0));
        g.registerDerived(VAR_VPD_KPA, "expr:tetens_vpd(T,RH)", List.of(VAR_AMBIENT_TEMP_C, VAR_SURFACE_MOISTURE),
                (f, r, d) -> {
                    float t = r[d[0]];
                    float rh = Math.max(0.0f, Math.min(1.0f, r[d[1]]));
                    float esKPa = (float) (0.61078 * Math.exp((17.27 * t) / (t + 237.3)));
                    return Math.max(0.0f, esKPa * (1.0f - rh));
                });
        g.registerDerived(VAR_PHEROMONE_VOLATILITY, "expr:pheromone_volatility(Q10,wind)",
                List.of(VAR_Q10_METABOLIC, VAR_WIND_SPEED_MS),
                (f, r, d) -> r[d[0]] * (1.0f + 0.15f * Math.max(0.0f, r[d[1]])));
        g.registerDerived(VAR_THERMAL_STRESS, "expr:abs(T-25)/15", List.of(VAR_AMBIENT_TEMP_C),
                (f, r, d) -> Math.abs(r[d[0]] - 25.0f) / 15.0f);
        g.compile();
        return g;
    }

    /**
     * Recomputes all shared per-tick inputs and executes the compiled DAG once if {@code currentTick} has advanced.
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

        // Direct zero-indirection computation of the 4 derived scalars
        float t = this.ambientTemperatureC;
        float rh = Math.max(0.0f, Math.min(1.0f, this.surfaceMoistureRatio));
        this.q10MetabolicFactor = (float) Math.pow(2.0, (t - 20.0) / 10.0);
        float esKPa = (float) (0.61078 * Math.exp((17.27 * t) / (t + 237.3)));
        this.vaporPressureDeficitKPa = Math.max(0.0f, esKPa * (1.0f - rh));
        this.pheromoneVolatilityFactor = this.q10MetabolicFactor * (1.0f + 0.15f * Math.max(0.0f, this.windSpeedMs));
        this.thermalStressIndex = Math.abs(t - 25.0f) / 15.0f;
    }

    private float q10MetabolicFactor = 1.0f;
    private float vaporPressureDeficitKPa = 1.87f;
    private float pheromoneVolatilityFactor = 1.15f;
    private float thermalStressIndex = 0.333f;

    public TickComputationGraphExecutor getComputationGraph() {
        if (graph == null) graph = buildComputationGraph();
        return graph;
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

    /** Precomputed Van't Hoff Q10 metabolic scaling factor (evaluated once per tick). */
    public float getQ10MetabolicFactor() { return q10MetabolicFactor; }

    /** Precomputed Tetens Vapor Pressure Deficit in kPa (evaluated once per tick). */
    public float getVaporPressureDeficitKPa() { return vaporPressureDeficitKPa; }

    /** Precomputed pheromone volatility multiplier combining Q10 thermal scaling and wind shear. */
    public float getPheromoneVolatilityFactor() { return pheromoneVolatilityFactor; }

    /** Precomputed thermal stress deviation index around 25 °C optimum. */
    public float getThermalStressIndex() { return thermalStressIndex; }
}
