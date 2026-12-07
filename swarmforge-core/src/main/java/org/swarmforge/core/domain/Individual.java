/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import java.util.UUID;
import org.swarmforge.core.behavior.AgentView;
import org.swarmforge.core.behavior.ReasoningArchitecture.Action;
import org.swarmforge.core.behavior.ReasoningArchitecture.ActionResult;
import org.swarmforge.core.genetics.Genome;

/**
 * Canonical Domain Entity representing an individual eusocial insect in the simulation.
 * Implements AgentView for direct bridge and inter-compatibility with the ECS and Rendering engines.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class Individual implements java.io.Serializable, AgentView, IndividualCoreTraitsBridge {
    private static final long serialVersionUID = 1L;

    private static final java.util.concurrent.atomic.AtomicLong INDIVIDUAL_NUMBER_GENERATOR = new java.util.concurrent.atomic.AtomicLong(1);
    private final long individualNumber;

    public static void resetIndividualNumberGenerator() { INDIVIDUAL_NUMBER_GENERATOR.set(1); }
    public static void setNextIndividualNumber(long nextVal) { INDIVIDUAL_NUMBER_GENERATOR.set(Math.max(1, nextVal)); }
    public long getIndividualNumber() { return individualNumber; }
    public String getFormattedId() { return "insect_" + individualNumber; }
    private final UUID id;
    private Caste caste;
    private UUID colonyId;
    private float x, y, z, heading;
    private transient org.swarmforge.core.engine.CompactDodEntityBuffer dodStore;
    private transient org.swarmforge.core.engine.DodCognitiveStateBuffer cogStore;
    private transient int dodSlot = -1;
    public int getDodSlot() { return dodSlot; }
    public void setDodSlotIndex(int newSlot) { this.dodSlot = newSlot; }
    public boolean isDodBoundTo(org.swarmforge.core.engine.CompactDodEntityBuffer store) { return store != null && this.dodStore == store && this.dodSlot >= 0; }
    public void unbindDodSlot() {
        if (dodStore != null && dodSlot >= 0) { this.x = dodStore.posX[dodSlot]; this.y = dodStore.posY[dodSlot]; this.z = dodStore.posZ[dodSlot]; this.heading = dodStore.heading[dodSlot]; this.health = dodStore.health[dodSlot]; this.energy = dodStore.energy[dodSlot]; this.alive = dodStore.alive[dodSlot] != 0; dodStore.despawnSlot(dodSlot); }
        if (cogStore != null && dodSlot >= 0) { this.ageInSeconds = cogStore.ageInSeconds[dodSlot]; this.hunger = cogStore.hunger[dodSlot]; this.thirst = cogStore.thirst[dodSlot]; this.homeX = cogStore.homeX[dodSlot]; this.homeY = cogStore.homeY[dodSlot]; this.homeZ = cogStore.homeZ[dodSlot]; }
        dodStore = null; cogStore = null; dodSlot = -1;
    }
    public void bindDodSlot(org.swarmforge.core.engine.CompactDodEntityBuffer store, int slot) { bindDodSlot(store, null, slot); }
    public void bindDodSlot(org.swarmforge.core.engine.CompactDodEntityBuffer store, org.swarmforge.core.engine.DodCognitiveStateBuffer cog, int slot) {
        this.dodStore = store; this.cogStore = cog; this.dodSlot = slot;
        if (store != null && slot >= 0 && slot < store.getCapacity()) {
            store.posX[slot] = x; store.posY[slot] = y; store.posZ[slot] = z; store.heading[slot] = heading;
            store.health[slot] = health; store.energy[slot] = energy; store.alive[slot] = alive ? (byte) 1 : 0;
            store.setSlotOwner(slot, this);
        }
        if (cog != null && slot >= 0) cog.initSlot(slot, ageInSeconds, lifeStage, hunger, thirst, homeX, homeY, homeZ);
    }

    private float health = 100f;
    private float maxEnergy = 100f;
    private float energy = 100f;
    private float ageInSeconds = 0.0f;
    private boolean alive = true;
    private String causeOfDeath;

    private float hunger;
    private float thirst;
    private float fatigue;

    private CarriedItem carriedItem = CarriedItem.NONE;
    private float homeX, homeY, homeZ;
    private LifeStage lifeStage = LifeStage.ADULT;
    private Job job = Job.IDLE;
    private float maturationThreshold = 172800.0f;

    private boolean climbingTree = false;
    private float treeClimbHeight = 0.0f;

    private transient org.swarmforge.core.behavior.ReasoningArchitecture brain;
    private Personality personality;
    private Genome genome;
    private org.swarmforge.core.genetics.HaplodiploidGenome haplodiploidGenome;
    private transient org.swarmforge.core.species.Species species;

    private AiState state = AiState.IDLE;
    private ResourceType carriedResourceType = null;

    private transient Action cachedAction = null;
    private long lastDecisionTick = -100;
    private int decisionInterval = 6;

    public Action getCachedAction() { return cachedAction; }
    public void setCachedAction(Action action) { this.cachedAction = action; }
    public long getLastDecisionTick() { return lastDecisionTick; }
    public void setLastDecisionTick(long tick) { this.lastDecisionTick = tick; }
    public int getDecisionInterval() { return decisionInterval; }
    public void setDecisionInterval(int interval) { this.decisionInterval = Math.max(1, interval); }

    public int getDynamicDecisionInterval() {
        if (getHealth() < maxHealth * 0.5f || state == AiState.ATTACKING || state == AiState.FLEEING) return 1;
        if (state == AiState.RESTING || state == AiState.IDLE) return 20;
        return decisionInterval;
    }

    public int getPackedStateFlags() {
        int flags = 0;
        if (isAlive()) flags |= 1;
        if (carriedResourceType != null) flags |= 2;
        if (climbingTree) flags |= 4;
        return flags;
    }

    private float maxHealth = 100f;
    private float attackDamage = 5f;
    private float defense = 0f;

    // ==========================================
    // Modular Biological Traits (Lazily allocated on first access: 0 heap overhead per ant by default)
    // ==========================================
    private org.swarmforge.core.domain.traits.ChcProfileTrait chcTrait;
    private org.swarmforge.core.domain.traits.SocialCropTrait socialCropTrait;
    private org.swarmforge.core.domain.traits.TandemRunningTrait tandemTrait;
    private org.swarmforge.core.domain.traits.PathIntegrationTrait pathIntegrationTrait;
    private org.swarmforge.core.domain.traits.ChemicalDefenseTrait chemicalDefenseTrait;
    private org.swarmforge.core.domain.traits.CircadianClockTrait circadianTrait;
    IndividualSpecializedLotsTrait lotsTrait;
    IndividualEthologyWave1Trait wave1Trait;
    IndividualEthologyWave2Trait wave2Trait;
    IndividualEthologyWave3Trait wave3Trait;

    @Override public Individual asIndividual() { return this; }
    @Override public IndividualSpecializedLotsTrait getLotsTrait() { return lotsTrait != null ? lotsTrait : (lotsTrait = new IndividualSpecializedLotsTrait()); }
    @Override public IndividualEthologyWave1Trait getWave1Trait() { return wave1Trait != null ? wave1Trait : (wave1Trait = new IndividualEthologyWave1Trait()); }
    @Override public IndividualEthologyWave2Trait getWave2Trait() { return wave2Trait != null ? wave2Trait : (wave2Trait = new IndividualEthologyWave2Trait()); }
    @Override public IndividualEthologyWave3Trait getWave3Trait() { return wave3Trait != null ? wave3Trait : (wave3Trait = new IndividualEthologyWave3Trait()); }

    public org.swarmforge.core.domain.traits.ChcProfileTrait getChcTrait() { return chcTrait != null ? chcTrait : (chcTrait = new org.swarmforge.core.domain.traits.ChcProfileTrait()); }
    public org.swarmforge.core.domain.traits.SocialCropTrait getSocialCropTrait() { return socialCropTrait != null ? socialCropTrait : (socialCropTrait = new org.swarmforge.core.domain.traits.SocialCropTrait()); }
    public org.swarmforge.core.domain.traits.TandemRunningTrait getTandemTrait() { return tandemTrait != null ? tandemTrait : (tandemTrait = new org.swarmforge.core.domain.traits.TandemRunningTrait()); }
    public org.swarmforge.core.domain.traits.PathIntegrationTrait getPathIntegrationTrait() { return pathIntegrationTrait != null ? pathIntegrationTrait : (pathIntegrationTrait = new org.swarmforge.core.domain.traits.PathIntegrationTrait()); }
    public org.swarmforge.core.domain.traits.ChemicalDefenseTrait getChemicalDefenseTrait() { return chemicalDefenseTrait != null ? chemicalDefenseTrait : (chemicalDefenseTrait = new org.swarmforge.core.domain.traits.ChemicalDefenseTrait()); }
    public org.swarmforge.core.domain.traits.CircadianClockTrait getCircadianTrait() { return circadianTrait != null ? circadianTrait : (circadianTrait = new org.swarmforge.core.domain.traits.CircadianClockTrait()); }
    boolean hasChemicalDefenseTrait() { return chemicalDefenseTrait != null; }
    boolean hasCircadianTrait() { return circadianTrait != null; }
    boolean hasLotsTrait() { return lotsTrait != null; }

    public enum TandemRole { NONE, LEADER, FOLLOWER }

    public void setClimbingTree(boolean climbing) { this.climbingTree = climbing; }

    public boolean isClimbingTree() { return climbingTree; }
    public float getTreeClimbHeight() { return treeClimbHeight; }
    public void climbTree(float targetHeight) {
        this.climbingTree = true;
        this.treeClimbHeight = Math.max(0.0f, targetHeight);
        setZ(Math.max(getZ(), this.treeClimbHeight));
    }
    public void descendTree() {
        this.climbingTree = false;
        setZ(Math.max(0.0f, getZ() - this.treeClimbHeight));
        this.treeClimbHeight = 0.0f;
    }

    public boolean harvestPlant(org.swarmforge.core.world.VegetationSystem.Plant plant) {
        return IndividualActionAndPhysiologyHelper.harvestPlant(this, plant);
    }

    public enum AiState {
        IDLE, WANDER, FORAGE, RETURN_HOME, FLEE, FLEEING, ATTACKING, RESTING, TEND_BROOD, PATROL, DIG, EVACUATE_FLOOD, RESCUE_DIGGING
    }
    public enum Caste { QUEEN, MALE, WORKER, SOLDIER, NURSE, FORAGER }
    public enum CarriedItem { NONE, FOOD, WATER, EARTH, BROOD, DEAD_ANT }
    public enum LifeStage { EGG, LARVA, PUPA, ADULT }
    public enum Job { NONE, NURSE, BUILDER, FORAGER, GUARD, UNDERTAKER, DANCING, IDLE }

    public Job getJob() { return job; }
    public void setJob(Job job) { this.job = job; }

    public void updateJobByAge() {
        if (caste == Caste.WORKER || caste == Caste.FORAGER || caste == Caste.NURSE) {
            float curAge = getAgeInSeconds();
            if (curAge < 300.0f) this.job = Job.NURSE;
            else if (curAge < 1000.0f) this.job = Job.GUARD;
            else this.job = Job.FORAGER;
        }
    }

    private CasteTemplate casteTemplate;

    public Individual(UUID colonyId, Caste caste) {
        this(colonyId, caste, 0f, 0f, 0f);
    }

    public Individual(UUID colonyId, Caste caste, float x, float y, float z) {
        this(null, INDIVIDUAL_NUMBER_GENERATOR.getAndIncrement(), colonyId, caste, x, y, z);
    }

    public Individual(UUID id, long individualNumber, UUID colonyId, Caste caste, float x, float y, float z) {
        this.individualNumber = individualNumber > 0 ? individualNumber : INDIVIDUAL_NUMBER_GENERATOR.getAndIncrement();
        this.id = id != null ? id : new UUID(colonyId != null ? colonyId.getMostSignificantBits() ^ this.individualNumber : this.individualNumber, this.individualNumber);
        this.colonyId = colonyId;
        this.caste = caste;
        this.x = x;
        this.y = y;
        this.z = z;
        this.homeX = x;
        this.homeY = y;
        this.homeZ = z;
        this.alive = true;
        this.energy = 100f;
        this.maxEnergy = 100f;
        this.hunger = 0f;
        this.thirst = 0f;
        this.fatigue = 0f;
        applyBiologicalCasteStats();
    }

    public Individual(UUID colonyId, CasteTemplate template, float x, float y, float z) {
        this(colonyId, Caste.WORKER, x, y, z);
        this.casteTemplate = template;
        applyBiologicalCasteStats();
    }

    public CasteTemplate getCasteTemplate() { return casteTemplate; }
    public void setCasteTemplate(CasteTemplate casteTemplate) {
        this.casteTemplate = casteTemplate;
        applyBiologicalCasteStats();
    }

    public void applyBiologicalCasteStats() {
        IndividualActionAndPhysiologyHelper.applyBiologicalCasteStats(this);
    }

    @Override
    public float getHunger() { return (cogStore != null && dodSlot >= 0) ? cogStore.hunger[dodSlot] : hunger; }
    public float getThirst() { return (cogStore != null && dodSlot >= 0) ? cogStore.thirst[dodSlot] : thirst; }
    public float getFatigue() { return fatigue; }
    public void setFatigue(float fatigue) { this.fatigue = Math.max(0f, fatigue); }

    public boolean canFly() {
        if (casteTemplate != null && (casteTemplate.isCanFly() || casteTemplate.canFly())) return true;
        if (species != null && species.isWorkersCanFly()) return true;
        return caste == Caste.QUEEN || caste == Caste.MALE;
    }

    public float getWalkingSpeed() { return IndividualActionAndPhysiologyHelper.getWalkingSpeed(this); }
    public float getRunningSpeed() { return IndividualActionAndPhysiologyHelper.getRunningSpeed(this); }
    public float getFlyingSpeed() { return IndividualActionAndPhysiologyHelper.getFlyingSpeed(this); }

    public float getSurfaceElevation() {
        if (this.colonyId != null) {
            Colony col = org.swarmforge.core.ecs.ColonyRegistry.getColony(this.colonyId);
            if (col != null && col.getTerrarium() != null) {
                return col.getTerrarium().getSurfaceElevation(getX(), getY());
            }
        }
        return 16.0f;
    }

    public float getCurrentMovementSpeed() {
        if (canFly() && z > getSurfaceElevation() + 0.1f) return getFlyingSpeed();
        if (state == AiState.FLEE || state == AiState.FLEEING || state == AiState.ATTACKING) return getRunningSpeed();
        return getWalkingSpeed();
    }

    public float getEffectiveMetabolismRate() {
        return IndividualActionAndPhysiologyHelper.getEffectiveMetabolismRate(this);
    }

    public float getPayloadCapacity() {
        return IndividualActionAndPhysiologyHelper.getPayloadCapacity(this);
    }

    public float getVisionDistance() {
        return IndividualActionAndPhysiologyHelper.getVisionDistance(this);
    }

    public void fly3D(float targetX, float targetY, float targetZ, float speedParam) {
        IndividualActionAndPhysiologyHelper.fly3D(this, targetX, targetY, targetZ, speedParam);
    }

    private float ambientTemperatureC = 24.0f;
    private float ambientHumidityPercent = 80.0f;

    public float getAmbientTemperatureC() { return ambientTemperatureC; }
    public void setAmbientTemperatureC(float tempC) { this.ambientTemperatureC = tempC; }
    public float getAmbientHumidityPercent() { return ambientHumidityPercent; }
    public void setAmbientHumidityPercent(float humidity) { this.ambientHumidityPercent = humidity; }
    public float getHumidity() { return ambientHumidityPercent; }

    public float getQ10ThermalFactor() {
        return IndividualActionAndPhysiologyHelper.getQ10ThermalFactor(this);
    }

    public float getAttackDamage() {
        return IndividualActionAndPhysiologyHelper.getAttackDamage(this);
    }

    public void move(float speedMult) {
        IndividualActionAndPhysiologyHelper.move(this, speedMult);
    }

    public void turnTowards(float targetHeading, float turnRate) {
        IndividualActionAndPhysiologyHelper.turnTowards(this, targetHeading, turnRate);
    }

    public void incrementAge() { advanceAge(1.0f); }
    public void tick() { tick(org.swarmforge.core.util.SimulationTimeConverter.STEP_60HZ_SECONDS); }
    public void tick(float deltaSeconds) { IndividualActionAndPhysiologyHelper.tick(this, deltaSeconds); }

    private float juvenileHormone = 0.1f;
    private float octopamine = 0.5f;
    private float ecdysone = 0.2f;

    public float getJuvenileHormone() { return juvenileHormone; }
    public void setJuvenileHormone(float jh) { this.juvenileHormone = Math.max(0f, Math.min(1f, jh)); }
    public float getOctopamine() { return octopamine; }
    public void setOctopamine(float oct) { this.octopamine = Math.max(0f, Math.min(1f, oct)); }
    public float getEcdysone() { return ecdysone; }
    public void setEcdysone(float ecd) { this.ecdysone = Math.max(0f, Math.min(1f, ecd)); }

    private float mandibleWear = 0.0f;
    public float getMandibleWear() { return mandibleWear; }

    public UUID getId() { return id; }
    public UUID getColonyId() { return colonyId; }
    public Caste getCaste() { return caste; }
    public void setCaste(Caste caste) { this.caste = caste; if (dodStore != null && dodSlot >= 0 && caste != null) dodStore.caste[dodSlot] = (byte) caste.ordinal(); }
    public float getX() { return (dodStore != null && dodSlot >= 0) ? dodStore.posX[dodSlot] : x; }
    public float getY() { return (dodStore != null && dodSlot >= 0) ? dodStore.posY[dodSlot] : y; }
    public float getZ() { return (dodStore != null && dodSlot >= 0) ? dodStore.posZ[dodSlot] : z; }
    public float getHeading() { return (dodStore != null && dodSlot >= 0) ? dodStore.heading[dodSlot] : heading; }
    public float getHealth() { return (dodStore != null && dodSlot >= 0) ? dodStore.health[dodSlot] : health; }
    public float getEnergy() { return (dodStore != null && dodSlot >= 0) ? dodStore.energy[dodSlot] : energy; }
    public float getMaxEnergy() { return maxEnergy; }
    public float getAge() { return (cogStore != null && dodSlot >= 0) ? cogStore.ageInSeconds[dodSlot] : ageInSeconds; }
    public void setAge(float ageInSeconds) { float v = Math.max(0f, ageInSeconds); if (cogStore != null && dodSlot >= 0) cogStore.ageInSeconds[dodSlot] = v; else this.ageInSeconds = v; }
    public float getAgeInSeconds() { return (cogStore != null && dodSlot >= 0) ? cogStore.ageInSeconds[dodSlot] : ageInSeconds; }
    public void setAgeInSeconds(float ageInSeconds) { float v = Math.max(0f, ageInSeconds); if (cogStore != null && dodSlot >= 0) cogStore.ageInSeconds[dodSlot] = v; else this.ageInSeconds = v; }

    public float getMaxLifespan() { return IndividualActionAndPhysiologyHelper.getMaxLifespan(this); }

    public boolean isAlive() { return (dodStore != null && dodSlot >= 0) ? (dodStore.alive[dodSlot] != 0) : alive; }
    public CarriedItem getCarriedItem() { return carriedItem; }
    public float getHomeX() { return (cogStore != null && dodSlot >= 0) ? cogStore.homeX[dodSlot] : homeX; }
    public float getHomeY() { return (cogStore != null && dodSlot >= 0) ? cogStore.homeY[dodSlot] : homeY; }
    public float getHomeZ() { return (cogStore != null && dodSlot >= 0) ? cogStore.homeZ[dodSlot] : homeZ; }
    public void setHomePosition(float homeX, float homeY, float homeZ) { if (cogStore != null && dodSlot >= 0) { cogStore.homeX[dodSlot] = homeX; cogStore.homeY[dodSlot] = homeY; cogStore.homeZ[dodSlot] = homeZ; } else { this.homeX = homeX; this.homeY = homeY; this.homeZ = homeZ; } }

    @Override
    public boolean isAtNest() { return (Math.abs(getX() - getHomeX()) < 2.0 && Math.abs(getY() - getHomeY()) < 2.0); }
    @Override
    public float getEnergyLevel() { return maxEnergy > 0.0f ? (getEnergy() / maxEnergy) : 0.0f; }
    @Override
    public boolean isSoldier() { return caste == Caste.SOLDIER; }
    @Override
    public boolean isQueen() { return caste == Caste.QUEEN; }
    @Override
    public boolean isNurse() { return caste == Caste.NURSE; }
    @Override
    public boolean isDrone() { return caste == Caste.MALE; }
    @Override
    public java.util.Set<ResourceType> getForagingTypes() { return (species != null) ? species.getForagingTypes() : java.util.Set.of(ResourceType.SEED); }
    @Override
    public String getAgentId() { return id.toString(); }
    public boolean isCarryingFood() { return carriedItem == CarriedItem.FOOD; }

    public void setPosition(float x, float y, float z) { if (dodStore != null && dodSlot >= 0) { dodStore.posX[dodSlot] = x; dodStore.posY[dodSlot] = y; dodStore.posZ[dodSlot] = z; } else { this.x = x; this.y = y; this.z = z; } }
    public void setX(float x) { if (dodStore != null && dodSlot >= 0) dodStore.posX[dodSlot] = x; else this.x = x; }
    public void setY(float y) { if (dodStore != null && dodSlot >= 0) dodStore.posY[dodSlot] = y; else this.y = y; }
    public void setZ(float z) { if (dodStore != null && dodSlot >= 0) dodStore.posZ[dodSlot] = z; else this.z = z; }
    public void setHeading(float heading) { if (dodStore != null && dodSlot >= 0) dodStore.heading[dodSlot] = heading; else this.heading = heading; }
    public void setHealth(float health) { float h = Math.max(0, Math.min(100, health)); if (dodStore != null && dodSlot >= 0) dodStore.health[dodSlot] = h; else this.health = h; if (h <= 0 && isAlive()) die("Lethal Injuries / Physical Trauma"); }
    public void setEnergy(float energy) { float e = Math.max(0, Math.min(maxEnergy, energy)); if (dodStore != null && dodSlot >= 0) dodStore.energy[dodSlot] = e; else this.energy = e; }
    public void setMaxEnergy(float maxEnergy) { this.maxEnergy = maxEnergy; }
    public void setHunger(float hunger) { float v = Math.max(0, Math.min(100, hunger)); if (cogStore != null && dodSlot >= 0) cogStore.hunger[dodSlot] = v; else this.hunger = v; }
    public void setThirst(float thirst) { float v = Math.max(0, Math.min(100, thirst)); if (cogStore != null && dodSlot >= 0) cogStore.thirst[dodSlot] = v; else this.thirst = v; }

    public void setCarriedItem(CarriedItem item) {
        this.carriedItem = item;
        if (item == CarriedItem.NONE) this.carriedResourceType = null;
    }

    public ResourceType getCarriedResourceType() { return carriedResourceType; }
    public void setCarriedResourceType(ResourceType type) { this.carriedResourceType = type; }
    public org.swarmforge.core.behavior.ReasoningArchitecture getBrain() { return brain; }
    public void setBrain(org.swarmforge.core.behavior.ReasoningArchitecture brain) { this.brain = brain; }
    public void dropFood() { if (carriedItem == CarriedItem.FOOD) carriedItem = CarriedItem.NONE; }
    public void setReasoningArchitecture(org.swarmforge.core.behavior.ReasoningArchitecture reasoningArchitecture) { this.brain = reasoningArchitecture; }
    public org.swarmforge.core.behavior.ReasoningArchitecture getReasoningArchitecture() { return brain; }
    public AiState getState() { return state; }
    public void setState(AiState state) { this.state = state; }

    private java.util.Random random;
    public void setRandom(java.util.Random random) { this.random = random; }
    public java.util.Random getRandom() {
        if (random != null) return random;
        long seed = (individualNumber > 0 ? (individualNumber * 31L + 1337L) : (id != null ? id.getLeastSignificantBits() : 1337L));
        this.random = new java.util.Random(seed);
        return this.random;
    }

    public org.swarmforge.core.species.Species getSpecies() { return species; }
    public void setSpecies(org.swarmforge.core.species.Species species) {
        this.species = species;
        applyBiologicalCasteStats();
    }

    public LifeStage getLifeStage() { return lifeStage; }
    public void setLifeStage(LifeStage lifeStage) { this.lifeStage = lifeStage; if (cogStore != null && dodSlot >= 0 && lifeStage != null) cogStore.lifeStage[dodSlot] = (byte) lifeStage.ordinal(); }
    public float getMaturationThreshold() { return maturationThreshold; }
    public void setMaturationThreshold(float maturationThreshold) { this.maturationThreshold = maturationThreshold; }
    public void setAttackDamage(float attackDamage) { this.attackDamage = attackDamage; }
    public void setDefense(float defense) { this.defense = defense; }

    // Package-private internal accessors for IndividualActionAndPhysiologyHelper and traits
    void setColonyIdInternal(UUID id) { this.colonyId = id; }
    void setHealthDirect(float h) { if (dodStore != null && dodSlot >= 0) dodStore.health[dodSlot] = h; else this.health = h; }
    void advanceAge(float deltaSeconds) { if (cogStore != null && dodSlot >= 0) cogStore.ageInSeconds[dodSlot] += deltaSeconds; else this.ageInSeconds += deltaSeconds; }
    void consumeEnergyDirect(float amt) { if (dodStore != null && dodSlot >= 0) dodStore.energy[dodSlot] -= amt; else this.energy -= amt; }
    void addHungerDirect(float amt) { if (cogStore != null && dodSlot >= 0) cogStore.hunger[dodSlot] += amt; else this.hunger += amt; }
    void addThirstDirect(float amt) { if (cogStore != null && dodSlot >= 0) cogStore.thirst[dodSlot] += amt; else this.thirst += amt; }
    void advanceMandibleWear(float amt) { this.mandibleWear = Math.min(1.0f, this.mandibleWear + amt); }
    float getBaseAttackDamage() { return this.attackDamage; }
    float getDefense() { return this.defense; }

    public boolean takeDamage(float amount) { return takeDamage(amount, "Physical Trauma / Damage"); }
    public boolean takeDamage(float amount, String cause) { return IndividualActionAndPhysiologyHelper.takeDamage(this, amount, cause); }
    public void heal(float amount) { if (isAlive()) setHealthDirect(Math.min(100f, getHealth() + amount)); }

    public ActionResult executeAction(Action action, Colony colony) {
        return IndividualActionAndPhysiologyHelper.executeAction(this, action, colony);
    }

    public Personality getPersonality() { return personality; }
    public void setPersonality(Personality p) { this.personality = p; }
    public Genome getGenome() { return genome != null ? genome : (haplodiploidGenome != null ? Genome.fromHaplodiploid(haplodiploidGenome) : null); }
    public void setGenome(Genome g) { this.genome = g; }
    public org.swarmforge.core.genetics.HaplodiploidGenome getHaplodiploidGenome() { return haplodiploidGenome; }
    public void setHaplodiploidGenome(org.swarmforge.core.genetics.HaplodiploidGenome g) { this.haplodiploidGenome = g; }

    public void initializeGenetics(java.util.Random rng) { IndividualActionAndPhysiologyHelper.inheritGenetics(this, null, null, rng); }
    public void inheritGenetics(Individual parent1, Individual parent2, java.util.Random rng) { IndividualActionAndPhysiologyHelper.inheritGenetics(this, parent1, parent2, rng); }

    public void update(org.swarmforge.core.structure.ConstructionManager constructionManager, float deltaSeconds) {
        if (!isAlive() || lifeStage != LifeStage.ADULT) return;
        IndividualActionAndPhysiologyHelper.jobUpdate(this, constructionManager);
        tick(deltaSeconds);
    }

    public void update(org.swarmforge.core.structure.ConstructionManager constructionManager) { update(constructionManager, org.swarmforge.core.util.SimulationTimeConverter.STEP_60HZ_SECONDS); }

    public static String formatCasteFr(Caste c) {
        if (c == null) return "Individu";
        return switch (c) {
            case QUEEN -> "Reine";
            case SOLDIER -> "Soldat";
            case MALE -> "Mâle";
            default -> "Ouvrière";
        };
    }

    public void takeDamage(float amount, Individual attacker) { IndividualActionAndPhysiologyHelper.takeDamageFromAttacker(this, amount, attacker); }

    public void die() { die(this.causeOfDeath != null && !"Inconnue".equals(this.causeOfDeath) ? this.causeOfDeath : "Old Age / Natural Exhaustion"); }

    public void die(String cause) {
        this.alive = false;
        if (dodStore != null && dodSlot >= 0) dodStore.despawnSlot(dodSlot);
        if (this.causeOfDeath == null || "Inconnue".equals(this.causeOfDeath) || "UNKNOWN".equalsIgnoreCase(this.causeOfDeath)) {
            this.causeOfDeath = (cause != null && !cause.isBlank()) ? cause : "Old Age / Natural Exhaustion";
        }
    }

    public String getCauseOfDeath() {
        if (this.causeOfDeath == null || "Inconnue".equals(this.causeOfDeath) || "UNKNOWN".equalsIgnoreCase(this.causeOfDeath)) {
            return "Old Age / Natural Exhaustion";
        }
        return causeOfDeath;
    }

    public float getMaxHealth() { return maxHealth; }
    public void setMaxHealth(float maxHealth) { this.maxHealth = maxHealth; }

    public SensorySample sampleSensoryEnvironment(Terrarium terrarium, org.swarmforge.core.world.WeatherSystem weather) {
        return IndividualActionAndPhysiologyHelper.sampleSensoryEnvironment(this, terrarium, weather);
    }

    public record SensorySample(
        float temperatureCelsius, float humidityRelative, float co2Ppm, float lightLux,
        float geomagIntensityMicrotesla, float vibrationDb, float electricFieldVoltsPerMeter, float solarAzimuthRad
    ) {}

    public String getActiveBehaviorsSummary() {
        return IndividualActionAndPhysiologyHelper.getActiveBehaviorsSummary(this.species);
    }
}
