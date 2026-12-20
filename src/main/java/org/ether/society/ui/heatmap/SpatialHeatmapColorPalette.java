/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.ui.heatmap;

import javafx.scene.paint.Color;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.ether.society.ui.DisplayMode;

import java.util.List;

/**
 * <h2>Spatial Heatmap Color Palette</h2>
 * <p>
 * Evaluates raster and vector cell attributes, normalizes values across thematic domains
 * (Physical, Demographics, Ecology, Mining, Society & Politics), and computes Moran's I
 * spatial autocorrelation coefficient.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0
 */
public final class SpatialHeatmapColorPalette {

    private SpatialHeatmapColorPalette() {
        // Utility class
    }

    /**
     * Determines whether zero/empty cells should be skipped for sparse rendering.
     *
     * @param mode display mode
     * @return true if sparse zero skipping applies
     */
    public static boolean isSparseZeroSkipped(DisplayMode mode) {
        return switch (mode) {
            case POPULATION, FLUX, MIGRATION, CONFLICT, EPIDEMIC -> true;
            default -> false;
        };
    }

    private static final Color DEFAULT_BIOME_COLOR = Color.rgb(30, 41, 59, 0.6);
    private static final Color[] BIOME_BASE_COLORS = new Color[Biome.values().length];
    static {
        for (Biome b : Biome.values()) {
            BIOME_BASE_COLORS[b.ordinal()] = switch (b) {
                case OCEAN -> Color.rgb(14, 45, 80, 0.7);
                case DEEP_OCEAN -> Color.rgb(10, 30, 60, 0.85);
                case BEACH -> Color.rgb(180, 160, 100, 0.8);
                case DESERT -> Color.rgb(160, 110, 50, 0.8);
                case PLAINS -> Color.rgb(45, 95, 45, 0.8);
                case SAVANNAH -> Color.rgb(130, 140, 50, 0.8);
                case FOREST -> Color.rgb(25, 75, 40, 0.85);
                case JUNGLE -> Color.rgb(15, 85, 30, 0.85);
                case MOUNTAINS -> Color.rgb(110, 110, 120, 0.85);
                case HILLS -> Color.rgb(90, 100, 80, 0.8);
                case TUNDRA -> Color.rgb(130, 140, 140, 0.8);
                case SNOW, GLACIER -> Color.rgb(200, 215, 225, 0.85);
                case LAKE -> Color.rgb(20, 70, 120, 0.75);
            };
        }
    }

    /**
     * Returns the base environmental background tint for a given biome (zero per-call allocation).
     *
     * @param biome environmental biome
     * @return JavaFX {@link Color}
     */
    public static Color getBiomeBaseColor(Biome biome) {
        return biome != null ? BIOME_BASE_COLORS[biome.ordinal()] : DEFAULT_BIOME_COLOR;
    }

