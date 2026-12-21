/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.simulation;
import org.swarmforge.core.domain.Caste;

import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.event.SimulationEvent;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages territory control and inter-colony warfare.
 * Tracks territory claims, border conflicts, and raid outcomes.
 *
 * @author Gemini AI Assistant
 * @author Silvère Martin-Michiellot
 */
public class TerritoryManager {

    /**
     * Territory cell ownership.
     */
    public record TerritoryCell(int x, int y, UUID ownerColonyId, float controlStrength) {
    }

    /**
     * Conflict event between colonies.
     */
    public record ConflictEvent(
            UUID attackerColony,
            UUID defenderColony,
            int attackerCasualties,
            int defenderCasualties,
            boolean attackerWon,
            long tick) {
    }

    private final Simulation simulation;
    private final Map<Long, TerritoryCell> territoryGrid = new ConcurrentHashMap<>();
    private final List<ConflictEvent> conflictHistory = new ArrayList<>();
    private Random random;

    // Grid settings
    private int cellSize = 5; // Territory cells are 5x5 world units

    // War settings
    private float aggressionRange = 15f;
    private float raidChance = 0.001f;
    private boolean warEnabled = true;

    // Statistics
    private int totalConflicts = 0;
    private int totalCasualties = 0;
    private int tickCounter = 0;
    private static final int UPDATE_INTERVAL_TICKS = 30;

    public TerritoryManager(Simulation simulation) {
        this.simulation = simulation;
        this.random = (simulation != null && simulation.getRandom() != null) ? simulation.getRandom() : new Random(1337L);
    }

    public void setRandom(Random rng) {
        if (rng != null) this.random = rng;
    }

    public void clear() {
        territoryGrid.clear();
        conflictHistory.clear();
        totalConflicts = 0;
        totalCasualties = 0;
        tickCounter = 0;
    }

    /**
     * Update territory and check for conflicts.
     * Throttled to every {@link #UPDATE_INTERVAL_TICKS} ticks (starting at tick 0)
     * to avoid unnecessary per-tick territory map churn.
     */
    public void tick() {
        if (!warEnabled)
            return;

        if ((tickCounter++ % UPDATE_INTERVAL_TICKS) != 0)
            return;

        updateTerritories();
        checkBorderConflicts();
    }

    /**
     * Update territory control based on ant positions.
     */
    private void updateTerritories() {
        Map<Long, Map<UUID, Integer>> cellCounts = new HashMap<>();

        // Count ants per colony per cell
        for (Colony colony : simulation.getColonies()) {
            for (EntityRef ant : colony.getLivingIndividuals()) {
                if (ant.getCaste() == Caste.WORKER ||
                        ant.getCaste() == Caste.SOLDIER) {

                    int cellX = (int) (ant.getX() / cellSize);
                    int cellY = (int) (ant.getY() / cellSize);
                    long cellKey = packCoords(cellX, cellY);

                    cellCounts.computeIfAbsent(cellKey, k -> new HashMap<>())
                            .merge(colony.getId(), 1, (a, b) -> a + b);
                }
            }
        }

        // Determine territory control
        for (var entry : cellCounts.entrySet()) {
            long cellKey = entry.getKey();
            Map<UUID, Integer> counts = entry.getValue();

            // Find dominant colony
            UUID dominant = null;
            int maxCount = 0;
            int totalCount = 0;

            for (var colonyEntry : counts.entrySet()) {
                totalCount += colonyEntry.getValue();
                if (colonyEntry.getValue() > maxCount) {
                    maxCount = colonyEntry.getValue();
                    dominant = colonyEntry.getKey();
                }
            }

            if (dominant != null && maxCount > 0) {
                float strength = (float) maxCount / Math.max(1, totalCount);
                int cx = (int) (cellKey >> 32);
                int cy = (int) cellKey;
                territoryGrid.put(cellKey, new TerritoryCell(cx, cy, dominant, strength));
            }
        }
    }

    /**
     * Check for conflicts at territory borders.
     */
    private void checkBorderConflicts() {
        List<Colony> colonies = simulation.getColonies();

        for (int i = 0; i < colonies.size(); i++) {
            for (int j = i + 1; j < colonies.size(); j++) {
                Colony colony1 = colonies.get(i);
                Colony colony2 = colonies.get(j);

                // Check if colonies are near each other
                float[] conflictPos = findConflictPosition(colony1, colony2);
                if (conflictPos != null) {
                    if (random.nextFloat() < raidChance) {
                        resolveConflict(colony1, colony2, conflictPos[0], conflictPos[1]);
                    }
                }
            }
        }
    }

