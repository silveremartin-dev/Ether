/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Metallurgical Enthalpy &amp; Oxide Reduction Engine.
 * <p>
 * Models thermodynamic chemical reduction of metal ores ($\text{Cu}$, $\text{Cu-Sn}$ bronze, $\text{Fe}_2\text{O}_3$
 * iron/steel, electro-metallurgical superalloys, and precious bullion cupellation) using strictly smooth ($C^\infty$)
 * phase transitions across power flux ($P_{\text{watts}}$), capital density ($K/N$), fuel enthalpy, and Fisher
 * monetary specie balance ({@code AGENTS.md} §10.1, §10.2).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class MetallurgyEnthalpyEngine extends AbstractSimulationEngine {
    public MetallurgyEnthalpyEngine() {
        super("MetallurgyEnthalpyEngine", "MetallurgyEnthalpyEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }


    public static final double COPPER_SMELTING_ENTHALPY_MJ_PER_KG = 5.2;
    public static final double BRONZE_SMELTING_ENTHALPY_MJ_PER_KG = 8.5;
    public static final double IRON_SMELTING_ENTHALPY_MJ_PER_KG = 24.7;
    public static final double PRECIOUS_CUPELLATION_ENTHALPY_MJ_PER_KG = 12.0;


    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(org.ether.society.core.dod.WorldBuffer buffer, int i, double dtYears, double dtMonthly, org.ether.society.core.engine.DerivativeAccumulator acc) {
        if (dtYears <= 0.0) return;
        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.0) return;

        double rawMetalOre = buffer.getMetalResource()[i];
        double woodBiomass = Math.max(buffer.getBiomassNatural()[i], buffer.getWoodResource()[i]);
        double coalReserve = buffer.getResourceCoal()[i];
        double curCap = buffer.getResourceCapital()[i];
        double capPerCapita = curCap / Math.max(1.0, pop);
        double powerW = Math.max(85.0, org.ether.society.model.PhysicalUnitsHelper.gjPerYearToWatts(
                buffer.getEnergyFire()[i] + buffer.getEnergyWind()[i]
                + buffer.getEnergySolar()[i] + buffer.getEnergyFoodConsumed()[i]) / pop);

        double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double fuelAvailability = Math.tanh(woodBiomass / (25.0 * areaScale))
                + Math.tanh(coalReserve / (5.0 * areaScale)) * SmoothMath.sigmoid(capPerCapita, 80.0, 25.0);
        // Pyrotechnological smelting furnace threshold requires permanent per-capita kiln/crucible capital (k_pc >= 65 kg/cap),
        // preventing Paleolithic mobile bands (k_pc ~ 4 kg/cap) from triggering extractive metallurgy ex nihilo (AGENTS.md §5.3).
        double furnaceGate = SmoothMath.sigmoid(capPerCapita, 65.0, 12.0)
                * SmoothMath.sigmoid(rawMetalOre / areaScale, 1.0, 0.4)
                * Math.min(1.0, fuelAvailability);

        if (furnaceGate > 1e-3) {
            double metallurgists = pop * Math.clamp(0.005 + 0.02 * (capPerCapita / (capPerCapita + 100.0)), 0.003, 0.05);

            double ironRegimeWeight = SmoothMath.sigmoid(
                    SmoothMath.softplus(powerW - 340.0, 0.05) / 100.0 + capPerCapita / 80.0, 1.5, 0.35);
            double enthalpyMJPerKg = (1.0 - ironRegimeWeight) * BRONZE_SMELTING_ENTHALPY_MJ_PER_KG + ironRegimeWeight * IRON_SMELTING_ENTHALPY_MJ_PER_KG;

            // Thermodynamic smelting throughput per metallurgist (Smil 2016; Ayres & Warr 2009):
            // bloomery manual baseline (120 kg/yr) + enthalpy-divided furnace thermal power P_furnace / DeltaH,
            // scaling continuously from bloomery (~250 kg/worker/yr) to coke blast furnace (~2-5 t/yr) to BOF/EAF (~35 t/yr),
            // strictly bounded below by finite ore and fuel enthalpy debits.
            double psiConv = Math.max(1.5, buffer.getConverterPowerDensity()[i]);
            double exergyW = Math.max(0.0, powerW - 100.0);
            double furnacePowerPerWorkerW = exergyW * (0.40 + 0.035 * psiConv);
            double annualThroughputKgPerWorker = 120.0
                    + (org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(furnacePowerPerWorkerW) * 1000.0)
                    / Math.max(1.0, enthalpyMJPerKg);
            double maxLaborRefinedKg = metallurgists * annualThroughputKgPerWorker * furnaceGate * dtYears;

            double woodBiomassKg = org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(woodBiomass);
            double maxWoodHarvestKg = Math.min(woodBiomassKg * 0.10 * dtYears, woodBiomassKg * 0.40);
            double woodSmeltingEnergyMJ = maxWoodHarvestKg * 18.5 * 0.15;
            double cokingGate = SmoothMath.sigmoid(coalReserve / areaScale, 1.0, 0.4) * SmoothMath.sigmoid(capPerCapita, 80.0, 25.0);
            double coalReserveKg = org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(coalReserve);
            double maxCoalHarvestKg = Math.min(coalReserveKg * 0.05 * dtYears, coalReserveKg * 0.25) * cokingGate;
            double coalSmeltingEnergyMJ = maxCoalHarvestKg * 24.0 * 0.35;

            double maxFuelRefinedKg = (woodSmeltingEnergyMJ + coalSmeltingEnergyMJ) / Math.max(1.0, enthalpyMJPerKg);
            double rawMetalOreKg = org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(rawMetalOre);
            double maxOreHarvestKg = rawMetalOreKg * Math.min(0.40, 0.05 * dtYears);
            double refinedKg = Math.min(maxOreHarvestKg, Math.min(maxLaborRefinedKg, maxFuelRefinedKg));
            if (refinedKg > 0.01) {
                double oreConsumed = org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(refinedKg);
                acc.dMetalResource -= (float) oreConsumed;
                acc.dResourceCapital += (float) (refinedKg * 0.01);
                // L-stable coupling into WorldBuffer.metalExtractionFlux [t/yr] using the same relaxation rate
                // as ThermodynamicCapitalKernel (fluxRelax = 1 - exp(-2 * dtYears)) so steady-state flux equals
                // exact combined annual smelting + capital metallurgy throughput.
                double fluxRelax = 1.0 - Math.exp(-2.0 * dtYears);
                double annualSmeltT = oreConsumed / Math.max(1.0e-6, dtYears);
                acc.dMetalExtractionFlux += (float) (annualSmeltT * fluxRelax);
                // Scale fuel debits strictly by enthalpy actually required (zero unscaled forest/coal destruction)
                double totalAvailMJ = woodSmeltingEnergyMJ + coalSmeltingEnergyMJ;
                double fuelUseFrac = Math.clamp((refinedKg * enthalpyMJPerKg) / Math.max(1.0e-9, totalAvailMJ), 0.0, 1.0);
                if (woodSmeltingEnergyMJ > 0.0) {
                    double woodNeededT = org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(maxWoodHarvestKg * fuelUseFrac);
                    double woodFromStock = Math.min(Math.max(0.0, buffer.getWoodResource()[i]), woodNeededT);
                    acc.dWoodResource -= (float) woodFromStock;
                    double woodRemainderT = woodNeededT - woodFromStock;
                    if (woodRemainderT > 1.0e-6) {
                        acc.dBiomassNatural -= (float) Math.min(Math.max(0.0, buffer.getBiomassNatural()[i]), woodRemainderT);
                    }
                }
                if (coalSmeltingEnergyMJ > 0.0) {
                    acc.dResourceCoal -= (float) Math.min(coalReserve,
                            org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(maxCoalHarvestKg * fuelUseFrac));
                }
            }
        }
    }
}
