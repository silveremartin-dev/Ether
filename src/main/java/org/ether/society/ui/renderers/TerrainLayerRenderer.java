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
import org.ether.society.model.HabitatType;
import org.ether.society.ui.ScientificColorMap;

/**
 * Thematic Layer Renderer for planetary terrain, biomes, bathymetry, albedo, and cryosphere.
 * 
 * <p>Extracted from {@code H3MapCanvas} to decouple the core canvas rendering loop and camera
 * projection from thematic domain coloring, ensuring modularity, high maintainability, and clean SRP.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class TerrainLayerRenderer {

    private static final Color[] BIOME_COLORS = new Color[Biome.VALUES.length];
    static {
        BIOME_COLORS[Biome.OCEAN.ordinal()] = Color.rgb(25, 50, 150);
        BIOME_COLORS[Biome.DEEP_OCEAN.ordinal()] = Color.rgb(15, 30, 100);
        BIOME_COLORS[Biome.BEACH.ordinal()] = Color.rgb(238, 214, 175);
        BIOME_COLORS[Biome.DESERT.ordinal()] = Color.rgb(237, 201, 175);
        BIOME_COLORS[Biome.PLAINS.ordinal()] = Color.rgb(124, 252, 0);
        BIOME_COLORS[Biome.SAVANNAH.ordinal()] = Color.rgb(180, 200, 70);
        BIOME_COLORS[Biome.FOREST.ordinal()] = Color.rgb(34, 139, 34);
        BIOME_COLORS[Biome.JUNGLE.ordinal()] = Color.rgb(0, 100, 0);
        BIOME_COLORS[Biome.MOUNTAINS.ordinal()] = Color.rgb(139, 137, 137);
        BIOME_COLORS[Biome.HILLS.ordinal()] = Color.rgb(160, 160, 120);
        BIOME_COLORS[Biome.TUNDRA.ordinal()] = Color.rgb(221, 221, 187);
        BIOME_COLORS[Biome.SNOW.ordinal()] = Color.rgb(255, 250, 250);
        BIOME_COLORS[Biome.GLACIER.ordinal()] = Color.rgb(220, 240, 255);
        BIOME_COLORS[Biome.LAKE.ordinal()] = Color.rgb(25, 50, 150);
    }

    private ScientificColorMap scientificColorMap;

    /**
     * Constructs a TerrainLayerRenderer with optional scientific colormap shader.
     *
     * @param colorMap scientific colormap (e.g. TURBO, TERRAIN, VIRIDIS)
     */
    public TerrainLayerRenderer(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TERRAIN;
    }

    /**
     * Updates the active scientific colormap for terrain and biome shaders.
     *
     * @param colorMap scientific colormap
     */
    public void setScientificColorMap(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TERRAIN;
    }

    /**
     * Computes the display color for a biome classification.
     *
     * @param biome terrestrial or marine biome
     * @return JavaFX Color
     */
    public Color getBiomeColor(Biome biome) {
        if (biome == null) return Color.GRAY;

        if (scientificColorMap != null && scientificColorMap != ScientificColorMap.TURBO && scientificColorMap != ScientificColorMap.TERRAIN) {
            double norm = (double) biome.ordinal() / Math.max(1.0, Biome.VALUES.length - 1);
            return scientificColorMap.getColor(norm);
        }

        Color cached = BIOME_COLORS[biome.ordinal()];
        return cached != null ? cached : Color.GRAY;
    }

    private static final Color ALBEDO_NULL = Color.rgb(40, 40, 40);
    private static final Color OCEAN_PH_NULL = Color.rgb(20, 30, 60);
    private static final Color OCEAN_PH_LAND = Color.rgb(40, 45, 55);
    private static final Color PERMAFROST_NULL = Color.rgb(30, 40, 50);
    private static final Color PERMAFROST_NON_BOREAL = Color.rgb(50, 60, 70);
    private static final Color PERMAFROST_STABLE = Color.rgb(180, 220, 255);
    private static final Color PERMAFROST_THAW = Color.rgb(240, 180, 60);
    private static final Color PERMAFROST_COLLAPSE = Color.rgb(220, 50, 50);
    private static final Color HABITAT_NONE = Color.rgb(30, 35, 45);
    private static final Color HABITAT_NOMINAL = Color.rgb(16, 185, 129);
    private static final Color HABITAT_DEGRADED = Color.rgb(245, 158, 11);
    private static final Color HABITAT_CRITICAL = Color.rgb(239, 68, 68);
    private static final Color[] ALBEDO_LUT = new Color[256];
    private static final Color[] OCEAN_PH_LUT = new Color[256];
    static {
        for (int i = 0; i < 256; i++) {
            double t = i / 255.0;
            ALBEDO_LUT[i] = Color.gray(Math.clamp(t, 0.05, 0.95));
            OCEAN_PH_LUT[i] = Color.rgb(
                    Math.clamp((int) (30 + t * 200), 0, 255),
                    Math.clamp((int) (140 - t * 60), 0, 255),
                    Math.clamp((int) (220 - t * 150), 0, 255));
        }
    }

    public Color getAlbedoColor(H3Cell cell) {
        if (cell == null) return ALBEDO_NULL;
        double albedo = Math.clamp(cell.getDynamicAlbedo() != null ? cell.getDynamicAlbedo() : 0.30, 0.05, 0.95);
        return ALBEDO_LUT[(int) (albedo * 255.0 + 0.5)];
    }

    public Color getOceanPhColor(H3Cell cell) {
        if (cell == null) return OCEAN_PH_NULL;
        if (cell.getBiome() != Biome.OCEAN && cell.getBiome() != Biome.DEEP_OCEAN && cell.getBiome() != Biome.BEACH) {
            return OCEAN_PH_LAND;
        }
        double temp = cell.getTemperature() != null ? cell.getTemperature() : 15.0;
        double ph = org.ether.society.engines.tier1.OceanAcidificationEngine.calculateHenrySolubility(temp);
        double norm = Math.clamp((ph - 0.03) / 0.05, 0.0, 1.0);
        return OCEAN_PH_LUT[(int) (norm * 255.0 + 0.5)];
    }

    public Color getPermafrostColor(H3Cell cell) {
        if (cell == null) return PERMAFROST_NULL;
        double lat = Math.abs(cell.getLatitude() != null ? cell.getLatitude() : 0.0);
        if (lat < 50.0) return PERMAFROST_NON_BOREAL;
        double temp = cell.getTemperature() != null ? cell.getTemperature() : -5.0;
        if (temp < -2.0) return PERMAFROST_STABLE;
        if (temp < 3.0) return PERMAFROST_THAW;
        return PERMAFROST_COLLAPSE;
    }

    public Color getHabitatInfrastructureColor(H3Cell cell) {
        if (cell == null || cell.getHabitatType() == null || cell.getHabitatType() == HabitatType.NONE) return HABITAT_NONE;
        double integrity = cell.getHabitatIntegrity() != null ? cell.getHabitatIntegrity() : 1.0;
        if (integrity >= 0.80) return HABITAT_NOMINAL;
        if (integrity >= 0.40) return HABITAT_DEGRADED;
        return HABITAT_CRITICAL;
    }
}
