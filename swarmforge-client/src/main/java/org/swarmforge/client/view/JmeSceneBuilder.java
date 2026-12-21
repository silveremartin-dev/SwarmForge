/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.view;

import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.texture.Texture;
import com.jme3.util.BufferUtils;
import com.jme3.util.TangentBinormalGenerator;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.domain.TerrariumCell;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Helper class encapsulating terrain mesh generation, environment visual synchronization,
 * ommatidial compound-eye overlay construction, and timelapse frame recording for {@link JmeGameApp}.
 */
public final class JmeSceneBuilder {

    private static final Logger LOG = Logger.getLogger(JmeSceneBuilder.class.getName());

    private final JmeGameApp app;

    public JmeSceneBuilder(JmeGameApp app) {
        this.app = app;
    }

    void renderTerrarium(Terrarium terrarium) {
        app.lastTerrarium = terrarium;
        app.enqueueTask(() -> {
            if (app.terrainNode != null) {
                app.terrainNode.removeFromParent();
            }
            app.terrainNode = new Node("Terrain");

            int w = terrarium.getWidth();
            int h = terrarium.getHeight();

            Material soilMat;
            if (app.isGamifiedVoxelMode) {
                soilMat = new Material(app.getAssetManager(), "Common/MatDefs/Light/Lighting.j3md");
                soilMat.setBoolean("UseMaterialColors", true);
                soilMat.setBoolean("UseVertexColor", true);
                soilMat.setColor("Diffuse", ColorRGBA.White);
                soilMat.setColor("Ambient", new ColorRGBA(0.55f, 0.55f, 0.55f, 1f));
                Texture atlasTex = VoxelTextureAtlas.getAtlasTexture();
                soilMat.setTexture("DiffuseMap", atlasTex);
            } else {
                soilMat = new Material(app.getAssetManager(), "Common/MatDefs/Light/Lighting.j3md");
                soilMat.setBoolean("UseMaterialColors", true);
                soilMat.setBoolean("UseVertexColor", true);
                soilMat.setColor("Diffuse", ColorRGBA.White);
                soilMat.setColor("Ambient", new ColorRGBA(0.58f, 0.60f, 0.62f, 1f));
                soilMat.setColor("Specular", new ColorRGBA(0.18f, 0.18f, 0.20f, 1f));
                soilMat.setFloat("Shininess", 16f);

                double lat = Math.abs(terrarium.getLatitude());
                int sandCount = 0, rockCount = 0, clayCount = 0, grassCount = 0;
                int sampleStep = Math.max(1, terrarium.getWidth() / 16);
                for (int sx = 0; sx < terrarium.getWidth(); sx += sampleStep) {
                    for (int sy = 0; sy < terrarium.getHeight(); sy += sampleStep) {
                        float elev = terrarium.getSurfaceElevation(sx, sy);
                        int sz = Math.max(0, Math.min(terrarium.getDepth() - 1, (int) elev));
                        TerrariumCell cell = terrarium.getCell(sx, sy, sz);
                        if (cell != null) {
                            switch (cell.material()) {
                                case SAND -> sandCount++;
                                case ROCK, GRAVEL -> rockCount++;
                                case CLAY, PEAT -> clayCount++;
                                default -> grassCount++;
                            }
                        }
                    }
                }

                String diffusePath;
                String normalPath;
                if (lat > 60.0) {
                    diffusePath = "textures/3td_RockGround_01.JPG";
                    normalPath = "textures/3td_RockGround_01_NRM.png";
                } else if (sandCount > grassCount && sandCount > rockCount && sandCount >= clayCount) {
                    diffusePath = "textures/3td_sand_01_256.png";
                    normalPath = "textures/3td_Gravel_01_NRM.png";
                } else if (clayCount > grassCount && clayCount > rockCount) {
                    diffusePath = "textures/3td_RedDirt_01.png";
                    normalPath = "textures/3td_RedDirt_01_NRM.png";
                } else if (rockCount > grassCount) {
                    diffusePath = "textures/3td_RockGround_01.JPG";
                    normalPath = "textures/3td_RockGround_01_NRM.png";
                } else {
                    diffusePath = "textures/3td_ground_03.jpg";
                    normalPath = "textures/3td_AfricaGrass_Dry_NRM.png";
                }

                try {
                    Texture diffuseTex = app.getAssetManager().loadTexture(diffusePath);
                    diffuseTex.setWrap(Texture.WrapMode.Repeat);
                    diffuseTex.setMinFilter(Texture.MinFilter.Trilinear);
                    diffuseTex.setMagFilter(Texture.MagFilter.Bilinear);
                    soilMat.setTexture("DiffuseMap", diffuseTex);
                } catch (Exception e) {
                    try {
                        Texture fallbackTex = app.getAssetManager().loadTexture("textures/3td_AfricaGrass_Dry.png");
                        fallbackTex.setWrap(Texture.WrapMode.Repeat);
                        soilMat.setTexture("DiffuseMap", fallbackTex);
                    } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("JmeSceneBuilder").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
                }
                if (normalPath != null) {
                    try {
                        Texture normalTex = app.getAssetManager().loadTexture(normalPath);
                        normalTex.setWrap(Texture.WrapMode.Repeat);
                        soilMat.setTexture("NormalMap", normalTex);
                    } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("JmeSceneBuilder").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
                }
            }

            soilMat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

            TerrainMeshGenerator generator = new TerrainMeshGenerator();
            Mesh terrainMesh = generator.generateMesh(terrarium, app.slicePlaneRatio, app.showSkirt, app.isGamifiedVoxelMode);
            if (!app.isGamifiedVoxelMode && soilMat.getParam("NormalMap") != null) {
                try {
                    Logger tbLog = Logger.getLogger("com.jme3.util.TangentBinormalGenerator");
                    tbLog.setLevel(Level.OFF);
                    tbLog.setUseParentHandlers(false);
                    TangentBinormalGenerator.generate(terrainMesh);
                } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("JmeSceneBuilder").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
            }
            Geometry terrainGeom = new Geometry("TerrainMesh", terrainMesh);
            terrainGeom.setMaterial(soilMat);
            terrainGeom.setShadowMode(RenderQueue.ShadowMode.Receive);
            app.terrainNode.attachChild(terrainGeom);

            Mesh waterMesh = generator.generateWaterMesh(terrarium, app.slicePlaneRatio);
            if (waterMesh != null) {
                try {
                    TangentBinormalGenerator.generate(waterMesh);
                } catch (Exception ignored) {
                    org.slf4j.LoggerFactory.getLogger("JmeSceneBuilder").debug("Water tangent gen skipped: {}", ignored.getMessage());
                }
                Geometry waterGeom = new Geometry("WaterMesh", waterMesh);
                Material waterMat = new Material(app.getAssetManager(), "Common/MatDefs/Light/Lighting.j3md");
                waterMat.setBoolean("UseMaterialColors", true);
                waterMat.setBoolean("UseVertexColor", true);
                waterMat.setColor("Diffuse", new ColorRGBA(0.14f, 0.54f, 0.86f, 0.76f));
                waterMat.setColor("Ambient", new ColorRGBA(0.16f, 0.46f, 0.74f, 0.76f));
                waterMat.setColor("Specular", new ColorRGBA(0.95f, 0.98f, 1.0f, 1.0f));
                waterMat.setFloat("Shininess", 112f);
                try {
                    Texture rippleNorm = app.getAssetManager().loadTexture("textures/normal.png");
                    rippleNorm.setWrap(Texture.WrapMode.Repeat);
                    waterMat.setTexture("NormalMap", rippleNorm);
                } catch (Exception ignored) {
                    org.slf4j.LoggerFactory.getLogger("JmeSceneBuilder").debug("Water normal map fallback: {}", ignored.getMessage());
                }
                waterMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
                waterMat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
                waterGeom.setMaterial(waterMat);
                waterGeom.setQueueBucket(RenderQueue.Bucket.Transparent);
                app.terrainNode.attachChild(waterGeom);
            }

            if (app.showElevationIsolines) {
                Mesh isoMesh = generator.generateIsolinesMesh(terrarium, app.slicePlaneRatio, 2.0f);
                if (isoMesh != null) {
                    Geometry isoGeom = new Geometry("ElevationIsolines", isoMesh);
                    Material isoMat = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
                    isoMat.setColor("Color", new ColorRGBA(0.35f, 0.85f, 1.0f, 0.9f));
                    isoGeom.setMaterial(isoMat);
                    app.terrainNode.attachChild(isoGeom);
                }
            }

            app.getRootNode().attachChild(app.terrainNode);

            if (app.weatherVisualizer != null) {
                app.weatherVisualizer.setWorldDimensions(w, h);
                app.weatherVisualizer.setSurfaceElevation(terrarium.getSurfaceElevation(w / 2f, h / 2f));
            }

            if (app.vegetationVisualizer != null) {
                app.vegetationVisualizer.setLatitude(terrarium.getLatitude());
                app.vegetationVisualizer.rebuildVegetation(w, h, terrarium, app.simulation != null ? app.simulation.getVegetationSystem() : null);
            }

            float terrainSideMeters = Math.max(10.0f, (float) w);
            if (app.tunnelVisualizer != null) {
                app.tunnelVisualizer.setTerrarium(terrarium);
                app.tunnelVisualizer.setTerrainDimensions(terrainSideMeters, w);
            }
            if (app.insectVisualizer != null) {
                app.insectVisualizer.setTerrainDimensions(terrainSideMeters, w);
            }

            float surfaceY = terrarium.getSurfaceElevation(w / 2f, h / 2f);
            if (app.pheromoneVisualizer == null) {
                app.pheromoneVisualizer = new PheromoneVisualizer(app.getAssetManager());
                app.pheromoneVisualizer.initialize(w, h, surfaceY);
                app.getRootNode().attachChild(app.pheromoneVisualizer.getRootNode());
            } else {
                app.pheromoneVisualizer.initialize(w, h, surfaceY);
            }

            if (!app.initialCameraConfigured) {
                app.initialCameraConfigured = true;
                float targetX = w / 2f;
                float targetZ = h / 2f;
                float targetY = surfaceY;
                if (app.simulation != null && !app.simulation.getColonies().isEmpty()) {
                    Colony colony = app.simulation.getColonies().get(0);
                    targetX = colony.getNestX();
                    targetZ = colony.getNestY();
                    targetY = terrarium.getSurfaceElevation(targetX, targetZ);
                }
                app.cameraTarget.set(targetX, targetY, targetZ);
                Camera cam = app.getCamera();
                cam.setLocation(new Vector3f(targetX, targetY + 16.0f, targetZ + 22.0f));
                cam.lookAt(new Vector3f(targetX, targetY + 0.5f, targetZ), Vector3f.UNIT_Y);
            }
        });
    }

