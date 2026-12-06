/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.ui.renderers;

import javafx.scene.paint.Color;
import org.ether.society.model.PhysicalConstants;
import org.ether.society.ui.ScientificColorMap;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;

/**
 * <h1>ThematicShaderRenderer</h1>
 * <p>
 * Domain-specific thematic shaders and raster color calculations for H3 cells across
 * socioeconomic, ecological, epidemiological, and geophysical indicator layers.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class ThematicShaderRenderer {

    private final TerrainLayerRenderer terrainLayerRenderer;
    private final BiomassLayerRenderer biomassLayerRenderer;
    private final PolityBordersRenderer polityBordersRenderer;
    private final HeatmapRenderer heatmapRenderer;
    private ScientificColorMap scientificColorMap;

    public ThematicShaderRenderer(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TERRAIN;
        this.terrainLayerRenderer = new TerrainLayerRenderer(this.scientificColorMap);
        this.biomassLayerRenderer = new BiomassLayerRenderer(this.scientificColorMap);
        this.polityBordersRenderer = new PolityBordersRenderer();
        this.heatmapRenderer = new HeatmapRenderer(this.scientificColorMap);
    }

    public void setScientificColorMap(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TERRAIN;
        this.terrainLayerRenderer.setScientificColorMap(this.scientificColorMap);
        this.biomassLayerRenderer.setScientificColorMap(this.scientificColorMap);
        this.heatmapRenderer.setScientificColorMap(this.scientificColorMap);
    }

    public Color getHabitatInfrastructureColor(H3Cell cell) {
        return terrainLayerRenderer.getHabitatInfrastructureColor(cell);
    }

    public Color getOceanPhColor(H3Cell cell) {
        return terrainLayerRenderer.getOceanPhColor(cell);
    }

    public Color getPermafrostColor(H3Cell cell) {
        return terrainLayerRenderer.getPermafrostColor(cell);
    }

    private static final Color MALTHUS_OCEAN = Color.rgb(20, 40, 90), MALTHUS_EMPTY = Color.rgb(30, 45, 60);
    private static final Color MALTHUS_GREEN = Color.rgb(16, 185, 129), MALTHUS_YELLOW = Color.rgb(234, 179, 8);
    private static final Color MALTHUS_ORANGE = Color.rgb(249, 115, 22), MALTHUS_RED = Color.rgb(239, 68, 68);
    private static final Color MINERAL_OCEAN = Color.rgb(15, 30, 70), MINERAL_SLATE = Color.rgb(45, 55, 72);
    private static final Color OCEAN_SLATE = Color.rgb(15, 25, 45), MINING_LOW = Color.rgb(35, 45, 60);
    private static final Color AGE_EMPTY = Color.rgb(30, 30, 40), ENERGY_OCEAN = Color.rgb(15, 25, 55);
    private static final Color POLLUTION_OCEAN = Color.rgb(10, 20, 40), HEALTH_EMPTY = Color.rgb(30, 40, 50);
    private static final Color EDU_OCEAN = Color.rgb(15, 20, 40), HAPPY_OCEAN = Color.rgb(20, 30, 50);
    private static final Color MIG_EMPTY = Color.rgb(30, 30, 30), MIG_HIGH = Color.rgb(200, 50, 50);
    private static final Color MIG_MED = Color.rgb(200, 200, 50), MIG_LOW = Color.rgb(100, 150, 100), MIG_BLUE = Color.rgb(50, 100, 200);
    private static final Color[] PRECIOUS_LUT = new Color[256], MINERAL_LUT = new Color[256], MINING_LUT = new Color[256];
    private static final Color[] AGE_LUT = new Color[256], FRICTION_LUT = new Color[256], ENERGY_LUT = new Color[256];
    private static final Color[] POLLUTION_LUT = new Color[256], HEALTH_LUT = new Color[256], EDU_LUT = new Color[256];
    private static final Color[] HAPPY_LUT = new Color[256], MEMORY_LUT = new Color[256], PRICE_LUT = new Color[256];
    private static final Color[] CAPACITY_LUT = new Color[256], FLUX_HIGH_LUT = new Color[256], FLUX_LOW_LUT = new Color[256];
    static {
        for (int i = 0; i < 256; i++) {
            double t = i / 255.0;
            PRECIOUS_LUT[i] = Color.rgb((int) (220 + t * 35), (int) (180 + t * 70), (int) (20 + t * 80));
            MINERAL_LUT[i] = Color.rgb(Math.clamp((int) (60 + t * 180), 0, 255), Math.clamp((int) (120 + t * 110), 0, 255), Math.clamp((int) (160 - t * 100), 0, 255));
            MINING_LUT[i] = Color.rgb(Math.clamp((int) (120 + t * 135), 0, 255), Math.clamp((int) (70 + t * 120), 0, 255), Math.clamp((int) (20 + t * 40), 0, 255));
            AGE_LUT[i] = Color.color(t, 0.4, 1.0 - t);
            FRICTION_LUT[i] = Color.color(t, 1.0 - t, 0.1);
            ENERGY_LUT[i] = Color.color(0.1 + t * 0.9, 0.4 + t * 0.5, 0.2);
            POLLUTION_LUT[i] = Color.color(t, 0.2, 0.8 * (1.0 - t));
            HEALTH_LUT[i] = Color.color(1.0 - t, t * 0.8 + 0.2, 0.4);
            EDU_LUT[i] = Color.color(0.2 + t * 0.6, 0.3, 0.5 + t * 0.5);
            HAPPY_LUT[i] = Color.color(1.0 - t, t, 0.2);
            MEMORY_LUT[i] = Color.color(0.1, 0.5 + t * 0.5, 0.8 + t * 0.2);
            PRICE_LUT[i] = Color.color(t, 1.0 - t, 0.0);
            if (t < 0.2) CAPACITY_LUT[i] = Color.rgb(80, 40, 40);
            else if (t < 0.5) { double u = (t - 0.2) / 0.3; CAPACITY_LUT[i] = Color.rgb(80 + (int) (u * 100), 40 + (int) (u * 80), 40); }
            else { double u = (t - 0.5) / 0.5; CAPACITY_LUT[i] = Color.rgb((int) (180 - u * 130), (int) (120 + u * 100), (int) (40 + u * 40)); }
            FLUX_HIGH_LUT[i] = Color.rgb(0, (int) ((1.0 - t) * 255), (int) (t * 255));
            FLUX_LOW_LUT[i] = Color.rgb((int) ((1.0 - t) * 255), (int) (t * 255), 0);
        }
    }

    public Color getMalthusianPressureColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return MALTHUS_OCEAN;
        int pop = cell.getPopulation() != null ? cell.getPopulation() : 0;
        if (pop == 0) return MALTHUS_EMPTY;

        double capK = computeCarryingCapacity(cell);
        double ratio = capK > 0 ? (double) pop / capK : 2.0;

        if (ratio < 0.5) return MALTHUS_GREEN;
        if (ratio < 1.0) return MALTHUS_YELLOW;
        if (ratio < 1.5) return MALTHUS_ORANGE;
        return MALTHUS_RED;
    }

    public double computeCarryingCapacity(H3Cell c) {
        if (c == null || c.getElevation() == null || c.getElevation() <= 0) return 0.0;
        double baseCap = 250.0;
        Biome b = c.getBiome();
        if (b == Biome.DESERT || b == Biome.TUNDRA || b == Biome.SNOW) baseCap *= 0.1;
        else if (b == Biome.PLAINS || b == Biome.FOREST) baseCap *= 1.5;
        else if (b == Biome.JUNGLE) baseCap *= 0.8;

        if (c.getWaterResource() != null && c.getWaterResource() > 0.1) {
            baseCap *= (1.0 + 3.0 * (c.getWaterResource() / 1000.0));
        }
        if (c.getFreshwaterAquifer() != null && c.getFreshwaterAquifer() > 0.1) {
            baseCap *= (1.0 + 1.5 * (c.getFreshwaterAquifer() / 1000.0));
        }
        double tech = org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(c);
        baseCap *= Math.max(0.5, tech * 0.8);
        return Math.max(10.0, baseCap);
    }

    public Color getMineralResourcesColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return MINERAL_OCEAN;
        double metal = cell.getResourceMetal() != null ? cell.getResourceMetal() : 0.0;
        double precious = cell.getResourcePreciousMetal() != null ? cell.getResourcePreciousMetal() : 0.0;
        double clay = cell.getResourceClay() != null ? cell.getResourceClay() : 0.0;
        double totalMinerals = metal + precious * 3.0 + clay * 0.5;
        if (totalMinerals <= 10.0) return MINERAL_SLATE;
        int idx = (int) (Math.clamp(totalMinerals / 600.0, 0.0, 1.0) * 255.0 + 0.5);
        return precious > 50.0 ? PRECIOUS_LUT[idx] : MINERAL_LUT[idx];
    }

    public Color getMiningExploitationColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return OCEAN_SLATE;
        double capital = cell.getResourceCapital() != null ? cell.getResourceCapital() : 0.0;
        double metal = cell.getResourceMetal() != null ? cell.getResourceMetal() : 0.0;
        double miningActivity = Math.min(capital, metal * 0.8 + 10.0);
        if (miningActivity <= 2.0) return MINING_LOW;
        return MINING_LUT[(int) (Math.clamp(miningActivity / 200.0, 0.0, 1.0) * 255.0 + 0.5)];
    }

    public Color getAsabiyyahColor(H3Cell cell) { return polityBordersRenderer.getAsabiyyahColor(cell); }

    public Color getAgePyramidColor(H3Cell cell) {
        int pop = cell.getPopulation() != null ? cell.getPopulation() : 0;
        if (pop == 0) return AGE_EMPTY;
        double seniorRatio = Math.clamp((double) (cell.getPop65to79() + cell.getPop80Plus()) / pop, 0.0, 1.0);
        return AGE_LUT[(int) (seniorRatio * 255.0 + 0.5)];
    }

    public Color getAlbedoColor(H3Cell cell) { return terrainLayerRenderer.getAlbedoColor(cell); }
    public Color getEpidemicColor(H3Cell cell) { return heatmapRenderer.getEpidemicColor(cell); }

    public Color getFrictionColor(H3Cell cell) {
        double friction = cell.getMovementFriction() != null ? cell.getMovementFriction() : 1.0;
        double norm = Math.clamp((friction - 0.5) / 8.0, 0.0, 1.0);
        return FRICTION_LUT[(int) (norm * 255.0 + 0.5)];
    }

    public Color getEnergyCapacityColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return ENERGY_OCEAN;
        double tech = org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(cell);
        return ENERGY_LUT[(int) (Math.clamp(tech / 10.0, 0.0, 1.0) * 255.0 + 0.5)];
    }

    public Color getEntropyPollutionColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return POLLUTION_OCEAN;
        int pop = cell.getPopulation() != null ? cell.getPopulation() : 0;
        double tech = org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(cell);
        double norm = Math.clamp((pop * 0.05 + tech * 1.5) / 500.0, 0.0, 1.0);
        return POLLUTION_LUT[(int) (norm * 255.0 + 0.5)];
    }

    public Color getSoilQualityColor(H3Cell cell) { return biomassLayerRenderer.getSoilQualityColor(cell); }
    public Color getBiodiversityColor(H3Cell cell) { return biomassLayerRenderer.getBiodiversityColor(cell); }

    public Color getHealthLifeExpectancyColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return OCEAN_SLATE;
        int pop = cell.getPopulation() != null ? cell.getPopulation() : 0;
        if (pop == 0) return HEALTH_EMPTY;
        double food = cell.getFoodResource() != null ? cell.getFoodResource() : 0;
        double life = Math.clamp((food / Math.max(1, pop)) / 5.0, 0.0, 1.0);
        return HEALTH_LUT[(int) (life * 255.0 + 0.5)];
    }

    public Color getEducationLevelColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return EDU_OCEAN;
        double tech = org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(cell);
        return EDU_LUT[(int) (Math.clamp(tech / 8.0, 0.0, 1.0) * 255.0 + 0.5)];
    }

    public Color getHappinessColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return HAPPY_OCEAN;
        double gini = cell.getGiniIndex() != null ? cell.getGiniIndex() : 0.3;
        return HAPPY_LUT[(int) (Math.clamp(1.0 - gini * 1.5, 0.0, 1.0) * 255.0 + 0.5)];
    }

    public Color getConflictColor(H3Cell cell) { return polityBordersRenderer.getConflictColor(cell); }
    public Color getInstitutionalMaturityColor(H3Cell cell) { return polityBordersRenderer.getInstitutionalMaturityColor(cell); }
    public Color getGdpWealthColor(H3Cell cell) { return heatmapRenderer.getGdpWealthColor(cell); }
    public Color getEliteDensityColor(H3Cell cell) { return polityBordersRenderer.getEliteDensityColor(cell); }

    public Color getCollectiveMemoryColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return OCEAN_SLATE;
        double tech = org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(cell);
        return MEMORY_LUT[(int) (Math.clamp(tech / 10.0, 0.0, 1.0) * 255.0 + 0.5)];
    }

    public Color getCollapseRiskColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return OCEAN_SLATE;
        int pop = cell.getPopulation() != null ? cell.getPopulation() : 0;
        double capK = computeCarryingCapacity(cell);
        double ratio = capK > 0 ? (double) pop / capK : 1.0;
        double gini = cell.getGiniIndex() != null ? cell.getGiniIndex() : 0.2;
        double risk = Math.clamp((ratio - 0.8) * 2.0 + gini, 0.0, 1.0);
        return FRICTION_LUT[(int) (risk * 255.0 + 0.5)];
    }

    public Color getPriceColor(float price) {
        float normalized = Math.clamp(price / 10.0f, 0.0f, 1.0f);
        if (scientificColorMap != null) return scientificColorMap.getColor(normalized);
        return PRICE_LUT[(int) (normalized * 255.0f + 0.5f)];
    }

    private final java.util.EnumMap<Biome, Color> desaturatedBiomeCache = new java.util.EnumMap<>(Biome.class);

    public Color getPoliticalColor(H3Cell cell) {
        if (cell.getOwner() == null) {
            Biome b = cell.getBiome();
            if (b == null) return getBiomeColor(null).desaturate().darker();
            return desaturatedBiomeCache.computeIfAbsent(b, k -> getBiomeColor(k).desaturate().darker());
        }
        return cell.getOwner().getColor();
    }

    public Color getBiomeColor(Biome biome) { return terrainLayerRenderer.getBiomeColor(biome); }
    public Color getPopulationColor(int population) { return heatmapRenderer.getPopulationColor(population, false); }
    public Color getPopulationColor(int population, boolean isWater) { return heatmapRenderer.getPopulationColor(population, isWater); }
    public Color getFoodColor(double food) { return biomassLayerRenderer.getFoodColor(food); }
    public Color getTemperatureColor(double temp) { return heatmapRenderer.getTemperatureColor(temp); }
    public Color getPrecipitationColor(double precipMm) { return heatmapRenderer.getPrecipitationColor(precipMm); }
    public Color getTechColor(Double techLevel) { return heatmapRenderer.getTechColor(techLevel); }
    public Color getWaterColor(Double water) { return biomassLayerRenderer.getWaterColor(water); }
    public Color getWoodColor(Double wood) { return biomassLayerRenderer.getWoodColor(wood); }
    public Color getGiniColor(Double gini) { return heatmapRenderer.getGiniColor(gini); }

    public Color getCapacityColor(H3Cell cell) {
        double food = cell.getFoodResource() != null ? cell.getFoodResource() : 0;
        double water = cell.getWaterResource() != null ? cell.getWaterResource() : 0;
        double capacity = (food / 100.0) * (0.3 + Math.min(1.0, water / 1000.0) * 0.7);
        double normalized = Math.clamp(capacity / 10.0, 0.0, 1.0);
        return CAPACITY_LUT[(int) (normalized * 255.0 + 0.5)];
    }

    public Color getMigrationColor(H3Cell cell) {
        int pop = cell.getPopulation() != null ? cell.getPopulation() : 0;
        if (pop == 0) return MIG_EMPTY;
        double food = cell.getFoodResource() != null ? cell.getFoodResource() : 0;
        double foodPerCapita = food / Math.max(1, pop);
        double pressure = 1.0 - Math.min(1.0, foodPerCapita / (PhysicalConstants.HUMAN_ANNUAL_METABOLIC_ENERGY_GJ * 2.0));
        if (pressure > 0.7) return MIG_HIGH;
        if (pressure > 0.4) return MIG_MED;
        if (pressure > 0.2) return MIG_LOW;
        return MIG_BLUE;
    }

    public Color getFluxPressureColor(H3Cell cell) {
        double food = cell.getFoodResource() != null ? cell.getFoodResource() : 0.0;
        double consumption = (cell.getPopulation() != null ? cell.getPopulation() : 0) * 2.0;
        if (consumption == 0) return Color.GREEN;
        double ratio = food / consumption;
        if (ratio >= 2.0) return Color.BLUE;
        if (ratio >= 1.0) return FLUX_HIGH_LUT[(int) (Math.clamp(ratio - 1.0, 0.0, 1.0) * 255.0 + 0.5)];
        return FLUX_LOW_LUT[(int) (Math.clamp(ratio, 0.0, 1.0) * 255.0 + 0.5)];
    }

    public Color getCultureColor(H3Cell cell) { return polityBordersRenderer.getCultureColor(cell); }
}
