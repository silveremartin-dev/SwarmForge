/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.view;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import org.swarmforge.core.domain.CasteTemplate;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.LifeStage;
import org.swarmforge.core.domain.Predator;
import org.swarmforge.core.species.Species;
import org.swarmforge.protocol.grpc.IndividualDelta;

import java.util.*;

/**
 * Handles 3D individual insect visual synchronization, instanced scene nodes,
 * LOD distance magnification, and coordinate mapping for {@link JmeGameApp}.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class JmeAntVisualsUpdater {

    private final JmeGameApp app;
    private final Quaternion scratchRotation = new Quaternion();
    private final Set<String> activeIds = new HashSet<>();

    JmeAntVisualsUpdater(JmeGameApp app) {
        this.app = app;
    }

    void initializeInstancing() {
        for (Caste caste : Caste.values()) {
            com.jme3.scene.instancing.InstancedNode node = new com.jme3.scene.instancing.InstancedNode("CasteNode_" + caste);
            app.insectVisualizer.registerInstancedNode(caste, node);
            app.getRootNode().attachChild(node);
        }
    }

    void updateAntVisuals(float tpf) {
        if (app.insectVisualizer == null) {
            app.insectVisualizer = new InsectVisualizer(app.getAssetManager());
            initializeInstancing();
        }

        if (!app.isAntsVisible()) {
            for (Caste caste : Caste.values()) {
                Node node = app.insectVisualizer.getInstancedNode(caste);
                if (node != null) {
                    node.setCullHint(Spatial.CullHint.Always);
                }
            }
            return;
        }
        for (Caste caste : Caste.values()) {
            Node node = app.insectVisualizer.getInstancedNode(caste);
            if (node != null && node.getCullHint() == Spatial.CullHint.Always) {
                node.setCullHint(Spatial.CullHint.Inherit);
            }
        }

        if (app.simulation != null && app.simulation.getTerrarium() != null) {
            int worldW = app.simulation.getTerrarium().getWidth();
            app.insectVisualizer.setTerrainDimensions(Math.max(10.0f, (float) worldW), worldW);
        }

        activeIds.clear();

        List<IndividualDelta> individuals = (app.getNetworkClient() != null
                && app.getNetworkClient().isConnected())
                        ? app.getNetworkClient().getLatestIndividuals()
                        : Collections.emptyList();

        if (!individuals.isEmpty()) {
            for (IndividualDelta ind : individuals) {
                String id = ind.getId();
                IndividualDelta.LifeStage protoStage = ind.getLifeStage();
                LifeStage lifeStage = LifeStage.valueOf(protoStage.name());
                updateSingleAntVisual(id, Caste.WORKER, lifeStage,
                        ind.getPosition().getX(), ind.getPosition().getZ(), ind.getPosition().getY(), ind.getHeading(), activeIds, null, null);
            }
        } else if (app.simulation != null) {
            Caste[] castes = Caste.values();
            LifeStage[] stages = LifeStage.values();
            for (Colony colony : app.simulation.getColonies()) {
                var dod = colony.getDodBuffer();
                var cog = colony.getCognitiveBuffer();
                var meta = colony.getMetadataBuffer();
                Species colonySpecies = colony.getSpecies();
                String colPrefix = colony.getId().toString() + "_";
                for (int s = 0, n = dod.getCount(); s < n; s++) {
                    if (dod.alive[s] == 0) continue;
                    String id = colPrefix + dod.slotToEntityId[s];
                    int cOrd = dod.caste[s] & 0xFF;
                    Caste caste = cOrd < castes.length ? castes[cOrd] : Caste.WORKER;
                    int stOrd = cog.lifeStage[s] & 0xFF;
                    LifeStage stage = stOrd < stages.length ? stages[stOrd] : LifeStage.ADULT;
                    Species sp = meta.species[s] != null ? meta.species[s] : colonySpecies;
                    updateSingleAntVisual(id, caste, stage, dod.posX[s], dod.posZ[s], dod.posY[s],
                            dod.heading[s], activeIds, sp, meta.casteTemplate[s]);
                }
            }
            if (app.simulation.getPredatorManager() != null) {
                for (Predator pred : app.simulation.getPredatorManager().getPredators()) {
                    if (pred != null && pred.isAlive()) {
                        String id = "Predator_" + pred.getId();
                        updateSingleAntVisual(id, Caste.SOLDIER, LifeStage.ADULT,
                                pred.getX(), pred.getZ(), pred.getY(), pred.getHeading(), activeIds, null, null);
                    }
                }
            }
        }

        boolean structureChanged = false;
        Iterator<Map.Entry<String, Spatial>> it = app.antVisuals.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Spatial> entry = it.next();
            if (!activeIds.contains(entry.getKey())) {
                entry.getValue().removeFromParent();
                it.remove();
                structureChanged = true;
            }
        }
        if (structureChanged || pendingInstanceRebuild) {
            pendingInstanceRebuild = false;
            for (Caste caste : Caste.values()) {
                Node node = app.insectVisualizer.getInstancedNode(caste);
                if (node instanceof com.jme3.scene.instancing.InstancedNode instNode) {
                    instNode.instance();
                }
            }
        }
    }

    private boolean pendingInstanceRebuild = false;

    private void updateSingleAntVisual(String id, Caste caste,
                                       LifeStage lifeStage,
                                       float x, float y, float z, float heading,
                                       Set<String> activeIds,
                                       Species species,
                                       CasteTemplate template) {
        if (!app.isAntsVisible()) return;
        activeIds.add(id);

        Geometry antGeom = (Geometry) app.antVisuals.get(id);

        if (antGeom != null) {
            String currentStageName = (String) antGeom.getUserData("LifeStage");
            if (currentStageName != null && !currentStageName.equals(lifeStage.name())) {
                antGeom.removeFromParent();
                app.antVisuals.remove(id);
                antGeom = null;
            }
        }

        if (antGeom == null) {
            antGeom = app.insectVisualizer.createOrganismGeometry(caste, lifeStage, species);
            antGeom.setUserData("LifeStage", lifeStage.name());
            antGeom.setUserData("ID", id);

            Node node = app.insectVisualizer.getInstancedNode(caste);
            if (node != null) {
                node.attachChild(antGeom);
            } else {
                app.getRootNode().attachChild(antGeom);
            }
            app.antVisuals.put(id, antGeom);
            pendingInstanceRebuild = true;
        }

        boolean isUnderground = false;
        if (app.simulation != null && app.simulation.getTerrarium() != null) {
            var terr = app.simulation.getTerrarium();
            float maxX = Math.max(0f, terr.getWidth() - 1f);
            float maxZ = Math.max(0f, terr.getHeight() - 1f);
            x = Math.max(0f, Math.min(maxX, x));
            z = Math.max(0f, Math.min(maxZ, z));

            if (app.slicePlaneRatio < 0.999f) {
                float cutX = (float) Math.ceil(terr.getWidth() * app.slicePlaneRatio) - 1.0f;
                antGeom.setCullHint(x > cutX ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);
            } else {
                antGeom.setCullHint(Spatial.CullHint.Inherit);
            }

            float surfaceElevation = terr.getSurfaceElevation(x, z);
            if (y < 0f) {
                y = surfaceElevation + y;
            }
            if (y >= surfaceElevation - 0.08f) {
                y = surfaceElevation + 0.03f;
            } else {
                isUnderground = true;
            }
        }

        antGeom.setLocalTranslation(x, y, z);
        scratchRotation.fromAngles(0, com.jme3.math.FastMath.HALF_PI - heading, 0);
        antGeom.setLocalRotation(scratchRotation);

        float baseScale = app.insectVisualizer.getScaleForIndividual(caste, lifeStage, species, template);
        int hash = id != null ? Math.abs(id.hashCode()) : 0;
        float variance = 1.0f + (((hash % 1000) / 1000.0f) - 0.5f) * 0.10f;

        // Real biological scale (1.0x) when close to the nest or inside subterranean galleries;
        // smooth distance-based magnification only when zoomed far out on the surface
        float magnification = 1.0f;
        if (!isUnderground) {
            Vector3f camLoc = app.getCamera() != null ? app.getCamera().getLocation() : app.cameraTarget;
            float distToCam = camLoc.distance(antGeom.getLocalTranslation());
            float distMin = 6.0f;
            float distMax = 35.0f;
            float t = Math.max(0.0f, Math.min(1.0f, (distToCam - distMin) / (distMax - distMin)));
            float smoothT = t * t * (3.0f - 2.0f * t);
            float maxFarMagnification = Math.max(1.0f, app.getAntVisualScaleMultiplier() * 3.5f);
            magnification = 1.0f + smoothT * (maxFarMagnification - 1.0f);
        }

        antGeom.setLocalScale(baseScale * variance * magnification);
    }
}
