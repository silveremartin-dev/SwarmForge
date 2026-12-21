/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.behavior;


import org.swarmforge.core.simulation.SimulationContext;

import java.util.ArrayList;
import java.util.List;


/**
 * Behavior Tree implementation for ant behavior.
 * Hierarchical organization of tasks (Sequence, Selector, Leaf).
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class BehaviorTreeArchitecture implements ReasoningArchitecture {

    private Node root;

    public BehaviorTreeArchitecture() {
        buildTree();
    }

    private void buildTree() {
        // Root Selector: Priority list
        Selector rootSelector = new Selector();

        // 0. Emergency Safety Return (Mandatory home return when hungry/fatigued outside nest)
        Sequence emergencyReturn = new Sequence();
        emergencyReturn.addChild(new Condition((agent, ctx) -> agent != null && !agent.isAtNest() && (agent.getEnergyLevel() < 0.25f || agent.getHunger() > 70.0f)));
        emergencyReturn.addChild(new Task(Action.ActionType.ABORT_AND_RETURN));
        rootSelector.addChild(emergencyReturn);

        // 1. Survival Sequence
        Sequence survival = new Sequence();
        survival.addChild(new Condition((agent, ctx) -> agent.getEnergyLevel() < 0.2f));
        survival.addChild(new Task(Action.ActionType.REST));
        rootSelector.addChild(survival);

        // 2. Defense Sequence
        Sequence defense = new Sequence();
        defense.addChild(new Condition((agent, ctx) -> ctx != null && ctx.hasEnemyNearby(agent)));
        Sequence soldierAttack = new Sequence();
        soldierAttack.addChild(new Condition((agent, ctx) -> agent.isSoldier()));
        soldierAttack.addChild(new Task(Action.ActionType.ATTACK));
        Selector defenseChoice = new Selector();
        defenseChoice.addChild(soldierAttack);
        defenseChoice.addChild(new Task(Action.ActionType.FLEE));
        defense.addChild(defenseChoice);
        rootSelector.addChild(defense);

        // 3. Foraging Sequence
        Sequence foraging = new Sequence();
        foraging.addChild(new Condition((agent, ctx) -> !agent.isCarryingFood()));
        Sequence pickUpFood = new Sequence();
        pickUpFood.addChild(new Condition((agent, ctx) -> ctx != null && ctx.hasFoodNearby(agent)));
        pickUpFood.addChild(new Task(Action.ActionType.FORAGE));
        Sequence followTrailSeq = new Sequence();
        followTrailSeq.addChild(new Condition((agent, ctx) -> ctx != null
                && ctx.getFoodPheromone(agent.getX(), agent.getY(), agent.getZ()) > 0.1f));
        followTrailSeq.addChild(new Task(Action.ActionType.FOLLOW_TRAIL));
        Selector foragingChoice = new Selector();
        foragingChoice.addChild(pickUpFood);
        foragingChoice.addChild(followTrailSeq);
        foragingChoice.addChild(new Task(Action.ActionType.EXPLORE));
        foraging.addChild(foragingChoice);
        rootSelector.addChild(foraging);

        // 4. Return Home Sequence
        Sequence returnHome = new Sequence();
        returnHome.addChild(new Condition((agent, ctx) -> agent.isCarryingFood()));
        Sequence depositSeq = new Sequence();
        depositSeq.addChild(new Condition((agent, ctx) -> isNearHome(agent)));
        depositSeq.addChild(new Task(Action.ActionType.DEPOSIT_FOOD));
        Selector returnChoice = new Selector();
        returnChoice.addChild(depositSeq);
        returnChoice.addChild(new Task(Action.ActionType.RETURN_HOME));
        returnHome.addChild(returnChoice);
        rootSelector.addChild(returnHome);

        // Default
        rootSelector.addChild(new Task(Action.ActionType.REST));

        this.root = rootSelector;
    }

    private boolean isNearHome(AgentView agent) {
        if (agent.isAtNest()) return true;
        float dx = agent.getHomeX() - agent.getX();
        float dy = agent.getHomeY() - agent.getY();
        float dz = agent.getHomeZ() - agent.getZ();
        return (dx * dx + dy * dy + dz * dz) < 9.0f;
    }

    @Override
    public ArchitectureType getType() {
        return ArchitectureType.BEHAVIOR_TREE;
    }

    @Override
    public String getName() {
        return "Behavior Tree";
    }

    @Override
    public void initialize(AgentView agent) {
        // Stateless nodes for now
    }

    @Override
    public Action decide(AgentView agent, SimulationContext context) {
        NodeStatus status = root.tick(agent, context);
        if (status instanceof NodeStatus.Running running) {
            return running.action;
        } else if (status instanceof NodeStatus.Success success) {
            return success.action != null ? success.action : Action.rest();
        }
        return Action.rest();
    }

    @Override
    public void update(AgentView agent, Action executedAction, ActionResult result) {
        // No state update needed for simple stateless tree
    }

    @Override
    public void reset() {
        // No state
    }

    @Override
    public ReasoningArchitecture clone() {
        return new BehaviorTreeArchitecture();
    }

    // === Tree Nodes ===

    interface Node {
        NodeStatus tick(AgentView agent, SimulationContext ctx);
    }

    interface NodeStatus {
        NodeStatus FAILURE = new Failure();
        NodeStatus SUCCESS_EMPTY = new Success(null);

        record Success(Action action) implements NodeStatus {
        }

        record Failure() implements NodeStatus {
        }

        record Running(Action action) implements NodeStatus {
        }
    }

    static class Task implements Node {
        private final Action.ActionType type;

        public Task(Action.ActionType type) {
            this.type = type;
        }

        @Override
        public NodeStatus tick(AgentView agent, SimulationContext ctx) {
            Action action = switch (type) {
                case MOVE, EXPLORE -> randomMove(agent);
                case ATTACK -> Action.attack(ctx != null ? ctx.getNearestEnemyTarget(agent) : null);
                case FOLLOW_TRAIL -> followTrail(agent, ctx);
                case FORAGE -> new Action(Action.ActionType.FORAGE, 0, 0, 0, 1.0f,
                        ctx != null ? ctx.getNearestFood(agent, agent.getForagingTypes()) : null);
                case RETURN_HOME -> Action.returnHome();
                case ABORT_AND_RETURN -> Action.abortAndReturn();
                case DEPOSIT_FOOD -> Action.depositFood();
                case FLEE -> flee(agent);
                default -> Action.rest();
            };
            return new NodeStatus.Success(action);
        }

        private Action randomMove(AgentView agent) {
            java.util.Random rng = (agent instanceof org.swarmforge.core.domain.EntityRef ind && ind.getRandom() != null)
                    ? ind.getRandom()
                    : new java.util.Random(1337L);
            float angle = rng.nextFloat() * (float) (Math.PI * 2);
            return Action.move((float) Math.cos(angle), (float) Math.sin(angle), 0);
        }

        private Action followTrail(AgentView agent, SimulationContext ctx) {
            if (ctx == null)
                return randomMove(agent);
            return Action.followTrail(ctx.getFoodPheromoneGradientX(agent.getX(), agent.getY(), agent.getZ()),
                    ctx.getFoodPheromoneGradientY(agent.getX(), agent.getY(), agent.getZ()), 0);
        }

        private Action flee(AgentView agent) {
            // Run away from home? No, usually flee TO home.
            // Actually flee typically means run away from danger, or run to safety (home).
            // Let's assume flee to home.
            return Action.returnHome();
        }
    }

    static class Condition implements Node {
        private final java.util.function.BiPredicate<AgentView, SimulationContext> predicate;

        public Condition(java.util.function.BiPredicate<AgentView, SimulationContext> predicate) {
            this.predicate = predicate;
        }

        @Override
        public NodeStatus tick(AgentView agent, SimulationContext ctx) {
            return predicate.test(agent, ctx) ? NodeStatus.SUCCESS_EMPTY : NodeStatus.FAILURE;
        }
    }

    static class Sequence implements Node {
        private final List<Node> children = new ArrayList<>();

        public void addChild(Node child) {
            children.add(child);
        }

        @Override
        public NodeStatus tick(AgentView agent, SimulationContext ctx) {
            for (Node child : children) {
                NodeStatus status = child.tick(agent, ctx);
                if (status instanceof NodeStatus.Failure)
                    return NodeStatus.FAILURE;
                if (status instanceof NodeStatus.Running)
                    return status;
                // If Success, continue to next.
                // Note: The LAST success determines the action.
                // Or maybe Sequence succeeds if all succeed. Ideally, a sequence executes one
                // by one.
                // For a decision tree per tick, if a condition succeeds, we go to next.
                // If a task succeeds, we return that action.
                if (status instanceof NodeStatus.Success s && s.action != null) {
                    return s;
                }
            }
            return NodeStatus.SUCCESS_EMPTY; // All conditions passed but no action?
        }
    }

    static class Selector implements Node {
        private final List<Node> children = new ArrayList<>();

        public void addChild(Node child) {
            children.add(child);
        }

        @Override
        public NodeStatus tick(AgentView agent, SimulationContext ctx) {
            for (Node child : children) {
                NodeStatus status = child.tick(agent, ctx);
                if (status instanceof NodeStatus.Success)
                    return status;
                if (status instanceof NodeStatus.Running)
                    return status;
            }
            return NodeStatus.FAILURE;
        }
    }
}
