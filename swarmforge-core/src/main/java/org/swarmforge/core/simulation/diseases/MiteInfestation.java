/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation.diseases;
import org.swarmforge.core.domain.Caste;

import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.simulation.Simulation;

import java.util.Random;

/**
 * Parasitic mite infestation (e.g., Varroa-like).
 * Common in honeybees but adapted for ant simulation.
 * Weakens individuals and spreads through contact.
 *
 * <p>
 * Effects:
 * </p>
 * <ul>
 * <li>Slowly drains energy and health</li>
 * <li>Reduces work efficiency</li>
 * <li>Spreads easily through colony contact</li>
 * <li>Can be groomed off by nestmates</li>
 * </ul>
 *
 * @author Gemini AI Assistant
 * @author Silvère Martin-Michiellot
 */
public class MiteInfestation implements Disease {

    @Override
    public String getName() {
        return "Parasitic Mite Infestation";
    }

    @Override
    public String getScientificName() {
        return "Varroa simulata";
    }

    public String getDescription() {
        return "Parasitic mites that attach to ants, draining energy and weakening the host.";
    }

    @Override
    public TransmissionMode getTransmissionMode() {
        return TransmissionMode.VECTOR;
    }

    @Override
    public Severity getSeverity() {
        return Severity.MODERATE;
    }

    @Override
    public float getInfectionRate() {
        return 0.15f; // Moderate transmission
    }

    @Override
    public float getMortalityRate() {
        return 0.05f; // Low direct mortality, but weakens host
    }

    @Override
    public float getRecoveryRate() {
        return 0.02f; // Low natural recovery
    }

    @Override
    public int getIncubationPeriod() {
        return 60; // ~1 minute
    }

    private Random getRng(EntityRef individual, Simulation simulation) {
        if (simulation != null && simulation.getRandom() != null) return simulation.getRandom();
        if (individual != null && individual.getRandom() != null) return individual.getRandom();
        long seed = individual != null && individual.getId() != null ? individual.getId().getLeastSignificantBits() : 1337L;
        return new Random(seed);
    }

    @Override
    public boolean processTick(EntityRef individual, Simulation simulation, int ticksInfected) {
        return processTick(individual, simulation, ticksInfected, org.swarmforge.core.util.SimulationTimeConverter.STEP_60HZ_SECONDS);
    }

    @Override
    public boolean processTick(EntityRef individual, Simulation simulation, int ticksInfected, float deltaSeconds) {
        Random random = getRng(individual, simulation);
        float dtScale = Math.max(0.001f, deltaSeconds) * 60.0f;
        float recProb = 1.0f - (float) Math.pow(1.0 - getRecoveryRate(), dtScale);
        if (random.nextFloat() < recProb) {
            return true; // Cured
        }

        // Energy drain - mites feed on the host (scaled by elapsed time)
        individual.setEnergy(individual.getEnergy() - 0.05f * dtScale);

        // Occasional health damage
        if (ticksInfected > 200 && random.nextFloat() < (1.0f - (float) Math.pow(0.99, dtScale))) {
            individual.takeDamage(0.5f * dtScale);
        }

        // Long-term infestation is more severe
        if (ticksInfected > 1000) {
            individual.setEnergy(individual.getEnergy() - 0.1f * dtScale);

            if (random.nextFloat() < (1.0f - (float) Math.pow(0.999, dtScale))) {
                individual.takeDamage(100); // Death
                return false;
            }
        }

        return false;
    }

    @Override
    public boolean attemptInfection(EntityRef source, EntityRef target, float distance) {
        if (!target.isAlive() || distance > 2.0f) {
            return false;
        }

        // Higher transmission during close contact
        float probability = getInfectionRate() * (1 - distance / 2.0f);

        // Nurses are more exposed (tending brood)
        if (target.getCaste() == Caste.NURSE) {
            probability *= 1.5f;
        }

        Random random = target.getRandom() != null ? target.getRandom() : getRng(source, null);
        return random.nextFloat() < probability;
    }

    @Override
    public boolean canInfect(Caste caste) {
        return caste != Caste.MALE; // Males less susceptible
    }
}
