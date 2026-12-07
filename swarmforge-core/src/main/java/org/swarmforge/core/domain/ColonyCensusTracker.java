/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles demographic census calculations and history telemetry snapshots for a colony.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class ColonyCensusTracker implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * Zero-allocation SoA census counting living entities of a given caste via {@link org.swarmforge.core.engine.CompactDodEntityBuffer.EntityCursor}.
     */
    public static int countByCasteSoA(org.swarmforge.core.engine.CompactDodEntityBuffer dodBuffer, Caste caste) {
        if (dodBuffer == null || caste == null) return 0;
        byte targetOrd = (byte) caste.ordinal();
        int n = dodBuffer.getCount();
        org.swarmforge.core.engine.CompactDodEntityBuffer.EntityCursor cursor = dodBuffer.createReadCursor();
        int count = 0;
        for (int i = 0; i < n; i++) {
            cursor.bind(i);
            if (cursor.isAlive() && cursor.getCasteOrdinal() == targetOrd) {
                count++;
            }
        }
        return count;
    }

    /**
     * Zero-allocation SoA check for whether a colony has at least one living queen.
     */
    public static boolean hasLivingQueenSoA(org.swarmforge.core.engine.CompactDodEntityBuffer dodBuffer) {
        if (dodBuffer == null) return false;
        byte queenOrd = (byte) Caste.QUEEN.ordinal();
        int n = dodBuffer.getCount();
        org.swarmforge.core.engine.CompactDodEntityBuffer.EntityCursor cursor = dodBuffer.createReadCursor();
        for (int i = 0; i < n; i++) {
            cursor.bind(i);
            if (cursor.isAlive() && cursor.getCasteOrdinal() == queenOrd) {
                return true;
            }
        }
        return false;
    }

    public static int countLiving(List<EntityRef> individuals) {
        if (individuals == null) return 0;
        int count = 0;
        synchronized (individuals) {
            for (int i = 0, n = individuals.size(); i < n; i++) {
                EntityRef ind = individuals.get(i);
                if (ind != null && ind.isAlive()) count++;
            }
        }
        return count;
    }

    public static int countByCaste(List<EntityRef> individuals, Caste caste) {
        if (individuals == null || caste == null) return 0;
        int count = 0;
        synchronized (individuals) {
            for (int i = 0, n = individuals.size(); i < n; i++) {
                EntityRef ind = individuals.get(i);
                if (ind != null && ind.isAlive() && ind.getCaste() == caste) {
                    count++;
                }
            }
        }
        return count;
    }

    public static float getAverageAgeByCaste(List<EntityRef> individuals, Caste caste) {
        if (individuals == null || caste == null) return 0f;
        int count = 0;
        double sum = 0.0;
        synchronized (individuals) {
            for (int i = 0, n = individuals.size(); i < n; i++) {
                EntityRef ind = individuals.get(i);
                if (ind != null && ind.isAlive() && ind.getCaste() == caste) {
                    sum += ind.getAge();
                    count++;
                }
            }
        }
        return count == 0 ? 0f : (float) (sum / count);
    }

    public static int getBroodCountByStage(List<EntityRef> individuals, LifeStage stage) {
        if (individuals == null || stage == null) return 0;
        int count = 0;
        synchronized (individuals) {
            for (int i = 0, n = individuals.size(); i < n; i++) {
                EntityRef ind = individuals.get(i);
                if (ind != null && ind.isAlive() && ind.getLifeStage() == stage) {
                    count++;
                }
            }
        }
        return count;
    }

    public static void recordDetailedSnapshot(Colony colony, ColonyStatistics statistics,
                                             long currentTick, float nestTemp, float nestCo2, float nestO2) {
        if (colony == null || statistics == null) return;

        Caste[] castes = Caste.values();
        LifeStage[] stages = LifeStage.values();
        int[] casteCounts = new int[castes.length];
        double[] casteAgeSums = new double[castes.length];
        int[] stageCounts = new int[stages.length];

        List<EntityRef> individuals = colony.getIndividuals();
        if (individuals != null) {
            synchronized (individuals) {
                for (int i = 0, n = individuals.size(); i < n; i++) {
                    EntityRef ind = individuals.get(i);
                    if (ind == null || !ind.isAlive()) continue;
                    Caste c = ind.getCaste();
                    if (c != null) {
                        int idx = c.ordinal();
                        casteCounts[idx]++;
                        casteAgeSums[idx] += ind.getAge();
                    }
                    LifeStage s = ind.getLifeStage();
                    if (s != null) {
                        stageCounts[s.ordinal()]++;
                    }
                }
            }
        }

        Map<Caste, Integer> casteMap = new HashMap<>(castes.length * 2);
        Map<Caste, Float> ageMap = new HashMap<>(castes.length * 2);
        for (int i = 0; i < castes.length; i++) {
            int count = casteCounts[i];
            casteMap.put(castes[i], count);
            ageMap.put(castes[i], count > 0 ? (float) (casteAgeSums[i] / count) : 0f);
        }

        Map<LifeStage, Integer> broodMap = new HashMap<>(stages.length * 2);
        for (int i = 0; i < stages.length; i++) {
            broodMap.put(stages[i], stageCounts[i]);
        }

        int chamberCount = (colony.getNest() != null && colony.getNest().getChambers() != null)
                ? colony.getNest().getChambers().size() : 0;

        ColonyStatistics.DetailedDataPoint point = new ColonyStatistics.DetailedDataPoint(
                currentTick,
                colony.getAgeInTicks(),
                colony.getPopulation(),
                casteMap,
                ageMap,
                broodMap,
                colony.getFoodStored(),
                colony.getProteinStored(),
                colony.getCarbohydrateStored(),
                colony.getWaterStored(),
                nestTemp,
                nestCo2,
                nestO2,
                chamberCount,
                colony.getTotalBorn(),
                colony.getTotalDied()
        );

        statistics.recordDetailed(point);
    }
}
