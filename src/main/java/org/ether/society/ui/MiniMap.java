/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.ui;

import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;

import java.util.List;

/**
 * Mini-map component showing overview of entire simulation area.
 * Displays current viewport and allows click-to-navigate.
 */
public class MiniMap extends Canvas {

    /** Internal state: cells (List&lt;H3Cell&gt;). */
    private List<H3Cell> cells;
    private H3MapCanvas mainCanvas;

    // Map bounds (computed from cells)
    /** Internal state: min lat (double). */
    private double minLat, maxLat, minLng, maxLng;

    // Viewport state
    /** Internal state: viewport center lat (double). */
    private double viewportCenterLat, viewportCenterLng;
    /** Internal state: viewport zoom (double). */
    private double viewportZoom = 1.0;
    private javafx.scene.image.WritableImage cachedOverviewImage;

    /** Internal state: width (double). */
    private static final double WIDTH = 200;
    /** Internal state: height (double). */
    private static final double HEIGHT = 150;

    /**
     * Mini map.
     *
     */
    public MiniMap() {
        super(WIDTH, HEIGHT);

        // Styling
        setStyle("-fx-background-color: rgba(40, 40, 40, 0.9);" +
                "-fx-border-color: rgba(255, 255, 255, 0.3);" +
                "-fx-border-width: 2;");

        // Mouse interaction
        setOnMouseClicked(this::handleClick);
        setOnMouseEntered(e -> setCursor(javafx.scene.Cursor.HAND));
        setOnMouseExited(e -> setCursor(javafx.scene.Cursor.DEFAULT));
    }

    /**
     * Set the cells to display and compute bounds.
     */
    public void setCells(List<H3Cell> cells) {
        this.cells = cells;
        computeBounds();
        rebuildOverviewCache();
        renderOverview();
    }

    /**
     * Set reference to main canvas for synchronization.
     */
    public void setMainCanvas(H3MapCanvas mainCanvas) {
        this.mainCanvas = mainCanvas;
    }

    /**
     * Update viewport indicator when main canvas changes.
     */
    public void updateViewport(double zoom, double centerLat, double centerLng) {
        // UI Thread Dispatch: Synchronize JavaFX scene graph with atomic simulation state
        this.viewportZoom = zoom;
        this.viewportCenterLat = centerLat;
        this.viewportCenterLng = centerLng;
        renderOverview(); // Re-render with updated viewport
    }

    /**
     * Compute lat/lng bounds from all cells.
     */
    private void computeBounds() {
        // UI Thread Dispatch: Synchronize JavaFX scene graph with atomic simulation state
        if (cells == null || cells.isEmpty()) {
            minLat = maxLat = minLng = maxLng = 0;
            return;
        }

        minLat = cells.stream().mapToDouble(H3Cell::getLatitude).min().orElse(0);
        maxLat = cells.stream().mapToDouble(H3Cell::getLatitude).max().orElse(0);
        minLng = cells.stream().mapToDouble(H3Cell::getLongitude).min().orElse(0);
        maxLng = cells.stream().mapToDouble(H3Cell::getLongitude).max().orElse(0);
    }

    /**
     * Render the overview map with all cells and viewport indicator.
     */
    private void renderOverview() {
        if (cells == null || cells.isEmpty()) return;
        GraphicsContext gc = getGraphicsContext2D();
        if (cachedOverviewImage != null) {
            gc.drawImage(cachedOverviewImage, 0, 0);
        } else {
            gc.setFill(Color.rgb(30, 30, 30, 0.9));
            gc.fillRect(0, 0, WIDTH, HEIGHT);
        }
        drawViewportIndicator(gc);
    }

    private void rebuildOverviewCache() {
        int w = (int) WIDTH, h = (int) HEIGHT;
        javafx.scene.image.WritableImage img = new javafx.scene.image.WritableImage(w, h);
        javafx.scene.image.PixelWriter pw = img.getPixelWriter();
        int bg = (230 << 24) | (30 << 16) | (30 << 8) | 30;
        int[] pixels = new int[w * h];
        java.util.Arrays.fill(pixels, bg);
        double latRange = maxLat - minLat, lngRange = maxLng - minLng;
        if (cells != null && latRange > 0 && lngRange > 0) {
            for (H3Cell cell : cells) {
                if (cell == null || cell.getLatitude() == null || cell.getLongitude() == null) continue;
                int px = Math.clamp((int) Math.round(((cell.getLongitude() - minLng) / lngRange) * (w - 10) + 5), 0, w - 1);
                int py = Math.clamp((int) Math.round(h - ((cell.getLatitude() - minLat) / latRange) * (h - 10) - 5), 0, h - 1);
                Color c = getBiomeColor(cell.getBiome());
                pixels[py * w + px] = (255 << 24) | ((int) (c.getRed() * 255) << 16) | ((int) (c.getGreen() * 255) << 8) | (int) (c.getBlue() * 255);
            }
        }
        pw.setPixels(0, 0, w, h, javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, w);
        this.cachedOverviewImage = img;
    }

