/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.SimulationTimeStep;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.telemetry.CompiledTelemetryPlan;
import org.ether.society.core.telemetry.TelemetryAstCompiler;
import org.ether.society.core.telemetry.TelemetryEvaluationResult;
import org.ether.society.core.telemetry.TelemetrySubscription;
import org.ether.society.database.Polity;
import org.ether.society.engines.tier1.MetallurgyEnthalpyEngine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Multi-epoch physical causality tests for Lot 1 (H-14 bi-class embodied exergy & clay reserve)
 * and Lot 2 (H-08 three-regime informationSpeed, H-12 enthalpy metallurgy, H-01 Khaldun-Turchin Asabiyyah).
 */
class Lot1AndLot2PhysicalLawsTest {

    @Test
    @DisplayName("H-14: Bi-class embodied exergy sustains 1950 capital deepening while keeping Paleolithic/Medieval bounded")
    void testBiClassEmbodiedExergyAcrossEpochs() {
        WorldBuffer wb = new WorldBuffer(3);
        // Slot 0: Paleolithic nomadic band
        wb.getElevation()[0] = 200f;
        wb.getTemperature()[0] = 16f;
        wb.getHumanPopulation()[0] = 500f;
        wb.getResourceCapital()[0] = 500f * 6f;
        wb.getThetaForage()[0] = 0.90f;
        wb.getThetaCraft()[0] = 0.02f;
        wb.getWoodResource()[0] = 50_000f;
        wb.getBiomassNatural()[0] = 200_000f;
        wb.getClayResource()[0] = 5_000_000f;
        wb.getMetalResource()[0] = 0f;
        wb.getRealWageBasket()[0] = 1.0f;

        // Slot 1: 1347 Medieval agrarian cell
        wb.getElevation()[1] = 150f;
        wb.getTemperature()[1] = 13f;
        wb.getHumanPopulation()[1] = 50_000f;
        wb.getResourceCapital()[1] = 50_000f * 180f;
        wb.getThetaCraft()[1] = 0.12f;
        wb.getThetaExtract()[1] = 0.03f;
        wb.getHumanCapital()[1] = 0.8f;
        wb.getBiomassLivestock()[1] = 25_000f;
        wb.getWoodResource()[1] = 500_000f;
        wb.getBiomassNatural()[1] = 800_000f;
        wb.getClayResource()[1] = 8_000_000f;
        wb.getMetalResource()[1] = 10_000f;
        wb.getRealWageBasket()[1] = 1.2f;

        // Slot 2: 1950 Dense industrial metropolis (North, 2M inhabitants, k_pc = 12,000 kg/cap)
        wb.getElevation()[2] = 80f;
        wb.getTemperature()[2] = 12f;
        wb.getHumanPopulation()[2] = 2_000_000f;
        wb.getResourceCapital()[2] = 2_000_000f * 12_000f;
        wb.getThetaCraft()[2] = 0.28f;
        wb.getThetaExtract()[2] = 0.06f;
        wb.getHumanCapital()[2] = 7.0f;
        wb.getWoodResource()[2] = 100_000f;
        wb.getBiomassNatural()[2] = 150_000f;
        wb.getClayResource()[2] = 8_850_000f; // Realistic 5,000 t/km2 sedimentary reserve
        wb.getMetalResource()[2] = 5_000_000f;
        wb.getResourceCoal()[2] = 500_000_000f;
        wb.getResourceOil()[2] = 200_000_000f;
        wb.getResourceGas()[2] = 200_000_000f;
        wb.getRealWageBasket()[2] = 6.0f;
        wb.getLifespan()[2] = 65f;

        ThermodynamicCapitalKernel kernel = new ThermodynamicCapitalKernel();
        ThermodynamicCapitalKernel.initializeEquilibriumFluxes(wb);
        SimulationTimeStep step = SimulationTimeStep.ofDays(30.4375);

        for (int m = 0; m < 120; m++) { // 10 simulated years
            kernel.tick(wb, step);
        }

        double paleoKpc = wb.getResourceCapital()[0] / wb.getHumanPopulation()[0];
        double medievalKpc = wb.getResourceCapital()[1] / wb.getHumanPopulation()[1];
        double modernKpc = wb.getResourceCapital()[2] / wb.getHumanPopulation()[2];

        assertTrue(paleoKpc < 25.0, "Paleolithic portable toolkit must stay bounded (< 25 kg/cap), got " + paleoKpc);
        assertTrue(medievalKpc > 100.0 && medievalKpc < 900.0,
                "Medieval agrarian capital must remain bounded (100..900 kg/cap), got " + medievalKpc);
        assertTrue(modernKpc > 12_000.0,
                "1950 Northern industrial metropolis must achieve positive capital deepening (> 12,000 kg/cap), got " + modernKpc);
    }

