/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.PhysicalConstants;
import org.ether.society.model.PhysicalUnitsHelper;

/**
 * <h1>Thermodynamic Prime Movers Engine</h1>
 * <p>
 * Models the physical conversion of primary environmental enthalpy and potential energy into
 * mechanical shaft work and domestic thermal flux strictly via First- and Second-Law thermodynamics:
 * </p>
 * <ul>
 *   <li><b>Carnot &amp; Second-Law Heat Engine Limit (Carnot 1824; Ayres &amp; Warr 2009)</b>:
 *       $$\eta_{\text{Carnot}} = 1 - \frac{T_C}{T_H}, \qquad \eta_{\text{th}} = \varepsilon_{\text{II}} \left(1 - \frac{T_C}{T_H}\right)$$
 *       where \(T_C\) is ambient Kelvin temperature and \(T_H\) is boiler/cylinder working fluid temperature.</li>
 *   <li><b>Hydraulic Gravitational Power (Weisbach 1845; Smil 2017)</b>:
 *       $$P_{\text{hydro}} = \eta_w \, \rho_w \, g \, Q \, H$$</li>
 *   <li><b>First-Law Fuel Enthalpy Conservation</b>:
 *       $$\Delta M_{\text{fuel}} = -\frac{\dot{W}_{\text{shaft}} \, \Delta t}{\eta_{\text{th}} \cdot \text{LHV}_{\text{fuel}}}$$
 *       with \(\text{LHV}_{\text{coal}} = 24.0\,\text{GJ/t}\) and \(\text{LHV}_{\text{oil}} = 42.0\,\text{GJ/t}\).</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.5
 */
public class ThermodynamicPrimeMoversEngine extends AbstractSimulationEngine {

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

