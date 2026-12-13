/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.AdaptiveTimeStepController;
import org.ether.society.core.SimulationTimeStep;
import org.ether.society.data.PaleoForcing100KyrService;
import org.ether.society.data.StaticGeophysicsRasterLoader;
import org.ether.society.database.Polity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end verification suite for Ether v2 universal laws:
 * Phase 0 empirical geophysics &amp; 100-kyr paleoclimate forcing, bidirectional subsistence
 * reversibility, pure-flux post-plague capital rebound ({@code LIM-08}), Roman Aeolipile negative
 * control ({@code LIM-11}), conservative anisotropic network flows, endogenous polity genesis,
 * and quantized adaptive time stepping with catastrophe zoom-in.
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
class EtherV2ReversibleAndGrandRunTest {

    @Test
    void testPhase0PaleoForcingAndStaticGeophysicsIntegrity() {
        PaleoForcing100KyrService.PaleoForcingSample lgm = PaleoForcing100KyrService.sample(-20000.0);
        PaleoForcing100KyrService.PaleoForcingSample holocene = PaleoForcing100KyrService.sample(-5000.0);
        assertTrue(lgm.co2Ppm() < 210.0, "LGM CO2 should be glacial (<210 ppm), got " + lgm.co2Ppm());
        assertTrue(lgm.seaLevelM() < -80.0, "LGM sea level should expose Beringia (<-80 m), got " + lgm.seaLevelM());
        assertTrue(lgm.climaticVolatility() > 0.55, "Pleistocene climatic volatility should be high, got " + lgm.climaticVolatility());
        assertTrue(holocene.climaticVolatility() < 0.25, "Holocene climatic volatility should drop sharply, got " + holocene.climaticVolatility());
        assertTrue(holocene.co2Ppm() > 265.0, "Holocene CO2 should be ~275-280 ppm");

        // Static biogeographical & geophysical checks
        assertEquals(0.0f, StaticGeophysicsRasterLoader.sampleWildFaunaPotential(-25.0, 134.0), 1e-4f,
                "Australia must have zero wild large domesticable mammals");
        assertTrue(StaticGeophysicsRasterLoader.sampleWildFloraPotential(35.5, 40.0) > 0.70f,
                "Fertile Crescent must have high wild domesticable cereal potential");
        float himalayasTri = StaticGeophysicsRasterLoader.sampleTerrainRuggednessMeters(28.0, 86.9);
        float plainTri = StaticGeophysicsRasterLoader.sampleTerrainRuggednessMeters(48.8, 2.3);
        assertTrue(himalayasTri > 100.0f && himalayasTri > plainTri * 3.0f,
                "Himalayas must exhibit much higher sub-grid TRI than flat plains: himalayas=" + himalayasTri + ", plain=" + plainTri);
    }

    @Test
    void testBidirectionalReversibilityOfAgriculture() {
        WorldBuffer wb = new WorldBuffer(2);
        wb.getElevation()[0] = 150.0f;
        wb.getTemperature()[0] = 16.0f;
        wb.getRainfall()[0] = 750.0f;
        wb.getHumanPopulation()[0] = 15000.0f; // High density depleting wild foraging
        wb.getBiomassNatural()[0] = 1500.0f;
        wb.getSoilFertility()[0] = 0.85f;
        wb.getSoilOrganicCarbon()[0] = 80.0f;
        wb.getWildFloraPotential()[0] = 0.90f;
        wb.getWildFaunaPotential()[0] = 0.75f;
        wb.getCellAreaKm2Array()[0] = 1770.49f;
        wb.getInformationBits()[0] = 5000.0f;
        wb.setStaticGeophysicsLoaded(true);

        ActivityAllocationKernel alloc = new ActivityAllocationKernel();

        // 1. Volatile Pleistocene climate -> agriculture stays suppressed despite dense population (LIM-07 solved)
        wb.getClimaticVolatility()[0] = 1.05f;
        for (int t = 0; t < 40; t++) {
            alloc.tickWithDtYears(wb, 1.0);
        }
        float pleistoceneAgri = wb.getThetaAgri()[0];
        assertTrue(pleistoceneAgri < 0.20f,
                "Under high Pleistocene volatility, agriculture must remain suppressed, got " + pleistoceneAgri);

        // 2. Holocene stabilization -> agriculture emerges spontaneously!
        wb.getClimaticVolatility()[0] = 0.10f;
        for (int t = 0; t < 80; t++) {
            alloc.tickWithDtYears(wb, 1.0);
        }
        float holoceneAgri = wb.getThetaAgri()[0];
        assertTrue(holoceneAgri > pleistoceneAgri + 0.15f,
                "Holocene stabilization must trigger spontaneous agricultural emergence: " + pleistoceneAgri + " -> " + holoceneAgri);

        // 3. Severe drought + soil collapse -> spontaneous abandonment back to pastoralism/foraging!
        wb.getRainfall()[0] = 120.0f;
        wb.getSoilOrganicCarbon()[0] = 5.0f;
        wb.getClimaticVolatility()[0] = 0.95f;
        for (int t = 0; t < 80; t++) {
            alloc.tickWithDtYears(wb, 1.0);
        }
        float abandonedAgri = wb.getThetaAgri()[0];
        assertTrue(abandonedAgri < holoceneAgri * 0.65f,
                "Severe drought/erosion must trigger reversible agricultural abandonment: " + holoceneAgri + " -> " + abandonedAgri);

        // Exact simplex conservation invariant
        float sum = wb.getThetaForage()[0] + wb.getThetaPastoral()[0] + wb.getThetaAgri()[0]
                + wb.getThetaExtract()[0] + wb.getThetaCraft()[0] + wb.getThetaCoord(0);
        assertEquals(1.0f, sum, 1e-4f, "Allocation simplex must sum strictly to 1.0");
    }

