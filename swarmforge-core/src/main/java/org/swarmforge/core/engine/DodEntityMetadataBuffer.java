/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.engine;

import org.swarmforge.core.behavior.ReasoningArchitecture;
import org.swarmforge.core.domain.AiState;
import org.swarmforge.core.domain.CasteTemplate;
import org.swarmforge.core.domain.Personality;
import org.swarmforge.core.domain.ResourceType;
import org.swarmforge.core.genetics.Genome;
import org.swarmforge.core.genetics.HaplodiploidGenome;
import org.swarmforge.core.species.Species;

import java.util.Arrays;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Contiguous Structure-of-Arrays (SoA) metadata, combat, identity, and AI state buffer paired 1:1
 * by slot index with {@link CompactDodEntityBuffer} and {@link DodCognitiveStateBuffer}.
 *
 * <p>Holds all remaining entity attributes natively in flat arrays so colonies operate with
 * zero per-entity OOP object wrappers and O(1) swap-with-last slot compaction.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public final class DodEntityMetadataBuffer {

    private static final int INITIAL_CAPACITY = 256;
    private static final float GROWTH_FACTOR = 1.5f;
    private static final AtomicLong ENTITY_NUMBER_GEN = new AtomicLong(1);
    private static final ResourceType[] RESOURCE_TYPES = ResourceType.values();

    public static final int FLAG_CLIMBING_TREE = 1;
    public static final int FLAG_CARRYING_RESOURCE = 2;

    public static void resetEntityNumberGenerator() { ENTITY_NUMBER_GEN.set(1); }
    public static void setNextEntityNumber(long next) { ENTITY_NUMBER_GEN.set(Math.max(1, next)); }
    public static long nextEntityNumber() { return ENTITY_NUMBER_GEN.getAndIncrement(); }

    public long[] entityNumber;
    public long[] uuidMsb;
    public long[] uuidLsb;

    public float[] maxHealth;
    public float[] maxEnergy;
    public float[] attackDamage;
    public float[] defense;
    public float[] mandibleWear;
    public float[] fatigue;
    public float[] maturationThreshold;
    public float[] treeClimbHeight;
    public float[] ambientTemperatureC;
    public float[] ambientHumidityPercent;
    public float[] juvenileHormone;
    public float[] octopamine;
    public float[] ecdysone;

    public int[] flags;
    public byte[] aiState;
    public byte[] carriedResourceType;
    public long[] lastDecisionTick;
    public int[] decisionInterval;

    public String[] causeOfDeath;
    public ReasoningArchitecture.Action[] cachedAction;
    public ReasoningArchitecture[] brain;
    public Species[] species;
    public CasteTemplate[] casteTemplate;
    public Personality[] personality;
    public Genome[] genome;
    public HaplodiploidGenome[] haplodiploidGenome;
    public Random[] rng;

    private int capacity = 0;

    public DodEntityMetadataBuffer() {
        this(INITIAL_CAPACITY);
    }

    public DodEntityMetadataBuffer(int initialCapacity) {
        ensureCapacity(Math.max(128, initialCapacity));
    }

    public synchronized void ensureCapacity(int minCapacity) {
        if (minCapacity <= capacity) return;
        int newCap = (int) Math.max(minCapacity, capacity * GROWTH_FACTOR);
        if (newCap < minCapacity) newCap = minCapacity;

        entityNumber = entityNumber == null ? new long[newCap] : Arrays.copyOf(entityNumber, newCap);
        uuidMsb = uuidMsb == null ? new long[newCap] : Arrays.copyOf(uuidMsb, newCap);
        uuidLsb = uuidLsb == null ? new long[newCap] : Arrays.copyOf(uuidLsb, newCap);
        maxHealth = maxHealth == null ? new float[newCap] : Arrays.copyOf(maxHealth, newCap);
        maxEnergy = maxEnergy == null ? new float[newCap] : Arrays.copyOf(maxEnergy, newCap);
        attackDamage = attackDamage == null ? new float[newCap] : Arrays.copyOf(attackDamage, newCap);
        defense = defense == null ? new float[newCap] : Arrays.copyOf(defense, newCap);
        mandibleWear = mandibleWear == null ? new float[newCap] : Arrays.copyOf(mandibleWear, newCap);
        fatigue = fatigue == null ? new float[newCap] : Arrays.copyOf(fatigue, newCap);
        maturationThreshold = maturationThreshold == null ? new float[newCap] : Arrays.copyOf(maturationThreshold, newCap);
        treeClimbHeight = treeClimbHeight == null ? new float[newCap] : Arrays.copyOf(treeClimbHeight, newCap);
        ambientTemperatureC = ambientTemperatureC == null ? new float[newCap] : Arrays.copyOf(ambientTemperatureC, newCap);
        ambientHumidityPercent = ambientHumidityPercent == null ? new float[newCap] : Arrays.copyOf(ambientHumidityPercent, newCap);
        juvenileHormone = juvenileHormone == null ? new float[newCap] : Arrays.copyOf(juvenileHormone, newCap);
        octopamine = octopamine == null ? new float[newCap] : Arrays.copyOf(octopamine, newCap);
        ecdysone = ecdysone == null ? new float[newCap] : Arrays.copyOf(ecdysone, newCap);
        flags = flags == null ? new int[newCap] : Arrays.copyOf(flags, newCap);
        aiState = aiState == null ? new byte[newCap] : Arrays.copyOf(aiState, newCap);
        carriedResourceType = carriedResourceType == null ? new byte[newCap] : Arrays.copyOf(carriedResourceType, newCap);
        lastDecisionTick = lastDecisionTick == null ? new long[newCap] : Arrays.copyOf(lastDecisionTick, newCap);
        decisionInterval = decisionInterval == null ? new int[newCap] : Arrays.copyOf(decisionInterval, newCap);
        causeOfDeath = causeOfDeath == null ? new String[newCap] : Arrays.copyOf(causeOfDeath, newCap);
        cachedAction = cachedAction == null ? new ReasoningArchitecture.Action[newCap] : Arrays.copyOf(cachedAction, newCap);
        brain = brain == null ? new ReasoningArchitecture[newCap] : Arrays.copyOf(brain, newCap);
        species = species == null ? new Species[newCap] : Arrays.copyOf(species, newCap);
        casteTemplate = casteTemplate == null ? new CasteTemplate[newCap] : Arrays.copyOf(casteTemplate, newCap);
        personality = personality == null ? new Personality[newCap] : Arrays.copyOf(personality, newCap);
        genome = genome == null ? new Genome[newCap] : Arrays.copyOf(genome, newCap);
        haplodiploidGenome = haplodiploidGenome == null ? new HaplodiploidGenome[newCap] : Arrays.copyOf(haplodiploidGenome, newCap);
        rng = rng == null ? new Random[newCap] : Arrays.copyOf(rng, newCap);
        this.capacity = newCap;
    }

    /** Initializes a newly spawned slot with deterministic identity and baseline physiology. */
    public void initSlot(int slot, UUID colonyId, UUID explicitId, long explicitNumber, Species sp, Random entityRng) {
        ensureCapacity(slot + 1);
        long num = explicitNumber > 0 ? explicitNumber : nextEntityNumber();
        entityNumber[slot] = num;
        if (explicitId != null) {
            uuidMsb[slot] = explicitId.getMostSignificantBits();
            uuidLsb[slot] = explicitId.getLeastSignificantBits();
        } else {
            uuidMsb[slot] = colonyId != null ? (colonyId.getMostSignificantBits() ^ num) : num;
            uuidLsb[slot] = num;
        }
        maxHealth[slot] = 100f;
        maxEnergy[slot] = 100f;
        attackDamage[slot] = 5f;
        defense[slot] = 0f;
        mandibleWear[slot] = 0f;
        fatigue[slot] = 0f;
        maturationThreshold[slot] = 172800.0f;
        treeClimbHeight[slot] = 0f;
        ambientTemperatureC[slot] = 24.0f;
        ambientHumidityPercent[slot] = 80.0f;
        juvenileHormone[slot] = 0.1f;
        octopamine[slot] = 0.5f;
        ecdysone[slot] = 0.2f;
        flags[slot] = 0;
        aiState[slot] = (byte) AiState.IDLE.ordinal();
        carriedResourceType[slot] = -1;
        lastDecisionTick[slot] = -100L;
        decisionInterval[slot] = 6;
        causeOfDeath[slot] = null;
        cachedAction[slot] = null;
        brain[slot] = null;
        species[slot] = sp;
        casteTemplate[slot] = null;
        personality[slot] = null;
        genome[slot] = null;
        haplodiploidGenome[slot] = null;
        rng[slot] = entityRng;
    }

    /** Reconstructs the 128-bit UUID for a slot on demand (zero heap storage per entity). */
    public UUID getUuid(int slot) {
        return new UUID(uuidMsb[slot], uuidLsb[slot]);
    }

    /** Returns the human-readable formatted entity identifier (e.g. {@code insect_42}). */
    public String getFormattedId(int slot) {
        return "insect_" + entityNumber[slot];
    }

    /** Returns the carried {@link ResourceType} or {@code null} if none. */
    public ResourceType getCarriedResourceType(int slot) {
        byte b = carriedResourceType[slot];
        if (b < 0 || b >= RESOURCE_TYPES.length) return null;
        return RESOURCE_TYPES[b];
    }

    /** Sets the carried {@link ResourceType} (or {@code null} to clear). */
    public void setCarriedResourceType(int slot, ResourceType type) {
        if (type == null) {
            carriedResourceType[slot] = -1;
            flags[slot] &= ~FLAG_CARRYING_RESOURCE;
        } else {
            carriedResourceType[slot] = (byte) type.ordinal();
            flags[slot] |= FLAG_CARRYING_RESOURCE;
        }
    }

    /** Copies a single slot from {@code src} to {@code dst} in O(1) for swap-with-last compaction. */
    public void copySlot(int src, int dst) {
        if (src == dst || src < 0 || dst < 0 || src >= capacity || dst >= capacity) return;
        entityNumber[dst] = entityNumber[src];
        uuidMsb[dst] = uuidMsb[src];
        uuidLsb[dst] = uuidLsb[src];
        maxHealth[dst] = maxHealth[src];
        maxEnergy[dst] = maxEnergy[src];
        attackDamage[dst] = attackDamage[src];
        defense[dst] = defense[src];
        mandibleWear[dst] = mandibleWear[src];
        fatigue[dst] = fatigue[src];
        maturationThreshold[dst] = maturationThreshold[src];
        treeClimbHeight[dst] = treeClimbHeight[src];
        ambientTemperatureC[dst] = ambientTemperatureC[src];
        ambientHumidityPercent[dst] = ambientHumidityPercent[src];
        juvenileHormone[dst] = juvenileHormone[src];
        octopamine[dst] = octopamine[src];
        ecdysone[dst] = ecdysone[src];
        flags[dst] = flags[src];
        aiState[dst] = aiState[src];
        carriedResourceType[dst] = carriedResourceType[src];
        lastDecisionTick[dst] = lastDecisionTick[src];
        decisionInterval[dst] = decisionInterval[src];
        causeOfDeath[dst] = causeOfDeath[src];
        cachedAction[dst] = cachedAction[src];
        brain[dst] = brain[src];
        species[dst] = species[src];
        casteTemplate[dst] = casteTemplate[src];
        personality[dst] = personality[src];
        genome[dst] = genome[src];
        haplodiploidGenome[dst] = haplodiploidGenome[src];
        rng[dst] = rng[src];
    }

    /** Nulls out reference slots at {@code slot} to avoid retaining dead objects for GC. */
    public void clearRefs(int slot) {
        if (slot < 0 || slot >= capacity) return;
        causeOfDeath[slot] = null;
        cachedAction[slot] = null;
        brain[slot] = null;
        species[slot] = null;
        casteTemplate[slot] = null;
        personality[slot] = null;
        genome[slot] = null;
        haplodiploidGenome[slot] = null;
        rng[slot] = null;
    }

    /** Permutes all metadata SoA arrays in lockstep with {@link CompactDodEntityBuffer#sortSpatialCache}. */
    public synchronized void permuteByIndices(int[] indices, int count) {
        if (count <= 1 || indices == null) return;
        ensureCapacity(count);
        long[] pNum = new long[capacity], pMsb = new long[capacity], pLsb = new long[capacity], pDec = new long[capacity];
        float[] pMh = new float[capacity], pMe = new float[capacity], pAtk = new float[capacity], pDef = new float[capacity];
        float[] pWear = new float[capacity], pFat = new float[capacity], pMat = new float[capacity], pClimb = new float[capacity];
        float[] pTemp = new float[capacity], pHum = new float[capacity], pJh = new float[capacity], pOct = new float[capacity], pEcd = new float[capacity];
        int[] pFlg = new int[capacity], pInt = new int[capacity];
        byte[] pAi = new byte[capacity], pRes = new byte[capacity];
        String[] pCod = new String[capacity];
        ReasoningArchitecture.Action[] pAct = new ReasoningArchitecture.Action[capacity];
        ReasoningArchitecture[] pBr = new ReasoningArchitecture[capacity];
        Species[] pSp = new Species[capacity];
        CasteTemplate[] pCt = new CasteTemplate[capacity];
        Personality[] pPer = new Personality[capacity];
        Genome[] pGen = new Genome[capacity];
        HaplodiploidGenome[] pHap = new HaplodiploidGenome[capacity];
        Random[] pRng = new Random[capacity];
        for (int dst = 0; dst < count; dst++) {
            int src = indices[dst];
            pNum[dst] = entityNumber[src]; pMsb[dst] = uuidMsb[src]; pLsb[dst] = uuidLsb[src]; pDec[dst] = lastDecisionTick[src];
            pMh[dst] = maxHealth[src]; pMe[dst] = maxEnergy[src]; pAtk[dst] = attackDamage[src]; pDef[dst] = defense[src];
            pWear[dst] = mandibleWear[src]; pFat[dst] = fatigue[src]; pMat[dst] = maturationThreshold[src]; pClimb[dst] = treeClimbHeight[src];
            pTemp[dst] = ambientTemperatureC[src]; pHum[dst] = ambientHumidityPercent[src]; pJh[dst] = juvenileHormone[src]; pOct[dst] = octopamine[src]; pEcd[dst] = ecdysone[src];
            pFlg[dst] = flags[src]; pInt[dst] = decisionInterval[src]; pAi[dst] = aiState[src]; pRes[dst] = carriedResourceType[src];
            pCod[dst] = causeOfDeath[src]; pAct[dst] = cachedAction[src]; pBr[dst] = brain[src]; pSp[dst] = species[src];
            pCt[dst] = casteTemplate[src]; pPer[dst] = personality[src]; pGen[dst] = genome[src]; pHap[dst] = haplodiploidGenome[src]; pRng[dst] = rng[src];
        }
        entityNumber = pNum; uuidMsb = pMsb; uuidLsb = pLsb; lastDecisionTick = pDec;
        maxHealth = pMh; maxEnergy = pMe; attackDamage = pAtk; defense = pDef;
        mandibleWear = pWear; fatigue = pFat; maturationThreshold = pMat; treeClimbHeight = pClimb;
        ambientTemperatureC = pTemp; ambientHumidityPercent = pHum; juvenileHormone = pJh; octopamine = pOct; ecdysone = pEcd;
        flags = pFlg; decisionInterval = pInt; aiState = pAi; carriedResourceType = pRes;
        causeOfDeath = pCod; cachedAction = pAct; brain = pBr; species = pSp;
        casteTemplate = pCt; personality = pPer; genome = pGen; haplodiploidGenome = pHap; rng = pRng;
    }

    public int getCapacity() {
        return capacity;
    }
}
