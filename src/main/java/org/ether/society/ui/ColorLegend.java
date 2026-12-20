/*
 * MIT License
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import org.ether.society.database.H3Cell;
import org.ether.society.i18n.I18n;

import java.util.*;

/**
 * Enhanced GIS-grade Multi-Layer Color Legend component.
 * Displays stacked, responsive statistical legend blocks for all active map layers
 * (Min, Max, Mean Î¼, Median M) with distinct indicators (Cyan for Mean, Dashed Amber for Median)
 * and interactive folding/collapse support.
 */
public class ColorLegend extends VBox {

    /** Internal state: canvas width (int). */
    private static final int CANVAS_WIDTH = 220;
    /** Internal state: canvas height (int). */
    private static final int CANVAS_HEIGHT = 38;
    /** Internal state: bar x (double). */
    private static final double BAR_X = 6.0;
    /** Internal state: bar y (double). */
    private static final double BAR_Y = 6.0;
    private static final double BAR_WIDTH = CANVAS_WIDTH - 12.0; // 208.0
    /** Internal state: bar height (double). */
    private static final double BAR_HEIGHT = 10.0;

    private final HBox headerRow;
    private final Label titleLabel;
    private final Button toggleCollapseBtn;
    private final VBox layersContainer;

    private Set<DisplayMode> activeModes = new LinkedHashSet<>(List.of(DisplayMode.BIOME, DisplayMode.POPULATION));
    private DisplayMode primaryMode = DisplayMode.POPULATION;
    private ScientificColorMap scientificColorMap = ScientificColorMap.TURBO;

    /** Internal state: collapsed (boolean). */
    private boolean collapsed = false;

    // Cache per-mode stats to avoid reallocations
    private static class ModeStats {
        double min = 0.0;
        double max = 1.0;
        double mean = 0.0;
        double median = 0.0;
    }
    private final Map<DisplayMode, ModeStats> statsMap = new EnumMap<>(DisplayMode.class);
    private final Map<DisplayMode, Label> statsBadgeLabels = new EnumMap<>(DisplayMode.class);
    private final Map<DisplayMode, Canvas> gradientCanvases = new EnumMap<>(DisplayMode.class);
    private double[] statsScratch = new double[0];
    private long lastStatsUpdateNs = 0L;
    private static final long STATS_THROTTLE_NS = 300_000_000L;

