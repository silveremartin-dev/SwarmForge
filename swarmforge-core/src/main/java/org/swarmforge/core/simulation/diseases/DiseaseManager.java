/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation.diseases;

import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.simulation.Simulation;
import org.swarmforge.core.event.SimulationEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Random;

/**
 * Disease management system for tracking and processing infections.
 * Handles infection tracking, transmission, recovery, and statistics.
 *
 * @author Gemini AI Assistant
 * @author Silvère Martin-Michiellot
 */
public class DiseaseManager {

    private final Simulation simulation;
    private Random random;

    // Track infections: EntityRef UUID -> (Disease, ticks infected, direct EntityRef ref for O(1) lookup)
    private final Map<UUID, InfectionRecord> infections = new ConcurrentHashMap<>();
    private final Map<UUID, EntityRef> infectedRefs = new ConcurrentHashMap<>();

    // Available diseases
    private final List<Disease> diseases = new ArrayList<>();

    // Statistics
    private int totalInfections = 0;
    private int totalRecoveries = 0;
    private int totalDeaths = 0;

    /**
     * Infection record.
     */
    public record InfectionRecord(Disease disease, int ticksInfected, long startTick) {
    }

    public DiseaseManager(Simulation simulation) {
        this.simulation = simulation;
        this.random = (simulation != null && simulation.getRandom() != null) ? simulation.getRandom() : new Random(1337L);

        // Register all biological pathogen and parasite types
        diseases.add(new FungalInfection());
        diseases.add(new BacterialGutInfection());
        diseases.add(new MiteInfestation());
    }

    public void setRandom(Random rng) {
        if (rng != null) this.random = rng;
    }

    public void clear() {
        infections.clear();
        infectedRefs.clear();
        totalInfections = 0;
        totalRecoveries = 0;
        totalDeaths = 0;
    }

    /**
     * Process all infections for one tick.
     */
    public void tick() {
        tick(org.swarmforge.core.util.SimulationTimeConverter.STEP_60HZ_SECONDS);
    }

    public void tick(float deltaSeconds) {
        if (infections.isEmpty()) {
            return;
        }
        List<UUID> cured = new ArrayList<>();
        List<UUID> died = new ArrayList<>();

        for (var entry : infections.entrySet()) {
            UUID individualId = entry.getKey();
            InfectionRecord record = entry.getValue();

            // O(1) lookup via cached reference, fallback only if absent
            EntityRef individual = infectedRefs.get(individualId);
            if (individual == null) {
                individual = findIndividual(individualId);
                if (individual != null) infectedRefs.put(individualId, individual);
            }

            if (individual == null || !individual.isAlive()) {
                died.add(individualId);
                continue;
            }

            // Bidirectional sync: if SocialImmunityManager cleared the colony registry entry, mark cured
            if (wasClearedBySocialImmunity(individual)) {
                cured.add(individualId);
                continue;
            }

            // Process disease effects in seconds
            boolean recovered = record.disease.processTick(
                    individual, simulation, record.ticksInfected, deltaSeconds);

            if (recovered) {
                cured.add(individualId);
            } else if (!individual.isAlive()) {
                died.add(individualId);
            } else {
                // Update tick count
                infections.put(individualId, new InfectionRecord(
                        record.disease, record.ticksInfected + 1, record.startTick));
            }
        }

        // Remove cured/dead
        for (UUID id : cured) {
            infections.remove(id);
            EntityRef ind = infectedRefs.remove(id);
            removeFromColonyRegistry(ind);
            totalRecoveries++;
        }
        for (UUID id : died) {
            infections.remove(id);
            EntityRef ind = infectedRefs.remove(id);
            removeFromColonyRegistry(ind);
            totalDeaths++;
        }

        // Check for new transmissions
        checkTransmissions();
    }

