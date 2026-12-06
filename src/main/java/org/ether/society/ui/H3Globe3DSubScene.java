/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 * SINCE: 2.0
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.ether.society.ui;

import javafx.animation.AnimationTimer;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Hardware-accelerated 3D Globe SubScene utilizing JavaFX 3D MeshView,
 * PhongMaterial shading, depth buffer, and solar lighting.
 */
public class H3Globe3DSubScene {

    private static final Logger logger = LoggerFactory.getLogger(H3Globe3DSubScene.class);

    private final SubScene subScene;
    private final Group rootGroup = new Group();
    private final Group globeGroup = new Group();
    private final PerspectiveCamera camera = new PerspectiveCamera(true);

    private final Rotate rotateX = new Rotate(0, Rotate.X_AXIS);
    private final Rotate rotateY = new Rotate(0, Rotate.Y_AXIS);

    private final Sphere oceanSphere;
    private final Sphere atmosphereSphere;
    private final Sphere cloudSphere;

    private final PointLight sunLight;
    private final AmbientLight ambientLight;

    /** Internal state: globe radius (double). */
    private double globeRadius = 300.0;
    /** Internal state: relief scale (double). */
    private double reliefScale = 1.0;
    /** Internal state: last mouse x (double). */
    private double lastMouseX, lastMouseY;
    private AnimationTimer flyTimer;
    private AnimationTimer autoRotateTimer;
    /** Internal state: auto rotating (boolean). */
    private boolean autoRotating = false;
    /** Internal state: default camera z (double). */
    private static final double DEFAULT_CAMERA_Z = -850.0;

    /**
     * H3globe3dsub scene.
     *
     * @param width the width parameter (double)
     * @param height the height parameter (double)
     */
    public H3Globe3DSubScene(double width, double height) {
        rootGroup.getChildren().add(globeGroup);

        // Setup 3D Camera
        camera.setNearClip(0.1);
        camera.setFarClip(10000.0);
        camera.setTranslateZ(DEFAULT_CAMERA_Z);
        rootGroup.getChildren().add(camera);

        // Setup Solar & Ambient Lighting
        sunLight = new PointLight(Color.rgb(255, 248, 220));
        sunLight.setTranslateX(1500.0);
        sunLight.setTranslateY(-500.0);
        sunLight.setTranslateZ(-1200.0);

        ambientLight = new AmbientLight(Color.rgb(45, 55, 75));
        rootGroup.getChildren().addAll(sunLight, ambientLight);

        // Ocean Base Sphere
        oceanSphere = new Sphere(globeRadius);
        PhongMaterial oceanMaterial = new PhongMaterial();
        oceanMaterial.setDiffuseColor(Color.rgb(10, 35, 80));
        oceanMaterial.setSpecularColor(Color.rgb(180, 220, 255));
        oceanMaterial.setSpecularPower(64.0);
        oceanSphere.setMaterial(oceanMaterial);
        globeGroup.getChildren().add(oceanSphere);

        // Cloud Layer Shell
        cloudSphere = new Sphere(globeRadius * 1.018);
        PhongMaterial cloudMaterial = new PhongMaterial();
        cloudMaterial.setDiffuseColor(Color.rgb(255, 255, 255, 0.25));
        cloudMaterial.setSpecularColor(Color.rgb(255, 255, 255, 0.40));
        cloudSphere.setMaterial(cloudMaterial);
        globeGroup.getChildren().add(cloudSphere);

        // Atmosphere Glow Shell
        atmosphereSphere = new Sphere(globeRadius * 1.035);
        PhongMaterial atmosphereMaterial = new PhongMaterial();
        atmosphereMaterial.setDiffuseColor(Color.rgb(56, 189, 248, 0.12));
        atmosphereMaterial.setSpecularColor(Color.rgb(56, 189, 248, 0.25));
        atmosphereSphere.setMaterial(atmosphereMaterial);
        globeGroup.getChildren().add(atmosphereSphere);

        // Globe Transformations
        globeGroup.getTransforms().addAll(rotateX, rotateY);

        // SubScene Initialization
        subScene = new SubScene(rootGroup, width, height, true, SceneAntialiasing.BALANCED);
        subScene.setCamera(camera);

        setupInteractionHandlers();
    }

    /**
     * Get sub scene.
     *
     * @return the resulting computation or state reference
     */
    public SubScene getSubScene() {
        return subScene;
    }

