/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.swarmforge.core.species.Species;

/**
 * Represents a colony of eusocial insects.
 * Manages all individuals and colony-level resources.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class Colony implements Serializable {
    private static final long serialVersionUID = 1L;

    private final UUID id;
    private final String speciesName;
    private final Map<UUID, Integer> uuidToEntityId = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<Integer, EntityTraitBundle> sparseTraits = new java.util.concurrent.ConcurrentHashMap<>();

    // Colony location (nest entrance)
    private float nestX, nestY, nestZ;

    // Resource Manager
    private final ColonyResourceManager resourceManager = new ColonyResourceManager();

    private transient Species species; // Re-inject on load via speciesName

    // Statistics
    private int totalBorn;
    private int totalDied;

    private final ColonyStatistics statistics = new ColonyStatistics();
    private transient final org.swarmforge.core.simulation.TunnelNetwork tunnelNetwork;
    private transient final org.swarmforge.core.simulation.FungusGarden fungusGarden;
    private transient final org.swarmforge.core.structure.Nest nest;
    private transient final org.swarmforge.core.diplomacy.DiplomacyManager diplomacyManager;
    private transient final org.swarmforge.core.epidemiology.SocialImmunityManager socialImmunityManager;
    private transient final org.swarmforge.core.structure.physics.PassiveVentilationEngine ventilationEngine;
    private transient final org.swarmforge.core.structure.physics.StructuralStabilityAnalyzer stabilityAnalyzer;
    private transient final org.swarmforge.core.engine.CompactDodEntityBuffer dodBuffer = new org.swarmforge.core.engine.CompactDodEntityBuffer(256);
    private transient final org.swarmforge.core.engine.DodCognitiveStateBuffer cognitiveBuffer = new org.swarmforge.core.engine.DodCognitiveStateBuffer(256);
    private transient final org.swarmforge.core.engine.DodEntityMetadataBuffer metadataBuffer = new org.swarmforge.core.engine.DodEntityMetadataBuffer(256);
    private final Map<UUID, org.swarmforge.core.epidemiology.IndividualInfection> infectionRegistry = new java.util.concurrent.ConcurrentHashMap<>();
    private transient Random random;

    public void setRandom(Random random) {
        this.random = random;
    }

    public Random getRandom() {
        if (this.random != null) {
            return this.random;
        }
        long seed = id != null ? id.getLeastSignificantBits() : 1337L;
        this.random = new Random(seed);
        return this.random;
    }

    public Colony(Species species, Terrarium terrarium) {
        this(species, terrarium.getWidth() / 2f, terrarium.getHeight() / 2f,
                terrarium.getSurfaceElevation(terrarium.getWidth() / 2f, terrarium.getHeight() / 2f));
        setTerrarium(terrarium);
    }

    public Colony(Species species, float x, float y, float z) {
        this(deriveColonyId(species, x, y, z), species, x, y, z);
    }

    private static UUID deriveColonyId(Species species, float x, float y, float z) {
        long specHash = (species != null && species.getScientificName() != null) ? species.getScientificName().hashCode() : 1337L;
        long coordHash = ((long) Float.floatToIntBits(x) << 32) ^ ((long) Float.floatToIntBits(y) * 31L + Float.floatToIntBits(z) * 7L);
        return new UUID(specHash, coordHash);
    }

    public Colony(UUID explicitId, Species species, float x, float y, float z) {
        this.id = explicitId != null ? explicitId : deriveColonyId(species, x, y, z);
        this.random = new Random(this.id.getLeastSignificantBits());
        this.species = species;
        this.speciesName = species != null ? species.getScientificName() : "UnknownSpecies";
        this.nestX = x;
        this.nestY = y;
        this.nestZ = z;
        this.tunnelNetwork = new org.swarmforge.core.simulation.TunnelNetwork(this);
        this.nest = new org.swarmforge.core.structure.Nest(
                new org.swarmforge.core.structure.physics.NestVoxelGrid(16, 16, 16, getResolvedNestType()),
                x, y, z);
        this.diplomacyManager = new org.swarmforge.core.diplomacy.DiplomacyManager(this.id);
        this.socialImmunityManager = new org.swarmforge.core.epidemiology.SocialImmunityManager(nestX + 10.0f, nestY + 10.0f, 0.0f);
        this.ventilationEngine = new org.swarmforge.core.structure.physics.PassiveVentilationEngine();
        this.stabilityAnalyzer = new org.swarmforge.core.structure.physics.StructuralStabilityAnalyzer();

        // Synchronize unified Nest (topology + 3D physics voxel grid) from canonical TunnelNetwork
        this.tunnelNetwork.syncToNest(this.nest);
        this.nest.syncVoxelGeometry(this.tunnelNetwork);

        // Initialize Fungus Garden if this is a leafcutter species
        if ((species != null && species.canFarmFungus()) || (speciesName != null && (speciesName.toLowerCase().contains("atta") || speciesName.toLowerCase().contains("acromyrmex")))) {
            this.fungusGarden = new org.swarmforge.core.simulation.FungusGarden(this);
        } else {
            this.fungusGarden = null;
        }

        bootstrapDefaultResources();
    }

    public org.swarmforge.core.structure.physics.NestType getResolvedNestType() {
        return ColonyNestArchitectureResolver.resolveNestType(species, speciesName);
    }

    public float getDynamicQueenChamberDepth() {
        return ColonyNestArchitectureResolver.calculateDynamicQueenChamberDepth(species, speciesName, nestZ);
    }

    private int age = 0;

    public int getAgeInTicks() {
        return age;
    }

    public float getTotalBiomass() {
        return resourceManager.calculateTotalBiomass(dodBuffer.getCount());
    }

    private float mapWidth = 64.0f;
    private float mapHeight = 64.0f;

    public void setMapBounds(float width, float height) {
        this.mapWidth = width;
        this.mapHeight = height;
    }

    public void setMapBounds(int width, int height) {
        setMapBounds((float) width, (float) height);
    }

    public float getMapWidth() { return mapWidth; }
    public float getMapHeight() { return mapHeight; }

    private transient Terrarium terrarium;

    public void setTerrarium(Terrarium terrarium) {
        this.terrarium = terrarium;
        if (terrarium != null) {
            this.mapWidth = terrarium.getWidth();
            this.mapHeight = terrarium.getHeight();
        }
    }

    public Terrarium getTerrarium() {
        return terrarium;
    }

    public float getSurfaceZAt(float x, float y) {
        if (terrarium != null) {
            return terrarium.getSurfaceElevation(x, y);
        }
        return nestZ;
    }

    private final ColonyDemographicsSpawner demographicsSpawner = new ColonyDemographicsSpawner(this);

    public ColonyDemographicsSpawner getDemographicsSpawner() {
        return demographicsSpawner;
    }

    public void applyGaussianAge(EntityRef ind, boolean isFoundingQueen) {
        demographicsSpawner.applyGaussianAge(ind, isFoundingQueen);
    }

    public void applyGaussianHealth(EntityRef ind, boolean isFoundingQueen) {
        demographicsSpawner.applyGaussianHealth(ind, isFoundingQueen);
    }

    public List<EntityRef> createQueens(int count) { return demographicsSpawner.createQueens(count); }
    public List<EntityRef> createQueens(int count, boolean applyAgeDistribution) { return demographicsSpawner.createQueens(count, applyAgeDistribution); }
    public double calculateSurfaceActivityRatio(int dayOfYear, float hourOfDay, float ambientTemp, double latitude) { return demographicsSpawner.calculateSurfaceActivityRatio(dayOfYear, hourOfDay, ambientTemp, latitude); }
    public double calculateSurfaceActivityRatio(int dayOfYear, float hourOfDay, float ambientTemp) { return demographicsSpawner.calculateSurfaceActivityRatio(dayOfYear, hourOfDay, ambientTemp); }
    public float[] getSpawningCoordinates(Caste caste, Job job, int index) { return demographicsSpawner.getSpawningCoordinates(caste, job, index); }
    public float[] getSpawningCoordinates(Caste caste, Job job, int index, int dayOfYear, float hourOfDay, float ambientTemp) { return demographicsSpawner.getSpawningCoordinates(caste, job, index, dayOfYear, hourOfDay, ambientTemp); }
    public int calculateSubterraneanCapacity() { return demographicsSpawner.calculateSubterraneanCapacity(); }
    public List<EntityRef> createWorkers(int count) { return demographicsSpawner.createWorkers(count); }
    public List<EntityRef> createWorkers(int count, boolean applyAgeDistribution) { return demographicsSpawner.createWorkers(count, applyAgeDistribution); }
    public List<EntityRef> createSoldiers(int count) { return demographicsSpawner.createSoldiers(count); }
    public List<EntityRef> createSoldiers(int count, boolean applyAgeDistribution) { return demographicsSpawner.createSoldiers(count, applyAgeDistribution); }
    public List<EntityRef> createMales(int count) { return demographicsSpawner.createMales(count); }
    public List<EntityRef> createMales(int count, boolean applyAgeDistribution) { return demographicsSpawner.createMales(count, applyAgeDistribution); }
    public List<EntityRef> createBrood(int count) { return demographicsSpawner.createBrood(count); }
    public List<EntityRef> createBrood(int count, boolean applyAgeDistribution) { return demographicsSpawner.createBrood(count, applyAgeDistribution); }
    public EntityRef spawnUnit(CasteTemplate template) { return demographicsSpawner.spawnUnit(template); }

    public ColonyResourceManager getResourceManager() {
        return resourceManager;
    }

    public float getProteinStored() { return resourceManager.getProteinStored(); }
    public void setProteinStored(float v) { resourceManager.setProteinStored(v); }
    public void addProtein(float v) { resourceManager.addProtein(v); }
    public float getCarbohydrateStored() { return resourceManager.getCarbohydrateStored(); }
    public void setCarbohydrateStored(float v) { resourceManager.setCarbohydrateStored(v); }
    public float getSugarStored() { return resourceManager.getSugarStored(); }
    public void setSugarStored(float v) { resourceManager.setSugarStored(v); }
    public void addCarbohydrate(float v) { resourceManager.addCarbohydrate(v); }
    public float getWaterStored() { return resourceManager.getWaterStored(); }
    public void setWaterStored(float v) { resourceManager.setWaterStored(v); }

    // Listeners
    @com.fasterxml.jackson.annotation.JsonIgnore
    private transient List<ColonyListener> listeners = new CopyOnWriteArrayList<>();

    private List<ColonyListener> getListeners() {
        if (listeners == null) {
            listeners = new CopyOnWriteArrayList<>();
        }
        return listeners;
    }

    public void addListener(ColonyListener listener) {
        if (listener != null) {
            getListeners().add(listener);
        }
    }

    public void removeListener(ColonyListener listener) {
        if (listener != null) {
            getListeners().remove(listener);
        }
    }

    public EntityRef createQueen() {
        List<EntityRef> list = createQueens(1);
        return list.isEmpty() ? null : list.get(0);
    }

    public EntityRef createWorker() {
        List<EntityRef> list = createWorkers(1);
        return list.isEmpty() ? null : list.get(0);
    }

    public EntityRef createSoldier() {
        List<EntityRef> list = createSoldiers(1);
        return list.isEmpty() ? null : list.get(0);
    }

    public EntityRef createMale() {
        List<EntityRef> list = createMales(1);
        return list.isEmpty() ? null : list.get(0);
    }

    void incrementTotalBorn() { this.totalBorn++; }
    void addTotalBorn(int count) { this.totalBorn += count; }
    void addTotalDied(int count) { this.totalDied += count; }
    void registerEntityUuid(UUID uuid, int entityId) { if (uuid != null) uuidToEntityId.put(uuid, entityId); }
    void unregisterEntity(UUID uuid, int entityId) { if (uuid != null) uuidToEntityId.remove(uuid); sparseTraits.remove(entityId); }
    EntityTraitBundle getOrCreateTraits(int entityId) { return sparseTraits.computeIfAbsent(entityId, k -> new EntityTraitBundle()); }
    EntityTraitBundle getTraitsIfPresent(int entityId) { return sparseTraits.get(entityId); }

    /** Spawns a new entity directly into the colony's contiguous SoA buffers (pure DOD). */
    public EntityRef spawnEntity(Caste caste, Job job, float x, float y, float z) {
        return ColonyPopulationHelper.spawnEntity(this, null, 0L, caste, job, x, y, z, getListeners());
    }

    /** Spawns a new entity with explicit UUID and number directly into the colony's SoA buffers. */
    public EntityRef spawnEntity(UUID explicitId, long explicitNumber, Caste caste, Job job, float x, float y, float z) {
        return ColonyPopulationHelper.spawnEntity(this, explicitId, explicitNumber, caste, job, x, y, z, getListeners());
    }

    /** Resolves an entity by its UUID in O(1) via the colony's UUID-to-entityId index. */
    public EntityRef findEntity(UUID entityUuid) {
        if (entityUuid == null) return null;
        Integer eid = uuidToEntityId.get(entityUuid);
        return (eid != null && dodBuffer.resolveSlot(eid) >= 0) ? new EntityRef(this, eid) : null;
    }

    /** Returns an {@link EntityRef} for a dense SoA slot index in O(1). */
    public EntityRef entityAtSlot(int slot) {
        return (slot >= 0 && slot < dodBuffer.getCount()) ? new EntityRef(this, dodBuffer.slotToEntityId[slot]) : null;
    }

    public int removeDeadIndividuals() {
        return ColonyPopulationHelper.removeDeadEntities(this, getListeners());
    }

    /** Remove an entity (e.g. for cross-terrarium migration) in O(1) via swap-with-last compaction. */
    public boolean removeIndividual(EntityRef entity) {
        return ColonyPopulationHelper.removeEntity(this, entity);
    }

    /** Get count of entities by caste via zero-allocation SoA scan. */
    public int countByCaste(Caste caste) {
        return ColonyCensusTracker.countByCasteSoA(dodBuffer, caste);
    }

    /** Get average age of entities in a specific caste via zero-allocation SoA scan. */
    public float getAverageAgeByCaste(Caste caste) {
        return cognitiveBuffer.averageAgeByCaste(dodBuffer, caste);
    }

    /** Get count of entities in a specific life stage via zero-allocation SoA scan. */
    public int getBroodCountByStage(LifeStage stage) {
        return cognitiveBuffer.countByLifeStage(dodBuffer, stage);
    }

    public void recordDetailedSnapshot(long currentTick, float nestTemp, float nestCo2, float nestO2) {
        ColonyCensusTracker.recordDetailedSnapshot(this, statistics, currentTick, nestTemp, nestCo2, nestO2);
    }

    public org.swarmforge.core.engine.CompactDodEntityBuffer getDodBuffer() { return dodBuffer; }
    public org.swarmforge.core.engine.DodCognitiveStateBuffer getCognitiveBuffer() { return cognitiveBuffer; }
    public org.swarmforge.core.engine.DodEntityMetadataBuffer getMetadataBuffer() { return metadataBuffer; }

    public void syncDodBuffer() {
        ColonyPopulationHelper.syncDodBuffer(this);
    }

    /** Returns live entity handles synthesized from the contiguous SoA buffer. */
    public List<EntityRef> getLivingIndividuals() {
        int n = dodBuffer.getCount();
        List<EntityRef> living = new java.util.ArrayList<>(dodBuffer.getAliveCount());
        for (int s = 0; s < n; s++) {
            if (dodBuffer.alive[s] != 0) living.add(new EntityRef(this, dodBuffer.slotToEntityId[s]));
        }
        return living;
    }

    /** Returns entity handles for all active slots in the contiguous SoA buffer. */
    public List<EntityRef> getIndividuals() {
        return getLivingIndividuals();
    }

    /** Get total living population in O(1) from the live SoA DOD buffer. */
    public int getPopulation() {
        return dodBuffer.getAliveCount();
    }

    /** Check if colony has a living queen via zero-allocation SoA scan. */
    public boolean hasQueen() {
        return ColonyCensusTracker.hasLivingQueenSoA(dodBuffer);
    }

    private String participantName;

    // Getters & Resource Management Delegations
    public UUID getId() { return id; }
    public String getParticipantName() { return participantName; }
    public void setParticipantName(String participantName) { this.participantName = participantName; }
    public String getSpeciesName() { return speciesName; }
    public Species getSpecies() { return species; }
    public float getNestX() { return nestX; }
    public float getNestY() { return nestY; }
    public float getNestZ() { return nestZ; }

    public void setNestPosition(float x, float y, float z) {
        this.nestX = x;
        this.nestY = y;
        this.nestZ = z;
        if (this.nest != null) {
            this.nest.setOrigin(x, y, z);
        }
    }

    private float metabolicRate = 1.0f;

    public float getMetabolicRate() { return metabolicRate; }
    public void setMetabolicRate(float metabolicRate) { this.metabolicRate = Math.max(0.01f, metabolicRate); }
    public float getResourceAmount(ResourceType type) { return resourceManager.getResourceAmount(type); }
    public void setResourceAmount(ResourceType type, float amount) { resourceManager.setResourceAmount(type, amount); }
    public void addResource(ResourceType type, float amount) { resourceManager.addResource(type, amount); }
    public float consumeResource(ResourceType type, float amount) { return resourceManager.consumeResource(type, amount); }
    public float getFoodStored() { return resourceManager.getFoodStored(); }
    public float consumeFood(float amount) { return resourceManager.consumeFood(amount); }
    public void setFoodStored(float food) { resourceManager.setFoodStored(food); }
    public void bootstrapDefaultResources() { resourceManager.bootstrapDefaultResources(species, speciesName, getPopulation()); }
    public int getTotalBorn() { return totalBorn; }
    public int getTotalDied() { return totalDied; }
    public org.swarmforge.core.simulation.TunnelNetwork getTunnelNetwork() { return tunnelNetwork; }
    public ColonyStatistics getStatistics() { return statistics; }
    public org.swarmforge.core.structure.Nest getNest() { return nest; }
    public boolean sendResource(Colony target, ResourceType type, float amount) { return resourceManager.sendResource(this, target, type, amount); }
    public org.swarmforge.core.diplomacy.DiplomacyManager getDiplomacy() { return diplomacyManager; }
    public org.swarmforge.core.diplomacy.DiplomacyManager getDiplomacyManager() { return diplomacyManager; }
    public org.swarmforge.core.simulation.FungusGarden getFungusGarden() { return fungusGarden; }

    private int queenSpermathecaSperm = 50000;

    public int getQueenSpermathecaSperm() { return queenSpermathecaSperm; }

    /**
     * Process internal colony mechanics (Fungus Garden cultivation, Queen egg-laying, ontogeny expansion).
     */
    public void tick() {
        if (fungusGarden != null) {
            fungusGarden.tick();
        }

        if (tunnelNetwork != null && (age % 300 == 0)) {
            tunnelNetwork.checkAndExpandOntogeny(this);
            if (nest != null) {
                nest.syncVoxelGeometry(tunnelNetwork);
            }
        }

        if (hasQueen() && getProteinStored() >= 5.0f && (age % 600 == 0)) {
            float eggCost = 5.0f;
            resourceManager.setProteinStored(resourceManager.getProteinStored() - eggCost);

            Caste eggCaste;
            if (queenSpermathecaSperm > 0) {
                queenSpermathecaSperm--;
                eggCaste = Caste.WORKER;
            } else {
                eggCaste = Caste.MALE;
            }
            demographicsSpawner.layEgg(eggCaste);
        }

        age++;
    }

    private int broodCount = 50;
    private int enslavedPupaeCount = 0;

    public int getBroodCount() { return broodCount; }
    public void decrementBroodCount() { if (broodCount > 0) broodCount--; }
    public void incrementEnslavedPupaeCount() { enslavedPupaeCount++; }
    public int getEnslavedPupaeCount() { return enslavedPupaeCount; }

    public org.swarmforge.core.structure.physics.NestVoxelGrid getNestVoxelGrid() {
        return nest != null ? nest.getVoxelGrid() : null;
    }

    public org.swarmforge.core.epidemiology.SocialImmunityManager getSocialImmunityManager() {
        return socialImmunityManager;
    }

    public org.swarmforge.core.structure.physics.PassiveVentilationEngine getVentilationEngine() {
        return ventilationEngine;
    }

    public org.swarmforge.core.structure.physics.StructuralStabilityAnalyzer getStabilityAnalyzer() {
        return stabilityAnalyzer;
    }

    public Map<UUID, org.swarmforge.core.epidemiology.IndividualInfection> getInfectionRegistry() {
        return infectionRegistry;
    }

    public void tickPhysicalEngines(float ambientTemp, float ambientCo2, float windSpeed,
                                   float waterSaturation, float deltaSeconds, Random rng) {
        ColonyPhysicalEngineRunner.tickPhysicalEngines(
                getNestVoxelGrid(),
                ventilationEngine,
                stabilityAnalyzer,
                socialImmunityManager,
                infectionRegistry,
                this::getLivingIndividuals,
                getPopulation(),
                age,
                ambientTemp,
                ambientCo2,
                windSpeed,
                waterSaturation,
                deltaSeconds,
                rng
        );
    }
}
