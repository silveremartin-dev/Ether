/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.data;

import org.ether.society.model.Scenario;

import java.awt.image.BufferedImage;

/**
 * Ultra-High Precision Cartographic Generator for Ether Simulation Engine.
 *
 * <p>Central facade coordinating continuous topographic landmasking, empirical
 * altimetry, paleoclimatology, and multi-channel spatial tensors across all
 * built-in scenarios.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see HistoricalScenarioMapOrchestrator
 * @see HomininPaleoOccupancyHelper
 * @see PaleoClimateMapRasterizer
 * @see GeologicalResourceMapRasterizer
 */
public class HistoricalMapGenerator {

    /** Standard global equirectangular raster width in pixels. */
    public static final int WIDTH = 2048;
    /** Standard global equirectangular raster height in pixels. */
    public static final int HEIGHT = 1024;

    // Quaternary Continental Ice Sheets - Delegated to PaleoGeographyCoordinatesRegistry
    public static final double[][] POLY_LAURENTIDE_LGM = PaleoGeographyCoordinatesRegistry.POLY_LAURENTIDE_LGM;
    public static final double[][] POLY_LAURENTIDE_MIS3 = PaleoGeographyCoordinatesRegistry.POLY_LAURENTIDE_MIS3;
    public static final double[][] POLY_LAURENTIDE_YD = PaleoGeographyCoordinatesRegistry.POLY_LAURENTIDE_YD;
    public static final double[][] POLY_FENNOSCANDIA_LGM = PaleoGeographyCoordinatesRegistry.POLY_FENNOSCANDIA_LGM;
    public static final double[][] POLY_FENNOSCANDIA_MIS3 = PaleoGeographyCoordinatesRegistry.POLY_FENNOSCANDIA_MIS3;
    public static final double[][] POLY_FENNOSCANDIA_YD = PaleoGeographyCoordinatesRegistry.POLY_FENNOSCANDIA_YD;
    public static final double[][] POLY_ALPS_LGM = PaleoGeographyCoordinatesRegistry.POLY_ALPS_LGM;
    public static final double[][] POLY_PATAGONIA_LGM = PaleoGeographyCoordinatesRegistry.POLY_PATAGONIA_LGM;

    // --- HOMININ OCCUPANCY & PALEO TRAITS DELEGATIONS ---

    /** Blends paleolithic sociological traits across Sapiens, Neanderthal, and Denisovan clades. */
    public static double blendPaleoTraits(double lon, double lat, double valSapiens, double valNeanderthal, double valDenisovan) {
        return HomininPaleoOccupancyHelper.blendPaleoTraits(lon, lat, valSapiens, valNeanderthal, valDenisovan);
    }

    /** Computes minimum distance in degrees from (lon, lat) to a polyline. */
    public static double distToPolyline(double lon, double lat, double[][] line) {
        return HomininPaleoOccupancyHelper.distToPolyline(lon, lat, line);
    }

    /** Computes signed distance in degrees from (lon, lat) to a closed polygon (negative inside). */
    public static double signedDistanceToPolygon(double lon, double lat, double[][] poly) {
        return HomininPaleoOccupancyHelper.signedDistanceToPolygon(lon, lat, poly);
    }

    /** Computes continuous hominin occupancy weight in \([0.0, 1.0]\) at (lon, lat, year). */
    public static double getHomininOccupancyWeight(double lon, double lat, long year) {
        return HomininPaleoOccupancyHelper.getHomininOccupancyWeight(lon, lat, year);
    }

    /** Returns {@code true} if (lng, lat) lies on continental or insular land. */
    public static boolean isLand(double lng, double lat) {
        return HistoricalLandGeometryRegistry.isLand(lng, lat);
    }

    // --- PALEOCLIMATOLOGY DELEGATIONS ---

    /** Rasterizes the global biome classification map for {@code year}. */
    public static BufferedImage rasterizeBiomesMap(long year) {
        return PaleoClimateMapRasterizer.rasterizeBiomesMap(year);
    }

