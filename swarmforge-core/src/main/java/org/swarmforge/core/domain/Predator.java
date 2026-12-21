/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import java.util.UUID;

/**
 * Base class for all predator entities in the simulation.
 * Predators hunt ants and pose threats to colonies.
 *
 * @author Gemini AI Assistant
 * @author Silvère Martin-Michiellot
 */
public class Predator {

    /**
     * Predator hunting states.
     */
    public enum HuntingState {
        IDLE, // Resting, not hunting
        STALKING, // Moving toward prey
        CHASING, // Actively pursuing
        ATTACKING, // In combat
        EATING, // Consuming prey
        FLEEING, // Running from soldiers
        DEAD // No longer active
    }

    private final UUID id;
    private final PredatorType type;

    // Position
    private float x, y, z;
    private float heading;

    // State
    private HuntingState state = HuntingState.IDLE;
    private float health;
    private float maxHealth;
    private float hunger = 0f;
    private float energy = 100f;
    private int age = 0;
    private float ageInSeconds = 0.0f;
    private boolean alive = true;

    // Hunting
    private EntityRef currentTarget;
    private float attackCooldownSeconds = 0.0f;
    private int killCount = 0;

    // Trap (for AMBUSH/TRAP predators)
    private boolean trapBuilt = false;
    private float trapX, trapY, trapZ;
    private float trapRadius = 3f;
    private java.util.Random random;

    public void setRandom(java.util.Random random) {
        this.random = random;
    }

    public java.util.Random getRandom() {
        if (this.random != null) {
            return this.random;
        }
        long seed = id != null ? id.getLeastSignificantBits() : 1337L;
        this.random = new java.util.Random(seed);
        return this.random;
    }

    public Predator(PredatorType type, float x, float y, float z) {
        this(type, x, y, z, 1337L ^ Float.floatToIntBits(x) ^ (Float.floatToIntBits(y) * 31L));
    }