    /**
     * Reset camera.
     *
     */
    public void resetCamera() {
        camera.setTranslateZ(DEFAULT_CAMERA_Z);
        rotateX.setAngle(0);
        rotateY.setAngle(0);
    }

    /**
     * Is auto rotating.
     *
     * @return the resulting computation or state reference
     */
    public boolean isAutoRotating() {
        return autoRotating;
    }

    /**
     * Set auto rotating.
     *
     * @param autoRotating the auto rotating parameter (boolean)
     */
    public void setAutoRotating(boolean autoRotating) {
        this.autoRotating = autoRotating;
        if (autoRotating) {
            if (autoRotateTimer == null) {
                autoRotateTimer = new AnimationTimer() {
                    private long lastNs = 0L;
                    @Override
                    public void handle(long now) {
                        if (lastNs > 0L) {
                            double dtSec = Math.min(0.1, (now - lastNs) * 1.0e-9);
                            rotateY.setAngle((rotateY.getAngle() + 18.0 * dtSec) % 360.0);
                        }
                        lastNs = now;
                    }
                };
            }
            autoRotateTimer.start();
        } else {
            if (autoRotateTimer != null) {
                autoRotateTimer.stop();
            }
        }
    }

    /**
     * Set relief scale.
     *
     * @param scale the scale parameter (double)
     */
    public void setReliefScale(double scale) {
        this.reliefScale = scale;
    }

    /**
     * Get relief scale.
     *
     * @return the resulting computation or state reference
     */
    public double getReliefScale() {
        return reliefScale;
    }

    private void setupInteractionHandlers() {
        subScene.setOnMousePressed(e -> {
            lastMouseX = e.getSceneX();
            lastMouseY = e.getSceneY();
        });

        subScene.setOnMouseDragged(e -> {
            double deltaX = e.getSceneX() - lastMouseX;
            double deltaY = e.getSceneY() - lastMouseY;

            rotateY.setAngle(rotateY.getAngle() + deltaX * 0.4);
            rotateX.setAngle(Math.clamp(rotateX.getAngle() + deltaY * 0.4, -85.0, 85.0));

            lastMouseX = e.getSceneX();
            lastMouseY = e.getSceneY();
        });

        subScene.setOnScroll(e -> {
            double delta = e.getDeltaY();
            double newZ = camera.getTranslateZ() + delta * 2.0;
            camera.setTranslateZ(Math.clamp(newZ, -2200.0, -450.0));
        });
    }

    /**
     * Fly to.
     *
     * @param targetLat the target lat parameter (double)
     * @param targetLng the target lng parameter (double)
     */
    public void flyTo(double targetLat, double targetLng) {
        if (flyTimer != null) {
            flyTimer.stop();
        }

        final double startX = rotateX.getAngle();
        final double startY = rotateY.getAngle();

        final double targetRotateX = Math.clamp(targetLat, -85.0, 85.0);
        double dY = (180.0 - targetLng) - startY;
        while (dY > 180.0) dY -= 360.0;
        while (dY < -180.0) dY += 360.0;
        final double targetRotateY = startY + dY;

        final long durationNs = 1_000_000_000L;

        flyTimer = new AnimationTimer() {
            private long firstNow = -1L;
            @Override
            public void handle(long now) {
                if (firstNow < 0L) firstNow = now;
                double elapsed = (now - firstNow) / (double) durationNs;
                if (elapsed >= 1.0) {
                    rotateX.setAngle(targetRotateX);
                    rotateY.setAngle(targetRotateY);
                    stop();
                    flyTimer = null;
                } else {
                    double t = 0.5 - 0.5 * Math.cos(elapsed * Math.PI);
                    rotateX.setAngle(startX + t * (targetRotateX - startX));
                    rotateY.setAngle(startY + t * (targetRotateY - startY));
                }
            }
        };
        flyTimer.start();
    }

    /** Stops all active 3D globe animation timers on teardown. */
    public void dispose() {
        if (flyTimer != null) { flyTimer.stop(); flyTimer = null; }
        if (autoRotateTimer != null) { autoRotateTimer.stop(); autoRotateTimer = null; }
    }

    /**
     * Builds or updates the hardware 3D mesh representation of the H3 cell terrain.
     */
    private int[] cachedRawArgb;
    private int[] cachedSmoothArgb;
    private WritableImage cachedTextureMap;
    private PhongMaterial cachedTerrainMaterial;