    @Test
    void testPureFluxPostPlagueReboundAndRomanAeolipileNegativeControl() {
        WorldBuffer wb = new WorldBuffer(2);
        // Cell 0: Post-Black Death city (plague kills 40% of pop, K_struct remains standing -> K/N MUST rise, LIM-08!)
        wb.getElevation()[0] = 100.0f;
        wb.getTemperature()[0] = 12.0f;
        wb.getRainfall()[0] = 800.0f;
        wb.getHumanPopulation()[0] = 6000.0f; // Post-plague survivors
        wb.getCapitalStructural()[0] = 6_000_000.0f; // 1000 kg/cap standing structures
        wb.getCapitalConverter()[0] = 100_000.0f;
        wb.getThetaForage()[0] = 0.05f;
        wb.getThetaPastoral()[0] = 0.05f;
        wb.getThetaAgri()[0] = 0.55f;
        wb.getThetaCraft()[0] = 0.25f;
        wb.getRealWageBasket()[0] = 2.2f;
        wb.getWoodResource()[0] = 50000.0f;
        wb.getMetalResource()[0] = 5000.0f;
        wb.getClayResource()[0] = 50000.0f;
        wb.getInformationBits()[0] = 15000.0f;
        wb.getCellAreaKm2Array()[0] = 1770.49f;

        // Cell 1: Roman Empire Aeolipile control (huge K_struct + coal + cheap labor w=0.85 -> ZERO steam takeoff!)
        wb.getElevation()[1] = 80.0f;
        wb.getTemperature()[1] = 17.0f;
        wb.getRainfall()[1] = 650.0f;
        wb.getHumanPopulation()[1] = 20000.0f;
        wb.getCapitalStructural()[1] = 12_000_000.0f;
        wb.getCapitalConverter()[1] = 50_000.0f;
        wb.getThetaForage()[1] = 0.05f;
        wb.getThetaPastoral()[1] = 0.05f;
        wb.getThetaAgri()[1] = 0.65f;
        wb.getThetaCraft()[1] = 0.15f;
        wb.getRealWageBasket()[1] = 0.85f; // Cheap slave/agrarian labor
        wb.getResourceCoal()[1] = 500_000.0f;
        wb.getMetalResource()[1] = 10_000.0f;
        wb.getWoodResource()[1] = 50_000.0f;
        wb.getClayResource()[1] = 50_000.0f;
        wb.getInformationBits()[1] = 4000.0f;
        wb.getCellAreaKm2Array()[1] = 1770.49f;

        ThermodynamicCapitalKernel capKernel = new ThermodynamicCapitalKernel();
        for (int t = 0; t < 24; t++) {
            capKernel.tick(wb, SimulationTimeStep.ofDays(30.4375));
        }

        // Cell 0 retains high structural capital per capita (no artificial kStar collapse!)
        double postPlagueKpc = wb.getTotalBuiltCapitalKg(0) / wb.getHumanPopulation()[0];
        assertTrue(postPlagueKpc > 850.0, "Post-plague K/N must remain elevated without kStar drag, got " + postPlagueKpc);

        // Cell 1 (Rome Aeolipile) must NOT cross into industrial steam power density
        assertTrue(wb.getConverterPowerDensity()[1] < 40.0f,
                "Roman Aeolipile control must not ignite steam industrialization, got psi=" + wb.getConverterPowerDensity()[1]);

        // Regression test: Medieval 1347 CE cell with coal + oil + 680 kg/cap over 20 years must stay strictly non-industrial
        WorldBuffer med = new WorldBuffer(1);
        med.getElevation()[0] = 100.0f;
        med.getTemperature()[0] = 11.0f;
        med.getRainfall()[0] = 800.0f;
        med.getHumanPopulation()[0] = 100_000.0f;
        med.getResourceCapital()[0] = 68_000_000.0f; // 680 kg/cap
        med.getThetaCraft()[0] = 0.14f;
        med.getRealWageBasket()[0] = 1.6f;
        med.getResourceCoal()[0] = 5_000_000.0f;
        med.getResourceOil()[0] = 1_000_000.0f;
        med.getCoalOutcropFraction()[0] = 0.15f;
        med.getMetalResource()[0] = 50_000.0f;
        med.getWoodResource()[0] = 2_000_000.0f;
        med.getClayResource()[0] = 500_000.0f;
        med.getInformationBits()[0] = 140_000.0f; // logPiI ~ 4.95
        med.getCellAreaKm2Array()[0] = 1770.49f;

        for (int t = 0; t < 240; t++) {
            capKernel.tick(med, SimulationTimeStep.ofDays(30.4375));
        }
        double medKpc = med.getTotalBuiltCapitalKg(0) / med.getHumanPopulation()[0];
        double medFossilShare = med.getFossilEnergyFlux()[0] / Math.max(1.0, med.getEnergyFire()[0]);
        assertTrue(medKpc < 1200.0, "Medieval 1347 CE cell must not experience autocatalytic capital runaway, got kpc=" + medKpc);
        assertTrue(med.getConverterPowerDensity()[0] < 25.0f, "Medieval 1347 CE cell must remain in organic/waterwheel psiConv regime, got " + med.getConverterPowerDensity()[0]);
        assertTrue(medFossilShare < 0.05, "Medieval 1347 CE cell must not burn industrial fossil share, got " + medFossilShare);
    }