    /**
     * Check if two colonies have ants within aggression range and return position.
     * Uses the spatial index in O(S1 * k) when populated, avoiding O(S1 * N2) nested scans
     * and repeated living-individual list copies.
     * Returns float[]{x, y} if conflict, null otherwise.
     */
    private float[] findConflictPosition(Colony c1, Colony c2) {
        List<EntityRef> c1Living = c1.getLivingIndividuals();
        if (c1Living.isEmpty()) return null;

        UUID c2Id = c2.getId();
        var spatialIndex = simulation != null ? simulation.getSpatialIndex() : null;
        float rangeSq = aggressionRange * aggressionRange;

        if (spatialIndex != null && spatialIndex.size() > 0) {
            for (int i = 0, n = c1Living.size(); i < n; i++) {
                EntityRef a1 = c1Living.get(i);
                if (a1.getCaste() != Caste.SOLDIER) continue;
                List<EntityRef> nearby = spatialIndex.queryRadius(a1.getX(), a1.getY(), a1.getZ(), aggressionRange);
                for (int j = 0, m = nearby.size(); j < m; j++) {
                    EntityRef a2 = nearby.get(j);
                    if (a2.isAlive() && c2Id.equals(a2.getColonyId())) {
                        return new float[] { a1.getX(), a1.getY() };
                    }
                }
            }
            return null;
        }

        // Fallback when spatial index is not yet populated (e.g., isolated unit tests)
        List<EntityRef> c2Living = c2.getLivingIndividuals();
        if (c2Living.isEmpty()) return null;
        for (int i = 0, n = c1Living.size(); i < n; i++) {
            EntityRef a1 = c1Living.get(i);
            if (a1.getCaste() != Caste.SOLDIER) continue;
            for (int j = 0, m = c2Living.size(); j < m; j++) {
                EntityRef a2 = c2Living.get(j);
                float dx = a1.getX() - a2.getX();
                float dy = a1.getY() - a2.getY();
                float dz = a1.getZ() - a2.getZ();
                if (dx * dx + dy * dy + dz * dz < rangeSq) {
                    return new float[] { a1.getX(), a1.getY() };
                }
            }
        }
        return null;
    }