    /**
     * Check for disease transmission between individuals.
     */
    private void checkTransmissions() {
        float transmissionRadius = 5.0f;

        for (var entry : new ArrayList<>(infections.entrySet())) {
            UUID sourceId = entry.getKey();
            InfectionRecord record = entry.getValue();

            // Only transmit after incubation
            if (record.ticksInfected < record.disease.getIncubationPeriod()) {
                continue;
            }

            EntityRef source = infectedRefs.get(sourceId);
            if (source == null) source = findIndividual(sourceId);
            if (source == null || !source.isAlive())
                continue;

            // Find nearby individuals
            var nearby = simulation.getSpatialIndex().queryRadius(
                    source.getX(), source.getY(), source.getZ(), transmissionRadius);

            for (EntityRef target : nearby) {
                if (target == source)
                    continue;
                if (!target.isAlive())
                    continue;
                if (isInfected(target.getId()))
                    continue;
                if (!record.disease.canInfect(target.getCaste()))
                    continue;

                float dist = distance(source, target);

                if (record.disease.attemptInfection(source, target, dist)) {
                    // Social Immunity & Allogrooming Spore Defense Check
                    float socialImmunityDefense = 0.0f;
                    if (target.getSpecies() != null) {
                        float grooming = target.getSpecies().getGroomingDefenseEfficacy();
                        float resistance = target.getSpecies().getPathogenResistance();
                        socialImmunityDefense = grooming * 0.55f + resistance * 0.35f;
                    }

                    // Successful allogrooming & social sanitization prevents infection
                    if (random.nextFloat() >= socialImmunityDefense) {
                        infect(target, record.disease);
                    }
                }
            }
        }
    }

    /**
     * Infect an individual with a disease.
     */
    public void infect(EntityRef individual, Disease disease) {
        if (individual == null || !individual.isAlive())
            return;
        UUID id = individual.getId();
        if (isInfected(id))
            return;

        infections.put(id, new InfectionRecord(
                disease, 0, simulation.getTickCount()));
        infectedRefs.put(id, individual);
        syncToColonyRegistry(individual, disease);
        totalInfections++;

        simulation.queueEvent(new SimulationEvent(SimulationEvent.EventType.INFO,
                simulation.getTickCount(),
                individual.getCaste() + " infected with " + disease.getName()));
    }

    /**
     * Start an outbreak of a disease.
     * 
     * @param disease           Disease to spread
     * @param initialInfections Number of initial infected
     */
    public void startOutbreak(Disease disease, int initialInfections) {
        List<EntityRef> allIndividuals = getAllIndividuals();

        if (allIndividuals.isEmpty())
            return;

        int infected = 0;
        int attempts = 0;

        while (infected < initialInfections && attempts < initialInfections * 10) {
            EntityRef target = allIndividuals.get(random.nextInt(allIndividuals.size()));

            if (target.isAlive() && !isInfected(target.getId()) &&
                    disease.canInfect(target.getCaste())) {
                infect(target, disease);
                infected++;
            }
            attempts++;
        }

        simulation.queueEvent(new SimulationEvent(SimulationEvent.EventType.INFO,
                simulation.getTickCount(),
                "Disease outbreak: " + disease.getName() + " (" + infected + " initial cases)"));
    }

    /**
     * Cure an individual.
     */
    public boolean cure(EntityRef individual) {
        if (individual == null) return false;
        UUID id = individual.getId();
        if (infections.remove(id) != null) {
            infectedRefs.remove(id);
            removeFromColonyRegistry(individual);
            totalRecoveries++;
            simulation.queueEvent(new SimulationEvent(SimulationEvent.EventType.INFO,
                    simulation.getTickCount(),
                    individual.getCaste() + " was cured"));
            return true;
        }
        return false;
    }

