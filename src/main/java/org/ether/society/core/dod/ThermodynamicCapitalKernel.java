/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.SimulationTimeStep;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.OrganismBiophysicalProfile;
import org.ether.society.model.PhysicalConstants;
import org.ether.society.model.PhysicalUnitsHelper;

/**
 * <h1>Law 3 — Pure-Flux Bi-Class Thermodynamic Capital, Allen Relative Prices &amp; Entropy Kernel</h1>
 * <p>
 * Completely eliminates prescribed equilibrium targets ({@code kStar}) and scalar {@code Pi_P} threshold
 * dead zones ({@code LIM-08}, {@code LIM-11}). Physical capital is decomposed into two thermodynamically
 * distinct conserved stocks:
 * </p>
 * <ul>
 *   <li><b>Passive Structural Capital</b> \(K_{\text{struct}}\) [kg]: housing, granaries, roads, canals,
 *       ports, and urban fabric. Reduces mortality, increases storage and conductance \(G_{ij}\), requires
 *       entropic maintenance, and <i>never</i> ignites fossil fuels.</li>
 *   <li><b>Active Exergy Converters</b> \(K_{\text{conv}}\) [kg] with intensive power-to-mass density
 *       \(\psi_{\text{conv}}\) [W/kg] (Smil 2017): waterwheels, mills, furnaces, steam engines, turbines,
 *       internal combustion engines, and aerospace propulsion.</li>
 * </ul>
 * <p>
 * Investment flows strictly from craft labor (\(\theta_{\text{craft}} N\)) and useful work surplus \(U_i\)
 * bounded by Lavoisier/Krausmann material debits, split between \(K_{\text{struct}}\) and \(K_{\text{conv}}\)
 * by Robert Allen's (2009) relative factor-price ratio \(w_{\text{real}} / (p_{\text{fuel}} c_{\text{conv}})\)
 * and local non-rival know-how ({@code informationBits}). Entropic depreciation is governed by Chaisson's
 * (2001, 2011) free energy rate density \(\Phi_m = P_{\text{tot}} / (N M_b + K_{\text{struct}} + K_{\text{conv}})\)
 * and Kleidon's (2016) irreversible entropy production \(\dot{S}_{\text{irr}}\).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class ThermodynamicCapitalKernel {

    private static final double COAL_LHV_GJ_T = 24.0;
    private static final double OIL_LHV_GJ_T = 42.0;
    private static final double GAS_LHV_GJ_T = 50.0;
    private static final double URANIUM_LHV_GJ_T = 500_000.0;
    private static final double WOOD_LHV_GJ_T = 15.0;

    /**
     * Executes one pure-flux thermodynamic capital and energy conversion step.
     *
     * @param world    contiguous world buffer
     * @param timeStep canonical time step
     */
    public void tick(WorldBuffer world, SimulationTimeStep timeStep) {
        if (world == null) {
            return;
        }
        double dtYears = timeStep != null ? timeStep.dtYears() : (1.0 / 12.0);
        tickWithDtYears(world, dtYears);
    }

    /**
     * Populates instantaneous steady-state thermodynamic fluxes ({@code energyFire}, {@code fossilEnergyFlux},
     * {@code usefulWorkFlux}, and {@code entropyProductionRate}) at \(t_0\) directly from already-installed
     * converter capital \(K_{\text{conv}}\), power-to-mass density \(\psi_{\text{conv}}\), non-rival
     * {@code informationBits}, and local fuel stocks, with <strong>zero stock debit</strong>.
     *
     * <p>Eliminates the cold-start warm-up artifact where industrial scenarios (\(1800, 1914, 1950\,\text{CE}\))
     * began at \(0\,\text{GJ/yr}\) fossil combustion at \(t = 0\) and required \(\sim 1.5\,\text{yr}\) of
     * exponential relaxation before matching active industrial output, while naturally remaining \(0\) in all
     * pre-industrial epochs where {@code steamEngineAccess} \(\approx 0\).</p>
     *
     * @param world DOD world buffer already populated with population, capital, and resource stocks
     */
    public static void initializeEquilibriumFluxes(WorldBuffer world) {
        if (world == null || world.getCapacity() <= 0) {
            return;
        }
        world.ensureBiClassCapitalInitialized();
        int cap = world.getCapacity();
        double seaLevelM = world.getDynamicSeaLevelM();
        float[] elevArr = world.getElevation();
        float[] popArr = world.getHumanPopulation();
        float[] kConvArr = world.getCapitalConverter();
        float[] psiConvArr = world.getConverterPowerDensity();
        float[] infoArr = world.getInformationBits();
        float[] tempArr = world.getTemperature();
        float[] woodArr = world.getWoodResource();
        float[] bioNatArr = world.getBiomassNatural();
        float[] bioLiveArr = world.getBiomassLivestock();
        float[] riverArr = world.getRiverDischarge();
        float[] metalArr = world.getMetalResource();
        float[] coalArr = world.getResourceCoal();
        float[] oilArr = world.getResourceOil();
        float[] gasArr = world.getResourceGas();
        float[] uraniumArr = world.getResourceUranium();
        float[] outcropArr = world.getCoalOutcropFraction();
        float[] energyFireArr = world.getEnergyFire();
        float[] fossilFluxArr = world.getFossilEnergyFlux();
        float[] usefulWorkArr = world.getUsefulWorkFlux();
        float[] entropyArr = world.getEntropyProductionRate();

        OrganismBiophysicalProfile organism = world.getOrganismProfile();
        double basalPowerW = Math.max(1.0e-9, organism.basalMetabolicPowerWatts());
        double basalInfo = Math.max(1.0, organism.basalInformationBitsPerIndividual());

        for (int i = 0; i < cap; i++) {
            double pop = popArr[i];
            if (elevArr[i] <= seaLevelM || pop <= 0.001) {
                continue;
            }
            double kConv = Math.max(0.0, kConvArr[i]);
            double psiConv = Math.max(1.5, psiConvArr[i]);
            double tempK = PhysicalUnitsHelper.celsiusToKelvin(tempArr[i]);
            double infoBits = Math.max(basalInfo, infoArr[i]);
            double logPiI = Math.log1p(infoBits / basalInfo);
            double tExtract = Math.clamp(world.getThetaExtract()[i], 0.0, 1.0);
            double tCraft = Math.clamp(world.getThetaCraft()[i], 0.0, 1.0);

            double coalT = Math.max(0.0, coalArr[i]);
            double oilT = Math.max(0.0, oilArr[i]);
            double gasT = Math.max(0.0, gasArr[i]);
            double uranT = Math.max(0.0, uraniumArr[i]);
            double metalT = Math.max(0.0, metalArr[i]);
            double outcropShare = Math.clamp(outcropArr[i], 0.0, 1.0);
            FuelAccessProfile access = computeFuelAccessProfile(psiConv, logPiI, outcropShare, tempK);
            double steamEngineAccess = access.steamEngineAccess();
            double deepMiningAccess = access.deepMiningAccess();
            double oilEngineAccess = access.oilEngineAccess();
            double nuclearAccess = access.nuclearAccess();

            double woodAvailT = Math.max(0.0, woodArr[i]);
            double natAvailT = Math.max(0.0, bioNatArr[i]);
            double fossilHearthSub = 0.82 * steamEngineAccess * Math.tanh((coalT + gasT) / (8.0 * pop + 20.0));
            // Newton's Law of Cooling / Heating Degree Days (Smil 2017; Leach 1992):
            // Universal cooking baseline (~0.55 * P_basal ~ 60 W/cap) + climate space-heating proportional to softplus(18 - T_C).
            double tempC = tempArr[i];
            double heatingDegC = SmoothMath.softplus(18.0 - tempC, 2.0);
            double baseHearthW = organism.powerWattsForRatio(0.55) + organism.powerWattsForRatio(0.14) * heatingDegC;
            double desiredWoodHearthW = baseHearthW * (1.0 - fossilHearthSub) * ((woodAvailT + natAvailT) / (woodAvailT + natAvailT + 0.05 * pop + 1.0));
            double desiredWoodHearthGJPerYr = PhysicalUnitsHelper.wattsToGjPerYear(pop * desiredWoodHearthW);
            double woodCapGJPerYr = (woodAvailT + natAvailT) * WOOD_LHV_GJ_T;
            double hearthGJPerYr = Math.min(woodCapGJPerYr, desiredWoodHearthGJPerYr);
            double fossilHearthDirectW = pop * baseHearthW * fossilHearthSub;

            double livePerCap = Math.max(0.0, bioLiveArr[i]) / pop;
            double draftShaftW = pop * organism.powerWattsForRatio(0.65) * (livePerCap / (livePerCap + 0.25));
            double hydroPotentialW = Math.max(0.0, riverArr[i]) * 250.0;
            double operatorCapW = pop * 0.55 * (tCraft + tExtract + 0.15) * psiConv * 12.0 * (1.0 + 0.25 * logPiI);
            double activeConvCapacityW = Math.min(kConv * psiConv * 0.008, operatorCapW);
            double renewableShaftW = Math.min(activeConvCapacityW * 0.45, hydroPotentialW + pop * 18.0 * Math.tanh(kConv / (pop * 80.0 + 1.0)));

            double tHotK = access.tHotK();
            double etaThermal = access.etaThermal();

            double metalFactor = metalT / (metalT + 1.0);
            double directOutcropHeatW = pop * 5.0 * outcropShare * SmoothMath.sigmoid(logPiI, 4.2, 0.5) * metalFactor + fossilHearthDirectW;
            double thermalDemandShaftW = Math.max(0.0, activeConvCapacityW - renewableShaftW) * steamEngineAccess * metalFactor;
            double actualFossilThermalGJPerYr = 0.0;
            double fossilShaftW = 0.0;
            if ((thermalDemandShaftW > 1.0 || directOutcropHeatW > 1.0) && (coalT > 0.0 || oilT > 0.0 || gasT > 0.0 || uranT > 0.0)) {
                double reqShaftThermalGJ = PhysicalUnitsHelper.wattsToGjPerYear(thermalDemandShaftW / etaThermal);
                double reqDirectHeatGJ = PhysicalUnitsHelper.wattsToGjPerYear(directOutcropHeatW);
                double reqThermalGJ = reqShaftThermalGJ + reqDirectHeatGJ;
                double extractWorkers = pop * 0.55 * (tExtract + 0.03);
                double coalLaborCapT = extractWorkers * (40.0 + 1.8 * psiConv);
                double oilGasLaborCapT = extractWorkers * (25.0 + 1.5 * psiConv);
                double coalUseT = Math.min(Math.min(coalT * 0.012 * deepMiningAccess, coalLaborCapT), reqThermalGJ / COAL_LHV_GJ_T);
                double remGJ = Math.max(0.0, reqThermalGJ - coalUseT * COAL_LHV_GJ_T);
                double oilUseT = Math.min(Math.min(oilT * 0.012 * oilEngineAccess, oilGasLaborCapT), remGJ / OIL_LHV_GJ_T);
                remGJ = Math.max(0.0, remGJ - oilUseT * OIL_LHV_GJ_T);
                double gasUseT = Math.min(Math.min(gasT * 0.012 * oilEngineAccess, oilGasLaborCapT), remGJ / GAS_LHV_GJ_T);
                remGJ = Math.max(0.0, remGJ - gasUseT * GAS_LHV_GJ_T);
                double uranUseT = Math.min(uranT * 0.010 * nuclearAccess, remGJ / URANIUM_LHV_GJ_T);

                actualFossilThermalGJPerYr = coalUseT * COAL_LHV_GJ_T + oilUseT * OIL_LHV_GJ_T
                        + gasUseT * GAS_LHV_GJ_T + uranUseT * URANIUM_LHV_GJ_T;
                double shaftShare = (reqThermalGJ > 1.0e-6) ? (reqShaftThermalGJ / reqThermalGJ) : 0.0;
                fossilShaftW = PhysicalUnitsHelper.gjPerYearToWatts(actualFossilThermalGJPerYr * shaftShare) * etaThermal;
            }

            double totalFireGJPerYr = hearthGJPerYr + actualFossilThermalGJPerYr;
            energyFireArr[i] = (float) totalFireGJPerYr;
            fossilFluxArr[i] = (float) actualFossilThermalGJPerYr;

            double somaticWorkW = pop * basalPowerW * 0.22;
            double totalUsefulW = somaticWorkW + draftShaftW + renewableShaftW + fossilShaftW;
            usefulWorkArr[i] = (float) PhysicalUnitsHelper.wattsToGjPerYear(totalUsefulW);

            double totalPowerW = pop * basalPowerW + PhysicalUnitsHelper.gjPerYearToWatts(totalFireGJPerYr) + draftShaftW + renewableShaftW;
            double fossilPowerW = PhysicalUnitsHelper.gjPerYearToWatts(actualFossilThermalGJPerYr);
            double sDotIrr = fossilPowerW * (1.0 / tempK - 1.0 / Math.max(tempK + 30.0, tHotK))
                    + (totalPowerW - fossilPowerW) / tempK;
            entropyArr[i] = (float) Math.max(0.0, sDotIrr);
        }
    }

    /**
     * Executes one pure-flux thermodynamic capital and energy conversion step with explicit {@code dtYears}.
     *
     * @param world   contiguous world buffer
     * @param dtYears time step in Julian years
     */
    public void tickWithDtYears(WorldBuffer world, double dtYears) {
        if (world == null || dtYears <= 0.0) {
            return;
        }
        world.ensureBiClassCapitalInitialized();

        int cap = world.getCapacity();
        if (cap == 0) {
            return;
        }
        double seaLevelM = world.getDynamicSeaLevelM();

        float[] popArr = world.getHumanPopulation();
        float[] kStructArr = world.getCapitalStructural();
        float[] kConvArr = world.getCapitalConverter();
        float[] psiConvArr = world.getConverterPowerDensity();
        float[] humanCapArr = world.getHumanCapital();
        float[] infoArr = world.getInformationBits();
        float[] thetaForageArr = world.getThetaForage();
        float[] thetaPastoralArr = world.getThetaPastoral();
        float[] thetaCraftArr = world.getThetaCraft();
        float[] realWageArr = world.getRealWageBasket();
        float[] tempArr = world.getTemperature();
        float[] riverArr = world.getRiverDischarge();
        float[] woodArr = world.getWoodResource();
        float[] bioNatArr = world.getBiomassNatural();
        float[] bioLiveArr = world.getBiomassLivestock();
        float[] metalArr = world.getMetalResource();
        float[] clayArr = world.getClayResource();
        float[] coalArr = world.getResourceCoal();
        float[] oilArr = world.getResourceOil();
        float[] gasArr = world.getResourceGas();
        float[] uraniumArr = world.getResourceUranium();
        float[] outcropArr = world.getCoalOutcropFraction();
        float[] energyFireArr = world.getEnergyFire();
        float[] fossilFluxArr = world.getFossilEnergyFlux();
        float[] metalFluxArr = world.getMetalExtractionFlux();
        float[] usefulWorkArr = world.getUsefulWorkFlux();
        float[] entropyArr = world.getEntropyProductionRate();
        float[] complexityArr = world.getInstitutionalComplexity();
        float[] giniArr = world.getGiniIndex();
        float[] lifespanArr = world.getLifespan();

        OrganismBiophysicalProfile organism = world.getOrganismProfile();
        double bodyMassKg = Math.max(1.0e-9, organism.adultBodyMassKg());
        double basalPowerW = Math.max(1.0e-9, organism.basalMetabolicPowerWatts());
        double basalInfo = Math.max(1.0, organism.basalInformationBitsPerIndividual());
        double rKin = organism.meanKinRelatedness();
        double giniRelax = 1.0 - Math.exp(-0.08 * dtYears);
        // Bi-class composite embodied energy (Hammond & Jones ICE v2.0; Smil 2017; Krausmann et al. 2017):
        // K_struct (engineered structural fabric: brick, timber, concrete, structural steel) ~ 6.0 MJ/kg;
        // K_conv (active prime movers, turbines, engines, precision steel/copper machinery) ~ 25.0 MJ/kg.
        double embodiedStructGjPerKg = PhysicalUnitsHelper.megajoulesToGigajoules(6.0);
        double embodiedConvGjPerKg = PhysicalUnitsHelper.megajoulesToGigajoules(25.0);
        double fluxRelax = 1.0 - Math.exp(-2.0 * dtYears);

        float[] elevArr = world.getElevation();
        for (int i = 0; i < cap; i++) {
            if (elevArr[i] <= seaLevelM && popArr[i] <= 0.001f) {
                continue;
            }
            double pop = popArr[i];
            double kStruct = Math.max(0.0, kStructArr[i]);
            double kConv = Math.max(0.0, kConvArr[i]);
            double externalCap = Math.max(0.0, world.getResourceCapital()[i]);
            double biClassSum = kStruct + kConv;
            if (Math.abs(externalCap - biClassSum) > 1.0e-3) {
                if (biClassSum > 1.0e-6) {
                    double ratio = externalCap / biClassSum;
                    kStruct *= ratio;
                    kConv *= ratio;
                } else {
                    kStruct = externalCap;
                }
            }
            double psiConv = Math.max(1.5, psiConvArr[i]);

            if (pop <= 0.001) {
                // Uninhabited ruins decay purely via physical entropy
                double decayS = Math.exp(-0.045 * dtYears);
                double decayC = Math.exp(-0.08 * dtYears);
                kStructArr[i] = (float) (kStruct * decayS);
                kConvArr[i] = (float) (kConv * decayC);
                world.syncTotalCapitalSlot(i);
                energyFireArr[i] *= (float) (1.0 - fluxRelax);
                fossilFluxArr[i] *= (float) (1.0 - fluxRelax);
                usefulWorkArr[i] *= (float) (1.0 - fluxRelax);
                metalFluxArr[i] *= (float) (1.0 - fluxRelax);
                entropyArr[i] *= (float) (1.0 - fluxRelax);
                continue;
            }

            double tempK = PhysicalUnitsHelper.celsiusToKelvin(tempArr[i]);
            double infoBits = Math.max(basalInfo, infoArr[i]);
            double logPiI = Math.log1p(infoBits / basalInfo);
            double tExtract = Math.clamp(world.getThetaExtract()[i], 0.0, 1.0);
            double tCraft = Math.clamp(thetaCraftArr[i], 0.0, 1.0);
            double tCoord = world.getThetaCoord(i);
            double realWage = Math.max(0.25, realWageArr[i]);

            // --- 1. Real Primary Energy Conversion Bounded by Installed Converters K_conv & Fuel Stocks ---
            double coalT = Math.max(0.0, coalArr[i]);
            double oilT = Math.max(0.0, oilArr[i]);
            double gasT = Math.max(0.0, gasArr[i]);
            double uranT = Math.max(0.0, uraniumArr[i]);
            double metalT = Math.max(0.0, metalArr[i]);
            double outcropShare = Math.clamp(outcropArr[i], 0.0, 1.0);
            FuelAccessProfile access = computeFuelAccessProfile(psiConv, logPiI, outcropShare, tempK);
            double steamEngineAccess = access.steamEngineAccess();
            double deepMiningAccess = access.deepMiningAccess();
            double oilEngineAccess = access.oilEngineAccess();
            double nuclearAccess = access.nuclearAccess();

            // 1a. Domestic hearth cooking & space heating (Newton's Law of Cooling / Heating Degree Days; Smil 2017; Leach 1992):
            // Universal cooking baseline (~0.55 * P_basal ~ 60 W/cap) + climate-driven space heating proportional to softplus(18 - T_C),
            // smoothly substituted by coal/gas once deep-mine fossil networks exist (Wrigley 2010).
            double woodAvailT = Math.max(0.0, woodArr[i]);
            double natAvailT = Math.max(0.0, bioNatArr[i]);
            double fossilHearthSub = 0.82 * steamEngineAccess * Math.tanh((coalT + gasT) / (8.0 * pop + 20.0));
            double tempC = tempArr[i];
            double heatingDegC = SmoothMath.softplus(18.0 - tempC, 2.0);
            double baseHearthW = organism.powerWattsForRatio(0.55) + organism.powerWattsForRatio(0.14) * heatingDegC;
            double desiredWoodHearthW = baseHearthW * (1.0 - fossilHearthSub) * ((woodAvailT + natAvailT) / (woodAvailT + natAvailT + 0.05 * pop + 1.0));
            double desiredWoodHearthGJ = PhysicalUnitsHelper.wattsToGjPerYear(pop * desiredWoodHearthW) * dtYears;
            double woodDebitT = Math.min(woodAvailT, desiredWoodHearthGJ / WOOD_LHV_GJ_T);
            double natDebitT = Math.min(natAvailT, Math.max(0.0, desiredWoodHearthGJ / WOOD_LHV_GJ_T - woodDebitT));
            woodArr[i] = (float) Math.max(0.0, woodAvailT - woodDebitT);
            bioNatArr[i] = (float) Math.max(0.0, natAvailT - natDebitT);
            double hearthGJPerYr = ((woodDebitT + natDebitT) * WOOD_LHV_GJ_T) / Math.max(1.0e-6, dtYears);
            double fossilHearthDirectW = pop * baseHearthW * fossilHearthSub;

            // 1b. Draft animal & hydraulic/wind renewable shaft power (strictly bounded by livestock, rivers, load factor & operators)
            double livePerCap = Math.max(0.0, bioLiveArr[i]) / pop;
            double draftShaftW = pop * organism.powerWattsForRatio(0.65) * (livePerCap / (livePerCap + 0.25));
            double hydroPotentialW = Math.max(0.0, riverArr[i]) * 250.0;
            // Fleet-wide Smil (2017) continuous duty factor (~0.8% net continuous mechanical output across total
            // converter + equipment mass over 8,760 h/yr, accounting for passive chassis/frames and transport/industrial
            // utilization cycles), bounded by active craft/extraction operators.
            double operatorCapW = pop * 0.55 * (tCraft + tExtract + 0.15) * psiConv * 12.0 * (1.0 + 0.25 * logPiI);
            double activeConvCapacityW = Math.min(kConv * psiConv * 0.008, operatorCapW);
            double renewableShaftW = Math.min(activeConvCapacityW * 0.45, hydroPotentialW + pop * 18.0 * Math.tanh(kConv / (pop * 80.0 + 1.0)));

            // 1c. Fossil & Nuclear Heat Engines: Carnot thermal efficiency from shared FuelAccessProfile
            double tHotK = access.tHotK();
            double etaThermal = access.etaThermal();

            double metalFactor = metalT / (metalT + 1.0);
            double directOutcropHeatW = pop * 5.0 * outcropShare * SmoothMath.sigmoid(logPiI, 4.2, 0.5) * metalFactor + fossilHearthDirectW;
            double thermalDemandShaftW = Math.max(0.0, activeConvCapacityW - renewableShaftW) * steamEngineAccess * metalFactor;
            double actualFossilThermalGJPerYr = 0.0;
            double fossilShaftW = 0.0;
            if ((thermalDemandShaftW > 1.0 || directOutcropHeatW > 1.0) && (coalT > 0.0 || oilT > 0.0 || gasT > 0.0 || uranT > 0.0)) {
                double reqShaftThermalGJ = PhysicalUnitsHelper.wattsToGjPerYear(thermalDemandShaftW / etaThermal) * dtYears;
                double reqDirectHeatGJ = PhysicalUnitsHelper.wattsToGjPerYear(directOutcropHeatW) * dtYears;
                double reqThermalGJ = reqShaftThermalGJ + reqDirectHeatGJ;
                // Hubbert geological depletion ceiling (~1.2%/yr max basin drawdown) AND extraction-workforce cap:
                // prevents 1914 8x overshoot and 1980 premature coal/oil exhaustion while sustaining 1950->2025 growth.
                double coalUseT = Math.min(
                        computeExtractableFossilTonnes(coalT, pop, tExtract, psiConv, deepMiningAccess, dtYears, false),
                        reqThermalGJ / COAL_LHV_GJ_T);
                double remGJ = Math.max(0.0, reqThermalGJ - coalUseT * COAL_LHV_GJ_T);
                double oilUseT = Math.min(
                        computeExtractableFossilTonnes(oilT, pop, tExtract, psiConv, oilEngineAccess, dtYears, true),
                        remGJ / OIL_LHV_GJ_T);
                remGJ = Math.max(0.0, remGJ - oilUseT * OIL_LHV_GJ_T);
                double gasUseT = Math.min(
                        computeExtractableFossilTonnes(gasT, pop, tExtract, psiConv, oilEngineAccess, dtYears, true),
                        remGJ / GAS_LHV_GJ_T);
                remGJ = Math.max(0.0, remGJ - gasUseT * GAS_LHV_GJ_T);
                double uranUseT = Math.min(uranT * Math.min(1.0, 0.010 * dtYears) * nuclearAccess, remGJ / URANIUM_LHV_GJ_T);

                coalArr[i] = (float) Math.max(0.0, coalT - coalUseT);
                oilArr[i] = (float) Math.max(0.0, oilT - oilUseT);
                gasArr[i] = (float) Math.max(0.0, gasT - gasUseT);
                uraniumArr[i] = (float) Math.max(0.0, uranT - uranUseT);

                double burnedGJ = coalUseT * COAL_LHV_GJ_T + oilUseT * OIL_LHV_GJ_T
                        + gasUseT * GAS_LHV_GJ_T + uranUseT * URANIUM_LHV_GJ_T;
                actualFossilThermalGJPerYr = burnedGJ / Math.max(1.0e-6, dtYears);
                double shaftShare = (reqThermalGJ > 1.0e-6) ? (reqShaftThermalGJ / reqThermalGJ) : 0.0;
                fossilShaftW = PhysicalUnitsHelper.gjPerYearToWatts(actualFossilThermalGJPerYr * shaftShare) * etaThermal;
            }

            double totalFireGJPerYr = hearthGJPerYr + actualFossilThermalGJPerYr;
            energyFireArr[i] += (float) ((totalFireGJPerYr - energyFireArr[i]) * fluxRelax);
            fossilFluxArr[i] += (float) ((actualFossilThermalGJPerYr - fossilFluxArr[i]) * fluxRelax);

            // Useful mechanical/electrical/somatic work flux U_i [GJ/yr] (Ayres & Warr 2009)
            double somaticWorkW = pop * basalPowerW * 0.22;
            double totalUsefulW = somaticWorkW + draftShaftW + renewableShaftW + fossilShaftW;
            double usefulGJPerYr = PhysicalUnitsHelper.wattsToGjPerYear(totalUsefulW);
            usefulWorkArr[i] += (float) ((usefulGJPerYr - usefulWorkArr[i]) * fluxRelax);

            // --- 2. Chaisson Energy Rate Density Phi_m [W/kg] & Irreversible Entropy S_dot_irr [W/K] ---
            double totalPowerW = pop * basalPowerW + PhysicalUnitsHelper.gjPerYearToWatts(totalFireGJPerYr) + draftShaftW + renewableShaftW;
            double organizedMassKg = pop * bodyMassKg + kStruct + kConv;
            double phiM = totalPowerW / Math.max(1.0, organizedMassKg);
            double fossilPowerW = PhysicalUnitsHelper.gjPerYearToWatts(actualFossilThermalGJPerYr);
            double sDotIrr = fossilPowerW * (1.0 / tempK - 1.0 / Math.max(tempK + 30.0, tHotK))
                    + (totalPowerW - fossilPowerW) / tempK;
            entropyArr[i] = (float) Math.max(0.0, sDotIrr);

            // Thermodynamic maintenance & mobility depreciation (Tainter 1988; Kelly 2013):
            // Sedentary structures last ~65 yr (delta_0 = 1.5%/yr); active machinery ~22 yr (4.5%/yr).
            // Mobile foraging/pastoral bands (f_mob = thetaForage + thetaPastoral -> 1) cannot carry permanent
            // masonry: temporary shelters/portable toolkits turn over on a ~2-3 yr timescale (+0.45 * f_mob^3).
            double fMob = Math.clamp(
                    ((thetaForageArr != null && i < thetaForageArr.length) ? thetaForageArr[i] : 0.0)
                    + ((thetaPastoralArr != null && i < thetaPastoralArr.length) ? thetaPastoralArr[i] : 0.0),
                    0.0, 1.0);
            double maintDeficit = Math.max(0.0, 1.0 - phiM / 0.12);
            double deltaStruct = 0.015 + 0.035 * maintDeficit + 0.45 * fMob * fMob * fMob;
            double deltaConv = 0.045 + 0.055 * maintDeficit + 0.25 * fMob * fMob * fMob;

            // --- 3. Pure-Flux Physical Investment (Zero kStar) & Allen (2009) Relative-Price Split ---
            // Robert Allen (2009) & E.A. Wrigley (2010) Relative Factor-Price & Wood-Scarcity Wedge:
            // Cheap labor + abundant timber (Antiquity, Middle Ages) -> build K_struct; high wages + deforested
            // timber scarcity + cheap coal/oil + metal + know-how (18th/19th c. Britain/Ruhr) -> build K_conv.
            double localFuelAccess = Math.tanh(
                    (coalT * deepMiningAccess + (oilT + gasT) * 1.5 * oilEngineAccess) / (25.0 * pop + 50.0));
            double fuelPriceIndex = 3.5 - 2.8 * localFuelAccess; // Low fuel price near coal/oil basins
            double woodPerCapT = (woodArr[i] + bioNatArr[i] * 0.15) / Math.max(1.0, pop);
            double woodScarcityPremium = 1.0 + 0.90 * (1.0 - Math.tanh(woodPerCapT / 8.0));
            double metalAvailability = metalArr[i] / (metalArr[i] + 2.0);
            double allenRatio = (realWage / Math.max(0.4, fuelPriceIndex)) * woodScarcityPremium
                    * metalAvailability * SmoothMath.sigmoid(logPiI, 5.4, 0.55);
            double phiConv = 0.02 + 0.36 * SmoothMath.sigmoid(allenRatio, 1.35, 0.45);

            // Pure First-Law Solow (1956) / Ayres & Warr (2009) / Krausmann et al. (2017) physical capital formation:
            // usefulWorkFlux U_i is already labor-bounded via operatorCapW; net useful exergy above somatic subsistence
            // allocated by active craft workforce share (0.55 * tCraft) converts into capital mass at composite embodied
            // exergy e_eff(phiConv) [GJ/kg] (zero duplicate labor ceiling or harmonic penalty).
            double embodiedEffGjPerKg = (1.0 - phiConv) * embodiedStructGjPerKg + phiConv * embodiedConvGjPerKg;
            double somaticGJPerYr = PhysicalUnitsHelper.wattsToGjPerYear(somaticWorkW);
            double netUsefulGJPerYr = Math.max(0.0, usefulGJPerYr - 0.85 * somaticGJPerYr);
            double workSurplusGJ = netUsefulGJPerYr * Math.min(0.45, tCraft) * dtYears;
            double grossInvestKg = workSurplusGJ / embodiedEffGjPerKg;

            // Strict Lavoisier Krausmann (2017) material closure with structural timber <-> mudbrick/clay substitutability:
            // 17% structural binder/framing (nominal 7% timber + 10% clay/mudbrick; arid hydraulic & off-Earth civilizations
            // substitute adobe/clay/regolith when timber is absent, while forested regions substitute timber when clay is scarce),
            // plus 5% metal and ~78% crustal stone/sand aggregates — exact 17% mass debit with zero ex nihilo creation.
            double reqTonnes = PhysicalUnitsHelper.kgToMetricTonnes(grossInvestKg);
            double extractFrac = Math.min(0.25, 0.06 * Math.max(0.01, dtYears));
            double availWoodT = Math.max(0.0, woodArr[i]) * extractFrac;
            double availBioWoodT = Math.max(0.0, bioNatArr[i]) * 0.15 * extractFrac;
            double availClayT = Math.max(0.0, clayArr[i]) * extractFrac;
            double totalStructuralAvailT = availWoodT + availBioWoodT + availClayT;
            double structuralCap = Math.min(1.0, totalStructuralAvailT / (reqTonnes * 0.17 + 1.0e-4));
            double realizedInvestKg = grossInvestKg * structuralCap;

            double realizedT = PhysicalUnitsHelper.kgToMetricTonnes(realizedInvestKg);
            double usedMetalT = Math.min(metalArr[i] * extractFrac, realizedT * 0.05);
            double reqStructuralT = realizedT * 0.17;
            // Nominal target: 7% timber + 10% clay, with exact Lavoisier spillover to the abundant structural substitute
            double nomWoodT = Math.min(availWoodT + availBioWoodT, realizedT * 0.07);
            double nomClayT = Math.min(availClayT, realizedT * 0.10);
            double remStructT = Math.max(0.0, reqStructuralT - nomWoodT - nomClayT);
            double extraClayT = Math.min(Math.max(0.0, availClayT - nomClayT), remStructT);
            remStructT = Math.max(0.0, remStructT - extraClayT);
            double extraWoodT = Math.min(Math.max(0.0, availWoodT + availBioWoodT - nomWoodT), remStructT);
            double totalUsedWoodT = nomWoodT + extraWoodT;
            double usedWoodT = Math.min(availWoodT, totalUsedWoodT);
            double usedBioWoodT = Math.min(availBioWoodT, Math.max(0.0, totalUsedWoodT - usedWoodT));
            double usedClayT = nomClayT + extraClayT;
            metalArr[i] = (float) Math.max(0.0, metalArr[i] - usedMetalT);
            woodArr[i] = (float) Math.max(0.0, woodArr[i] - usedWoodT);
            bioNatArr[i] = (float) Math.max(0.0, bioNatArr[i] - usedBioWoodT);
            clayArr[i] = (float) Math.max(0.0, clayArr[i] - usedClayT);
            double annualMetalT = usedMetalT / Math.max(1.0e-6, dtYears);
            metalFluxArr[i] += (float) ((annualMetalT - metalFluxArr[i]) * fluxRelax);
            metalAvailability = metalArr[i] / (metalArr[i] + 2.0);

            double investStruct = realizedInvestKg * (1.0 - phiConv);
            double investConv = realizedInvestKg * phiConv;

            // L-stable pure flux integration (zero prescribed kStar!)
            double survS = Math.exp(-deltaStruct * dtYears);
            double survC = Math.exp(-deltaConv * dtYears);
            double nextStruct = kStruct * survS + investStruct * ((deltaStruct * dtYears > 1e-4) ? ((1.0 - survS) / (deltaStruct * dtYears)) : 1.0);
            double nextConv = kConv * survC + investConv * ((deltaConv * dtYears > 1e-4) ? ((1.0 - survC) / (deltaConv * dtYears)) : 1.0);

            kStructArr[i] = (float) Math.max(0.0, nextStruct);
            kConvArr[i] = (float) Math.max(0.0, nextConv);
            world.syncTotalCapitalSlot(i);

            // --- 4. Continuous Wright's Law / Smil Power-to-Mass Vintage Evolution psi_conv [W/kg] ---
            // Michaelis-Menten saturation toward Carnot/materials limit (15,000 W/kg), strictly reversible if fuels vanish.
            double highDensityFuelAccess = Math.tanh(
                    (coalT * deepMiningAccess + 1.5 * (oilT + gasT) * oilEngineAccess + 50.0 * uranT * nuclearAccess)
                            / (10.0 * pop + 20.0));
            double rawVintagePsi = 2.0
                    * Math.exp(Math.min(10.0, 0.42 * logPiI))
                    * (0.25 + 0.75 * metalAvailability)
                    * (1.0 + 1.8 * highDensityFuelAccess * Math.sqrt(Math.max(0.0, allenRatio)));
            double vintagePsi = Math.max(1.5, (15_000.0 * rawVintagePsi) / (15_000.0 + rawVintagePsi));
            double vintageWeight = (nextConv > 1.0e-3) ? Math.clamp(investConv / (nextConv + 1.0), 0.0, 1.0) : 0.0;
            // Reversible: if fossil fuels vanish, vintagePsi drops and existing fleet depreciates back down
            double nextPsi = psiConv * (1.0 - vintageWeight) + vintagePsi * vintageWeight;
            if (nextConv < 1.0) {
                nextPsi = 2.0 + (nextPsi - 2.0) * Math.exp(-0.10 * dtYears);
            }
            psiConvArr[i] = (float) Math.clamp(nextPsi, 1.5, 15_000.0);

            // --- 5. Galor & Weil (2000) Human Capital Accumulation h_i [yr] ---
            // Formal schooling separates tiny pre-industrial scribal/administrative elites (tCoord) from mass
            // industrial/post-industrial human capital where high converter power density (psiConv) raises the
            // return to abstract education across the craft and coordination workforce (prevents Bronze-Age 60% literacy).
            double scribalSchooling = 0.45 * tCoord * SmoothMath.sigmoid(logPiI, 3.2, 0.65);
            double industrialSchooling = (tCraft + 1.5 * tCoord) * 2.1
                    * SmoothMath.sigmoid(psiConv, 35.0, 12.0)
                    * SmoothMath.sigmoid(logPiI, 5.4, 0.55);
            double targetH = 15.5 * Math.tanh((scribalSchooling + industrialSchooling)
                    * Math.clamp(lifespanArr[i] / 55.0, 0.35, 1.35));
            double hAlpha = 1.0 - Math.exp(-0.055 * dtYears); // ~18-yr generational schooling cohort turnover
            humanCapArr[i] = (float) Math.clamp(humanCapArr[i] + (targetH - humanCapArr[i]) * hAlpha, 0.0, 18.0);

            // Update institutional complexity & Hamilton-Milanovic cellular inequality Gini directly in Law 3
            // (Contract 4 single-owner unification: eliminates duplicate capital drag from CollectiveCooperationHierarchyOperator)
            double piK = organism.computeExtendedPhenotypeRatio(nextStruct + nextConv, pop);
            complexityArr[i] = (float) Math.clamp(Math.log1p(piK * 8.0 + tCoord * 12.0 + humanCapArr[i] * 0.5), 0.0, 6.0);
            if (giniArr != null && i < giniArr.length) {
                double areaScale = Math.max(1.0e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i));
                double popDensityEq = pop / areaScale;
                double surplusPotential = SmoothMath.sigmoid(piK, 0.75, 0.35) * SmoothMath.sigmoid(popDensityEq, 80.0, 30.0);
                double massEducationCompression = 0.22 * SmoothMath.sigmoid(logPiI, 5.5, 1.2);
                double targetGini = Math.clamp(
                        0.14 * (1.0 - 0.6 * rKin)
                                + (1.0 - rKin) * surplusPotential * Math.max(0.15, 0.44 * Math.tanh(piK / 6.0) - massEducationCompression),
                        0.05, 0.82);
                giniArr[i] = (float) Math.clamp(giniArr[i] + (targetGini - giniArr[i]) * giniRelax, 0.05, 0.85);
            }
        }
    }

    record FuelAccessProfile(
            double steamEngineAccess,
            double deepMiningAccess,
            double oilEngineAccess,
            double nuclearAccess,
            double tHotK,
            double etaThermal) {}

    private static double hill(double x, double halfSat, int n) {
        if (x <= 0.0) return 0.0;
        double r = x / halfSat;
        double rn = Math.pow(r, n);
        return rn / (1.0 + rn);
    }

    /**
     * Single-source-of-truth Hill/Carnot primary-energy accessibility and thermal efficiency profile
     * shared by {@link #initializeEquilibriumFluxes(WorldBuffer)} and {@link #tickWithDtYears(WorldBuffer, double)}.
     * Steep cooperative Hill-6 / Hill-10 exponents guarantee zero medieval steam leakage while
     * remaining strictly \(C^\infty\) with zero sigmoids.
     */
    static FuelAccessProfile computeFuelAccessProfile(double psiConv, double logPiI, double outcropShare, double tempK) {
        double p = Math.max(0.0, psiConv);
        double l = Math.max(0.0, logPiI);
        double steamAccess = hill(p, 34.0, 6) * hill(l, 5.85, 10);
        double deepMining = Math.max(outcropShare * 0.02, hill(p, 43.0, 6) * hill(l, 5.85, 10));
        double oilAccess = hill(p, 160.0, 6) * hill(l, 7.6, 10);
        double nuclearAccess = hill(p, 1800.0, 6) * hill(l, 9.0, 10);

        double tHotK = 390.0 + 860.0 * Math.tanh(p / 450.0);
        double etaCarnot = Math.max(0.05, 1.0 - (tempK / Math.max(tempK + 30.0, tHotK)));
        double etaSecondLaw = 0.12 + 0.52 * Math.tanh(l / 6.0);
        double etaThermal = Math.clamp(etaCarnot * etaSecondLaw, 0.015, 0.46);
        return new FuelAccessProfile(steamAccess, deepMining, oilAccess, nuclearAccess, tHotK, etaThermal);
    }

    /**
     * Single-source-of-truth physical fossil extraction ceiling [metric tonnes] over {@code dtYears},
     * jointly bounded by Hubbert geological drawdown (1.2%/yr of in-ground reserve) and local
     * extraction workforce capacity (Hubbert 1956; Smil 2017). Shared between
     * {@link ThermodynamicCapitalKernel} and {@link NetworkFlowKernel} so unmined underground seams
     * can never be teleported without miners.
     */
    static double computeExtractableFossilTonnes(double stockT, double pop, double tExtract,
                                                 double psiConv, double access, double dtYears,
                                                 boolean isHydrocarbon) {
        if (stockT <= 0.0 || pop <= 0.001 || access <= 1.0e-5 || dtYears <= 0.0) {
            return 0.0;
        }
        double extractWorkers = pop * 0.55 * (Math.clamp(tExtract, 0.0, 1.0) + 0.03);
        double p = Math.max(1.5, psiConv);
        double laborRateTPerWorkerYr = isHydrocarbon ? (25.0 + 1.5 * p) : (40.0 + 1.8 * p);
        double laborCapT = extractWorkers * laborRateTPerWorkerYr * dtYears;
        double hubbertCapT = stockT * Math.min(1.0, 0.012 * dtYears) * access;
        return Math.min(hubbertCapT, laborCapT * access);
    }
}