    void rebuildTerrainSliceOnly(Terrarium terrarium) {
        if (terrarium == null || app.terrainNode == null) { if (terrarium != null) renderTerrarium(terrarium); return; }
        Geometry existingTerrain = (Geometry) app.terrainNode.getChild("TerrainMesh");
        if (existingTerrain == null) { renderTerrarium(terrarium); return; }
        TerrainMeshGenerator generator = new TerrainMeshGenerator();
        Mesh terrainMesh = generator.generateMesh(terrarium, app.slicePlaneRatio, app.showSkirt, app.isGamifiedVoxelMode);
        if (!app.isGamifiedVoxelMode && existingTerrain.getMaterial().getParam("NormalMap") != null) TangentBinormalGenerator.generate(terrainMesh);
        existingTerrain.setMesh(terrainMesh);
        existingTerrain.updateModelBound();
        com.jme3.scene.Spatial existingWater = app.terrainNode.getChild("WaterMesh");
        if (existingWater instanceof Geometry waterGeom) {
            Mesh waterMesh = generator.generateWaterMesh(terrarium, app.slicePlaneRatio);
            if (waterMesh != null) {
                TangentBinormalGenerator.generate(waterMesh);
                waterGeom.setMesh(waterMesh);
                waterGeom.updateModelBound();
                waterGeom.setCullHint(com.jme3.scene.Spatial.CullHint.Dynamic);
            } else {
                waterGeom.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
            }
        }
    }

