/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;

import org.junit.jupiter.api.Test;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.domain.Job;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.domain.TerrariumCell;
import org.swarmforge.core.simulation.disasters.HeatwaveDisaster;
import org.swarmforge.core.simulation.disasters.StormDisaster;
import org.swarmforge.core.species.DefaultSpecies;
import org.swarmforge.core.structure.physics.NestType;
import org.swarmforge.core.structure.physics.NestVoxelGrid;
import org.swarmforge.core.structure.physics.StructuralStabilityAnalyzer;
import org.swarmforge.core.structure.physics.VoxelMaterial;
import org.swarmforge.core.util.SimulationTimeConverter;
import org.swarmforge.core.world.DayNightCycle;
import org.swarmforge.core.world.SoilHydricCoupling;
import org.swarmforge.core.world.WeatherMarkovChain;
import org.swarmforge.core.world.WeatherSystem;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guardrail tests locking Block 3 fixes (world clocks advancing, Z-up disasters, SoilHydricCoupling
 * CFL stability, Markov weather exit from extreme states, SimulationHistory truncation, top-down
 * cave-in stability, StormDisaster cleanup, DayNightCycle phase persistence, and SI time units).
 */
public class Block3WorldAndSimulationGuardrailTest {

    @Test
    public void testWorldClocksAdvanceDuringSimulationTick() {
        Terrarium terrarium = new Terrarium(32, 32, 24);
        Simulation sim = new Simulation(terrarium, 42L);
        sim.setSimulationStepSeconds(60.0f);
        float initialHour = sim.getWeather().getTimeOfDay();
        float initialPhase = sim.getDayNightCycle().getPhase();
        for (int i = 0; i < 10; i++) {
            sim.tick();
        }
        assertNotEquals(initialHour, sim.getWeather().getTimeOfDay(), "Weather clock must advance on tick");
        assertNotEquals(initialPhase, sim.getDayNightCycle().getPhase(), "DayNightCycle must advance on tick");
    }

    @Test
    public void testSoilHydricCouplingCflStabilityAtCoarseStep() {
        SoilHydricCoupling soil = new SoilHydricCoupling(16);
        for (int i = 0; i < 200; i++) {
            soil.tick(5.0f, 0.0f, 35.0f, 15.0f, 1.0f);
        }
        for (int z = 0; z < 16; z++) {
            float t = soil.getTemperatureAtDepth(z);
            assertTrue(Float.isFinite(t), "Soil temperature must remain finite at depth " + z);
            assertTrue(t >= -50.0f && t <= 80.0f, "Soil temperature out of physical range: " + t);
        }
    }