    @Test
    @DisplayName("H-12: MetallurgyEnthalpyEngine scales thermodynamically from bloomery to modern BOF/EAF")
    void testThermodynamicMetallurgyScaling() {
        WorldBuffer wb = new WorldBuffer(2);
        // Slot 0: Medieval bloomery
        wb.getHumanPopulation()[0] = 100_000f;
        wb.getResourceCapital()[0] = 100_000f * 200f;
        wb.getConverterPowerDensity()[0] = 10f;
        wb.getEnergyFire()[0] = (float) org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(100_000.0 * 220.0);
        wb.getWoodResource()[0] = 2_000_000f;
        wb.getMetalResource()[0] = 500_000f;
        wb.getCellAreaKm2Array()[0] = 1770.49f;

        // Slot 1: Modern steelworks
        wb.getHumanPopulation()[1] = 100_000f;
        wb.getResourceCapital()[1] = 100_000f * 8_000f;
        wb.getConverterPowerDensity()[1] = 450f;
        wb.getEnergyFire()[1] = (float) org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(100_000.0 * 2_000.0);
        wb.getResourceCoal()[1] = 50_000_000f;
        wb.getMetalResource()[1] = 10_000_000f;
        wb.getCellAreaKm2Array()[1] = 1770.49f;

        MetallurgyEnthalpyEngine engine = new MetallurgyEnthalpyEngine();
        DerivativeAccumulator acc0 = new DerivativeAccumulator();
        DerivativeAccumulator acc1 = new DerivativeAccumulator();
        engine.accumulateCellularDerivatives(wb, 0, 1.0, 12.0, acc0);
        engine.accumulateCellularDerivatives(wb, 1, 1.0, 12.0, acc1);

        double medievalKgPerCap = (-acc0.dMetalResource * 1000.0) / 100_000.0;
        double modernKgPerCap = (-acc1.dMetalResource * 1000.0) / 100_000.0;

        assertTrue(medievalKgPerCap > 0.5 && medievalKgPerCap < 10.0,
                "Medieval bloomery smelting should be ~1-5 kg/cap/yr, got " + medievalKgPerCap);
        assertTrue(modernKgPerCap > 50.0,
                "Modern BOF/EAF smelting should exceed 50 kg/cap/yr, got " + modernKgPerCap);
        assertTrue(acc1.dResourceCoal < 0.0f, "Modern smelting must debit coal reserve strictly");
    }

