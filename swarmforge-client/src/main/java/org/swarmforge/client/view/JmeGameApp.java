/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.view;

import com.jme3.app.SimpleApplication;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.system.AppSettings;
import com.jme3.util.BufferUtils;
import javafx.application.Platform;
import javafx.scene.image.PixelBuffer;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * JMonkeyEngine application rendering to an image buffer for JavaFX.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class JmeGameApp extends SimpleApplication {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(JmeGameApp.class);

    final int width;
    final int height;
    private final ConcurrentLinkedQueue<Runnable> taskQueue = new ConcurrentLinkedQueue<>();

    // Double-buffered JavaFX PixelBuffer transfer (JME reads+swizzles into private readbackBuffer; FX copies inside updateBuffer)
    private volatile PixelBuffer<ByteBuffer> fxPixelBuffer;
    private volatile double cachedCameraDepth = 0.0;
    private ByteBuffer readbackBuffer;
    private IntBuffer readbackIntView;
    private final java.util.concurrent.atomic.AtomicBoolean isTransferring = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final java.util.concurrent.atomic.AtomicBoolean isStopped = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final java.util.concurrent.atomic.AtomicBoolean isRenderingActive = new java.util.concurrent.atomic.AtomicBoolean(false);

    public void setRenderingActive(boolean active) {
        this.isRenderingActive.set(active);
    }

    public boolean isRenderingActive() {
        return this.isRenderingActive.get();
    }

    volatile org.swarmforge.core.simulation.Simulation simulation;
    private volatile org.swarmforge.client.network.SimulationClient networkClient;
    final java.util.Map<String, com.jme3.scene.Spatial> antVisuals = new java.util.HashMap<>();
    InsectVisualizer insectVisualizer;
    TunnelVisualizer tunnelVisualizer;
    Node terrainNode;
    String currentTool = "View Mode";
    TerrainModificationListener terrainListener;
    PheromoneVisualizer pheromoneVisualizer;
    WeatherVisualizer weatherVisualizer;
    VegetationVisualizer vegetationVisualizer;
    DirectionalLight sunLight;
    private volatile float antVisualScaleMultiplier = 1.0f;
    org.swarmforge.client.ui.WorldEditorPane.RenderMode currentRenderMode = org.swarmforge.client.ui.WorldEditorPane.RenderMode.REALISTIC;
    boolean isGamifiedVoxelMode = false;
    Node selectionReticleNode;

    private final JmeViewportInteractionController interactionController = new JmeViewportInteractionController(this);
    private final JmeSceneBuilder sceneBuilder = new JmeSceneBuilder(this);
    private final JmeAntVisualsUpdater antVisualsUpdater = new JmeAntVisualsUpdater(this);
    private final JmeLayerAndRenderModeController layerController = new JmeLayerAndRenderModeController(this);
    private final JmeFollowModeController followModeHelper = new JmeFollowModeController(this);
    private final JmeTimelapseRecorder timelapseRecorder = new JmeTimelapseRecorder(this);

    public org.swarmforge.client.network.SimulationClient getNetworkClient() {
        return networkClient;
    }

    public boolean isAntsVisible() {
        return layerController.antsVisible;
    }

    public float getAntVisualScaleMultiplier() {
        return antVisualScaleMultiplier;
    }

    public JmeSceneBuilder getSceneBuilder() {
        return sceneBuilder;
    }

    public enum CameraFollowMode { FREE, TPS, FPS }
    private volatile CameraFollowMode cameraFollowMode = CameraFollowMode.FREE;

    public void setCameraFollowMode(CameraFollowMode mode) {
        this.cameraFollowMode = mode != null ? mode : CameraFollowMode.FREE;
    }

    public CameraFollowMode getCameraFollowMode() {
        return cameraFollowMode;
    }

    public interface TerrainModificationListener {
        void onBlockChanged(int x, int y, int z, boolean added);
    }

    public interface ObjectSelectionListener {
        void onVoxelSelected(int x, int y, int z, String material, float moisture, float temp, float compaction);
        default void onIndividualSelected(String id, String caste, String stage, float health, float energy, float hunger, float age, String job) {}
        default void onChamberSelected(String chamberId) {}
        default void onHoverInfo(String text) {}
    }

    ObjectSelectionListener selectionListener;
    boolean isIndividualTrackingEnabled = true;

    public boolean isIndividualTrackingEnabled() {
        return isIndividualTrackingEnabled;
    }

    public void setIndividualTrackingEnabled(boolean enabled) {
        this.isIndividualTrackingEnabled = enabled;
        if (!enabled) {
            this.followedAntId = null;
        }
    }

    public void setSelectionListener(ObjectSelectionListener listener) {
        this.selectionListener = listener;
    }

    public void followIndividual(String individualId) {
        this.followedAntId = individualId;
    }

    public void setTerrainListener(TerrainModificationListener listener) {
        this.terrainListener = listener;
    }

    public JmeGameApp(int width, int height) {
        this.width = width;
        this.height = height;

        AppSettings settings = new AppSettings(true);
        settings.setWidth(width);
        settings.setHeight(height);
        settings.setFrameRate(60);
        settings.setRenderer(AppSettings.LWJGL_OPENGL33);
        settings.setAudioRenderer(null);
        setSettings(settings);
        setShowSettings(false);
        setPauseOnLostFocus(false);
    }

    public void setTargetPixelBuffer(PixelBuffer<ByteBuffer> fxPixelBuffer) {
        this.fxPixelBuffer = fxPixelBuffer;
        if (fxPixelBuffer != null) {
            this.readbackBuffer = ByteBuffer.allocateDirect(width * height * 4).order(java.nio.ByteOrder.nativeOrder());
            this.readbackIntView = this.readbackBuffer.asIntBuffer();
        } else {
            this.readbackBuffer = null;
            this.readbackIntView = null;
        }
    }

    public void setSimulation(org.swarmforge.core.simulation.Simulation simulation) {
        this.simulation = simulation;
    }

    public void setNetworkClient(org.swarmforge.client.network.SimulationClient client) {
        this.networkClient = client;
    }

    public void setTool(String tool) {
        this.currentTool = tool;
    }

    @Override
    public void simpleInitApp() {
        try {
            setDisplayFps(false);
            setDisplayStatView(false);

            DirectionalLight sun = new DirectionalLight();
            sun.setDirection(new Vector3f(-0.5f, -0.5f, -0.5f).normalizeLocal());
            sun.setColor(new ColorRGBA(1.15f, 1.12f, 1.04f, 1.0f));
            rootNode.addLight(sun);
            this.sunLight = sun;

            com.jme3.light.AmbientLight al = new com.jme3.light.AmbientLight();
            al.setColor(new ColorRGBA(0.50f, 0.52f, 0.56f, 1.0f));
            rootNode.addLight(al);

            com.jme3.shadow.DirectionalLightShadowRenderer dlsr = new com.jme3.shadow.DirectionalLightShadowRenderer(
                    assetManager, 2048, 3);
            dlsr.setLight(sun);
            dlsr.setShadowIntensity(0.40f);
            dlsr.setEdgeFilteringMode(com.jme3.shadow.EdgeFilteringMode.PCF8);
            dlsr.setShadowZExtend(150f);
            viewPort.addProcessor(dlsr);

            if (flyCam != null) {
                flyCam.setEnabled(false);
                flyCam.setDragToRotate(true);
            }
            cam.setLocation(new Vector3f(32, 45, 65));
            cam.lookAt(new Vector3f(32, 10, 32), Vector3f.UNIT_Y);
            viewPort.setBackgroundColor(ColorRGBA.Black);

            this.terrainNode = new com.jme3.scene.Node("TerrainNode");
            rootNode.attachChild(terrainNode);

            this.vegetationVisualizer = new VegetationVisualizer(assetManager);
            this.vegetationVisualizer.setRenderMode(currentRenderMode);
            rootNode.attachChild(this.vegetationVisualizer.getRootNode());

            this.tunnelVisualizer = new TunnelVisualizer(assetManager);
            rootNode.attachChild(this.tunnelVisualizer.getRootNode());

            this.insectVisualizer = new InsectVisualizer(assetManager);
            antVisualsUpdater.initializeInstancing();

            this.weatherVisualizer = new WeatherVisualizer(assetManager, this.sunLight);
            rootNode.attachChild(this.weatherVisualizer.getRootNode());

            this.selectionReticleNode = interactionController.createSelectionReticle();

            if (readbackBuffer == null) {
                readbackBuffer = BufferUtils.createByteBuffer(width * height * 4);
                readbackIntView = readbackBuffer.asIntBuffer();
            }

            if (inputManager != null) {
                inputManager.addMapping("Click",
                        new com.jme3.input.controls.MouseButtonTrigger(com.jme3.input.MouseInput.BUTTON_LEFT));
                inputManager.addListener(interactionController.actionListener, "Click");

                inputManager.addMapping("Pan_Left", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_A));
                inputManager.addMapping("Pan_Right", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_D));
                inputManager.addMapping("Pan_Forward", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_W));
                inputManager.addMapping("Pan_Back", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_S));
                inputManager.addMapping("Rotate_Left", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_Q));
                inputManager.addMapping("Rotate_Right", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_E));
                inputManager.addMapping("Zoom_In", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_R));
                inputManager.addMapping("Zoom_Out", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_F));
                inputManager.addMapping("Center_Colony", new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_C));
                inputManager.addMapping("Zoom_Wheel",
                        new com.jme3.input.controls.MouseAxisTrigger(com.jme3.input.MouseInput.AXIS_WHEEL, false));
                inputManager.addMapping("Zoom_Wheel_Neg",
                        new com.jme3.input.controls.MouseAxisTrigger(com.jme3.input.MouseInput.AXIS_WHEEL, true));

                inputManager.addListener(interactionController.cameraAnalogListener, "Pan_Left", "Pan_Right", "Pan_Forward", "Pan_Back",
                        "Rotate_Left", "Rotate_Right", "Zoom_In", "Zoom_Out", "Zoom_Wheel", "Zoom_Wheel_Neg");
                inputManager.addListener(interactionController.cameraActionListener, "Center_Colony");

                inputManager.addMapping("Toggle_Record",
                        new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_F9));
                inputManager.addListener(timelapseRecorder.recordListener, "Toggle_Record");
            }
        } catch (Throwable t) {
            LOG.error("Error during simpleInitApp: {}", t.getMessage(), t);
        }
    }

    public String getFollowedIndividualId() {
        return followedAntId;
    }

    String followedAntId = null;

    public void focusOnPosition(float targetX, float targetY, float targetZ) {
        enqueueTask(() -> {
            if (cam != null) {
                cam.setLocation(new Vector3f(targetX, targetZ + 30, targetY + 30));
                cam.lookAt(new Vector3f(targetX, targetZ, targetY), Vector3f.UNIT_Y);
            }
        });
    }

    float slicePlaneRatio = 1.0f;
    boolean showSkirt = true;
    boolean showElevationIsolines = false;
    private final java.util.concurrent.atomic.AtomicBoolean sliceRebuildPending = new java.util.concurrent.atomic.AtomicBoolean(false);

    public void setSlicePlaneRatio(float ratio) {
        this.slicePlaneRatio = Math.max(0.05f, Math.min(1.0f, ratio));
        if (sliceRebuildPending.compareAndSet(false, true)) {
            enqueueTask(() -> {
                sliceRebuildPending.set(false);
                if (vegetationVisualizer != null) {
                    vegetationVisualizer.setSlicePlaneRatio(this.slicePlaneRatio);
                }
                if (lastTerrarium != null) {
                    sceneBuilder.rebuildTerrainSliceOnly(lastTerrarium);
                }
            });
        }
    }

    public void setShowSkirt(boolean show) {
        this.showSkirt = show;
        enqueueTask(this::rebuildTerrainMesh);
    }

    public void setShowElevationIsolines(boolean show) {
        this.showElevationIsolines = show;
        enqueueTask(this::rebuildTerrainMesh);
    }

    public void setShowClimateIsolines(boolean show) {
        // Climate isolines handled via overlay/weather system
    }

    public void setShowPheromoneIsolines(boolean show) {
        enqueueTask(() -> {
            if (pheromoneVisualizer != null) {
                pheromoneVisualizer.setShowIsolines(show);
            }
        });
    }

    public void setTreeSpeciesComposition(int oak, int pine, int acacia, int cactus, int birch, int bamboo, int deadWood) {
        enqueueTask(() -> {
            if (vegetationVisualizer != null) {
                vegetationVisualizer.setTreeSpeciesComposition(oak, pine, acacia, cactus, birch, bamboo, deadWood);
                if (lastTerrarium != null) {
                    vegetationVisualizer.rebuildVegetation(lastTerrarium.getWidth(), lastTerrarium.getHeight(), lastTerrarium, simulation != null ? simulation.getVegetationSystem() : null);
                }
            }
        });
    }

    org.swarmforge.core.domain.Terrarium lastTerrarium;

    public void rebuildTerrainMesh() {
        if (simulation != null && simulation.getTerrarium() != null) {
            renderTerrarium(simulation.getTerrarium());
        } else if (lastTerrarium != null) {
            renderTerrarium(lastTerrarium);
        }
    }

    public void renderTerrarium(org.swarmforge.core.domain.Terrarium terrarium) {
        sceneBuilder.renderTerrarium(terrarium);
    }

    private boolean simulationPaused = false;

    public void setSimulationPaused(boolean paused) {
        this.simulationPaused = paused;
    }

    public boolean isSimulationPaused() {
        if (simulationPaused) return true;
        if (simulation == null) return true;
        return !simulation.isRunning()
                || simulation.getState() == org.swarmforge.core.simulation.Simulation.State.STOPPED
                || simulation.getState() == org.swarmforge.core.simulation.Simulation.State.PAUSED;
    }

    @Override
    public void simpleUpdate(float tpf) {
        if (isStopped.get()) {
            return;
        }
        while (!taskQueue.isEmpty()) {
            Runnable task = taskQueue.poll();
            if (task != null) {
                try {
                    task.run();
                } catch (Throwable t) {
                    LOG.error("JME task error: {}", t.getMessage(), t);
                }
            }
        }

        if (!isRenderingActive.get()) {
            try {
                Thread.sleep(50);
            } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            return;
        }

        boolean pausedOrStopped = isSimulationPaused();
        float effectiveTpf = pausedOrStopped ? 0.0f : tpf;

        if (cam != null) {
            org.swarmforge.core.domain.Terrarium ct = (simulation != null && simulation.getTerrarium() != null) ? simulation.getTerrarium() : lastTerrarium;
            float surfY = ct != null ? ct.getSurfaceElevation(cam.getLocation().x, cam.getLocation().z) : 16.0f;
            cachedCameraDepth = Math.max(0.0, surfY - cam.getLocation().y);
        }

        if (simulation != null || (networkClient != null && networkClient.isConnected())) {
            antVisualsUpdater.updateAntVisuals(effectiveTpf);
        }
        if (simulation != null) {
            sceneBuilder.updateEnvironmentVisuals(effectiveTpf);

            if (pheromoneVisualizer != null && simulation.getPheromoneGrid() != null) {
                try {
                    pheromoneVisualizer.update(simulation.getPheromoneGrid());
                } catch (Throwable t) {
                    LOG.error("PheromoneVisualizer Error: {}", t.getMessage(), t);
                }
            }

            followModeHelper.updateReticleAndFollowCamera(tpf, pausedOrStopped);
        }
    }

    public void pick(double fxX, double fxY, double paneW, double paneH) { interactionController.pick(fxX, fxY, paneW, paneH); }
    final Vector3f cameraTarget = new Vector3f(32, 10, 32);
    boolean initialCameraConfigured = false;
    public void hover(double fxX, double fxY, double paneW, double paneH) { interactionController.hover(fxX, fxY, paneW, paneH); }
    public void rotateCamera(float x, float y) { interactionController.rotateCamera(x, y); }
    public void panCamera(float dx, float dy) { interactionController.panCamera(dx, dy); }
    public void zoomCamera(float delta) { zoomCamera(delta, width / 2.0, height / 2.0, width, height); }
    public void zoomCamera(float delta, double fxX, double fxY, double paneW, double paneH) { interactionController.zoomCamera(delta, fxX, fxY, paneW, paneH); }
    public void panCameraTo(float x, float y, float z) { interactionController.panCameraTo(x, y, z); }
    public void focusCameraOnWorldCoords(double x, double y) { panCameraTo((float) x, 15.0f, (float) y); }
    public void focusCameraOnWorldCoords(float x, float y) { panCameraTo(x, 15.0f, y); }
    public void resetCamera() { interactionController.resetCamera(); }
    public void setTopDownView() { interactionController.setTopDownView(); }

    @Override
    public void simpleRender(com.jme3.renderer.RenderManager rm) {
        if (isStopped.get() || !isRenderingActive.get()) return;
        PixelBuffer<ByteBuffer> targetBuf = this.fxPixelBuffer;
        ByteBuffer srcBuf = this.readbackBuffer;
        if (targetBuf != null && srcBuf != null) {
            if (isTransferring.compareAndSet(false, true)) {
                try {
                    srcBuf.clear();
                    renderer.readFrameBuffer(null, srcBuf);
                    // RGBA -> BGRA swizzle in private staging buffer (never races with JavaFX Prism upload)
                    IntBuffer ints = this.readbackIntView;
                    int count = width * height;
                    for (int i = 0; i < count; i++) {
                        int p = ints.get(i);
                        ints.put(i, (p & 0xFF00FF00) | ((p & 0x00FF0000) >>> 16) | ((p & 0x000000FF) << 16));
                    }
                    srcBuf.rewind();
                    if (timelapseRecorder.isRecording()) {
                        timelapseRecorder.onRenderFrame(srcBuf, width, height);
                        srcBuf.rewind();
                    }
                    Platform.runLater(() -> {
                        try {
                            if (isRenderingActive.get() && this.fxPixelBuffer != null) {
                                this.fxPixelBuffer.updateBuffer(pb -> {
                                    ByteBuffer dst = pb.getBuffer();
                                    dst.clear();
                                    srcBuf.rewind();
                                    dst.put(srcBuf);
                                    dst.rewind();
                                    return null;
                                });
                            }
                        } finally { isTransferring.set(false); }
                    });
                } catch (Throwable t) { isTransferring.set(false); }
            }
        }
    }

    public void enqueueTask(Runnable task) { taskQueue.add(task); }
    int lastColonySignature = 0;
    org.swarmforge.client.ui.WorldEditorPane.RenderMode lastNestRenderMode = null;
    public void setUVVisionMode(boolean enabled) { layerController.setUVVisionMode(enabled); }
    public boolean isUVVisionMode() { return layerController.isUVVisionMode(); }
    public void setOmmatidialVisionMode(boolean enabled) { layerController.setOmmatidialVisionMode(enabled); }
    public boolean isOmmatidialVisionMode() { return layerController.isOmmatidialVisionMode(); }
    public void setGamifiedVoxelMode(boolean gamified) { enqueueTask(() -> layerController.applyRenderModeInternal(gamified ? org.swarmforge.client.ui.WorldEditorPane.RenderMode.GAMIFIED : org.swarmforge.client.ui.WorldEditorPane.RenderMode.REALISTIC)); }
    public void setRenderMode(org.swarmforge.client.ui.WorldEditorPane.RenderMode mode) {
        if (mode == org.swarmforge.client.ui.WorldEditorPane.RenderMode.SCIENTIFIC) return;
        enqueueTask(() -> layerController.applyRenderModeInternal(mode));
    }
    public void setTerrainVisible(boolean visible) { layerController.setTerrainVisible(visible); }
    public void setTunnelsVisible(boolean visible) { layerController.setTunnelsVisible(visible); }
    public void setAntsVisible(boolean visible) { layerController.setAntsVisible(visible); }
    public void setPheromonesVisible(boolean visible) { layerController.setPheromonesVisible(visible); }
    public void setWeatherVisible(boolean visible) { layerController.setWeatherVisible(visible); }
    public void setVegetationVisible(boolean visible) { layerController.setVegetationVisible(visible); }
    public double getCameraDepth() {
        return cachedCameraDepth;
    }
    public void setInsectVisualScaleMultiplier(float multiplier) { this.antVisualScaleMultiplier = multiplier; }

    public void stopApp() {
        if (isStopped.compareAndSet(false, true)) {
            this.fxPixelBuffer = null;
            try { this.stop(false); } catch (Throwable ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("JmeGameApp").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
        }
    }
}
