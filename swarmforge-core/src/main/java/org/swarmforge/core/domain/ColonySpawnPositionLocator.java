/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.swarmforge.core.simulation.TunnelNetwork;
import org.swarmforge.core.structure.Chamber;
import org.swarmforge.core.structure.Nest;

import java.util.List;
import java.util.Random;

/**
 * Calculates subterranean chamber or surface entrance spawn positions for individual castes.
 */
public final class ColonySpawnPositionLocator {

    private ColonySpawnPositionLocator() {
    }

    public static float[] computeInitialPositionForCaste(
            Colony colony,
            Individual.Caste caste,
            int index,
            int dayOfYear,
            double hourOfDay,
            float ambientTemp,
            double surfaceActivityRatio
    ) {
        float nestX = colony.getNestX();
        float nestY = colony.getNestY();
        float nestZ = colony.getNestZ();
        Terrarium terr = colony.getTerrarium();
        float mapWidth = terr != null ? terr.getWidth() : colony.getMapWidth();
        float mapHeight = terr != null ? terr.getHeight() : colony.getMapHeight();

        Nest nest = colony.getNest();
        TunnelNetwork tunnelNetwork = colony.getTunnelNetwork();
        Random rng = colony.getRandom();

        float sx = nestX;
        float sy = nestY;
        float sz = nestZ;

        List<Chamber> nestChambers = (nest != null && nest.getChambers() != null) ? nest.getChambers() : List.of();
        List<Chamber> entranceChambers = (nest != null) ? nest.getChambersOfType(Chamber.Type.ENTRANCE) : List.of();
        List<Chamber> nurseryChambers = (nest != null) ? nest.getChambersOfType(Chamber.Type.NURSERY) : List.of();
        List<TunnelNetwork.TunnelNode> simNodes = (tunnelNetwork != null && tunnelNetwork.getNodes() != null) ? tunnelNetwork.getNodes() : List.of();

        if (caste == Individual.Caste.QUEEN) {
            var qChamber = tunnelNetwork != null ? tunnelNetwork.getNearestChamber(TunnelNetwork.ChamberType.QUEEN_CHAMBER, nestX, nestY, nestZ) : null;
            if (qChamber != null) {
                sx = qChamber.x(); sy = qChamber.y(); sz = qChamber.z();
            } else if (nest != null) {
                List<Chamber> queenChambers = nest.getChambersOfType(Chamber.Type.QUEEN_QUARTERS);
                if (!queenChambers.isEmpty()) {
                    var ch = queenChambers.get(index % queenChambers.size());
                    sx = (float) ch.getX(); sy = (float) ch.getY(); sz = (float) ch.getZ();
                } else if (!nestChambers.isEmpty()) {
                    var ch = nestChambers.get(index % nestChambers.size());
                    sx = (float) ch.getX(); sy = (float) ch.getY(); sz = (float) ch.getZ();
                } else if (!simNodes.isEmpty()) {
                    var node = simNodes.stream()
                            .filter(n -> n.type() != TunnelNetwork.ChamberType.ENTRANCE)
                            .findFirst().orElse(simNodes.get(0));
                    sx = node.x(); sy = node.y(); sz = node.z();
                } else {
                    sz = colony.getDynamicQueenChamberDepth();
                }
            } else if (!simNodes.isEmpty()) {
                var node = simNodes.stream()
                        .filter(n -> n.type() != TunnelNetwork.ChamberType.ENTRANCE)
                        .findFirst().orElse(simNodes.get(0));
                sx = node.x(); sy = node.y(); sz = node.z();
            } else {
                sz = colony.getDynamicQueenChamberDepth();
            }

            float rAngle = rng.nextFloat(0f, (float) (Math.PI * 2));
            float rDist = rng.nextFloat(0.05f, 0.2f);
            sx += (float) Math.cos(rAngle) * rDist;
            sy += (float) Math.sin(rAngle) * rDist;

        } else if (caste == Individual.Caste.NURSE) {
            if (!nurseryChambers.isEmpty()) {
                float[] p = sampleChamberPos(nurseryChambers.get(index % nurseryChambers.size()), 1.2f, rng);
                sx = p[0]; sy = p[1]; sz = p[2];
            } else if (tunnelNetwork != null && tunnelNetwork.getNearestChamber(TunnelNetwork.ChamberType.BROOD_CHAMBER, nestX, nestY, nestZ) != null) {
                float[] p = sampleNodePos(tunnelNetwork.getNearestChamber(TunnelNetwork.ChamberType.BROOD_CHAMBER, nestX, nestY, nestZ), rng);
                sx = p[0]; sy = p[1]; sz = p[2];
            } else if (!nestChambers.isEmpty()) {
                var ch = nestChambers.get(index % nestChambers.size());
                sx = (float) ch.getX(); sy = (float) ch.getY(); sz = (float) ch.getZ();
            } else if (!simNodes.isEmpty()) {
                float[] p = sampleNodePos(simNodes.get(index % simNodes.size()), rng);
                sx = p[0]; sy = p[1]; sz = p[2];
            } else {
                sz = nestZ - 3.0f;
            }

        } else if (caste == Individual.Caste.SOLDIER) {
            float[] p = sampleSurfaceOrNestPos(colony, entranceChambers, nestChambers, simNodes, tunnelNetwork,
                    index, 0.35, 0.2f, 1.5f, nestZ - 1.0f, rng);
            sx = p[0]; sy = p[1]; sz = p[2];

        } else if (caste == Individual.Caste.WORKER) {
            float[] p = sampleSurfaceOrNestPos(colony, entranceChambers, nestChambers, simNodes, tunnelNetwork,
                    index, surfaceActivityRatio, 0.3f, 2.5f, nestZ - 2.0f, rng);
            sx = p[0]; sy = p[1]; sz = p[2];
        } else if (caste == Individual.Caste.MALE) {
            if (!nestChambers.isEmpty()) {
                float[] p = sampleChamberPos(nestChambers.get(index % nestChambers.size()), 1.0f, rng);
                sx = p[0]; sy = p[1]; sz = p[2];
            } else if (!simNodes.isEmpty()) {
                float[] p = sampleNodePos(simNodes.get(index % simNodes.size()), rng);
                sx = p[0]; sy = p[1]; sz = p[2];
            } else {
                sz = nestZ - 4.0f;
            }
        }

        sx = Math.max(1.0f, Math.min(mapWidth - 1.0f, sx));
        sy = Math.max(1.0f, Math.min(mapHeight - 1.0f, sy));

        boolean strictlySubterranean = (caste == Individual.Caste.QUEEN || caste == Individual.Caste.NURSE || caste == Individual.Caste.MALE);
        return ensureValidWalkablePos(colony, sx, sy, sz, strictlySubterranean);
    }

