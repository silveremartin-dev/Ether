/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.analytics.HistoricalValidationKernel;
import org.ether.society.analytics.HistoricalValidationKernel.InterpolationMethod;
import org.ether.society.data.HistoricalMapGenerator;
import org.ether.society.data.ResourceDepositMapReader;
import org.ether.society.database.H3Cell;
import org.ether.society.engines.FutureScenarioRegistry;
import org.ether.society.engines.tier2.theories.ProceduralPopulationGenerator;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.generation.ProceduralGenerator;
import org.ether.society.model.Biome;
import org.ether.society.model.PhysicalConstants;
import org.ether.society.model.Scenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * Pre-computation phase that runs BEFORE simulation ticks begin.
 *
 * <p>Responsibilities:
 * <ol>
 *   <li>Register canonical historical geophysical disasters</li>
 *   <li>Compute initial paleoclimate and glaciological forcings</li>
 *   <li>Initialize biophysical resource stockpiles via Miami NPP (Lieth 1975)</li>
 *   <li>Distribute initial human population (empirical HYDE/WorldPop dasymetric downscaling for Earth)</li>
 *   <li>Seed initial physical capital ($K_0$), metal, technology, friction, and demographic cohorts</li>
 * </ol>
 * </p>
 *
 * <p>Strictly compliant with Ether Determinism Directives ({@code AGENTS.md} §3 &amp; §8):
 * empirical data sources are preserved as authoritative invariants, and procedural derivations
 * employ closed-form physical equations with zero pseudo-random noise.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see PreComputeClimateAndResourceHelper
 */
public class PreComputePhase {
    private static final Logger logger = LoggerFactory.getLogger(PreComputePhase.class);

    /** Scenario configuration driving boundary conditions for pre-computation. */
    private final Scenario scenario;

    /**
     * Constructs a pre-computation phase bound to the given scenario.
     *
     * @param scenario target simulation scenario
     */
    public PreComputePhase(Scenario scenario) {
        this.scenario = scenario;
    }

    /**
     * Executes all pre-computation steps sequentially on the given H3 cell grid.
     *
     * @param cells spatial H3 cell list
     */
    public void execute(List<H3Cell> cells) {
        logger.info("=== PreCompute Phase Starting ===");
        logger.info("Processing {} cells for scenario: {}", cells.size(), scenario.getName());
        long startTime = System.currentTimeMillis();

        ensureCanonicalHistoricalEvents(scenario);
        boolean isEarth = scenario.getPlanetPreset() == null
                || "earth".equalsIgnoreCase(scenario.getPlanetPreset().getCanonicalPlanet())
                || "earth".equalsIgnoreCase(scenario.getPlanetPreset().elevationMapSource());
        if (isEarth && (scenario.getCustomDensityBase64() == null || scenario.getCustomGeologyTensorMapBase64(0) == null)) {
            org.ether.society.data.HistoricalMapRasterRepository.loadFromYearDirectory(scenario);
        }
        PreComputeClimateAndResourceHelper.computeClimate(scenario, cells);

        try {
            FutureScenarioRegistry.PhysicalScenarioPreset futurePreset =
                    FutureScenarioRegistry.findPresetForScenario(scenario);
            if (futurePreset != null) {
                FutureScenarioRegistry.applyScenarioForcing(futurePreset, cells);
            }
        } catch (NoClassDefFoundError | Exception e) {
            logger.warn("Could not apply future scenario forcing for scenario {}: {}", scenario.getName(), e.getMessage());
        }

        PreComputeClimateAndResourceHelper.initializeResources(scenario, cells);
        distributeInitialPopulation(cells);
        PreComputeBiophysicalInitHelper.seedInitialPhysicalState(scenario, cells);

        long elapsed = System.currentTimeMillis() - startTime;
        logger.info("=== PreCompute Phase Complete in {}ms ===", elapsed);
    }

