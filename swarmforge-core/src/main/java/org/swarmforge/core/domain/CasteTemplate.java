/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import java.util.HashMap;
import java.util.Map;

/**
 * Data-driven template for defining custom ant castes.
 * Replaces hardcoded enums for greater flexibility.
 *
 * @author Gemini AI Assistant
 * @author Silvère Martin-Michiellot
 */
public class CasteTemplate implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    public enum CasteCategory {
        PRIMARY_REPRODUCTIVE,    // Queen (Gyne), King
        SECONDARY_REPRODUCTIVE,  // Neotenics, Gamergates
        QUEEN_DICHTHADIIGYNE,    // Permanently apterous blind army ant queens (Eciton, Dorylus) with massive cyclical physogastry
        QUEEN_ERGATOGYNE,        // Worker-like reproductive queens (Monomorium, Megalomyrmex)
        MALE_DRONE,              // Classical alate reproductive males
        MALE_ERGATANDROUS,       // Apterous fighting males with lethal mandibles (Cardiocondyla, Hypoponera, Agaonidae)
        WORKER_MINIMA,           // Brood nurse, fungus micro-cultivator, minim (Atta)
        WORKER_MEDIA,            // General worker, excavator, leaf-cutter
        WORKER_MAJOR,            // Heavy transport, seed cracker, sub-soldier
        SUPER_SOLDIER,           // Hypertrophied cephalic capsule super-soldiers (Pheidole rhea, P. harrisonfordi)
        SOLDIER_DEFENSIVE,       // Combat soldier, mandibles
        SOLDIER_PHRAGMOTIC,      // Disk-headed doorkeeper (Colobopsis, Cephalotes, Cryptotermes)
        SOLDIER_NASUTE,          // Terpene glue nozzle sprayer (Nasutitermitinae)
        SOLDIER_GALL_NYMPH,      // Sterile gall-defending soldier nymphs (Pseudoregma, Pemphigus, Kladothrips)
        WORKER_AUTOTHYSIS,       // Kamikaze self-rupturing defense worker (Neocapritermes taracua, Colobopsis saundersi)
        METABOLIC_REPLETE,       // Living honey/water storage pot - Plérogates (Myrmecocystus, Camponotus inflatus)
        PSEUDERGATE,             // Totipotent nymph workers with regressive/stationary molts (Kalotermitidae, Termopsidae)
        GENERAL_WORKER           // Default generalist worker
    }

    private String name;
    private String description;
    private CasteCategory category = CasteCategory.GENERAL_WORKER;

    // Stats
    private float baseHealth;
    private float baseDamage;
    private float baseDefense;
    private float walkSpeedMps = 0.40f;
    private float flySpeedMps = 0.0f;

    // Life
    private int lifespan; // Lifespan in days (converted to seconds via SI simulation scaling)

    // Cost
    private float waterCost; // New Resource Management
    private float proteinCost; // New Resource Management
    private float carbohydrateCost; // New Resource Management

    // Physical Size & Morphology (Crucial for Tunnel & Chamber sizing)
    private float bodyLengthMm = 5.0f; // mm
    private transient float cachedAllometricSpeedMult = 1.0f;
    private transient float cachedBodyLengthForMult = 5.0f;
    private float headWidthMm = 1.2f;   // mm
    private float customMinTunnelDiameterMm = 0.0f; // 0.0 means auto-calculated from head/body size

    // Capabilities
    private boolean canFly;
    private boolean canDig;
    private boolean canCarry;
    private Map<String, Float> attributes = new HashMap<>();

    // Task Allocation Weights (Sum ~ 1.0)
    private float taskForagingWeight = 0.30f;
    private float taskDefenseWeight = 0.20f;
    private float taskExcavationWeight = 0.20f;
    private float taskNursingWeight = 0.15f;
    private float taskQueenCareWeight = 0.10f;
    private float taskSanitationWeight = 0.05f;
    private float taskStorageWeight = 0.0f; // For Plérogates / Honeypots
    private float taskGateKeepingWeight = 0.0f; // For Phragmotic Doorkeepers
    private float taskKamikazeWeight = 0.0f; // For Autothysis kamikaze workers
    private float taskGallDefenseWeight = 0.0f; // For Gall-defending soldier nymphs

    // Target Caste Population Ratio in Colony (0.0 to 1.0)
    private float targetRatio = 0.25f;

    // Decision Architecture & Cognitive Model
    private String decisionArchitectureType = "BDI"; // BDI, NEURAL_NETWORK, FSM, BEHAVIOR_TREE, FUZZY_LOGIC
    private int neuralHiddenLayers = 2;
    private float[] neuralWeights = new float[]{0.5f, -0.2f, 0.8f, 0.1f, -0.5f, 0.3f};

    // Motor & Biomechanical Caste Traits
    private float wingbeatFrequencyHz = -1.0f; // -1.0f means fallback to species default
    private Boolean hasHoveringCapability = null; // null means fallback to species default
    private float maxCarryingPayloadRatio = -1.0f; // -1.0f means fallback to species default
    private float mandibularBitingForceMPa = -1.0f; // -1.0f means fallback to species default
    private Boolean hasAutothysis = null; // null means fallback to species default
    private Boolean hasSubstrateAdhesionArolia = null; // null means fallback to species default

    // Advanced Venom Systems & Chemical Warfare
    private String venomType = "NONE"; // NONE, FORMIC_ACID, SOLENOPSIN, NEUROTOXIN, CYTOTOXIN, TERPENE_RESIN, AUTOTHYSIS_BOMB, ACID_SPRAY, POWERFUL_MANDIBLES
    private float venomToxicity = 10.0f;
    private float venomRangeMm = 2.0f;
    private float venomReserveCapacity = 100.0f;
    private float acidPhLevel = 2.5f;

    public CasteTemplate() {
        // Default constructor for serialization
    }

    public CasteTemplate(String name, float health, float damage) {
        this.name = name;
        this.baseHealth = health;
        this.baseDamage = damage;
        this.walkSpeedMps = 0.40f;
    }

    // Getters and Setters

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public float getBaseHealth() {
        return baseHealth;
    }

    public void setBaseHealth(float baseHealth) {
        this.baseHealth = baseHealth;
    }

    public float getBaseDamage() {
        return baseDamage;
    }

    public void setBaseDamage(float baseDamage) {
        this.baseDamage = baseDamage;
    }

    public float getBaseDefense() {
        return baseDefense;
    }

    public void setBaseDefense(float baseDefense) {
        this.baseDefense = baseDefense;
    }

    public float getWalkSpeedMps() {
        return walkSpeedMps;
    }

    public void setWalkSpeedMps(float walkSpeedMps) {
        this.walkSpeedMps = walkSpeedMps;
    }

    public float getFlySpeedMps() {
        return flySpeedMps;
    }

    public void setFlySpeedMps(float flySpeedMps) {
        this.flySpeedMps = flySpeedMps;
    }

    public float getWalkingSpeed() {
        return walkSpeedMps > 0 ? walkSpeedMps : 0.45f;
    }

    public float getRunningSpeed() {
        return walkSpeedMps > 0 ? walkSpeedMps * 1.65f : 0.85f;
    }

    public float getFlyingSpeed() {
        return flySpeedMps > 0 ? flySpeedMps : (walkSpeedMps > 0 ? walkSpeedMps * 3.5f : 4.5f);
    }

    public int getLifespan() {
        return lifespan;
    }

    public void setLifespan(int lifespan) {
        this.lifespan = lifespan;
    }

    public float getWaterCost() {
        return waterCost;
    }

    public void setWaterCost(float waterCost) {
        this.waterCost = waterCost;
    }

    public float getProteinCost() {
        return proteinCost;
    }

    public void setProteinCost(float proteinCost) {
        this.proteinCost = proteinCost;
    }

    public float getCarbohydrateCost() {
        return carbohydrateCost;
    }

    public void setCarbohydrateCost(float carbohydrateCost) {
        this.carbohydrateCost = carbohydrateCost;
    }

    public boolean isCanFly() {
        return canFly;
    }

    public boolean canFly() {
        return canFly;
    }

    public void setCanFly(boolean canFly) {
        this.canFly = canFly;
    }

    public boolean isCanDig() {
        return canDig;
    }

    public void setCanDig(boolean canDig) {
        this.canDig = canDig;
    }

    public boolean isCanCarry() {
        return canCarry;
    }

    public void setCanCarry(boolean canCarry) {
        this.canCarry = canCarry;
    }

    public float getBodyLengthMm() {
        return bodyLengthMm;
    }

    public void setBodyLengthMm(float bodyLengthMm) {
        this.bodyLengthMm = bodyLengthMm;
        this.cachedBodyLengthForMult = -1.0f;
        if (attributes != null) {
            attributes.put("size_mm", bodyLengthMm);
        }
    }

    /**
     * Returns the cached allometric walking speed multiplier {@code (bodyLengthMm / 5.0)^0.35},
     * avoiding per-tick {@link Math#pow} calls in movement hot loops.
     */
    public float getAllometricSpeedMultiplier() {
        if (bodyLengthMm <= 0.0f) return 1.0f;
        if (cachedBodyLengthForMult != bodyLengthMm) {
            cachedAllometricSpeedMult = (float) Math.pow(bodyLengthMm / 5.0f, 0.35);
            cachedBodyLengthForMult = bodyLengthMm;
        }
        return cachedAllometricSpeedMult;
    }

    public float getHeadWidthMm() {
        return headWidthMm;
    }

    public void setHeadWidthMm(float headWidthMm) {
        this.headWidthMm = headWidthMm;
    }

    public float getCustomMinTunnelDiameterMm() {
        return customMinTunnelDiameterMm;
    }

    public void setCustomMinTunnelDiameterMm(float customMinTunnelDiameterMm) {
        this.customMinTunnelDiameterMm = customMinTunnelDiameterMm;
    }

    /**
     * Calculates minimum tunnel diameter required for an individual of this caste to navigate.
     */
    public float getMinTunnelDiameterMm() {
        if (customMinTunnelDiameterMm > 0.0f) {
            return customMinTunnelDiameterMm;
        }
        // Biologically, tunnel width must exceed head width by ~30-50% for smooth two-way movement
        float h = headWidthMm > 0.0f ? headWidthMm : (bodyLengthMm * 0.25f);
        return Math.max(1.0f, h * 1.4f);
    }

    public float getTaskForagingWeight() { return taskForagingWeight; }
    public void setTaskForagingWeight(float taskForagingWeight) { this.taskForagingWeight = taskForagingWeight; }

    public float getTaskDefenseWeight() { return taskDefenseWeight; }
    public void setTaskDefenseWeight(float taskDefenseWeight) { this.taskDefenseWeight = taskDefenseWeight; }

    public float getTaskExcavationWeight() { return taskExcavationWeight; }
    public void setTaskExcavationWeight(float taskExcavationWeight) { this.taskExcavationWeight = taskExcavationWeight; }

    public float getTaskNursingWeight() { return taskNursingWeight; }
    public void setTaskNursingWeight(float taskNursingWeight) { this.taskNursingWeight = taskNursingWeight; }

    public float getTaskQueenCareWeight() { return taskQueenCareWeight; }
    public void setTaskQueenCareWeight(float taskQueenCareWeight) { this.taskQueenCareWeight = taskQueenCareWeight; }

    public float getTaskSanitationWeight() { return taskSanitationWeight; }
    public void setTaskSanitationWeight(float taskSanitationWeight) { this.taskSanitationWeight = taskSanitationWeight; }

    public float getTargetRatio() { return targetRatio; }
    public void setTargetRatio(float targetRatio) { this.targetRatio = targetRatio; }

    public String getDecisionArchitectureType() { return decisionArchitectureType; }
    public void setDecisionArchitectureType(String decisionArchitectureType) { this.decisionArchitectureType = decisionArchitectureType; }

    public int getNeuralHiddenLayers() { return neuralHiddenLayers; }
    public void setNeuralHiddenLayers(int neuralHiddenLayers) { this.neuralHiddenLayers = neuralHiddenLayers; }

    public float[] getNeuralWeights() { return neuralWeights; }
    public void setNeuralWeights(float[] neuralWeights) { this.neuralWeights = neuralWeights; }

    public String getVenomType() { return venomType; }
    public void setVenomType(String venomType) { this.venomType = venomType; }

    public float getVenomToxicity() { return venomToxicity; }
    public void setVenomToxicity(float venomToxicity) { this.venomToxicity = venomToxicity; }

    public float getVenomRangeMm() { return venomRangeMm; }
    public void setVenomRangeMm(float venomRangeMm) { this.venomRangeMm = venomRangeMm; }

    public float getVenomReserveCapacity() { return venomReserveCapacity; }
    public void setVenomReserveCapacity(float venomReserveCapacity) { this.venomReserveCapacity = venomReserveCapacity; }

    public float getAcidPhLevel() { return acidPhLevel; }
    public void setAcidPhLevel(float acidPhLevel) { this.acidPhLevel = acidPhLevel; }

    // Motor & Biomechanical Getters/Setters
    public float getWingbeatFrequencyHz() { return wingbeatFrequencyHz; }
    public void setWingbeatFrequencyHz(float wingbeatFrequencyHz) { this.wingbeatFrequencyHz = wingbeatFrequencyHz; }

    public Boolean getHasHoveringCapability() { return hasHoveringCapability; }
    public boolean isHasHoveringCapability() { return hasHoveringCapability != null ? hasHoveringCapability : false; }
    public void setHasHoveringCapability(Boolean hasHoveringCapability) { this.hasHoveringCapability = hasHoveringCapability; }

    public float getMaxCarryingPayloadRatio() { return maxCarryingPayloadRatio; }
    public void setMaxCarryingPayloadRatio(float maxCarryingPayloadRatio) { this.maxCarryingPayloadRatio = maxCarryingPayloadRatio; }

    public float getMandibularBitingForceMPa() { return mandibularBitingForceMPa; }
    public void setMandibularBitingForceMPa(float mandibularBitingForceMPa) { this.mandibularBitingForceMPa = mandibularBitingForceMPa; }

    public Boolean getHasAutothysis() { return hasAutothysis; }
    public boolean isHasAutothysis() { return hasAutothysis != null ? hasAutothysis : false; }
    public void setHasAutothysis(Boolean hasAutothysis) { this.hasAutothysis = hasAutothysis; }

    public Boolean getHasSubstrateAdhesionArolia() { return hasSubstrateAdhesionArolia; }
    public boolean isHasSubstrateAdhesionArolia() { return hasSubstrateAdhesionArolia != null ? hasSubstrateAdhesionArolia : true; }
    public void setHasSubstrateAdhesionArolia(Boolean hasSubstrateAdhesionArolia) { this.hasSubstrateAdhesionArolia = hasSubstrateAdhesionArolia; }

    public CasteCategory getCategory() { return category; }
    public void setCategory(CasteCategory category) { this.category = category; }

    public float getTaskStorageWeight() { return taskStorageWeight; }
    public void setTaskStorageWeight(float taskStorageWeight) { this.taskStorageWeight = taskStorageWeight; }

    public float getTaskGateKeepingWeight() { return taskGateKeepingWeight; }
    public void setTaskGateKeepingWeight(float taskGateKeepingWeight) { this.taskGateKeepingWeight = taskGateKeepingWeight; }

    public float getTaskKamikazeWeight() { return taskKamikazeWeight; }
    public void setTaskKamikazeWeight(float taskKamikazeWeight) { this.taskKamikazeWeight = taskKamikazeWeight; }

    public float getTaskGallDefenseWeight() { return taskGallDefenseWeight; }
    public void setTaskGallDefenseWeight(float taskGallDefenseWeight) { this.taskGallDefenseWeight = taskGallDefenseWeight; }

    public void setAttribute(String key, float value) {
        attributes.put(key, value);
        if ("size_mm".equals(key)) {
            this.bodyLengthMm = value;
        }
    }

    public float getAttribute(String key, float defaultValue) {
        if ("size_mm".equals(key) && bodyLengthMm > 0.0f) {
            return bodyLengthMm;
        }
        return attributes.getOrDefault(key, defaultValue);
    }
}
