/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.structure.physics;

import org.swarmforge.core.engine.SimulationSubsystem;

import java.io.Serializable;

/**
 * Physics-Based Passive Ventilation & Thermoregulation Engine.
 * Calculates airflow velocity via Stack / Chimney Effect:
 * v_draft = C_nest * sqrt(g * h_chimney * |T_nest - T_ambient| / T_ambient)
 * Regulates internal CO2 levels and nest internal temperature across the 13 Nest Typologies.
 */
public class PassiveVentilationEngine implements Serializable, SimulationSubsystem {
    private static final long serialVersionUID = 1L;

    public record NestAtmosphereState(
            float meanNestTemperatureC,
            float meanNestCo2Ppm,
            float totalAirflowDraftMPerSec,
            float co2PurgeRatePpmPerTick
    ) implements Serializable {}

    /**
     * Compute chimney stack effect airflow velocity (m/s) coupled with Darcy-Weisbach friction & minor head losses.
     * v_eff = v_raw / sqrt(1 + sum(xi) + lambda * L / D_h)
     */
    public float calculateStackEffectAirflow(NestVoxelGrid grid, float externalTempC, float externalWindSpeed) {
        NestType nestType = grid.getNestType();
        float draftMult = nestType.getChimneyDraftMultiplier();
        float heightChimney = grid.getHeight() * 0.1f; // height in meters (10cm per voxel)

        // Find average nest temperature
        float nestTempSum = 0.0f;
        int count = 0;
        for (int x = 0; x < grid.getWidth(); x++) {
            for (int y = 0; y < grid.getHeight(); y++) {
                for (int z = 0; z < grid.getDepth(); z++) {
                    NestVoxelGrid.VoxelCell cell = grid.getVoxel(x, y, z);
                    if (cell != null && cell.getMaterial() == VoxelMaterial.AIR) {
                        nestTempSum += cell.getTemperatureC();
                        count++;
                    }
                }
            }
        }
        float meanNestTemp = (count > 0) ? (nestTempSum / count) : externalTempC;

        float deltaT = Math.abs(meanNestTemp - externalTempC);
        float absExtK = Math.max(250.0f, externalTempC + 273.15f);

        // Thermal buoyancy stack velocity formula (ideal inviscid driving velocity)
        float buoyancyVelocity = (float) Math.sqrt(Math.max(0.0f, (9.81f * heightChimney * deltaT) / absExtK));

        // Wind Bernoulli suction draft
        float windDraft = externalWindSpeed * 0.15f;
        float rawDraftVelocity = draftMult * (buoyancyVelocity + windDraft);

        // Darcy-Weisbach & Minor Head Loss hydraulic resistance in porous gallery network
        float lambdaFriction = 0.055f; // Darcy friction factor for rough subterranean galleries
        float hydraulicDiameterDh = 0.08f; // Mean conduit hydraulic diameter (8 cm)
        float minorLossSumXi = 1.25f; // Cumulative minor loss coefficient for gallery bends and junctions
        float headLossDamping = (float) Math.sqrt(1.0f + minorLossSumXi + (lambdaFriction * heightChimney / hydraulicDiameterDh));

        return rawDraftVelocity / headLossDamping;
    }

    /**
     * Calculates Darcy-Weisbach head loss factor (Delta P / (0.5 * rho * v^2)).
     */
    public float calculateDarcyWeisbachLossFactor(float lengthM, float hydraulicDiameterM) {
        float lambda = 0.055f;
        float minorLoss = 1.25f;
        float dh = Math.max(0.01f, hydraulicDiameterM);
        return minorLoss + (lambda * Math.max(0.1f, lengthM) / dh);
    }

    /**
     * Ticks ventilation cycle across the voxel grid: purges CO2, adjusts internal temperature towards ambient equilibrium.
     */
    public NestAtmosphereState simulateVentilationStep(NestVoxelGrid grid, float externalTempC,
                                                      float externalCo2Ppm, float externalWindSpeed,
                                                      int antMetabolismCount) {

        float draftVelocity = calculateStackEffectAirflow(grid, externalTempC, externalWindSpeed);
        NestType nestType = grid.getNestType();

        // Knudsen Gas Diffusion in narrow galleries guarantees minimum passive molecular exchange (D_Knudsen = 0.005)
        float knudsenDiffusionFloor = 0.005f;
        float co2PurgeFraction = Math.min(0.40f, knudsenDiffusionFloor + 0.02f * draftVelocity * nestType.getBaselineCo2PurgeRate());
        float thermalEquilRate = Math.min(0.30f, 0.01f * draftVelocity / Math.max(0.1f, nestType.getThermalInsulation()));

        // Ant metabolic CO2 emission: ~0.5 ppm per ant per tick inside air voxels
        float metabolicCo2Addition = antMetabolismCount * 0.5f;

        // Count air voxels first for uniform metabolic distribution
        int totalAirVoxels = 0;
        for (int x = 0; x < grid.getWidth(); x++) {
            for (int y = 0; y < grid.getHeight(); y++) {
                for (int z = 0; z < grid.getDepth(); z++) {
                    NestVoxelGrid.VoxelCell cell = grid.getVoxel(x, y, z);
                    if (cell != null && cell.getMaterial() == VoxelMaterial.AIR) {
                        totalAirVoxels++;
                    }
                }
            }
        }
        int effectiveAirVoxels = Math.max(1, totalAirVoxels);
        float perVoxelCo2Addition = metabolicCo2Addition / effectiveAirVoxels;

        float totalTemp = 0.0f;
        float totalCo2 = 0.0f;
        int airVoxelCount = 0;

        for (int x = 0; x < grid.getWidth(); x++) {
            for (int y = 0; y < grid.getHeight(); y++) {
                for (int z = 0; z < grid.getDepth(); z++) {
                    NestVoxelGrid.VoxelCell cell = grid.getVoxel(x, y, z);
                    if (cell != null && cell.getMaterial() == VoxelMaterial.AIR) {
                        // CO2 Update: Purge + Ant Respiration
                        float currentCo2 = cell.getCo2Ppm();
                        float purgedCo2 = currentCo2 - co2PurgeFraction * (currentCo2 - externalCo2Ppm);
                        float nextCo2 = Math.max(350.0f, purgedCo2 + perVoxelCo2Addition);
                        cell.setCo2Ppm(nextCo2);

                        // Temperature Update towards ambient equilibrium
                        float currentTemp = cell.getTemperatureC();
                        float nextTemp = currentTemp + thermalEquilRate * (externalTempC - currentTemp);
                        cell.setTemperatureC(nextTemp);

                        totalTemp += nextTemp;
                        totalCo2 += nextCo2;
                        airVoxelCount++;
                    }
                }
            }
        }

        float meanTemp = (airVoxelCount > 0) ? (totalTemp / airVoxelCount) : externalTempC;
        float meanCo2 = (airVoxelCount > 0) ? (totalCo2 / airVoxelCount) : externalCo2Ppm;

        return new NestAtmosphereState(meanTemp, meanCo2, draftVelocity, co2PurgeFraction * 100.0f);
    }
}