    @Test
    public void testHeatwaveDamagesSurfaceAntNotBedrockAnt() {
        Terrarium terrarium = new Terrarium(16, 16, 20);
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z <= 12; z++) {
                    terrarium.setCell(TerrariumCell.earth(x, y, z));
                }
            }
        }
        Simulation sim = new Simulation(terrarium, 42L);
        Colony col = new Colony(new DefaultSpecies(), 8f, 8f, 12f);
        sim.addColony(col);
        EntityRef surfaceAnt = col.createWorkers(1).get(0);
        surfaceAnt.setPosition(8f, 8f, 12.5f);
        EntityRef deepAnt = col.createQueens(1).get(0);
        deepAnt.setPosition(8f, 8f, 1.0f);
        float surfaceHp0 = surfaceAnt.getHealth();
        float deepHp0 = deepAnt.getHealth();

        HeatwaveDisaster hw = new HeatwaveDisaster(1.0f, 5);
        hw.trigger(sim, terrarium);
        assertTrue(surfaceAnt.getHealth() < surfaceHp0, "Surface ant must take heatwave damage");
        assertEquals(deepHp0, deepAnt.getHealth(), 1e-4f, "Deep bedrock ant must be shielded from heatwave");
    }

    @Test
    public void testWeatherMarkovChainExitsAllExtremeStates() {
        WeatherMarkovChain.WeatherState[] extremes = {
                WeatherMarkovChain.WeatherState.HAIL,
                WeatherMarkovChain.WeatherState.BLIZZARD,
                WeatherMarkovChain.WeatherState.TEMPEST,
                WeatherMarkovChain.WeatherState.HEATWAVE,
                WeatherMarkovChain.WeatherState.DROUGHT
        };
        for (WeatherMarkovChain.WeatherState extreme : extremes) {
            WeatherMarkovChain chain = new WeatherMarkovChain();
            chain.setCurrentState(extreme);
            boolean exited = false;
            for (int h = 0; h < 200; h++) {
                if (chain.update(1.0f, 20.0f, 60.0f, 10.0f, 2.0f, 0.0f, 45.0) != extreme) {
                    exited = true;
                    break;
                }
            }
            assertTrue(exited, "Markov chain must exit extreme state " + extreme);
        }
    }

    @Test
    public void testSimulationHistoryTruncateAfterPreservesHead() {
        Terrarium terrarium = new Terrarium(16, 16, 16);
        Simulation sim = new Simulation(terrarium, 42L);
        SimulationHistory history = new SimulationHistory(32, 1);
        for (int i = 0; i < 10; i++) {
            sim.tick();
            history.record(SimulationSnapshot.capture(sim));
        }
        history.truncateAfter(5);
        assertNotNull(history.getLatest(), "Latest snapshot must not be null after truncateAfter");
        assertEquals(5L, history.getLatest().getTick());
        assertEquals(5, history.getCount());
    }

    @Test
    public void testStructuralStabilityCollapsesAtMostOneLayerPerColumnPerStep() {
        NestVoxelGrid grid = new NestVoxelGrid(5, 8, 5, NestType.values()[0]);
        // Carve a single gallery voxel at (2, 1, 2) under loose sand layers y=2..6
        grid.getVoxel(2, 1, 2).setMaterial(VoxelMaterial.AIR);
        for (int y = 2; y < 7; y++) {
            grid.getVoxel(2, y, 2).setMaterial(VoxelMaterial.SAND);
        }
        StructuralStabilityAnalyzer analyzer = new StructuralStabilityAnalyzer();
        var events = analyzer.evaluateAndTriggerCaveIns(grid, 1.0f, new Random(1L));
        long columnEvents = events.stream().filter(e -> e.x() == 2 && e.z() == 2).count();
        assertTrue(columnEvents <= 1, "At most one layer per (x,z) column may collapse in a single tick");
    }

    @Test
    public void testStormDisasterCleansUpOnFinalTick() {
        Terrarium terrarium = new Terrarium(16, 16, 16);
        Simulation sim = new Simulation(terrarium, 42L);
        StormDisaster storm = new StormDisaster(1.0f, 10);
        storm.trigger(sim, terrarium);
        for (int i = 0; i < 9; i++) {
            storm.tick(sim, terrarium);
        }
        assertTrue(storm.isFinished());
        assertEquals(0.0f, sim.getWeather().getRainfall(), 1e-4f);
    }

    @Test
    public void testDayNightCycleSetPhasePersistsAndSiTimeUnits() {
        DayNightCycle dnc = new DayNightCycle();
        dnc.setPhase(0.5f);
        dnc.tick();
        assertTrue(dnc.getPhase() >= 0.5f && dnc.getPhase() < 0.51f, "setPhase must not snap back to 0");
        String twoDays = SimulationTimeConverter.formatSeconds(2 * 86400.0);
        assertEquals("2 d", twoDays);
    }

    @Test
    public void testWeatherHeatwaveIsClearNotOvercast() {
        WeatherSystem ws = new WeatherSystem(45.0, 200.0);
        ws.triggerClimateEvent(WeatherMarkovChain.WeatherState.HEATWAVE);
        assertTrue(ws.getCloudCover() <= 15.0f, "Heatwave should have clear skies, not 95% cloud cover");
    }
}
