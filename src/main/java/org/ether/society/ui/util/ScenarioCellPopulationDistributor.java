package org.ether.society.ui.util;

import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import org.ether.society.database.H3Cell;
import org.ether.society.engines.tier2.theories.ProceduralPopulationGenerator;
import org.ether.society.model.Biome;
import org.ether.society.model.Scenario;

import java.util.List;

/**
 * <h2>Scenario Cell Population Distributor</h2>
 * <p>
 * Handles the spatial initialization and hypsometric visualization of human demographics across planetary hexagonal cells:
 * <ul>
 *   <li><b>Demographic Sampling</b>: Samples imported density rasters or executes analytical procedural distribution via {@link ProceduralPopulationGenerator}.</li>
 *   <li><b>Hypsometric Relief & Heat Tinting</b>: Maps cell elevation, biome classification, and demographic density onto standardized cartographic color ramps.</li>
 *   <li><b>Carrying Capacity Estimation</b>: Calculates localized cellular carrying capacity ($K_{\text{cell}}$) modulated by freshwater aquifers and historical physical capital ($K_0$).</li>
 * </ul>
 * </p>
 *
 * @author Ether Architectural Refactoring Engine
 * @since 1.0.0
 * @see org.ether.society.ui.ScenarioSetupPanel
 * @see org.ether.society.generation.ProceduralPopulationGenerator
 */
public final class ScenarioCellPopulationDistributor {

    private ScenarioCellPopulationDistributor() {
        // Utility class
    }

    /**
     * Distributes initial population across land cells according to chosen density pattern or imported map.
     *
     * @param cells list of hexagonal cells
     * @param totalPop total planetary population
     * @param capitalK0 initial physical capital per capita
     * @param pattern density pattern key (e.g. "UNBIASED_NATURAL", "URBAN_CLUSTERS")
     * @param isEarthPreset whether the planetary relief corresponds to Earth
     * @param startYear simulation start year
     * @param customDensityImage imported demographic raster image, or null if procedural
     * @param scenario scenario model configuration
     */
    public static void distributeInitialPopulation(List<H3Cell> cells,
                                                   long totalPop,
                                                   double capitalK0,
                                                   String pattern,
                                                   boolean isEarthPreset,
                                                   long startYear,
                                                   Image customDensityImage,
                                                   Scenario scenario) {
        if (cells == null || cells.isEmpty()) return;

        if (customDensityImage != null && customDensityImage.getPixelReader() != null) {
            List<H3Cell> landCells = cells.stream()
                    .filter(c -> c.getElevation() != null && c.getElevation() > 0 && c.getBiome() != Biome.OCEAN && c.getBiome() != Biome.DEEP_OCEAN)
                    .toList();
            if (landCells.isEmpty()) return;

            double[] weights = new double[landCells.size()];
            double weightSum = 0.0;
            for (int i = 0; i < landCells.size(); i++) {
                H3Cell c = landCells.get(i);
                double normLat = (c.getLatitude() + 90.0) / 180.0;
                double normLon = (c.getLongitude() + 180.0) / 360.0;
                int px = (int) Math.min(customDensityImage.getWidth() - 1, Math.max(0, normLon * customDensityImage.getWidth()));
                int py = (int) Math.min(customDensityImage.getHeight() - 1, Math.max(0, (1.0 - normLat) * customDensityImage.getHeight()));
                Color imgCol = customDensityImage.getPixelReader().getColor(px, py);
                double w = Math.max(0.0, imgCol.getBrightness());
                weights[i] = w;
                weightSum += w;
            }
            for (int i = 0; i < landCells.size(); i++) {
                double cellPop = weightSum > 0.0
                        ? (double) totalPop * (weights[i] / weightSum)
                        : (double) totalPop / landCells.size();
                landCells.get(i).setPopulation((int) Math.min(Integer.MAX_VALUE, Math.max(0L, Math.round(cellPop))));
            }
        } else {
            double techLevel = Math.clamp(Math.log10(Math.max(1.0, capitalK0)) * 2.2 + 0.2, 0.2, 10.0);
            ProceduralPopulationGenerator.distributePopulation(cells, scenario, totalPop, techLevel, pattern, isEarthPreset, startYear);
        }
    }

    /**
     * Computes the hypsometric relief and demographic density color for preview rendering.
     *
     * @param c target hexagonal cell
     * @return JavaFX Color representing bathymetry, topography, and population density
     */
    private static final Color NULL_CELL_COL = Color.rgb(15, 23, 42);
    private static final Color HEAT_ZERO = Color.rgb(30, 95, 165);
    private static final Color HEAT_LOW = Color.rgb(16, 185, 129);
    private static final Color HEAT_MED = Color.rgb(234, 179, 8);
    private static final Color HEAT_HIGH = Color.rgb(249, 115, 22);
    private static final Color HEAT_DENSE = Color.rgb(239, 68, 68);
    private static final Color[] OCEAN_DEPTH_LUT = new Color[64];
    static {
        for (int i = 0; i < 64; i++) {
            double depthRatio = i / 63.0;
            OCEAN_DEPTH_LUT[i] = Color.rgb(
                    Math.clamp((int) (30 - depthRatio * 20), 0, 255),
                    Math.clamp((int) (95 - depthRatio * 75), 0, 255),
                    Math.clamp((int) (165 - depthRatio * 115), 0, 255));
        }
    }

    public static Color getReliefAndDensityColor(H3Cell c) {
        if (c == null) return NULL_CELL_COL;
        double elev = c.getElevation() != null ? c.getElevation() : 0.0;
        if (elev <= 0.0) {
            double depthRatio = Math.clamp(Math.abs(elev) / 4000.0, 0.0, 1.0);
            return OCEAN_DEPTH_LUT[(int) (depthRatio * 63.0 + 0.5)];
        }
        long pop = c.getPopulation() != null ? c.getPopulation() : 0;
        if (pop <= 0) return HEAT_ZERO;
        if (pop < 50) return HEAT_LOW;
        if (pop < 500) return HEAT_MED;
        if (pop < 2500) return HEAT_HIGH;
        return HEAT_DENSE;
    }

    /**
     * Computes the ecological and physical carrying capacity of a hexagonal cell.
     *
     * @param c target hexagonal cell
     * @param capK0 physical capital level ($K_0$)
     * @return cellular carrying capacity
     */
    public static double computeCellCarryingCapacity(H3Cell c, double capK0) {
        if (c == null || c.getElevation() <= 0) return 0.0;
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

        baseCap *= Math.max(0.5, (capK0 / 1000.0) * 0.8);
        return Math.max(10.0, baseCap);
    }
}
