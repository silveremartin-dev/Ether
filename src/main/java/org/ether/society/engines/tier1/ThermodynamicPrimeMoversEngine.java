/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.model.PhysicalConstants;
import org.ether.society.model.PhysicalUnitsHelper;

/**
 * <h1>Thermodynamic Prime Movers \(t_0\) Equilibrium Estimator</h1>
 * <p>
 * Computes initial (\(t = t_0\)) equilibrium exosomatic thermal and mechanical power flux per capita
 * directly from Carnot prime-mover physics, hydraulic head, and empirical geological/biomass stocks
 * during scenario pre-computation ({@code PreComputeBiophysicalInitHelper}).
 * </p>
 * <p>
 * Not registered in live SPI: runtime Carnot prime-mover conversion and Lavoisier fuel debits are
 * owned unconditionally and exclusively by Law 3 ({@link org.ether.society.core.dod.ThermodynamicCapitalKernel}).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.10
 */
public final class ThermodynamicPrimeMoversEngine {

    /** Lower heating value of bituminous/sub-bituminous coal (\(\text{GJ/t}\), Smil 2017). */
    public static final double COAL_LHV_GJ_PER_TONNE = 24.0;

    /** Lower heating value of crude petroleum distillates (\(\text{GJ/t}\), Smil 2017). */
    public static final double OIL_LHV_GJ_PER_TONNE = 42.0;

    /** Lower heating value of natural gas (\(\text{GJ/t}\), Smil 2017). */
    public static final double GAS_LHV_GJ_PER_TONNE = 50.0;

    /** Thermal fission energy yield of natural uranium equivalent in LWR reactors (\(\text{GJ/t}\), Smil 2017). */
    public static final double URANIUM_LHV_GJ_PER_TONNE = 500_000.0;

    /** Liquid water density \(\rho_w = 1000.0\,\text{kg/m}^3\). */
    public static final double WATER_DENSITY_KG_M3 = 1000.0;

    public ThermodynamicPrimeMoversEngine() {
        // Standalone t0 helper & unit-test fixture; NOT in live SPI (Law 3 ThermodynamicCapitalKernel is sole owner)
    }

