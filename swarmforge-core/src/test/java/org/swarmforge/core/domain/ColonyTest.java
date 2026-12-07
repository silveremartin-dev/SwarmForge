/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.swarmforge.core.species.DefaultSpecies;
import org.swarmforge.core.species.Species;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Colony class.
 */
class ColonyTest {

    private Colony colony;
    private Species testSpecies;

    @BeforeEach
    void setUp() {
        DefaultSpecies species = new DefaultSpecies();
        species.setScientificName("Testus antus");
        species.setCommonName("Test Ant");
        species.setWorkerLifespan(5000);
        species.setQueenLifespan(25000);
        testSpecies = species;
        colony = new Colony(testSpecies, 50f, 50f, 5f);
    }

    @Test
    void testColonyCreation() {
        assertNotNull(colony.getId());
        assertEquals(testSpecies, colony.getSpecies());
        assertEquals(50f, colony.getNestX());
        assertEquals(50f, colony.getNestY());
    }

    @Test
    void testAddIndividual() {
        EntityRef worker = colony.spawnEntity(null, 0, Caste.WORKER, null, 50f, 50f, 5f);

        assertEquals(1, colony.getLivingIndividuals().size());
        assertTrue(colony.getLivingIndividuals().contains(worker));
    }

    @Test
    void testRemoveDeadIndividuals() {
        EntityRef worker = colony.spawnEntity(null, 0, Caste.WORKER, null, 50f, 50f, 5f);
        worker.takeDamage(100); // Kill the worker
        colony.removeDeadIndividuals();

        assertFalse(colony.getLivingIndividuals().contains(worker));
    }

    @Test
    void testFoodStorage() {
        colony.setFoodStored(0f);
        assertEquals(0f, colony.getFoodStored());

        colony.setFoodStored(50f);
        assertEquals(50f, colony.getFoodStored());

        colony.setFoodStored(colony.getFoodStored() - 20f);
        assertEquals(30f, colony.getFoodStored());
    }

    @Test
    void testFoodCannotGoNegative() {
        colony.setFoodStored(10f);
        colony.setFoodStored(colony.getFoodStored() - 20f);

        // setFoodStored uses Math.max(0, food)
        assertEquals(0f, colony.getFoodStored());
    }

    @Test
    void testGetLivingIndividuals() {
        EntityRef alive = colony.spawnEntity(null, 0, Caste.WORKER, null, 50f, 50f, 5f);
        EntityRef dead = colony.spawnEntity(null, 0, Caste.WORKER, null, 50f, 50f, 5f);

        dead.takeDamage(100); // Kill this worker

        var living = colony.getLivingIndividuals();
        assertEquals(1, living.size());
        assertTrue(living.contains(alive));
        assertFalse(living.contains(dead));
    }

    @Test
    void testCountByCaste() {
        EntityRef worker1 = colony.spawnEntity(null, 0, Caste.WORKER, null, 50f, 50f, 5f);
        EntityRef worker2 = colony.spawnEntity(null, 0, Caste.WORKER, null, 50f, 50f, 5f);
        EntityRef soldier = colony.spawnEntity(null, 0, Caste.SOLDIER, null, 50f, 50f, 5f);


        assertEquals(2, colony.countByCaste(Caste.WORKER));
        assertEquals(1, colony.countByCaste(Caste.SOLDIER));
    }

    static class TestListener implements ColonyListener {
        boolean birthCalled = false;
        boolean deathCalled = false;

        @Override
        public void onBirth(Colony c, EntityRef ind) {
            birthCalled = true;
        }

        @Override
        public void onDeath(Colony c, EntityRef ind) {
            deathCalled = true;
        }
    }

    @Test
    void testColonyListener() {
        TestListener listener = new TestListener();
        colony.addListener(listener);

        EntityRef worker = colony.spawnEntity(null, 0, Caste.WORKER, null, 50f, 50f, 5f);

        assertTrue(listener.birthCalled);
    }

    @Test
    void testHasQueen() {
        assertFalse(colony.hasQueen());

        EntityRef queen = colony.spawnEntity(null, 0, Caste.QUEEN, null, 50f, 50f, 5f);

        assertTrue(colony.hasQueen());
    }
}
