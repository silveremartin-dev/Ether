/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.telemetry;

import org.ether.society.analytics.CliodynamicFormulasRegistry;
import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.StatisticsKernel;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.model.PhysicalConstants;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;
import org.ether.society.database.H3CellPhysicsAndStateHelper;
import org.ether.society.database.Polity;
import org.ether.society.model.Biome;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable, pre-compiled Directed Acyclic Graph (DAG) evaluation plan for live and snapshot telemetry.
 *
 * <p>Executes a minimal bitmasked single $O(N)$ fused reduction over {@link WorldBuffer} only for
 * cellular arrays transitively required by the active {@link TelemetrySubscription}, followed by
 * single-pass topological memoization of shared intermediates (e.g., total population, captured
 * power, built capital, Garrett-Lotka $\Phi_{\text{exergy}}$) so evaluating all canonical metrics
 * never redundantly scans arrays or invokes unrequested {@link StatisticsKernel} operations.</p>
 *
 * <p>Strictly honors {@code AGENTS.md} §10: computes all indicators exclusively from conserved
 * cellular observables without calendar-year leakage or synthetic benchmark injection.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see TelemetryAstCompiler
 * @see TelemetrySubscription
 */
public final class CompiledTelemetryPlan {

    /** Bitmask flags governing which minimal array slices are visited in the fused O(N) pass. */
    public static final int MASK_POP_FOOD_WATER   = 1 << 0;
    public static final int MASK_ENERGY_CAPITAL   = 1 << 1;
    public static final int MASK_ENV_BIOME_SOIL   = 1 << 2;
    public static final int MASK_URBAN_POP_WEIGHT = 1 << 3;
    public static final int MASK_STAT_GINI        = 1 << 4;
    public static final int MASK_STAT_GDP         = 1 << 5;
    public static final int MASK_STAT_LIFE_EXP    = 1 << 6;
    public static final int MASK_STAT_FERTILITY   = 1 << 7;
    public static final int MASK_STAT_DENSITY_BIN = 1 << 8;
    public static final int MASK_AGENT_DEMO       = 1 << 9;
    public static final int MASK_AGE_PYRAMID      = 1 << 10;
    public static final int MASK_POLITIES         = 1 << 11;

    /** Shared zero-overhead plan when nothing is subscribed. */
    public static final CompiledTelemetryPlan NO_OP = new CompiledTelemetryPlan(
            TelemetrySubscription.NONE,
            List.of(),
            0);

    private final TelemetrySubscription subscription;
    private final List<String> topologicalOrder;
    private final int inputMask;

    CompiledTelemetryPlan(TelemetrySubscription subscription,
                          List<String> topologicalOrder,
                          int inputMask) {
        this.subscription = subscription != null ? subscription : TelemetrySubscription.NONE;
        this.topologicalOrder = topologicalOrder != null ? Collections.unmodifiableList(topologicalOrder) : List.of();
        this.inputMask = inputMask;
    }

    /** @return {@code true} when this plan has zero metrics, zero spatial queries, and unsubscribed cultural matrix */
    public boolean isNoOp() {
        return topologicalOrder.isEmpty() && subscription.getSpatialQueries().isEmpty()
                && !subscription.isCulturalMatrixSubscribed();
    }

    /** @return compiled input requirement bitmask for diagnostics and unit verification */
    public int getInputMask() {
        return inputMask;
    }

    /** @return topological DAG evaluation sequence of canonical node IDs */
    public List<String> getTopologicalOrder() {
        return topologicalOrder;
    }

    public TelemetrySubscription getSubscription() {
        return subscription;
    }