    /**
     * Standalone single-cell Carnot/Lavoisier derivative evaluation for isolated conservation unit tests
     * (unconditional — zero {@code usefulWorkFlux} bypass, not registered in live SPI).
     */
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) return;
        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.0) return;

        var organism = buffer.getOrganismProfile();
        double bodyMassKg = Math.max(1.0e-9, organism.adultBodyMassKg());
        double basalPowerW = Math.max(1.0e-9, organism.basalMetabolicPowerWatts());
        double piK = organism.computeExtendedPhenotypeRatio(Math.max(0.0, buffer.getResourceCapital()[i]), pop);
        double metalStock = buffer.getMetalResource() != null ? Math.max(0.0, buffer.getMetalResource()[i]) : 0.0;
        double coalStock = buffer.getResourceCoal() != null ? Math.max(0.0, buffer.getResourceCoal()[i]) : 0.0;
        double oilStock = buffer.getResourceOil() != null ? Math.max(0.0, buffer.getResourceOil()[i]) : 0.0;
        double gasStock = buffer.getResourceGas() != null ? Math.max(0.0, buffer.getResourceGas()[i]) : 0.0;
        double uraniumStock = buffer.getResourceUranium() != null ? Math.max(0.0, buffer.getResourceUranium()[i]) : 0.0;

        double bioNatT = Math.max(0.0, buffer.getBiomassNatural()[i]);
        double woodResT = buffer.getWoodResource() != null ? Math.max(0.0, buffer.getWoodResource()[i]) : 0.0;
        double woodBiomassKg = PhysicalUnitsHelper.metricTonnesToKg(bioNatT + woodResT);
        double desiredWoodThermalW = woodBiomassKg > 0.0
                ? organism.powerWattsForRatio(2.185567) * (woodBiomassKg / (woodBiomassKg + (0.76923 * bodyMassKg) * pop))
                : 0.0;
        double woodThermalPowerW = 0.0;
        if (desiredWoodThermalW > 1.0e-6) {
            double desiredWoodT = (PhysicalUnitsHelper.wattsToGjPerYear(pop * desiredWoodThermalW) * dtYears) / 15.0;
            double debitedWoodResT = Math.min(woodResT, desiredWoodT);
            double debitedBioNatT = Math.min(bioNatT, Math.max(0.0, desiredWoodT - debitedWoodResT));
            if (debitedWoodResT > 0.0) acc.dWoodResource -= (float) debitedWoodResT;
            if (debitedBioNatT > 0.0) acc.dBiomassNatural -= (float) debitedBioNatT;
            woodThermalPowerW = PhysicalUnitsHelper.gjPerYearToWatts(((debitedWoodResT + debitedBioNatT) * 15.0) / Math.max(1.0e-6, dtYears)) / pop;
        }

        double animalAndMillW = computeOrganicMechanicalPowerW(organism, pop, piK,
                Math.max(0.0, buffer.getBiomassLivestock()[i] / pop),
                buffer.getElevation() != null ? Math.max(0.0, buffer.getElevation()[i]) : 0.0,
                buffer.getFreshwaterAquifer() != null ? Math.max(0.0, buffer.getFreshwaterAquifer()[i]) : 0.0);

        double actualFossilThermalWattsPerCap = 0.0;
        double actualFossilThermalGJPerYr = 0.0;
        if (metalStock > 0.0 && (coalStock > 0.0 || oilStock > 0.0 || gasStock > 0.0 || uraniumStock > 0.0)) {
            double tempC = buffer.getTemperature() != null ? buffer.getTemperature()[i] : 15.0;
            double eta = computeCarnotThermalEfficiency(tempC, piK);
            double metGate = metalStock / (metalStock + 2.0);
            double capScale = computeInstalledCapacityScale(piK);
            double coalGj = PhysicalUnitsHelper.wattsToGjPerYear(pop * (computeFuelShaftWatts(basalPowerW, capScale, metGate, piK, coalStock, 2.268041, 14.615385, 27.692308, 10.0) / eta)) * dtYears;
            double oilGj = PhysicalUnitsHelper.wattsToGjPerYear(pop * (computeFuelShaftWatts(basalPowerW, capScale, metGate, piK, oilStock, 5.360825, 33.846154, 46.153846, 5.0) / eta)) * dtYears;
            double gasGj = PhysicalUnitsHelper.wattsToGjPerYear(pop * (computeFuelShaftWatts(basalPowerW, capScale, metGate, piK, gasStock, 3.505155, 40.0, 53.846154, 5.0) / eta)) * dtYears;
            double uranGj = PhysicalUnitsHelper.wattsToGjPerYear(pop * (computeFuelShaftWatts(basalPowerW, capScale, metGate, piK, uraniumStock, 2.474227, 61.538462, 76.923077, 0.05) / 0.33)) * dtYears;
            double actualCoalT = Math.min(coalStock, coalGj / COAL_LHV_GJ_PER_TONNE);
            double actualOilT = Math.min(oilStock, oilGj / OIL_LHV_GJ_PER_TONNE);
            double actualGasT = Math.min(gasStock, gasGj / GAS_LHV_GJ_PER_TONNE);
            double actualUranT = Math.min(uraniumStock, uranGj / URANIUM_LHV_GJ_PER_TONNE);
            acc.dResourceCoal -= (float) actualCoalT;
            acc.dResourceOil -= (float) actualOilT;
            acc.dResourceGas -= (float) actualGasT;
            acc.dResourceUranium -= (float) actualUranT;
            double burnedGj = actualCoalT * COAL_LHV_GJ_PER_TONNE + actualOilT * OIL_LHV_GJ_PER_TONNE
                    + actualGasT * GAS_LHV_GJ_PER_TONNE + actualUranT * URANIUM_LHV_GJ_PER_TONNE;
            actualFossilThermalGJPerYr = burnedGj / Math.max(1.0e-6, dtYears);
            actualFossilThermalWattsPerCap = PhysicalUnitsHelper.gjPerYearToWatts(actualFossilThermalGJPerYr) / pop;
        }

        double targetGJ = PhysicalUnitsHelper.wattsToGjPerYear(pop * (woodThermalPowerW + animalAndMillW + actualFossilThermalWattsPerCap));
        double curFire = buffer.getEnergyFire() != null ? Math.max(0.0, buffer.getEnergyFire()[i]) : 0.0;
        double alpha = 1.0 - Math.exp(-3.0 * Math.max(1.0e-4, dtYears));
        acc.dEnergyFire += (float) ((targetGJ - curFire) * alpha);
        if (buffer.getFossilEnergyFlux() != null && i < buffer.getFossilEnergyFlux().length) {
            double curFossil = Math.max(0.0, buffer.getFossilEnergyFlux()[i]);
            buffer.getFossilEnergyFlux()[i] = (float) (curFossil + (actualFossilThermalGJPerYr - curFossil) * alpha);
        }
    }

    /**
     * Standalone whole-buffer tick for isolated conservation unit tests (not in live SPI).
     */
    public void tick(WorldBuffer buffer, double dtYears, double dtMonthly) {
        if (buffer == null || dtYears <= 0.0) return;
        DerivativeAccumulator acc = new DerivativeAccumulator();
        for (int i = 0; i < buffer.getCapacity(); i++) {
            acc.clear();
            accumulateCellularDerivatives(buffer, i, dtYears, dtMonthly, acc);
            if (acc.dWoodResource != 0.0f && buffer.getWoodResource() != null)
                buffer.getWoodResource()[i] = Math.max(0.0f, buffer.getWoodResource()[i] + acc.dWoodResource);
            if (acc.dBiomassNatural != 0.0f && buffer.getBiomassNatural() != null)
                buffer.getBiomassNatural()[i] = Math.max(0.0f, buffer.getBiomassNatural()[i] + acc.dBiomassNatural);
            if (acc.dResourceCoal != 0.0f && buffer.getResourceCoal() != null)
                buffer.getResourceCoal()[i] = Math.max(0.0f, buffer.getResourceCoal()[i] + acc.dResourceCoal);
            if (acc.dResourceOil != 0.0f && buffer.getResourceOil() != null)
                buffer.getResourceOil()[i] = Math.max(0.0f, buffer.getResourceOil()[i] + acc.dResourceOil);
            if (acc.dResourceGas != 0.0f && buffer.getResourceGas() != null)
                buffer.getResourceGas()[i] = Math.max(0.0f, buffer.getResourceGas()[i] + acc.dResourceGas);
            if (acc.dResourceUranium != 0.0f && buffer.getResourceUranium() != null)
                buffer.getResourceUranium()[i] = Math.max(0.0f, buffer.getResourceUranium()[i] + acc.dResourceUranium);
            if (acc.dEnergyFire != 0.0f && buffer.getEnergyFire() != null)
                buffer.getEnergyFire()[i] = Math.max(0.0f, buffer.getEnergyFire()[i] + acc.dEnergyFire);
        }
    }

    /**
     * Computes the initial ($t = t_0$) equilibrium exosomatic thermal &amp; mechanical power flux per capita
     * (\(\text{W/capita}\)) directly from Carnot prime-mover physics and empirical geological/biomass stocks.
     *
     * @param cell initialized geographic H3 cell at \(t = t_0\)
     * @return equilibrium exosomatic power per capita in Watts (\(\text{W/cap}\))
     */
    public static double computeInitialExosomaticPowerWattsPerCapita(org.ether.society.database.H3Cell cell) {
        if (cell == null) return 0.0;
        double pop = cell.getPopulationOr(0);
        if (pop <= 0.0) return 0.0;

        var organism = org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS;
        double bodyMassKg = organism.adultBodyMassKg();
        double piK = organism.computeExtendedPhenotypeRatio(cell.getResourceCapitalOr(0.0), pop);

        double woodBiomassKg = PhysicalUnitsHelper.metricTonnesToKg(
                Math.max(0.0, cell.getBiomassNaturalOr(0.0)) + Math.max(0.0, cell.getWoodResourceOr(0.0)));
        double woodThermalPowerW = woodBiomassKg > 0.0
                ? organism.powerWattsForRatio(2.185567) * (woodBiomassKg / (woodBiomassKg + (0.76923 * bodyMassKg) * pop))
                : 0.0;

        double organicMechW = computeOrganicMechanicalPowerW(organism, pop, piK,
                Math.max(0.0, cell.getBiomassLivestockOr(0.0) / pop),
                Math.max(0.0, cell.getElevationOr(0.0)),
                Math.max(0.0, cell.getFreshwaterAquiferOr(0.0)));

        return woodThermalPowerW + organicMechW + computeInitialFossilThermalWattsPerCapita(cell);
    }

    /**
     * Computes the initial ($t = t_0$) equilibrium fossil and nuclear thermal power flux per capita (\(\text{W/cap}\)).
     *
     * @param cell initialized geographic H3 cell at \(t = t_0\)
     * @return equilibrium fossil and nuclear thermal power per capita in Watts (\(\text{W/cap}\))
     */
    public static double computeInitialFossilThermalWattsPerCapita(org.ether.society.database.H3Cell cell) {
        if (cell == null) return 0.0;
        double pop = cell.getPopulationOr(0);
        if (pop <= 0.0) return 0.0;

        var organism = org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS;
        double basalPowerW = organism.basalMetabolicPowerWatts();
        double piK = organism.computeExtendedPhenotypeRatio(cell.getResourceCapitalOr(0.0), pop);
        double metalStock = cell.getResourceMetal() != null ? Math.max(0.0, cell.getResourceMetal()) : 0.0;
        double coalStock = Math.max(0.0, cell.getResourceCoalOr(0.0));
        double oilStock = Math.max(0.0, cell.getResourceOilOr(0.0));
        double gasStock = Math.max(0.0, cell.getResourceGasOr(0.0));
        double uraniumStock = Math.max(0.0, cell.getResourceUraniumOr(0.0));
        if (metalStock <= 0.0 || (coalStock <= 0.0 && oilStock <= 0.0 && gasStock <= 0.0 && uraniumStock <= 0.0)) {
            return 0.0;
        }

        double thermalEfficiency = computeCarnotThermalEfficiency(cell.getTemperatureOr(15.0), piK);
        double metallurgyGate = metalStock / (metalStock + 2.0);
        double installedCapacityScale = computeInstalledCapacityScale(piK);

        double coalShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, coalStock, 2.268041, 14.615385, 27.692308, 10.0);
        double oilShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, oilStock, 5.360825, 33.846154, 46.153846, 5.0);
        double gasShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, gasStock, 3.505155, 40.0, 53.846154, 5.0);
        double nuclearShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, uraniumStock, 2.474227, 61.538462, 76.923077, 0.05);
        return (coalShaftW + oilShaftW + gasShaftW) / thermalEfficiency + nuclearShaftW / 0.33;
    }

    private static double computeOrganicMechanicalPowerW(
            org.ether.society.model.OrganismBiophysicalProfile organism,
            double pop, double piK, double livestockPerCap, double elevM, double aquiferMm) {
        double animalPowerW = organism.powerWattsForRatio(0.670103) * (livestockPerCap / (livestockPerCap + 0.25))
                * hill(piK, 0.384615, 2);
        double hydraulicHeadM = 1.5 + Math.min(25.0, elevM * 0.015);
        double specificDischargeM3PerS = aquiferMm * 1.0e-4;
        double wheelEfficiency = 0.25 + 0.50 * hill(piK, 6.153846, 2);
        double rawHydraulicCellWatts = wheelEfficiency * WATER_DENSITY_KG_M3 * PhysicalConstants.STANDARD_GRAVITY_M_PER_S2
                * specificDischargeM3PerS * hydraulicHeadM;
        double millCapitalActivation = hill(piK, 4.0, 2);
        double millPowerW = Math.min(organism.powerWattsForRatio(0.206186) * millCapitalActivation,
                (rawHydraulicCellWatts * millCapitalActivation) / pop);
        return animalPowerW + millPowerW;
    }

    private static double computeInstalledCapacityScale(double piK) {
        return 1.0 + 6.5 * hill(piK, 120.0, 2);
    }

    private static double hill(double x, double halfSat, int n) {
        if (x <= 0.0) return 0.0;
        double rn = Math.pow(x / halfSat, n);
        return rn / (1.0 + rn);
    }

    private static double computeCarnotThermalEfficiency(double tempC, double piK) {
        double tColdK = Math.clamp(PhysicalUnitsHelper.celsiusToKelvin(tempC), 220.0, 330.0);
        double industrialPiKDepth = Math.max(0.0, piK - 14.615385);
        double tHotK = Math.max(tColdK + 60.0, 390.0 + 1450.0 * (industrialPiKDepth / (industrialPiKDepth + 43.076923)));
        double etaCarnot = 1.0 - (tColdK / tHotK);
        double secondLawEffectiveness = 0.14 + 0.38 * (industrialPiKDepth / (industrialPiKDepth + 49.230769));
        return Math.clamp(secondLawEffectiveness * etaCarnot, 0.02, 0.48);
    }

    private static double computeFuelShaftWatts(
            double basalPowerW, double installedCapacityScale, double metallurgyGate,
            double piK, double fuelStock, double powerCoeff, double piKThreshold,
            double activationScale, double halfSatStock) {
        if (fuelStock <= 0.0 || metallurgyGate <= 0.0) return 0.0;
        double activation = metallurgyGate * hill(piK, piKThreshold + 0.35 * activationScale, 4);
        double availability = fuelStock / (fuelStock + halfSatStock);
        return basalPowerW * powerCoeff * installedCapacityScale * activation * availability;
    }
}
