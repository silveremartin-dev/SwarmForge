/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;

import org.swarmforge.core.domain.FoodSource;
import org.swarmforge.core.behavior.AgentView;
import org.swarmforge.core.domain.EntityRef;

/**
 * Concrete implementation of SimulationContext.
 * Provides safe, read-only access to simulation state for ant brains.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class SimulationContextImpl implements SimulationContext {

    private final Simulation simulation;

    public SimulationContextImpl(Simulation simulation) {
        this.simulation = simulation;
    }

    @Override
    public float getFoodPheromone(float x, float y, float z) {
        return simulation.getPheromoneGrid().read((int) x, (int) y, (int) z,
                org.swarmforge.core.domain.PheromoneType.FOOD_TRAIL.getIndex());
    }

    @Override
    public float getHomePheromone(float x, float y, float z) {
        return simulation.getPheromoneGrid().read((int) x, (int) y, (int) z,
                org.swarmforge.core.domain.PheromoneType.HOME_TRAIL.getIndex());
    }

    @Override
    public float getAlarmPheromone(float x, float y, float z) {
        return simulation.getPheromoneGrid().read((int) x, (int) y, (int) z,
                org.swarmforge.core.domain.PheromoneType.ALARM.getIndex());
    }

    @Override
    public float getFoodPheromoneGradientX(float x, float y, float z) {
        // Simple gradient approximation by sampling neighbors
        float left = getFoodPheromone(x - 1, y, z);
        float right = getFoodPheromone(x + 1, y, z);
        return right - left;
    }

    @Override
    public float getFoodPheromoneGradientY(float x, float y, float z) {
        float down = getFoodPheromone(x, y - 1, z);
        float up = getFoodPheromone(x, y + 1, z);
        return up - down;
    }

    @Override
    public boolean hasEnemyNearby(AgentView agent) {
        // Query spatial index for enemies within radius 5
        var neighbors = simulation.getSpatialIndex().queryRadius(agent.getX(), agent.getY(),
                agent.getZ(), 5.0f);
        org.swarmforge.core.domain.Colony agentColony = (agent instanceof EntityRef ref)
                ? ref.colony() : simulation.getColony(agent.getColonyId());
        for (EntityRef neighbor : neighbors) {
            if (isEnemy(agentColony, agent, neighbor)) {
                return true;
            }
        }
        // Also check nearby live predators
        if (simulation.getPredatorManager() != null) {
            for (org.swarmforge.core.domain.Predator predator : simulation.getPredatorManager().getPredators()) {
                if (predator != null && predator.isAlive()) {
                    float dx = predator.getX() - agent.getX();
                    float dy = predator.getY() - agent.getY();
                    float dz = predator.getZ() - agent.getZ();
                    if (dx * dx + dy * dy + dz * dz <= 25.0f) { // 5.0m radius
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public EntityRef getNearestEnemy(AgentView agent) {
        var neighbors = simulation.getSpatialIndex().queryRadius(agent.getX(), agent.getY(),
                agent.getZ(), 10.0f);
        EntityRef nearest = null;
        float minDistSq = Float.MAX_VALUE;
        org.swarmforge.core.domain.Colony agentColony = (agent instanceof EntityRef ref)
                ? ref.colony() : simulation.getColony(agent.getColonyId());

        for (EntityRef neighbor : neighbors) {
            if (isEnemy(agentColony, agent, neighbor)) {
                float dx = neighbor.getX() - agent.getX();
                float dy = neighbor.getY() - agent.getY();
                float dz = neighbor.getZ() - agent.getZ();
                float distSq = dx * dx + dy * dy + dz * dz;
                if (distSq < minDistSq) {
                    minDistSq = distSq;
                    nearest = neighbor;
                }
            }
        }
        return nearest;
    }

    @Override
    public Object getNearestPredator(AgentView agent) {
        if (simulation.getPredatorManager() == null) return null;
        org.swarmforge.core.domain.Predator nearest = null;
        float minDistSq = 100.0f; // 10.0m range max
        for (org.swarmforge.core.domain.Predator predator : simulation.getPredatorManager().getPredators()) {
            if (predator != null && predator.isAlive()) {
                float dx = predator.getX() - agent.getX();
                float dy = predator.getY() - agent.getY();
                float dz = predator.getZ() - agent.getZ();
                float distSq = dx * dx + dy * dy + dz * dz;
                if (distSq < minDistSq) {
                    minDistSq = distSq;
                    nearest = predator;
                }
            }
        }
        return nearest;
    }

    @Override
    public Object getNearestEnemyTarget(AgentView agent) {
        EntityRef ind = getNearestEnemy(agent);
        Object pred = getNearestPredator(agent);
        if (ind == null) return pred;
        if (pred == null) return ind;

        float dxInd = ind.getX() - agent.getX();
        float dyInd = ind.getY() - agent.getY();
        float dzInd = ind.getZ() - agent.getZ();
        float distSqInd = dxInd * dxInd + dyInd * dyInd + dzInd * dzInd;

        org.swarmforge.core.domain.Predator p = (org.swarmforge.core.domain.Predator) pred;
        float dxP = p.getX() - agent.getX();
        float dyP = p.getY() - agent.getY();
        float dzP = p.getZ() - agent.getZ();
        float distSqP = dxP * dxP + dyP * dyP + dzP * dzP;

        return distSqP < distSqInd ? p : ind;
    }

    private boolean isEnemy(org.swarmforge.core.domain.Colony agentColony, AgentView agent, EntityRef neighbor) {
        if (neighbor == null || !neighbor.isAlive()) return false;
        if (neighbor.getColonyId().equals(agent.getColonyId())) return false;
        if (agentColony != null) {
            return agentColony.getDiplomacyManager().isEnemy(neighbor.getColonyId());
        }
        return false;
    }

    @Override
    public boolean hasFoodNearby(AgentView agent) {
        var food = simulation.getFoodIndex().queryRadius(agent.getX(), agent.getY(), agent.getZ(), 5.0f);
        return !food.isEmpty();
    }

    @Override
    public float[] getNearestFoodPosition(AgentView agent) {
        var foods = simulation.getFoodIndex().queryRadius(agent.getX(), agent.getY(), agent.getZ(),
                10.0f);
        FoodSource nearest = null;
        float minDistSq = Float.MAX_VALUE;

        for (FoodSource f : foods) {
            float dx = f.getX() - agent.getX();
            float dy = f.getY() - agent.getY();
            float dz = f.getZ() - agent.getZ();
            float distSq = dx * dx + dy * dy + dz * dz;
            if (distSq < minDistSq) {
                minDistSq = distSq;
                nearest = f;
            }
        }

        if (nearest != null) {
            return new float[] { nearest.getX(), nearest.getY(), nearest.getZ() };
        }
        return null;
    }

    @Override
    public boolean hasFoodNearby(AgentView agent, java.util.Set<org.swarmforge.core.domain.ResourceType> types) {
        var foods = simulation.getFoodIndex().queryRadius(agent.getX(), agent.getY(), agent.getZ(),
                5.0f);
        for (int i = 0, n = foods.size(); i < n; i++) {
            if (types.contains(foods.get(i).getType())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public float[] getNearestFoodPosition(AgentView agent,
            java.util.Set<org.swarmforge.core.domain.ResourceType> types) {
        FoodSource nearest = getNearestFood(agent, types);
        if (nearest != null) {
            return new float[] { nearest.getX(), nearest.getY(), nearest.getZ() };
        }
        return null;
    }

    @Override
    public FoodSource getNearestFood(AgentView agent,
            java.util.Set<org.swarmforge.core.domain.ResourceType> types) {
        var foods = simulation.getFoodIndex().queryRadius(agent.getX(), agent.getY(), agent.getZ(),
                10.0f);
        FoodSource nearest = null;
        float minDistSq = Float.MAX_VALUE;

        for (FoodSource f : foods) {
            if (types.contains(f.getType())) {
                float dx = f.getX() - agent.getX();
                float dy = f.getY() - agent.getY();
                float dz = f.getZ() - agent.getZ();
                float distSq = dx * dx + dy * dy + dz * dz;
                if (distSq < minDistSq) {
                    minDistSq = distSq;
                    nearest = f;
                }
            }
        }
        return nearest;
    }

    @Override
    public long getCurrentTick() {
        return simulation.getTickCount();
    }

    @Override
    public float getTemperature() {
        return simulation.getWeather().getTemperature();
    }

    @Override
    public boolean isRaining() {
        return simulation.getWeather().getRainfall() > 0;
    }

    @Override
    public boolean isAdverseWeatherForFlight() {
        if (simulation.getWeather() != null) {
            return simulation.getWeather().getWindSpeedMs() > 6.94f
                    || simulation.getWeather().getRainfall() > 2.0f
                    || simulation.getWeather().getTemperature() < 10.0f;
        }
        return isRaining() || getTemperature() < 10.0f;
    }

    @Override
    public float getLightLevel() {
        // Day/night cycle calculated in real elapsed seconds (240s full cycle)
        double totalSeconds = simulation.getTickCount() * (double) simulation.getSimulationStepSeconds();
        double timeOfDaySec = totalSeconds % 240.0;
        if (timeOfDaySec > 60.0 && timeOfDaySec < 180.0)
            return 1.0f; // Day
        return 0.1f; // Night
    }

    private org.swarmforge.core.domain.TerrariumCell getClampedCell(float x, float y, float z) {
        org.swarmforge.core.domain.Terrarium t = simulation.getTerrarium();
        if (t == null) return null;
        int ix = Math.max(0, Math.min(t.getWidth() - 1, Math.round(x)));
        int iy = Math.max(0, Math.min(t.getHeight() - 1, Math.round(y)));
        int iz = Math.max(0, Math.min(t.getDepth() - 1, Math.round(z)));
        return t.getCell(ix, iy, iz);
    }

    @Override
    public float getWaterLevel(float x, float y, float z) {
        float dynamicWater = simulation.getWaterGrid().getWaterAt(x, y, z);
        if (dynamicWater > 0.1f) return dynamicWater;

        org.swarmforge.core.domain.Terrarium t = simulation.getTerrarium();
        if (t != null) {
            int ix = Math.max(0, Math.min(t.getWidth() - 1, Math.round(x)));
            int iy = Math.max(0, Math.min(t.getHeight() - 1, Math.round(y)));
            int iz = Math.max(0, Math.min(t.getDepth() - 1, Math.round(z)));
            if (t.getMaterial(ix, iy, iz) == org.swarmforge.core.domain.TerrariumCell.Material.WATER) {
                return 1.0f;
            }
        }
        return dynamicWater;
    }

    @Override
    public float getRelativeHumidity(float x, float y, float z) {
        float surfaceZ = simulation.getTerrarium() != null ? simulation.getTerrarium().getSurfaceElevation(x, y) : 16.0f;
        if (z < surfaceZ && simulation.getSoilHydricCoupling() != null) {
            int depthCells = Math.max(0, (int) (surfaceZ - z));
            return simulation.getSoilHydricCoupling().getMoistureAtDepth(depthCells);
        }
        return simulation.getWeather() != null ? simulation.getWeather().getHumidity() : (isRaining() ? 95.0f : 55.0f);
    }

    @Override
    public float getCo2Ppm(float x, float y, float z) {
        org.swarmforge.core.domain.TerrariumCell cell = getClampedCell(x, y, z);
        return cell != null ? cell.co2() : 400.0f;
    }

    @Override
    public float getGeomagneticHeading(float x, float y, float z) {
        if (simulation.getWeather() != null) {
            double lat = simulation.getWeather().getLatitude();
            return (float) Math.toDegrees(Math.atan(2.0 * Math.tan(Math.toRadians(lat))));
        }
        return 45.0f;
    }

    @Override
    public float getThermalGradientX(float x, float y, float z) {
        if (simulation.getTerrarium() != null) {
            int ix = Math.round(x);
            int iy = Math.round(y);
            int iz = Math.round(z);
            float tLeft = simulation.getTerrarium().inBounds(ix - 1, iy, iz) && simulation.getTerrarium().getCell(ix - 1, iy, iz) != null 
                    ? simulation.getTerrarium().getCell(ix - 1, iy, iz).temperature() : getTemperature();
            float tRight = simulation.getTerrarium().inBounds(ix + 1, iy, iz) && simulation.getTerrarium().getCell(ix + 1, iy, iz) != null 
                    ? simulation.getTerrarium().getCell(ix + 1, iy, iz).temperature() : getTemperature();
            return tRight - tLeft;
        }
        return 0.0f;
    }

    @Override
    public float getThermalGradientY(float x, float y, float z) {
        if (simulation.getTerrarium() != null) {
            int ix = Math.round(x);
            int iy = Math.round(y);
            int iz = Math.round(z);
            float tDown = simulation.getTerrarium().inBounds(ix, iy - 1, iz) && simulation.getTerrarium().getCell(ix, iy - 1, iz) != null 
                    ? simulation.getTerrarium().getCell(ix, iy - 1, iz).temperature() : getTemperature();
            float tUp = simulation.getTerrarium().inBounds(ix, iy + 1, iz) && simulation.getTerrarium().getCell(ix, iy + 1, iz) != null 
                    ? simulation.getTerrarium().getCell(ix, iy + 1, iz).temperature() : getTemperature();
            return tUp - tDown;
        }
        return 0.0f;
    }

    @Override
    public float[] getFlowVector(float x, float y, float z, int targetX, int targetY, int targetZ) {
        return simulation.getFlowVector(x, y, z, targetX, targetY, targetZ);
    }
}