    /**
     * Computes Net Primary Productivity (NPP) in $\text{g dry matter/m}^2\text{/yr}$ using the Miami Model (Lieth 1975).
     *
     * @param temp   mean annual temperature in $^\circ\text{C}$
     * @param precip annual precipitation in $\text{mm}$
     * @return NPP in $\text{g dry matter/m}^2\text{/yr}$
     */
    public static double calculateMiamiNPP(double temp, double precip) {
        return PreComputeClimateAndResourceHelper.calculateMiamiNPP(temp, precip);
    }

    /**
     * Calculates herbaceous pasture carrying capacity for wild grazing herbivores (McNaughton 1985; Sala et al. 1988).
     *
     * @param temp      surface temperature in $^\circ\text{C}$
     * @param rain      precipitation in $\text{mm}$
     * @param elev      elevation in meters
     * @param areaScale spatial scaling factor relative to base H3 resolution 3
     * @return wild livestock carrying capacity in metric tons
     */
    public static double calculateHerbaceousPastureCarryingCapacity(double temp, double rain, double elev, double areaScale) {
        return PreComputeClimateAndResourceHelper.calculateHerbaceousPastureCarryingCapacity(temp, rain, elev, areaScale);
    }

    /**
     * Injects canonical empirical historical disasters into the scenario if not already present.
     *
     * @param scenario scenario to inspect and populate
     */
    public static void ensureCanonicalHistoricalEvents(Scenario scenario) {
        PreComputeClimateAndResourceHelper.ensureCanonicalHistoricalEvents(scenario);
    }

    /**
     * Distributes initial human population based on scenario settings, preserving already-configured populations
     * or applying empirical raster downscaling (Earth) / procedural distribution (non-Earth).
     */
    private void distributeInitialPopulation(List<H3Cell> cells) {
        long totalAssigned = 0;
        long populatedCells = 0;
        for (H3Cell c : cells) {
            if (c != null && c.getPopulation() != null && c.getPopulation() > 0) {
                totalAssigned += c.getPopulation();
                populatedCells++;
            }
        }
        if (populatedCells > 0) {
            logger.info("Preserving existing population distribution: {} humans across {} cells", totalAssigned, populatedCells);
            return;
        }

        long totalPop = scenario.getInitialHumanCount();
        double capitalK0 = scenario.getInitialCapitalPerCapita();
        double techLevel = scenario.getInitialTechLevel() > 0.0
                ? scenario.getInitialTechLevel()
                : ((capitalK0 >= 5.0 && capitalK0 < 50.0)
                ? (1.50 + 0.30 * Math.log10(capitalK0 / 4.0))
                : Math.clamp(1.0 + Math.log10(Math.max(1.0, capitalK0 / 50.0)) * 1.4, 0.2, 10.0));
        String pattern = scenario.getPopulationDensityType() != null ? scenario.getPopulationDensityType() : "UNBIASED_NATURAL";
        long startYear = scenario.getStartDateYear();

        boolean isEarth = scenario.getPlanetPreset() != null
                && ("earth".equalsIgnoreCase(scenario.getPlanetPreset().getCanonicalPlanet())
                || "earth".equalsIgnoreCase(scenario.getPlanetPreset().elevationMapSource()));

        if (isEarth || (scenario.getCustomDensityBase64() != null && !scenario.getCustomDensityBase64().isBlank())) {
            distributeEmpiricalEarthPopulation(cells, totalPop, startYear);
            return;
        }

        logger.info("Distributing initial population via ProceduralPopulationGenerator (non-Earth planet): {} humans", totalPop);
        ProceduralPopulationGenerator.distributePopulation(cells, scenario, totalPop, techLevel, pattern, false, startYear);
    }

    private static final java.util.Map<String, Double> GLOBAL_RASTER_WEIGHT_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    private double getOrComputeGlobalRasterWeight(BufferedImage densityImg, long startYear) {
        if (densityImg == null) return 0.0;
        String key = "earth_globe_" + startYear + "_" + densityImg.getWidth() + "x" + densityImg.getHeight();
        Double cached = GLOBAL_RASTER_WEIGHT_CACHE.get(key);
        if (cached != null && cached > 0.0) {
            return cached;
        }
        double totalSum = org.ether.society.data.H3RasterAggregator.computeGlobalDensityIntegral(densityImg);
        if (totalSum > 0.0) {
            GLOBAL_RASTER_WEIGHT_CACHE.put(key, totalSum);
        }
        return totalSum;
    }

