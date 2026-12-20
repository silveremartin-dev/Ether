/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.generation;

import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;

/**
 * Mineral, fossil, agricultural and biological resource initializer for planetary cells.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class PlanetResourcePopulator {

    private PlanetResourcePopulator() {
    }

    public static void populateResources(H3Cell cell, ProceduralGenerator.PlanetPoint p, PlanetPreset preset) {
        Biome b = cell.getBiome();
        if (b == null) return;

        double tidalForce = ProceduralGenerator.computeTidalForceIntensity(preset);
        double areaScale = Math.max(1e-4, org.ether.society.model.SpatialSurfaceHelper.resolveEffectiveCellAreaKm2(cell, preset.radiusKm())
                / org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2);

        if (preset.atmospherePressureAtm() < 0.01) {
            if (b == Biome.MOUNTAINS || b == Biome.HILLS) {
                cell.setResourceMetal((600.0 + p.metalDensity() * 800.0) * areaScale);
            } else {
                cell.setResourceMetal(250.0 * areaScale);
            }
            return;
        }

        double tidalBiomassUpwelling = 1.0 + 0.3 * Math.min(3.0, tidalForce);

        switch (b) {
            case FOREST  -> cell.setWoodResource(1000.0 * areaScale);
            case JUNGLE  -> { cell.setWoodResource(2000.0 * areaScale); cell.setFoodResource(400.0 * areaScale); }
            case PLAINS  -> cell.setFoodResource(600.0 * areaScale);
            case HILLS   -> { cell.setFoodResource(200.0 * areaScale); cell.setWoodResource(400.0 * areaScale); }
            case MOUNTAINS -> {
                double metalBase = (400.0 + p.metalDensity() * 600.0) * areaScale;
                cell.setResourceMetal(metalBase);
            }
            case OCEAN, DEEP_OCEAN -> {
                cell.setBiomassFish(800.0 * tidalBiomassUpwelling * areaScale);
                cell.setFoodResource(200.0 * tidalBiomassUpwelling * areaScale);
            }
            case BEACH -> {
                cell.setFoodResource(150.0 * tidalBiomassUpwelling * areaScale);
                cell.setBiomassFish(300.0 * tidalBiomassUpwelling * areaScale);
            }
            case DESERT -> {
                cell.setResourceMetal(200.0 * areaScale);
                cell.setResourceOil(1500.0 * areaScale);
                cell.setResourceGas(1200.0 * areaScale);
            }
            default -> { }
        }

        double crustMetal = p.metalDensity();
        if (b != Biome.OCEAN && b != Biome.DEEP_OCEAN) {
            cell.setResourceClay(250_000.0 * areaScale * (1.0 + p.riverFlow() * 1.5));
        }
        if (b == Biome.FOREST || b == Biome.JUNGLE || b == Biome.PLAINS) {
            cell.setResourceCoal(2500.0 * (0.5 + 0.5 * crustMetal) * areaScale);
            cell.setResourcePreciousMetal(5.0 * (0.1 + 0.9 * p.riverFlow()) * areaScale);
        }
        if (b == Biome.PLAINS || b == Biome.BEACH || b == Biome.DESERT) {
            cell.setResourceOil(Math.max(cell.getResourceOil() != null ? cell.getResourceOil() : 0.0, 1800.0 * crustMetal * areaScale));
            cell.setResourceGas(Math.max(cell.getResourceGas() != null ? cell.getResourceGas() : 0.0, 1500.0 * crustMetal * areaScale));
        }
        if (b == Biome.MOUNTAINS || b == Biome.HILLS) {
            cell.setResourceUranium(150.0 * (0.4 + 0.8 * crustMetal) * areaScale);
            cell.setResourceRareEarths(120.0 * (0.3 + 0.7 * crustMetal) * areaScale);
            cell.setResourcePreciousMetal(25.0 * (0.3 + 0.7 * crustMetal) * areaScale);
        }
    }
}