    /**
     * Draw viewport indicator rectangle.
     */
    private void drawViewportIndicator(GraphicsContext gc) {
        if (mainCanvas == null)
            return;

        // Calculate viewport bounds based on zoom and center
        // This is an approximation - actual viewport depends on canvas size
        double safeZoom = Math.max(0.1, viewportZoom);
        double viewportWidth = (maxLng - minLng) / safeZoom;
        double viewportHeight = (maxLat - minLat) / safeZoom;

        double viewMinLng = viewportCenterLng - viewportWidth / 2;
        double viewMaxLng = viewportCenterLng + viewportWidth / 2;
        double viewMinLat = viewportCenterLat - viewportHeight / 2;
        double viewMaxLat = viewportCenterLat + viewportHeight / 2;

        // Map to canvas coordinates
        double latRange = maxLat - minLat;
        double lngRange = maxLng - minLng;

        double x1 = ((viewMinLng - minLng) / lngRange) * (WIDTH - 10) + 5;
        double x2 = ((viewMaxLng - minLng) / lngRange) * (WIDTH - 10) + 5;
        double y1 = HEIGHT - ((viewMaxLat - minLat) / latRange) * (HEIGHT - 10) - 5;
        double y2 = HEIGHT - ((viewMinLat - minLat) / latRange) * (HEIGHT - 10) - 5;

        // Draw rectangle
        gc.setStroke(Color.rgb(255, 255, 0, 0.8)); // Yellow
        gc.setLineWidth(2);
        gc.strokeRect(x1, y1, x2 - x1, y2 - y1);
    }

    /**
     * Handle click to navigate.
     */
    private void handleClick(MouseEvent event) {
        if (mainCanvas == null)
            return;

        double x = event.getX();
        double y = event.getY();

        // Convert canvas coordinates to lat/lng
        double lngRange = maxLng - minLng;
        double latRange = maxLat - minLat;

        double lng = minLng + ((x - 5) / (WIDTH - 10)) * lngRange;
        double lat = minLat + ((HEIGHT - y - 5) / (HEIGHT - 10)) * latRange;

        // Update main canvas center
        mainCanvas.setCenterView(lat, lng);
    }

    /**
     * Get simplified biome color.
     */
    private static final java.util.EnumMap<Biome, Color> BIOME_COLORS = new java.util.EnumMap<>(Biome.class);
    static {
        BIOME_COLORS.put(Biome.OCEAN, Color.rgb(41, 128, 185));
        BIOME_COLORS.put(Biome.DEEP_OCEAN, Color.rgb(21, 67, 96));
        BIOME_COLORS.put(Biome.BEACH, Color.rgb(241, 196, 15));
        BIOME_COLORS.put(Biome.DESERT, Color.rgb(230, 126, 34));
        BIOME_COLORS.put(Biome.PLAINS, Color.rgb(39, 174, 96));
        BIOME_COLORS.put(Biome.SAVANNAH, Color.rgb(180, 200, 70));
        BIOME_COLORS.put(Biome.FOREST, Color.rgb(22, 160, 133));
        BIOME_COLORS.put(Biome.JUNGLE, Color.rgb(0, 128, 0));
        BIOME_COLORS.put(Biome.MOUNTAINS, Color.rgb(149, 165, 166));
        BIOME_COLORS.put(Biome.HILLS, Color.rgb(127, 140, 141));
        BIOME_COLORS.put(Biome.TUNDRA, Color.rgb(189, 195, 199));
        BIOME_COLORS.put(Biome.SNOW, Color.rgb(236, 240, 241));
        BIOME_COLORS.put(Biome.GLACIER, Color.rgb(220, 240, 255));
        BIOME_COLORS.put(Biome.LAKE, Color.rgb(41, 128, 185));
    }

    private Color getBiomeColor(Biome biome) {
        return biome != null ? BIOME_COLORS.getOrDefault(biome, Color.GRAY) : Color.GRAY;
    }
}

