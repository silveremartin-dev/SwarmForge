/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.genetics;

import java.util.Random;

/**
 * Defines the genetic traits of an individual.
 * Supports mutation and crossover for evolutionary algorithms.
 */
public class Genome {
    private static final Random RANDOM = new Random(1337L);

    // Traits (Multipliers centered around 1.0)
    private float speedMultiplier;
    private float strengthMultiplier;
    private float metabolismRate;
    private float aggressionLevel;

    public Genome() {
        // Standard genome
        this.speedMultiplier = 1.0f;
        this.strengthMultiplier = 1.0f;
        this.metabolismRate = 1.0f;
        this.aggressionLevel = 0.5f;
    }

    private Genome(float speed, float strength, float metabolism, float aggression) {
        this.speedMultiplier = speed;
        this.strengthMultiplier = strength;
        this.metabolismRate = metabolism;
        this.aggressionLevel = aggression;
    }

    public void mutate(float mutationRate) {
        mutate(mutationRate, RANDOM);
    }

    public void mutate(float mutationRate, Random rng) {
        Random r = (rng != null) ? rng : RANDOM;
        if (r.nextFloat() < mutationRate) {
            speedMultiplier += (r.nextFloat() - 0.5f) * 0.1f;
        }
        if (r.nextFloat() < mutationRate) {
            strengthMultiplier += (r.nextFloat() - 0.5f) * 0.1f;
        }
        if (r.nextFloat() < mutationRate) {
            metabolismRate += (r.nextFloat() - 0.5f) * 0.1f;
        }
        // Clamp values
        speedMultiplier = Math.max(0.5f, speedMultiplier);
        strengthMultiplier = Math.max(0.5f, strengthMultiplier);
        metabolismRate = Math.max(0.5f, metabolismRate);
    }

    public static Genome crossover(Genome p1, Genome p2) {
        return crossover(p1, p2, RANDOM);
    }

    public static Genome crossover(Genome p1, Genome p2, Random rng) {
        Random r = (rng != null) ? rng : RANDOM;
        return new Genome(
                r.nextBoolean() ? p1.speedMultiplier : p2.speedMultiplier,
                r.nextBoolean() ? p1.strengthMultiplier : p2.strengthMultiplier,
                r.nextBoolean() ? p1.metabolismRate : p2.metabolismRate,
                r.nextBoolean() ? p1.aggressionLevel : p2.aggressionLevel);
    }

    public static Genome fromHaplodiploid(HaplodiploidGenome hg) {
        if (hg == null) return new Genome();
        return new Genome(
                Math.max(0.5f, hg.getForagingEfficiency()),
                Math.max(0.5f, hg.getAggression()),
                Math.max(0.5f, 2.0f - hg.getHeatTolerance() * 0.5f),
                Math.max(0.1f, Math.min(1.0f, hg.getAggression() * 0.5f)));
    }

    public float getSpeedMultiplier() {
        return speedMultiplier;
    }

    public float getStrengthMultiplier() {
        return strengthMultiplier;
    }

    public float getMetabolismRate() {
        return metabolismRate;
    }

    public float getAggressionLevel() {
        return aggressionLevel;
    }
}