    public void updateTerrainMesh(List<H3Cell> cells) {
        if (cells == null || cells.isEmpty()) return;

        int cellCount = cells.size();
        int texWidth = 512;
        int texHeight = 256;
        int pixelCount = texWidth * texHeight;
        if (cachedRawArgb == null || cachedRawArgb.length != pixelCount) {
            cachedRawArgb = new int[pixelCount];
            cachedSmoothArgb = new int[pixelCount];
        }
        int[] rawArgb = cachedRawArgb;
        java.util.Arrays.fill(rawArgb, 0xFF0A2350); // rgb(10, 35, 80)

        int radius = 4;
        int radiusSq = radius * radius;
        for (int i = 0; i < cellCount; i++) {
            H3Cell cell = cells.get(i);
            double lat = cell.getLatitude();
            double lng = cell.getLongitude();
            double u = (lng + 180.0) / 360.0;
            double v = (90.0 - lat) / 180.0;
            int px = Math.clamp((int) (u * texWidth), 0, texWidth - 1);
            int py = Math.clamp((int) (v * texHeight), 0, texHeight - 1);

            int argb = getBiomeArgb(cell);

            for (int dy = -radius; dy <= radius; dy++) {
                int ny = py + dy;
                if (ny < 0 || ny >= texHeight) continue;
                int rowOff = ny * texWidth;
                int dy2 = dy * dy;
                for (int dx = -radius; dx <= radius; dx++) {
                    if (dx * dx + dy2 <= radiusSq) {
                        int nx = (px + dx + texWidth) % texWidth;
                        rawArgb[rowOff + nx] = argb;
                    }
                }
            }
        }

        // Fast primitive 3x3 box-blur pass (0 Color allocations)
        int[] smoothArgb = cachedSmoothArgb;
        for (int y = 0; y < texHeight; y++) {
            int rowOff = y * texWidth;
            for (int x = 0; x < texWidth; x++) {
                int rAcc = 0, gAcc = 0, bAcc = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    int ny = Math.clamp(y + dy, 0, texHeight - 1);
                    int nRow = ny * texWidth;
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = (x + dx + texWidth) % texWidth;
                        int c = rawArgb[nRow + nx];
                        int w = (dx == 0 && dy == 0) ? 2 : 1;
                        rAcc += ((c >> 16) & 0xFF) * w;
                        gAcc += ((c >> 8) & 0xFF) * w;
                        bAcc += (c & 0xFF) * w;
                    }
                }
                smoothArgb[rowOff + x] = 0xFF000000 | ((rAcc / 10) << 16) | ((gAcc / 10) << 8) | (bAcc / 10);
            }
        }

        if (cachedTextureMap == null) {
            cachedTextureMap = new WritableImage(texWidth, texHeight);
            cachedTerrainMaterial = new PhongMaterial();
            cachedTerrainMaterial.setDiffuseMap(cachedTextureMap);
            cachedTerrainMaterial.setSpecularColor(Color.rgb(120, 140, 160));
            cachedTerrainMaterial.setSpecularPower(32.0);
        }
        cachedTextureMap.getPixelWriter().setPixels(
                0, 0, texWidth, texHeight, javafx.scene.image.PixelFormat.getIntArgbInstance(), smoothArgb, 0, texWidth);
        if (oceanSphere.getMaterial() != cachedTerrainMaterial) {
            oceanSphere.setMaterial(cachedTerrainMaterial);
        }
        logger.info("Updated JavaFX 3D Hardware Globe texture map ({}x{}) from {} cells", texWidth, texHeight, cellCount);
    }

    private static int getBiomeArgb(H3Cell cell) {
        if (cell.getElevation() != null && cell.getElevation() < 0) return 0xFF0E3773;
        Biome biome = cell.getBiome();
        if (biome == null) return 0xFF22C55E;
        return switch (biome) {
            case TUNDRA -> 0xFF94A3B8;
            case SNOW, GLACIER -> 0xFFF1F5F9;
            case DESERT -> 0xFFEAB308;
            case SAVANNAH -> 0xFFA3E635;
            case FOREST -> 0xFF166534;
            case JUNGLE -> 0xFF064E3B;
            case MOUNTAINS -> 0xFF64748B;
            case HILLS -> 0xFF86EFAC;
            default -> 0xFF22C55E;
        };
    }

    /**
     * Update dimensions.
     *
     * @param width the width parameter (double)
     * @param height the height parameter (double)
     */
    public void updateDimensions(double width, double height) {
        // UI Thread Dispatch: Synchronize JavaFX scene graph with atomic simulation state
        subScene.setWidth(width);
        subScene.setHeight(height);
    }
}
