/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.telemetry;

import org.ether.society.database.H3CellPhysicsAndStateHelper;

/**
 * <h1>Telemetry Evaluation Context</h1>
 *
 * <p>Immutable per-tick physical and demographic observables context aggregated across
 * simulation meshes, polities, and agent SoA arrays. Passed cleanly to memoized DAG evaluators.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see CompiledTelemetryPlan
 * @see TelemetryDagNodeHelper
 */
public final class TelemetryEvaluationContext {

    final int capacity;
    final double popSum;
    final long popLong;
    final double foodSum;
    final double foodPerCapita;
    final double waterSum;
    final double bioNatSum;
    final double bioAgrSum;
    final double bioLivSum;
    final double builtCapSum;
    final double energyCapturedMw;
    final double currentNonRenRes;
    final int landCellCount;
    final double landTempSum;
    final int populatedCount;
    final double urbanPop;
    final double weightedSoilOrg;
    final int arableCells;
    final double physicalSoilErosionPct;
    final float gini;
    final float gdp;
    final float lifeExp;
    final float fertility;
    final double agentBirthRate;
    final double agentDeathRate;
    final int polityCount;
    final int cityStatesCount;
    final double avgAsabiyyahPct;
    final double meanPolityInstab;
    final double meanEliteOverprodPolity;
    final long largestUnitSize;
    final int maxHierarchy;
    final long initialPop;
    final double t0Co2Ppm;
    final double elapsedYears;
    final double engineTps;
    final long year;
    final double initialInformationPerCapita;
    final double cellAreaKm2;
    final double totalFossilGJ;
    final double totalPrimaryGJ;
    final double baselineBioNatSum;
    final double curBioNatForBaselineSum;
    final double meanHumanCapitalYears;
    final double totalCommercialFlux;
    final double totalMetalExtractionTonnesYr;
    final double totalUsefulWorkGJ;
    final double totalSovereignDebtGJ;
    final double meanRealWageBasket;
    final double meanNetEroi;
    final double liveGlobalCo2Ppm;
    final double liveGreenhouseDeltaTC;
    final double meanLandTempAnomalyC;
    final boolean hasLiveTempAnomaly;
    final double meanConverterPsiConv;
    final double meanMaritimeConductance;
    final double meanInformationBitsLog;
    final double frontierInformationBitsLog;

    private Double cachedPhiExergy;