    @Test
    @DisplayName("H-08: Log-space informationSpeed spans pedestrian, equestrian, 1950 telecom (~5e5), and 2020 fiber (>5e7)")
    void testThreeRegimeInformationSpeed() {
        TelemetrySubscription sub = new TelemetrySubscription(Set.of("informationSpeed"), List.of(), 1);
        CompiledTelemetryPlan plan = TelemetryAstCompiler.compile(sub);
        StatisticsKernel stats = new StatisticsKernel();

        double paleoSpeed = evalSpeed(plan, stats, 2.0f, 1.0f);
        double antiquitySpeed = evalSpeed(plan, stats, 13.0f, 4.5f);
        double midCenturySpeed = evalSpeed(plan, stats, 300.0f, 8.6f);
        double digitalSpeed = evalSpeed(plan, stats, 450.0f, 9.8f);

        assertTrue(paleoSpeed >= 4.0 && paleoSpeed < 10.0,
                "Paleolithic pedestrian speed should be 4..10 km/day, got " + paleoSpeed);
        assertTrue(antiquitySpeed > 30.0 && antiquitySpeed < 95.0,
                "Antiquity equestrian/maritime speed should be 30..95 km/day, got " + antiquitySpeed);
        assertTrue(midCenturySpeed > 50_000.0 && midCenturySpeed < 2_000_000.0,
                "1950 analog telecom speed should be 5e4..2e6 km/day (ref ~5e5), got " + midCenturySpeed);
        assertTrue(digitalSpeed > 5.0e7,
                "Modern fiber/Internet telecom speed should exceed 5e7 km/day, got " + digitalSpeed);
    }

    private static double evalSpeed(CompiledTelemetryPlan plan, StatisticsKernel stats, float psiConv, float infoBitsLog) {
        WorldBuffer wb = new WorldBuffer(1);
        wb.getElevation()[0] = 100f;
        wb.getHumanPopulation()[0] = 10_000f;
        wb.getConverterPowerDensity()[0] = psiConv;
        wb.getInformationBitsLog()[0] = infoBitsLog;
        wb.getUsefulWorkFlux()[0] = 50_000f;
        wb.getEnergyFire()[0] = 100_000f;
        TelemetryEvaluationResult res = plan.execute(wb, null, List.of(), List.of(), stats, 1L, 0L, 10_000L, 280.0, 1.0, 0.0);
        return res.getMetric("informationSpeed");
    }

    @Test
    @DisplayName("H-01: Urban commercialization and elite overproduction erode Asabiyyah in PolityEvolutionEngine")
    void testAsabiyyahUrbanAtomizationAndEliteFracture() {
        WorldBuffer wb = new WorldBuffer(2);
        wb.getElevation()[0] = 100f;
        wb.getElevation()[1] = 100f;
        wb.getCellAreaKm2Array()[0] = 1770.49f;
        wb.getCellAreaKm2Array()[1] = 1770.49f;
        wb.getHumanPopulation()[0] = 100_000f;
        wb.getHumanPopulation()[1] = 100_000f;
        wb.getUsefulWorkFlux()[0] = 100_000f;
        wb.getUsefulWorkFlux()[1] = 1_000_000f;
        wb.getGiniIndex()[0] = 0.35f;
        wb.getGiniIndex()[1] = 0.55f;
        wb.getThetaCraft()[0] = 0.04f; // Frontier agrarian polity
        wb.getThetaCraft()[1] = 0.28f; // Commercialized urban polity
        wb.getConverterPowerDensity()[0] = 10f;
        wb.getConverterPowerDensity()[1] = 400f;
        wb.getPolityId()[0] = 0;
        wb.getPolityId()[1] = 1;

        Polity frontier = new Polity("Frontier", 0xFF3333, null);
        frontier.setAsabiyyah(0.75);
        frontier.setEliteOverproduction(0.9);
        Polity urban = new Polity("Urban", 0x3333FF, null);
        urban.setAsabiyyah(0.75);
        urban.setEliteOverproduction(1.8);

        List<Polity> polities = new java.util.ArrayList<>(List.of(frontier, urban));
        for (int y = 0; y < 30; y++) {
            PolityEvolutionEngine.tick(polities, wb, java.util.Map.of(), y, 1.0);
        }

        assertTrue(frontier.getAsabiyyah() > urban.getAsabiyyah() + 0.15,
                "Commercialized urban polity with elite overproduction must have significantly lower Asabiyyah ("
                        + urban.getAsabiyyah() + ") than frontier polity (" + frontier.getAsabiyyah() + ")");
        assertTrue(urban.getAsabiyyah() < 0.58,
                "Modern commercialized polity Asabiyyah should decline below 0.58, got " + urban.getAsabiyyah());
    }