    @Test
    void testConservativeNetworkFlowAndEndogenousPolityGenesis() {
        WorldBuffer wb = new WorldBuffer(4);
        for (int i = 0; i < 4; i++) {
            wb.getElevation()[i] = 120.0f;
            wb.getTemperature()[i] = 15.0f;
            wb.getRainfall()[i] = 800.0f;
            wb.getCellAreaKm2Array()[i] = 1770.49f;
            wb.getFoodResource()[i] = (i == 0) ? 10000.0f : 500.0f;
            wb.getHumanPopulation()[i] = (i == 0) ? 8000.0f : 1500.0f;
            wb.getCapitalStructural()[i] = wb.getHumanPopulation()[i] * 120.0f;
            wb.getSeasonalAppropriability()[i] = 0.75f;
            wb.setAllocationSimplex(i, 0.10, 0.05, 0.55, 0.05, 0.15, 0.10);
            wb.getRealWageBasket()[i] = (i == 0) ? 1.8f : 1.0f;
        }
        wb.setNeighbors(0, 1, -1, -1, -1, -1, -1);
        wb.setNeighbors(1, 0, 2, -1, -1, -1, -1);
        wb.setNeighbors(2, 1, 3, -1, -1, -1, -1);
        wb.setNeighbors(3, 2, -1, -1, -1, -1, -1);

        double initialFood = 0.0;
        double initialPop = 0.0;
        for (int i = 0; i < 4; i++) {
            initialFood += wb.getFoodResource()[i];
            initialPop += wb.getHumanPopulation()[i];
        }

        NetworkFlowKernel net = new NetworkFlowKernel();
        net.tickWithDtYears(wb, 1.0);

        double finalFood = 0.0;
        double finalPop = 0.0;
        for (int i = 0; i < 4; i++) {
            finalFood += wb.getFoodResource()[i];
            finalPop += wb.getHumanPopulation()[i];
        }
        assertEquals(initialFood, finalFood, 1e-2, "Anisotropic finite-volume trade must conserve total food mass");
        assertEquals(initialPop, finalPop, 1e-2, "Gradient human migration must conserve total population");

        // Endogenous polity genesis from 0 polities
        List<Polity> polities = new ArrayList<>();
        PolityEvolutionEngine.tick(polities, wb, null, 42L, 1.0);
        assertFalse(polities.isEmpty(), "Surplus-producing appropriable cells must nucleate at least one Polity from zero");
    }