    public TelemetryEvaluationContext(int capacity, double popSum, long popLong, double foodSum, double foodPerCapita,
                                      double waterSum, double bioNatSum, double bioAgrSum, double bioLivSum,
                                      double builtCapSum, double energyCapturedMw, double currentNonRenRes,
                                      int landCellCount, double landTempSum, int populatedCount, double urbanPop,
                                      double weightedSoilOrg, int arableCells, double physicalSoilErosionPct, float gini, float gdp,
                                      float lifeExp, float fertility, double agentBirthRate, double agentDeathRate,
                                      int polityCount, int cityStatesCount, double avgAsabiyyahPct, double meanPolityInstab,
                                      double meanEliteOverprodPolity, long largestUnitSize, int maxHierarchy,
                                      long initialPop, double t0Co2Ppm, double elapsedYears, double engineTps,
                                      long year, double initialInformationPerCapita, double cellAreaKm2,
                                      double totalFossilGJ, double totalPrimaryGJ,
                                      double baselineBioNatSum, double curBioNatForBaselineSum,
                                      double meanHumanCapitalYears,
                                      double totalCommercialFlux, double totalMetalExtractionTonnesYr,
                                      double totalUsefulWorkGJ, double totalSovereignDebtGJ,
                                      double meanRealWageBasket, double meanNetEroi,
                                      double liveGlobalCo2Ppm, double liveGreenhouseDeltaTC,
                                      double meanLandTempAnomalyC, boolean hasLiveTempAnomaly,
                                      double meanConverterPsiConv, double meanMaritimeConductance,
                                      double meanInformationBitsLog, double frontierInformationBitsLog) {
        this.capacity = capacity;
        this.popSum = popSum;
        this.popLong = popLong;
        this.foodSum = foodSum;
        this.foodPerCapita = foodPerCapita;
        this.waterSum = waterSum;
        this.bioNatSum = bioNatSum;
        this.bioAgrSum = bioAgrSum;
        this.bioLivSum = bioLivSum;
        this.builtCapSum = builtCapSum;
        this.energyCapturedMw = energyCapturedMw;
        this.currentNonRenRes = currentNonRenRes;
        this.landCellCount = landCellCount;
        this.landTempSum = landTempSum;
        this.populatedCount = populatedCount;
        this.urbanPop = urbanPop;
        this.weightedSoilOrg = weightedSoilOrg;
        this.arableCells = arableCells;
        this.physicalSoilErosionPct = physicalSoilErosionPct;
        this.gini = gini;
        this.gdp = gdp;
        this.lifeExp = lifeExp;
        this.fertility = fertility;
        this.agentBirthRate = agentBirthRate;
        this.agentDeathRate = agentDeathRate;
        this.polityCount = polityCount;
        this.cityStatesCount = cityStatesCount;
        this.avgAsabiyyahPct = avgAsabiyyahPct;
        this.meanPolityInstab = meanPolityInstab;
        this.meanEliteOverprodPolity = meanEliteOverprodPolity;
        this.largestUnitSize = largestUnitSize;
        this.maxHierarchy = maxHierarchy;
        this.initialPop = initialPop;
        this.t0Co2Ppm = t0Co2Ppm;
        this.elapsedYears = elapsedYears;
        this.engineTps = engineTps;
        this.year = year;
        this.initialInformationPerCapita = initialInformationPerCapita;
        this.cellAreaKm2 = Math.max(0.01, cellAreaKm2);
        this.totalFossilGJ = totalFossilGJ;
        this.totalPrimaryGJ = totalPrimaryGJ;
        this.baselineBioNatSum = baselineBioNatSum;
        this.curBioNatForBaselineSum = curBioNatForBaselineSum;
        this.meanHumanCapitalYears = meanHumanCapitalYears;
        this.totalCommercialFlux = totalCommercialFlux;
        this.totalMetalExtractionTonnesYr = totalMetalExtractionTonnesYr;
        this.totalUsefulWorkGJ = totalUsefulWorkGJ;
        this.totalSovereignDebtGJ = totalSovereignDebtGJ;
        this.meanRealWageBasket = meanRealWageBasket;
        this.meanNetEroi = meanNetEroi;
        this.liveGlobalCo2Ppm = liveGlobalCo2Ppm;
        this.liveGreenhouseDeltaTC = liveGreenhouseDeltaTC;
        this.meanLandTempAnomalyC = meanLandTempAnomalyC;
        this.hasLiveTempAnomaly = hasLiveTempAnomaly;
        this.meanConverterPsiConv = meanConverterPsiConv;
        this.meanMaritimeConductance = meanMaritimeConductance;
        this.meanInformationBitsLog = meanInformationBitsLog;
        this.frontierInformationBitsLog = frontierInformationBitsLog;
    }

    double kpc() {
        return popSum > 0.0 ? builtCapSum / popSum : 0.0;
    }

    double powerWattsPerCapita() {
        double basalW = org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS.basalMetabolicPowerWatts();
        return popSum > 0.0 ? Math.max(basalW, (energyCapturedMw * 1.0e6) / popSum) : basalW;
    }

    double phiExergy() {
        if (cachedPhiExergy == null) {
            double basalW = org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS.basalMetabolicPowerWatts();
            cachedPhiExergy = H3CellPhysicsAndStateHelper.computeGarrettLotkaEmergentIndex(
                    powerWattsPerCapita(), kpc(), basalW);
        }
        return cachedPhiExergy;
    }
}
