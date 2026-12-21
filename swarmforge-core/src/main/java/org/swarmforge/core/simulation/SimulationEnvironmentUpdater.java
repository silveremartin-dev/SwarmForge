/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;

import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.gpu.SparsePheromoneGrid;
import org.swarmforge.core.spatial.AStarPathfinder;
import org.swarmforge.core.structure.ConstructionManager;
import org.swarmforge.core.world.SoilHydricCoupling;
import org.swarmforge.core.world.WaterTable;
import org.swarmforge.core.world.WeatherSystem;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Executes environmental physical simulation loops (atmospheric weather coupling, soil hydrology,
 * groundwater table, fluid mechanics, predator ecosystem dynamics, and pheromone diffusion).
 */
public class SimulationEnvironmentUpdater {

    private static final Logger LOG = LoggerFactory.getLogger(SimulationEnvironmentUpdater.class);

    private final Simulation simulation;

    public SimulationEnvironmentUpdater(Simulation simulation) {
        this.simulation = simulation;
    }

    public void updateEnvironment(long currentTick) {
        SparsePheromoneGrid pheromoneGrid = simulation.getPheromoneGrid();
        AStarPathfinder pathfinder = simulation.getPathfinder();
        Terrarium terrarium = simulation.getTerrarium();
        float simulationStepSeconds = simulation.getSimulationStepSeconds();
        float deltaHours = simulationStepSeconds / 3600.0f;

        // Advance world clocks (weather, diurnal cycle, seasons) before updating climate-dependent systems
        WeatherSystem weather = simulation.getWeather();
        if (weather != null) {
            weather.advanceTime(deltaHours);
        }
        if (simulation.getDayNightCycle() != null) {
            simulation.getDayNightCycle().tick();
        }
        if (simulation.getSeasonManager() != null) {
            simulation.getSeasonManager().tick();
        }

        // Tick active disasters BEFORE pheromone climate & evaporation so storm multipliers take effect
        if (simulation.getActiveDisasters() != null && !simulation.getActiveDisasters().isEmpty()) {
            simulation.getActiveDisasters().removeIf(disaster -> {
                disaster.tick(simulation, terrarium);
                return disaster.isFinished();
            });
        }

        if (simulation.getPheromoneClimateSystem() != null) {
            simulation.getPheromoneClimateSystem().tick();
        }
        if (pheromoneGrid != null) {
            pheromoneGrid.tick();
        }
        if (simulation.getNestMicroclimateSystem() != null) {
            simulation.getNestMicroclimateSystem().tick();
        }
        if (simulation.getSoilStructureSystem() != null) {
            simulation.getSoilStructureSystem().tick();
        }
        if (pathfinder != null) {
            pathfinder.tick();
        }

        Map<Colony, ConstructionManager> constructionManagers = simulation.getConstructionManagers();
        if (constructionManagers != null) {
            for (ConstructionManager cm : constructionManagers.values()) {
                cm.tick();
            }
        }

        if (simulation.getPredatorManager() != null) {
            simulation.getPredatorManager().tick(simulationStepSeconds);
        }

        if (simulation.getDiseaseManager() != null) {
            simulation.getDiseaseManager().tick(simulationStepSeconds);
        }

        TickFrameCache frame = simulation.getTickFrameCache();
        frame.refreshForTick(currentTick, weather, simulation.getSoilHydricCoupling(), simulation.getDayNightCycle());

        if (simulation.getVegetationSystem() != null && currentTick % 30 == 0) {
            simulation.getVegetationSystem().tick(frame.getAmbientTemperatureC(), frame.getSurfaceMoistureRatio());
        }

        if (currentTick % 10 == 0 && simulation.getWaterGrid() != null) {
            List<Colony> colonies = simulation.getColonies();
            List<TunnelNetwork> tunnels = new java.util.ArrayList<>(colonies.size());
            for (int i = 0, n = colonies.size(); i < n; i++) {
                tunnels.add(colonies.get(i).getTunnelNetwork());
            }

            if (frame.isRaining()) {
                float rainAmount = Math.max(0.1f, frame.getRainfallMm()) * 0.001f * simulationStepSeconds * 10.0f;
                simulation.getWaterGrid().addRain(rainAmount);
            }
            simulation.getWaterGrid().tick(tunnels, simulationStepSeconds * 10.0f);
        }

        SoilHydricCoupling soilHydricCoupling = simulation.getSoilHydricCoupling();
        if (soilHydricCoupling != null && weather != null) {
            soilHydricCoupling.tick(frame.getRainfallMm(), frame.getSnowfallMm(),
                    frame.getAmbientTemperatureC(), frame.getWindSpeedKmh(), deltaHours);
        }

        WaterTable waterTable = simulation.getWaterTable();
        if (waterTable != null && weather != null) {
            float evap = (frame.isRaining() ? 0.0f : 0.2f);
            if (simulation.getVegetationSystem() != null) {
                evap += simulation.getVegetationSystem().calculateRootEvapotranspiration(frame.getSolarLightLevel());
            }
            waterTable.tick(frame.getRainfallMm(), evap, deltaHours);
        }

        boolean pheromonesProcessed = false;
        var computeCluster = simulation.getComputeCluster();
        if (computeCluster != null && terrarium != null && terrarium.getWidth() * terrarium.getHeight() * terrarium.getDepth() <= 64 * 64 * 64) {
            try {
                float[] pheromoneData = terrarium.exportPheromones();
                pheromonesProcessed = computeCluster.dispatchPheromoneTask(
                        terrarium.getWidth(), terrarium.getHeight(), terrarium.getDepth(),
                        pheromoneData);
                if (pheromonesProcessed) {
                    terrarium.importPheromones(pheromoneData);
                }
            } catch (Exception ex) {
                LOG.warn("Remote compute cluster pheromone dispatch failed: {}", ex.getMessage());
            }
        }

        if (!pheromonesProcessed && currentTick % simulation.getDiffusionInterval() == 0 && pheromoneGrid != null) {
            pheromoneGrid.diffuse();
        }

        if (simulation.getTerritoryManager() != null) {
            simulation.getTerritoryManager().tick();
        }
    }

