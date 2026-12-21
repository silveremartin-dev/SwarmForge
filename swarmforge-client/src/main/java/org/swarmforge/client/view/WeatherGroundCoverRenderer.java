/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.view;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Quad;
import org.swarmforge.core.world.WeatherSystem;

/**
 * Handles procedural ground snowpack, surface ice sheet, and crystalline hoarfrost overlay rendering
 * for {@link WeatherVisualizer}.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class WeatherGroundCoverRenderer {

    private final Node rootNode;
    private final AssetManager assetManager;
    private final float worldWidth;
    private final float worldHeight;

    private Node snowGroundNode;
    private Node iceGroundNode;
    private Node hoarfrostNode;
    private Node rainWetnessNode;

    private Geometry snowGroundGeom;
    private Geometry iceGroundGeom;
    private Geometry hoarfrostGeom;
    private Geometry rainWetnessGeom;

    private Material snowGroundMat;
    private Material iceGroundMat;
    private Material hoarfrostMat;
    private Material rainWetnessMat;

    private float surfaceElevationY = 16.0f;

    public void setSurfaceElevation(float elevationY) {
        this.surfaceElevationY = elevationY;
        if (snowGroundGeom != null) snowGroundGeom.setLocalTranslation(0, surfaceElevationY + 0.18f, worldHeight);
        if (iceGroundGeom != null) iceGroundGeom.setLocalTranslation(0, surfaceElevationY + 0.22f, worldHeight);
        if (hoarfrostGeom != null) hoarfrostGeom.setLocalTranslation(0, surfaceElevationY + 0.15f, worldHeight);
        if (rainWetnessGeom != null) rainWetnessGeom.setLocalTranslation(0, surfaceElevationY + 0.12f, worldHeight);
    }

    public WeatherGroundCoverRenderer(Node rootNode, AssetManager assetManager, float worldWidth, float worldHeight) {
        this.rootNode = rootNode;
        this.assetManager = assetManager;
        this.worldWidth = worldWidth;
        this.worldHeight = worldHeight;
    }

    public void init() {
        if (snowGroundNode != null) snowGroundNode.removeFromParent();
        if (iceGroundNode != null) iceGroundNode.removeFromParent();
        if (hoarfrostNode != null) hoarfrostNode.removeFromParent();
        if (rainWetnessNode != null) rainWetnessNode.removeFromParent();

        snowGroundNode = new Node("SnowGroundCover");
        iceGroundNode = new Node("IceSheetCover");
        hoarfrostNode = new Node("HoarfrostCover");
        rainWetnessNode = new Node("RainWetnessCover");

        // Ground Snowpack Overlay (High-resolution XZ quad layer lying just above terrain)
        snowGroundMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        snowGroundMat.setColor("Color", new ColorRGBA(0.98f, 0.99f, 1.0f, 0.0f));
        snowGroundMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        snowGroundMat.getAdditionalRenderState().setDepthWrite(false);
        snowGroundMat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

        Quad snowQuad = new Quad(worldWidth, worldHeight);
        snowGroundGeom = new Geometry("SnowCoverMesh", snowQuad);
        snowGroundGeom.setMaterial(snowGroundMat);
        snowGroundGeom.setQueueBucket(com.jme3.renderer.queue.RenderQueue.Bucket.Transparent);
        snowGroundGeom.rotate(-FastMath.HALF_PI, 0, 0);
        snowGroundGeom.setLocalTranslation(0, surfaceElevationY + 0.18f, worldHeight);
        snowGroundNode.attachChild(snowGroundGeom);

        // Ground Surface Ice Sheet Overlay
        iceGroundMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        iceGroundMat.setColor("Color", new ColorRGBA(0.70f, 0.88f, 1.0f, 0.0f));
        iceGroundMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        iceGroundMat.getAdditionalRenderState().setDepthWrite(false);
        iceGroundMat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

        Quad iceQuad = new Quad(worldWidth, worldHeight);
        iceGroundGeom = new Geometry("IceSheetMesh", iceQuad);
        iceGroundGeom.setMaterial(iceGroundMat);
        iceGroundGeom.setQueueBucket(com.jme3.renderer.queue.RenderQueue.Bucket.Transparent);
        iceGroundGeom.rotate(-FastMath.HALF_PI, 0, 0);
        iceGroundGeom.setLocalTranslation(0, surfaceElevationY + 0.22f, worldHeight);
        iceGroundNode.attachChild(iceGroundGeom);

        // Crystalline Hoarfrost Overlay
        hoarfrostMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        hoarfrostMat.setColor("Color", new ColorRGBA(0.96f, 0.98f, 1.0f, 0.0f));
        hoarfrostMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        hoarfrostMat.getAdditionalRenderState().setDepthWrite(false);
        hoarfrostMat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

        Quad hoarQuad = new Quad(worldWidth, worldHeight);
        hoarfrostGeom = new Geometry("HoarfrostCoverMesh", hoarQuad);
        hoarfrostGeom.setMaterial(hoarfrostMat);
        hoarfrostGeom.setQueueBucket(com.jme3.renderer.queue.RenderQueue.Bucket.Transparent);
        hoarfrostGeom.rotate(-FastMath.HALF_PI, 0, 0);
        hoarfrostGeom.setLocalTranslation(0, surfaceElevationY + 0.15f, worldHeight);
        hoarfrostNode.attachChild(hoarfrostGeom);

        // Rain Wetness / Reflective Puddle Sheen Overlay
        rainWetnessMat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        rainWetnessMat.setBoolean("UseMaterialColors", true);
        rainWetnessMat.setColor("Diffuse", new ColorRGBA(0.18f, 0.42f, 0.65f, 0.0f));
        rainWetnessMat.setColor("Specular", new ColorRGBA(0.90f, 0.95f, 1.0f, 1.0f));
        rainWetnessMat.setFloat("Shininess", 96f);
        rainWetnessMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        rainWetnessMat.getAdditionalRenderState().setDepthWrite(false);
        rainWetnessMat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

        Quad rainQuad = new Quad(worldWidth, worldHeight);
        rainWetnessGeom = new Geometry("RainWetnessMesh", rainQuad);
        rainWetnessGeom.setMaterial(rainWetnessMat);
        rainWetnessGeom.setQueueBucket(com.jme3.renderer.queue.RenderQueue.Bucket.Transparent);
        rainWetnessGeom.rotate(-FastMath.HALF_PI, 0, 0);
        rainWetnessGeom.setLocalTranslation(0, surfaceElevationY + 0.12f, worldHeight);
        rainWetnessNode.attachChild(rainWetnessGeom);

        snowGroundNode.setCullHint(Spatial.CullHint.Always);
        iceGroundNode.setCullHint(Spatial.CullHint.Always);
        hoarfrostNode.setCullHint(Spatial.CullHint.Always);
        rainWetnessNode.setCullHint(Spatial.CullHint.Always);
        rootNode.attachChild(snowGroundNode);
        rootNode.attachChild(iceGroundNode);
        rootNode.attachChild(hoarfrostNode);
        rootNode.attachChild(rainWetnessNode);
    }

    public void update(WeatherSystem weather, boolean showSnowCover) {
        if (weather == null) return;
        float snowDepthMm = weather.getSnowDepthMm();
        float iceThicknessMm = weather.getIceThicknessMm();

        if (showSnowCover && snowGroundMat != null) {
            float snowAlpha = Math.min(0.92f, snowDepthMm / 50.0f);
            snowGroundMat.setColor("Color", new ColorRGBA(0.98f, 0.99f, 1.0f, snowAlpha));
            snowGroundNode.setCullHint(snowAlpha > 0.02f ? Spatial.CullHint.Never : Spatial.CullHint.Always);

            float snowElevationY = surfaceElevationY + 0.18f + Math.min(0.25f, (snowDepthMm / 200.0f) * 0.25f);
            if (snowGroundGeom != null) {
                Vector3f p = snowGroundGeom.getLocalTranslation();
                p.y = snowElevationY;
                snowGroundGeom.setLocalTranslation(p);
            }
        } else if (snowGroundNode != null) {
            snowGroundNode.setCullHint(Spatial.CullHint.Always);
        }

        if (rainWetnessMat != null && rainWetnessNode != null) {
            float rainRate = weather.getRainfall();
            float wetAlpha = rainRate > 0.3f ? Math.min(0.28f, 0.08f + (rainRate / 25.0f) * 0.20f) : 0.0f;
            rainWetnessMat.setColor("Diffuse", new ColorRGBA(0.16f, 0.40f, 0.62f, wetAlpha));
            rainWetnessNode.setCullHint(wetAlpha > 0.02f ? Spatial.CullHint.Never : Spatial.CullHint.Always);
        }

        if (iceGroundMat != null) {
            float iceAlpha = Math.min(0.85f, iceThicknessMm / 30.0f);
            iceGroundMat.setColor("Color", new ColorRGBA(0.68f, 0.88f, 1.0f, iceAlpha));
            iceGroundNode.setCullHint(iceAlpha > 0.02f ? Spatial.CullHint.Never : Spatial.CullHint.Always);
        }

        float temp = weather.getTemperature();
        float humidity = weather.getHumidity();
        boolean hoarfrostCondition = (temp >= -2.5f && temp <= 2.5f && humidity > 0.78f && snowDepthMm < 1.0f);
        if (hoarfrostMat != null && hoarfrostNode != null) {
            float hoarAlpha = hoarfrostCondition ? Math.min(0.42f, (humidity - 0.78f) * 2.1f) : 0.0f;
            hoarfrostMat.setColor("Color", new ColorRGBA(0.96f, 0.98f, 1.0f, hoarAlpha));
            hoarfrostNode.setCullHint(hoarAlpha > 0.02f ? Spatial.CullHint.Never : Spatial.CullHint.Always);
        }
    }

    public void detach() {
        if (snowGroundNode != null) snowGroundNode.removeFromParent();
        if (iceGroundNode != null) iceGroundNode.removeFromParent();
        if (hoarfrostNode != null) hoarfrostNode.removeFromParent();
        if (rainWetnessNode != null) rainWetnessNode.removeFromParent();
    }
}
