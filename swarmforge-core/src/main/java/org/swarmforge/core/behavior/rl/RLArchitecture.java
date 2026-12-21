/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.behavior.rl;

import org.swarmforge.core.behavior.ReasoningArchitecture;
import org.swarmforge.core.behavior.AgentView; // New Interface

import org.swarmforge.core.simulation.SimulationContext;

/**
 * Reinforcement Learning Architecture using Q-Learning.
 * Refactored to use AgentView for ECS compatibility.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class RLArchitecture implements ReasoningArchitecture {

    // Shared brain for all ants using this architecture (Swarm Intelligence!)
    private static final QTable Q_TABLE = new QTable();

    private RLState lastState;
    private QTable.RLAction lastAction;
    private double currentReward = 0;

    @Override
    public ArchitectureType getType() {
        return ArchitectureType.HYBRID; // Or custom
    }

    @Override
    public String getName() {
        return "Q-Learning Agent";
    }

    @Override
    public void initialize(AgentView agent) {
        // Reset transient state
        lastState = null;
        lastAction = null;
    }

    // === ECS / AgentView Compatible Methods ===

    public Action decide(AgentView agent, SimulationContext context) {
        // 1. Observe State
        RLState currentState = observeState(agent, context);

        // 0. Learn from previous action (S, A, R, S')
        performLearningUpdate(currentState);

        // 2. Choose Action from QTable
        QTable.RLAction rlAction = Q_TABLE.chooseAction(currentState);

        // 3. Store for update
        this.lastState = currentState;
        this.lastAction = rlAction;

        // 4. Execute (Convert RLAction to Game Action)
        return convertAction(rlAction, agent, context);
    }


    @Override
    public void update(AgentView agent, Action executedAction, ActionResult result) {
         if (lastState != null && lastAction != null) {
            double reward = calculateReward(agent, executedAction, result);
            this.currentReward = reward;
        }
    }

    private void performLearningUpdate(RLState nextState) {
        if (lastState != null && lastAction != null) {
            Q_TABLE.update(lastState, lastAction, currentReward, nextState);
        }
    }
    
    public static QTable getQTable() {
        return Q_TABLE;
    }

    private RLState observeState(AgentView ind, SimulationContext ctx) {
        // Simple discrete state observation
        boolean isLoaded = ind.isCarryingFood();
        boolean isAtNest = ind.isAtNest();
        boolean hasFood = isLoaded || (ctx != null && ctx.hasFoodNearby(ind));

        // Pheromones (Egocentric lateral projection relative to heading)
        RLState.PheromoneDirection foodDir = RLState.PheromoneDirection.NONE;

        if (ctx != null) {
            float gx = ctx.getFoodPheromoneGradientX(ind.getX(), ind.getY(), ind.getZ());
            float gy = ctx.getFoodPheromoneGradientY(ind.getX(), ind.getY(), ind.getZ());
            float heading = ind.getHeading();
            // Project gradient onto lateral axis: positive = LEFT, negative = RIGHT
            float lateral = (float) (-gx * Math.sin(heading) + gy * Math.cos(heading));
            if (lateral > 0.1f)
                foodDir = RLState.PheromoneDirection.LEFT;
            else if (lateral < -0.1f)
                foodDir = RLState.PheromoneDirection.RIGHT;
        }

        RLState.PheromoneDirection homeDir = RLState.PheromoneDirection.NONE;
        if (ctx != null) {
            float hx = ctx.getHomePheromone(ind.getX() + 1, ind.getY(), ind.getZ())
                    - ctx.getHomePheromone(ind.getX() - 1, ind.getY(), ind.getZ());
            float hy = ctx.getHomePheromone(ind.getX(), ind.getY() + 1, ind.getZ())
                    - ctx.getHomePheromone(ind.getX(), ind.getY() - 1, ind.getZ());
            float heading = ind.getHeading();
            float lateral = (float) (-hx * Math.sin(heading) + hy * Math.cos(heading));
            if (lateral > 0.1f)
                homeDir = RLState.PheromoneDirection.LEFT;
            else if (lateral < -0.1f)
                homeDir = RLState.PheromoneDirection.RIGHT;
        }

        return new RLState(hasFood, foodDir, homeDir, isAtNest, isLoaded);
    }
    
    private double calculateReward(AgentView ind, Action executedAction, ActionResult result) {
         double reward = -0.1; // Living cost

        if (executedAction.type() == Action.ActionType.DEPOSIT_FOOD && result.success()) {
            reward += 100.0;
        }
        if (executedAction.type() == Action.ActionType.FORAGE && ind.isCarryingFood()) { // Successfully picked up
            reward += 50.0;
        }

        return reward;
    }
    

    private Action convertAction(QTable.RLAction rlAction, AgentView ind, SimulationContext ctx) {
        // Needs rudimentary movement logic (forward relative to heading)
        float speed = 1.0f;
        float dx = 0, dy = 0;

        switch (rlAction) {
            case MOVE_FORWARD -> {
                dx = (float) Math.cos(ind.getHeading()) * speed;
                dy = (float) Math.sin(ind.getHeading()) * speed;
                return Action.move(dx, dy, 0);
            }
            case TURN_LEFT -> {
                float newHeading = ind.getHeading() + 0.5f;
                dx = (float) Math.cos(newHeading) * speed;
                dy = (float) Math.sin(newHeading) * speed;
                return Action.move(dx, dy, 0);
            }
            case TURN_RIGHT -> {
                float newHeading = ind.getHeading() - 0.5f;
                dx = (float) Math.cos(newHeading) * speed;
                dy = (float) Math.sin(newHeading) * speed;
                return Action.move(dx, dy, 0);
            }
            case PICK_UP_FOOD -> {
                return new Action(Action.ActionType.FORAGE, 0, 0, 0, 1.0f,
                        ctx != null ? ctx.getNearestFood(ind, ind.getForagingTypes()) : null);
            }
            case DROP_FOOD -> {
                return new Action(Action.ActionType.DEPOSIT_FOOD, 0, 0, 0, 1.0f, null);
            }
            case WAIT -> {
                return Action.rest();
            }
        }
        return Action.rest();
    }

    @Override
    public void reset() {
        lastState = null;
        lastAction = null;
    }

    @Override
    public ReasoningArchitecture clone() {
        return new RLArchitecture(); // Q_TABLE is static, so shared
    }

}