    void checkAndUpdateNestArchitectures() {
        if (app.vegetationVisualizer == null || app.simulation == null) return;
        List<Colony> colonies = app.simulation.getColonies();
        int signature = (colonies != null ? colonies.size() * 31 : 0);
        if (colonies != null) {
            for (Colony c : colonies) {
                signature = signature * 31 + Float.floatToIntBits(c.getNestX()) + Float.floatToIntBits(c.getNestY());
                if (c.getSpecies() != null && c.getSpecies().getNestType() != null) {
                    signature = signature * 31 + c.getSpecies().getNestType().hashCode();
                }
            }
        }
        if (signature != app.lastColonySignature || app.currentRenderMode != app.lastNestRenderMode) {
            app.lastColonySignature = signature;
            app.lastNestRenderMode = app.currentRenderMode;
            app.vegetationVisualizer.updateNestArchitectures(colonies, app.currentRenderMode);
            if (colonies != null) {
                for (Colony colony : colonies) {
                    String spName = colony.getSpecies() != null ? colony.getSpecies().getCommonName().toLowerCase() : "";
                    String arch = colony.getSpecies() != null && colony.getSpecies().getNestType() != null ? colony.getSpecies().getNestType().toUpperCase() : "";
                    if (spName.contains("wasp") || spName.contains("guêpe") || spName.contains("vespula") || arch.contains("PAPER") || arch.contains("ARBOREAL")) {
                        app.vegetationVisualizer.ensureHostTreeForWaspNest(colony.getNestX(), colony.getNestY(), colony.getNestZ());
                    }
                }
            }
        }
    }

