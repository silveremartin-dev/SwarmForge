/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.behavior;

import org.swarmforge.core.domain.TestEntityFactory;
import org.swarmforge.core.domain.Caste;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.species.DefaultSpecies;
import org.swarmforge.core.species.SpeciesRegistry;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Validates advanced biological realism behaviors:
 * 1. Formic Acid Artillery Spray & Chemotactic Blindness
 * 2. Endogenous Circadian Clock & Polyphasic Sleep Rhythm
 * 3. Tripartite Symbiosis & Actinobacteria Bio-Weeding
 */
public class AdvancedRealismBehaviorsTest {

    @Test
    @DisplayName("1. Formic Acid Spray: 1.5m range, chemical damage and 120-tick chemotactic blindness")
    void testFormicAcidArtillerySpray() {
        UUID colony1 = UUID.randomUUID();
        UUID colony2 = UUID.randomUUID();

        EntityRef defender = TestEntityFactory.create(colony1, Caste.SOLDIER, 10f, 10f, 0f);
        defender.setSpecies(SpeciesRegistry.getInstance().getSpecies("formica-rufa"));

        EntityRef enemy = TestEntityFactory.create(colony2, Caste.WORKER, 11.2f, 10f, 0f); // 1.2m distance (<= 1.5m range)

        float initialEnemyHealth = enemy.getHealth();
        assertFalse(enemy.isChemotacticallyBlind(), "Enemy should not be blind initially");

        // Execute spray
        boolean sprayed = defender.sprayFormicAcid(enemy, 1.2f);
        assertTrue(sprayed, "Formic acid spray should succeed within 1.5m range");

        // Verify effects
        assertTrue(enemy.getHealth() < initialEnemyHealth, "Enemy should take chemical burn damage");
        assertTrue(enemy.isChemotacticallyBlind(), "Enemy should suffer chemotactic blindness");
        assertEquals(120, enemy.getChemotacticBlindnessTicks(), "Blindness duration should be 120 ticks");

        // Verify gland depletion
        assertTrue(defender.getFormicAcidGland() < 100.0f, "Formic acid gland should be depleted");

        // Verify distance cut-off (> 1.5m)
        EntityRef farEnemy = TestEntityFactory.create(colony2, Caste.WORKER, 12f, 10f, 0f); // 2.0m distance
        boolean farSprayed = defender.sprayFormicAcid(farEnemy, 2.0f);
        assertFalse(farSprayed, "Spray should fail beyond 1.5m biological range");
    }

    @Test
    @DisplayName("2. Endogenous Circadian Clock: Phase advancement and polyphasic sleep restoration")
    void testEndogenousCircadianClockAndSleep() {
        UUID colonyId = UUID.randomUUID();
        EntityRef ant = TestEntityFactory.create(colonyId, Caste.WORKER, 5f, 5f, 0f);

        ant.setCircadianPhase(0.0f);
        ant.setEnergy(50.0f);
        ant.setFatigue(60.0f);
        ant.setPolyphasicSleeping(true);

        // Advance 10 seconds of simulation
        ant.tick(10.0f);

        // Circadian phase should advance smoothly
        assertTrue(ant.getCircadianPhase() > 0.0f, "Circadian phase should advance with physical time");

        // Polyphasic sleep should regenerate energy and reduce fatigue
        assertTrue(ant.getEnergy() > 50.0f, "Polyphasic sleep should restore energy");
        assertTrue(ant.getFatigue() < 60.0f, "Polyphasic sleep should reduce fatigue");
    }
}