    /** Rasterizes the global surface temperature map for {@code year}. */
    public static BufferedImage rasterizeTemperatureMap(long year) {
        return PaleoClimateMapRasterizer.rasterizeTemperatureMap(year);
    }

    /** Rasterizes the global annual precipitation map for {@code year}. */
    public static BufferedImage rasterizePrecipitationMap(long year) {
        return PaleoClimateMapRasterizer.rasterizePrecipitationMap(year);
    }

    /** Rasterizes the global thermal seasonality map for {@code year}. */
    public static BufferedImage rasterizeSeasonalityMap(long year) {
        return PaleoClimateMapRasterizer.rasterizeSeasonalityMap(year);
    }

    /** Encodes a {@link BufferedImage} to a Base64 PNG string. */
    public static String bufferedImageToBase64Png(BufferedImage bImg) {
        return HistoricalMapRasterRepository.bufferedImageToBase64Png(bImg);
    }

    /** Generates analytical prehistoric population density maps for deep-time epochs. */
    public static BufferedImage generatePrehistoricSyntheticDensityMap(long year, String type) {
        return PaleolithicDensityGenerator.generatePrehistoricSyntheticDensityMap(year, type);
    }

    // --- GEOLOGICAL RASTERIZER DELEGATIONS ---

    /** Rasterizes the coal reserves geological tensor map. */
    public static BufferedImage rasterizeCoalMap(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizeCoalMap(type, scenario);
    }

    /** Rasterizes the crude oil reserves geological tensor map. */
    public static BufferedImage rasterizeOilMap(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizeOilMap(type, scenario);
    }

    /** Rasterizes the natural gas reserves geological tensor map. */
    public static BufferedImage rasterizeGasMap(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizeGasMap(type, scenario);
    }

    /** Rasterizes the uranium ore reserves geological tensor map. */
    public static BufferedImage rasterizeUraniumMap(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizeUraniumMap(type, scenario);
    }

    /** Rasterizes the Helium-3 / regolith volatiles geological tensor map. */
    public static BufferedImage rasterizeHelium3Map(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizeHelium3Map(type, scenario);
    }

    /** Rasterizes the iron and copper metallogenic provinces tensor map. */
    public static BufferedImage rasterizeIronCopperMap(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizeIronCopperMap(type, scenario);
    }

    /** Rasterizes the gold and silver precious metals tensor map. */
    public static BufferedImage rasterizePreciousMetalsMap(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizePreciousMetalsMap(type, scenario);
    }

    /** Rasterizes the rare earth elements (REE) geological tensor map. */
    public static BufferedImage rasterizeRareEarthsMap(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizeRareEarthsMap(type, scenario);
    }

    /** Rasterizes the Davies (2013) terrestrial mantle heat flow tensor map. */
    public static BufferedImage rasterizeMantleHeatMap(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizeMantleHeatMap(type, scenario);
    }

    /** Computes paleoclimate aquifer recharge multiplier for (lon, lat, year). */
    public static double getPaleoAquiferRechargeFactor(double lon, double lat, long year) {
        return GeologicalResourceMapRasterizer.getPaleoAquiferRechargeFactor(lon, lat, year);
    }

    /** Rasterizes the UNESCO WHYMAP groundwater aquifer recharge tensor map. */
    public static BufferedImage rasterizeAquiferMap(String type, Scenario scenario) {
        return GeologicalResourceMapRasterizer.rasterizeAquiferMap(type, scenario);
    }

    // --- ELEVATION MASK & CARTOGRAPHIC PIPELINE DELEGATIONS ---

    /** Loads and caches the global 2048x1024 NOAA ETOPO coastline mask. */
    public static BufferedImage loadElevationMask() {
        return HistoricalScenarioMapOrchestrator.loadElevationMask();
    }