    @Test
    @DisplayName("Fossil transport: lightly-populated oil/gas basin exports conservatively to dense industrial hub and 1950 L_I grows")
    void testConservativeFossilExportAndModernKnowledgeGrowth() {
        WorldBuffer wb = new WorldBuffer(2);
        // Cell 0: lightly populated producer basin (e.g. Persian Gulf / Siberia) with zero local fossil combustion
        wb.getElevation()[0] = 100f;
        wb.getElevation()[1] = 100f;
        wb.getCellAreaKm2Array()[0] = 1770.49f;
        wb.getCellAreaKm2Array()[1] = 1770.49f;
        wb.getHumanPopulation()[0] = 20_000f;
        wb.getHumanPopulation()[1] = 2_000_000f;
        wb.getResourceOil()[0] = 100_000_000f;
        wb.getResourceOil()[1] = 100_000f;
        wb.getResourceGas()[0] = 80_000_000f;
        wb.getResourceGas()[1] = 50_000f;
        wb.getFossilEnergyFlux()[0] = 0f; // Zero local combustion in producer cell!
        wb.getFossilEnergyFlux()[1] = 1.0e8f; // Active industrial hub
        wb.getConverterPowerDensity()[0] = 15f;
        wb.getConverterPowerDensity()[1] = 400f;
        wb.getInformationBitsLog()[0] = 5.0f;
        wb.getInformationBitsLog()[1] = 8.4f; // 1950 North t0 baseline
        wb.getHumanCapital()[1] = 8.0f;
        wb.getUsefulWorkFlux()[1] = (float) org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(2_000_000.0 * 200.0);
        wb.getCapitalConverter()[1] = 2_000_000f * 2_500f;
        wb.setNeighborIndex(0, 0, 1);
        wb.setNeighborIndex(1, 0, 0);

        double initOilSum = wb.getResourceOil()[0] + wb.getResourceOil()[1];
        double initGasSum = wb.getResourceGas()[0] + wb.getResourceGas()[1];
        double initInfoLog1 = wb.getInformationBitsLog()[1];

        NetworkFlowKernel nfk = new NetworkFlowKernel();
        SimulationTimeStep step = SimulationTimeStep.ofDays(365.25);
        for (int y = 0; y < 5; y++) {
            nfk.tick(wb, step);
        }

        double finalOilSum = wb.getResourceOil()[0] + wb.getResourceOil()[1];
        double finalGasSum = wb.getResourceGas()[0] + wb.getResourceGas()[1];

        assertEquals(initOilSum, finalOilSum, 50.0, "Oil transport must strictly conserve total mass");
        assertEquals(initGasSum, finalGasSum, 50.0, "Gas transport must strictly conserve total mass");
        assertTrue(wb.getResourceOil()[1] > 10_000.0 && wb.getResourceOil()[1] < 5_000_000.0,
                "Dense industrial hub must import oil bounded by producer extraction workforce, got " + wb.getResourceOil()[1]);
        assertTrue(wb.getResourceGas()[1] > 10_000.0 && wb.getResourceGas()[1] < 5_000_000.0,
                "Dense industrial hub must import gas bounded by producer extraction workforce, got " + wb.getResourceGas()[1]);
        assertTrue(wb.getInformationBitsLog()[1] > initInfoLog1,
                "1950 industrial hub informationBitsLog must grow above t0 (" + initInfoLog1 + "), got " + wb.getInformationBitsLog()[1]);

        // Uninhabited geological seam (pop = 0) MUST export zero tonnes (no underground seam teleportation)
        WorldBuffer emptySeam = new WorldBuffer(2);
        emptySeam.ensureBiClassCapitalInitialized();
        emptySeam.getElevation()[0] = 100f;
        emptySeam.getElevation()[1] = 100f;
        emptySeam.getHumanPopulation()[0] = 0f;
        emptySeam.getHumanPopulation()[1] = 2_000_000f;
        emptySeam.getResourceOil()[0] = 1_000_000_000f;
        emptySeam.getResourceOil()[1] = 0f;
        emptySeam.getFossilEnergyFlux()[1] = 1.0e8f;
        emptySeam.getConverterPowerDensity()[1] = 400f;
        emptySeam.getInformationBitsLog()[1] = 8.4f;
        emptySeam.setNeighborIndex(0, 0, 1);
        emptySeam.setNeighborIndex(1, 0, 0);
        nfk.tick(emptySeam, step);
        assertEquals(0.0, emptySeam.getResourceOil()[1], 1.0e-3,
                "Uninhabited cell with 1 Gt oil seam must not export unmined fuel without extraction workforce");

        // Contract 1 dt-invariance of commercialFluxVolume EMA: 12 monthly ticks vs 1 annual tick
        // must converge to the same annualized trade flux [GJ/yr] (not 24x inflated at monthly dt).
        WorldBuffer monthlyWb = new WorldBuffer(2);
        WorldBuffer annualWb = new WorldBuffer(2);
        for (WorldBuffer w : new WorldBuffer[]{monthlyWb, annualWb}) {
            w.ensureBiClassCapitalInitialized();
            w.getElevation()[0] = 100f;
            w.getElevation()[1] = 100f;
            w.getHumanPopulation()[0] = 100_000f;
            w.getHumanPopulation()[1] = 100_000f;
            w.getFoodResource()[0] = 500_000f;
            w.getFoodResource()[1] = 0f;
            w.setNeighborIndex(0, 0, 1);
            w.setNeighborIndex(1, 0, 0);
        }
        NetworkFlowKernel nfkM = new NetworkFlowKernel();
        NetworkFlowKernel nfkA = new NetworkFlowKernel();
        SimulationTimeStep monthStep = SimulationTimeStep.ofDays(365.25 / 12.0);
        for (int y = 0; y < 3; y++) {
            for (int m = 0; m < 12; m++) {
                monthlyWb.getFoodResource()[0] = 500_000f;
                monthlyWb.getFoodResource()[1] = 0f;
                nfkM.tick(monthlyWb, monthStep);
            }
            annualWb.getFoodResource()[0] = 500_000f;
            annualWb.getFoodResource()[1] = 0f;
            nfkA.tick(annualWb, step);
        }
        double cfMonthly = monthlyWb.getCommercialFluxVolume()[0] + monthlyWb.getCommercialFluxVolume()[1];
        double cfAnnual = annualWb.getCommercialFluxVolume()[0] + annualWb.getCommercialFluxVolume()[1];
        assertTrue(cfMonthly > 1.0 && cfAnnual > 1.0, "Commercial flux must be positive");
        double ratio = cfMonthly / cfAnnual;
        assertTrue(ratio > 0.5 && ratio < 2.2,
                "Monthly vs annual commercialFluxVolume EMA must be dt-invariant (ratio near 1, not 24x), got ratio="
                        + ratio + " (monthly=" + cfMonthly + ", annual=" + cfAnnual + ")");
    }