    /**
     * Extracts numerical attribute value for a cell based on active display mode.
     *
     * @param c target H3Cell
     * @param mode active display mode
     * @return numerical scalar attribute
     */
    public static double getCellValue(H3Cell c, DisplayMode mode) {
        if (c == null || mode == null) return 0.0;
        return switch (mode) {
            case BIOME -> c.getBiome() != null ? c.getBiome().ordinal() : 0.0;
            case TEMPERATURE -> c.getTemperature() != null ? c.getTemperature() : 15.0;
            case PRECIPITATION -> c.getRainfall() != null ? c.getRainfall() : 500.0;
            case WATER -> c.getWaterResource() != null ? c.getWaterResource() : 100.0;
            case ALBEDO -> c.getDynamicAlbedo() != null ? c.getDynamicAlbedo() : 0.3;
            case FRICTION -> c.getMovementFriction() != null ? c.getMovementFriction() : 1.0;
            case ENERGY_CAPACITY -> c.getEnergySolar() != null ? c.getEnergySolar() : 0.0;
            case ENTROPY_POLLUTION -> c.getPollutionLevel() != null ? c.getPollutionLevel() : 0.0;
            case SOIL_QUALITY -> c.getSoilOrganicCarbon() != null ? c.getSoilOrganicCarbon() : (c.getFoodResource() != null ? c.getFoodResource() / 50.0 : 50.0);
            case BIODIVERSITY -> c.getBiomassNatural() != null ? c.getBiomassNatural() : 50.0;
            case OCEAN_PH -> {
                double pol = c.getPollutionLevel() != null ? Math.max(0.0, c.getPollutionLevel()) : 0.0;
                yield Math.clamp(8.18 - 0.0015 * Math.min(300.0, pol), 7.50, 8.25);
            }
            case PERMAFROST -> c.getIceSheetThicknessMeters() != null ? c.getIceSheetThicknessMeters() : 0.0;
            case POPULATION -> c.getPopulation() != null ? c.getPopulation().doubleValue() : 0.0;
            case MIGRATION -> c.getFluxPressure();
            case AGE_PYRAMID -> c.getPopElderly() != null && c.getPopulation() != null && c.getPopulation() > 0 ? ((double) c.getPopElderly() / c.getPopulation()) * 100.0 : 15.0;
            case EPIDEMIC -> (double) c.getEpidemicInfectedOr(0);
            case HEALTH_LIFE_EXPECTANCY -> c.getLifespan() != null ? c.getLifespan() : 45.0;
            case EDUCATION_LEVEL -> Math.min(100.0, org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(c) * 12.0);
            case MALTHUSIAN_PRESSURE -> {
                double food = c.getFoodResource() != null ? c.getFoodResource() : 10.0;
                double pop = c.getPopulation() != null ? c.getPopulation() : 0.0;
                yield pop > 0 ? (pop * 3.362) / Math.max(1.0, food) : 0.0;
            }
            case CAPACITY -> c.getFoodResource() != null ? c.getFoodResource() / 3.362 : 1000.0;
            case FOOD -> c.getFoodResource() != null ? c.getFoodResource() : 0.0;
            case WOOD -> c.getWoodResource() != null ? c.getWoodResource() : 100.0;
            case MINERAL_RESOURCES -> c.getResourceMetal() != null ? c.getResourceMetal() : 0.0;
            case MINING_EXPLOITATION -> c.getResourceWork() != null ? c.getResourceWork() : 0.0;
            case TECHNOLOGY -> org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(c);
            case CULTURE -> c.getOwner() != null ? Math.abs(c.getOwner().hashCode() % 100) : 1.0;
            case POLITICAL -> c.getOwner() != null ? 100.0 : 0.0;
            case INEQUALITY -> c.getGiniIndex() != null ? c.getGiniIndex() : 0.35;
            case ASABIYYAH -> {
                double elev = c.getElevation() != null ? Math.max(0.0, c.getElevation()) : 0.0;
                double gini = c.getGiniIndex() != null ? c.getGiniIndex() : 0.35;
                yield Math.clamp(0.45 + 0.35 * Math.tanh(elev / 2000.0) - 0.30 * Math.max(0.0, gini - 0.45), 0.05, 1.0);
            }
            case FLUX -> c.getFluxPressure();
            case HAPPINESS -> {
                double life = c.getLifespan() != null ? c.getLifespan() : 45.0;
                double gini = c.getGiniIndex() != null ? c.getGiniIndex() : 0.35;
                yield Math.clamp((life / 85.0) * 80.0 + (1.0 - gini) * 20.0, 0.0, 100.0);
            }
            case CONFLICT -> {
                double gini = c.getGiniIndex() != null ? c.getGiniIndex() : 0.35;
                double pop = c.getPopulation() != null ? c.getPopulation() : 0.0;
                yield pop > 0.0 ? Math.clamp(gini * 100.0 * Math.tanh(pop / 5000.0), 0.0, 100.0) : 0.0;
            }
            case INSTITUTIONAL_MATURITY -> org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(c) * 10.0;
            case GDP_WEALTH -> {
                double pop = c.getPopulation() != null ? c.getPopulation() : 0.0;
                double tech = org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(c);
                yield pop * tech * 15.0;
            }
            case ELITE_DENSITY -> {
                double gini = c.getGiniIndex() != null ? c.getGiniIndex() : 0.35;
                double pop = c.getPopulation() != null ? c.getPopulation() : 0.0;
                yield pop > 0.0 ? Math.clamp(gini * Math.log1p(pop) * 0.6, 0.0, 15.0) : 0.0;
            }
            case COLLECTIVE_MEMORY -> Math.pow(org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(c), 2.0) * 100.0;
            case COLLAPSE_RISK -> {
                double pop = c.getPopulation() != null ? c.getPopulation() : 0.0;
                double foodGj = c.getFoodResource() != null ? c.getFoodResource() : 0.0;
                double demandGj = pop * org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS.annualBasalMetabolicEnergyGJ();
                yield pop > 0 && foodGj < demandGj ? Math.min(100.0, ((demandGj - foodGj) / demandGj) * 100.0) : 5.0;
            }
            case HABITAT_INFRASTRUCTURE -> c.getHabitatType() != org.ether.society.model.HabitatType.NONE ? (c.getHabitatIntegrity() != null ? c.getHabitatIntegrity() * 100.0 : 100.0) : 0.0;
        };
    }