    private void syncToColonyRegistry(EntityRef individual, Disease disease) {
        if (individual == null || simulation == null || individual.getColonyId() == null) return;
        for (Colony col : simulation.getColonies()) {
            if (individual.getColonyId().equals(col.getId())) {
                var pathogen = (disease instanceof FungalInfection)
                        ? org.swarmforge.core.epidemiology.PathogenType.METARHIZIUM
                        : org.swarmforge.core.epidemiology.PathogenType.MICROSPORIDIA;
                var inf = col.getInfectionRegistry().computeIfAbsent(
                        individual.getId(),
                        org.swarmforge.core.epidemiology.IndividualInfection::new);
                inf.exposeToSpores(pathogen, 0.25f);
                break;
            }
        }
    }

    private void removeFromColonyRegistry(EntityRef individual) {
        if (individual == null || simulation == null || individual.getColonyId() == null) return;
        for (Colony col : simulation.getColonies()) {
            if (individual.getColonyId().equals(col.getId())) {
                col.getInfectionRegistry().remove(individual.getId());
                break;
            }
        }
    }

    private boolean wasClearedBySocialImmunity(EntityRef individual) {
        if (individual == null || simulation == null || individual.getColonyId() == null) return false;
        for (Colony col : simulation.getColonies()) {
            if (individual.getColonyId().equals(col.getId())) {
                var inf = col.getInfectionRegistry().get(individual.getId());
                if (inf == null) return false;
                var st = inf.getState();
                return (st == org.swarmforge.core.epidemiology.InfectionState.SUSCEPTIBLE
                        || st == org.swarmforge.core.epidemiology.InfectionState.IMMUNE)
                        && inf.getCuticularSporeLoad() <= 0.05f;
            }
        }
        return false;
    }

    /** Check if an individual is infected (O(1) UUID lookup). */
    public boolean isInfected(UUID individualId) {
        return individualId != null && infections.containsKey(individualId);
    }

    /** Check if an individual is infected by string UUID. */
    public boolean isInfected(String individualId) {
        if (individualId == null) return false;
        try { return infections.containsKey(UUID.fromString(individualId)); }
        catch (IllegalArgumentException e) { return false; }
    }

    /** Get the infection record for an individual (O(1) UUID lookup). */
    public InfectionRecord getInfection(UUID individualId) {
        return individualId != null ? infections.get(individualId) : null;
    }

    /** Get the infection record for an individual by string UUID. */
    public InfectionRecord getInfection(String individualId) {
        if (individualId == null) return null;
        try { return infections.get(UUID.fromString(individualId)); }
        catch (IllegalArgumentException e) { return null; }
    }

    /**
     * Get current number of active infections.
     */
    public int getActiveInfections() {
        return infections.size();
    }

    /**
     * Get breakdown of infections by disease.
     */
    public Map<String, Integer> getInfectionBreakdown() {
        Map<String, Integer> breakdown = new ConcurrentHashMap<>();
        for (InfectionRecord record : infections.values()) {
            breakdown.merge(record.disease.getName(), 1, (a, b) -> a + b);
        }
        return breakdown;
    }

    // Statistics
    public int getTotalInfections() {
        return totalInfections;
    }

    public int getTotalRecoveries() {
        return totalRecoveries;
    }

    public int getTotalDeaths() {
        return totalDeaths;
    }

    /**
     * Register a new disease type.
     */
    public void registerDisease(Disease disease) {
        diseases.add(disease);
    }

    /**
     * Get all registered diseases.
     */
    public List<Disease> getDiseases() {
        return new ArrayList<>(diseases);
    }

    // Helper methods

    private EntityRef findIndividual(UUID id) {
        if (id == null) return null;
        for (Colony colony : simulation.getColonies()) {
            EntityRef found = colony.findEntity(id);
            if (found != null && found.isAlive()) {
                return found;
            }
        }
        return null;
    }

    private List<EntityRef> getAllIndividuals() {
        List<EntityRef> all = new ArrayList<>();
        for (Colony colony : simulation.getColonies()) {
            all.addAll(colony.getLivingIndividuals());
        }
        return all;
    }

    private float distance(EntityRef a, EntityRef b) {
        float dx = a.getX() - b.getX();
        float dy = a.getY() - b.getY();
        float dz = a.getZ() - b.getZ();
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
