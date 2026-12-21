/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;

import org.junit.jupiter.api.Test;
import org.swarmforge.core.behavior.rl.QTable;
import org.swarmforge.core.behavior.rl.RLState;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.ResourceType;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.engine.DodSimdStepHelper;
import org.swarmforge.core.species.DefaultSpecies;
import org.swarmforge.core.world.DayNightCycle;
import org.swarmforge.core.world.SeasonManager;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guardrail tests locking Pass 4 fixes across Simulation, SimulationSnapshot, SimulationHistory,
 * SeasonManager, DayNightCycle, ColonyResourceManager, MacroForagingSystem, QTable, and DodSimdStepHelper.
 */
public class Pass4CoreGuardrailTest {

    @Test
    public void testAddColonyNullDoesNotPoisonListAndPreservesResources() {
        Terrarium t = new Terrarium(16, 16, 16);
        Simulation sim = new Simulation(t, 42L);
        assertDoesNotThrow(() -> sim.addColony((Colony) null));
        assertTrue(sim.getColonies().isEmpty());

        Colony col = new Colony(new DefaultSpecies(), 8f, 8f, 8f);
        col.setFoodStored(123.5f);
        col.setWaterStored(77.0f);
        sim.addColony(col);
        assertEquals(123.5f, col.getFoodStored(), 0.01f, "addColony must not wipe stored food");
        assertEquals(77.0f, col.getResourceAmount(ResourceType.WATER), 0.01f, "setWaterStored must sync resources map");
    }

    @Test
    public void testSeasonManagerTransitionProgressUsesAstronomicalStarts() {
        Terrarium t = new Terrarium(16, 16, 16);
        Simulation sim = new Simulation(t, 42L);
        SeasonManager sm = new SeasonManager(sim);
        sm.setDayOfYear(79); // Vernal equinox (start of SPRING)
        assertEquals(0.0f, sm.getTransitionProgress(), 0.02f);
        sm.setDayOfYear(172); // Summer solstice (start of SUMMER)
        assertEquals(0.0f, sm.getTransitionProgress(), 0.02f);
        sm.setTicksPerDay(0);
        assertDoesNotThrow(sm::tick);
    }

    @Test
    public void testDayNightCycleClampsNonPositiveTicksPerDay() {
        DayNightCycle dnc = new DayNightCycle();
        dnc.setTicksPerDay(0);
        assertDoesNotThrow(dnc::tick);
    }

    @Test
    public void testSimulationHistoryTruncateAfterNonMonotonicRingBuffer() {
        Terrarium t = new Terrarium(16, 16, 16);
        Simulation sim = new Simulation(t, 42L);
        SimulationHistory history = new SimulationHistory(8, 1);
        for (int i = 0; i < 4; i++) {
            sim.tick();
            history.record(SimulationSnapshot.capture(sim));
        }
        history.truncateAfter(2);
        assertNotNull(history.getLatest());
        assertEquals(2L, history.getLatest().getTick());
    }

    @Test
    public void testMacroForagingWindDriftCrabbingCompensatesCrosswind() {
        // Meteorological wind-FROM convention: course East (90 deg), wind FROM North (0 deg) -> crab North (< 90 deg)
        float heading = MacroForagingSystem.calculateFlightHeadingWithWindDrift(90.0f, 10.0f, 5.0f, 0.0f);
        assertTrue(heading > 0.0f && heading < 90.0f, "Expected northward crabbing into crosswind, got: " + heading);
    }

    @Test
    public void testQTableGetMaxQRespectsImplicitZeroForUnvisitedActions() {
        QTable qt = new QTable();
        RLState state = new RLState(false, RLState.PheromoneDirection.NONE, RLState.PheromoneDirection.NONE, false, false);
        qt.update(state, QTable.RLAction.MOVE_FORWARD, -5.0, state);
        assertEquals(0.0, qt.getMaxQ(state), 1e-6, "Unvisited actions have implicit Q=0.0");
    }

    @Test
    public void testDodSimdStepHelperSkipsDeadSlots() {
        float[] px = {1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f};
        float[] py = new float[8];
        float[] pz = new float[8];
        float[] vx = {10f, 10f, 10f, 10f, 10f, 10f, 10f, 10f};
        float[] vy = new float[8];
        float[] vz = new float[8];
        float[] e = {50f, 50f, 50f, 50f, 50f, 50f, 50f, 50f};
        byte[] al = {1, 0, 1, 0, 1, 1, 1, 1};
        DodSimdStepHelper.integrateSimd(px, py, pz, vx, vy, vz, e, al, 0, 8, 1.0f, 1.0f);
        assertEquals(2f, px[1], 1e-6f, "Dead slot position must not advance");
        assertEquals(50f, e[1], 1e-6f, "Dead slot energy must not decay");
        assertEquals(11f, px[0], 1e-6f, "Alive slot position must advance");
        assertEquals(49f, e[0], 1e-6f, "Alive slot energy must decay");
    }
}
