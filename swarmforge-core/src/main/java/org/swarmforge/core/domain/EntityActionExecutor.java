/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.swarmforge.core.behavior.ReasoningArchitecture.Action;
import org.swarmforge.core.behavior.ReasoningArchitecture.ActionResult;
import org.swarmforge.core.epidemiology.IndividualInfection;
import org.swarmforge.core.event.EventBus;
import org.swarmforge.core.event.SimulationEvent;
import org.swarmforge.core.species.Species;
import org.swarmforge.core.structure.ConstructionManager;
import org.swarmforge.core.structure.ConstructionTask;
import org.swarmforge.core.world.VegetationSystem;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Executes high-level cognitive actions, plant harvesting, construction job updates,
 * and combat interactions for {@link EntityRef}.
 *
 * <p>Separated from {@link EntityPhysiologyHelper} to adhere to the
 * Single Responsibility Principle and maintain clean file bounds.</p>
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public final class EntityActionExecutor {

    private EntityActionExecutor() {
    }

    /**
     * Harvests seeds or foliage from a target plant depending on plant species.
     */
    public static boolean harvestPlant(EntityRef self, VegetationSystem.Plant plant) {
        if (plant == null || !self.isAlive()) return false;
        if (plant.type == VegetationSystem.PlantType.GRASS || plant.type == VegetationSystem.PlantType.FLOWER) {
            float seeds = plant.harvestSeeds(0.5f);
            if (seeds > 0) {
                self.setCarriedItem(CarriedItem.FOOD);
                self.setCarriedResourceType(ResourceType.SEED);
                return true;
            }
        } else if (plant.type == VegetationSystem.PlantType.TREE || plant.type == VegetationSystem.PlantType.SHRUB) {
            float foliage = plant.harvestFoliage(0.5f);
            if (foliage > 0) {
                self.climbTree(plant.getCurrentHeight() * 0.5f);
                self.setCarriedItem(CarriedItem.FOOD);
                self.setCarriedResourceType(ResourceType.LEAF);
                return true;
            }
        }
        return false;
    }

    /**
     * Executes the supplied cognitive {@link Action} in the context of the individual's colony.
     */
    public static ActionResult executeAction(EntityRef self, Action action, Colony colony) {
        if (!self.isAlive()) return ActionResult.failure("Dead");

        if (self.getCaste() == Caste.QUEEN && colony != null) {
            float surfaceZ = self.getSurfaceElevation();
            float targetZ = Math.max(1.0f, Math.min(surfaceZ - 1.5f, colony.getDynamicQueenChamberDepth()));
            self.setZ(self.getZ() + (targetZ - self.getZ()) * 0.1f);
        } else if (self.getJob() == Job.NURSE && self.isAtNest()) {
            float surfaceZ = self.getSurfaceElevation();
            float targetZ = Math.max(1.0f, surfaceZ - 2.0f);
            self.setZ(self.getZ() + (targetZ - self.getZ()) * 0.1f);
        }

        switch (action.type()) {
            case MOVE -> {
                float dx = action.directionX();
                float dy = action.directionY();
                float len = (float) Math.hypot(dx, dy);
                if (len > 0.0001f) {
                    float moveSpeed = self.getCurrentMovementSpeed();
                    float baseStep = Math.max(0.02f, moveSpeed * 0.1f);
                    float step = Math.min(baseStep * Math.max(0.1f, action.intensity()), 0.25f);
                    float nextX = self.getX() + (dx / len) * step;
                    float nextY = self.getY() + (dy / len) * step;

                    if (isWaterHazard(self, colony, nextX, nextY)) {
                        self.setHeading(self.getHeading() + (float) (Math.PI * 0.75f));
                        self.setCachedAction(null);
                        return ActionResult.failure("Water hazard avoided");
                    }

                    if (colony != null && colony.getTerrarium() != null) {
                        Terrarium terr = colony.getTerrarium();
                        float minX = terr.getWidth() > 3 ? 0.5f : 0.0f;
                        float minY = terr.getHeight() > 3 ? 0.5f : 0.0f;
                        float maxX = Math.max(minX, terr.getWidth() - 1.5f);
                        float maxY = Math.max(minY, terr.getHeight() - 1.5f);
                        if (nextX < minX || nextX > maxX || nextY < minY || nextY > maxY) {
                            self.setHeading((float) Math.atan2((terr.getHeight() * 0.5f) - self.getY(), (terr.getWidth() * 0.5f) - self.getX()));
                            self.setCachedAction(null);
                            return ActionResult.failure("Terrarium boundary avoided");
                        }
                        float surfZ = terr.getSurfaceElevation(nextX, nextY);
                        if (self.getZ() < surfZ - 0.25f) {
                            int ix = Math.max(0, Math.min(terr.getWidth() - 1, Math.round(nextX)));
                            int iy = Math.max(0, Math.min(terr.getHeight() - 1, Math.round(nextY)));
                            int iz = Math.max(0, Math.min(terr.getDepth() - 1, Math.round(self.getZ())));
                            if (!terr.getCell(ix, iy, iz).isPassable()) {
                                self.setHeading(self.getHeading() + (float) Math.PI);
                                self.setCachedAction(null);
                                return ActionResult.failure("Solid soil wall avoided");
                            }
                        }
                    }

                    float oldX = self.getX();
                    float oldY = self.getY();
                    self.setX(nextX);
                    self.setY(nextY);
                    self.integrateDisplacement(nextX - oldX, nextY - oldY);
                    self.setHeading((float) Math.atan2(dy, dx));
                    if (self.getCarriedItem() == CarriedItem.EARTH && self.isNearHomeSurface(colony)) {
                        self.depositEarthMound(colony);
                    }
                }
                return ActionResult.ok();
            }
            case FORAGE -> {
                if (action.target() instanceof FoodSource food && !food.isDepleted() && !self.isCarryingFood()) {
                    float dx = food.getX() - self.getX();
                    float dy = food.getY() - self.getY();
                    if (dx * dx + dy * dy <= 2.25f) {
                        float harvested = food.take(1.0f);
                        if (harvested > 0.0f) {
                            self.setCarriedItem(CarriedItem.FOOD);
                            self.setCarriedResourceType(food.getType() != null ? food.getType() : ResourceType.SEED);
                            return ActionResult.ok();
                        }
                    } else {
                        self.turnTowards((float) Math.atan2(dy, dx), 0.45f);
                        self.move(0.95f);
                        return ActionResult.ok();
                    }
                }
                self.setHeading(self.getHeading() + (self.getRandom().nextFloat() - 0.5f) * 0.25f);
                float surfaceZ = self.getSurfaceElevation();
                if (self.getZ() < surfaceZ && (self.getCaste() != Caste.QUEEN && self.getJob() != Job.NURSE)) {
                    self.setZ(Math.min(surfaceZ, self.getZ() + 0.08f));
                }
                self.move(0.9f);
                return ActionResult.ok();
            }
            case RETURN_HOME, ABORT_AND_RETURN -> {
                float targetX = self.getHomeX();
                float targetY = self.getHomeY();
                if (colony != null && colony.getTunnelNetwork() != null) {
                    for (var node : colony.getTunnelNetwork().getNodes()) {
                        if (node.type() == org.swarmforge.core.simulation.TunnelNetwork.ChamberType.ENTRANCE) {
                            targetX = node.x();
                            targetY = node.y();
                            break;
                        }
                    }
                }
                float dx = targetX - self.getX();
                float dy = targetY - self.getY();
                self.turnTowards((float) Math.atan2(dy, dx), 0.45f);
                self.move(1.0f);
                if (self.isAtNest() && colony != null) {
                    self.resetPathIntegration();
                    if (self.getCarriedItem() == CarriedItem.EARTH) {
                        self.depositEarthMound(colony);
                    }
                    float surfaceZ = self.getSurfaceElevation();
                    float targetNestZ = colony.getNestZ() < surfaceZ ? colony.getNestZ() : Math.max(0.5f, surfaceZ - 1.5f);
                    if (colony.getTunnelNetwork() != null && !colony.getTunnelNetwork().getNodes().isEmpty()) {
                        for (var node : colony.getTunnelNetwork().getNodes()) {
                            if (node.type() != org.swarmforge.core.simulation.TunnelNetwork.ChamberType.ENTRANCE) {
                                targetNestZ = node.z();
                                break;
                            }
                        }
                    }
                    self.setZ(self.getZ() + (targetNestZ - self.getZ()) * 0.15f);
                    if (colony.getFoodStored() > 0.1f && colony.consumeFood(0.05f) > 0.0f) {
                        self.setHunger(Math.max(0f, self.getHunger() - 15.0f));
                        self.setEnergy(Math.min(self.getMaxEnergy(), self.getEnergy() + 15.0f));
                    }
                    if (colony.getResourceAmount(ResourceType.WATER) > 0.1f) {
                        colony.consumeResource(ResourceType.WATER, 0.05f);
                        self.setThirst(Math.max(0f, self.getThirst() - 15.0f));
                    }
                }
                return ActionResult.ok();
            }
            case REST -> {
                if (self.isAtNest() && colony != null) {
                    float surfaceZ = self.getSurfaceElevation();
                    float targetNestZ = Math.max(1.0f, surfaceZ - 1.5f);
                    self.setZ(self.getZ() + (targetNestZ - self.getZ()) * 0.12f);
                    // Mass-conserving rest: only convert stored colony food into metabolic energy
                    if (colony.getFoodStored() > 0.05f && self.getEnergy() < self.getMaxEnergy()) {
                        float taken = colony.consumeFood(0.05f);
                        if (taken > 0.0f) {
                            self.setEnergy(Math.min(self.getMaxEnergy(), self.getEnergy() + taken * 100.0f));
                            self.setHunger(Math.max(0f, self.getHunger() - taken * 100.0f));
                        }
                    }
                    if (colony.getResourceAmount(ResourceType.WATER) > 0.05f && self.getThirst() > 0.0f) {
                        float waterTaken = colony.consumeResource(ResourceType.WATER, 0.05f);
                        if (waterTaken > 0.0f) {
                            self.setThirst(Math.max(0f, self.getThirst() - waterTaken * 100.0f));
                        }
                    }
                }
                self.setFatigue(Math.max(0.0f, self.getFatigue() - 0.1f));
                return ActionResult.ok();
            }
            case ATTACK -> {
                if (action.target() instanceof EntityRef target) {
                    if (colony != null && colony.getDiplomacy().isAlly(target.getColonyId())) {
                        return ActionResult.failure("Target is an Ally!");
                    }
                    float dx = target.getX() - self.getX();
                    float dy = target.getY() - self.getY();
                    float dz = target.getZ() - self.getZ();
                    float distSq = dx * dx + dy * dy + dz * dz;
                    if (distSq < 4.0f) {
                        target.takeDamage(self.getAttackDamage(), self);
                        return ActionResult.ok();
                    }
                    return ActionResult.failure("Target out of range");
                } else if (action.target() instanceof Predator pred && pred.isAlive()) {
                    float dx = pred.getX() - self.getX();
                    float dy = pred.getY() - self.getY();
                    float dz = pred.getZ() - self.getZ();
                    if (dx * dx + dy * dy + dz * dz < 6.25f) {
                        pred.takeDamage(self.getAttackDamage());
                        return ActionResult.ok();
                    }
                    return ActionResult.failure("Predator out of range");
                }
                return ActionResult.failure("Invalid Target");
            }
            case FOLLOW_TRAIL -> {
                float dx = action.directionX();
                float dy = action.directionY();
                float len = (float) Math.hypot(dx, dy);
                if (len > 0.0001f) {
                    Species species = self.getSpecies();
                    float workerSpeed = species != null ? species.getWorkerSpeed() : 0.5f;
                    float baseStep = Math.max(0.02f, workerSpeed * 0.1f) * self.getQ10ThermalFactor();
                    float step = Math.min(baseStep * Math.max(0.1f, action.intensity()), 0.15f);
                    float nextX = self.getX() + (dx / len) * step;
                    float nextY = self.getY() + (dy / len) * step;

                    if (isWaterHazard(self, colony, nextX, nextY)) {
                        self.setHeading(self.getHeading() + (float) (Math.PI * 0.75f));
                        self.setCachedAction(null);
                        return ActionResult.failure("Water hazard avoided");
                    }

                    if (colony != null && colony.getTerrarium() != null) {
                        Terrarium terr = colony.getTerrarium();
                        float minX = terr.getWidth() > 3 ? 0.5f : 0.0f;
                        float minY = terr.getHeight() > 3 ? 0.5f : 0.0f;
                        float maxX = Math.max(minX, terr.getWidth() - 1.5f);
                        float maxY = Math.max(minY, terr.getHeight() - 1.5f);
                        if (nextX < minX || nextX > maxX || nextY < minY || nextY > maxY) {
                            self.setHeading((float) Math.atan2((terr.getHeight() * 0.5f) - self.getY(), (terr.getWidth() * 0.5f) - self.getX()));
                            self.setCachedAction(null);
                            return ActionResult.failure("Terrarium boundary avoided");
                        }
                        float surfZ = terr.getSurfaceElevation(nextX, nextY);
                        if (self.getZ() < surfZ - 0.25f) {
                            int ix = Math.max(0, Math.min(terr.getWidth() - 1, Math.round(nextX)));
                            int iy = Math.max(0, Math.min(terr.getHeight() - 1, Math.round(nextY)));
                            int iz = Math.max(0, Math.min(terr.getDepth() - 1, Math.round(self.getZ())));
                            if (!terr.getCell(ix, iy, iz).isPassable()) {
                                self.setHeading(self.getHeading() + (float) Math.PI);
                                self.setCachedAction(null);
                                return ActionResult.failure("Solid soil wall avoided");
                            }
                        }
                    }

                    float oldX = self.getX();
                    float oldY = self.getY();
                    self.setX(nextX);
                    self.setY(nextY);
                    self.integrateDisplacement(nextX - oldX, nextY - oldY);
                    self.setHeading((float) Math.atan2(dy, dx));
                }
                return ActionResult.ok();
            }
            case DEPOSIT_FOOD -> {
                if (self.isCarryingFood() && colony != null) {
                    float dxH = self.getHomeX() - self.getX();
                    float dyH = self.getHomeY() - self.getY();
                    if (!self.isAtNest() && (dxH * dxH + dyH * dyH) > 9.0f) {
                        return ActionResult.failure("Too far from nest to deposit");
                    }
                    float surfaceZ = self.getSurfaceElevation();
                    float targetNestZ = Math.max(1.0f, surfaceZ - 1.5f);
                    self.setZ(self.getZ() + (targetNestZ - self.getZ()) * 0.15f);
                    ResourceType carriedResourceType = self.getCarriedResourceType();
                    if (carriedResourceType != null) {
                        colony.addResource(carriedResourceType, 1.0f);
                        if (carriedResourceType == ResourceType.PROPOLIS_RESIN && colony.getSocialImmunityManager() != null && colony.getNestVoxelGrid() != null) {
                            int[] vc = colony.getNestVoxelGrid().worldToVoxel(
                                    self.getX(), self.getY(), self.getZ(), colony.getNestX(), colony.getNestY(), surfaceZ);
                            colony.getSocialImmunityManager().applyPropolisCoating(colony, colony.getNestVoxelGrid(), vc[0], vc[1], vc[2]);
                        }
                    } else {
                        colony.addResource(ResourceType.SEED, 1.0f);
                    }
                    self.setCarriedItem(CarriedItem.NONE);
                    self.setCarriedResourceType(null);
                    return ActionResult.ok();
                }
                return ActionResult.failure("Not carrying food");
            }
            case GROOM -> {
                if (action.target() instanceof EntityRef target) {
                    if (target.isAlive() && target.getColonyId().equals(self.getColonyId())) {
                        float distSq = (target.getX() - self.getX()) * (target.getX() - self.getX())
                                + (target.getY() - self.getY()) * (target.getY() - self.getY())
                                + (target.getZ() - self.getZ()) * (target.getZ() - self.getZ());
                        if (distSq <= 4.0f) {
                            self.consumeEnergy(0.5f);
                            if (colony != null && colony.getSocialImmunityManager() != null) {
                                var registry = colony.getInfectionRegistry();
                                var groomerInf = registry.computeIfAbsent(self.getId(), IndividualInfection::new);
                                var targetInf = registry.computeIfAbsent(target.getId(), IndividualInfection::new);
                                colony.getSocialImmunityManager().performAllogrooming(groomerInf, targetInf, self.getRandom());
                            }
                            return ActionResult.ok();
                        }
                        return ActionResult.failure("Target out of grooming range");
                    }
                }
                return ActionResult.failure("Invalid grooming target");
            }
            case NURSE -> {
                if (action.target() instanceof EntityRef broodTarget) {
                    if (broodTarget.isAlive() && broodTarget.getColonyId().equals(self.getColonyId()) && broodTarget.getLifeStage() != LifeStage.ADULT) {
                        float distSq = (broodTarget.getX() - self.getX()) * (broodTarget.getX() - self.getX())
                                + (broodTarget.getY() - self.getY()) * (broodTarget.getY() - self.getY())
                                + (broodTarget.getZ() - self.getZ()) * (broodTarget.getZ() - self.getZ());
                        if (distSq <= 4.0f) {
                            if (colony != null && colony.getFoodStored() > 0.1f) {
                                float taken = colony.consumeResource(ResourceType.PROTEIN, 0.1f);
                                if (taken <= 0.0f) taken = colony.consumeFood(0.1f);
                                if (taken > 0.0f) {
                                    broodTarget.setEnergy(Math.min(100.0f, broodTarget.getEnergy() + 10.0f));
                                }
                            }
                            return ActionResult.ok();
                        }
                        return ActionResult.failure("Brood out of range");
                    }
                }
                return ActionResult.failure("Invalid brood target");
            }
            case COMMUNICATE -> {
                if (action.target() instanceof EntityRef mate) {
                    if (mate.isAlive() && mate.getColonyId().equals(self.getColonyId())) {
                        float distSq = (mate.getX() - self.getX()) * (mate.getX() - self.getX())
                                + (mate.getY() - self.getY()) * (mate.getY() - self.getY())
                                + (mate.getZ() - self.getZ()) * (mate.getZ() - self.getZ());
                        if (distSq <= 4.0f) {
                            float avgEnergy = (self.getEnergy() + mate.getEnergy()) / 2.0f;
                            self.setEnergy(avgEnergy);
                            mate.setEnergy(avgEnergy);
                            return ActionResult.ok();
                        }
                    }
                }
                return ActionResult.failure("Nestmate not in contact range");
            }
            default -> {
                return ActionResult.ok();
            }
        }
    }

    /**
     * Updates construction building tasks for builder individuals.
     */
    public static void jobUpdate(EntityRef self, ConstructionManager constructionManager) {
        if (self.getJob() == Job.BUILDER && constructionManager != null) {
            Optional<ConstructionTask> taskOpt = constructionManager.getAvailableTask(self.getX(), self.getY(), self.getZ());
            if (taskOpt.isPresent()) {
                ConstructionTask task = taskOpt.get();
                float dx = task.getX() - self.getX();
                float dy = task.getY() - self.getY();
                float dz = task.getZ() - self.getZ();
                float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (dist < 1.5f) {
                    task.work(1.0f);
                } else {
                    self.turnTowards((float) Math.atan2(dy, dx), 0.45f);
                    self.move(0.85f);
                }
            }
        }
    }

    /**
     * Resolves incoming combat damage and emits combat telemetry events.
     */
    public static void takeDamageFromAttacker(EntityRef self, float amount, EntityRef attacker) {
        float effectiveDamage = Math.max(0, amount - self.getDefense());
        self.setHealthDirect(self.getHealth() - effectiveDamage);

        if (attacker != null) {
            String attShort = "#" + attacker.getId().toString().substring(0, 8).toUpperCase();
            String defShort = "#" + self.getId().toString().substring(0, 8).toUpperCase();
            String attCaste = Caste.formatFr(attacker.getCaste());
            String defCaste = Caste.formatFr(self.getCaste());
            int xPos = (int) self.getX();
            int yPos = (int) self.getY();
            int zPos = (int) self.getZ();

            Map<String, Object> data = new HashMap<>();
            data.put("attackerId", attShort);
            data.put("attackerCaste", attacker.getCaste().name());
            data.put("defenderId", defShort);
            data.put("defenderCaste", self.getCaste().name());
            data.put("damage", Math.round(effectiveDamage * 10.0f) / 10.0f);
            data.put("healthRemaining", Math.max(0, Math.round(self.getHealth() * 10.0f) / 10.0f));
            data.put("x", xPos);
            data.put("y", yPos);
            data.put("z", zPos);

            String msg = String.format("Combat : %s %s a infligé %.1f dégâts à %s %s à (%d, %d, %d) [PV restant: %.1f]",
                    attCaste, attShort, effectiveDamage, defCaste, defShort, xPos, yPos, zPos, Math.max(0, self.getHealth()));

            SimulationEvent evt = SimulationEvent.obtain(
                    SimulationEvent.EventType.COMBAT_OCCURRED,
                    SimulationEvent.Severity.WARNING,
                    0, msg, data);
            EventBus.getInstance().publish(evt);
        }

        if (self.getHealth() <= 0) {
            String attackerName = (attacker != null) ? (attacker.getCaste() + " #" + attacker.getId().toString().substring(0, 5)) : "Ennemi";
            self.die("Combat contre " + attackerName);
        }
    }

    private static boolean isWaterHazard(EntityRef self, Colony colony, float nextX, float nextY) {
        Terrarium t = colony != null ? colony.getTerrarium() : null;
        if (self.canFly() || t == null) return false;
        int ix = Math.max(0, Math.min(t.getWidth() - 1, Math.round(nextX)));
        int iy = Math.max(0, Math.min(t.getHeight() - 1, Math.round(nextY)));
        int iz = Math.max(0, Math.min(t.getDepth() - 1, Math.round(self.getZ())));
        return t.getMaterial(ix, iy, iz) == TerrariumCell.Material.WATER;
    }
}
