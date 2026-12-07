/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

/**
 * Immutable multi-modal environmental sensory sample perceived by an insect at its current 3D position.
 *
 * @param temperatureCelsius         local ambient temperature (°C)
 * @param humidityRelative           relative humidity (%)
 * @param co2Ppm                     carbon dioxide concentration (ppm)
 * @param lightLux                   solar illuminance (lux)
 * @param geomagIntensityMicrotesla  local geomagnetic field intensity (µT)
 * @param vibrationDb                substrate vibration amplitude (dB)
 * @param electricFieldVoltsPerMeter atmospheric/floral electric field strength (V/m)
 * @param solarAzimuthRad            solar compass azimuth angle (rad)
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public record SensorySample(
        float temperatureCelsius,
        float humidityRelative,
        float co2Ppm,
        float lightLux,
        float geomagIntensityMicrotesla,
        float vibrationDb,
        float electricFieldVoltsPerMeter,
        float solarAzimuthRad
) {}
