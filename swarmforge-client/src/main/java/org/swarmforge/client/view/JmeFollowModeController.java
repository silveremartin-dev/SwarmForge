/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.view;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

/**
 * Handles camera tracking and selection reticle placement for followed individuals in {@link JmeGameApp}.
 */
public final class JmeFollowModeController {

    private final JmeGameApp app;
    private float reticleAnimationTimer = 0.0f;
    private final Vector3f scratchFwd = new Vector3f();
    private final Vector3f scratchPos = new Vector3f();
    private final Vector3f scratchLook = new Vector3f();
    private final Vector3f overheadOffset = new Vector3f(0, 18, 18);

    public JmeFollowModeController(JmeGameApp app) {
        this.app = app;
    }

    void updateReticleAndFollowCamera(float tpf, boolean pausedOrStopped) {
        if (!pausedOrStopped) {
            reticleAnimationTimer += tpf;
        }

        Node reticleNode = app.selectionReticleNode;
        String followedId = app.followedAntId;

        if (reticleNode != null) {
            if (followedId != null && app.antVisuals.containsKey(followedId)) {
                Spatial antSpatial = app.antVisuals.get(followedId);
                if (antSpatial != null) {
                    reticleNode.setCullHint(Spatial.CullHint.Never);
                    Vector3f antPos = antSpatial.getWorldTranslation();
                    reticleNode.setLocalTranslation(antPos.x, antPos.y + 0.08f, antPos.z);
                    if (!pausedOrStopped) {
                        reticleNode.rotate(0, tpf * 2.2f, 0);
                    }
                    float pulse = 1.0f + 0.12f * (float) Math.sin(reticleAnimationTimer * 5.0f);
                    reticleNode.setLocalScale(pulse);
                } else {
                    reticleNode.setCullHint(Spatial.CullHint.Always);
                }
            } else {
                reticleNode.setCullHint(Spatial.CullHint.Always);
            }
        }

        if (followedId != null) {
            Spatial ant = app.antVisuals.get(followedId);
            if (ant != null) {
                Vector3f target = ant.getLocalTranslation();
                Quaternion rot = ant.getLocalRotation();
                rot.mult(Vector3f.UNIT_Z, scratchFwd);
                Camera cam = app.getCamera();

                if (app.getCameraFollowMode() == JmeGameApp.CameraFollowMode.FPS) {
                    scratchPos.set(scratchFwd).multLocal(0.12f).addLocal(target).addLocal(0f, 0.06f, 0f);
                    cam.setLocation(scratchPos);
                    scratchLook.set(scratchFwd).multLocal(15.0f).addLocal(scratchPos);
                    cam.lookAt(scratchLook, Vector3f.UNIT_Y);
                } else if (app.getCameraFollowMode() == JmeGameApp.CameraFollowMode.TPS) {
                    scratchPos.set(scratchFwd).multLocal(-5.0f).addLocal(target).addLocal(0f, 2.8f, 0f);
                    cam.setLocation(cam.getLocation().interpolateLocal(scratchPos, Math.min(1.0f, tpf * 7.0f)));
                    scratchLook.set(target).addLocal(0f, 0.4f, 0f);
                    cam.lookAt(scratchLook, Vector3f.UNIT_Y);
                } else {
                    scratchPos.set(target).addLocal(overheadOffset);
                    cam.setLocation(cam.getLocation().interpolateLocal(scratchPos, Math.min(1.0f, tpf * 5.0f)));
                    cam.lookAt(target, Vector3f.UNIT_Y);
                }
            } else {
                app.followedAntId = null;
            }
        }
    }
}