    private static float[] sampleChamberPos(Chamber ch, float capMaxR, Random rng) {
        float maxR = Math.min(capMaxR, Math.max(0.3f, (float) Math.cbrt(ch.getCapacity()) * 0.3f));
        double rAngle = rng.nextDouble(0, Math.PI * 2);
        double rDist = rng.nextDouble(0.05, maxR * 0.7);
        return new float[]{(float) (ch.getX() + Math.cos(rAngle) * rDist), (float) (ch.getY() + Math.sin(rAngle) * rDist), (float) ch.getZ()};
    }

    private static float[] sampleNodePos(TunnelNetwork.TunnelNode node, Random rng) {
        float maxR = Math.min(1.0f, Math.max(0.2f, node.radiusX() * 0.7f));
        double rAngle = rng.nextDouble(0, Math.PI * 2);
        double rDist = rng.nextDouble(0.05, maxR);
        return new float[]{(float) (node.x() + Math.cos(rAngle) * rDist), (float) (node.y() + Math.sin(rAngle) * rDist), node.z()};
    }

    private static float[] sampleSurfaceEntrancePos(Colony colony, List<Chamber> entranceChambers,
                                                    TunnelNetwork tunnelNetwork, int index,
                                                    float minR, float maxR, Random rng) {
        float refX = colony.getNestX();
        float refY = colony.getNestY();
        if (!entranceChambers.isEmpty()) {
            var ent = entranceChambers.get(index % entranceChambers.size());
            refX = (float) ent.getX();
            refY = (float) ent.getY();
        } else if (tunnelNetwork != null && tunnelNetwork.getNearestChamber(TunnelNetwork.ChamberType.ENTRANCE, refX, refY, colony.getNestZ()) != null) {
            var ent = tunnelNetwork.getNearestChamber(TunnelNetwork.ChamberType.ENTRANCE, refX, refY, colony.getNestZ());
            refX = ent.x();
            refY = ent.y();
        }
        float rAngle = rng.nextFloat(0f, (float) (Math.PI * 2));
        float rDist = rng.nextFloat(minR, maxR);
        float sx = refX + (float) Math.cos(rAngle) * rDist;
        float sy = refY + (float) Math.sin(rAngle) * rDist;
        return new float[]{sx, sy, colony.getSurfaceZAt(sx, sy)};
    }

