/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.behavior;

import org.swarmforge.core.simulation.SimulationContext;
import java.util.HashMap;
import java.util.Map;

/**
 * Belief-Desire-Intention (BDI) Reasoning Architecture for eusocial agents.
 * Models symbolic decision making using internal belief states, drive-based desires,
 * active intention plans, and a reward utility matrix.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class BDIArchitecture implements ReasoningArchitecture {

    private static final long serialVersionUID = 1L;

    /**
     * Agent Beliefs (Croyances) - Mental state & environment perception.
     */
    public static class Beliefs implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        public float knownHomeX, knownHomeY, knownHomeZ;
        public float knownFoodX, knownFoodY, knownFoodZ;
        public boolean hasFoodLocation = false;
        public boolean hasHomeLocation = false;
        public float perceivedThreatLevel = 0.0f;
        public float lastPheromoneSignal = 0.0f;
        public long lastUpdatedTick = 0;

        public Beliefs clone() {
            Beliefs b = new Beliefs();
            b.knownHomeX = this.knownHomeX;
            b.knownHomeY = this.knownHomeY;
            b.knownHomeZ = this.knownHomeZ;
            b.knownFoodX = this.knownFoodX;
            b.knownFoodY = this.knownFoodY;
            b.knownFoodZ = this.knownFoodZ;
            b.hasFoodLocation = this.hasFoodLocation;
            b.hasHomeLocation = this.hasHomeLocation;
            b.perceivedThreatLevel = this.perceivedThreatLevel;
            b.lastPheromoneSignal = this.lastPheromoneSignal;
            b.lastUpdatedTick = this.lastUpdatedTick;
            return b;
        }
    }

    /**
     * Agent Desires (Désirs / Motivations) - Drive state values [0.0 - 1.0].
     */
    public enum DesireType {
        SURVIVAL_HUNGER,
        COLONY_NUTRITION,
        QUEEN_CARE,
        NEST_MAINTENANCE,
        DEFENSE,
        GROOMING_HYGIENE,
        REST
    }

    /**
     * Agent Intentions (Intentions / Plans).
     */
    public enum IntentionType {
        GO_FORAGING,
        RETURN_TO_NEST,
        DEPOSIT_RESOURCES,
        ATTACK_ENEMY,
        CLEAN_SELF,
        REST_AND_RECOVER,
        FOLLOW_PHEROMONE_TRAIL
    }

    private final Beliefs beliefs = new Beliefs();
    private final Map<DesireType, Float> desireWeights = new HashMap<>();
    private IntentionType currentIntention = IntentionType.GO_FORAGING;
    private float totalAccumulatedReward = 0.0f;

    public BDIArchitecture() {
        initDefaultDesires();
    }

    private void initDefaultDesires() {
        desireWeights.put(DesireType.SURVIVAL_HUNGER, 0.5f);
        desireWeights.put(DesireType.COLONY_NUTRITION, 0.7f);
        desireWeights.put(DesireType.QUEEN_CARE, 0.4f);
        desireWeights.put(DesireType.NEST_MAINTENANCE, 0.3f);
        desireWeights.put(DesireType.DEFENSE, 0.8f);
        desireWeights.put(DesireType.GROOMING_HYGIENE, 0.2f);
        desireWeights.put(DesireType.REST, 0.1f);
    }

    @Override
    public ArchitectureType getType() {
        return ArchitectureType.BDI;
    }

    @Override
    public String getName() {
        return "Symbolic BDI (Belief-Desire-Intention)";
    }

    @Override
    public void initialize(AgentView agent) {
        if (agent != null) {
            beliefs.knownHomeX = agent.getX();
            beliefs.knownHomeY = agent.getY();
            beliefs.knownHomeZ = agent.getZ();
            beliefs.hasHomeLocation = true;
        }
    }

    @Override
    public Action decide(AgentView agent, SimulationContext context) {
        if (agent == null) {
            return Action.rest();
        }

        // 1. Update Beliefs from perception & agent state
        updateBeliefs(agent, context);

        // 2. Select Highest Priority Desire
        DesireType topDesire = evaluateDesires(agent);

        // 3. Form Intention & Select Plan Action
        currentIntention = formIntention(topDesire, agent);

        // 4. Translate Intention into Low-Level Action
        return executeIntentionPlan(currentIntention, agent, context);
    }

    private void updateBeliefs(AgentView agent, SimulationContext context) {
        float energy = agent.getEnergyLevel();
        float hunger = Math.max(0.0f, Math.min(1.0f, agent.getHunger() / 100.0f));
        // Dynamic hunger drive: high when energy < 0.4 or hunger > 0.6, relaxes to 0.15 otherwise
        float survivalHungerWeight = (energy < 0.4f || hunger > 0.6f)
                ? Math.max(0.6f, Math.max(1.0f - energy, hunger))
                : 0.15f;
        desireWeights.put(DesireType.SURVIVAL_HUNGER, survivalHungerWeight);

        // Colony nutrition drive: high when carrying food, normal otherwise
        float colonyNutritionWeight = agent.isCarryingFood() ? 0.95f : 0.45f;
        desireWeights.put(DesireType.COLONY_NUTRITION, colonyNutritionWeight);

        if (context != null) {
            if (agent.canFly() && context.isAdverseWeatherForFlight() && agent.getZ() >= 4.0f) {
                beliefs.perceivedThreatLevel = 0.9f;
                desireWeights.put(DesireType.REST, 1.0f);
                desireWeights.put(DesireType.DEFENSE, 0.2f);
            } else if (context.hasEnemyNearby(agent)) {
                beliefs.perceivedThreatLevel = 1.0f;
                desireWeights.put(DesireType.REST, 0.1f);
                desireWeights.put(DesireType.DEFENSE, 0.95f);
            } else {
                beliefs.perceivedThreatLevel = 0.0f;
                desireWeights.put(DesireType.REST, energy < 0.2f ? 0.85f : 0.1f);
                desireWeights.put(DesireType.DEFENSE, 0.2f);
            }
            beliefs.lastPheromoneSignal = context.getFoodPheromone(agent.getX(), agent.getY(), agent.getZ());
        }
    }

    private DesireType evaluateDesires(AgentView agent) {
        DesireType topDesire = DesireType.COLONY_NUTRITION;
        float maxWeight = -1.0f;
        for (Map.Entry<DesireType, Float> entry : desireWeights.entrySet()) {
            if (entry.getValue() > maxWeight) {
                maxWeight = entry.getValue();
                topDesire = entry.getKey();
            }
        }
        return topDesire;
    }

    private IntentionType formIntention(DesireType desire, AgentView agent) {
        if (agent.isCarryingFood()) {
            if (agent.isAtNest()) {
                return IntentionType.DEPOSIT_RESOURCES;
            }
            return IntentionType.RETURN_TO_NEST;
        }
        return switch (desire) {
            case DEFENSE -> agent.isSoldier() ? IntentionType.ATTACK_ENEMY : IntentionType.RETURN_TO_NEST;
            case SURVIVAL_HUNGER -> agent.isAtNest() ? IntentionType.REST_AND_RECOVER : IntentionType.RETURN_TO_NEST;
            case COLONY_NUTRITION -> (agent.isQueen() || agent.isNurse()) ? IntentionType.REST_AND_RECOVER : IntentionType.GO_FORAGING;
            case REST -> IntentionType.REST_AND_RECOVER;
            case GROOMING_HYGIENE -> IntentionType.CLEAN_SELF;
            default -> IntentionType.GO_FORAGING;
        };
    }

    private Action executeIntentionPlan(IntentionType intention, AgentView agent, SimulationContext context) {
        return switch (intention) {
            case DEPOSIT_RESOURCES -> new Action(Action.ActionType.DEPOSIT_FOOD, 0, 0, 0, 1.0f, null);
            case RETURN_TO_NEST -> Action.returnHome();
            case GO_FORAGING -> {
                if (context != null) {
                    var food = context.getNearestFood(agent, agent.getForagingTypes());
                    if (food != null) {
                        float dx = food.getX() - agent.getX();
                        float dy = food.getY() - agent.getY();
                        float distSq = dx * dx + dy * dy;
                        if (distSq <= 2.25f) {
                            yield new Action(Action.ActionType.FORAGE, 0, 0, 0, 1.0f, food);
                        }
                        float dist = (float) Math.sqrt(distSq);
                        yield Action.move(dx / dist, dy / dist, 0);
                    }
                }
                yield Action.forage();
            }
            case ATTACK_ENEMY -> {
                var enemy = context != null ? context.getNearestEnemyTarget(agent) : null;
                yield Action.attack(enemy);
            }
            case REST_AND_RECOVER, CLEAN_SELF -> Action.rest();
            default -> Action.forage();
        };
    }

    @Override
    public void update(AgentView agent, Action executedAction, ActionResult result) {
        if (result != null) {
            totalAccumulatedReward += result.reward();
            if (!result.success()) {
                // Adjust desire priorities on failure
                float currentWeight = desireWeights.getOrDefault(DesireType.COLONY_NUTRITION, 0.5f);
                desireWeights.put(DesireType.COLONY_NUTRITION, Math.max(0.1f, currentWeight - 0.05f));
            }
        }
    }

    @Override
    public void reset() {
        beliefs.hasFoodLocation = false;
        initDefaultDesires();
        totalAccumulatedReward = 0.0f;
    }

    @Override
    public ReasoningArchitecture clone() {
        BDIArchitecture copy = new BDIArchitecture();
        copy.desireWeights.putAll(this.desireWeights);
        return copy;
    }

    public Beliefs getBeliefs() {
        return beliefs;
    }

    public float getTotalAccumulatedReward() {
        return totalAccumulatedReward;
    }
}