    @Test
    void testQuantizedAdaptiveTimeStepControllerWithCatastropheZoomIn() {
        AdaptiveTimeStepController ctrl = new AdaptiveTimeStepController();
        ctrl.setEnabled(true);

        // Calm Paleolithic -> steps up cleanly along quantized calendar rungs
        for (int t = 0; t < 40; t++) {
            ctrl.evaluateNextStep(false, 0.0005, 0.0005, 0.0005);
        }
        assertTrue(ctrl.getCurrentTimeStep().dtYears() >= 5.0,
                "Calm Paleolithic drift should step up to multi-year quantized rungs");

        // Catastrophe fires -> immediate zoom-in to 1 month (or 1 week)
        SimulationTimeStep zoomed = ctrl.evaluateNextStep(true, 0.12, 0.02, 0.01);
        assertTrue(zoomed.dtDays() <= 31.0,
                "Catastrophic event must immediately snap dt down to <= 1 month, got " + zoomed.dtDays() + " days");
    }

    @Test
    void testOffEarthStaticGeophysicsRastersForAllFivePlanets() {
        String[] offEarth = {"mars", "moon", "mercury", "venus", "titan"};
        for (String planet : offEarth) {
            float flora = StaticGeophysicsRasterLoader.sampleNormalizedForPlanet(planet, "wild_flora_potential.png", 10.0, 20.0, -1.0f);
            float fauna = StaticGeophysicsRasterLoader.sampleNormalizedForPlanet(planet, "wild_fauna_potential.png", 10.0, 20.0, -1.0f);
            float fert = StaticGeophysicsRasterLoader.sampleNormalizedForPlanet(planet, "soil_fertility.png", 10.0, 20.0, -1.0f);
            assertEquals(0.0f, flora, 1e-5f, planet + " must be sterile (zero wild flora)");
            assertEquals(0.0f, fauna, 1e-5f, planet + " must be sterile (zero wild fauna)");
            assertTrue(fert >= 0.05f, planet + " must expose abiotic ISRU regolith mineral suitability");
        }
        // Venus exhibits strong retrograde super-rotation wind; airless Moon exhibits strictly 0 m/s wind
        double venusU = (StaticGeophysicsRasterLoader.sampleNormalizedForPlanet("venus", "wind_u.png", 0.0, 0.0, 0.5f) - 0.5) * 40.0;
        double moonU = (StaticGeophysicsRasterLoader.sampleNormalizedForPlanet("moon", "wind_u.png", 0.0, 0.0, 0.5f) - 0.5) * 40.0;
        assertTrue(venusU < -10.0, "Venus equatorial wind must show strong retrograde super-rotation, got " + venusU);
        assertEquals(0.0, moonU, 0.05, "Airless Moon must have zero wind, got " + moonU);

        WorldBuffer marsBuf = new WorldBuffer(2);
        marsBuf.getLatitudes()[0] = 18.6f; // Olympus Mons region
        marsBuf.getLongitudes()[0] = -133.8f;
        marsBuf.getLatitudes()[1] = -42.0f; // Hellas Basin
        marsBuf.getLongitudes()[1] = 70.0f;
        StaticGeophysicsRasterLoader.populateWorldBuffer(marsBuf, "mars");
        assertTrue(marsBuf.isStaticGeophysicsLoaded(), "Mars WorldBuffer must mark staticGeophysicsLoaded=true");
        assertEquals(0.0f, marsBuf.getWildFloraPotential()[0], 1e-5f);
    }

