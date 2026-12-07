/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

/**
 * Unit tests for EntityRef class.
 */
class IndividualTest {

    private EntityRef worker;
    private UUID colonyId;

    @BeforeEach
    void setUp() {
        colonyId = UUID.randomUUID();
        worker = TestEntityFactory.create(colonyId, Caste.WORKER, 10f, 20f, 5f);
    }

    @Test
    void testIndividualCreation() {
        assertNotNull(worker.getId());
        assertEquals(colonyId, worker.getColonyId());
        assertEquals(Caste.WORKER, worker.getCaste());
        assertEquals(10f, worker.getX());
        assertEquals(20f, worker.getY());
        assertEquals(5f, worker.getZ());
    }

    @Test
    void testDefaultState() {
        assertEquals(LifeStage.ADULT, worker.getLifeStage());
        assertTrue(worker.isAlive());
        assertEquals(100f, worker.getHealth());
    }

    @Test
    void testSetPosition() {
        worker.setPosition(30f, 40f, 10f);

        assertEquals(30f, worker.getX());
        assertEquals(40f, worker.getY());
        assertEquals(10f, worker.getZ());
    }

    @Test
    void testTakeDamage() {
        worker.takeDamage(30f);
        assertEquals(70f, worker.getHealth());
        assertTrue(worker.isAlive());
    }

    @Test
    void testTakeDamageKills() {
        boolean killed = worker.takeDamage(150f);

        assertTrue(killed);
        assertFalse(worker.isAlive());
        assertEquals(0f, worker.getHealth());
    }

    @Test
    void testSetHealth() {
        worker.setHealth(50f);
        assertEquals(50f, worker.getHealth());

        worker.setHealth(0f);
        assertFalse(worker.isAlive());
    }

    @Test
    void testCarriedItem() {
        assertEquals(CarriedItem.NONE, worker.getCarriedItem());

        worker.setCarriedItem(CarriedItem.FOOD);
        assertEquals(CarriedItem.FOOD, worker.getCarriedItem());
    }

    @Test
    void testLifeStageProgression() {
        EntityRef egg = TestEntityFactory.create(colonyId, Caste.WORKER, 0f, 0f, 0f);
        egg.setLifeStage(LifeStage.EGG);

        assertEquals(LifeStage.EGG, egg.getLifeStage());

        egg.setLifeStage(LifeStage.LARVA);
        assertEquals(LifeStage.LARVA, egg.getLifeStage());

        egg.setLifeStage(LifeStage.PUPA);
        assertEquals(LifeStage.PUPA, egg.getLifeStage());

        egg.setLifeStage(LifeStage.ADULT);
        assertEquals(LifeStage.ADULT, egg.getLifeStage());
    }

    @Test
    void testJob() {
        assertEquals(Job.IDLE, worker.getJob());

        worker.setJob(Job.FORAGER);
        assertEquals(Job.FORAGER, worker.getJob());
    }

    @Test
    void testEnergy() {
        worker.setEnergy(50f);
        assertEquals(50f, worker.getEnergy());

        worker.setEnergy(150f); // Should clamp
        assertEquals(100f, worker.getEnergy());

        worker.setEnergy(-10f); // Should clamp
        assertEquals(0f, worker.getEnergy());
    }

    @Test
    void testAge() {
        assertEquals(0f, worker.getAge());

        worker.tick(1.0f);
        assertTrue(worker.getAge() > 0f);
    }

    @Test
    void testCasteTypes() {
        EntityRef soldier = TestEntityFactory.create(colonyId, Caste.SOLDIER, 0, 0, 0);
        EntityRef queen = TestEntityFactory.create(colonyId, Caste.QUEEN, 0, 0, 0);
        EntityRef male = TestEntityFactory.create(colonyId, Caste.MALE, 0, 0, 0);
        EntityRef nurse = TestEntityFactory.create(colonyId, Caste.NURSE, 0, 0, 0);

        assertEquals(Caste.SOLDIER, soldier.getCaste());
        assertEquals(Caste.QUEEN, queen.getCaste());
        assertEquals(Caste.MALE, male.getCaste());
        assertEquals(Caste.NURSE, nurse.getCaste());
    }
}
