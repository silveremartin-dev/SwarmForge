/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.ecology.ai;

import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.domain.Predator;
import org.swarmforge.core.domain.Predator.HuntingState;
import org.swarmforge.core.simulation.Simulation;

import java.util.List;

/**
 * Strategy for aerial hunters (Bird).
 * Circles above and swoops down to attack.
 */
public class SwoopStrategy implements HuntingStrategy {

    @Override
    public void update(Predator predator, Simulation simulation) {
        EntityRef target = predator.getCurrentTarget();

        if (target == null || !target.isAlive()) {
            target = findNearestSurfaceAnt(predator, simulation);
            predator.setCurrentTarget(target);
        }

        if (target == null) {
            predator.setState(HuntingState.STALKING);
            // Circle pattern
            float angle = (simulation.getTickCount() * 0.02f) % (float) (2 * Math.PI);
            // Assuming predator circles around its spawn point or current "territory"
            // center
            // For simplicity, circling current position (drift) or specific point
            // Let's circle around current X/Y as a center point, but we need to track that
            // center.
            // Simplified: circle around a slightly offset point to simulate hovering

            // Actually, better logic: Move in a circle pattern relative to time
            // We need to keep the predator moving.
            float surfZ = simulation.getTerrarium() != null ? simulation.getTerrarium().getSurfaceElevation(predator.getX(), predator.getY()) : 20.0f;
            float maxZ = simulation.getTerrarium() != null ? simulation.getTerrarium().getDepth() - 1 : surfZ + 10.0f;
            float cruiseAltitude = Math.min(maxZ, surfZ + 8.0f);
            float dtScale = Math.max(0.001f, simulation.getSimulationStepSeconds()) * 60.0f;
            predator.setPosition(
                    predator.getX() + (float) Math.cos(angle) * 0.5f * dtScale,
                    predator.getY() + (float) Math.sin(angle) * 0.5f * dtScale,
                    cruiseAltitude); // Stay high above surface
            return;
        }

        // Swoop down
        float dtSec = simulation.getSimulationStepSeconds();
        float dtScale = Math.max(0.001f, dtSec) * 60.0f;
        predator.setState(HuntingState.CHASING);
        predator.moveToward(target.getX(), target.getY(), 2.0f, dtSec);

        // Adjust Z to swoop
        float dx = target.getX() - predator.getX();
        float dy = target.getY() - predator.getY();
        float distH = (float) Math.sqrt(dx * dx + dy * dy);

        // As we get closer horizontally, drop height
        float targetZ = target.getZ();
        float currentZ = predator.getZ();
        float desiredZ = targetZ + (distH * 0.5f); // 45 degree slope roughly

        if (currentZ > desiredZ) {
            predator.setPosition(predator.getX(), predator.getY(), Math.max(targetZ, currentZ - 1.0f * dtScale));
        }

        if (predator.distanceTo(target) < 2.0f) {
            predator.setState(HuntingState.ATTACKING);
            boolean killed = predator.attack(target);
            if (killed) {
                predator.setCurrentTarget(null);
            }
        }
    }

    private EntityRef findNearestSurfaceAnt(Predator predator, Simulation simulation) {
        float searchRadius = 50.0f;
        List<EntityRef> nearby = simulation.getSpatialIndex().queryRadius(
                predator.getX(), predator.getY(), predator.getZ(), searchRadius);

        EntityRef nearest = null;
        float nearestDist = Float.MAX_VALUE;

        for (EntityRef ant : nearby) {
            float surfZ = simulation.getTerrarium() != null ? simulation.getTerrarium().getSurfaceElevation(ant.getX(), ant.getY()) : 0.0f;
            if (ant.getZ() >= surfZ - 0.5f) { // Visible surface ants
                float dist = predator.distanceTo(ant);
                if (dist < nearestDist) {
                    nearestDist = dist;
                    nearest = ant;
                }
            }
        }
        return nearest;
    }
}