    /** Masks ocean pixels to pure black using the cached ETOPO coastline mask. */
    public static BufferedImage applyAltimetryCoastlineMask(BufferedImage src) {
        return HistoricalScenarioMapOrchestrator.applyAltimetryCoastlineMask(src);
    }

    /** Rasterizes the demographic density map for an explicit {@code targetYear}. */
    public static BufferedImage rasterizeDensityMapForYear(String type, Scenario scenario, long targetYear) {
        return HistoricalScenarioMapOrchestrator.rasterizeDensityMapForYear(type, scenario, targetYear);
    }

    /** Populates procedural/historical maps for {@code scenario}. */
    public static void generateProceduralMapsForScenario(Scenario scenario) {
        populateScenarioHistoricalMaps(scenario);
    }

    /** Populates all cartographic tensor maps for {@code scenario}, utilizing disk caches when available. */
    public static void populateScenarioHistoricalMaps(Scenario scenario) {
        HistoricalScenarioMapOrchestrator.populateScenarioHistoricalMaps(scenario);
    }

    /** Force-regenerates demographic, cultural, and aquifer rasters for {@code scenario}. */
    public static void forceGenerateCulturalTensorsOnly(Scenario scenario) {
        HistoricalScenarioMapOrchestrator.forceGenerateCulturalTensorsOnly(scenario);
    }

    /** Force-populates historical maps for {@code scenario}. */
    public static void forceGenerateScenarioHistoricalMaps(Scenario scenario) {
        populateScenarioHistoricalMaps(scenario);
    }

    /** Ensures all built-in scenario rasters exist on disk without forcing overwrite. */
    public static void ensureAllScenarioMapsGenerated() {
        ensureAllScenarioMapsGenerated(false);
    }

    /** Ensures all built-in scenario rasters exist on disk, optionally forcing regeneration. */
    public static void ensureAllScenarioMapsGenerated(boolean force) {
        HistoricalScenarioMapOrchestrator.ensureAllScenarioMapsGenerated(force);
    }

    /** Pre-caches cartographic tensor maps for all named scenario archetypes. */
    public static void precacheAllBuiltInScenarios() {
        HistoricalScenarioMapOrchestrator.precacheAllBuiltInScenarios();
    }

    /**
     * Masks uninhabited land pixels (and optionally Antarctica below -60 deg) with neutral slate gray
     * ({@code 0x2D3748}) using bulk {@link java.awt.image.DataBufferInt} access, then applies coastline masking.
     */
    public static BufferedImage applyHomininOccupancyMask(BufferedImage img, long year, boolean maskAntarctica) {
        if (img == null) {
            return null;
        }
        int w = img.getWidth();
        int h = img.getHeight();
        int neutralRgb = 0xFF2D3748;
        if (img.getRaster().getDataBuffer() instanceof java.awt.image.DataBufferInt dbi) {
            int[] pixels = dbi.getData();
            for (int y = 0; y < h; y++) {
                double lat = 90.0 - (y + 0.5) / h * 180.0;
                int row = y * w;
                if (maskAntarctica && lat < -60.0) {
                    java.util.Arrays.fill(pixels, row, row + w, neutralRgb);
                    continue;
                }
                for (int x = 0; x < w; x++) {
                    double lon = -180.0 + (x + 0.5) / w * 360.0;
                    if (getHomininOccupancyWeight(lon, lat, year) <= 0.001) {
                        pixels[row + x] = neutralRgb;
                    }
                }
            }
        } else {
            for (int y = 0; y < h; y++) {
                double lat = 90.0 - (y + 0.5) / h * 180.0;
                for (int x = 0; x < w; x++) {
                    double lon = -180.0 + (x + 0.5) / w * 360.0;
                    if ((maskAntarctica && lat < -60.0) || getHomininOccupancyWeight(lon, lat, year) <= 0.001) {
                        img.setRGB(x, y, 0x2D3748);
                    }
                }
            }
        }
        return applyAltimetryCoastlineMask(img);
    }
}