    /**
     * Constructs the thermodynamic prime movers engine.
     */
    public ThermodynamicPrimeMoversEngine() {
        super("ThermodynamicPrimeMoversEngine", "ThermodynamicPrimeMoversEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    @Override
    public String getName() {
        return "ThermodynamicPrimeMoversEngine";
    }

    @Override
    public String getEquationsTooltip() {
        return """
               [Carnot, Weisbach & First-Law Prime Movers (Carnot 1824; Smil 2017)]
               • Carnot Thermal Limit:   η_th = ε_II · (1 - T_C / T_H)
               • Hydraulic Wheel Power:  P_hydro = η_w · ρ_w · g · Q · H
               • First-Law Fuel Debit:   ΔM_fuel = - (W_shaft · Δt) / (η_th · LHV_fuel)
               Parameters: LHV_coal = 24 GJ/t, LHV_oil = 42 GJ/t, ρ_w = 1000 kg/m^3, g = 9.80665 m/s^2
               Ref: S. Carnot (1824); R. U. Ayres & B. Warr (2009); V. Smil (2017) "Energy and Civilization"
               """;
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) {
            return;
        }
        // Ether v2 single-responsibility guard: when Law 3 (ThermodynamicCapitalKernel) is active on this cell,
        // it is the sole owner of Carnot prime-mover conversion and Lavoisier fuel debits (prevents LIM-11 double-ignition).
        if (buffer.getUsefulWorkFlux() != null && i < buffer.getUsefulWorkFlux().length && buffer.getUsefulWorkFlux()[i] > 0.0f) {
            return;
        }

        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.0) {
            return;
        }

        org.ether.society.model.OrganismBiophysicalProfile organism = buffer.getOrganismProfile();
        double bodyMassKg = Math.max(1.0e-9, organism.adultBodyMassKg());
        double basalPowerW = Math.max(1.0e-9, organism.basalMetabolicPowerWatts());

        double capital = buffer.getResourceCapital()[i];
        // Dimensionless Extended-Phenotype Mass Ratio Pi_K = K / (N * M_b) (cross-taxa invariant)
        double piK = organism.computeExtendedPhenotypeRatio(capital, pop);
        double metalStock = Math.max(0.0, buffer.getMetalResource()[i]);
        double coalStock = Math.max(0.0, buffer.getResourceCoal()[i]);
        double oilStock = Math.max(0.0, buffer.getResourceOil()[i]);
        double gasStock = buffer.getResourceGas() != null ? Math.max(0.0, buffer.getResourceGas()[i]) : 0.0;
        double uraniumStock = buffer.getResourceUranium() != null ? Math.max(0.0, buffer.getResourceUranium()[i]) : 0.0;

        // 1. Domestic firewood/biomass hearth thermal power (scaled by B_basal; 2.1856 * B_basal = 212 W for 65 kg humans)
        // Lavoisier fuel conservation (AGENTS.md §4.3): debit woodResource first, then biomassNatural at 15.0 GJ/t
        double woodResT = Math.max(0.0, buffer.getWoodResource()[i]);
        double bioNatT = Math.max(0.0, buffer.getBiomassNatural()[i]);
        double woodBiomassKg = PhysicalUnitsHelper.metricTonnesToKg(bioNatT + woodResT);
        double desiredWoodThermalW = woodBiomassKg > 0.0
                ? organism.powerWattsForRatio(2.185567) * (woodBiomassKg / (woodBiomassKg + (0.76923 * bodyMassKg) * pop))
                : 0.0;
        double woodThermalPowerW = 0.0;
        if (desiredWoodThermalW > 1.0e-6) {
            double desiredWoodGJ = PhysicalUnitsHelper.wattsToGjPerYear(pop * desiredWoodThermalW) * dtYears;
            double desiredWoodT = desiredWoodGJ / 15.0;
            double debitedWoodResT = Math.min(woodResT, desiredWoodT);
            double debitedBioNatT = Math.min(bioNatT, Math.max(0.0, desiredWoodT - debitedWoodResT));
            if (debitedWoodResT > 0.0) acc.dWoodResource -= (float) debitedWoodResT;
            if (debitedBioNatT > 0.0) acc.dBiomassNatural -= (float) debitedBioNatT;
            double actualWoodGJPerYr = ((debitedWoodResT + debitedBioNatT) * 15.0) / Math.max(1.0e-6, dtYears);
            woodThermalPowerW = PhysicalUnitsHelper.gjPerYearToWatts(actualWoodGJPerYr) / pop;
        }

        // 2. Domesticated draft animal muscular work (eta_muscle ~ 0.18, Smil 2017; scaled by Pi_K >= 0.385)
        double livestockTonnesPerCapita = Math.max(0.0, buffer.getBiomassLivestock()[i] / pop);
        double animalPowerW = organism.powerWattsForRatio(0.670103) * (livestockTonnesPerCapita / (livestockTonnesPerCapita + 0.25))
                * SmoothMath.sigmoid(piK, 0.384615, 0.184615);

        // 3. Hydraulic waterwheel & turbine power P_hydro = eta_w * rho_w * g * Q * H (Weisbach 1845)
        double elevM = buffer.getElevation() != null ? Math.max(0.0, buffer.getElevation()[i]) : 0.0;
        double hydraulicHeadM = 1.5 + Math.min(25.0, elevM * 0.015);
        double aquiferMm = buffer.getFreshwaterAquifer() != null ? Math.max(0.0, buffer.getFreshwaterAquifer()[i]) : 0.0;
        double specificDischargeM3PerS = aquiferMm * 1.0e-4;
        double wheelEfficiency = 0.25 + 0.50 * SmoothMath.sigmoid(piK, 6.153846, 2.307692);
        double rawHydraulicCellWatts = wheelEfficiency * WATER_DENSITY_KG_M3 * PhysicalConstants.STANDARD_GRAVITY_M_PER_S2
                * specificDischargeM3PerS * hydraulicHeadM;
        double millCapitalActivation = Math.tanh(SmoothMath.softplus(piK - 1.846154, 2.6) / 4.615385);
        double millPowerW = Math.min(organism.powerWattsForRatio(0.206186) * millCapitalActivation,
                (rawHydraulicCellWatts * millCapitalActivation) / pop);

        // 4. Carnot & Second-Law industrial heat engines (Carnot 1824; Ayres & Warr 2009)
        // Driven by dimensionless Pi_K (softplus sharpness scaled by M_b=65: softplus(x/65, 65*k))
        double actualFossilThermalWattsPerCap = 0.0;
        double actualFossilThermalGJPerYr = 0.0;
        if (metalStock > 0.0 && (coalStock > 0.0 || oilStock > 0.0 || gasStock > 0.0 || uraniumStock > 0.0)) {
            double tempC = buffer.getTemperature() != null ? buffer.getTemperature()[i] : 15.0;
            double thermalEfficiency = computeCarnotThermalEfficiency(tempC, piK);
            double metallurgyGate = metalStock / (metalStock + 2.0);
            double installedCapacityScale = 1.0 + 6.5 * Math.tanh(SmoothMath.softplus(piK - 15.0, 0.25) / 180.0);

            double desiredCoalShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, coalStock, 2.268041, 14.615385, 1.625, 27.692308, 10.0);
            double desiredOilShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, oilStock, 5.360825, 33.846154, 0.975, 46.153846, 5.0);
            double desiredGasShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, gasStock, 3.505155, 40.0, 0.975, 53.846154, 5.0);
            double desiredNuclearShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, uraniumStock, 2.474227, 61.538462, 0.65, 76.923077, 0.05);

            double desiredCoalThermalGJ = desiredCoalShaftW > 0.0 ? PhysicalUnitsHelper.wattsToGjPerYear(pop * (desiredCoalShaftW / thermalEfficiency)) * dtYears : 0.0;
            double desiredOilThermalGJ = desiredOilShaftW > 0.0 ? PhysicalUnitsHelper.wattsToGjPerYear(pop * (desiredOilShaftW / thermalEfficiency)) * dtYears : 0.0;
            double desiredGasThermalGJ = desiredGasShaftW > 0.0 ? PhysicalUnitsHelper.wattsToGjPerYear(pop * (desiredGasShaftW / thermalEfficiency)) * dtYears : 0.0;
            double desiredNuclearThermalGJ = desiredNuclearShaftW > 0.0 ? PhysicalUnitsHelper.wattsToGjPerYear(pop * (desiredNuclearShaftW / 0.33)) * dtYears : 0.0;

            if (desiredCoalThermalGJ > 1.0e-9 || desiredOilThermalGJ > 1.0e-9
                    || desiredGasThermalGJ > 1.0e-9 || desiredNuclearThermalGJ > 1.0e-9) {
                double actualCoalT = Math.min(coalStock, desiredCoalThermalGJ / COAL_LHV_GJ_PER_TONNE);
                double actualOilT = Math.min(oilStock, desiredOilThermalGJ / OIL_LHV_GJ_PER_TONNE);
                double actualGasT = Math.min(gasStock, desiredGasThermalGJ / GAS_LHV_GJ_PER_TONNE);
                double actualUraniumT = Math.min(uraniumStock, desiredNuclearThermalGJ / URANIUM_LHV_GJ_PER_TONNE);
                acc.dResourceCoal -= (float) actualCoalT;
                acc.dResourceOil -= (float) actualOilT;
                acc.dResourceGas -= (float) actualGasT;
                acc.dResourceUranium -= (float) actualUraniumT;
                double actualFossilThermalGJ = actualCoalT * COAL_LHV_GJ_PER_TONNE
                        + actualOilT * OIL_LHV_GJ_PER_TONNE
                        + actualGasT * GAS_LHV_GJ_PER_TONNE
                        + actualUraniumT * URANIUM_LHV_GJ_PER_TONNE;
                actualFossilThermalGJPerYr = actualFossilThermalGJ / Math.max(1.0e-6, dtYears);
                actualFossilThermalWattsPerCap = PhysicalUnitsHelper.gjPerYearToWatts(actualFossilThermalGJPerYr) / pop;
            }
        }

        double exosomaticWattsPerCapita = woodThermalPowerW + animalPowerW + millPowerW + actualFossilThermalWattsPerCap;
        double targetExosomaticGJPerYr = PhysicalUnitsHelper.wattsToGjPerYear(pop * exosomaticWattsPerCapita);
        double curFireGJPerYr = buffer.getEnergyFire()[i];
        // L-stable exponential relaxation of active combustion and fossil power fluxes (Contract 1 dt-invariant; fixes Cat A #2)
        double fireRelaxAlpha = 1.0 - Math.exp(-2.0 * dtYears);
        acc.dEnergyFire += (float) ((targetExosomaticGJPerYr - curFireGJPerYr) * fireRelaxAlpha);
        if (buffer.getFossilEnergyFlux() != null) {
            double curFossilGJPerYr = buffer.getFossilEnergyFlux()[i];
            acc.dFossilEnergyFlux += (float) ((actualFossilThermalGJPerYr - curFossilGJPerYr) * fireRelaxAlpha);
        }
    }

    /**
     * Computes the initial ($t = t_0$) equilibrium exosomatic thermal &amp; mechanical power flux per capita
     * (\(\text{W/capita}\)) directly from Carnot prime-mover physics and empirical geological/biomass stocks,
     * avoiding circular reads of uninitialized {@code energyFire}.
     *
     * @param cell initialized geographic H3 cell at \(t = t_0\)
     * @return equilibrium exosomatic power per capita in Watts (\(\text{W/cap}\))
     */
    public static double computeInitialExosomaticPowerWattsPerCapita(org.ether.society.database.H3Cell cell) {
        if (cell == null) return 0.0;
        double pop = cell.getPopulationOr(0);
        if (pop <= 0.0) return 0.0;

        org.ether.society.model.OrganismBiophysicalProfile organism =
                org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS;
        double bodyMassKg = organism.adultBodyMassKg();

        double piK = organism.computeExtendedPhenotypeRatio(cell.getResourceCapitalOr(0.0), pop);

        double woodBiomassKg = PhysicalUnitsHelper.metricTonnesToKg(
                Math.max(0.0, cell.getBiomassNaturalOr(0.0)) + Math.max(0.0, cell.getWoodResourceOr(0.0)));
        double woodThermalPowerW = woodBiomassKg > 0.0
                ? organism.powerWattsForRatio(2.185567) * (woodBiomassKg / (woodBiomassKg + (0.76923 * bodyMassKg) * pop))
                : 0.0;

        double livestockTonnesPerCapita = Math.max(0.0, cell.getBiomassLivestockOr(0.0) / pop);
        double animalPowerW = organism.powerWattsForRatio(0.670103) * (livestockTonnesPerCapita / (livestockTonnesPerCapita + 0.25))
                * SmoothMath.sigmoid(piK, 0.384615, 0.184615);

        double elevM = Math.max(0.0, cell.getElevationOr(0.0));
        double hydraulicHeadM = 1.5 + Math.min(25.0, elevM * 0.015);
        double aquiferMm = Math.max(0.0, cell.getFreshwaterAquiferOr(0.0));
        double specificDischargeM3PerS = aquiferMm * 1.0e-4;
        double wheelEfficiency = 0.25 + 0.50 * SmoothMath.sigmoid(piK, 6.153846, 2.307692);
        double rawHydraulicCellWatts = wheelEfficiency * WATER_DENSITY_KG_M3 * PhysicalConstants.STANDARD_GRAVITY_M_PER_S2
                * specificDischargeM3PerS * hydraulicHeadM;
        double millCapitalActivation = Math.tanh(SmoothMath.softplus(piK - 1.846154, 2.6) / 4.615385);
        double millPowerW = Math.min(organism.powerWattsForRatio(0.206186) * millCapitalActivation,
                (rawHydraulicCellWatts * millCapitalActivation) / pop);

        double fossilThermalW = computeInitialFossilThermalWattsPerCapita(cell);
        return woodThermalPowerW + animalPowerW + millPowerW + fossilThermalW;
    }

    /**
     * Computes the initial ($t = t_0$) equilibrium fossil and nuclear thermal power flux per capita
     * (\(\text{W/capita}\)) directly from Carnot prime-mover physics and geological fuel stocks.
     *
     * @param cell initialized geographic H3 cell at \(t = t_0\)
     * @return equilibrium fossil and nuclear thermal power per capita in Watts (\(\text{W/cap}\))
     */
    public static double computeInitialFossilThermalWattsPerCapita(org.ether.society.database.H3Cell cell) {
        if (cell == null) return 0.0;
        double pop = cell.getPopulationOr(0);
        if (pop <= 0.0) return 0.0;

        org.ether.society.model.OrganismBiophysicalProfile organism =
                org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS;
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
        double installedCapacityScale = 1.0 + 6.5 * Math.tanh(SmoothMath.softplus(piK - 15.0, 0.25) / 180.0);

        double coalShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, coalStock, 2.268041, 14.615385, 1.625, 27.692308, 10.0);
        double oilShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, oilStock, 5.360825, 33.846154, 0.975, 46.153846, 5.0);
        double gasShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, gasStock, 3.505155, 40.0, 0.975, 53.846154, 5.0);
        double nuclearShaftW = computeFuelShaftWatts(basalPowerW, installedCapacityScale, metallurgyGate, piK, uraniumStock, 2.474227, 61.538462, 0.65, 76.923077, 0.05);
        return (coalShaftW + oilShaftW + gasShaftW) / thermalEfficiency + nuclearShaftW / 0.33;
    }

    /**
     * Computes Second-Law-adjusted Carnot thermal efficiency from ambient temperature [C] and dimensionless {@code piK}.
     */
    private static double computeCarnotThermalEfficiency(double tempC, double piK) {
        double tColdK = Math.clamp(PhysicalUnitsHelper.celsiusToKelvin(tempC), 220.0, 330.0);
        double industrialPiKDepth = SmoothMath.softplus(piK - 14.615385, 1.3);
        double tHotK = Math.max(tColdK + 60.0, 390.0 + 1450.0 * (industrialPiKDepth / (industrialPiKDepth + 43.076923)));
        double etaCarnot = 1.0 - (tColdK / tHotK);
        double secondLawEffectiveness = 0.14 + 0.38 * (industrialPiKDepth / (industrialPiKDepth + 49.230769));
        return Math.clamp(secondLawEffectiveness * etaCarnot, 0.02, 0.48);
    }

    /**
     * Computes desired mechanical shaft power [W/cap] for a given fuel converter channel.
     */
    private static double computeFuelShaftWatts(
            double basalPowerW,
            double installedCapacityScale,
            double metallurgyGate,
            double piK,
            double fuelStock,
            double powerCoeff,
            double piKThreshold,
            double sharpness,
            double activationScale,
            double halfSatStock) {
        if (fuelStock <= 0.0 || metallurgyGate <= 0.0) return 0.0;
        double activation = metallurgyGate * Math.tanh(SmoothMath.softplus(piK - piKThreshold, sharpness) / activationScale);
        double availability = fuelStock / (fuelStock + halfSatStock);
        return basalPowerW * powerCoeff * installedCapacityScale * activation * availability;
    }
}