    /**
     * Resolve a conflict between two colonies.
     */
    private void resolveConflict(Colony attacker, Colony defender, float conflictX, float conflictY) {
        List<EntityRef> attackerLiving = attacker.getLivingIndividuals();
        List<EntityRef> attackerSoldiers = new ArrayList<>();
        for (int i = 0, n = attackerLiving.size(); i < n; i++) {
            EntityRef ind = attackerLiving.get(i);
            if (ind.getCaste() == Caste.SOLDIER) attackerSoldiers.add(ind);
        }
        List<EntityRef> defenderLiving = defender.getLivingIndividuals();
        List<EntityRef> defenderSoldiers = new ArrayList<>();
        for (int i = 0, n = defenderLiving.size(); i < n; i++) {
            EntityRef ind = defenderLiving.get(i);
            if (ind.getCaste() == Caste.SOLDIER) defenderSoldiers.add(ind);
        }

        if (attackerSoldiers.isEmpty() || defenderSoldiers.isEmpty())
            return;

        // Simple combat: compare soldier counts with some randomness
        float attackerStrength = attackerSoldiers.size() * (0.8f + random.nextFloat() * 0.4f);
        float defenderStrength = defenderSoldiers.size() * (0.8f + random.nextFloat() * 0.4f);

        // Home advantage
        defenderStrength *= 1.2f;

        boolean attackerWon = attackerStrength > defenderStrength;

        // Calculate casualties
        float safeAttackerStrength = Math.max(0.001f, attackerStrength);
        float safeDefenderStrength = Math.max(0.001f, defenderStrength);
        int attackerCasualties = Math.min(attackerSoldiers.size(),
                (int) (attackerSoldiers.size() * (safeDefenderStrength / safeAttackerStrength) * 0.3f));
        int defenderCasualties = Math.min(defenderSoldiers.size(),
                (int) (defenderSoldiers.size() * (safeAttackerStrength / safeDefenderStrength) * 0.3f));

        // Apply casualties
        for (int i = 0; i < attackerCasualties && i < attackerSoldiers.size(); i++) {
            EntityRef ind = attackerSoldiers.get(i);
            ind.die("Territorial Warfare Casualties");
            ind.setHealth(0);
        }
        for (int i = 0; i < defenderCasualties && i < defenderSoldiers.size(); i++) {
            EntityRef ind = defenderSoldiers.get(i);
            ind.die("Territorial Warfare Casualties");
            ind.setHealth(0);
        }

        // Nest Raid Logic
        boolean nestRaid = false;
        if (attackerWon) {
            float distToNest = (float) Math.sqrt(
                    Math.pow(conflictX - defender.getNestX(), 2) +
                            Math.pow(conflictY - defender.getNestY(), 2));

            if (distToNest < 20.0f) { // Close to nest
                nestRaid = true;
                // Steal Food
                float stolenFood = Math.min(defender.getFoodStored(), 50f);
                defender.setFoodStored(defender.getFoodStored() - stolenFood);
                attacker.setFoodStored(attacker.getFoodStored() + stolenFood);

                // Attack Queen (Regicide)
                if (random.nextFloat() < 0.1f) { // 10% chance if reached nest
                    for (int i = 0, n = defenderLiving.size(); i < n; i++) {
                        EntityRef queen = defenderLiving.get(i);
                        if (queen.getCaste() == Caste.QUEEN && queen.isAlive()) {
                            queen.die("Regicide / Nest Raid Assassination");
                            queen.takeDamage(1000f); // Assassinate
                            simulation.queueEvent(new SimulationEvent(
                                    SimulationEvent.EventType.DEATH,
                                    simulation.getTickCount(),
                                    "QUEEN SLAIN! Colony " + defender.getSpeciesName() + " has fallen!"));
                            break;
                        }
                    }
                }
            }
        }

        // Record conflict
        ConflictEvent event = new ConflictEvent(
                attacker.getId(), defender.getId(),
                attackerCasualties, defenderCasualties,
                attackerWon, simulation.getTickCount());
        conflictHistory.add(event);
        if (conflictHistory.size() > 500) {
            conflictHistory.remove(0);
        }
        totalConflicts++;
        totalCasualties += attackerCasualties + defenderCasualties;

        // Notify
        String msg = nestRaid ? "Nest Raid! " : "Skirmish: ";
        simulation.queueEvent(new SimulationEvent(
                SimulationEvent.EventType.DEATH,
                simulation.getTickCount(),
                msg + attackerCasualties + " vs " + defenderCasualties + " casualties"));
    }

    // === Utility Methods ===

    private long packCoords(int x, int y) {
        return ((long) x << 32) | (y & 0xFFFFFFFFL);
    }

    private int[] unpackCoords(long packed) {
        return new int[] { (int) (packed >> 32), (int) packed };
    }

    // === Getters ===

    public UUID getTerritoryOwner(float worldX, float worldY) {
        int cellX = (int) (worldX / cellSize);
        int cellY = (int) (worldY / cellSize);
        TerritoryCell cell = territoryGrid.get(packCoords(cellX, cellY));
        return cell != null ? cell.ownerColonyId() : null;
    }

    public float getTerritoryStrength(float worldX, float worldY) {
        int cellX = (int) (worldX / cellSize);
        int cellY = (int) (worldY / cellSize);
        TerritoryCell cell = territoryGrid.get(packCoords(cellX, cellY));
        return cell != null ? cell.controlStrength() : 0f;
    }

    public int getTotalConflicts() {
        return totalConflicts;
    }

    public int getTotalCasualties() {
        return totalCasualties;
    }

    public List<ConflictEvent> getConflictHistory() {
        return List.copyOf(conflictHistory);
    }

    public int getTerritoryCountForColony(UUID colonyId) {
        int count = 0;
        for (TerritoryCell c : territoryGrid.values()) {
            if (c.ownerColonyId().equals(colonyId)) count++;
        }
        return count;
    }

    // === Configuration ===

    public void setWarEnabled(boolean enabled) {
        this.warEnabled = enabled;
    }

    public void setAggressionRange(float range) {
        this.aggressionRange = range;
    }

    public void setRaidChance(float chance) {
        this.raidChance = chance;
    }

    public void setCellSize(int size) {
        this.cellSize = size;
    }
}