    public Predator(PredatorType type, float x, float y, float z, long seed) {
        this.id = UUID.nameUUIDFromBytes((type.name() + ":" + seed + ":" + x + ":" + y + ":" + z).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        this.random = new java.util.Random(seed);
        this.type = type;
        this.x = x;
        this.y = y;
        this.z = z;
        this.maxHealth = getBaseHealth();
        this.health = maxHealth;
    }

    public float getBaseHealth() {
        return switch (type) {
            case SPIDER -> 60f;
            case ANTLION -> 40f;
            case BEETLE -> 90f;
            case BIRD -> 350f;
            case LIZARD -> 250f;
            case WASP -> 45f;
            case SYRPHID_LARVA -> 25f;
            case LADYBUG_LARVA -> 30f;
            case KLEPTOPARASITE_THRIPS -> 15f;
            case CATERPILLAR -> 45f;
            case MYRMECOPHILE_BEETLE -> 50f;
            case ASIAN_HORNET -> 75f;
            case BEE_WOLF -> 55f;
            case VARROA_MITE -> 10f;
            case HONEY_BUZZARD -> 450f;
            case MEGAPONERA_RAIDER -> 65f;
            case AARDVARK_MOUND_BREAKER -> 800f;
            case WOODPECKER -> 300f;
            default -> 30f;
        };
    }

    public float getBaseArmor() {
        return switch (type) {
            case VARROA_MITE -> 1.0f;
            case ANTLION -> 2.0f;
            case SPIDER -> 1.5f;
            case BEETLE, MYRMECOPHILE_BEETLE -> 5.0f;
            case WASP -> 2.0f;
            case ASIAN_HORNET -> 3.5f;
            case BEE_WOLF -> 2.5f;
            case MEGAPONERA_RAIDER -> 3.0f;
            case LIZARD -> 8.0f;
            case BIRD, HONEY_BUZZARD, WOODPECKER -> 10.0f;
            case AARDVARK_MOUND_BREAKER -> 15.0f;
            default -> 0.0f;
        };
    }

    /**
     * Process one simulation tick.
     */
    public void tick() {
        tick(org.swarmforge.core.util.SimulationTimeConverter.STEP_60HZ_SECONDS);
    }

    public void tick(float deltaSeconds) {
        if (!alive)
            return;

        age++;
        ageInSeconds += deltaSeconds;

        // Natural energy drain per second
        energy -= 1.2f * deltaSeconds;

        // Hunger increases over time
        hunger += 3.0f * deltaSeconds;

        // Starve if too hungry
        if (hunger >= 100f) {
            health -= 30.0f * deltaSeconds;
        }

        // Die from health loss
        if (health <= 0) {
            die();
        }

        // Cooldown management in seconds
        if (attackCooldownSeconds > 0.0f)
            attackCooldownSeconds -= deltaSeconds;
    }

    /**
     * Move toward a target position (uses 60 Hz default step).
     */
    public void moveToward(float targetX, float targetY, float speed) {
        moveToward(targetX, targetY, speed, org.swarmforge.core.util.SimulationTimeConverter.STEP_60HZ_SECONDS);
    }

    /**
     * Move toward a target position with explicit timestep scaling in seconds.
     */
    public void moveToward(float targetX, float targetY, float speed, float deltaSeconds) {
        float dx = targetX - x;
        float dy = targetY - y;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        float dtScale = Math.max(0.001f, deltaSeconds) * 60.0f;

        if (dist > 0.1f) {
            float step = Math.min(dist, speed * type.getBaseSpeed() * dtScale);
            x += (dx / dist) * step;
            y += (dy / dist) * step;
            heading = (float) Math.atan2(dy, dx);
        }
    }

    /**
     * Attack a target individual.
     * 
     * @return true if target was killed
     */
    public boolean attack(EntityRef target) {
        if (target == null || !target.isAlive())
            return false;
        if (attackCooldownSeconds > 0.0f)
            return false;

        float damage = type.getBaseDamage();
        boolean killed = target.takeDamage(damage);

        attackCooldownSeconds = 1.0f; // 1 second cooldown between attacks

        if (killed) {
            killCount++;
            hunger = Math.max(0, hunger - 30f); // Eating reduces hunger
            energy = Math.min(100f, energy + 20f);
            state = HuntingState.EATING;
        }

        return killed;
    }

    /**
     * Take damage from ant soldiers or defensive sting.
     */
    public void takeDamage(float amount) {
        float effectiveDamage = Math.max(1.0f, amount - getBaseArmor());
        health -= effectiveDamage;
        if (health <= 0) {
            health = 0;
            alive = false;
            state = HuntingState.DEAD;
        } else if (health < maxHealth * 0.3f) {
            // Flee when low health
            state = HuntingState.FLEEING;
        }
    }

    /**
     * Build a trap at current location (for AMBUSH/TRAP predators).
     */
    public void buildTrap() {
        if (type.getHuntingStyle() == PredatorType.HuntingStyle.TRAP ||
                type.getHuntingStyle() == PredatorType.HuntingStyle.AMBUSH) {
            trapBuilt = true;
            trapX = x;
            trapY = y;
            trapZ = z;
        }
    }

    public float getTrapRadius() {
        return trapRadius;
    }

    public void setTrapRadius(float trapRadius) {
        this.trapRadius = trapRadius;
    }

    /**
     * Check if an ant is caught in this predator's trap.
     */
    public boolean isInTrap(EntityRef ant) {
        if (!trapBuilt)
            return false;

        float dx = ant.getX() - trapX;
        float dy = ant.getY() - trapY;
        float dz = ant.getZ() - trapZ;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);

        java.util.Random rng = (ant != null && ant.getRandom() != null) ? ant.getRandom() : getRandom();
        return dist <= trapRadius && rng.nextFloat() < type.getTrapChance();
    }

    /**
     * Calculate distance to an ant.
     */
    public float distanceTo(EntityRef ant) {
        float dx = ant.getX() - x;
        float dy = ant.getY() - y;
        float dz = ant.getZ() - z;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Check if ant is within vision range.
     */
    public boolean canSee(EntityRef ant) {
        return distanceTo(ant) <= type.getVisionRange();
    }

    // === Getters and Setters ===

    public UUID getId() {
        return id;
    }

    public PredatorType getType() {
        return type;
    }

    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    public float getZ() {
        return z;
    }

    public float getHeading() {
        return heading;
    }

    public HuntingState getState() {
        return state;
    }

    public float getHealth() {
        return health;
    }

    public float getMaxHealth() {
        return maxHealth;
    }

    public float getHunger() {
        return hunger;
    }

    public float getEnergy() {
        return energy;
    }

    public int getAge() {
        return age;
    }

    public float getAgeInSeconds() {
        return ageInSeconds;
    }

    private void die() {
        this.alive = false;
        this.health = 0;
        this.state = HuntingState.DEAD;
    }

    public boolean isAlive() {
        return alive;
    }

    public EntityRef getCurrentTarget() {
        return currentTarget;
    }

    public int getKillCount() {
        return killCount;
    }

    public boolean isTrapBuilt() {
        return trapBuilt;
    }

    public float getTrapZ() {
        return trapZ;
    }

    public void setPosition(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void setState(HuntingState state) {
        this.state = state;
    }

    public void setCurrentTarget(EntityRef target) {
        this.currentTarget = target;
    }

    public void setHealth(float health) {
        this.health = Math.max(0, Math.min(maxHealth, health));
    }

    public void setHunger(float hunger) {
        this.hunger = Math.max(0, Math.min(100, hunger));
    }
}
