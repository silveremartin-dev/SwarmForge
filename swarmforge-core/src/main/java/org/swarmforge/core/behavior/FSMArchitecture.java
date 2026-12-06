/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.behavior;


import org.swarmforge.core.domain.Individual;
import org.swarmforge.core.simulation.SimulationContext;

import java.util.HashMap;
import java.util.Map;

/**
 * Finite State Machine implementation for ant behavior.
 * Classic approach with states like EXPLORING, FORAGING, RETURNING, etc.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class FSMArchitecture implements ReasoningArchitecture {

    public enum State {
        IDLE,
        EXPLORING,
        FORAGING,
        RETURNING_HOME,
        DEPOSITING,
        ATTACKING,
        FLEEING,
        NURSING,
        RESTING,
        WAGGLE_DANCING,
        BIOSTRUCTURE_LOCKED,
        NECROPHORE_TRANSPORT,
        THERMOREGULATING,
        LARVAL_TROPHALLAXIS,
        TANDEM_RUNNING
    }

    private State currentState = State.IDLE;
    private static final Map<State, StateHandler> STATIC_HANDLERS = createStaticHandlers();

    private int stateTimeoutTicks = 200;

    @FunctionalInterface
    public interface StateHandler {
        Action handle(AgentView agent, SimulationContext context, FSMArchitecture fsm);
    }

    public FSMArchitecture() {
        // Handlers are shared statically across all agents to avoid per-entity HashMap allocation
    }

    private static Map<State, StateHandler> createStaticHandlers() {
        Map<State, StateHandler> map = new java.util.EnumMap<>(State.class);
        map.put(State.IDLE, (a, c, f) -> f.handleIdle(a, c, f));
        map.put(State.EXPLORING, (a, c, f) -> f.handleExploring(a, c, f));
        map.put(State.FORAGING, (a, c, f) -> f.handleForaging(a, c, f));
        map.put(State.RETURNING_HOME, (a, c, f) -> f.handleReturningHome(a, c, f));
        map.put(State.DEPOSITING, (a, c, f) -> f.handleDepositing(a, c, f));
        map.put(State.ATTACKING, (a, c, f) -> f.handleAttacking(a, c, f));
        map.put(State.FLEEING, (a, c, f) -> f.handleFleeing(a, c, f));
        map.put(State.NURSING, (a, c, f) -> f.handleNursing(a, c, f));
        map.put(State.RESTING, (a, c, f) -> f.handleResting(a, c, f));
        map.put(State.WAGGLE_DANCING, (a, c, f) -> f.handleWaggleDancing(a, c, f));
        map.put(State.BIOSTRUCTURE_LOCKED, (a, c, f) -> f.handleBiostructureLocked(a, c, f));
        map.put(State.NECROPHORE_TRANSPORT, (a, c, f) -> f.handleNecrophoreTransport(a, c, f));
        map.put(State.THERMOREGULATING, (a, c, f) -> f.handleThermoregulating(a, c, f));
        map.put(State.LARVAL_TROPHALLAXIS, (a, c, f) -> f.handleLarvalTrophallaxis(a, c, f));
        map.put(State.TANDEM_RUNNING, (a, c, f) -> f.handleTandemRunning(a, c, f));
        return map;
    }

    @Override
    public ArchitectureType getType() {
        return ArchitectureType.FINITE_STATE_MACHINE;
    }

    @Override
    public String getName() {
        return "Finite State Machine";
    }

    @Override
    public void initialize(AgentView agent) {
        currentState = State.IDLE;

    }

    @Override
    public Action decide(AgentView agent, SimulationContext context) {
        // High-Priority Safety Interruption: mandatory nest return if hungry or low energy outside nest
        if (agent != null && !agent.isAtNest() && (agent.getEnergyLevel() < 0.25f || agent.getHunger() > 70.0f)) {
            transitionTo(State.RETURNING_HOME);
            return Action.abortAndReturn();
        }

        StateHandler handler = STATIC_HANDLERS.get(currentState);
        if (handler != null) {
            return handler.handle(agent, context, this);
        }
        return Action.rest();
    }

    @Override
    public void update(AgentView agent, Action executedAction, ActionResult result) {
        // State timeout check
        // Note: FSMArchitecture might need a way to track current tick if not provided
        // For now, we simplify or assume stateless timeout if context not injected
    }

    @Override
    public void reset() {
        currentState = State.IDLE;

    }

    @Override
    public ReasoningArchitecture clone() {
        FSMArchitecture copy = new FSMArchitecture();
        copy.stateTimeoutTicks = this.stateTimeoutTicks;
        return copy;
    }

    public void transitionTo(State newState) {
        if (newState != currentState) {
            currentState = newState;

        }
    }

    public State getCurrentState() {
        return currentState;
    }

    // === State Handlers ===

    private Action handleIdle(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        // Queens and drones remain inside the nest
        if (agent.isQueen() || agent.isDrone()) {
            if (!isNearHome(agent)) {
                transitionTo(State.RETURNING_HOME);
                return Action.returnHome();
            }
            transitionTo(State.RESTING);
            return Action.rest();
        }

        // Nurses stay inside the nest tending brood
        if (agent.isNurse() || (agent instanceof Individual ind && ind.getJob() == Individual.Job.NURSE)) {
            if (!isNearHome(agent)) {
                transitionTo(State.RETURNING_HOME);
                return Action.returnHome();
            }
            transitionTo(State.NURSING);
            return handleNursing(agent, ctx, fsm);
        }

        // Check severe fatigue first
        if (agent.getEnergyLevel() < 0.15f) {
            transitionTo(State.RESTING);
            return Action.rest();
        }

        // Check hunger
        if (agent.getEnergyLevel() < 0.35f) {
            transitionTo(State.FORAGING);
            return Action.forage();
        }

        // Default: start exploring / patrolling
        transitionTo(State.EXPLORING);
        return randomMove(agent);
    }

    private Action handleNursing(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (!isNearHome(agent)) {
            transitionTo(State.RETURNING_HOME);
            return Action.returnHome();
        }
        if (agent.getEnergyLevel() < 0.25f) {
            transitionTo(State.RESTING);
            return Action.rest();
        }
        if (agent instanceof Individual ind && ind.getSocialCropAmount() > 0.1f) {
            transitionTo(State.LARVAL_TROPHALLAXIS);
            return handleLarvalTrophallaxis(agent, ctx, fsm);
        }
        return Action.rest();
    }

    private Action handleExploring(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        // Emergency weather shelter check: Flying foragers retreat to nest during storms/rain/cold
        if (agent.canFly() && ctx != null && ctx.isAdverseWeatherForFlight() && agent.getZ() >= 4.0f) {
            transitionTo(State.RETURNING_HOME);
            return fleeHome(agent);
        }

        // Check for food pheromone
        if (ctx != null) {
            java.util.Set<org.swarmforge.core.domain.ResourceType> types = agent.getForagingTypes();

            if (ctx.hasFoodNearby(agent, types)) {
                transitionTo(State.FORAGING);
                return Action.forage();
            }
        }

        // Check for enemies
        if (ctx != null && ctx.hasEnemyNearby(agent)) {
            if (agent.isSoldier()) {
                transitionTo(State.ATTACKING);
                return Action.attack(ctx.getNearestEnemyTarget(agent));
            } else {
                transitionTo(State.FLEEING);
                return fleeHome(agent);
            }
        }

        return randomMove(agent);
    }

    private Action handleForaging(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        // If carrying food, return home
        if (agent.isCarryingFood()) {
            transitionTo(State.RETURNING_HOME);
            return Action.returnHome();
        }

        // Look for food
        if (ctx != null) {
            java.util.Set<org.swarmforge.core.domain.ResourceType> types = agent.getForagingTypes();

            float[] foodPos = ctx.getNearestFoodPosition(agent, types);
            if (foodPos != null) {
                // If close enough, pick it up
                float dx = foodPos[0] - agent.getX();
                float dy = foodPos[1] - agent.getY();
                if (dx * dx + dy * dy < 2.25f) {
                    // Pick up food by passing the FoodSource target to IndividualActionExecutor
                    org.swarmforge.core.domain.FoodSource food = ctx.getNearestFood(agent, types);
                    if (food != null) {
                        return new Action(Action.ActionType.FORAGE, 0, 0, 0, 1.0f, food);
                    }
                }
                // Move towards food
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                if (dist > 0.01f) {
                    return Action.move(dx / dist, dy / dist, 0);
                }
            }
        }

        // Default: keep foraging (search)
        return randomMove(agent);
    }

    private Action handleReturningHome(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        // Check if arrived at nest
        if (isNearHome(agent)) {
            if (agent.isCarryingFood()) {
                transitionTo(State.DEPOSITING);
                return Action.depositFood();
            }
            transitionTo(State.RESTING);
            return Action.rest();
        }

        if (agent instanceof Individual ind) {
            // 1. Follow home pheromone trail if available
            if (ctx != null) {
                float px = ctx.getHomePheromoneGradientX(agent.getX(), agent.getY(), agent.getZ());
                float py = ctx.getHomePheromoneGradientY(agent.getX(), agent.getY(), agent.getZ());
                if (Math.abs(px) > 0.01f || Math.abs(py) > 0.01f) {
                    return Action.followTrail(px, py, 0);
                }
            }

            // 2. Celestial UV Polarized Light Compass & Path Integration Dead Reckoning
            if (ind.getPathIntegrationDistance() > 0.3f && (ind.getSpecies() == null || ind.getSpecies().hasPolarizedLightNavigation() || ind.getSpecies().canNavigatePolarizedLightCompass())) {
                float returnHeading = ind.getPathIntegrationReturnHeading();
                return Action.move((float) Math.cos(returnHeading), (float) Math.sin(returnHeading), 0);
            }
        }

        return Action.returnHome();
    }

    private Action handleDepositing(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        // Done depositing, go back to foraging or exploring
        if (!agent.isCarryingFood()) {
            transitionTo(State.FORAGING);
            return Action.forage();
        }
        return new Action(Action.ActionType.DEPOSIT_FOOD, 0, 0, 0, 1.0f, null);
    }

    private Action handleAttacking(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (ctx == null || !ctx.hasEnemyNearby(agent)) {
            transitionTo(State.EXPLORING);
            return randomMove(agent);
        }
        var enemy = ctx.getNearestEnemyTarget(agent);
        if (agent instanceof Individual ind && enemy instanceof Individual enemyInd) {
            float dist = (float) Math.hypot(enemyInd.getX() - ind.getX(), enemyInd.getY() - ind.getY());
            if (dist <= 1.5f && ind.getFormicAcidGland() >= 20.0f && (ind.getSpecies() == null || ind.getSpecies().canFireFormicAcidArtilleryJet() || ind.isSoldier())) {
                ind.sprayFormicAcid(enemyInd, dist);
            }
        }
        return Action.attack(enemy);
    }

    private Action handleFleeing(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (isNearHome(agent)) {
            transitionTo(State.EXPLORING);
            return randomMove(agent);
        }
        return fleeHome(agent);
    }

    private Action handleResting(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (agent.getEnergyLevel() > 0.6f) {
            transitionTo(State.EXPLORING);
            return randomMove(agent);
        }
        return Action.rest();
    }

    // === Species-Specific Behavioral State Handlers ===

    private Action handleWaggleDancing(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (agent instanceof Individual ind && ind.getSpecies() != null && ind.getSpecies().canPerformWaggleDance()) {
            if (ctx != null && ctx.hasFoodNearby(agent)) {
                float[] foodPos = ctx.getNearestFoodPosition(agent);
                if (foodPos != null) {
                    float dx = foodPos[0] - agent.getX();
                    float dy = foodPos[1] - agent.getY();
                    float dist = (float) Math.hypot(dx, dy);
                    ind.setHeading((float) Math.atan2(dy, dx));
                    transitionTo(State.IDLE);
                    return Action.move(dx / (dist + 0.001f), dy / (dist + 0.001f), 0);
                }
            }
        }
        transitionTo(State.IDLE);
        return Action.rest();
    }

    private Action handleBiostructureLocked(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (agent instanceof Individual ind && ind.getSpecies() != null && ind.getSpecies().canPerformBiostructures()) {
            ind.setEnergy(Math.max(0.0f, ind.getEnergy() - 0.005f));
            float waterLevel = ctx != null ? ctx.getWaterLevel(agent.getX(), agent.getY(), agent.getZ()) : 0.0f;
            if (waterLevel > 0.3f) {
                // Living raft flotation buoyancy: maintain floating surface position
                ind.setPosition(ind.getX(), ind.getY(), Math.max(0.0f, ind.getZ() + 0.2f));
            }
            return Action.rest();
        }
        transitionTo(State.IDLE);
        return Action.rest();
    }

    private Action handleNecrophoreTransport(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (agent instanceof Individual ind) {
            if (ind.getCarriedItem() == Individual.CarriedItem.DEAD_ANT) {
                // Necrophorism: carry away from nest entrance towards external refuse midden (d > 8.0m)
                float dx = agent.getX() - agent.getHomeX();
                float dy = agent.getY() - agent.getHomeY();
                float dist = (float) Math.hypot(dx, dy);
                if (dist > 8.0f) {
                    ind.setCarriedItem(Individual.CarriedItem.NONE);
                    transitionTo(State.IDLE);
                    return Action.rest();
                }
                if (dist < 0.1f) {
                    return randomMove(agent);
                }
                return Action.move(dx / dist, dy / dist, 0);
            }
        }
        transitionTo(State.IDLE);
        return Action.rest();
    }

    private Action handleThermoregulating(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (agent instanceof Individual ind && ctx != null) {
            float temp = ctx.getTemperature();
            float optT = (ind.getSpecies() != null) ? ind.getSpecies().getOptimalTempCelsius() : 25.0f;
            if (temp < optT - 5.0f) {
                ind.setEnergy(Math.max(0.0f, ind.getEnergy() - 0.2f));
            } else if (temp > optT + 5.0f) {
                ind.setEnergy(Math.max(0.0f, ind.getEnergy() - 0.1f));
            }
            if (Math.abs(temp - optT) < 3.0f || ind.getEnergyLevel() < 0.3f) {
                transitionTo(State.IDLE);
            }
            return Action.rest();
        }
        transitionTo(State.IDLE);
        return Action.rest();
    }

    private Action handleLarvalTrophallaxis(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (agent instanceof Individual ind) {
            // Nurse stomodeal fluid delivery to brood
            if (ind.getSocialCropAmount() > 0.1f) {
                ind.regurgitateSocialCrop(1.5f);
                ind.setEnergy(Math.min(100.0f, ind.getEnergy() + 1.0f));
            } else if (ind.getEnergyLevel() > 0.5f) {
                ind.setEnergy(Math.max(0.0f, ind.getEnergy() - 1.0f));
            }
            transitionTo(State.IDLE);
            return Action.rest();
        }
        transitionTo(State.IDLE);
        return Action.rest();
    }

    private Action handleTandemRunning(AgentView agent, SimulationContext ctx, FSMArchitecture fsm) {
        if (agent instanceof Individual ind) {
            // 1. Leader Dynamics: Guide follower with regulated tandem speed
            if (ind.isTandemLeader()) {
                if (ctx != null && ind.getTandemPartnerId() != null) {
                    float px = ctx.getFoodPheromoneGradientX(agent.getX(), agent.getY(), agent.getZ());
                    float py = ctx.getFoodPheromoneGradientY(agent.getX(), agent.getY(), agent.getZ());
                    if (Math.abs(px) > 0.01f || Math.abs(py) > 0.01f) {
                        return Action.followTrail(px * 0.6f, py * 0.6f, 0);
                    }
                }
                return randomMove(agent);
            }

            // 2. Follower Dynamics: Track leader closely with antennal tapping saccades
            if (ind.isTandemFollower()) {
                if (ctx != null) {
                    float px = ctx.getFoodPheromoneGradientX(agent.getX(), agent.getY(), agent.getZ());
                    float py = ctx.getFoodPheromoneGradientY(agent.getX(), agent.getY(), agent.getZ());
                    if (Math.abs(px) > 0.01f || Math.abs(py) > 0.01f) {
                        return Action.followTrail(px * 0.9f, py * 0.9f, 0);
                    }
                }
                return randomMove(agent);
            }

            // Fallback for unassigned tandem ant: follow local chemical vector
            if (ctx != null) {
                float px = ctx.getFoodPheromoneGradientX(agent.getX(), agent.getY(), agent.getZ());
                float py = ctx.getFoodPheromoneGradientY(agent.getX(), agent.getY(), agent.getZ());
                if (Math.abs(px) > 0.01f || Math.abs(py) > 0.01f) {
                    return Action.followTrail(px, py, 0);
                }
            }
            return randomMove(agent);
        }
        return Action.rest();
    }

    private Action randomMove(AgentView agent) {
        java.util.Random rng = (agent instanceof Individual ind && ind.getRandom() != null) 
                ? ind.getRandom() 
                : new java.util.Random(1337L);
        float heading = (agent instanceof Individual ind) ? ind.getHeading() : 0.0f;
        // Directional persistence with natural wander jitter
        float jitter = (rng.nextFloat() - 0.5f) * 0.8f;
        float angle = heading + jitter;
        return Action.move((float) Math.cos(angle), (float) Math.sin(angle), 0);
    }

    private Action fleeHome(AgentView agent) {
        // Move toward home
        float dx = agent.getHomeX() - agent.getX();
        float dy = agent.getHomeY() - agent.getY();
        float dz = agent.getHomeZ() - agent.getZ();
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len > 0.001f) {
            dx /= len;
            dy /= len;
            dz /= len;
        }
        return Action.move(dx, dy, dz);
    }

    private boolean isNearHome(AgentView agent) {
        if (agent.isAtNest()) return true;
        float dx = agent.getHomeX() - agent.getX();
        float dy = agent.getHomeY() - agent.getY();
        float dz = agent.getHomeZ() - agent.getZ();
        return (dx * dx + dy * dy + dz * dz) < 9.0f; // Within 3 units in 3D Euclidean space
    }
}
