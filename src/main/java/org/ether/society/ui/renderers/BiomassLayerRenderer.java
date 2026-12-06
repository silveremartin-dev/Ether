/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.ui.renderers;

import javafx.scene.paint.Color;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.ether.society.ui.ScientificColorMap;

/**
 * Thematic Layer Renderer for biological, agricultural, forestry, and ecological exergy tensors.
 * 
 * <p>Extracted from {@code H3MapCanvas} to decouple the core canvas rendering loop and camera
 * projection from thematic domain coloring, ensuring modularity, high maintainability, and clean SRP.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class BiomassLayerRenderer {

    private static final Color FOOD_LOW = Color.rgb(60, 40, 20);
    private static final Color OCEAN_SOIL = Color.rgb(15, 30, 60);
    private static final Color OCEAN_BIO = Color.rgb(20, 45, 80);
    private static final Color[] FOOD_LUT = new Color[256];
    private static final Color[] WATER_LUT = new Color[256];
    private static final Color[] WOOD_LUT = new Color[256];
    private static final Color[] SOIL_LUT = new Color[256];
    private static final Color[] BIO_LUT = new Color[256];
    static {
        for (int i = 0; i < 256; i++) {
            double t = i / 255.0;
            FOOD_LUT[i] = Color.color(0.2 + (1.0 - t) * 0.4, 0.2 + t * 0.7, 0.1);
            WATER_LUT[i] = Color.color(0.1, 0.2 + t * 0.5, 0.4 + t * 0.6);
            WOOD_LUT[i] = Color.color(0.3 + (1.0 - t) * 0.3, 0.15 + t * 0.6, 0.05);
            SOIL_LUT[i] = Color.color(0.4 * (1.0 - t), 0.2 + t * 0.7, 0.1);
            BIO_LUT[i] = Color.color(0.1, 0.3 + t * 0.6, 0.2 + t * 0.3);
        }
    }

    private ScientificColorMap scientificColorMap;

    public BiomassLayerRenderer(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TERRAIN;
    }

    public void setScientificColorMap(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TERRAIN;
    }

    public Color getFoodColor(double food) {
        if (food < 10 && scientificColorMap == ScientificColorMap.TERRAIN) return FOOD_LOW;
        double normalized = Math.clamp(food / 800.0, 0.0, 1.0);
        if (scientificColorMap != null && scientificColorMap != ScientificColorMap.TERRAIN) {
            return scientificColorMap.getColor(normalized);
        }
        return FOOD_LUT[(int) (normalized * 255.0 + 0.5)];
    }

    public Color getWaterColor(Double water) {
        double normalized = Math.clamp((water != null ? water : 0.0) / 1000.0, 0.0, 1.0);
        return WATER_LUT[(int) (normalized * 255.0 + 0.5)];
    }

    public Color getWoodColor(Double wood) {
        double normalized = Math.clamp((wood != null ? wood : 0.0) / 800.0, 0.0, 1.0);
        return WOOD_LUT[(int) (normalized * 255.0 + 0.5)];
    }

    public Color getSoilQualityColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return OCEAN_SOIL;
        double wood = cell.getWoodResource() != null ? cell.getWoodResource() : 100.0;
        double food = cell.getFoodResource() != null ? cell.getFoodResource() : 100.0;
        double npk = Math.clamp((wood + food) / 1200.0, 0.0, 1.0);
        return SOIL_LUT[(int) (npk * 255.0 + 0.5)];
    }

    public Color getBiodiversityColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return OCEAN_BIO;
        int pop = cell.getPopulation() != null ? cell.getPopulation() : 0;
        double wood = cell.getWoodResource() != null ? cell.getWoodResource() : 100.0;
        double pristine = Math.clamp((wood / 800.0) - (pop / 1000.0), 0.0, 1.0);
        return BIO_LUT[(int) (pristine * 255.0 + 0.5)];
    }
}
