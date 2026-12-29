/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.telemetry;

import org.ether.society.analytics.CliodynamicFormulasRegistry;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.PhysicalConstants;

import java.util.Map;

/**
 * <h1>Telemetry DAG Node Evaluator</h1>
 *
 * <p>Topological memoized evaluator executing canonical node formulas for macroscopic cliodynamics,
 * historical demographics, resource balances, and thermodynamic energy metrics.</p>
 *
 * <p>Operates strictly as an $O(1)$ functional transformation of pre-accumulated physical observables
 * contained within {@link TelemetryEvaluationContext}.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see CompiledTelemetryPlan
 * @see TelemetryEvaluationContext
 */
final class TelemetryDagNodeHelper {

    private TelemetryDagNodeHelper() {
        // Pure stateless utility evaluator
    }

    /**
     * Evaluates a single canonical DAG node from physical observables and prior topologically memoized values.
     *
     * @param id node identifier
     * @param c  physical observables context
     * @param m  memoized values from upstream DAG dependencies
     * @return evaluated scalar observable
     */
    static double evalNode(String id, TelemetryEvaluationContext c, Map<String, Double> m) {
        return switch (id) {
            case "population" -> c.popSum;
            case "populatedCellCount" -> (double) c.populatedCount;
            case "occupiedTerritory" -> c.populatedCount * c.cellAreaKm2;
            case "populationSurvivalRate" -> {
                if (c.initialPop <= 0L) yield 100.0;
                yield Math.clamp((c.popSum / c.initialPop) * 100.0, 0.0, 100.0);
            }
            case "builtCapital" -> c.builtCapSum;
            case "capitalPerCapita" -> c.kpc();
            case "energyCaptured" -> c.energyCapturedMw;
            case "energyPerCapita" -> c.powerWattsPerCapita();
            case "avgTechLevel" -> c.phiExergy();
            case "primaryEnergy" -> {
                double eMw = m.getOrDefault("energyCaptured", c.energyCapturedMw);
                if (eMw > 0.0) yield eMw * org.ether.society.model.PhysicalUnitsHelper.EJ_PER_MW_YEAR;
                yield CliodynamicFormulasRegistry.computePrimaryEnergyEJ(c.popLong, m.getOrDefault("avgTechLevel", c.phiExergy()));
            }
            case "kardashevScale" -> CliodynamicFormulasRegistry.computeKardashevScale(c.powerWattsPerCapita(), c.popLong);
            case "foodPerCapita" -> c.foodPerCapita;
            case "biomassNatural" -> c.bioNatSum;
            case "biomassDomesticated" -> org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(c.bioAgrSum) + c.bioLivSum;
            case "potableWater" -> c.waterSum;
            case "resourceDepletion" -> {
                double maxRes = Math.max(1.0, c.capacity * 100_000.0);
                yield Math.clamp((1.0 - c.currentNonRenRes / maxRes) * 100.0, 0.0, 100.0);
            }
            case "remainingResources" -> 100.0 - m.getOrDefault("resourceDepletion", 0.0);
            case "soilNPK" -> {
                double resDep = m.getOrDefault("resourceDepletion", 0.0);
                double haberBosch = 22.0 * SmoothMath.sigmoid(c.phiExergy(), 2.1, 0.25);
                if (c.arableCells > 0 && c.weightedSoilOrg > 0.0) {
                    double organicScore = Math.clamp((c.weightedSoilOrg / c.arableCells) * 2.5, 10.0, 100.0);
                    yield Math.clamp(0.5 * organicScore + 0.5 * (100.0 - resDep * 0.6 + haberBosch), 5.0, 100.0);
                }
                yield Math.clamp(100.0 - resDep * 0.6 + haberBosch, 5.0, 100.0);
            }
            case "gdp" -> (double) c.gdp;
            case "grossWorldProduct" -> c.gdp > 0.0 ? (c.gdp / 1e9)
                    : CliodynamicFormulasRegistry.computeGrossWorldProduct(c.popLong, m.getOrDefault("avgTechLevel", c.phiExergy()));
            case "gini" -> (double) c.gini;
            case "landGini" -> Math.clamp(c.gini * 1.12, 0.15, 0.85);
            case "inequalityExtractionRatio" -> CliodynamicFormulasRegistry.computeInequalityExtractionRatioPct(
                    c.gini, c.powerWattsPerCapita());
            case "eliteWealthMultiple" -> {
                double ier = m.getOrDefault("inequalityExtractionRatio",
                        CliodynamicFormulasRegistry.computeInequalityExtractionRatioPct(c.gini, c.powerWattsPerCapita()));
                long refPop = c.largestUnitSize > 0L ? c.largestUnitSize : c.popLong;
                yield CliodynamicFormulasRegistry.computeEliteWealthMultiple(c.gini, ier, c.powerWattsPerCapita(), refPop);
            }
            case "lifeExpectancy" -> (double) c.lifeExp;
            case "fertilityRate" -> (double) c.fertility;
            case "urbanizationRate" -> {
                if (c.popSum <= 0.0) yield 0.0;
                double spatialUrbanPct = (c.urbanPop / c.popSum) * 100.0;
                yield Math.clamp(spatialUrbanPct, 0.0, 95.0);
            }
            case "literacyRate" -> {
                // Canonical C^1 endogenous multi-tier literacy emergence (Goody 1986; Galor & Weil 2000; Buringh & van Zanden 2009)
                // Couples live physical capital/urbanization baseline with Galor-Weil humanCapital h_i [yr] when active.
                double kpc = c.kpc();
                double powerW = c.powerWattsPerCapita();
                double urbanPct = m.getOrDefault("urbanizationRate", c.popSum > 0.0 ? (c.urbanPop / c.popSum) * 100.0 : 0.0);
                double baseLit = CliodynamicFormulasRegistry.computeLiteracyRate(kpc, powerW, urbanPct, c.initialInformationPerCapita);
                if (c.meanHumanCapitalYears > 0.05) {
                    double humanCapLit = Math.clamp(100.0 * Math.tanh(c.meanHumanCapitalYears / 9.5), 0.0, 99.0);
                    double blend = SmoothMath.sigmoid(c.meanHumanCapitalYears, 1.5, 0.8);
                    yield Math.clamp((1.0 - 0.65 * blend) * baseLit + (0.65 * blend) * humanCapLit, 0.0, 99.0);
                }
                yield baseLit;
            }
            case "asabiyyah" -> {
                if (c.polityCount > 0) yield c.avgAsabiyyahPct;
                double coh = CliodynamicFormulasRegistry.computeAsabiyyahSocialCohesion(c.phiExergy(), 70.0);
                yield coh * 100.0;
            }
            case "asabiyyahSocialCohesion" -> Math.clamp(m.getOrDefault("asabiyyah", 70.0) / 100.0, 0.0, 1.0);
            case "currencyDebasement" -> {
                // Direct physical bullion fineness & fiduciary transition from metal smelting, Polity cohesion/debt & fossil share
                double metalSmelt = m.getOrDefault("metalSmeltingPerCapita",
                        (c.totalMetalExtractionTonnesYr > 1.0e-6 && c.popSum > 1.0)
                                ? org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(c.totalMetalExtractionTonnesYr) / c.popSum
                                : 0.0);
                double stab = m.getOrDefault("asabiyyah", 70.0);
                if (c.totalUsefulWorkGJ > 1.0e-3) {
                    if (c.polityCount == 0 && metalSmelt < 0.05) {
                        yield 0.0;
                    }
                    // Sargent & Velde (2002) / Schaps (2004) / Seaford (2004): standardized state coinage requires
                    // jointly (1) bullion smelting output, (2) assaying/cupellation & accounting know-how at frontier
                    // minting hubs (separating Classical/Iron-Age coinage from Bronze-Age palatial redistribution),
                    // and (3) monetizable per-capita commercial exchange density (zero calendar dates).
                    double commercialPerCapGJ = (c.popSum > 1.0) ? (c.totalCommercialFlux / c.popSum) : 0.0;
                    // At t0 (before the first NetworkFlowKernel trade pass), omit the uninitialized commFlux gate
                    // so currencyDebasement has zero cold-start tick-0->1 cliff.
                    // Threshold 0.003 GJ/cap/yr separates Bronze-Age palatial redistribution (~0.0002) from
                    // monetized Classical/Medieval inter-regional trade (>=0.015) under the exact dt-invariant EMA.
                    double commercialGate = (c.elapsedYears >= 0.05)
                            ? SmoothMath.sigmoid(commercialPerCapGJ, 0.003, 0.0012)
                            : 1.0;
                    double mintingGate = SmoothMath.sigmoid(metalSmelt, 0.85, 0.18)
                            * SmoothMath.sigmoid(c.frontierInformationBitsLog, 4.35, 0.22)
                            * commercialGate;
                    double debtPct = m.getOrDefault("sovereignDebtBurden", 0.0);
                    double stress = Math.clamp((1.0 - stab / 100.0) * 0.70 + Math.min(1.0, debtPct / 150.0) * 0.30, 0.0, 1.0);
                    double bullionPurity = 96.0 * (1.0 - 0.72 * Math.pow(stress, 1.20));
                    double fosPct = (c.totalPrimaryGJ > 1.0e-3) ? Math.clamp((c.totalFossilGJ / c.totalPrimaryGJ) * 100.0, 0.0, 95.0) : 0.0;
                    double fiduciaryShare = 0.90 * SmoothMath.sigmoid(fosPct, 62.0, 10.0);
                    double effectivePurity = bullionPurity * (1.0 - fiduciaryShare) + 5.0 * fiduciaryShare;
                    yield Math.clamp(mintingGate * effectivePurity, 0.0, 98.5);
                }
                yield CliodynamicFormulasRegistry.computeCurrencyDebasement(c.phiExergy(), stab);
            }
            case "eliteOverproduction" -> {
                if (c.polityCount > 0 && c.meanEliteOverprodPolity > 0.0) yield c.meanEliteOverprodPolity;
                // Turchin EMP (Ages of Discord) derived directly from observed spatial wealth inequality (Gini)
                double emp = Math.max(0.2, Math.pow(Math.max(0.0, c.gini - 0.25) / 0.20, 2.0));
                yield Math.clamp(emp, 0.2, 4.5);
            }
            case "realUnskilledWage" -> {
                if (c.meanRealWageBasket > 0.0) {
                    yield Math.clamp(c.meanRealWageBasket * 100.0, 50.0, 1000.0);
                }
                yield CliodynamicFormulasRegistry.computeRealUnskilledWageIndex(c.phiExergy());
            }
            case "politicalStressIndex" -> {
                double stab = m.getOrDefault("asabiyyah", 70.0);
                yield CliodynamicFormulasRegistry.computePoliticalStressIndex(c.phiExergy(), stab);
            }
            case "sociopoliticalInstability" -> {
                if (c.polityCount > 0) yield c.meanPolityInstab;
                double stab = m.getOrDefault("asabiyyah", 70.0);
                yield CliodynamicFormulasRegistry.computeSociopoliticalInstability(c.phiExergy(), stab);
            }
            case "conflict" -> m.getOrDefault("sociopoliticalInstability", 15.0);
            case "globalTradeVolume" -> {
                double activeOceanic = org.ether.society.engines.tier2.theories.TradeNetworkRouter.getLatestMaritimeOceanicVolume();
                if (c.totalCommercialFlux > 1.0e-3 || activeOceanic > 0.0) {
                    // Scale-invariant linear normalization relative to 1913 CE net inter-hexagonal energy trade flux
                    // (100 = 1913 CE; ~9.0e8 GJ/yr ≈ 2% of 1913 45 EJ/yr primary energy crossing H3 cell borders
                    // under the exact dt-invariant commercialFluxVolume EMA, Smil 2017).
                    double combined = c.totalCommercialFlux + activeOceanic * 0.25;
                    yield Math.clamp((combined / 9.0e8) * 100.0, 0.0, 3500.0);
                }
                yield CliodynamicFormulasRegistry.computeGlobalTradeVolume(c.phiExergy());
            }
            case "inlandFluvialFreightVolume" -> CliodynamicFormulasRegistry.computeInlandFluvialFreightVolume(c.phiExergy());
            case "sovereignDebtBurden" -> {
                // Direct physical ratio of Polity sovereign debt (GJ useful-work eq.) to aggregate useful work flux
                if (c.polityCount > 0 && c.totalSovereignDebtGJ > 1.0e-6 && c.totalUsefulWorkGJ > 1.0e-3) {
                    yield Math.clamp((c.totalSovereignDebtGJ / c.totalUsefulWorkGJ) * 100.0, 0.0, 250.0);
                }
                double urbanPct = m.getOrDefault("urbanizationRate", c.popSum > 0.0 ? (c.urbanPop / c.popSum) * 100.0 : 0.0);
                double metalSmelt = m.getOrDefault("metalSmeltingPerCapita", 0.0);
                if (c.polityCount == 0 && urbanPct < 0.5 && metalSmelt < 0.05) {
                    yield 0.0;
                }
                double trade = m.getOrDefault("globalTradeVolume", CliodynamicFormulasRegistry.computeGlobalTradeVolume(c.phiExergy()));
                double lit = m.getOrDefault("literacyRate", 0.0);
                double stab = m.getOrDefault("asabiyyah", 70.0);
                yield CliodynamicFormulasRegistry.computeSovereignDebtBurden(trade, lit, stab, c.phiExergy());
            }
            case "co2Concentration" -> {
                if (c.t0Co2Ppm > 600.0 || c.t0Co2Ppm < 150.0) {
                    yield Math.max(0.0, c.t0Co2Ppm);
                }
                // Direct physical atmospheric CO2 state from WorldBuffer (integrated by EnvironmentalKernel)
                if (c.liveGlobalCo2Ppm > 50.0 && (Math.abs(c.liveGlobalCo2Ppm - 280.0) > 1.0e-3 || c.elapsedYears > 0.05)) {
                    yield Math.clamp(c.liveGlobalCo2Ppm, 150.0, 2000.0);
                }
                yield c.t0Co2Ppm >= 50.0 ? c.t0Co2Ppm : 280.0;
            }
            case "temperatureAnomaly" -> {
                double co2 = m.getOrDefault("co2Concentration", 280.0);
                double baseCo2 = c.t0Co2Ppm >= 50.0 ? c.t0Co2Ppm : 280.0;
                double t0RefAnomaly = CliodynamicFormulasRegistry.computeTemperatureAnomalyFromCo2(baseCo2)
                        * (1.0 + 0.85 * SmoothMath.sigmoid(245.0 - baseCo2, 0.0, 10.0));
                // Direct physical surface temperature shift since t0 (preserves volcanic/nuclear winter at 280 ppm & LGM baseline)
                if (c.hasLiveTempAnomaly) {
                    yield Math.clamp(t0RefAnomaly + c.meanLandTempAnomalyC, -15.0, 25.0);
                }
                double co2Anomaly = CliodynamicFormulasRegistry.computeTemperatureAnomalyFromCo2(co2);
                double glacialAlbedoBoost = 1.0 + 0.85 * SmoothMath.sigmoid(245.0 - co2, 0.0, 10.0);
                yield co2Anomaly * glacialAlbedoBoost;
            }
            case "soilErosionRate" -> c.physicalSoilErosionPct >= 0.0
                    ? c.physicalSoilErosionPct
                    : CliodynamicFormulasRegistry.computeTopsoilErosionLoss(c.phiExergy());
            case "agriculturalEroei" -> {
                if (c.meanNetEroi > 0.0) {
                    yield Math.clamp(c.meanNetEroi, 1.0, 60.0);
                }
                yield CliodynamicFormulasRegistry.computeAgriculturalEroei(c.phiExergy());
            }
            case "netSurplus" -> {
                double eroei = m.getOrDefault("agriculturalEroei", 1.0);
                yield Math.max(0.0, 1.0 - (1.0 / Math.max(0.1, eroei))) * 100.0;
            }
            case "deforestationRate" -> {
                if (c.baselineBioNatSum > 1.0) {
                    yield Math.clamp((c.curBioNatForBaselineSum / c.baselineBioNatSum) * 100.0, 0.0, 100.0);
                }
                yield CliodynamicFormulasRegistry.computeForestCoverRemaining(c.phiExergy());
            }
            case "forestBiomassGt" -> Math.max(0.0, c.bioNatSum) / 1.0e9;
            case "wildBiodiversity" -> {
                double totalBioTonnes = c.bioNatSum
                        + org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(c.bioAgrSum)
                        + c.bioLivSum;
                yield totalBioTonnes > 0.0 ? Math.clamp((c.bioNatSum / totalBioTonnes) * 100.0, 0.0, 100.0) : 100.0;
            }
            case "informationSpeed" -> {
                if (c.meanConverterPsiConv > 0.0) {
                    // Three-regime physical carrier speed [km/day] in log-space:
                    // Material couriers driven by mechanical power density psi_conv [W/kg]:
                    //   pedestrian (~4-8 km/d) -> equestrian/maritime relay (~45-120 km/d) -> steam/rail (~650 km/d)
                    // Electromagnetic telecom/digital network driven by frontier Shannon-Landauer informationBitsLog L_I [nats]
                    //   of connected urban hubs once electrical generation is active (psi_conv >= 80 W/kg):
                    //   telegraph/radio (~1e4-5e5 km/d at L_I ~ 7.5-8.6) -> fiber/Internet (~2.5e8 km/d at L_I >= 9.8).
                    double courierKmDay = 4.0
                            + 120.0 * SmoothMath.sigmoid(c.meanConverterPsiConv, 14.0, 3.0)
                            + 650.0 * SmoothMath.sigmoid(c.meanConverterPsiConv, 65.0, 10.0);
                    double elecFactor = SmoothMath.sigmoid(c.meanConverterPsiConv, 80.0, 20.0)
                            * SmoothMath.sigmoid(c.frontierInformationBitsLog, 8.6, 0.45);
                    double speedKmDay = Math.exp(
                            Math.log(Math.max(4.0, courierKmDay)) * (1.0 - elecFactor)
                                    + Math.log(2.5e8) * elecFactor);
                    yield Math.clamp(speedKmDay, 4.0, 2.5e8);
                }
                double fosPct = (c.totalPrimaryGJ > 1.0e-3)
                        ? Math.clamp((c.totalFossilGJ / c.totalPrimaryGJ) * 100.0, 0.0, 95.0)
                        : CliodynamicFormulasRegistry.computeFossilSharePrimaryEnergy(c.phiExergy());
                yield CliodynamicFormulasRegistry.computeInformationTravelSpeed(c.phiExergy(), fosPct);
            }
            case "metalSmeltingPerCapita" -> {
                if (c.totalMetalExtractionTonnesYr > 1.0e-6 && c.popSum > 1.0) {
                    double kgPerCap = org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(c.totalMetalExtractionTonnesYr) / c.popSum;
                    yield Math.clamp(kgPerCap, 0.0, 350.0);
                }
                yield CliodynamicFormulasRegistry.computeMetalSmeltingPerCapita(c.phiExergy());
            }
            case "fossilSharePrimaryEnergy" -> {
                if (c.totalPrimaryGJ > 1.0e-3) {
                    yield Math.clamp((c.totalFossilGJ / c.totalPrimaryGJ) * 100.0, 0.0, 95.0);
                }
                yield CliodynamicFormulasRegistry.computeFossilSharePrimaryEnergy(c.phiExergy());
            }
            case "carbonFootprint" -> {
                double eMw = c.energyCapturedMw;
                double fosFraction = m.getOrDefault("fossilSharePrimaryEnergy", 0.0) / 100.0;
                yield (eMw * fosFraction) / 1000.0;
            }
            case "shippingFreightCostIndex" -> {
                if (c.meanMaritimeConductance > 0.0 && c.meanConverterPsiConv > 0.0) {
                    // Harley (1988) / North (1958): uncapped physical power-density & maritime-conductance freight index
                    // (1913 CE steamship = 100, pre-industrial sail ~ 1100-1400, modern container ~ 25-30)
                    double efficiencyTerm = (1.0 + 0.25 * c.meanMaritimeConductance)
                            * (1.0 + c.meanConverterPsiConv / 14.0);
                    yield Math.max(10.0, 1418.0 / efficiencyTerm);
                }
                yield CliodynamicFormulasRegistry.computeShippingFreightCostIndex(c.phiExergy());
            }
            case "zeroContainmentScore" -> {
                double trade = m.getOrDefault("globalTradeVolume", CliodynamicFormulasRegistry.computeGlobalTradeVolume(c.phiExergy()));
                yield CliodynamicFormulasRegistry.computeZeroContainmentScoreFromTrade(trade);
            }
            case "megafaunaIndex" -> {
                // Barnosky (2008) & Sandom et al. (2014): remaining undisturbed forest/wild habitat fraction
                // (computed directly from baseline forest cover, zero DAG dependency) coupled with human overkill pressure
                double totalLandAreaKm2 = Math.max(1.0, c.landCellCount * c.cellAreaKm2);
                double wildHabitatFrac = (c.baselineBioNatSum > 1.0)
                        ? Math.clamp(c.curBioNatForBaselineSum / c.baselineBioNatSum, 0.05, 1.0)
                        : Math.clamp(CliodynamicFormulasRegistry.computeForestCoverRemaining(c.phiExergy()) / 100.0, 0.05, 1.0);
                double habitatFactor = Math.pow(wildHabitatFrac, 0.35);
                double humanDensityPerKm2 = c.popSum / totalLandAreaKm2;
                double overkillPressure = 1.0 + 3.6 * Math.pow(humanDensityPerKm2 / 0.027, 0.18)
                        + 0.45 * Math.pow(Math.max(0.0, humanDensityPerKm2 - 2.0), 0.65);
                yield Math.clamp((100.0 * habitatFactor) / overkillPressure, 0.0, 100.0);
            }
            case "milankovitchInsolation" -> {
                org.ether.society.engines.tier1.MilankovitchOrbitalEngine.MilankovitchParameters params =
                        org.ether.society.engines.tier1.MilankovitchOrbitalEngine.computeOrbitalParameters((double) c.year);
                double ins = org.ether.society.engines.tier1.MilankovitchOrbitalEngine.calculateDailyInsolation(65.0, 172, params);
                yield Math.clamp(ins, 410.0, 560.0);
            }
            case "trophicMultiplier" -> Math.clamp(1.05 + 1.8 * SmoothMath.sigmoid(c.phiExergy(), 1.4, 0.4), 1.05, 3.20);
            case "biomassMobilized" -> {
                double tm = m.getOrDefault("trophicMultiplier", 1.2);
                yield (PhysicalConstants.HUMAN_ANNUAL_METABOLIC_ENERGY_MJ * tm) / 15.0;
            }
            case "entropyPollution" -> c.popSum <= 0.0 ? 0.0 : Math.min(1000.0, (Math.log1p(c.popSum) * 25.0) + 2.5 * Math.log1p(c.kpc() / 25.0));
            case "wetBulbSafety" -> {
                double meanT = c.landCellCount > 0 ? (c.landTempSum / c.landCellCount) : 14.5;
                yield Math.max(0.0, 35.0 - (meanT + 3.5));
            }
            case "carryingCapacitySat" -> {
                double cap = Math.max(100.0, c.foodSum / PhysicalConstants.HUMAN_ANNUAL_METABOLIC_ENERGY_GJ);
                yield c.popSum / cap;
            }
            case "planetaryOvershoot" -> Math.clamp(0.4 + 0.6 * m.getOrDefault("carryingCapacitySat", 0.5), 0.1, 5.0);
            case "happiness" -> {
                double foodScore = Math.min(60.0, c.foodPerCapita * 30.0);
                double waterScore = Math.min(40.0, c.popSum > 0 ? (c.waterSum / c.popSum) * 2.0 : 30.0);
                yield Math.clamp(foodScore + waterScore, 10.0, 100.0);
            }
            case "institutionalMaturity" -> Math.clamp(20.0 + 75.0 * SmoothMath.sigmoid(c.phiExergy(), 1.25, 0.3), 0.0, 100.0);
            case "divisionLabor" -> Math.clamp(10.0 + 85.0 * SmoothMath.sigmoid(c.phiExergy(), 1.35, 0.35), 0.0, 100.0);
            case "cityStates" -> (double) c.cityStatesCount;
            case "maxHierarchy" -> (double) c.maxHierarchy;
            case "largestCulture" -> (double) Math.max(c.largestUnitSize, c.popLong > 0 ? Math.min(c.popLong, 500L) : 0L);
            case "largestOrgComplexity" -> c.largestUnitSize * c.phiExergy() * c.maxHierarchy;
            case "largestOrgEntropy" -> c.largestUnitSize * c.powerWattsPerCapita() * 0.05;
            case "eliteFormation" -> Math.clamp(0.5 + 12.0 * SmoothMath.sigmoid(c.phiExergy(), 1.1, 0.25), 0.5, 25.0);
            case "elderCapitalShare" -> Math.clamp(30.0 + 50.0 * SmoothMath.sigmoid(c.lifeExp, 45.0, 12.0), 30.0, 90.0);
            case "landRent" -> Math.clamp(10.0 + 90.0 * (c.popSum / Math.max(1.0, c.capacity * 1000.0)), 1.0, 500.0);
            case "toolsCount" -> c.popSum <= 0.0 ? 0.0 : c.popSum * (0.50 + 0.15 * Math.log1p(c.kpc() / 10.0));
            case "productsCount" -> c.popSum <= 0.0 ? 3.0 : Math.max(3.0, 5.0 + 3.2 * Math.log1p(c.kpc() / 5.0));
            case "shannonBandwidth" -> Math.pow(10.0, Math.min(9.0, c.phiExergy() * 1.8));
            case "collectiveMemory" -> Math.max(0.0, c.popSum * Math.max(0.0, c.phiExergy() - 0.90) * 0.01);
            case "innovationDiffusion" -> CliodynamicFormulasRegistry.computeInformationTravelSpeed(c.phiExergy());
            case "knowledgeDecay" -> {
                double instab = m.getOrDefault("sociopoliticalInstability", 15.0);
                yield Math.clamp(0.5 + 0.25 * instab, 0.1, 50.0);
            }
            case "fiscalStress" -> m.getOrDefault("sovereignDebtBurden", 0.0) * 0.4;
            case "geopoliticalTension" -> m.getOrDefault("sociopoliticalInstability", 15.0) * 0.85;
            case "collapseRisk" -> Math.clamp(m.getOrDefault("politicalStressIndex", 0.0) * 0.65 + (100.0 - m.getOrDefault("asabiyyah", 70.0)) * 0.35, 0.0, 100.0);
            case "systemComplexity" -> Math.clamp(c.phiExergy() * 18.0, 0.0, 100.0);
            case "reconstructionCapability" -> Math.clamp(30.0 + m.getOrDefault("literacyRate", 0.0) * 0.6, 5.0, 100.0);
            case "systemInterdependence" -> Math.clamp(100.0 * SmoothMath.sigmoid(c.phiExergy(), 1.6, 0.4), 0.0, 100.0);
            case "offspringPct" -> Math.clamp(85.0 - 35.0 * SmoothMath.sigmoid(c.phiExergy(), 2.2, 0.4), 35.0, 95.0);
            case "ageFirstChild" -> Math.clamp(18.0 + 13.0 * SmoothMath.sigmoid(c.phiExergy(), 2.1, 0.4), 16.0, 34.0);
            case "immigrationRate" -> (c.agentBirthRate - c.agentDeathRate) * 100.0;
            case "pibMaterialFlow" -> c.popSum * 0.004 * Math.max(1.0, c.phiExergy());
            case "energyEroi" -> Math.clamp(3.0 + 18.0 * SmoothMath.sigmoid(c.phiExergy(), 1.8, 0.45), 1.5, 45.0);
            case "engineTPS" -> c.engineTps;
            case "ramMemory" -> (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024.0 * 1024.0);
            case "cellCount" -> (double) c.capacity;
            default -> 0.0;
        };
    }
}
