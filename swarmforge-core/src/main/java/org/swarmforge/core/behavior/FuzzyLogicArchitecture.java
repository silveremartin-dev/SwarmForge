/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.behavior;


import org.swarmforge.core.simulation.SimulationContext;

import java.util.Arrays;

/**
 * Fuzzy Logic implementation for ant behavior.
 * Uses fuzzy membership functions and rules for smooth decision blending.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class FuzzyLogicArchitecture implements ReasoningArchitecture {

    private static final Action.ActionType[] ACTION_TYPES = Action.ActionType.values();

    // Primitive fuzzy input scalars (zero HashMap / Float boxing per tick)
    private float energyLow;
    private float energyHigh;
    private float hungry;
    private float fed;
    private float foodTrailNone;
    private float foodTrailWeak;
    private float foodTrailStrong;
    private float dangerHigh;
    private float homeClose;
    private float homeFar;
    private float isSoldier;
    private float isWorker;

    // Primitive fuzzy output weights indexed by ActionType.ordinal()
    private final float[] actionWeights = new float[ACTION_TYPES.length];

    @Override
    public ArchitectureType getType() {
        return ArchitectureType.FUZZY_LOGIC;
    }

    @Override
    public String getName() {
        return "Fuzzy Logic Controller";
    }

    @Override
    public void initialize(AgentView agent) {
        Arrays.fill(actionWeights, 0.0f);
    }

    @Override
    public Action decide(AgentView agent, SimulationContext context) {
        fuzzifyInputs(agent, context);
        applyRules();
        return defuzzify(agent, context);
    }

    private void fuzzifyInputs(AgentView agent, SimulationContext context) {
        float energy = agent.getEnergyLevel();
        energyLow = trapezoid(energy, 0, 0, 0.2f, 0.4f);
        energyHigh = trapezoid(energy, 0.6f, 0.8f, 1.0f, 1.0f);

        float carrying = agent.isCarryingFood() ? 1.0f : 0.0f;
        float hunger = Math.max(0.0f, Math.min(1.0f, agent.getHunger() / 100.0f));
        hungry = Math.max(hunger, 1.0f - carrying);
        fed = carrying;

        if (context != null) {
            float foodPhero = context.getFoodPheromone(agent.getX(), agent.getY(), agent.getZ());
            foodTrailNone = trapezoid(foodPhero, 0, 0, 0.1f, 0.2f);
            foodTrailWeak = trapezoid(foodPhero, 0.1f, 0.2f, 0.4f, 0.5f);
            foodTrailStrong = trapezoid(foodPhero, 0.4f, 0.6f, 1.0f, 1.0f);
            dangerHigh = context.hasEnemyNearby(agent) ? 1.0f : 0.0f;
        } else {
            foodTrailNone = 0.0f;
            foodTrailWeak = 0.0f;
            foodTrailStrong = 0.0f;
            dangerHigh = 0.0f;
        }

        float dx = agent.getHomeX() - agent.getX();
        float dy = agent.getHomeY() - agent.getY();
        float dz = agent.getHomeZ() - agent.getZ();
        float distHome = agent.isAtNest() ? 0.0f : (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        homeClose = trapezoid(distHome, 0, 0, 2.5f, 3.5f);
        homeFar = trapezoid(distHome, 3.0f, 10.0f, 100, 100);

        isSoldier = agent.isSoldier() ? 1.0f : 0.0f;
        isWorker = 1.0f - isSoldier;
    }

    private void applyRules() {
        Arrays.fill(actionWeights, 0.0f);

        addWeight(Action.ActionType.FORAGE, and(hungry, foodTrailStrong) * 0.9f);
        addWeight(Action.ActionType.RETURN_HOME, and(fed, homeFar) * 0.8f);
        addWeight(Action.ActionType.DEPOSIT_FOOD, and(fed, homeClose) * 0.95f);
        addWeight(Action.ActionType.REST, energyLow * 0.95f);
        addWeight(Action.ActionType.FLEE, and(dangerHigh, isWorker) * 0.9f);
        addWeight(Action.ActionType.ATTACK, and(dangerHigh, isSoldier) * 1.0f);
        addWeight(Action.ActionType.EXPLORE, and(foodTrailNone, and(energyHigh, isWorker)) * 0.5f);
        addWeight(Action.ActionType.FOLLOW_TRAIL, foodTrailWeak * 0.6f);
        addWeight(Action.ActionType.EXPLORE, 0.1f);
    }

    private Action defuzzify(AgentView agent, SimulationContext context) {
        Action.ActionType bestAction = Action.ActionType.EXPLORE;
        float bestWeight = 0.0f;

        for (int i = 0; i < actionWeights.length; i++) {
            float w = actionWeights[i];
            if (w > bestWeight) {
                bestWeight = w;
                bestAction = ACTION_TYPES[i];
            }
        }

        return createAction(bestAction, agent, context, bestWeight);
    }

    private Action createAction(Action.ActionType type, AgentView agent, SimulationContext context, float intensity) {
        return switch (type) {
            case FORAGE -> new Action(Action.ActionType.FORAGE, 0, 0, 0, 1.0f,
                    context != null ? context.getNearestFood(agent, agent.getForagingTypes()) : null);
            case RETURN_HOME -> Action.returnHome();
            case DEPOSIT_FOOD -> Action.depositFood();
            case REST -> Action.rest();
            case ATTACK -> Action.attack(context != null ? context.getNearestEnemyTarget(agent) : null);
            case FLEE -> Action.returnHome();
            case EXPLORE -> {
                java.util.Random rng = (agent instanceof org.swarmforge.core.domain.EntityRef ind && ind.getRandom() != null)
                        ? ind.getRandom()
                        : new java.util.Random(1337L);
                float angle = rng.nextFloat() * (float) (Math.PI * 2);
                yield Action.move((float) Math.cos(angle) * intensity, (float) Math.sin(angle) * intensity, 0);
            }
            case FOLLOW_TRAIL -> {
                if (context != null) {
                    float px = context.getFoodPheromoneGradientX(agent.getX(), agent.getY(), agent.getZ());
                    float py = context.getFoodPheromoneGradientY(agent.getX(), agent.getY(), agent.getZ());
                    if (Math.abs(px) > 0.001f || Math.abs(py) > 0.001f) {
                        yield Action.followTrail(px * intensity, py * intensity, 0);
                    }
                }
                yield Action.followTrail(intensity, intensity, 0);
            }
            default -> Action.rest();
        };
    }

    @Override
    public void update(AgentView agent, Action executedAction, ActionResult result) {
        // Fuzzy logic is stateless per-tick
    }

    @Override
    public void reset() {
        Arrays.fill(actionWeights, 0.0f);
    }

    @Override
    public ReasoningArchitecture clone() {
        return new FuzzyLogicArchitecture();
    }

    // === Fuzzy Operations ===

    /**
     * Trapezoid membership function.
     */
    private float trapezoid(float x, float a, float b, float c, float d) {
        if (x >= b && x <= c)
            return 1;
        if (x <= a || x >= d)
            return 0;
        if (x > a && x < b)
            return (x - a) / (b - a);
        return (d - x) / (d - c);
    }

    private float and(float a, float b) {
        return Math.min(a, b);
    }

    private void addWeight(Action.ActionType action, float weight) {
        int idx = action.ordinal();
        if (weight > actionWeights[idx]) {
            actionWeights[idx] = weight;
        }
    }
}
