/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.config.EtherPaths;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.data.H3RasterAggregator;
import org.ether.society.database.H3Cell;
import org.ether.society.engines.tier1.ThermodynamicPrimeMoversEngine;
import org.ether.society.model.Biome;
import org.ether.society.model.PhysicalConstants;
import org.ether.society.model.PhysicalUnitsHelper;
import org.ether.society.model.Scenario;
import org.ether.society.model.SpatialSurfaceHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Package-private stateless helper responsible for cellular biophysical and socioeconomic
 * initialization during {@link PreComputePhase}: WorldClim Bio4 seasonality raster ingestion,
 * pedological state seeding (soil depth, Jenny/Jobbágy-Jackson SOC, weathering clay, evaporative
 * salinity), and epoch-raster-coupled initial capital, trade, lifespan, fertility, and Gini.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.8
 * @see PreComputePhase
 */
final class PreComputeBiophysicalInitHelper {

    private static final Logger logger = LoggerFactory.getLogger(PreComputeBiophysicalInitHelper.class);

    private PreComputeBiophysicalInitHelper() {
        // Static stateless helper
    }

    /**
     * Loads the empirical epoch WorldClim Bio4 {@code _seasonality.png} raster from
     * {@code data/maps/ether/<planet>/<year>/} onto H3 cells when available, returning {@code null}
     * on procedural or unmapped worlds.
     *
     * @param scenario active scenario configuration
     * @param cells    spatial H3 cell list
     * @return normalized per-cell thermal seasonality in \([0, 1]\), or {@code null} if unavailable
     */
    static double[] loadEpochSeasonalityLayer(Scenario scenario, List<H3Cell> cells) {
        if (scenario == null || cells == null || cells.isEmpty()) {
            return null;
        }
        try {
            String planet = (scenario.getPlanetPreset() != null
                    && scenario.getPlanetPreset().getCanonicalPlanet() != null
                    && !scenario.getPlanetPreset().getCanonicalPlanet().isBlank())
                    ? scenario.getPlanetPreset().getCanonicalPlanet().toLowerCase(Locale.ROOT)
                    : "earth";
            Path mapsRoot = EtherPaths.getMapsDir().resolve("ether").resolve(planet);
            if (!Files.isDirectory(mapsRoot)) {
                return null;
            }
            long targetYear = scenario.getStartDateYear();
            long bestYear = Long.MIN_VALUE;
            long bestDiff = Long.MAX_VALUE;
            try (Stream<Path> dirs = Files.list(mapsRoot)) {
                for (Path d : dirs.toList()) {
                    if (!Files.isDirectory(d)) {
                        continue;
                    }
                    String dirName = d.getFileName().toString();
                    if (!dirName.matches("-?\\d+")) {
                        continue;
                    }
                    long yr = Long.parseLong(dirName);
                    long diff = Math.abs(yr - targetYear);
                    if (diff < bestDiff) {
                        bestDiff = diff;
                        bestYear = yr;
                    }
                }
            }
            if (bestYear == Long.MIN_VALUE) {
                return null;
            }
            Path seasPath = mapsRoot.resolve(String.valueOf(bestYear))
                    .resolve(planet + "_" + bestYear + "_seasonality.png");
            if (!Files.exists(seasPath)) {
                return null;
            }
            BufferedImage img = ImageIO.read(seasPath.toFile());
            if (img == null) {
                return null;
            }
            double[] vals = H3RasterAggregator.aggregateNormalizedScalarMeans(img, cells);
            return (vals != null && vals.length == cells.size()) ? vals : null;
        } catch (Exception e) {
            logger.debug("Epoch seasonality raster loading skipped: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Seeds initial cellular biophysical and socioeconomic observables (\(K_0\), soil carbon,
     * depth, salinity, clay, trade network, lifespan, fertility, Gini, metal, friction, cohorts)
     * from climate, WorldClim Bio4 seasonality, ecology preset, and empirical epoch rasters
     * (slots 4..8).
     *
     * @param scenario active scenario configuration
     * @param cells    spatial H3 cell list
     */
    static void seedInitialPhysicalState(Scenario scenario, List<H3Cell> cells) {
        if (scenario == null || cells == null || cells.isEmpty()) {
            return;
        }

        double capitalK0 = scenario.getInitialCapitalPerCapita();
        double foodReserveMonths = scenario.getInitialFoodReserveMonths() > 0 ? scenario.getInitialFoodReserveMonths() : 6.0;
        double planetarySocGtC = (scenario.getEcologyPreset() != null)
                ? Math.max(0.0, scenario.getEcologyPreset().soilOrganicCarbonGtC())
                : 1500.0;
        double planetarySocScale = planetarySocGtC / 1500.0;

        // Decode empirical epoch rasters: 4=technology, 5=tradenetwork, 6=institutional, 7=ecological, 8=pathogen + Bio4 seasonality
        double[] rawTech = PreComputePhase.decodeNormalizedTensorLayer(scenario, 4, cells);
        double[] rawTrade = PreComputePhase.decodeNormalizedTensorLayer(scenario, 5, cells);
        double[] rawInst = PreComputePhase.decodeNormalizedTensorLayer(scenario, 6, cells);
        double[] rawEco = PreComputePhase.decodeNormalizedTensorLayer(scenario, 7, cells);
        double[] rawPathogen = PreComputePhase.decodeNormalizedTensorLayer(scenario, 8, cells);
        double[] rawSeasonality = loadEpochSeasonalityLayer(scenario, cells);

        double[] techWeights = null;
        double techPopWeightedMean = 1.0;
        if (rawTech != null) {
            techWeights = new double[cells.size()];
            double wPopSum = 0.0;
            double totPop = 0.0;
            for (int idx = 0; idx < cells.size(); idx++) {
                H3Cell c = cells.get(idx);
                // Uncompressed empirical spatial capital gradient from technology.png (Maddison 1950 ~15-20x North-South
                // contrast while preserving exact population-weighted global mean capitalK0; uniform rasters yield 1.0).
                double w = 0.04 + 0.96 * Math.pow(Math.clamp(rawTech[idx], 0.0, 1.0), 2.0);
                techWeights[idx] = w;
                if (c != null && c.getPopulation() != null && c.getPopulation() > 0) {
                    wPopSum += c.getPopulation() * w;
                    totPop += c.getPopulation();
                }
            }
            if (totPop > 0.0 && wPopSum > 1.0e-6) {
                techPopWeightedMean = wPopSum / totPop;
            }
        }

        for (int idx = 0; idx < cells.size(); idx++) {
            H3Cell c = cells.get(idx);
            if (c == null) {
                continue;
            }
            long pop = c.getPopulation() != null ? c.getPopulation() : 0;
            double spatialScale = (techWeights != null) ? (techWeights[idx] / techPopWeightedMean) : 1.0;
            double effectiveK0 = Math.max(0.0, capitalK0 * spatialScale);
            double cellCapital = pop * effectiveK0;
            if (c.getResourceCapital() == null || c.getResourceCapital() <= 0.0) {
                c.setResourceCapital(cellCapital);
            }
            if (c.getResourceMetal() == null || c.getResourceMetal() <= 0.0) {
                c.setResourceMetal(org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(cellCapital * 0.15));
            }
            if (rawTrade != null && (c.getTradeNetwork() == null || c.getTradeNetwork() <= 0.0)) {
                c.setTradeNetwork(Math.clamp(rawTrade[idx], 0.0, 1.0) * 100.0);
            }
            double effectiveKPerCapita = pop > 0 ? (cellCapital / pop) : effectiveK0;
            if (pop > 0 && (c.getWaterResource() == null || c.getWaterResource() < 300.0)) {
                c.setWaterResource(Math.max(c.getWaterResourceOr(0.0), 500.0));
            }
            // Aligned with EnvironmentalKernel capGate (28.0 kg/cap, width 3.5) so Paleolithic bands (k_pc ~ 4-15 kg/cap)
            // never receive phantom Neolithic cereal seeding at t=0.
            double neolithicShare = SmoothMath.sigmoid(effectiveKPerCapita, 28.0, 3.5);
            double absLat = Math.abs(c.getLatitudeOr(0.0));
            double latSeasonFallback = Math.sin(Math.toRadians(Math.clamp(absLat * 2.0, 0.0, 180.0)));
            double cellSeasonality = (rawSeasonality != null) ? Math.clamp(rawSeasonality[idx], 0.0, 1.0) : latSeasonFallback;
            c.setSeasonality(cellSeasonality);
            double temp = c.getTemperatureOr(15.0);
            double rain = c.getRainfallOr(500.0);

            // Biophysical soil depth, organic carbon (Jenny / Jobbagy-Jackson + ecological raster), clay, and salinity
            boolean isWaterOrIce = c.getBiome() == Biome.OCEAN || c.getBiome() == Biome.DEEP_OCEAN
                    || c.getBiome() == Biome.GLACIER || (c.getBiome() == null && c.getElevationOr(0.0) < 0.0);
            if (isWaterOrIce) {
                c.setSoilDepth(0.0);
                c.setSoilOrganicCarbon(0.0);
                c.setSoilSalinity(0.0);
            } else {
                double water = c.getWaterResourceOr(0.0);
                double elev = Math.max(0.0, c.getElevationOr(0.0));
                double effectiveMoisture = SmoothMath.softmax(
                        rain, SmoothMath.softmin(1500.0, rain + water * 0.8, 0.02), 0.05);
                double slopeRetention = 1.0 / (1.0 + (elev / 1800.0) * (elev / 1800.0));
                double weathering = SmoothMath.sigmoid(temp, -2.0, 3.0)
                        * (effectiveMoisture / (effectiveMoisture + 250.0));
                double depthM = planetarySocScale > 0.0
                        ? Math.clamp((0.10 + 1.90 * weathering) * slopeRetention, 0.05, 2.50)
                        : (0.05 * slopeRetention);
                c.setSoilDepth(depthM);

                double planetRadiusKm = (scenario != null && scenario.getPlanetPreset() != null && scenario.getPlanetPreset().radiusKm() > 0.0)
                        ? scenario.getPlanetPreset().radiusKm()
                        : (scenario != null ? scenario.getPlanetRadiusKm() : 0.0);
                double areaKm2 = Math.max(1.0, SpatialSurfaceHelper.resolveEffectiveCellAreaKm2(c, planetRadiusKm));
                double areaScale = areaKm2 / SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2;
                // Extractable surficial clay/limestone/silicate reserve [metric tonnes] (USGS/Krausmann 2017):
                // ~5,000 t/km^2 (~0.3% of a 1 m sedimentary stratum; ~8.85 Mt per Res-4 1,770 km^2 cell),
                // preventing artificial clay exhaustion in dense industrial metropolises and arid hydraulic basins
                // while remaining a strictly finite conserved crustal stock.
                double physicalClayFloor = Math.clamp(depthM * Math.max(0.15, weathering) * 8_850_000.0 * areaScale, 125_000.0 * areaScale, 30_000_000.0 * areaScale);
                if (c.getResourceClay() == null || c.getResourceClay() < physicalClayFloor * 0.05) {
                    c.setResourceClay(physicalClayFloor);
                }

                double socNat = PreComputePhase.computeNaturalEquilibriumSoc(temp, effectiveMoisture, elev, cellSeasonality, planetarySocScale);
                double popDensityKm2 = pop / areaKm2;
                double densityTillage = 0.28 * neolithicShare * Math.tanh(popDensityKm2 / 30.0);
                double ecoDepletion = (rawEco != null)
                        ? (0.35 * neolithicShare * Math.clamp(rawEco[idx], 0.0, 1.0))
                        : densityTillage;
                double combinedDepletion = Math.clamp(0.5 * densityTillage + 0.5 * ecoDepletion, 0.0, 0.65);
                c.setSoilOrganicCarbon(Math.max(0.0, socNat * (1.0 - combinedDepletion)));

                double pet = Math.max(100.0, (temp + 10.0) * 25.0);
                // Evaporative seasonality driven directly by WorldClim Bio4 thermal seasonality
                double seasonalEvapBoost = 1.0 + 0.45 * cellSeasonality;
                double aridityExcess = Math.max(0.0, ((pet * seasonalEvapBoost) / Math.max(20.0, rain)) - 2.5);
                double salinity = Math.clamp(0.08 * Math.tanh(aridityExcess / 4.0) * (1.0 - Math.min(1.0, elev / 800.0)), 0.0, 0.25);
                c.setSoilSalinity(salinity);
            }

            // Biophysical demographic & socioeconomic observables coupled to k_pc, pathogen/climate load, and institutional raster
            double tropicalVectorBurden = SmoothMath.sigmoid(temp, 20.0, 4.0)
                    * SmoothMath.sigmoid(rain, 600.0, 250.0);
            double pathogenLoad = (rawPathogen != null) ? Math.clamp(rawPathogen[idx], 0.0, 1.0) : tropicalVectorBurden;
            double medicalShield = SmoothMath.sigmoid(effectiveKPerCapita, 8000.0, 3000.0);
            double pathogenPenaltyYears = 5.5 * pathogenLoad * (1.0 - 0.85 * medicalShield);
            double initLifespan = Math.clamp(
                    26.0 + 6.2 * Math.log1p(effectiveKPerCapita / 120.0)
                            + 22.0 * SmoothMath.sigmoid(effectiveKPerCapita, 15000.0, 4000.0)
                            - pathogenPenaltyYears,
                    20.0, 84.0);
            c.setLifespan(initLifespan);
            double initFertility = Math.clamp(
                    5.8 - 3.9 * SmoothMath.sigmoid(effectiveKPerCapita, 4500.0, 2200.0),
                    1.5, 6.2);
            c.setFertility(initFertility);
            double instBoost = (rawInst != null) ? (0.06 * Math.clamp(rawInst[idx], 0.0, 1.0) * neolithicShare) : 0.0;
            double initGini = Math.clamp(
                    0.19 + 0.25 * Math.tanh(SmoothMath.softplus(effectiveKPerCapita - 15.0, 1.0) / 260.0)
                            + 0.11 * Math.tanh(SmoothMath.softplus(effectiveKPerCapita - 550.0, 1.0) / 1200.0)
                            + instBoost,
                    0.18, 0.72);
            c.setGiniIndex(initGini);
            if (c.getBiomassLivestock() == null || c.getBiomassLivestock() <= 0.0) {
                c.setBiomassLivestock(pop > 0 ? (pop * 0.25 * neolithicShare) : 0.0);
            }
            if (c.getBiomassAgriculture() == null || c.getBiomassAgriculture() == 0.0) {
                double annualFoodNeedGJ = pop * PhysicalConstants.HUMAN_ANNUAL_METABOLIC_ENERGY_GJ;
                double initialFoodGJ = annualFoodNeedGJ * (foodReserveMonths / 12.0);
                if (c.getFoodResource() == null || c.getFoodResource() < initialFoodGJ) {
                    c.setFoodResource(initialFoodGJ);
                }
                double minNaturalBiomassTons = (effectiveKPerCapita < 500.0)
                        ? (pop * 48.0 * (1.0 - neolithicShare))
                        : 0.0;
                if (minNaturalBiomassTons > 0.0 && (c.getBiomassNatural() == null || c.getBiomassNatural() < minNaturalBiomassTons)) {
                    c.setBiomassNatural(minNaturalBiomassTons);
                }
                double minWoodReserveTons = pop * 2.0 * neolithicShare;
                if (minWoodReserveTons > 0.0 && (c.getWoodResource() == null || c.getWoodResource() < minWoodReserveTons)) {
                    c.setWoodResource(minWoodReserveTons);
                }
                double grainKgPerPerson = 620.0 * neolithicShare * (1.0 + 0.05 * SmoothMath.softplus(effectiveKPerCapita - 500.0, 200.0));
                c.setBiomassAgriculture(pop > 0 ? (pop * grainKgPerPerson) : 0.0);
            }
            // Apply physical t0 agricultural land-clearing conservation between wild canopy and tilled farmland
            // using the exact same climatic PNV equilibrium as EnvironmentalKernel (zero phantom biomass on sterile worlds).
            if (!isWaterOrIce && planetarySocScale > 0.0 && PreComputePhase.calculateMiamiNPP(temp, rain) > 0.0) {
                double pRadiusKm = (scenario != null && scenario.getPlanetPreset() != null && scenario.getPlanetPreset().radiusKm() > 0.0)
                        ? scenario.getPlanetPreset().radiusKm()
                        : (scenario != null ? scenario.getPlanetRadiusKm() : 0.0);
                long h3Idx = c.getH3Index() != null ? c.getH3Index() : 0L;
                double cellAreaKm2 = org.ether.society.model.SpatialSurfaceHelper.resolveSphericalCellAreaKm2(h3Idx, pRadiusKm);
                double pnvTonnes = org.ether.society.core.dod.EnvironmentalKernel.computePotentialNaturalBiomassTonnes(
                        temp, rain, cellAreaKm2);
                double farmers = pop * 0.65 * neolithicShare;
                double workedFrac = 0.0;
                if (farmers > 0.001) {
                    double posElev = Math.max(0.0, c.getElevationOr(0.0));
                    double elevNorm = posElev / 1800.0;
                    double slopeRetention = 1.0 / (1.0 + elevNorm * elevNorm);
                    double frostFactor = SmoothMath.sigmoid(temp, -4.0, 2.5);
                    double cellSoc = c.getSoilOrganicCarbon() != null ? Math.max(0.0, c.getSoilOrganicCarbon()) : 0.0;
                    double soilFert = cellSoc > 0.0
                            ? Math.clamp(0.35 + 0.75 * Math.tanh(cellSoc / 55.0), 0.25, 1.0)
                            : 0.65;
                    double arableFrac = Math.clamp(slopeRetention * frostFactor * (0.25 + 0.75 * soilFert), 0.02, 0.85);
                    double haPerFarmer = 0.8 + 1.8 * Math.tanh(effectiveKPerCapita / 120.0);
                    double cellHa = Math.max(1.0, cellAreaKm2 * 100.0);
                    workedFrac = Math.min(1.0, (farmers * haPerFarmer) / Math.max(1.0, cellHa * arableFrac));
                }
                double landClearingFactor = Math.clamp(1.0 - 0.85 * workedFrac, 0.15, 1.0);
                double foragerFloor = (effectiveKPerCapita < 500.0) ? (pop * 48.0 * (1.0 - neolithicShare)) : 0.0;
                c.setBiomassNatural(Math.max(pnvTonnes * landClearingFactor, foragerFloor));
            }
            if (pop > 0 && (c.getEnergyFire() == null || c.getEnergyFire() <= 0.0)) {
                double exosomaticWattsPerCap = ThermodynamicPrimeMoversEngine
                        .computeInitialExosomaticPowerWattsPerCapita(c);
                c.setEnergyFire(PhysicalUnitsHelper.wattsToGjPerYear(pop * exosomaticWattsPerCap));
            }

            c.calculateMovementFriction();
            c.updateAgePyramidFromTotal();
        }
    }
}
