/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Tracks historical statistics for a colony.
 * Used for generating graphs and analyzing ecosystem stability.
 *
 * @author Gemini AI Assistant
 */
public class ColonyStatistics implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    private final Deque<DataPoint> history = new ArrayDeque<>(MAX_HISTORY_SIZE + 1);
    private final Deque<DetailedDataPoint> detailedHistory = new ArrayDeque<>(MAX_HISTORY_SIZE + 1);
    private static final int MAX_HISTORY_SIZE = 1000; // Keep last 1000 points

    public record DataPoint(long tick, int population, float food, float water, int deaths, int births)
            implements java.io.Serializable {
    }

    public record DetailedDataPoint(
            long tick,
            int colonyAgeTicks,
            int totalPopulation,
            java.util.Map<Individual.Caste, Integer> casteCounts,
            java.util.Map<Individual.Caste, Float> avgAgeByCaste,
            java.util.Map<Individual.LifeStage, Integer> broodCounts,
            float foodStored,
            float proteinStored,
            float carbohydrateStored,
            float waterStored,
            float nestTemperature,
            float nestCo2Level,
            float nestO2Level,
            int chamberCount,
            int totalBorn,
            int totalDied
    ) implements java.io.Serializable {
    }

    public synchronized void record(long tick, int population, float food, float water, int deaths, int births) {
        history.addLast(new DataPoint(tick, population, food, water, deaths, births));
        if (history.size() > MAX_HISTORY_SIZE) {
            history.removeFirst();
        }
    }

    public synchronized void recordDetailed(DetailedDataPoint point) {
        detailedHistory.addLast(point);
        record(point.tick(), point.totalPopulation(), point.foodStored(), point.waterStored(), point.totalDied(), point.totalBorn());
        if (detailedHistory.size() > MAX_HISTORY_SIZE) {
            detailedHistory.removeFirst();
        }
    }

    public synchronized List<DataPoint> getHistory() {
        return new ArrayList<>(history);
    }

    public synchronized List<DetailedDataPoint> getDetailedHistory() {
        return new ArrayList<>(detailedHistory);
    }

    public synchronized void truncateAfter(long targetTick) {
        history.removeIf(p -> p.tick() > targetTick);
        detailedHistory.removeIf(p -> p.tick() > targetTick);
    }

    public synchronized void clear() {
        history.clear();
        detailedHistory.clear();
    }
}

