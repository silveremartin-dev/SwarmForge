/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.junit.jupiter.api.Test;
import org.swarmforge.core.behavior.ReasoningArchitecture;
import org.swarmforge.core.behavior.rl.OnnxBrainArchitecture;
import org.swarmforge.core.diplomacy.RelationshipStatus;
import org.swarmforge.core.epidemiology.IndividualInfection;
import org.swarmforge.core.epidemiology.InfectionState;
import org.swarmforge.core.epidemiology.PathogenType;
import org.swarmforge.core.genetics.Genome;
import org.swarmforge.core.species.DefaultSpecies;
import org.swarmforge.core.species.Species;
import org.swarmforge.core.species.SpeciesRegistry;
import org.swarmforge.core.structure.physics.NestType;
import org.swarmforge.core.structure.physics.NestVoxelGrid;

import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guardrail tests locking Block 2 fixes (energy normalization, mass conservation in REST,
 * epidemiology incubation reset, resource double-counting, voxel Y-up mapping, southern seasons,
 * diplomacy mutual neutrality, JSON species preservation, and deterministic genetics).
 */
public class Block2BiologyAndAiGuardrailTest {

    @Test
    public void testEntityRefEnergyLevelNormalizedAndOnnxObs() {
        Colony colony = new Colony(new DefaultSpecies(), 10f, 10f, 5f);
        EntityRef ant = colony.createWorkers(1).get(0);
        ant.setEnergy(20.0f);
        ant.setHunger(40.0f);
        assertEquals(0.2f, ant.getEnergyLevel(), 1e-4f);
        float[] obs = OnnxBrainArchitecture.buildObservationVector(ant, null);
        assertEquals(0.2f, obs[0], 1e-4f);
        assertEquals(0.4f, obs[1], 1e-4f);
    }

    @Test
    public void testRestDoesNotCreateFreeFoodOrWater() {
        Colony colony = new Colony(new DefaultSpecies(), 10f, 10f, 5f);
        colony.setFoodStored(0f);
        colony.consumeResource(ResourceType.WATER, colony.getResourceAmount(ResourceType.WATER));
        EntityRef ant = colony.createWorkers(1).get(0);
        ant.setHunger(60.0f);
        ant.setThirst(50.0f);
        ant.setEnergy(30.0f);
        EntityActionExecutor.executeAction(ant, ReasoningArchitecture.Action.rest(), colony);
        assertEquals(60.0f, ant.getHunger(), 1e-4f, "REST must not reduce hunger with 0 colony food");
        assertEquals(50.0f, ant.getThirst(), 1e-4f, "REST must not reduce thirst with 0 colony water");
    }

    @Test
    public void testIndividualInfectionResetsIncubationAfterGrooming() {
        IndividualInfection inf = new IndividualInfection(UUID.randomUUID());
        inf.exposeToSpores(PathogenType.BEAUVERIA_BASSIANA, 0.5f);
        assertEquals(InfectionState.EXPOSED, inf.getState());
        float almostFull = PathogenType.BEAUVERIA_BASSIANA.getIncubationSeconds() * 0.9f;
        inf.tick(1.0f, almostFull);
        assertEquals(InfectionState.EXPOSED, inf.getState());
        inf.groomSporeLoad(1.0f);
        assertEquals(InfectionState.SUSCEPTIBLE, inf.getState());
        inf.exposeToSpores(PathogenType.BEAUVERIA_BASSIANA, 0.8f);
        assertEquals(InfectionState.EXPOSED, inf.getState());
        inf.tick(1.0f, PathogenType.BEAUVERIA_BASSIANA.getIncubationSeconds() * 0.2f);
        assertEquals(InfectionState.EXPOSED, inf.getState());
    }

