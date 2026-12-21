/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;

import org.junit.jupiter.api.Test;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.event.EventBus;
import org.swarmforge.core.event.SimulationEvent;
import org.swarmforge.core.gpu.SparsePheromoneGrid;
import org.swarmforge.core.spatial.Morton3D;
import org.swarmforge.core.spatial.SpatialHashMap;
import org.swarmforge.core.species.DefaultSpecies;
import org.swarmforge.core.species.Species;
import org.swarmforge.core.species.TaxonomicArchetypeApplier;
import org.swarmforge.core.world.Season;
import org.swarmforge.core.world.WaterTable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guardrail tests locking Pass 2 fixes across SpatialHashMap, TunnelNetwork, TaxonomicArchetypeApplier,
 * Season, WaterTable, SimulationTimeMachine/History, EventBus, and SparsePheromoneGrid.
 */
public class Pass2CoreGuardrailTest {

    @Test
    public void testSpatialHashMapUpdateDoesNotAliasFreeSlotOrLoop() {
        SpatialHashMap<String> map = new SpatialHashMap<>(2.0f);
        map.insert("A", 0f, 0f, 0f);
        map.update("A", 0f, 0f, 0f, 10f, 10f, 10f);
        map.insert("B", 10f, 10f, 10f);
        assertEquals(2, map.size());
        List<String> found = map.queryRadius(10f, 10f, 10f, 1.0f);
        assertEquals(2, found.size());
        assertTrue(found.contains("A"));
        assertTrue(found.contains("B"));
    }

    @Test
    public void testSpatialHashMapRemoveRecyclesSlots() throws Exception {
        SpatialHashMap<String> map = new SpatialHashMap<>(2.0f);
        for (int i = 0; i < 500; i++) {
            String key = "E" + i;
            map.insert(key, 1f, 1f, 1f);
            assertTrue(map.remove(key));
        }
        assertEquals(0, map.size());
        var countField = SpatialHashMap.class.getDeclaredField("count");
        countField.setAccessible(true);
        assertEquals(1, countField.getInt(map), "Removed slots must be recycled via freeSlots");
    }

    @Test
    public void testTunnelNetworkBridgeNearbyNetworksCreatesEdges() {
        Colony a = new Colony(new DefaultSpecies(), 10f, 10f, 10f);
        Colony b = new Colony(new DefaultSpecies(), 12f, 10f, 10f);
        TunnelNetwork netA = a.getTunnelNetwork();
        TunnelNetwork netB = b.getTunnelNetwork();
        int edgesBeforeA = netA.getEdges().size();
        int edgesBeforeB = netB.getEdges().size();
        TunnelNetwork.bridgeNearbyNetworks(netA, netB, false);
        assertTrue(netA.getEdges().size() > edgesBeforeA, "netA should gain a bridge edge");
        assertTrue(netB.getEdges().size() > edgesBeforeB, "netB should gain a bridge edge");
    }

    @Test
    public void testTaxonomicArchetypeGenusOverridesAttaAndCamponotus() {
        DefaultSpecies atta = new DefaultSpecies();
        TaxonomicArchetypeApplier.apply(atta, "Atta", Species.InsectOrder.ANT);
        assertEquals("FUNGUS", atta.getPrimaryDiet());

        DefaultSpecies campo = new DefaultSpecies();
        TaxonomicArchetypeApplier.apply(campo, "Camponotus", Species.InsectOrder.ANT);
        assertEquals("WOOD_TUNNELS", campo.getNestType());
    }

    @Test
    public void testSeasonFromDayOfYearMatchesAstronomicalCalendar() {
        assertEquals(Season.WINTER, Season.fromDayOfYear(1));
        assertEquals(Season.SPRING, Season.fromDayOfYear(79));
        assertEquals(Season.SUMMER, Season.fromDayOfYear(172));
        assertEquals(Season.FALL, Season.fromDayOfYear(266));
        assertEquals(Season.WINTER, Season.fromDayOfYear(355));
    }

    @Test
    public void testWaterTableScalesByDeltaHours() {
        WaterTable wt = new WaterTable(20, 6);
        float initialSat = wt.getSaturation();
        for (int i = 0; i < 10; i++) {
            wt.tick(10.0f, 0.0f, 1.0f / 3600.0f);
        }
        assertTrue(wt.getSaturation() - initialSat < 0.01f, "10s of light rain must not saturate water table");
    }

    @Test
    public void testSimulationResetClearsElapsedTimeAndInitialSnapshot() {
        Terrarium t = new Terrarium(16, 16, 16);
        Simulation sim = new Simulation(t, 42L);
        sim.recordInitialSnapshot();
        for (int i = 0; i < 5; i++) sim.tick();
        assertTrue(sim.getAccumulatedSimulationSeconds() > 0.0);
        sim.reset(0);
        assertEquals(0.0, sim.getAccumulatedSimulationSeconds(), 1e-6);
        assertNull(sim.getHistory().getLatest());
    }

    @Test
    public void testEventBusDoesNotRecycleQueuedSimulationEvent() {
        boolean prevRec = true;
        EventBus.getInstance().setRecordingEnabled(false);
        try {
            SimulationEvent ev = SimulationEvent.obtain(
                    SimulationEvent.EventType.MILESTONE_REACHED,
                    SimulationEvent.Severity.INFO, 1L, "Keep intact", null);
            EventBus.getInstance().publish(ev);
            assertNotNull(ev.getType());
            assertEquals("Keep intact", ev.getMessage());
        } finally {
            EventBus.getInstance().setRecordingEnabled(prevRec);
        }
    }

    @Test
    public void testSparsePheromoneGridRejectsNaNAndOutOfBounds() {
        SparsePheromoneGrid grid = new SparsePheromoneGrid(16, 16, 16);
        grid.deposit(5, 5, 5, 0, Float.NaN);
        assertEquals(0.0f, grid.read(5, 5, 5, 0), 1e-6f);
        grid.putEntry(Morton3D.encode(999, 999, 999), new float[]{1f});
        assertTrue(grid.getAllEntries().isEmpty());
    }
}