    /**
     * Color legend.
     *
     */
    public ColorLegend() {
        setSpacing(4);
        setPadding(new Insets(6, 8, 6, 8));
        setMaxWidth(CANVAS_WIDTH + 24);
        setStyle("-fx-background-color: rgba(15, 23, 42, 0.88); " +
                "-fx-border-color: rgba(56, 189, 248, 0.45); " +
                "-fx-border-radius: 8; " +
                "-fx-background-radius: 8; " +
                "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.55), 10, 0, 0, 3);");

        // Header with title and collapse toggle
        titleLabel = new Label();
        titleLabel.setFont(Font.font("Segoe UI", FontWeight.BOLD, 10));
        titleLabel.setTextFill(Color.web("#38bdf8"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        toggleCollapseBtn = new Button("âˆ’");
        toggleCollapseBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: #94a3b8; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 0 4; -fx-cursor: hand;");
        toggleCollapseBtn.setOnAction(e -> toggleCollapse());

        headerRow = new HBox(4, titleLabel, spacer, toggleCollapseBtn);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        layersContainer = new VBox(6);

        getChildren().addAll(headerRow, layersContainer);
        updateTitle();
        rebuildLegendCards();
    }

    private void toggleCollapse() {
        collapsed = !collapsed;
        layersContainer.setVisible(!collapsed);
        layersContainer.setManaged(!collapsed);
        toggleCollapseBtn.setText(collapsed ? "+" : "âˆ’");
    }

    /**
     * Set scientific color map.
     *
     * @param cmap the cmap parameter (ScientificColorMap)
     */
    public void setScientificColorMap(ScientificColorMap cmap) {
        if (cmap != null && cmap != this.scientificColorMap) {
            this.scientificColorMap = cmap;
            rebuildLegendCards();
        }
    }

    /**
     * Set display mode.
     *
     * @param mode the mode parameter (DisplayMode)
     */
    public void setDisplayMode(DisplayMode mode) {
        if (mode != null) {
            this.primaryMode = mode;
            this.activeModes = new LinkedHashSet<>(List.of(mode));
            updateTitle();
            rebuildLegendCards();
        }
    }

    /**
     * Get display mode.
     *
     * @return the resulting computation or state reference
     */
    public DisplayMode getDisplayMode() {
        return primaryMode;
    }

    /**
     * Set active display modes.
     *
     * @param modes the modes parameter (Collection&lt;DisplayMode&gt;)
     */
    public void setActiveDisplayModes(Collection<DisplayMode> modes) {
        if (modes != null) {
            this.activeModes = new LinkedHashSet<>(modes);
            if (!this.activeModes.isEmpty()) {
                this.primaryMode = this.activeModes.iterator().next();
            }
            updateTitle();
            rebuildLegendCards();
        }
    }

    /**
     * Update stats.
     *
     * @param min the min parameter (double)
     * @param max the max parameter (double)
     * @param mean the mean parameter (double)
     * @param median the median parameter (double)
     */
    public void updateStats(double min, double max, double mean, double median) {
        // UI Thread Dispatch: Synchronize JavaFX scene graph with atomic simulation state
        ModeStats st = statsMap.computeIfAbsent(primaryMode, k -> new ModeStats());
        st.min = min;
        st.max = max;
        st.mean = mean;
        st.median = median;
        rebuildLegendCards();
    }

    /**
     * Update from canvas.
     *
     * @param mapCanvas the map canvas parameter (H3MapCanvas)
     */
    public void updateFromCanvas(H3MapCanvas mapCanvas) {
        if (mapCanvas == null || !isVisible() || collapsed) return;

        boolean structureChanged = layersContainer.getChildren().isEmpty();
        Set<DisplayMode> canvasActiveModes = mapCanvas.getActiveDisplayModes();
        if (canvasActiveModes != null && !canvasActiveModes.equals(this.activeModes)) {
            this.activeModes = new LinkedHashSet<>(canvasActiveModes);
            this.primaryMode = mapCanvas.getPrimaryDisplayMode();
            updateTitle();
            structureChanged = true;
        }

        ScientificColorMap cmap = mapCanvas.getScientificColorMap();
        if (cmap != null && cmap != scientificColorMap) {
            setScientificColorMap(cmap);
            structureChanged = true;
        }

        long nowNs = System.nanoTime();
        if (!structureChanged && (nowNs - lastStatsUpdateNs) < STATS_THROTTLE_NS) {
            return;
        }
        lastStatsUpdateNs = nowNs;

        List<H3Cell> cells = mapCanvas.getCells();
        if (cells == null || cells.isEmpty()) {
            statsMap.clear();
            rebuildLegendCards();
            return;
        }

        int cellCount = cells.size();
        if (statsScratch.length < cellCount) {
            statsScratch = new double[cellCount];
        }
        for (DisplayMode mode : activeModes) {
            if (mode == DisplayMode.BIOME) continue;

            double min = Double.MAX_VALUE;
            double max = -Double.MAX_VALUE;
            double sum = 0.0;

            for (int i = 0; i < cellCount; i++) {
                double v = mapCanvas.getCellDisplayValue(cells.get(i), mode, i);
                statsScratch[i] = v;
                if (v < min) min = v;
                if (v > max) max = v;
                sum += v;
            }

            if (min == Double.MAX_VALUE) min = 0.0;
            if (max == -Double.MAX_VALUE) max = 1.0;
            double mean = sum / cellCount;

            Arrays.sort(statsScratch, 0, cellCount);
            double median = (cellCount % 2 == 0)
                    ? (statsScratch[cellCount / 2 - 1] + statsScratch[cellCount / 2]) / 2.0
                    : statsScratch[cellCount / 2];

            ModeStats st = statsMap.computeIfAbsent(mode, k -> new ModeStats());
            st.min = min;
            st.max = max;
            st.mean = mean;
            st.median = median;
        }

        if (structureChanged) {
            rebuildLegendCards();
        } else {
            refreshLegendCardStats();
        }
    }

    private void refreshLegendCardStats() {
        for (DisplayMode mode : activeModes) {
            if (mode == DisplayMode.BIOME) continue;
            ModeStats st = statsMap.get(mode);
            if (st == null) continue;
            String unit = getUnitForMode(mode);
            Label badge = statsBadgeLabels.get(mode);
            if (badge != null) {
                badge.setText(String.format("▲ μ: %.1f%s  ▼ M: %.1f%s", st.mean, unit, st.median, unit));
            }
            Canvas gradCanvas = gradientCanvases.get(mode);
            if (gradCanvas != null) {
                drawGradientBar(gradCanvas.getGraphicsContext2D(), st, unit);
            }
        }
    }

    private void updateTitle() {
        // UI Thread Dispatch: Synchronize JavaFX scene graph with atomic simulation state
        int count = activeModes != null ? activeModes.size() : 0;
        String titlePrefix = I18n.getOrDefault("sim.legend.title", "LÉGENDE SIG");
        if (count > 1) {
            titleLabel.setText(String.format("📊 %s (%d %s)", titlePrefix, count, I18n.getOrDefault("sim.legend.layers", "calques")));
        } else if (count == 1) {
            DisplayMode single = activeModes.iterator().next();
            titleLabel.setText("📊 " + titlePrefix + " — " + single.getDisplayName().toUpperCase());
        } else {
            titleLabel.setText("📊 " + titlePrefix);
        }
    }

    private void rebuildLegendCards() {
        layersContainer.getChildren().clear();
        statsBadgeLabels.clear();
        gradientCanvases.clear();

        if (activeModes == null || activeModes.isEmpty()) {
            Label noLayer = new Label(I18n.getOrDefault("sim.layer.none", "Aucun calque"));
            noLayer.setFont(Font.font("Segoe UI", 9));
            noLayer.setTextFill(Color.web("#94a3b8"));
            layersContainer.getChildren().add(noLayer);
            return;
        }

        for (DisplayMode mode : activeModes) {
            VBox card = createCardForMode(mode);
            layersContainer.getChildren().add(card);
        }
    }

    private VBox createCardForMode(DisplayMode mode) {
        VBox card = new VBox(2);
        card.setStyle("-fx-background-color: rgba(30, 41, 59, 0.65); -fx-padding: 4 6; -fx-background-radius: 6; -fx-border-color: rgba(56, 189, 248, 0.20); -fx-border-radius: 6;");

        // Card header with mode name and stats summary
        Label modeTitle = new Label(mode.getDisplayName());
        modeTitle.setFont(Font.font("Segoe UI", FontWeight.BOLD, 9));
        modeTitle.setTextFill(Color.web("#e2e8f0"));

        if (mode == DisplayMode.BIOME) {
            Canvas biomeCanvas = new Canvas(CANVAS_WIDTH, 20);
            drawBiomeLegend(biomeCanvas.getGraphicsContext2D());
            card.getChildren().addAll(modeTitle, biomeCanvas);
            return card;
        }

        ModeStats st = statsMap.getOrDefault(mode, new ModeStats());
        String unit = getUnitForMode(mode);

        Label statsBadge = new Label(String.format("▲ μ: %.1f%s  ▼ M: %.1f%s", st.mean, unit, st.median, unit));
        statsBadge.setFont(Font.font("Segoe UI", 8.5));
        statsBadge.setTextFill(Color.web("#38bdf8"));
        statsBadgeLabels.put(mode, statsBadge);

        HBox cardTopRow = new HBox(4, modeTitle);
        cardTopRow.setAlignment(Pos.CENTER_LEFT);

        Canvas gradCanvas = new Canvas(CANVAS_WIDTH, CANVAS_HEIGHT);
        drawGradientBar(gradCanvas.getGraphicsContext2D(), st, unit);
        gradientCanvases.put(mode, gradCanvas);

        card.getChildren().addAll(cardTopRow, statsBadge, gradCanvas);
        return card;
    }

    private String getUnitForMode(DisplayMode mode) {
        if (mode == null) return "";
        return switch (mode) {
            case POPULATION -> " " + I18n.getOrDefault("unit.inhabitants", "hab");
            case TEMPERATURE -> "°C";
            case PRECIPITATION -> " mm/yr";
            case INEQUALITY -> "";
            case TECHNOLOGY -> " lvl";
            case WATER -> " m³";
            case FOOD, ENERGY_CAPACITY -> " GJ";
            case WOOD, MINERAL_RESOURCES, BIODIVERSITY -> " t";
            case MINING_EXPLOITATION -> " kg";
            case HABITAT_INFRASTRUCTURE -> " %";
            default -> "";
        };
    }

    private static final Color BAR_STROKE = Color.rgb(255, 255, 255, 0.35);
    private static final Color CYAN_MEAN = Color.web("#38bdf8");
    private static final double[] MEAN_TRI_Y = {BAR_Y - 4, BAR_Y - 4, BAR_Y};
    private final double[] meanTriX = new double[3];
    private ScientificColorMap cachedGradMap;
    private LinearGradient cachedGrad;

    private void drawGradientBar(GraphicsContext gc, ModeStats st, String unit) {
        gc.clearRect(0, 0, CANVAS_WIDTH, CANVAS_HEIGHT);

        if (cachedGrad == null || cachedGradMap != scientificColorMap) {
            List<Stop> stops = new ArrayList<>(9);
            int stopCount = 8;
            for (int s = 0; s <= stopCount; s++) {
                double t = (double) s / stopCount;
                Color sc = (scientificColorMap != null) ? scientificColorMap.getColor(t) : Color.color(t, 1.0 - t, 0.5);
                stops.add(new Stop(t, sc));
            }
            cachedGrad = new LinearGradient(BAR_X, BAR_Y, BAR_X + BAR_WIDTH, BAR_Y, false, CycleMethod.NO_CYCLE, stops);
            cachedGradMap = scientificColorMap;
        }

        gc.setFill(cachedGrad);
        gc.fillRoundRect(BAR_X, BAR_Y, BAR_WIDTH, BAR_HEIGHT, 3, 3);
        gc.setStroke(BAR_STROKE);
        gc.setLineWidth(0.8);
        gc.strokeRoundRect(BAR_X, BAR_Y, BAR_WIDTH, BAR_HEIGHT, 3, 3);

        double range = Math.max(1e-6, st.max - st.min);

        double meanNorm = Math.max(0.0, Math.min(1.0, (st.mean - st.min) / range));
        double meanX = BAR_X + meanNorm * BAR_WIDTH;

        gc.setFill(CYAN_MEAN);
        meanTriX[0] = meanX - 2.5; meanTriX[1] = meanX + 2.5; meanTriX[2] = meanX;
        gc.fillPolygon(meanTriX, MEAN_TRI_Y, 3);

        gc.setStroke(CYAN_MEAN);
        gc.setLineWidth(1.2);
        gc.strokeLine(meanX, BAR_Y, meanX, BAR_Y + BAR_HEIGHT);

        // 3. Median Indicator (Dashed Amber a–¼ pointing up + Dashed Vertical Line)
        double medNorm = Math.max(0.0, Math.min(1.0, (st.median - st.min) / range));
        double medX = BAR_X + medNorm * BAR_WIDTH;

        gc.setFill(AMBER_MEDIAN);
        double[] triX = medianTriX;
        triX[0] = medX - 2.5; triX[1] = medX + 2.5; triX[2] = medX;
        gc.fillPolygon(triX, MEDIAN_TRI_Y, 3);

        gc.setStroke(AMBER_MEDIAN);
        gc.setLineWidth(1.2);
        gc.setLineDashes(2.0, 2.0);
        gc.strokeLine(medX, BAR_Y, medX, BAR_Y + BAR_HEIGHT);
        gc.setLineDashes(null);

        // 4. Text Labels below bar (Min, Max)
        gc.setFont(FONT_LABEL_BOLD);

        // Min (Left)
        gc.setFill(MIN_LABEL_COLOR);
        String minStr = String.format("Min: %.1f%s", st.min, unit);
        gc.fillText(minStr, BAR_X, BAR_Y + BAR_HEIGHT + 13);

        // Max (Right)
        gc.setFill(MAX_LABEL_COLOR);
        String maxStr = String.format("Max: %.1f%s", st.max, unit);
        double maxW = maxStr.length() * 5.0;
        gc.fillText(maxStr, BAR_X + BAR_WIDTH - maxW, BAR_Y + BAR_HEIGHT + 13);
    }

    private static final Color AMBER_MEDIAN = Color.web("#f59e0b");
    private static final Color MIN_LABEL_COLOR = Color.web("#94a3b8");
    private static final Color MAX_LABEL_COLOR = Color.web("#f87171");
    private static final Color BIOME_STROKE = Color.rgb(255, 255, 255, 0.4);
    private static final Color BIOME_TEXT = Color.rgb(226, 232, 240);
    private static final Color[] BIOME_LEGEND_COLORS = {
            Color.rgb(25, 50, 150), Color.rgb(124, 252, 0), Color.rgb(34, 139, 34),
            Color.rgb(237, 201, 175), Color.rgb(255, 250, 250)
    };
    private static final Font FONT_LABEL_BOLD = Font.font("Segoe UI", FontWeight.BOLD, 8.5);
    private static final Font FONT_BIOME = Font.font("Segoe UI", 8.5);
    private static final double[] MEDIAN_TRI_Y = {BAR_Y + BAR_HEIGHT + 4, BAR_Y + BAR_HEIGHT + 4, BAR_Y + BAR_HEIGHT};
    private final double[] medianTriX = new double[3];

    private void drawBiomeLegend(GraphicsContext gc) {
        String[] biomeNames = {
            I18n.getBiomeDisplayName(org.ether.society.model.Biome.OCEAN),
            I18n.getBiomeDisplayName(org.ether.society.model.Biome.PLAINS),
            I18n.getBiomeDisplayName(org.ether.society.model.Biome.FOREST),
            I18n.getBiomeDisplayName(org.ether.society.model.Biome.DESERT),
            I18n.getBiomeDisplayName(org.ether.society.model.Biome.SNOW)
        };

        double x = BAR_X;
        double y = 4.0;
        gc.setFont(FONT_BIOME);
        gc.setStroke(BIOME_STROKE);

        for (int i = 0; i < biomeNames.length; i++) {
            gc.setFill(BIOME_LEGEND_COLORS[i]);
            gc.fillRect(x, y, 8, 8);
            gc.strokeRect(x, y, 8, 8);

            gc.setFill(BIOME_TEXT);
            String name = biomeNames[i];
            if (name.length() > 5) name = name.substring(0, 4) + ".";
            gc.fillText(name, x + 10, y + 8);

            x += 41;
        }
    }
}