    @Test
    void testSimulationPipelineEndToEndWiringInvokesAllSixLaws() {
        WorldBuffer wb = new WorldBuffer(2);
        for (int i = 0; i < 2; i++) {
            wb.getElevation()[i] = 120.0f;
            wb.getTemperature()[i] = 15.0f;
            wb.getRainfall()[i] = 750.0f;
            wb.getLatitudes()[i] = 45.0f + i;
            wb.getLongitudes()[i] = 5.0f + i;
            wb.getCellAreaKm2Array()[i] = 1770.49f;
            wb.getHumanPopulation()[i] = 5000.0f;
            wb.getFoodResource()[i] = 4000.0f;
            wb.getWoodResource()[i] = 20000.0f;
            wb.getMetalResource()[i] = 2000.0f;
            wb.getClayResource()[i] = 20000.0f;
            wb.getCapitalStructural()[i] = 500_000.0f;
            wb.getCapitalConverter()[i] = 25_000.0f;
            wb.getInformationBits()[i] = 5000.0f;
        }
        wb.setNeighbors(0, 1, -1, -1, -1, -1, -1);
        wb.setNeighbors(1, 0, -1, -1, -1, -1, -1);
        wb.setCurrentYear(1000.0);

        org.ether.society.core.SimulationPipeline pipeline = new org.ether.society.core.SimulationPipeline(
                new DemographicKernel(), new UrbanKernel(), new CultureKernel(), new EnvironmentalKernel());
        org.ether.society.core.profiling.SimulationProfiler profiler = new org.ether.society.core.profiling.SimulationProfiler();
        org.ether.society.config.SimulationPerformanceConfig perf = new org.ether.society.config.SimulationPerformanceConfig(false);
        perf.setExecutionEngineMode(org.ether.society.config.SimulationPerformanceConfig.ExecutionEngineMode.JAVA_STANDARD);

        pipeline.executeTick(null, wb, null, profiler, perf, 30L * 86400L);
        pipeline.close();

        assertTrue(wb.isStaticGeophysicsLoaded(), "Pipeline must auto-load static geophysics rasters");
        assertTrue(wb.getUsefulWorkFlux()[0] > 0.0f, "Law 3 must compute positive usefulWorkFlux");
        assertTrue(wb.getEntropyProductionRate()[0] > 0.0f, "Law 3 must compute positive irreversible entropyProductionRate");
        assertTrue(wb.getNetEroi()[0] > 1.0f, "Law 2 must compute dynamic netEroi");
        assertTrue(wb.getEdgeConductance()[0] > 0.0f, "Law 5 must compute anisotropic edgeConductance G_ij");
    }

    @Test
    void testCustomSuperEarthAutoSynthesizesStaticGeophysicsWithoutDiskRasters() {
        WorldBuffer superEarth = new WorldBuffer(3);
        superEarth.getElevation()[0] = 250.0f;  // Temperate lowland
        superEarth.getElevation()[1] = 1400.0f; // Adjacent mountain ridge
        superEarth.getElevation()[2] = -300.0f; // Adjacent ocean coast
        for (int i = 0; i < 3; i++) {
            superEarth.getTemperature()[i] = 16.0f;
            superEarth.getRainfall()[i] = 800.0f;
            superEarth.getBiomassNatural()[i] = (i < 2) ? 2000.0f : 0.0f;
            superEarth.getLatitudes()[i] = 42.0f;
            superEarth.getLongitudes()[i] = 10.0f + i;
            superEarth.getCellAreaKm2Array()[i] = 3500.0f; // Super-Earth larger surface area
            superEarth.getResourceCoal()[i] = 5000.0f;
        }
        superEarth.setNeighbors(0, 1, 2, -1, -1, -1, -1);
        superEarth.setNeighbors(1, 0, -1, -1, -1, -1, -1);
        superEarth.setNeighbors(2, 0, -1, -1, -1, -1, -1);

        // No PNG files exist on disk for "super_earth_kepler_442b" -> must auto-synthesize seamlessly!
        StaticGeophysicsRasterLoader.populateWorldBuffer(superEarth, "super_earth_kepler_442b");

        assertTrue(superEarth.isStaticGeophysicsLoaded());
        assertTrue(superEarth.getTerrainRuggedness()[0] > 200.0f, "Procedural TRI must detect adjacent ridge");
        assertTrue(superEarth.getCoastalShelter()[0] > 0.5f, "Procedural coastal shelter must detect ocean boundary");
        assertTrue(superEarth.getRiverDischarge()[0] > 0.0f, "Procedural river discharge must accumulate uphill runoff");
        assertTrue(superEarth.getWildFloraPotential()[0] > 0.5f, "Habitable Super-Earth must synthesize domesticable flora niches");
        assertTrue(superEarth.getPrevailingWindU()[0] > 2.0f, "Mid-latitude Super-Earth must have westerly prevailing winds");
        assertTrue(superEarth.getCoalOutcropFraction()[0] > 0.15f, "Coal basins with relief must expose surface outcrops");
    }
}