    public Colony createColonyWithCastes(String speciesType, int queens, int workers, int soldiers, int brood, float x, float y) {
        org.swarmforge.core.species.Species species = org.swarmforge.core.species.SpeciesRegistry.getInstance().getSpecies(speciesType);
        Terrarium terrarium = simulation.getTerrarium();
        float surfaceZ = terrarium != null ? terrarium.getSurfaceElevation(x, y) : 0f;
        Colony colony = new Colony(species, x, y, surfaceZ);
        if (terrarium != null) {
            colony.setTerrarium(terrarium);
            colony.setMapBounds(terrarium.getWidth(), terrarium.getHeight());
        }
        if (simulation.getRandom() != null) {
            colony.setRandom(new java.util.Random(simulation.getRandom().nextLong()));
        }
        // Build and carve the subterranean nest BEFORE spawning any individuals so chambers exist and are passable
        int targetPopulation = Math.max(1, queens + workers + soldiers + brood);
        if (colony.getTunnelNetwork() != null) {
            colony.getTunnelNetwork().rebuildForArchitecture(
                    x, y, surfaceZ,
                    species != null ? species.getNestType() : "BURROW_UNDERGROUND",
                    colony, targetPopulation);
        }
        if (queens > 0) colony.createQueens(queens);
        if (workers > 0) colony.createWorkers(workers);
        if (soldiers > 0) colony.createSoldiers(soldiers);
        if (brood > 0) colony.createBrood(brood);
        colony.bootstrapDefaultResources();
        simulation.addColony(colony);
        return colony;
    }

    public void seedInitialEnvironmentResources() {
        Terrarium terrarium = simulation.getTerrarium();
        if (terrarium == null) return;
        int width = terrarium.getWidth();
        int height = terrarium.getHeight();
        int totalPopulation = 0;
        for (Colony c : simulation.getColonies()) {
            totalPopulation += c.getPopulation();
        }
        int foodClusters = Math.max(8, totalPopulation / 20);

        var vegetationSystem = simulation.getVegetationSystem();
        if (vegetationSystem != null && vegetationSystem.getPlantCount() == 0) {
            vegetationSystem.populate(Math.max(30, width / 2), org.swarmforge.core.world.VegetationSystem.PlantType.GRASS);
            vegetationSystem.populate(Math.max(15, width / 4), org.swarmforge.core.world.VegetationSystem.PlantType.SHRUB);
            vegetationSystem.populate(Math.max(20, width / 3), org.swarmforge.core.world.VegetationSystem.PlantType.FLOWER);
            vegetationSystem.populate(Math.max(8, width / 8), org.swarmforge.core.world.VegetationSystem.PlantType.TREE);
        }

        if (simulation.getFoodSources().isEmpty()) {
            java.util.Random rng = (simulation.getRandom() != null) ? simulation.getRandom() : new java.util.Random(12345);
            org.swarmforge.core.domain.ResourceType[] types = {
                org.swarmforge.core.domain.ResourceType.SUGAR,
                org.swarmforge.core.domain.ResourceType.SEED,
                org.swarmforge.core.domain.ResourceType.NECTAR,
                org.swarmforge.core.domain.ResourceType.INSECT
            };
            for (int i = 0; i < foodClusters; i++) {
                float fx = 5.0f + rng.nextFloat() * Math.max(1.0f, width - 10.0f);
                float fy = 5.0f + rng.nextFloat() * Math.max(1.0f, height - 10.0f);
                float fz = terrarium.getSurfaceElevation(fx, fy);
                org.swarmforge.core.domain.ResourceType rType = types[i % types.length];
                float qty = 300.0f + rng.nextFloat() * 700.0f;
                simulation.addFoodSource(new org.swarmforge.core.domain.FoodSource(fx, fy, fz, qty, rType));
            }
        }

        var predatorManager = simulation.getPredatorManager();
        if (predatorManager != null && predatorManager.getPredatorCount() == 0) {
            float p1x = width * 0.35f, p1y = height * 0.35f;
            float p2x = width * 0.65f, p2y = height * 0.40f;
            float p3x = width * 0.50f, p3y = height * 0.70f;
            float p4x = width * 0.25f, p4y = height * 0.60f;
            predatorManager.spawnPredator(org.swarmforge.core.domain.PredatorType.CATERPILLAR, p1x, p1y, terrarium.getSurfaceElevation(p1x, p1y));
            predatorManager.spawnPredator(org.swarmforge.core.domain.PredatorType.BEETLE, p2x, p2y, terrarium.getSurfaceElevation(p2x, p2y));
            predatorManager.spawnPredator(org.swarmforge.core.domain.PredatorType.SPIDER, p3x, p3y, terrarium.getSurfaceElevation(p3x, p3y));
            predatorManager.spawnPredator(org.swarmforge.core.domain.PredatorType.LADYBUG_LARVA, p4x, p4y, terrarium.getSurfaceElevation(p4x, p4y));
        }
    }
}