    /**
     * Computes a strictly subterranean chamber position for brood, eggs, or queen placement.
     */
    public static float[] computeSubterraneanChamberPos(Colony colony, Individual.Caste caste, int index) {
        return computeInitialPositionForCaste(colony, caste, index, 180, 14.0, 22.0f, 0.0);
    }

    public static float[] ensureValidWalkablePos(Colony colony, float sx, float sy, float sz) {
        return ensureValidWalkablePos(colony, sx, sy, sz, false);
    }

    public static float[] ensureValidWalkablePos(Colony colony, float sx, float sy, float sz, boolean preferSubterranean) {
        Terrarium terrarium = colony.getTerrarium();
        if (terrarium == null) return new float[]{sx, sy, sz};

        int cx = Math.max(0, Math.min(terrarium.getWidth() - 1, Math.round(sx)));
        int cy = Math.max(0, Math.min(terrarium.getHeight() - 1, Math.round(sy)));
        int cz = Math.max(0, Math.min(terrarium.getDepth() - 1, Math.round(sz)));

        var cell = terrarium.getCell(cx, cy, cz);
        if (cell == null || cell.isPassable()) {
            return new float[]{sx, sy, Math.max(0.5f, Math.min(terrarium.getDepth() - 1.0f, sz))};
        }

        float surfZ = colony.getSurfaceZAt(sx, sy);
        for (int r = 1; r <= 5; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) == r || Math.abs(dy) == r || Math.abs(dz) == r) {
                            int tx = cx + dx;
                            int ty = cy + dy;
                            int tz = cz + dz;
                            if (preferSubterranean && tz >= surfZ) {
                                continue;
                            }
                            if (terrarium.inBounds(tx, ty, tz)) {
                                var tCell = terrarium.getCell(tx, ty, tz);
                                if (tCell != null && tCell.isPassable()) {
                                    return new float[]{(float) tx, (float) ty, (float) tz};
                                }
                            }
                        }
                    }
                }
            }
        }

        if (preferSubterranean) {
            // Keep strictly subterranean inside nest chamber coordinates rather than ejecting onto the surface
            float safeZ = Math.max(1.0f, Math.min(surfZ - 1.5f, sz < surfZ ? sz : surfZ - 2.0f));
            return new float[]{sx, sy, safeZ};
        }
        return new float[]{sx, sy, surfZ};
    }

    private static float[] sampleSurfaceOrNestPos(
            Colony colony,
            List<org.swarmforge.core.structure.Chamber> entranceChambers,
            List<org.swarmforge.core.structure.Chamber> nestChambers,
            List<TunnelNetwork.TunnelNode> simNodes,
            TunnelNetwork tunnelNetwork,
            int index,
            double surfaceProbability,
            float minRadius,
            float maxRadius,
            float fallbackZ,
            Random rng
    ) {
        if (rng.nextDouble() < surfaceProbability) {
            return sampleSurfaceEntrancePos(colony, entranceChambers, tunnelNetwork, index, minRadius, maxRadius, rng);
        }
        if (!nestChambers.isEmpty()) {
            return sampleChamberPos(nestChambers.get(index % nestChambers.size()), 1.2f, rng);
        }
        if (!simNodes.isEmpty()) {
            return sampleNodePos(simNodes.get(index % simNodes.size()), rng);
        }
        return new float[]{colony.getNestX(), colony.getNestY(), fallbackZ};
    }
}