    /**
     * Resolves display color gradient mapped to normalized ratio [0..1] and display mode category.
     *
     * @param ratio normalized magnitude ratio [0..1]
     * @param mode display mode
     * @param rawVal raw unscaled value
     * @return rendered JavaFX {@link Color}
     */
    private static final Color[] LUT_CAT_HSB = new Color[256], LUT_TEMP = new Color[256], LUT_WATER = new Color[256];
    private static final Color[] LUT_PHYS = new Color[256], LUT_DEMO = new Color[256], LUT_ECO = new Color[256];
    private static final Color[] LUT_MINING = new Color[256], LUT_CONFLICT = new Color[256], LUT_GDP = new Color[256], LUT_SOC = new Color[256];
    static {
        for (int i = 0; i < 256; i++) {
            double r = i / 255.0;
            LUT_CAT_HSB[i] = Color.hsb(r * 360.0, 0.85, 0.95, 0.80);
            LUT_TEMP[i] = Color.color(r, 0.2, 1.0 - r, 0.80);
            LUT_WATER[i] = Color.color(0.1, 0.4 + r * 0.4, Math.min(1.0, 0.6 + r * 0.4), 0.80);
            LUT_PHYS[i] = Color.color(Math.min(1.0, r * 1.2), Math.min(1.0, 0.8 - r * 0.4), 0.2, 0.80);
            if (r < 0.3) LUT_DEMO[i] = Color.rgb((int) (255 * (r / 0.3)), (int) (220 * (r / 0.3)), 0, 0.80);
            else if (r < 0.7) { double t = (r - 0.3) / 0.4; LUT_DEMO[i] = Color.rgb(255, (int) (220 - t * 140), 0, 0.85); }
            else { double t = (r - 0.7) / 0.3; LUT_DEMO[i] = Color.rgb(255, (int) (80 - t * 60), (int) (t * 40), 0.90); }
            LUT_ECO[i] = Color.color(0.2, Math.min(1.0, 0.3 + r * 0.7), 0.3, 0.80);
            LUT_MINING[i] = Color.color(Math.min(1.0, 0.4 + r * 0.6), 0.3, Math.min(1.0, 0.6 + r * 0.4), 0.80);
            LUT_CONFLICT[i] = Color.color(Math.min(1.0, 0.5 + r * 0.5), 0.1, 0.1, 0.85);
            LUT_GDP[i] = Color.color(0.2, Math.min(1.0, 0.4 + r * 0.6), Math.min(1.0, r * 1.2), 0.85);
            LUT_SOC[i] = Color.color(Math.min(1.0, 0.3 + r * 0.7), 0.4, Math.min(1.0, 0.8 - r * 0.4), 0.80);
        }
    }

    public static Color getColorForDisplayMode(double ratio, DisplayMode mode, double rawVal) {
        int idx = (int) (Math.clamp(ratio, 0.0, 1.0) * 255.0 + 0.5);
        if (mode.getEncodingType() == DisplayMode.EncodingType.ID_24BIT_CATEGORICAL) return LUT_CAT_HSB[idx];
        return switch (mode.getCategory()) {
            case PHYSICAL -> (mode == DisplayMode.TEMPERATURE) ? LUT_TEMP[idx]
                    : ((mode == DisplayMode.PRECIPITATION || mode == DisplayMode.WATER) ? LUT_WATER[idx] : LUT_PHYS[idx]);
            case DEMOGRAPHICS -> LUT_DEMO[idx];
            case ECOLOGY -> LUT_ECO[idx];
            case MINING -> LUT_MINING[idx];
            case SOCIETY_POLITICS -> (mode == DisplayMode.COLLAPSE_RISK || mode == DisplayMode.CONFLICT) ? LUT_CONFLICT[idx]
                    : (mode == DisplayMode.GDP_WEALTH ? LUT_GDP[idx] : LUT_SOC[idx]);
        };
    }

    /**
     * Computes Moran's I spatial autocorrelation coefficient for the grid:
     * $$I = \frac{N}{W} \frac{\sum_i \sum_j w_{ij}(x_i - \bar{x})(x_j - \bar{x})}{\sum_i (x_i - \bar{x})^2}$$
     *
     * @param cells cell population
     * @param mode display mode channel
     * @return Moran's I coefficient in range [-1.0, 1.0]
     */
    public static double computeMoranI(List<H3Cell> cells, DisplayMode mode) {
        if (cells == null || cells.size() < 4) return 0.0;
        int n = cells.size();
        double[] vals = new double[n];
        double sum = 0.0;
        java.util.Map<Long, Integer> h3ToIdx = new java.util.HashMap<>(n * 2);
        for (int i = 0; i < n; i++) {
            H3Cell c = cells.get(i);
            double v = getCellValue(c, mode);
            vals[i] = v;
            sum += v;
            if (c != null && c.getH3Index() != null) {
                h3ToIdx.put(c.getH3Index(), i);
            }
        }
        double mean = sum / n;
        double denom = 0.0;
        for (int i = 0; i < n; i++) {
            double zi = vals[i] - mean;
            denom += zi * zi;
        }
        if (denom <= 1e-12) return 0.0;

        double num = 0.0;
        double totalWeight = 0.0;
        org.ether.society.h3.H3Service h3Service = org.ether.society.h3.H3Service.getInstance();
        for (int i = 0; i < n; i++) {
            H3Cell c = cells.get(i);
            if (c == null || c.getH3Index() == null) continue;
            double zi = vals[i] - mean;
            try {
                for (Long nbH3 : h3Service.getNeighbors(c.getH3Index())) {
                    Integer j = h3ToIdx.get(nbH3);
                    if (j != null && j != i) {
                        num += zi * (vals[j] - mean);
                        totalWeight += 1.0;
                    }
                }
            } catch (RuntimeException ex) {
                continue;
            }
        }
        if (totalWeight <= 0.0) return 0.0;
        return Math.clamp(((double) n / totalWeight) * (num / denom), -1.0, 1.0);
    }
}