    @Test
    void testHighResSparseRiverCellDoesNotRunawayInformationLog() {
        // Regression test for Bug A1: Res-7 sparse Nile riverbank cell (area = 5.16 km2, p = 5)
        // must NOT spike informationBitsLog to 17.7 nats or ignite Bronze-Age steam engines.
        WorldBuffer wb = new WorldBuffer(2);
        wb.ensureBiClassCapitalInitialized();
        wb.getCellAreaKm2Array()[0] = 5.16f;
        wb.getCellAreaKm2Array()[1] = 5.16f;
        wb.getElevation()[0] = 50f;
        wb.getElevation()[1] = 50f;
        wb.getHumanPopulation()[0] = 5f;
        wb.getHumanPopulation()[1] = 12_000f;
        wb.getUsefulWorkFlux()[0] = (float) org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(50_000.0);
        wb.getUsefulWorkFlux()[1] = (float) org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(12_000.0 * 35.0);
        wb.getInformationBitsLog()[0] = 3.5f;
        wb.getInformationBitsLog()[1] = 3.8f;
        wb.setNeighborIndex(0, 0, 1);
        wb.setNeighborIndex(1, 0, 0);

        NetworkFlowKernel nfk = new NetworkFlowKernel();
        SimulationTimeStep step = SimulationTimeStep.ofDays(365.25);
        for (int y = 0; y < 50; y++) {
            nfk.tick(wb, step);
        }

        assertTrue(wb.getInformationBitsLog()[0] < 6.0f,
                "Sparse Res-7 river cell must not runaway in informationBitsLog, got " + wb.getInformationBitsLog()[0]);
        assertTrue(wb.getInformationBitsLog()[1] < 5.5f,
                "Bronze-Age Res-7 Nile village must stay below steam-engine L_I threshold (5.85), got " + wb.getInformationBitsLog()[1]);
    }

