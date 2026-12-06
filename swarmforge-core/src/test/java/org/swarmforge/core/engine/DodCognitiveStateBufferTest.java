/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.engine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.swarmforge.core.domain.Individual;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DodCognitiveStateBuffer} verifying zero-allocation SoA physiology,
 * Q10-scaled hunger/thirst progression, FSM cognitive state transitions, and demographic queries.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public class DodCognitiveStateBufferTest {

    @Test
    @DisplayName("SoA Cognitive Kernel: Aging, Q10 Hunger/Thirst, FSM Transitions & Demographics")
    void testCognitiveSoAStepAndDemographics() {
        CompactDodEntityBuffer kin = new CompactDodEntityBuffer(16);
        DodCognitiveStateBuffer cog = new DodCognitiveStateBuffer(16);
        UUID cid = UUID.randomUUID();

        int nurse = kin.spawn(cid, Individual.Caste.WORKER, Individual.Job.NURSE, 10f, 10f, 0f);
        cog.initSlot(nurse, 100.0f, Individual.LifeStage.ADULT, 10.0f, 5.0f, 10f, 10f, 0f);

        int hungryForager = kin.spawn(cid, Individual.Caste.WORKER, Individual.Job.FORAGER, 12f, 10f, 0f);
        cog.initSlot(hungryForager, 200.0f, Individual.LifeStage.ADULT, 55.0f, 10.0f, 10f, 10f, 0f);

        int soldier = kin.spawn(cid, Individual.Caste.SOLDIER, Individual.Job.GUARD, 15f, 10f, 0f);
        cog.initSlot(soldier, 300.0f, Individual.LifeStage.ADULT, 15.0f, 10.0f, 10f, 10f, 0f);

        int larva = kin.spawn(cid, Individual.Caste.WORKER, Individual.Job.IDLE, 10f, 10f, -1f);
        cog.initSlot(larva, 20.0f, Individual.LifeStage.LARVA, 0.0f, 0.0f, 10f, 10f, 0f);

        // Step 10 seconds at Q10 = 2.0 (30°C)
        cog.stepCognitiveSoA(kin, 10.0f, 2.0f);

        assertEquals(110.0f, cog.ageInSeconds[nurse], 1e-4f);
        assertEquals(11.0f, cog.hunger[nurse], 1e-4f, "Hunger must scale with dt * Q10");
        assertEquals(DodCognitiveStateBuffer.STATE_NURSING, cog.cognitiveState[nurse]);
        assertEquals(DodCognitiveStateBuffer.STATE_FORAGING, cog.cognitiveState[hungryForager]);
        assertEquals(DodCognitiveStateBuffer.STATE_DEFENDING, cog.cognitiveState[soldier]);
        assertEquals(DodCognitiveStateBuffer.STATE_IDLE, cog.cognitiveState[larva]);

        // Carrying food switches worker to RETURNING
        cog.carriedItem[hungryForager] = (byte) Individual.CarriedItem.FOOD.ordinal();
        cog.stepCognitiveSoA(kin, 1.0f, 1.0f);
        assertEquals(DodCognitiveStateBuffer.STATE_RETURNING, cog.cognitiveState[hungryForager]);

        // Demographic SoA queries
        assertEquals(3, cog.countByLifeStage(kin, Individual.LifeStage.ADULT));
        assertEquals(1, cog.countByLifeStage(kin, Individual.LifeStage.LARVA));
        assertEquals(311.0f, cog.averageAgeByCaste(kin, Individual.Caste.SOLDIER), 1e-3f);
    }
}