    /**
     * Executes this compiled telemetry plan against live simulation state or reconstructed snapshot buffers.
     *
     * @param world             world SoA buffer
     * @param agents            optional cohort agent buffer (nullable during post-hoc cell snapshot extraction)
     * @param cells             optional H3 cell list (used for 2D raster/zonal spatial queries and fallback)
     * @param nations           optional polity registry
     * @param statsKernel       statistics reduction kernel
     * @param tick              tick index
     * @param year              simulation calendar year
     * @param initialPopulation initial scenario population $N_0$ (for survival ratio, $\le 0$ falls back to current $N$)
     * @param t0Co2Ppm          initial atmospheric $\text{CO}_2$ baseline in ppm (defaults to 280.0 if $\le 0$)
     * @param elapsedYears      elapsed simulated years since $t_0$
     * @param engineTps         live simulation steps per second (or 0.0 offline)
     * @return immutable evaluated telemetry snapshot
     */
    public TelemetryEvaluationResult execute(
            WorldBuffer world,
            AgentBuffer agents,
            List<H3Cell> cells,
            List<Polity> nations,
            StatisticsKernel statsKernel,
            long tick,
            long year,
            long initialPopulation,
            double t0Co2Ppm,
            double elapsedYears,
            double engineTps) {
        return execute(world, agents, cells, nations, statsKernel, tick, year,
                initialPopulation, t0Co2Ppm, elapsedYears, engineTps, 100.0);
    }