    @Test
    void testPreIndustrialSanitationKnowHowKeepsLifeExpectancyRealistic() {
        // Cutler & Miller (2005) / Deaton (2013): high pre-industrial masonry capital (piK = 22)
        // without germ-theory/sanitation know-how (log10PiInfo = 1.6) must NOT inflate e_0 to 40+ yr.
        WorldBuffer preInd = new WorldBuffer(1);
        AgentBuffer preAgents = new AgentBuffer(1, 2);
        preInd.ensureBiClassCapitalInitialized();
        preInd.getElevation()[0] = 100f;
        preInd.getWaterResource()[0] = 1000f;
        preInd.getFoodResource()[0] = 50_000_000f;
        preInd.getHumanPopulation()[0] = 10_000f;
        preInd.getResourceCapital()[0] = 10_000f * 65f * 22f; // piK = 22 (Medieval masonry)
        preInd.getInformationBitsLog()[0] = 3.7f; // log10PiInfo ~ 1.61
        preAgents.setActiveHighWaterMark(1);
        preAgents.getHexIds()[0] = 0;
        preAgents.getMass()[0] = 10_000f;
        preAgents.getEnergy()[0] = 100f;

        DemographicKernel dk = new DemographicKernel();
        dk.tick(preInd, preAgents, SimulationTimeStep.ofDays(365.25));
        double e0Pre = preInd.getLifespan()[0];
        assertTrue(e0Pre >= 25.0 && e0Pre <= 34.0,
                "Pre-industrial e_0 with masonry capital but no sanitation know-how must stay in [25, 34] yr, got " + e0Pre);

        // Modern sanitation + medicine (log10PiInfo = 4.0, piK = 80) must reach modern e_0 >= 65 yr
        WorldBuffer mod = new WorldBuffer(1);
        AgentBuffer modAgents = new AgentBuffer(1, 2);
        mod.ensureBiClassCapitalInitialized();
        mod.getElevation()[0] = 100f;
        mod.getWaterResource()[0] = 1000f;
        mod.getFoodResource()[0] = 50_000_000f;
        mod.getHumanPopulation()[0] = 10_000f;
        mod.getResourceCapital()[0] = 10_000f * 65f * 80f;
        mod.getInformationBitsLog()[0] = 9.2f; // log10PiInfo ~ 4.0
        modAgents.setActiveHighWaterMark(1);
        modAgents.getHexIds()[0] = 0;
        modAgents.getMass()[0] = 10_000f;
        modAgents.getEnergy()[0] = 100f;

        dk.tick(mod, modAgents, SimulationTimeStep.ofDays(365.25));
        double e0Mod = mod.getLifespan()[0];
        assertTrue(e0Mod >= 65.0,
                "Modern e_0 with sanitation know-how and medicine must reach >= 65 yr, got " + e0Mod);
    }
}
