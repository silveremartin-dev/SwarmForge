/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.view;

import com.jme3.util.BufferUtils;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import com.jme3.system.JmeContext;
import java.nio.ByteBuffer;

/**
 * JavaFX pane hosting the JMonkeyEngine view.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class GameViewPane extends Pane {

    private static GameViewPane sharedInstance;
    private static final Object LOCK = new Object();

    public static GameViewPane getSharedInstance(int width, int height) {
        synchronized (LOCK) {
            if (sharedInstance == null) {
                sharedInstance = new GameViewPane(width, height);
            }
            return sharedInstance;
        }
    }

    public static GameViewPane getSharedInstance() {
        return getSharedInstance(1024, 768);
    }

    private final ImageView imageView;
    private final JmeGameApp gameApp;
    private final WritableImage writableImage;

    public GameViewPane(int width, int height) {
        org.swarmforge.client.util.IconUtils.silenceJme3Warnings();
        this.setPrefSize(width, height);

        ByteBuffer directPixelBuffer = BufferUtils.createByteBuffer(width * height * 4);
        PixelBuffer<ByteBuffer> fxPixelBuffer = new PixelBuffer<>(
                width, height, directPixelBuffer, PixelFormat.getByteBgraPreInstance());
        writableImage = new WritableImage(fxPixelBuffer);
        imageView = new ImageView(writableImage);
        imageView.fitWidthProperty().bind(this.widthProperty());
        imageView.fitHeightProperty().bind(this.heightProperty());
        imageView.setPreserveRatio(false);
        imageView.setScaleY(-1); // OpenGL Framebuffer is bottom-up, flip Y to match JavaFX top-down
        getChildren().add(imageView);

        gameApp = new JmeGameApp(width, height);
        gameApp.setTargetPixelBuffer(fxPixelBuffer);

        // Start JME in separate daemon thread
        Thread jmeThread = new Thread(() -> {
            gameApp.start(JmeContext.Type.OffscreenSurface);
        }, "JME-Main");
        jmeThread.setDaemon(true);
        jmeThread.start();
    }

    public JmeGameApp getGameApp() {
        return gameApp;
    }

    public void setRenderingActive(boolean active) {
        if (gameApp != null) {
            gameApp.setRenderingActive(active);
        }
    }

    public boolean isRenderingActive() {
        return gameApp != null && gameApp.isRenderingActive();
    }

    public void setGamifiedVoxelMode(boolean gamified) {
        if (gameApp != null) {
            gameApp.setGamifiedVoxelMode(gamified);
        }
    }

    public void setRenderMode(org.swarmforge.client.ui.WorldEditorPane.RenderMode mode) {
        if (gameApp != null) {
            gameApp.setRenderMode(mode);
        }
    }

    public void setUVVisionMode(boolean enabled) {
        if (gameApp != null) {
            gameApp.setUVVisionMode(enabled);
        }
    }

    public boolean isUVVisionMode() {
        return gameApp != null && gameApp.isUVVisionMode();
    }

    public void setOmmatidialVisionMode(boolean enabled) {
        if (gameApp != null) {
            gameApp.setOmmatidialVisionMode(enabled);
        }
    }

    public boolean isOmmatidialVisionMode() {
        return gameApp != null && gameApp.isOmmatidialVisionMode();
    }

    public void stop() {
        if (gameApp != null) {
            gameApp.stopApp();
        }
    }

    public void setTerrainListener(JmeGameApp.TerrainModificationListener listener) {
        gameApp.setTerrainListener(listener);
    }
}