    void updateEnvironmentVisuals(float tpf) {
        if (app.tunnelVisualizer == null) {
            app.tunnelVisualizer = new TunnelVisualizer(app.getAssetManager());
            app.getRootNode().attachChild(app.tunnelVisualizer.getRootNode());
        }
        if (app.weatherVisualizer == null) {
            app.weatherVisualizer = new WeatherVisualizer(app.getAssetManager(), app.sunLight);
            app.getRootNode().attachChild(app.weatherVisualizer.getRootNode());
        }
        if (app.vegetationVisualizer == null) {
            app.vegetationVisualizer = new VegetationVisualizer(app.getAssetManager());
            if (app.simulation != null && app.simulation.getTerrarium() != null) {
                app.vegetationVisualizer.setLatitude(app.simulation.getTerrarium().getLatitude());
            }
            app.vegetationVisualizer.rebuildVegetation(
                app.simulation != null && app.simulation.getTerrarium() != null ? app.simulation.getTerrarium().getWidth() : 64,
                app.simulation != null && app.simulation.getTerrarium() != null ? app.simulation.getTerrarium().getHeight() : 64,
                app.simulation != null ? app.simulation.getTerrarium() : null,
                app.simulation != null ? app.simulation.getVegetationSystem() : null
            );
            app.getRootNode().attachChild(app.vegetationVisualizer.getRootNode());
        }

        if (app.simulation != null) {
            if (app.simulation.getTerrarium() != null) {
                app.vegetationVisualizer.setLatitude(app.simulation.getTerrarium().getLatitude());
            }
            if (app.simulation.getSeasonManager() != null) {
                app.vegetationVisualizer.setSeason(app.simulation.getSeasonManager().getCurrentSeason());
            }
            checkAndUpdateNestArchitectures();
            for (Colony colony : app.simulation.getColonies()) {
                if (colony.getTunnelNetwork() != null) {
                    if (colony.getSpecies() != null) {
                        float reqDiam = colony.getSpecies().getRequiredTunnelDiameterMm();
                        if (reqDiam > 0) {
                            app.tunnelVisualizer.setCustomGalleryDiameterMm(Math.max(4.0f, reqDiam));
                        }
                    }
                    app.tunnelVisualizer.update(colony.getTunnelNetwork());
                }
            }
            if (app.simulation.getWeather() != null) {
                app.weatherVisualizer.update(app.simulation.getWeather(), tpf);
            } else if (app.weatherVisualizer != null) {
                app.weatherVisualizer.update(null, tpf);
            }
            if (app.vegetationVisualizer != null) {
                app.vegetationVisualizer.update(app.simulation.getWeather(), tpf);
            }
            animateWaterRipples(tpf);
        } else {
            if (app.weatherVisualizer != null) {
                app.weatherVisualizer.update(null, tpf);
            }
            if (app.vegetationVisualizer != null) {
                app.vegetationVisualizer.update(null, tpf);
            }
            animateWaterRipples(tpf);
        }
    }

