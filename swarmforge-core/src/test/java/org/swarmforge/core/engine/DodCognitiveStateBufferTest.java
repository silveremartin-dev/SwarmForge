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

    @Test
    @DisplayName("Dual Engine Cognitive Parity: Java DOD SoA vs Native Rust FFM (13 C ABI Symbols)")
    void testCognitiveAndPhysiologicalDualEngineParity() {
        var grid = new org.swarmforge.core.gpu.SparsePheromoneGrid(80, 80, 20);
        UUID cid = UUID.fromString("00000000-0000-0000-0000-000000000001");
        var species = org.swarmforge.core.species.SpeciesRegistry.getInstance().getSpecies("formica-rufa");

        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {

            javaEngine.initialize(80, 80, 20, grid);
            rustEngine.initialize(80, 80, 20, grid);
            javaEngine.start();
            rustEngine.start();

            int jNurse = javaEngine.spawnAnt(cid, Individual.Caste.WORKER, Individual.Job.NURSE, 20f, 20f, 0f, species);
            int rNurse = rustEngine.spawnAnt(cid, Individual.Caste.WORKER, Individual.Job.NURSE, 20f, 20f, 0f, species);
            int jForager = javaEngine.spawnAnt(cid, Individual.Caste.WORKER, Individual.Job.FORAGER, 25f, 20f, 0f, species);
            int rForager = rustEngine.spawnAnt(cid, Individual.Caste.WORKER, Individual.Job.FORAGER, 25f, 20f, 0f, species);
            int jSoldier = javaEngine.spawnAnt(cid, Individual.Caste.SOLDIER, Individual.Job.GUARD, 30f, 20f, 0f, species);
            int rSoldier = rustEngine.spawnAnt(cid, Individual.Caste.SOLDIER, Individual.Job.GUARD, 30f, 20f, 0f, species);
            int jLarva = javaEngine.spawnAnt(cid, Individual.Caste.WORKER, Individual.Job.IDLE, 20f, 20f, -1f, species);
            int rLarva = rustEngine.spawnAnt(cid, Individual.Caste.WORKER, Individual.Job.IDLE, 20f, 20f, -1f, species);

            javaEngine.initEntityCognitive(jNurse, 100f, Individual.LifeStage.ADULT, 10f, 5f);
            rustEngine.initEntityCognitive(rNurse, 100f, Individual.LifeStage.ADULT, 10f, 5f);
            javaEngine.initEntityCognitive(jForager, 200f, Individual.LifeStage.ADULT, 55f, 10f);
            rustEngine.initEntityCognitive(rForager, 200f, Individual.LifeStage.ADULT, 55f, 10f);
            javaEngine.initEntityCognitive(jSoldier, 300f, Individual.LifeStage.ADULT, 15f, 10f);
            rustEngine.initEntityCognitive(rSoldier, 300f, Individual.LifeStage.ADULT, 15f, 10f);
            javaEngine.initEntityCognitive(jLarva, 15f, Individual.LifeStage.LARVA, 0f, 0f);
            rustEngine.initEntityCognitive(rLarva, 15f, Individual.LifeStage.LARVA, 0f, 0f);

            javaEngine.stepCognitive(10.0f, 2.0f);
            rustEngine.stepCognitive(10.0f, 2.0f);

            assertEquals(DodCognitiveStateBuffer.STATE_NURSING, javaEngine.getEntityCognitiveState(jNurse));
            assertEquals(javaEngine.getEntityCognitiveState(jNurse), rustEngine.getEntityCognitiveState(rNurse));
            assertEquals(DodCognitiveStateBuffer.STATE_FORAGING, javaEngine.getEntityCognitiveState(jForager));
            assertEquals(javaEngine.getEntityCognitiveState(jForager), rustEngine.getEntityCognitiveState(rForager));
            assertEquals(DodCognitiveStateBuffer.STATE_DEFENDING, javaEngine.getEntityCognitiveState(jSoldier));
            assertEquals(javaEngine.getEntityCognitiveState(jSoldier), rustEngine.getEntityCognitiveState(rSoldier));
            assertEquals(DodCognitiveStateBuffer.STATE_IDLE, javaEngine.getEntityCognitiveState(jLarva));
            assertEquals(javaEngine.getEntityCognitiveState(jLarva), rustEngine.getEntityCognitiveState(rLarva));

            javaEngine.setEntityCarriedItem(jForager, Individual.CarriedItem.FOOD);
            rustEngine.setEntityCarriedItem(rForager, Individual.CarriedItem.FOOD);
            javaEngine.stepCognitive(1.0f, 1.0f);
            rustEngine.stepCognitive(1.0f, 1.0f);
            assertEquals(DodCognitiveStateBuffer.STATE_RETURNING, javaEngine.getEntityCognitiveState(jForager));
            assertEquals(DodCognitiveStateBuffer.STATE_RETURNING, rustEngine.getEntityCognitiveState(rForager));

            javaEngine.despawnEntity(jSoldier);
            rustEngine.despawnEntity(rSoldier);
            assertEquals(-1, javaEngine.getEntityCognitiveState(jSoldier));
            assertEquals(-1, rustEngine.getEntityCognitiveState(rSoldier));
        }
    }
}