    @Test
    public void testColonyResourceBootstrapNoDoubleCounting() {
        ColonyResourceManager mgr = new ColonyResourceManager();
        mgr.bootstrapDefaultResources(new DefaultSpecies(), "Lasius niger", 50);
        assertEquals(mgr.getResourceAmount(ResourceType.WATER), mgr.getWaterStored(), 1e-3f);
        assertEquals(mgr.getResourceAmount(ResourceType.PROTEIN) + mgr.getResourceAmount(ResourceType.INSECT),
                mgr.getProteinStored(), 1e-3f);
        float expectedBiomass = mgr.getFoodStored() + mgr.getWaterStored() + 50 * 10.0f;
        assertEquals(expectedBiomass, mgr.calculateTotalBiomass(50), 1e-3f);
    }

    @Test
    public void testNestVoxelGridWorldToVoxelMatchesYUpConvention() {
        NestVoxelGrid grid = new NestVoxelGrid(16, 16, 16, NestType.values()[0]);
        int[] surfaceCoord = grid.worldToVoxel(10f, 10f, 16f, 10f, 10f, 16f);
        int[] deepCoord = grid.worldToVoxel(10f, 10f, 10f, 10f, 10f, 16f);
        assertEquals(8, surfaceCoord[0]);
        assertEquals(14, surfaceCoord[1]);
        assertEquals(8, surfaceCoord[2]);
        assertEquals(8, deepCoord[1]);
    }

    @Test
    public void testSouthernHemisphereSummerIsInDecember() {
        Colony colony = new Colony(new DefaultSpecies(), 10f, 10f, 5f);
        ColonyDemographicsSpawner spawner = new ColonyDemographicsSpawner(colony);
        double decActivity = spawner.calculateSurfaceActivityRatio(355, 12.0f, 22.0f, -60.0);
        double junActivity = spawner.calculateSurfaceActivityRatio(172, 12.0f, 22.0f, -60.0);
        assertTrue(decActivity > junActivity, "Southern hemisphere December solar activity should exceed June");
    }

    @Test
    public void testDiplomacyTributeCreatesMutualNeutrality() {
        Colony a = new Colony(new DefaultSpecies(), 5f, 5f, 5f);
        Colony b = new Colony(new DefaultSpecies(), 20f, 20f, 5f);
        a.setFoodStored(100f);
        a.getDiplomacy().declareWar(b.getId());
        b.getDiplomacy().declareWar(a.getId());
        assertTrue(a.getDiplomacy().transferTribute(a, b, 20f));
        assertEquals(RelationshipStatus.NEUTRAL, a.getDiplomacy().getStatus(b.getId()));
        assertEquals(RelationshipStatus.NEUTRAL, b.getDiplomacy().getStatus(a.getId()));
    }

    @Test
    public void testTaxonomicArchetypePreservesBombusJsonValues() {
        Species bombus = SpeciesRegistry.getInstance().getSpecies("bombus-terrestris");
        if (bombus != null) {
            assertEquals(22.0f, bombus.getOptimalTempCelsius(), 0.01f);
            assertEquals(1.1f, bombus.getWorkerSpeed(), 0.01f);
        }
    }

    @Test
    public void testDeterministicSeededGenomeAndPredator() {
        Genome p1 = new Genome();
        Genome p2 = new Genome();
        Genome c1 = Genome.crossover(p1, p2, new Random(99L));
        c1.mutate(1.0f, new Random(99L));
        Genome c2 = Genome.crossover(p1, p2, new Random(99L));
        c2.mutate(1.0f, new Random(99L));
        assertEquals(c1.getSpeedMultiplier(), c2.getSpeedMultiplier(), 1e-6f);

        Predator pred = new Predator(PredatorType.SPIDER, 0f, 0f, 10f, 123L);
        pred.moveToward(100f, 0f, 1.0f, 0.1f);
        float xSingle = pred.getX();
        Predator pred2 = new Predator(PredatorType.SPIDER, 0f, 0f, 10f, 123L);
        for (int i = 0; i < 6; i++) {
            pred2.moveToward(100f, 0f, 1.0f, 0.1f / 6.0f);
        }
        assertEquals(xSingle, pred2.getX(), 1e-3f);
    }
}