    private float waterAnimTime = 0.0f;
    private final ColorRGBA waterSpecularColor = new ColorRGBA(0.85f, 0.94f, 1.0f, 1.0f);

    private void animateWaterRipples(float tpf) {
        if (app.terrainNode == null) return;
        com.jme3.scene.Spatial waterSpatial = app.terrainNode.getChild("WaterMesh");
        if (waterSpatial instanceof Geometry waterGeom && waterGeom.getMaterial() != null) {
            waterAnimTime += tpf;
            float shimmer = 0.85f + 0.15f * (float) Math.sin(waterAnimTime * 2.4f);
            float rippleY = 0.015f * (float) Math.sin(waterAnimTime * 1.8f);
            waterGeom.setLocalTranslation(0.0f, rippleY, 0.0f);
            Material mat = waterGeom.getMaterial();
            if (mat.getMaterialDef().getMaterialParam("Specular") != null) {
                waterSpecularColor.set(0.85f * shimmer, 0.94f * shimmer, 1.0f, 1.0f);
                mat.setColor("Specular", waterSpecularColor);
            }
        }
    }

    Node createOmmatidialGuiOverlay() {
        Node ommatidialGuiNode = new Node("OmmatidialScreenOverlay");

        float screenW = app.width > 0 ? (float) app.width : 1280f;
        float screenH = app.height > 0 ? (float) app.height : 800f;

        float hexRadius = 22.0f;
        float hexWidth = hexRadius * 1.73205f;
        float rowHeight = hexRadius * 1.5f;

        int cols = (int) Math.ceil(screenW / hexWidth) + 2;
        int rows = (int) Math.ceil(screenH / rowHeight) + 2;

        List<Float> verts = new ArrayList<>();
        List<Float> colors = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        int indexOffset = 0;

        Material facetMat = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        facetMat.setBoolean("VertexColor", true);
        facetMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        facetMat.getAdditionalRenderState().setDepthWrite(false);

        for (int r = 0; r < rows; r++) {
            float yCenter = r * rowHeight;
            float xOffset = (r % 2 == 1) ? hexWidth * 0.5f : 0.0f;
            for (int c = 0; c < cols; c++) {
                float xCenter = c * hexWidth + xOffset;

                float dx = (xCenter - screenW * 0.5f) / (screenW * 0.5f);
                float dy = (yCenter - screenH * 0.5f) / (screenH * 0.5f);
                float distSq = dx * dx + dy * dy;
                float borderAlpha = Math.min(0.50f, 0.16f + distSq * 0.32f);

                for (int i = 0; i < 6; i++) {
                    float angle1 = (float) (Math.PI / 3.0 * i + Math.PI / 6.0);
                    float angle2 = (float) (Math.PI / 3.0 * ((i + 1) % 6) + Math.PI / 6.0);

                    float x1 = xCenter + hexRadius * (float) Math.cos(angle1);
                    float y1 = yCenter + hexRadius * (float) Math.sin(angle1);
                    float x2 = xCenter + hexRadius * (float) Math.cos(angle2);
                    float y2 = yCenter + hexRadius * (float) Math.sin(angle2);

                    float perpX = -(y2 - y1);
                    float perpY = (x2 - x1);
                    float len = (float) Math.sqrt(perpX * perpX + perpY * perpY);
                    if (len > 0.001f) {
                        perpX = (perpX / len) * 0.75f;
                        perpY = (perpY / len) * 0.75f;
                    }

                    verts.add(x1 + perpX); verts.add(y1 + perpY); verts.add(0.0f);
                    verts.add(x1 - perpX); verts.add(y1 - perpY); verts.add(0.0f);
                    verts.add(x2 + perpX); verts.add(y2 + perpY); verts.add(0.0f);
                    verts.add(x2 - perpX); verts.add(y2 - perpY); verts.add(0.0f);

                    for (int k = 0; k < 4; k++) {
                        colors.add(0.12f); colors.add(0.22f); colors.add(0.35f); colors.add(borderAlpha);
                    }

                    indices.add(indexOffset + 0); indices.add(indexOffset + 1); indices.add(indexOffset + 2);
                    indices.add(indexOffset + 2); indices.add(indexOffset + 1); indices.add(indexOffset + 3);
                    indexOffset += 4;
                }
            }
        }

        if (!verts.isEmpty()) {
            Mesh facetMesh = new Mesh();
            facetMesh.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(toFloatArray(verts)));
            facetMesh.setBuffer(VertexBuffer.Type.Color, 4, BufferUtils.createFloatBuffer(toFloatArray(colors)));
            facetMesh.setBuffer(VertexBuffer.Type.Index, 1, BufferUtils.createIntBuffer(toIntArray(indices)));
            facetMesh.updateBound();

            Geometry facetGeom = new Geometry("FacetGridScreen", facetMesh);
            facetGeom.setMaterial(facetMat);
            facetGeom.setQueueBucket(RenderQueue.Bucket.Gui);
            ommatidialGuiNode.attachChild(facetGeom);
        }
        return ommatidialGuiNode;
    }

    private static final java.util.concurrent.ExecutorService FRAME_SAVER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SwarmForge-FrameSaver"); t.setDaemon(true); return t;
    });

    void saveFrame(byte[] pixelData, int width, int height, File recordingDir, int frameNumber) {
        final byte[] frameData = pixelData.clone();
        FRAME_SAVER.execute(() -> {
            try {
                BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                int[] intPixels = new int[width * height];
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        int i = ((height - 1 - y) * width + x) * 4;
                        intPixels[y * width + x] = (0xFF << 24) | ((frameData[i + 2] & 0xFF) << 16)
                                | ((frameData[i + 1] & 0xFF) << 8) | (frameData[i] & 0xFF);
                    }
                }
                image.setRGB(0, 0, width, height, intPixels, 0, width);
                ImageIO.write(image, "png", new File(recordingDir, String.format("frame_%05d.png", frameNumber)));
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to save video frame " + frameNumber + ": " + e.getMessage(), e);
            }
        });
    }

    private static float[] toFloatArray(List<Float> list) {
        float[] arr = new float[list.size()];
        for (int i = 0; i < list.size(); i++) arr[i] = list.get(i);
        return arr;
    }

    private static int[] toIntArray(List<Integer> list) {
        int[] arr = new int[list.size()];
        for (int i = 0; i < list.size(); i++) arr[i] = list.get(i);
        return arr;
    }
}
