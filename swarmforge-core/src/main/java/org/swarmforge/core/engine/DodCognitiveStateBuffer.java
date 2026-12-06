/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.engine;

import org.swarmforge.core.domain.Individual;

import java.util.Arrays;

/**
 * Contiguous Structure-of-Arrays (SoA) cognitive and physiological state buffer paired 1:1 by slot index
 * with {@link CompactDodEntityBuffer}.
 *
 * <p>Decouples high-level physiology (age, hunger, thirst, life stage, carried cargo) and FSM cognitive
 * state transitions from heap-allocated {@link Individual} objects, enabling zero-allocation batch
 * stepping and L1-cache-linear demographic queries.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public final class DodCognitiveStateBuffer {

    private static final int INITIAL_CAPACITY = 256;
    private static final float GROWTH_FACTOR = 1.5f;

    public static final byte STATE_IDLE = 0;
    public static final byte STATE_FORAGING = 1;
    public static final byte STATE_RETURNING = 2;
    public static final byte STATE_NURSING = 3;
    public static final byte STATE_DEFENDING = 4;

    public float[] hunger;
    public float[] thirst;
    public float[] ageInSeconds;
    public byte[] lifeStage;
    public byte[] carriedItem;
    public byte[] cognitiveState;
    public float[] homeX;
    public float[] homeY;
    public float[] homeZ;

    private int capacity = 0;

    public DodCognitiveStateBuffer() {
        this(INITIAL_CAPACITY);
    }

    public DodCognitiveStateBuffer(int initialCapacity) {
        ensureCapacity(Math.max(128, initialCapacity));
    }

    public synchronized void ensureCapacity(int minCapacity) {
        if (minCapacity <= capacity) {
            return;
        }
        int newCap = (int) Math.max(minCapacity, capacity * GROWTH_FACTOR);
        if (newCap < minCapacity) newCap = minCapacity;

        hunger = (hunger == null) ? new float[newCap] : Arrays.copyOf(hunger, newCap);
        thirst = (thirst == null) ? new float[newCap] : Arrays.copyOf(thirst, newCap);
        ageInSeconds = (ageInSeconds == null) ? new float[newCap] : Arrays.copyOf(ageInSeconds, newCap);
        lifeStage = (lifeStage == null) ? new byte[newCap] : Arrays.copyOf(lifeStage, newCap);
        carriedItem = (carriedItem == null) ? new byte[newCap] : Arrays.copyOf(carriedItem, newCap);
        cognitiveState = (cognitiveState == null) ? new byte[newCap] : Arrays.copyOf(cognitiveState, newCap);
        homeX = (homeX == null) ? new float[newCap] : Arrays.copyOf(homeX, newCap);
        homeY = (homeY == null) ? new float[newCap] : Arrays.copyOf(homeY, newCap);
        homeZ = (homeZ == null) ? new float[newCap] : Arrays.copyOf(homeZ, newCap);

        this.capacity = newCap;
    }

    /**
     * Initializes a slot's cognitive &amp; physiological state in O(1).
     */
    public void initSlot(int slot, float ageSec, Individual.LifeStage stage,
                         float hungerVal, float thirstVal,
                         float hx, float hy, float hz) {
        ensureCapacity(slot + 1);
        ageInSeconds[slot] = Math.max(0.0f, ageSec);
        lifeStage[slot] = stage != null ? (byte) stage.ordinal() : (byte) Individual.LifeStage.ADULT.ordinal();
        hunger[slot] = Math.max(0.0f, Math.min(100.0f, hungerVal));
        thirst[slot] = Math.max(0.0f, Math.min(100.0f, thirstVal));
        carriedItem[slot] = (byte) Individual.CarriedItem.NONE.ordinal();
        cognitiveState[slot] = STATE_IDLE;
        homeX[slot] = hx;
        homeY[slot] = hy;
        homeZ[slot] = hz;
    }

    /**
     * Advances physiology and high-level FSM cognitive states across all living entities in a single
     * zero-allocation linear SoA pass modulated by the precomputed {@code q10Factor} from {@code TickFrameCache}.
     *
     * @param kinematics Paired kinematic SoA buffer.
     * @param deltaSeconds Timestep duration in seconds.
     * @param q10Factor Precomputed Van't Hoff Q10 thermal scaling factor.
     */
    public void stepCognitiveSoA(CompactDodEntityBuffer kinematics, float deltaSeconds, float q10Factor) {
        if (kinematics == null || deltaSeconds <= 0.0f) return;
        int n = kinematics.getCount();
        ensureCapacity(n);

        final byte[] al = kinematics.alive;
        final float[] en = kinematics.energy;
        final byte[] c = kinematics.caste;
        final float q10 = Math.max(0.2f, Math.min(5.0f, q10Factor));
        final float hungerInc = 0.05f * deltaSeconds * q10;
        final float thirstInc = 0.03f * deltaSeconds * q10;
        final byte adultOrd = (byte) Individual.LifeStage.ADULT.ordinal();
        final byte soldierOrd = (byte) Individual.Caste.SOLDIER.ordinal();
        final byte noneItem = (byte) Individual.CarriedItem.NONE.ordinal();

        for (int i = 0; i < n; i++) {
            if (al[i] == 0) continue;
            ageInSeconds[i] += deltaSeconds;
            float h = Math.min(100.0f, hunger[i] + hungerInc);
            float t = Math.min(100.0f, thirst[i] + thirstInc);
            hunger[i] = h;
            thirst[i] = t;

            if (lifeStage[i] != adultOrd) {
                cognitiveState[i] = STATE_IDLE;
                continue;
            }
            if (carriedItem[i] != noneItem) {
                cognitiveState[i] = STATE_RETURNING;
            } else if (c[i] == soldierOrd && en[i] > 30.0f) {
                cognitiveState[i] = STATE_DEFENDING;
            } else if (h > 40.0f || en[i] < 60.0f) {
                cognitiveState[i] = STATE_FORAGING;
            } else {
                cognitiveState[i] = STATE_NURSING;
            }
        }
    }

    /**
     * Zero-allocation SoA brood count by life stage.
     */
    public int countByLifeStage(CompactDodEntityBuffer kinematics, Individual.LifeStage stage) {
        if (kinematics == null || stage == null) return 0;
        int n = Math.min(kinematics.getCount(), capacity);
        byte target = (byte) stage.ordinal();
        byte[] al = kinematics.alive;
        int count = 0;
        for (int i = 0; i < n; i++) {
            if (al[i] != 0 && lifeStage[i] == target) {
                count++;
            }
        }
        return count;
    }

    /**
     * Zero-allocation SoA average age (in seconds) by caste.
     */
    public float averageAgeByCaste(CompactDodEntityBuffer kinematics, Individual.Caste caste) {
        if (kinematics == null || caste == null) return 0.0f;
        int n = Math.min(kinematics.getCount(), capacity);
        byte target = (byte) caste.ordinal();
        byte[] al = kinematics.alive;
        byte[] cs = kinematics.caste;
        double sum = 0.0;
        int count = 0;
        for (int i = 0; i < n; i++) {
            if (al[i] != 0 && cs[i] == target) {
                sum += ageInSeconds[i];
                count++;
            }
        }
        return count == 0 ? 0.0f : (float) (sum / count);
    }

    public int getCapacity() {
        return capacity;
    }
}
