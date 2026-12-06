/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.ui.renderers;

import javafx.scene.paint.Color;
import org.ether.society.database.H3Cell;
import org.ether.society.ui.ScientificColorMap;

/**
 * Thematic Layer Renderer for continuous demographic, thermodynamic, hydrologic, and macroeconomic heatmaps.
 * 
 * <p>Extracted from {@code H3MapCanvas} to decouple the core canvas rendering loop and camera
 * projection from thematic domain coloring, ensuring modularity, high maintainability, and clean SRP.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class HeatmapRenderer {

    private static final Color POP_WATER = Color.rgb(12, 24, 50);
    private static final Color POP_EMPTY = Color.rgb(25, 35, 45);
    private static final Color TECH_EMPTY = Color.rgb(30, 30, 30);
    private static final Color GINI_EMPTY = Color.rgb(30, 30, 40);
    private static final Color GDP_OCEAN = Color.rgb(15, 25, 45);
    private static final Color EPIDEMIC_ZERO = Color.rgb(40, 50, 60);
    private static final double INV_LOG1P_500 = 1.0 / Math.log1p(500.0);
    private static final Color[] POP_LUT = new Color[256];
    private static final Color[] TEMP_LUT = new Color[256];
    private static final Color[] PRECIP_LUT = new Color[256];
    private static final Color[] TECH_LUT = new Color[256];
    private static final Color[] GINI_LUT = new Color[256];
    private static final Color[] GDP_LUT = new Color[256];
    private static final Color[] EPIDEMIC_LUT = new Color[256];
    static {
        for (int i = 0; i < 256; i++) {
            double n = i / 255.0;
            if (n < 0.25) { double t = n / 0.25; POP_LUT[i] = Color.rgb(0, (int) (120 + t * 135), 255); TEMP_LUT[i] = Color.rgb((int) (200 + t * 55), (int) (220 + t * 35), 255); }
            else if (n < 0.5) { double t = (n - 0.25) / 0.25; POP_LUT[i] = Color.rgb(0, 255, (int) (255 * (1 - t))); TEMP_LUT[i] = Color.rgb(0, (int) (100 + t * 155), 255); }
            else if (n < 0.75) { double t = (n - 0.5) / 0.25; POP_LUT[i] = Color.rgb((int) (255 * t), 255, 0); TEMP_LUT[i] = Color.rgb((int) (t * 255), 255, (int) ((1 - t) * 255)); }
            else { double t = (n - 0.75) / 0.25; POP_LUT[i] = Color.rgb(255, (int) (255 * (1 - t)), 0); TEMP_LUT[i] = Color.rgb(255, (int) (255 * (1 - t)), 0); }

            if (n < 0.2) { double t = n / 0.2; PRECIP_LUT[i] = Color.rgb((int) (220 - t * 40), (int) (220 - t * 10), (int) (200 - t * 60)); }
            else if (n < 0.5) { double t = (n - 0.2) / 0.3; PRECIP_LUT[i] = Color.rgb((int) (180 - t * 120), (int) (210 - t * 20), (int) (140 + t * 20)); }
            else if (n < 0.8) { double t = (n - 0.5) / 0.3; PRECIP_LUT[i] = Color.rgb((int) (60 - t * 30), (int) (190 - t * 60), (int) (160 + t * 60)); }
            else { double t = (n - 0.8) / 0.2; PRECIP_LUT[i] = Color.rgb((int) (30 - t * 20), (int) (130 - t * 80), (int) (220 - t * 60)); }

            TECH_LUT[i] = Color.rgb(Math.min(255, (int) (80 + n * 100)), Math.min(255, (int) (20 + n * 235)), Math.min(255, (int) (150 + n * 105)));
            GINI_LUT[i] = Color.rgb((int) (n * 255), (int) ((1.0 - n) * 220), 40);
            GDP_LUT[i] = Color.color(n, n * 0.8, 0.2 * (1.0 - n));
            EPIDEMIC_LUT[i] = Color.rgb(255, (int) ((1.0 - n) * 100), (int) ((1.0 - n) * 100));
        }
    }

    private ScientificColorMap scientificColorMap;

    public HeatmapRenderer(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TURBO;
    }

    public void setScientificColorMap(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TURBO;
    }

    public Color getPopulationColor(int population, boolean isWater) {
        if (isWater) return POP_WATER;
        if (population <= 0) return POP_EMPTY;
        double normalized = Math.clamp(Math.log1p(population) * INV_LOG1P_500, 0.0, 1.0);
        if (scientificColorMap != null && scientificColorMap != ScientificColorMap.TERRAIN) {
            return scientificColorMap.getColor(normalized);
        }
        return POP_LUT[(int) (normalized * 255.0 + 0.5)];
    }

    public Color getTemperatureColor(double tempCelsius) {
        double normalized = Math.clamp((tempCelsius + 20.0) / 60.0, 0.0, 1.0);
        if (scientificColorMap != null && scientificColorMap != ScientificColorMap.TERRAIN) {
            return scientificColorMap.getColor(normalized);
        }
        return TEMP_LUT[(int) (normalized * 255.0 + 0.5)];
    }

    public Color getPrecipitationColor(double precipMm) {
        double normalized = Math.clamp(precipMm / 2500.0, 0.0, 1.0);
        if (scientificColorMap != null && scientificColorMap != ScientificColorMap.TERRAIN) {
            return scientificColorMap.getColor(normalized);
        }
        return PRECIP_LUT[(int) (normalized * 255.0 + 0.5)];
    }

    public Color getTechColor(Double techLevel) {
        if (techLevel == null || techLevel <= 0) return TECH_EMPTY;
        double normalized = Math.clamp(techLevel / 10.0, 0.0, 1.0);
        if (scientificColorMap != null && scientificColorMap != ScientificColorMap.TERRAIN) {
            return scientificColorMap.getColor(normalized);
        }
        return TECH_LUT[(int) (normalized * 255.0 + 0.5)];
    }

    public Color getGiniColor(Double gini) {
        if (gini == null || gini <= 0) return GINI_EMPTY;
        double normalized = Math.clamp(gini, 0.0, 1.0);
        if (scientificColorMap != null && scientificColorMap != ScientificColorMap.TERRAIN) {
            return scientificColorMap.getColor(normalized);
        }
        return GINI_LUT[(int) (normalized * 255.0 + 0.5)];
    }

    public Color getGdpWealthColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return GDP_OCEAN;
        int pop = cell.getPopulation() != null ? cell.getPopulation() : 0;
        double tech = org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(cell);
        double gdp = Math.clamp((pop * tech) / 2500.0, 0.0, 1.0);
        return GDP_LUT[(int) (gdp * 255.0 + 0.5)];
    }

    public Color getEpidemicColor(H3Cell cell) {
        int infected = cell.getEpidemicInfected() != null ? cell.getEpidemicInfected() : 0;
        if (infected == 0) return EPIDEMIC_ZERO;
        double norm = Math.clamp(infected / 200.0, 0.0, 1.0);
        return EPIDEMIC_LUT[(int) (norm * 255.0 + 0.5)];
    }
}