    public TelemetryEvaluationResult execute(
            WorldBuffer world,
            AgentBuffer agents,
            List<H3Cell> cells,
            List<Polity> nations,
            StatisticsKernel statsKernel,
            long tick,
            long year,
            long initialPopulation,
            double t0Co2Ppm,
            double elapsedYears,
            double engineTps,
            double initialInformationPerCapita) {
        if (isNoOp() || (world == null && inputMask != 0)) {
            return TelemetryEvaluationResult.EMPTY;
        }

        // -----------------------------------------------------------------
        // 1. Single Fused O(N) WorldBuffer Pass (Bitmasked to active arrays)
        // -----------------------------------------------------------------
        final int n = world != null ? world.getCapacity() : 0;
        final boolean needPopFoodWater = (inputMask & (MASK_POP_FOOD_WATER | MASK_ENERGY_CAPITAL | MASK_URBAN_POP_WEIGHT | MASK_ENV_BIOME_SOIL)) != 0;
        final boolean needEnergyCap    = (inputMask & MASK_ENERGY_CAPITAL) != 0;
        final boolean needEnvSoil      = (inputMask & MASK_ENV_BIOME_SOIL) != 0;
        final boolean needUrban        = (inputMask & MASK_URBAN_POP_WEIGHT) != 0;

        float[] humanPopulation = needPopFoodWater ? world.getHumanPopulation() : null;
        float[] foodArr      = needPopFoodWater ? world.getFoodResource() : null;
        float[] waterArr     = needPopFoodWater ? world.getWaterResource() : null;
        float[] aquiferArr   = needPopFoodWater ? world.getFreshwaterAquifer() : null;
        float[] bioNatArr    = (needPopFoodWater || needEnvSoil) ? world.getBiomassNatural() : null;
        float[] baseBioNatArr = needPopFoodWater ? world.getBaselineBiomassNatural() : null;
        float[] bioAgrArr    = needPopFoodWater ? world.getBiomassAgriculture() : null;
        float[] bioLivArr    = needPopFoodWater ? world.getBiomassLivestock() : null;

        float[] capArr       = (needEnergyCap || needUrban) ? world.getResourceCapital() : null;
        float[] metalArr     = needEnergyCap ? world.getMetalResource() : null;
        float[] coalArr      = needEnergyCap ? world.getResourceCoal() : null;
        float[] oilArr       = needEnergyCap ? world.getResourceOil() : null;
        float[] gasArr       = needEnergyCap ? world.getResourceGas() : null;
        float[] uraniumArr   = needEnergyCap ? world.getResourceUranium() : null;
        float[] fossilArr    = needEnergyCap ? world.getFossilEnergyFlux() : null;
        float[] fireArr      = needEnergyCap ? world.getEnergyFire() : null;
        float[] windArr      = needEnergyCap ? world.getEnergyWind() : null;
        float[] solarArr     = needEnergyCap ? world.getEnergySolar() : null;
        float[] foodEArr     = needEnergyCap ? world.getEnergyFoodConsumed() : null;

        float[] tempArr      = needEnvSoil ? world.getTemperature() : null;
        float[] baseTempArr  = needEnvSoil ? world.getBaselineTemperature() : null;
        float[] elevArr      = needEnvSoil ? world.getElevation() : null;
        float[] soilDepArr   = needEnvSoil ? world.getSoilDepth() : null;
        float[] soilOrgArr   = needEnvSoil ? world.getSoilOrganicCarbon() : null;
        byte[] biomesArr     = needEnvSoil ? world.getBiomes() : null;
        float[] fertArr      = (inputMask & MASK_STAT_FERTILITY) != 0 ? world.getFertility() : null;
        float[] lifeArr      = (inputMask & MASK_STAT_LIFE_EXP) != 0 ? world.getLifespan() : null;

        double popSum = 0.0;
        double foodSum = 0.0;
        double edibleCaloricSum = 0.0;
        double waterSum = 0.0;
        double bioNatSum = 0.0;
        double baselineBioNatSum = 0.0;
        double curBioNatForBaselineSum = 0.0;
        double bioAgrSum = 0.0;
        double bioLivSum = 0.0;
        double builtCapSum = 0.0;
        double totalWatts = 0.0;
        double totalFossilGJ = 0.0;
        double totalPrimaryGJ = 0.0;
        double currentNonRenRes = 0.0;
        double landTempSum = 0.0;
        double landTempAnomalySum = 0.0;
        int landTempAnomalyCount = 0;
        int landCellCount = 0;
        int populatedCount = 0;
        double urbanPop = 0.0;
        double weightedFertility = 0.0;
        double weightedLifespan = 0.0;
        double weightedSoilOrg = 0.0;
        int arableCells = 0;
        double weightedSoilErosionLoss = 0.0;
        double soilErosionWeight = 0.0;
        float[] humanCapArr = world.getHumanCapital();
        double weightedHumanCapital = 0.0;
        float[] commFluxArr = world.getCommercialFluxVolume();
        float[] metalFluxArr = world.getMetalExtractionFlux();
        float[] usefulWorkArr = world.getUsefulWorkFlux();
        float[] realWageArr = world.getRealWageBasket();
        float[] netEroiArr = world.getNetEroi();
        float[] psiConvArr = world.getConverterPowerDensity();
        float[] edgeCondArr = world.getEdgeConductance();
        float[] infoLogArr = world.getInformationBitsLog();
        double totalCommercialFlux = 0.0;
        double totalMetalExtractionTonnesYr = 0.0;
        double totalUsefulWorkGJ = 0.0;
        double weightedRealWage = 0.0;
        double realWagePopWeight = 0.0;
        double weightedNetEroi = 0.0;
        double netEroiPopWeight = 0.0;
        double weightedPsiConv = 0.0;
        double psiConvPopWeight = 0.0;
        double weightedInfoLog = 0.0;
        double infoLogPopWeight = 0.0;
        double frontierInfoLogNum = 0.0;
        double frontierInfoLogDen = 0.0;
        double maritimeCondSum = 0.0;
        int maritimeCondCount = 0;

        double cellAreaKm2 = org.ether.society.model.SpatialSurfaceHelper.resolveMeanCellAreaKm2(world);

        if (n > 0 && (needPopFoodWater || needEnergyCap || needEnvSoil || fertArr != null || lifeArr != null)) {
            boolean needEdibleCaloric = needPopFoodWater || (inputMask & MASK_STAT_LIFE_EXP) != 0;
            for (int i = 0; i < n; i++) {
                float p = (humanPopulation != null) ? humanPopulation[i] : 0.0f;
                if (Float.isNaN(p) || p < 0.0f) p = 0.0f;

                if (p > 0.0f) {
                    popSum += p;
                    populatedCount++;
                    if (needEdibleCaloric) {
                        edibleCaloricSum += org.ether.society.core.dod.WorldBufferComponentAdapter
                                .computeAvailableEdibleCaloricGJ(world, i);
                    }
                    double powerW = (needEnergyCap || needUrban) ? world.computeCellPowerWattsPerCapita(i) : 0.0;
                    if (needEnergyCap) {
                        totalWatts += (double) p * powerW;
                    }
                    if (fertArr != null && fertArr[i] > 0.0f && !Float.isNaN(fertArr[i])) {
                        weightedFertility += p * fertArr[i];
                    }
                    if (lifeArr != null && lifeArr[i] > 0.0f && !Float.isNaN(lifeArr[i])) {
                        weightedLifespan += p * lifeArr[i];
                    }
                    if (humanCapArr != null && i < humanCapArr.length && humanCapArr[i] > 0.0f && !Float.isNaN(humanCapArr[i])) {
                        weightedHumanCapital += p * humanCapArr[i];
                    }
                    if (realWageArr != null && i < realWageArr.length && realWageArr[i] > 0.0f && !Float.isNaN(realWageArr[i])) {
                        weightedRealWage += p * realWageArr[i];
                        realWagePopWeight += p;
                    }
                    if (netEroiArr != null && i < netEroiArr.length && netEroiArr[i] > 0.0f && !Float.isNaN(netEroiArr[i])) {
                        weightedNetEroi += p * netEroiArr[i];
                        netEroiPopWeight += p;
                    }
                    if (psiConvArr != null && i < psiConvArr.length && psiConvArr[i] > 0.0f && !Float.isNaN(psiConvArr[i])) {
                        weightedPsiConv += p * psiConvArr[i];
                        psiConvPopWeight += p;
                    }
                    if (infoLogArr != null && i < infoLogArr.length && infoLogArr[i] > 0.0f && !Float.isNaN(infoLogArr[i])) {
                        double li = infoLogArr[i];
                        weightedInfoLog += p * li;
                        infoLogPopWeight += p;
                        // C^infty Boltzmann population-weighted frontier hub estimator (zero binary cliff, exact on 1-cell worlds)
                        double boltzW = (double) p * Math.exp(Math.min(20.0, 1.5 * li));
                        frontierInfoLogNum += boltzW * li;
                        frontierInfoLogDen += boltzW;
                    }
                    if (edgeCondArr != null && (i * 6 + 5) < edgeCondArr.length) {
                        int eb = i * 6;
                        for (int d = 0; d < 6; d++) {
                            float g = edgeCondArr[eb + d];
                            if (g > 0.05f && !Float.isNaN(g)) {
                                maritimeCondSum += g;
                                maritimeCondCount++;
                            }
                        }
                    }
                    if (needUrban) {
                        float cellCap = (capArr != null && capArr[i] > 0.0f) ? capArr[i] : 0.0f;
                        float kpc = cellCap / p;

                        // Urban nucleation: shared Bairoch (1988) & de Vries (1984) cellular evaluation
                        double cellUrbanFraction = org.ether.society.core.metrics.DemographicMetricsHelper
                                .computeCellUrbanFraction(p, kpc, powerW, world.getCellAreaKm2(i));
                        urbanPop += p * cellUrbanFraction;
                    }
                }

                if (foodArr != null && foodArr[i] > 0.0f) foodSum += foodArr[i];
                if (waterArr != null && waterArr[i] > 0.0f) waterSum += waterArr[i];
                if (aquiferArr != null && aquiferArr[i] > 0.0f) waterSum += aquiferArr[i];
                if (bioNatArr != null && bioNatArr[i] > 0.0f) bioNatSum += bioNatArr[i];
                if (bioNatArr != null) {
                    boolean isOceanBio = biomesArr != null && (biomesArr[i] == Biome.OCEAN.ordinal() || biomesArr[i] == Biome.DEEP_OCEAN.ordinal());
                    boolean isLandBio = !isOceanBio && (elevArr == null || elevArr[i] >= 0.0f);
                    if (isLandBio && tempArr != null && !Float.isNaN(tempArr[i])) {
                        float[] rainArrBio = world.getRainfall();
                        double cellRainBio = (rainArrBio != null && i < rainArrBio.length) ? Math.max(0.0, rainArrBio[i]) : 500.0;
                        double pnvTonnes = org.ether.society.core.dod.EnvironmentalKernel.computePotentialNaturalBiomassTonnes(
                                tempArr[i], cellRainBio, world.getCellAreaKm2(i));
                        if (pnvTonnes > 0.0) {
                            baselineBioNatSum += pnvTonnes;
                            curBioNatForBaselineSum += Math.min(pnvTonnes, Math.max(0.0, bioNatArr[i]));
                        }
                    } else if (baseBioNatArr != null) {
                        float b0 = baseBioNatArr[i];
                        if (!Float.isNaN(b0) && b0 > 0.0f) {
                            baselineBioNatSum += b0;
                            curBioNatForBaselineSum += Math.max(0.0, bioNatArr[i]);
                        }
                    }
                }
                if (bioAgrArr != null && bioAgrArr[i] > 0.0f) bioAgrSum += bioAgrArr[i];
                if (bioLivArr != null && bioLivArr[i] > 0.0f) bioLivSum += bioLivArr[i];

                if (capArr != null && capArr[i] > 0.0f && !Float.isNaN(capArr[i])) {
                    builtCapSum += capArr[i];
                }
                if (commFluxArr != null && i < commFluxArr.length && commFluxArr[i] > 0.0f && !Float.isNaN(commFluxArr[i])) {
                    totalCommercialFlux += commFluxArr[i];
                }
                if (metalFluxArr != null && i < metalFluxArr.length && metalFluxArr[i] > 0.0f && !Float.isNaN(metalFluxArr[i])) {
                    totalMetalExtractionTonnesYr += metalFluxArr[i];
                }
                if (usefulWorkArr != null && i < usefulWorkArr.length && usefulWorkArr[i] > 0.0f && !Float.isNaN(usefulWorkArr[i])) {
                    totalUsefulWorkGJ += usefulWorkArr[i];
                }
                if (needEnergyCap) {
                    if (metalArr != null && metalArr[i] > 0.0f) currentNonRenRes += metalArr[i];
                    if (coalArr != null && coalArr[i] > 0.0f) currentNonRenRes += coalArr[i];
                    if (oilArr != null && oilArr[i] > 0.0f) currentNonRenRes += oilArr[i];
                    if (gasArr != null && gasArr[i] > 0.0f) currentNonRenRes += gasArr[i];
                    if (uraniumArr != null && uraniumArr[i] > 0.0f) currentNonRenRes += uraniumArr[i];
                    if (fossilArr != null && fireArr != null) {
                        double f = Math.max(0.0, fossilArr[i]);
                        double tot = Math.max(0.0, fireArr[i])
                                + (windArr != null ? Math.max(0.0, windArr[i]) : 0.0)
                                + (solarArr != null ? Math.max(0.0, solarArr[i]) : 0.0)
                                + (foodEArr != null ? Math.max(0.0, foodEArr[i]) : 0.0);
                        totalFossilGJ += f;
                        totalPrimaryGJ += Math.max(tot, f);
                    }
                }
                if (needEnvSoil) {
                    boolean isOcean = biomesArr != null && (biomesArr[i] == Biome.OCEAN.ordinal() || biomesArr[i] == Biome.DEEP_OCEAN.ordinal());
                    if (!isOcean && elevArr != null && elevArr[i] >= 0.0f) {
                        landCellCount++;
                        if (tempArr != null && !Float.isNaN(tempArr[i])) {
                            landTempSum += tempArr[i];
                            if (baseTempArr != null && i < baseTempArr.length && !Float.isNaN(baseTempArr[i])) {
                                landTempAnomalySum += (tempArr[i] - baseTempArr[i]);
                                landTempAnomalyCount++;
                            }
                        }
                        if (soilDepArr != null && soilDepArr[i] > 0.05f && soilOrgArr != null && !Float.isNaN(soilOrgArr[i])) {
                            weightedSoilOrg += soilOrgArr[i];
                            arableCells++;
                        }
                        if (soilOrgArr != null && !Float.isNaN(soilOrgArr[i])) {
                            double wEros = (humanPopulation != null ? Math.max(0.0, humanPopulation[i]) : 0.0)
                                    + (bioAgrArr != null ? org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(Math.max(0.0, bioAgrArr[i])) : 0.0);
                            if (wEros > 0.01) {
                                double cellTemp = (tempArr != null && !Float.isNaN(tempArr[i])) ? tempArr[i] : 15.0;
                                float[] rainArr = world.getRainfall();
                                double cellRain = (rainArr != null && i < rainArr.length) ? rainArr[i] : 500.0;
                                double cellWater = (waterArr != null && i < waterArr.length) ? waterArr[i] : 0.0;
                                double effMoist = org.ether.society.core.math.SmoothMath.softmax(
                                        cellRain, org.ether.society.core.math.SmoothMath.softmin(1500.0, cellRain + cellWater * 0.8, 0.02), 0.05);
                                double rawLat = world.getLatitude(i);
                                double absLat = Double.isFinite(rawLat) ? Math.abs(rawLat) : 30.0;
                                double cellSeason = (cells != null && i < cells.size() && cells.get(i) != null && cells.get(i).getSeasonality() != null)
                                        ? cells.get(i).getSeasonality()
                                        : Math.sin(Math.toRadians(Math.clamp(absLat * 2.0, 0.0, 180.0)));
                                double socNat = org.ether.society.core.PreComputePhase.computeNaturalEquilibriumSoc(
                                        cellTemp, effMoist, elevArr[i], cellSeason, 1.0);
                                double refSoc = Math.max(10.0, socNat);
                                double cellLossPct = Math.clamp((1.0 - (Math.max(0.0, soilOrgArr[i]) / refSoc)) * 100.0, 0.0, 75.0);
                                weightedSoilErosionLoss += wEros * cellLossPct;
                                soilErosionWeight += wEros;
                            }
                        }
                    }
                }
            }
        }

        // -----------------------------------------------------------------
        // 2. Conditional StatisticsKernel & Secondary Buffer Passes
        // -----------------------------------------------------------------
        StatisticsKernel sk = statsKernel != null ? statsKernel : new StatisticsKernel();
        long totalPopLong = Math.round(popSum);
        double energyCapturedMw = totalWatts / 1.0e6;
        double effectiveFoodSum = Math.max(foodSum, edibleCaloricSum);
        double foodPerCapita = totalPopLong > 0 ? effectiveFoodSum / popSum : 0.0;
        double foodSat = (float) Math.min(1.0, foodPerCapita > 0.0
                ? foodPerCapita / org.ether.society.model.PhysicalConstants.HUMAN_ANNUAL_METABOLIC_ENERGY_GJ
                : 1.0);

        float gini = 0.0f;
        if ((inputMask & MASK_STAT_GINI) != 0 && capArr != null && humanPopulation != null) {
            gini = sk.calculateGini(capArr, humanPopulation);
        }

        float gdp = 0.0f;
        if ((inputMask & MASK_STAT_GDP) != 0 && capArr != null && humanPopulation != null) {
            gdp = sk.calculateGDP(capArr, humanPopulation, totalWatts);
        }

        float lifeExp = 30.0f;
        if ((inputMask & MASK_STAT_LIFE_EXP) != 0) {
            if (popSum > 0 && weightedLifespan > 0.0 && lifeArr != null) {
                lifeExp = (float) Math.clamp(weightedLifespan / popSum, 15.0, 86.0);
            } else {
                lifeExp = sk.calculateLifeExpectancy(world, (float) foodSat);
            }
        }

        float fertility = 4.5f;
        if ((inputMask & MASK_STAT_FERTILITY) != 0) {
            if (agents != null && agents.getCapacity() > 0) {
                fertility = sk.calculateFertilityRate(agents.getBirths(), agents.getMass(), agents.getActiveSlotLimit());
            } else if (popSum > 0 && weightedFertility > 0.0) {
                fertility = (float) Math.clamp(weightedFertility / popSum, 1.1, 7.5);
            }
        }

        int[] densityBins = new int[0];
        if ((inputMask & MASK_STAT_DENSITY_BIN) != 0 && humanPopulation != null) {
            densityBins = sk.calculateDistribution(humanPopulation, 20, 1000.0f);
        }

        int[] agePyramid = new int[0];
        if ((inputMask & MASK_AGE_PYRAMID) != 0) {
            agePyramid = new int[7];
            if (agents != null && agents.getCapacity() > 0) {
                float[] ages = agents.getAge();
                float[] masses = agents.getMass();
                int[] hexIds = agents.getHexIds();
                int acap = agents.getActiveSlotLimit();
                for (int i = 0; i < acap; i++) {
                    if (hexIds[i] < 0) continue;
                    int b = Math.min(6, Math.max(0, (int) (ages[i] / 12.0f)));
                    agePyramid[b] += Math.max(0, Math.round(masses[i]));
                }
            } else if (totalPopLong > 0) {
                double[] weights = {0.26, 0.22, 0.18, 0.14, 0.10, 0.06, 0.04};
                for (int i = 0; i < 7; i++) agePyramid[i] = (int) Math.round(totalPopLong * weights[i]);
            }
        }

        double agentBirthRate = 0.0;
        double agentDeathRate = 0.0;
        if ((inputMask & MASK_AGENT_DEMO) != 0 && agents != null && agents.getCapacity() > 0) {
            float[] b = agents.getBirths();
            float[] d = agents.getDeaths();
            float[] m = agents.getMass();
            int[] h = agents.getHexIds();
            double sumM = 0.0, sumB = 0.0, sumD = 0.0;
            int activeLimit = agents.getActiveSlotLimit();
            for (int i = 0; i < activeLimit; i++) {
                if (h[i] >= 0 && m[i] > 0.0f) {
                    sumM += m[i];
                    sumB += b[i];
                    sumD += d[i];
                }
            }
            if (sumM > 0.0) {
                agentBirthRate = sumB / sumM;
                agentDeathRate = sumD / sumM;
            }
        }

        int cityStatesCount = 0;
        double avgAsabiyyahPct = 70.0;
        double meanPolityInstab = 15.0;
        double meanEliteOverprodPolity = 1.0;
        double totalSovereignDebtGJ = 0.0;
        long largestUnitSize = 0L;
        int maxHierarchy = 1;
        if ((inputMask & MASK_POLITIES) != 0 && nations != null && !nations.isEmpty()) {
            double asaSum = 0.0;
            double instSum = 0.0;
            double eliSum = 0.0;
            double popWeightSum = 0.0;
            for (Polity p : nations) {
                long tp = p.getTotalPopulation(world);
                if (tp > largestUnitSize) largestUnitSize = tp;
                int terrSize = p.getTerritoryBufferIndices().length > 0
                        ? p.getTerritoryBufferIndices().length
                        : (p.getTerritory() != null ? p.getTerritory().size() : 0);
                if (terrSize <= 3 && tp >= 5000) {
                    cityStatesCount++;
                }
                int hLvl = (int) Math.clamp(1 + Math.log10(Math.max(10.0, tp) / 1000.0), 1, 6);
                if (hLvl > maxHierarchy) maxHierarchy = hLvl;
                // Population-weighted aggregation prevents newly nucleated micro-polities from diluting major empires
                double w = Math.max(1.0, (double) tp);
                asaSum += p.getAsabiyyah() * w;
                instSum += p.getPoliticalInstability() * w;
                eliSum += p.getEliteOverproduction() * w;
                totalSovereignDebtGJ += Math.max(0.0, p.getSovereignDebtGJ());
                popWeightSum += w;
            }
            if (popWeightSum > 0.0) {
                avgAsabiyyahPct = Math.clamp((asaSum / popWeightSum) * 100.0, 0.0, 100.0);
                meanPolityInstab = Math.clamp((instSum / popWeightSum) * 100.0, 0.0, 100.0);
                meanEliteOverprodPolity = Math.clamp(eliSum / popWeightSum, 0.0, 4.5);
            }
        }

        // -----------------------------------------------------------------
        // 3. Memoized DAG Intermediate & Metric Evaluation (Zero Recompute)
        // -----------------------------------------------------------------
        double physicalSoilErosionPct = soilErosionWeight > 0.0
                ? Math.clamp(weightedSoilErosionLoss / soilErosionWeight, 0.0, 75.0)
                : -1.0;

        double meanHumanCapitalYears = (popSum > 0.0 && weightedHumanCapital > 0.0)
                ? Math.clamp(weightedHumanCapital / popSum, 0.0, 18.0)
                : 0.0;
        // Guard t0 cold-start (elapsedYears <= 0.05) before ActivityAllocationKernel populates realWageBasket & netEroi
        double meanRealWageBasket = (realWagePopWeight > 1.0 && totalUsefulWorkGJ > 1.0e-3 && elapsedYears > 0.05)
                ? weightedRealWage / realWagePopWeight
                : -1.0;
        double meanNetEroi = (netEroiPopWeight > 1.0 && totalUsefulWorkGJ > 1.0e-3 && elapsedYears > 0.05)
                ? weightedNetEroi / netEroiPopWeight
                : -1.0;

        double liveGlobalCo2Ppm = world.getGlobalCo2Ppm();
        double liveGreenhouseDeltaTC = world.getGlobalGreenhouseDeltaTC();
        boolean hasLiveTempAnomaly = landTempAnomalyCount > 0 && elapsedYears > 0.05;
        double meanLandTempAnomalyC = landTempAnomalyCount > 0 ? (landTempAnomalySum / landTempAnomalyCount) : 0.0;
        double meanConverterPsiConv = (psiConvPopWeight > 1.0 && totalUsefulWorkGJ > 1.0e-3)
                ? (weightedPsiConv / psiConvPopWeight) : -1.0;
        double meanMaritimeConductance = (maritimeCondCount > 0 && totalUsefulWorkGJ > 1.0e-3)
                ? (maritimeCondSum / maritimeCondCount) : -1.0;
        double meanInformationBitsLog = (infoLogPopWeight > 1.0)
                ? (weightedInfoLog / infoLogPopWeight) : 0.0;
        double resolvedFrontierInfoLog = (frontierInfoLogDen > 1.0e-9)
                ? (frontierInfoLogNum / frontierInfoLogDen)
                : meanInformationBitsLog;

        TelemetryEvaluationContext ctx = new TelemetryEvaluationContext(
                n, popSum, totalPopLong, foodSum, foodPerCapita, waterSum,
                bioNatSum, bioAgrSum, bioLivSum, builtCapSum, energyCapturedMw,
                currentNonRenRes, landCellCount, landTempSum, populatedCount, urbanPop,
                weightedSoilOrg, arableCells, physicalSoilErosionPct, gini, gdp, lifeExp, fertility,
                agentBirthRate, agentDeathRate, nations != null ? nations.size() : 0,
                cityStatesCount, avgAsabiyyahPct, meanPolityInstab, meanEliteOverprodPolity,
                largestUnitSize, maxHierarchy, initialPopulation, t0Co2Ppm, elapsedYears, engineTps,
                year, initialInformationPerCapita, cellAreaKm2,
                totalFossilGJ, totalPrimaryGJ, baselineBioNatSum, curBioNatForBaselineSum,
                meanHumanCapitalYears, totalCommercialFlux, totalMetalExtractionTonnesYr,
                totalUsefulWorkGJ, totalSovereignDebtGJ, meanRealWageBasket, meanNetEroi,
                liveGlobalCo2Ppm, liveGreenhouseDeltaTC, meanLandTempAnomalyC, hasLiveTempAnomaly,
                meanConverterPsiConv, meanMaritimeConductance, meanInformationBitsLog, resolvedFrontierInfoLog);

        Map<String, Double> memo = new LinkedHashMap<>(topologicalOrder.size() * 2);
        for (String nodeId : topologicalOrder) {
            double val = TelemetryDagNodeHelper.evalNode(nodeId, ctx, memo);
            memo.put(nodeId, val);
        }

        // Emit requested metrics mapped back to caller's requested IDs
        Map<String, Double> outMetrics = new LinkedHashMap<>();
        for (String reqId : subscription.getMetricIds()) {
            String canonical = TelemetryAstCompiler.resolveCanonicalId(reqId);
            if ("agePyramid".equals(canonical) || "densityDistribution".equals(canonical)) {
                continue;
            }
            Double v = memo.get(canonical);
            if (v != null) {
                outMetrics.put(reqId, v);
            }
        }

        // -----------------------------------------------------------------
        // 4. Optional 2D Spatial Raster & Zonal Statistics Extractions
        // -----------------------------------------------------------------
        Map<String, TelemetryEvaluationResult.SpatialRasterResult> spatialOut;
        if (subscription.getSpatialQueries().isEmpty()) {
            spatialOut = Map.of();
        } else {
            spatialOut = new LinkedHashMap<>();
            for (TelemetrySubscription.SpatialRasterQuery q : subscription.getSpatialQueries()) {
                spatialOut.put(q.queryId(), TelemetrySpatialQueryHelper.evaluate(q, world, cells));
            }
        }

        // -----------------------------------------------------------------
        // 5. Optional Cultural Matrix & Polarization Evaluation (Subscription Only)
        // -----------------------------------------------------------------
        TelemetryEvaluationResult.CulturalMatrixResult culturalOut = null;
        if (subscription.isCulturalMatrixSubscribed()) {
            culturalOut = TelemetryCulturalMatrixHelper.evaluate(subscription.getCulturalMatrixQuery(), year);
        }

        double avgTechOut = memo.getOrDefault("avgTechLevel", ctx.phiExergy());

        return new TelemetryEvaluationResult(tick, year, outMetrics, spatialOut, culturalOut,
                totalPopLong, foodSum, waterSum, bioNatSum, builtCapSum, energyCapturedMw,
                avgTechOut, gini, gdp, lifeExp, fertility, populatedCount, agePyramid, densityBins);
    }
}
