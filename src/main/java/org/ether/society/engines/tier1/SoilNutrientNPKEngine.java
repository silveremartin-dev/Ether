/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.database.H3Cell;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Soil N-P-K Stoichiometry & Geological Mineral Mining Engine.
 * Models:
 * 1. <b>Liebig's Law of the Minimum</b>: Agricultural yield = min(N, P, K).
 * 2. <b>Rock Phosphate (P) & Potash (K) Geological Mining</b>: Mineral fertilizer extraction from crustal deposits.
 * 3. <b>Haber-Bosch Nitrogen (N) Synthesis</b>: High-pressure ammonia synthesis from atmospheric N2 requiring thermal power (P_capita >= 5000W).
 * 4. <b>Continuous FAO GAEZ Arability Suitability</b>: Closed-form physical function of topographic slope, growing season temperature, and SOC.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class SoilNutrientNPKEngine extends AbstractSimulationEngine {
    public SoilNutrientNPKEngine() {
        super("SoilNutrientNPKEngine", "SoilNutrientNPKEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    private static final Logger logger = LoggerFactory.getLogger(SoilNutrientNPKEngine.class);

    /** Haber-Bosch catalytic power threshold in Watts per capita (Smil 2001, 2017: ~1,200 W/cap global 1950 industrial threshold) */
    public static final double HABER_BOSCH_POWER_WATTS = 1200.0;

    /**
     * Calculates continuous agro-ecological arability suitability $S_{\text{arable}} \in [0.05, 1.0]$
     * based on the FAO GAEZ framework (Fischer et al. 2002; Ramankutty et al. 2002).
     *
     * <p>Modeled as the continuous analytical product of relief, thermal growing-season limit, moisture, and SOC:
     * $$S_{\text{arable}} = S_{\text{relief}} \cdot S_{\text{thermal}} \cdot S_{\text{moisture}} \cdot S_{\text{edaphic}}$$
     *
     * @param cell H3 cell
     * @return arable suitability factor in $[0.05, 1.0]$
     */
    public static double calculateContinuousArableSuitability(H3Cell cell) {
        if (cell == null) return 0.50;
        double elev = cell.getElevationOr(0.0);
        if (elev < 0.0) return 0.0; // Open water

        double tempC = cell.getTemperatureOr(15.0);
        double rainMm = cell.getRainfallOr(600.0);
        double soc = cell.getSoilOrganicCarbonOr(40.0);

        // 1. Relief suitability (declining exponentially on steep mountain topography)
        double sRelief = 1.0 / (1.0 + Math.exp(0.0018 * (elev - 1400.0)));

        // 2. Thermal suitability (growing season GDD response above base temperature T_base = 5A°C)
        double sThermal = 1.0 / (1.0 + Math.exp(-0.35 * (tempC - 7.5)));

        // 3. Moisture suitability (effective rain vs evapotranspiration)
        double sMoisture = (rainMm / (rainMm + 250.0)) * (1.0 - (0.40 / (1.0 + Math.exp(-0.003 * (rainMm - 2800.0)))));

        // 4. Edaphic suitability (soil organic carbon fertility)
        double sEdaphic = Math.clamp(soc / 35.0, 0.20, 1.0);

        return Math.clamp(sRelief * sThermal * sMoisture * sEdaphic, 0.05, 1.0);
    }

    /**
     * Calculates continuous agro-ecological arability suitability $S_{\text{arable}} \in [0.05, 1.0]$
     * from DoD WorldBuffer arrays at cell index {@code i}.
     */
    public static double calculateContinuousArableSuitability(WorldBuffer buffer, int i) {
        if (buffer == null || i < 0 || i >= buffer.getCapacity()) return 0.50;
        double elev = buffer.getElevation()[i];
        if (elev < 0.0) return 0.0;

        double tempC = buffer.getTemperature()[i];
        double rainMm = buffer.getRainfall()[i];
        double soc = buffer.getSoilOrganicCarbon()[i];

        double sRelief = 1.0 / (1.0 + Math.exp(0.0018 * (elev - 1400.0)));
        double sThermal = 1.0 / (1.0 + Math.exp(-0.35 * (tempC - 7.5)));
        double sMoisture = (rainMm / (rainMm + 250.0)) * (1.0 - (0.40 / (1.0 + Math.exp(-0.003 * (rainMm - 2800.0)))));
        double sEdaphic = Math.clamp(soc / 35.0, 0.20, 1.0);

        return Math.clamp(sRelief * sThermal * sMoisture * sEdaphic, 0.05, 1.0);
    }

    @Override
    public void tick(WorldBuffer buf, double dtYears, double dtMonthly) {
        processSoilNutrients(buf, dtYears);
    }

    public static void processSoilNutrients(WorldBuffer buffer) {
        processSoilNutrients(buffer, 1.0 / 12.0);
    }

    /**
     * Executes N-P-K stoichiometry, mineral mining extraction, and Haber-Bosch synthesis tick on DoD buffer.
     */
    public static void processSoilNutrients(WorldBuffer buffer, double dtYears) {
        if (buffer == null || buffer.getCapacity() == 0) return;

        int size = buffer.getCapacity();
        double safeDt = Math.max(0.001, dtYears);
        double dtFactor = safeDt * 0.1;
        double relaxationRate = 1.0 - Math.exp(-3.0 * safeDt);
        double terraceMaintenanceDecay = Math.min(1.0, 0.004 * safeDt);

        float[] bioHuman = buffer.getHumanPopulation();
        float[] agriArr = buffer.getBiomassAgriculture();
        float[] capArr = buffer.getResourceCapital();
        float[] metalArr = buffer.getMetalResource();
        float[] gasArr = buffer.getResourceGas();
        float[] coalArr = buffer.getResourceCoal();

        int haberBoschActive = 0;

        for (int i = 0; i < size; i++) {
            double pop = bioHuman[i];
            double baseBiomass = agriArr[i];
            if (baseBiomass <= 0.0 || pop <= 0.0) continue;

            double planarCellAreaKm2 = org.ether.society.model.SpatialSurfaceHelper.resolveCellAreaKm2(buffer, i);
            double areaScale = Math.max(0.05, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
            double minMinedOreScaled = 10.0 * areaScale;
            double baselineN = 5.0 * areaScale;
            double industrialBonusN = 45.0 * areaScale;
            double soilNBase = 20.0 * areaScale;
            double soilPBase = 15.0 * areaScale;
            double soilKBase = 15.0 * areaScale;
            double nNorm = 50.0 * areaScale;
            double pNorm = 25.0 * areaScale;
            double kNorm = 25.0 * areaScale;

            double capital = capArr[i];
            double capPerCap = capital / Math.max(1.0, pop);
            double cultivationFactor = Math.tanh(capPerCap / 5.0);
            if (cultivationFactor <= 0.001) continue;

            double powerPerCapita = PhysicalEnergyGridEngine.calculatePerCapitaMechanicalPowerWatts(buffer, i);
            double metalOre = metalArr[i];

            double extractedMiningP = Math.min(metalOre * 0.05, minMinedOreScaled);
            double extractedMiningK = Math.min(metalOre * 0.05, minMinedOreScaled);
            double totalMinedOre = (extractedMiningP + extractedMiningK) * dtFactor;
            metalArr[i] = (float) Math.max(0.0, metalOre - totalMinedOre);

            double haberBoschShare = 1.0 / (1.0 + Math.exp(-0.004 * (powerPerCapita - HABER_BOSCH_POWER_WATTS)));
            double bioFixationN = Math.max(0.0, nNorm - soilNBase) * (1.0 - haberBoschShare);
            // Lavoisier feedstock debit for Haber-Bosch NH3 synthesis (Smil 2001: e_NH3 = 35 GJ/t N; gas 50 GJ/t, coal 24 GJ/t)
            double realizedHaberBoschShare = 0.0;
            if (haberBoschShare > 1.0e-3) {
                double targetNitrogenTonnes = industrialBonusN * haberBoschShare * safeDt;
                double requiredEnthalpyGJ = targetNitrogenTonnes * 35.0;
                double suppliedEnthalpyGJ = 0.0;
                double maxStockFrac = Math.min(0.05, 0.02 * safeDt);
                if (gasArr != null && i < gasArr.length && gasArr[i] > 0.0f && requiredEnthalpyGJ > 0.0) {
                    double debitedGasT = Math.min(gasArr[i] * maxStockFrac, requiredEnthalpyGJ / 50.0);
                    gasArr[i] = (float) Math.max(0.0, gasArr[i] - debitedGasT);
                    suppliedEnthalpyGJ += debitedGasT * 50.0;
                }
                double remGJ = Math.max(0.0, requiredEnthalpyGJ - suppliedEnthalpyGJ);
                if (remGJ > 0.0 && coalArr != null && i < coalArr.length && coalArr[i] > 0.0f) {
                    double debitedCoalT = Math.min(coalArr[i] * maxStockFrac, remGJ / 24.0);
                    coalArr[i] = (float) Math.max(0.0, coalArr[i] - debitedCoalT);
                    suppliedEnthalpyGJ += debitedCoalT * 24.0;
                }
                // Strictly Lavoisier-conserving: gas/coal stocks arrive via local deposits or FluxKernel multi-commodity trade
                double localFuelShare = requiredEnthalpyGJ > 1.0e-9 ? Math.clamp(suppliedEnthalpyGJ / requiredEnthalpyGJ, 0.0, 1.0) : 0.0;
                realizedHaberBoschShare = haberBoschShare * localFuelShare;
                if (realizedHaberBoschShare > 0.5) {
                    haberBoschActive++;
                }
            }
            double synthesizedN = baselineN + bioFixationN + (industrialBonusN * realizedHaberBoschShare);

            // Mitscherlich-Liebig saturating industrial NPK response: phosphate/potash industrial fertilization scales with Haber-Bosch
            double industrialPKBonus = 20.0 * areaScale * realizedHaberBoschShare;
            double effectiveSoilN = soilNBase + synthesizedN;
            double effectiveSoilP = Math.min(pNorm * 2.2, soilPBase + extractedMiningP + industrialPKBonus);
            double effectiveSoilK = Math.min(kNorm * 2.2, soilKBase + extractedMiningK + industrialPKBonus);

            double liebigFactor = Math.min(effectiveSoilN / nNorm, Math.min(effectiveSoilP / pNorm, effectiveSoilK / kNorm));

            double arableBiomeFactor = calculateContinuousArableSuitability(buffer, i);
            double laborCultivatedBiomass = pop * (580.0 + 150.0 * Math.min(4.0, Math.log1p(capPerCap / 50.0)));
            float tempC = buffer.getTemperature() != null ? buffer.getTemperature()[i] : 15.0f;
            float rainMm = buffer.getRainfall() != null ? buffer.getRainfall()[i] : 800.0f;
            double miamiNpp = org.ether.society.core.dod.EnvironmentalKernel.calculateMiamiNPP(tempC, rainMm);
            double nppLandCeilingKg = miamiNpp * Math.max(1e-3, planarCellAreaKm2) * 250.0 * arableBiomeFactor;
            double landCeiling = (planarCellAreaKm2 < 5.0)
                    ? (25.0 * areaScale * arableBiomeFactor)
                    : Math.max(laborCultivatedBiomass * 1.5, nppLandCeilingKg);
            double maxCellBiomass = landCeiling;
            double potentialBiomass = (planarCellAreaKm2 < 5.0)
                    ? (25.0 * areaScale * arableBiomeFactor)
                    : Math.max(25.0 * areaScale * arableBiomeFactor, laborCultivatedBiomass);
            double targetYield = potentialBiomass * liebigFactor;

            double updatedBiomass;
            if (baseBiomass <= 0.0) {
                updatedBiomass = 0.0;
            } else if (baseBiomass <= targetYield) {
                updatedBiomass = baseBiomass + relaxationRate * (targetYield - baseBiomass);
            } else {
                updatedBiomass = baseBiomass - terraceMaintenanceDecay * (baseBiomass - targetYield);
            }
            agriArr[i] = (float) Math.clamp(updatedBiomass, 0.0, maxCellBiomass * 1.25);
        }

        if (haberBoschActive > 0) {
            logger.debug("NPK Engine: Haber-Bosch industrial nitrogen synthesis active across {} power grid cells.", haberBoschActive);
        }
    }
}