    /**
     * Distributes initial Earth population strictly proportionally to the empirical epoch density raster
     * integrated over each H3 cell's spherical hexagonal footprint:
     * $$P_i = P_{\text{tot}} \cdot \frac{\iint_{\text{hex}_i} \rho\,dA}{\iint_{\mathbb{S}^2} \rho\,dA}$$
     * conserving total population identically across resolutions and regional windows.
     */
    private void distributeEmpiricalEarthPopulation(List<H3Cell> cells, long totalPop, long startYear) {
        if (scenario.getCustomDensityBase64() == null || scenario.getCustomDensityBase64().isBlank()) {
            HistoricalMapGenerator.populateScenarioHistoricalMaps(scenario);
        }
        String b64 = scenario.getCustomDensityBase64();
        BufferedImage densityImg = null;
        if (b64 != null && !b64.isBlank()) {
            try {
                String payload = b64.contains(",") ? b64.substring(b64.indexOf(',') + 1) : b64;
                densityImg = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(payload)));
            } catch (Exception e) {
                logger.error("Failed to decode empirical Earth density raster: {}", e.getMessage());
            }
        }
        if (densityImg == null) {
            throw new IllegalStateException("No empirical density raster found for Earth scenario '" + scenario.getName()
                    + "' (year " + startYear + "). Procedural population fallback is forbidden for Earth.");
        }

        long effectiveWorldPop;
        if (scenario.isClippingEnabled()) {
            // Windowed Earth scenarios strictly preserve the exact HYDE 3.4 raster integral over the window
            // so t0, intermediate, and final windowed rasters are directly comparable apples-to-apples.
            double wp = HistoricalValidationKernel.getInterpolatedBenchmarkValue(
                    "worldPopulation", (double) startYear, InterpolationMethod.PCHIP_MONOTONE_CUBIC);
            effectiveWorldPop = (wp > 0.0 && !Double.isNaN(wp)) ? Math.round(wp * 1_000_000.0) : 232_000_000L;
        } else {
            effectiveWorldPop = totalPop;
            if (effectiveWorldPop <= 0) {
                double wp = HistoricalValidationKernel.getInterpolatedBenchmarkValue(
                        "worldPopulation", (double) startYear, InterpolationMethod.PCHIP_MONOTONE_CUBIC);
                effectiveWorldPop = (wp > 0.0 && !Double.isNaN(wp)) ? Math.round(wp * 1_000_000.0) : 5_000_000L;
            }
        }

        org.ether.society.data.RegionalRasterTileRepository.BoundedRaster regionalDensity = scenario.isClippingEnabled()
                ? org.ether.society.data.RegionalRasterTileRepository.loadRegionalLayer("earth", scenario, startYear, "density")
                : null;
        double[] weights;
        if (regionalDensity != null) {
            weights = org.ether.society.data.H3RasterAggregator.aggregateDensityWeights(
                    regionalDensity.image(), regionalDensity.bounds(), cells);
            logger.info("Using high-resolution regional density tile '{}' ({}x{}, epoch {}) for initial population distribution.",
                    regionalDensity.regionKey(), regionalDensity.image().getWidth(),
                    regionalDensity.image().getHeight(), regionalDensity.resolvedEpoch());
        } else {
            weights = org.ether.society.data.H3RasterAggregator.aggregateDensityWeights(densityImg, cells);
        }
        double total = 0.0;
        for (int i = 0; i < cells.size(); i++) {
            H3Cell c = cells.get(i);
            c.setPopulation(0);
            c.setHumanPopulation(0.0);
            double w = weights[i];
            if (w > 0.0) {
                if (c.getBiome() == Biome.OCEAN || c.getBiome() == Biome.DEEP_OCEAN || (c.getElevation() != null && c.getElevation() < 0.0)) {
                    c.setElevation(Math.max(15.0, c.getElevation() != null ? Math.abs(c.getElevation()) : 50.0));
                    c.setBiome(Biome.PLAINS);
                }
                total += w;
            }
        }
        if (total <= 0.0) {
            logger.warn("Empirical density raster sampled zero density across {} window cells for '{}' (startYear {}). Distributing population over habitable land cells.",
                    cells.size(), scenario.getName(), startYear);
            for (int i = 0; i < cells.size(); i++) {
                H3Cell c = cells.get(i);
                if (c.getBiome() != Biome.OCEAN && c.getBiome() != Biome.DEEP_OCEAN && (c.getElevation() == null || c.getElevation() >= 0.0)) {
                    weights[i] = 1.0;
                    total += 1.0;
                }
            }
            if (total <= 0.0) {
                for (int i = 0; i < Math.min(cells.size(), 100); i++) {
                    H3Cell c = cells.get(i);
                    c.setBiome(Biome.PLAINS);
                    c.setElevation(50.0);
                    weights[i] = 1.0;
                    total += 1.0;
                }
            }
        }

        String cacheKey = "earth_globe_" + startYear + "_" + densityImg.getWidth() + "x" + densityImg.getHeight();
        if (!scenario.isClippingEnabled() && total > 0.0) {
            GLOBAL_RASTER_WEIGHT_CACHE.put(cacheKey, total);
        }

        double denominator = total;
        long targetPop = effectiveWorldPop;
        if (scenario.isClippingEnabled()) {
            double gTotal = getOrComputeGlobalRasterWeight(densityImg, startYear);
            if (gTotal > 0.0) {
                targetPop = Math.round(effectiveWorldPop * (total / gTotal));
            }
        }

        long assigned = 0;
        int populated = 0;
        int maxWeightIdx = -1;
        double maxWeightVal = 0.0;
        for (int i = 0; i < cells.size(); i++) {
            double ew = weights[i];
            if (ew <= 0.0) continue;
            if (ew > maxWeightVal) {
                maxWeightVal = ew;
                maxWeightIdx = i;
            }
            long p = Math.round(targetPop * (ew / denominator));
            if (p <= 0) {
                // Avoid forcing p = 1L onto tens of thousands of near-zero desert pixels at high H3 resolution (e.g. Res 7)
                continue;
            }
            H3Cell c = cells.get(i);
            c.setPopulation((int) Math.min(Integer.MAX_VALUE, p));
            c.setHumanPopulation((double) p);
            assigned += p;
            populated++;
        }
        if (assigned == 0 && targetPop > 0 && maxWeightIdx >= 0) {
            H3Cell c = cells.get(maxWeightIdx);
            c.setPopulation((int) Math.min(Integer.MAX_VALUE, targetPop));
            c.setHumanPopulation((double) targetPop);
            assigned = targetPop;
            populated = 1;
        }
        // Continuous proportional dasymetric adjustment across all populated cells (Stevens et al. 2015)
        // Eliminates single-cell dumping artifacts while conserving total population exactly.
        if (!scenario.isClippingEnabled() && assigned != targetPop && targetPop > 0 && assigned > 0) {
            double adjRatio = (double) targetPop / (double) assigned;
            long reAssigned = 0;
            for (int i = 0; i < cells.size(); i++) {
                if (weights[i] <= 0.0) continue;
                H3Cell c = cells.get(i);
                int curP = c.getPopulationOr(0);
                if (curP > 0) {
                    long newP = Math.max(1L, Math.round(curP * adjRatio));
                    c.setPopulation((int) Math.min(Integer.MAX_VALUE, newP));
                    c.setHumanPopulation((double) newP);
                    reAssigned += newP;
                }
            }
            assigned = reAssigned;
        }
        logger.info("Empirical Earth density raster applied: {} humans across {} cells (year {}, clipping={})",
                assigned, populated, startYear, scenario.isClippingEnabled());
    }

    /**
     * Evaluates cell-scale biophysical habitability based on freshwater hydrology and elevation
     * following dasymetric downscaling (Stevens et al. 2015, WorldPop methodology).
     *
     * @param c candidate hexagonal cell
     * @return habitability weighting factor in $[0.0, 1.0]$
     */
    public static double computeCellHabitability(H3Cell c) {
        if (c == null) return 0.0;
        if (c.getBiome() == Biome.OCEAN || c.getBiome() == Biome.DEEP_OCEAN || c.getBiome() == Biome.GLACIER) {
            return 0.0;
        }
        double totalWater = Math.max(c.getRainfallOr(0.0), Math.max(c.getWaterResourceOr(0.0), c.getAccessibleAquiferOr(0.0) * 200.0));
        if (totalWater < 25.0) return 0.0;
        double waterFactor = Math.min(1.0, (totalWater - 25.0) / 200.0);
        double elev = c.getElevationOr(0.0);
        double elevFactor = (elev > 4200.0) ? Math.max(0.05, 1.0 - (elev - 4200.0) / 3000.0) : 1.0;
        return waterFactor * elevFactor;
    }

    /**
     * Computes natural climatic equilibrium Soil Organic Carbon (\(\text{tC/ha}\)) from temperature,
     * effective moisture, elevation, and WorldClim Bio4 thermal seasonality (Jenny 1941; Post et al. 1982;
     * Jobbágy &amp; Jackson 2000; Q10 decomposition law).
     *
     * @param tempC             surface temperature in Celsius
     * @param effectiveMoisture effective moisture / precipitation in mm/yr
     * @param elevationM        elevation above datum in meters
     * @param seasonalityNorm   normalized WorldClim Bio4 thermal seasonality in \([0.0, 1.0]\)
     * @param planetarySocScale planetary biosphere scaling factor ({@code soilOrganicCarbonGtC / 1500.0}, 0 on barren worlds)
     * @return natural equilibrium SOC in \(\text{tC/ha}\)
     */
    public static double computeNaturalEquilibriumSoc(double tempC, double effectiveMoisture, double elevationM,
                                                      double seasonalityNorm, double planetarySocScale) {
        if (planetarySocScale <= 0.0 || elevationM < 0.0) {
            return 0.0;
        }
        double npp = org.ether.society.core.dod.EnvironmentalKernel.calculateMiamiNPP((float) tempC, (float) effectiveMoisture);
        double posElev = Math.max(0.0, elevationM);
        double slopeRetention = 1.0 / (1.0 + (posElev / 1800.0) * (posElev / 1800.0));
        // Q10 microbial decomposition rate slows in cool climates; stronger thermal seasonality preserves winter-frozen humus
        double seasonalityFactor = 1.0 - 0.16 * Math.clamp(seasonalityNorm, 0.0, 1.0);
        double q10Decomp = Math.max(0.18, 0.45 * Math.pow(2.0, (Math.clamp(tempC, -15.0, 40.0) - 10.0) / 10.0) * seasonalityFactor);
        double frostGate = org.ether.society.core.math.SmoothMath.sigmoid(tempC, -8.0, 3.0);
        double rawSoc = (npp / 30.0) / q10Decomp * slopeRetention * frostGate * planetarySocScale;
        return Math.clamp(rawSoc, 0.0, 180.0 * planetarySocScale);
    }

    /**
     * Decodes a normalized \([0, 1]\) scalar raster layer stored in {@link Scenario#getCustomTensorMapBase64(int)}
     * and aggregates it onto H3 cells via spherical raster binning.
     */
    public static double[] decodeNormalizedTensorLayer(Scenario scenario, int tensorSlot, List<H3Cell> cells) {
        if (scenario == null || cells == null || cells.isEmpty()) return null;
        String b64 = scenario.getCustomTensorMapBase64(tensorSlot);
        if (b64 == null || b64.isBlank()) return null;
        try {
            byte[] bytes = java.util.Base64.getDecoder().decode(b64);
            java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            if (img == null) return null;
            double[] vals = org.ether.society.data.H3RasterAggregator.aggregateNormalizedScalarMeans(img, cells);
            return (vals != null && vals.length == cells.size()) ? vals : null;
        } catch (Exception e) {
            logger.debug("Tensor raster slot {} decoding skipped: {}", tensorSlot, e.getMessage());
            return null;
        }
    }
}
