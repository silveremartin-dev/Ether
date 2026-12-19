/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.SimulationTimeStep;
import org.ether.society.engines.tier1.SoilNutrientNPKEngine;
import org.ether.society.model.PhysicalUnitsHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit verification suite for the four canonical biophysical and thermodynamic equations
 * introduced and consolidated following the Cycle 9 long-horizon high-resolution audit:
 * <ol>
 *   <li>Separation of biophysical climate from agricultural intensification in {@link EnvironmentalKernel}
 *       and Lavoisier Haber-Bosch feedstock conservation in {@link SoilNutrientNPKEngine}.</li>
 *   <li>Zero-sum non-local Constructal food trade advection in {@link FluxKernel}.</li>
 *   <li>Holling Type II human wild foraging functional response and portable toolkit bound in {@link DemographicKernel}.</li>
 *   <li>Wrigley-Carnot organic-to-mineral prime-mover power gate in {@link WorldBufferComponentAdapter}.</li>
 * </ol>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0
 */
public class Cycle9BiophysicalEquationsTest {

    @Test
    @DisplayName("EnvironmentalKernel: industrial capital intensifies crops without inflating wild forest NPP")
    public void testEnvironmentalKernelSeparatesClimateFromAgrarianIntensification() {
        WorldBuffer world = new WorldBuffer(2);
        Arrays.fill(world.getBiomes(), (byte) 5); // Temperate land
        Arrays.fill(world.getTemperature(), 18.0f);
        Arrays.fill(world.getRainfall(), 1000.0f);
        Arrays.fill(world.getElevation(), 100.0f);
        Arrays.fill(world.getWaterResource(), 50.0f);
        Arrays.fill(world.getCellAreaKm2Array(), 1770.49f);
        Arrays.fill(world.getBiomassNatural(), 50_000.0f);
        Arrays.fill(world.getBiomassAgriculture(), 100_000.0f);

        // Cell 0: low-capital agrarian; Cell 1: high-capital modern industrial
        world.getHumanPopulation()[0] = 50_000.0f;
        world.getResourceCapital()[0] = 50_000.0f * 20.0f; // 20 kg/cap
        world.getHumanPopulation()[1] = 50_000.0f;
        world.getResourceCapital()[1] = 50_000.0f * 1500.0f; // 1500 kg/cap

        EnvironmentalKernel kernel = new EnvironmentalKernel();
        kernel.tick(world, 1.0f);

        // Wild natural biomass must be identical across both cells (zero industrial leakage into wild forests)
        assertEquals(world.getBiomassNatural()[0], world.getBiomassNatural()[1], 1e-2f,
                "Industrial capital must not artificially inflate wild forest biomass");
        // Cultivated agricultural biomass must be substantially higher in the intensified cell
        assertTrue(world.getBiomassAgriculture()[1] > world.getBiomassAgriculture()[0] * 1.5f,
                "Cultivated agricultural biomass must scale smoothly above the former 2.0 climate clamp");
    }

    @Test
    @DisplayName("SoilNutrientNPKEngine: Haber-Bosch debits fossil gas/coal under Lavoisier conservation at industrial power")
    public void testSoilNutrientNPKEngineHaberBoschLavoisierDebit() {
        WorldBuffer world = new WorldBuffer(1);
        world.getBiomes()[0] = 5;
        world.getTemperature()[0] = 18.0f;
        world.getRainfall()[0] = 900.0f;
        world.getCellAreaKm2Array()[0] = 1770.49f;
        world.getHumanPopulation()[0] = 200_000.0f;
        world.getResourceCapital()[0] = 200_000.0f * 2500.0f; // 2500 kg/cap modern industrial
        world.getBiomassAgriculture()[0] = 10_000_000.0f;
        world.getResourceGas()[0] = 50_000.0f;
        world.getResourceCoal()[0] = 50_000.0f;
        world.getEnergyFire()[0] = (float) PhysicalUnitsHelper.wattsToGjPerYear(200_000.0 * 1500.0);

        world.getSoilFertility()[0] = 0.60f;
        world.getSoilOrganicCarbon()[0] = 45.0f;
        float initialGas = world.getResourceGas()[0];
        float initialSoilFert = world.getSoilFertility()[0];
        SoilNutrientNPKEngine npk = new SoilNutrientNPKEngine();
        npk.tick(world, 1.0, 12.0);

        assertTrue(world.getResourceGas()[0] < initialGas,
                "Haber-Bosch nitrogen synthesis must debit natural gas feedstock under Lavoisier conservation");
        assertTrue(world.getSoilFertility()[0] > initialSoilFert,
                "Haber-Bosch + industrial NPK fertilization must raise soilFertility (Contract 4)");
    }

    @Test
    @DisplayName("FluxKernel: non-local Constructal food advection is strictly zero-sum and feeds urban deficit cells")
    public void testFluxKernelNonLocalFoodAdvectionConservation() {
        WorldBuffer world = new WorldBuffer(2);
        // Non-adjacent cells (neighbors = -1) to isolate non-local Constructal trade from local Fickian diffusion
        for (int i = 0; i < 2; i++) {
            world.setNeighbors(i);
            world.getCellAreaKm2Array()[i] = 1770.49f;
            world.getWaterResource()[i] = 50.0f;
        }
        // Cell 0: rural breadbasket with huge food surplus
        world.getHumanPopulation()[0] = 10_000.0f;
        world.getResourceCapital()[0] = 10_000.0f * 500.0f; // 500 kg/cap
        world.getFoodResource()[0] = 500_000.0f; // GJ

        // Cell 1: dense urban metropolis with food deficit
        world.getHumanPopulation()[1] = 200_000.0f;
        world.getResourceCapital()[1] = 200_000.0f * 500.0f; // 500 kg/cap
        world.getFoodResource()[1] = 10_000.0f; // GJ (far below metabolic buffer)

        // Connect Cell 0 <-> Cell 1 as terrestrial trade neighbors for NetworkFlowKernel
        world.getElevation()[0] = 100.0f;
        world.getElevation()[1] = 100.0f;
        world.getNeighborIndexes()[0] = 1;
        world.getNeighborIndexes()[6] = 0;
        world.getEdgeConductance()[0] = 2.0f;
        world.getEdgeConductance()[6] = 2.0f;
        double totalFoodBefore = world.getFoodResource()[0] + world.getFoodResource()[1];
        NetworkFlowKernel netKernel = new NetworkFlowKernel();
        netKernel.tick(world, SimulationTimeStep.ofDays(90.0));
        double totalFoodAfter = world.getFoodResource()[0] + world.getFoodResource()[1];

        assertEquals(totalFoodBefore, totalFoodAfter, 1.0,
                "Non-local Constructal food trade must conserve total food mass strictly (zero-sum)");
        assertTrue(world.getFoodResource()[1] > 10_000.0f,
                "Urban deficit cell must receive food imports from rural surplus cell");
        assertTrue(world.getFoodResource()[0] < 500_000.0f,
                "Rural surplus cell must debit exported food");
    }

    @Test
    @DisplayName("DemographicKernel: Holling Type II wild foraging combines climate plant NPP, Hatton 3/4 wild game, and equatorial pathogen attenuation")
    public void testHollingTypeIIWildForagingBounds() {
        // Lush Green Sahara Res-5 cell: 252.9 km^2, 20,000 t wild phytomass at T=26°C, P=1200 mm/yr
        double harvestLowPop = DemographicKernel.computeHollingTypeIIWildHarvestGJ(20_000.0, 5.0, 252.9, 26.0, 1200.0);
        double harvestHighPop = DemographicKernel.computeHollingTypeIIWildHarvestGJ(20_000.0, 10_000.0, 252.9, 26.0, 1200.0);

        assertTrue(harvestLowPop > 0.0 && harvestLowPop <= 5.0 * 5.0,
                "Per-forager wild harvest must saturate below 1/h = 5.0 GJ/pers/yr");
        assertTrue(harvestHighPop > harvestLowPop && harvestHighPop < 500.0,
                "High-population wild harvest must saturate at realistic savanna carrying ceiling; got " + harvestHighPop);

        // Boreal/subarctic winter survival via Hatton 3/4 terrestrial wild game even at sub-zero temperature
        double harvestBoreal = DemographicKernel.computeHollingTypeIIWildHarvestGJ(5_000.0, 100.0, 252.9, -8.0, 350.0);
        assertTrue(harvestBoreal > 0.0, "Subarctic foragers must retain non-zero wild game harvest even when plant growing season freezes");

        // Equatorial hyper-humid pathogen & canopy attenuation (Tallavaara et al. 2018 PNAS)
        double harvestSavanna = DemographicKernel.computeHollingTypeIIWildHarvestGJ(20_000.0, 10_000.0, 252.9, 22.0, 1000.0);
        double harvestRainforest = DemographicKernel.computeHollingTypeIIWildHarvestGJ(20_000.0, 10_000.0, 252.9, 28.0, 3000.0);
        assertTrue(harvestRainforest < harvestSavanna,
                "Equatorial hyper-humid rainforest pathogen/canopy attenuation must yield lower accessible wild harvest than warm savanna");
    }

    @Test
    @DisplayName("Wrigley-Carnot gate: zero fossil stocks prevent ex-nihilo steam/modern grid power bootstrapping")
    public void testWrigleyCarnotOrganicToMineralPowerGate() {
        WorldBuffer world = new WorldBuffer(2);
        for (int i = 0; i < 2; i++) {
            world.getHumanPopulation()[i] = 10_000.0f;
            world.getResourceCapital()[i] = 10_000.0f * 2500.0f; // 2500 kg/cap
            world.getBiomassNatural()[i] = 10_000.0f;
            world.getWoodResource()[i] = 5_000.0f;
        }
        // Cell 0: zero fossil reserves & zero energyFire (pure organic economy)
        world.getResourceCoal()[0] = 0.0f;
        world.getResourceOil()[0] = 0.0f;
        world.getResourceGas()[0] = 0.0f;
        world.getEnergyFire()[0] = 0.0f;

        // Cell 1: rich fossil reserves & active thermal combustion (total exosomatic flux 900 W/cap)
        world.getResourceCoal()[1] = 100_000.0f;
        world.getEnergyFire()[1] = (float) PhysicalUnitsHelper.wattsToGjPerYear(10_000.0 * 900.0);

        float organicPowerW = WorldBufferComponentAdapter.computeCellPowerWattsPerCapita(world, 0);
        float mineralPowerW = WorldBufferComponentAdapter.computeCellPowerWattsPerCapita(world, 1);

        assertTrue(mineralPowerW > organicPowerW + 250.0f,
                "Active fossil stocks + thermal combustion must unlock significantly higher mineral prime-mover power than an organic economy");
    }

    @Test
    @DisplayName("FluxKernel: multi-commodity zero-sum advection delivers coal/oil/gas/metal to industrial cities")
    public void testFluxKernelMultiCommodityZeroSumAdvection() {
        WorldBuffer world = new WorldBuffer(2);
        for (int i = 0; i < 2; i++) {
            world.setNeighbors(i);
            world.getCellAreaKm2Array()[i] = 1770.49f;
            world.getWaterResource()[i] = 50.0f;
            world.getHumanPopulation()[i] = 100_000.0f;
            world.getResourceCapital()[i] = 100_000.0f * 1500.0f; // 1500 kg/cap industrial
        }
        // Cell 0: resource basin with large coal/oil/gas/metal surplus; Cell 1: urban center with zero local mines
        world.getResourceCoal()[0] = 500_000.0f;
        world.getResourceOil()[0] = 300_000.0f;
        world.getResourceGas()[0] = 200_000.0f;
        world.getMetalResource()[0] = 100_000.0f;

        world.getElevation()[0] = 100.0f;
        world.getElevation()[1] = 100.0f;
        world.getNeighborIndexes()[0] = 1;
        world.getNeighborIndexes()[6] = 0;
        world.getEdgeConductance()[0] = 2.0f;
        world.getEdgeConductance()[6] = 2.0f;
        double coalBefore = world.getResourceCoal()[0] + world.getResourceCoal()[1];
        double oilBefore = world.getResourceOil()[0] + world.getResourceOil()[1];
        double metalBefore = world.getMetalResource()[0] + world.getMetalResource()[1];

        new NetworkFlowKernel().tick(world, SimulationTimeStep.ofDays(90.0));

        assertEquals(coalBefore, world.getResourceCoal()[0] + world.getResourceCoal()[1], 1.0, "Coal mass strictly conserved");
        assertEquals(oilBefore, world.getResourceOil()[0] + world.getResourceOil()[1], 1.0, "Oil mass strictly conserved");
        assertEquals(metalBefore, world.getMetalResource()[0] + world.getMetalResource()[1], 1.0, "Metal mass strictly conserved");
        assertTrue(world.getResourceCoal()[1] > 0.0f && world.getResourceOil()[1] > 0.0f,
                "Industrial urban hex without local mines must receive traded coal/oil");
    }

    @Test
    @DisplayName("Tier 1 Audit P0: zero human double-counting when DemographicKernel-managed & no aquifer teleportation")
    public void testTier1AuditZeroDoubleCountingAndAquiferConservation() {
        WorldBuffer world = new WorldBuffer(1);
        world.getPopulationDensityPerKm2(0);
        world.getCellAreaKm2Array()[0] = 1770.49f;
        world.getHumanPopulation()[0] = 100_000.0f;
        world.getTemperature()[0] = 20.0f;
        world.getRainfall()[0] = 100.0f;
        world.getFreshwaterAquifer()[0] = 1.0f; // Nearly depleted aquifer (previously teleported to 1400 mm!)
        world.getPollutionLevel()[0] = 500.0f;
        world.getSoilOrganicCarbon()[0] = 50.0f;

        org.ether.society.core.engine.DerivativeAccumulator acc = new org.ether.society.core.engine.DerivativeAccumulator();
        new org.ether.society.engines.tier1.DynamicEnergyBudgetEngine().accumulateCellularDerivatives(world, 0, 1.0, 12.0, acc);
        new org.ether.society.engines.tier1.EcologicalDegradationEngine().accumulateCellularDerivatives(world, 0, 1.0, 12.0, acc);
        assertEquals(0.0f, acc.dHumanPopulation, 1e-6f,
                "Tier 1 ecological engines must not double-count human population growth/mortality owned by DemographicKernel");

        new org.ether.society.engines.tier1.AquiferDepletionEngine().accumulateCellularDerivatives(world, 0, 1.0, 12.0, acc);
        assertTrue(1.0f + acc.dFreshwaterAquifer < 50.0f,
                "Depleted aquifer must never teleport ex nihilo to 1400-2000 mm");

        new org.ether.society.engines.tier1.RadiocarbonIsotopeEngine().accumulateCellularDerivatives(world, 0, 100.0, 1200.0, acc);
        assertEquals(0.0f, acc.dSoilOrganicCarbon, 1e-6f,
                "Radiocarbon 14C diagnostic must not radioactively decay stable bulk 12C soil organic carbon");
    }

    @Test
    @DisplayName("Cycle 10: Pre-modern agrarian population sustains equilibrium without mortality double-counting or premature Hill suppression")
    public void testPreModernAgrarianEquilibriumWithoutMortalityDoubleCounting() {
        WorldBuffer world = new WorldBuffer(1);
        world.getBiomes()[0] = 5;
        world.getCellAreaKm2Array()[0] = 252.9f; // H3 Res 5 (Maurya Gangetic plain)
        world.getWaterResource()[0] = 50.0f;
        world.getLifespan()[0] = 30.0f; // Pre-modern life expectancy e_0 = 30 yr
        world.getResourceCapital()[0] = 10_000.0f * 100.0f; // 100 kg/cap agrarian
        world.getBiomassAgriculture()[0] = 3_500_000.0f; // ~350 kg/cap grain -> P ~ 0.70-0.80, foodSatisfaction = 1.0
        world.getFoodResource()[0] = 15_000.0f;

        AgentBuffer agents = new AgentBuffer(4, 4);
        agents.getHexIds()[0] = 0;
        agents.getMass()[0] = 10_000.0f;
        agents.getEnergy()[0] = 90.0f;
        agents.getAge()[0] = 25.0f;
        agents.getCulture()[1][0] = 0.55f; // Traditional agrarian kinship natalism

        DemographicKernel kernel = new DemographicKernel();
        kernel.setTargetCohortSize(50_000.0f);
        for (int yr = 0; yr < 20; yr++) {
            world.getBiomassAgriculture()[0] = 3_500_000.0f;
            kernel.tick(world, agents, SimulationTimeStep.ofYears(1.0));
        }
        double finalPop = world.getHumanPopulation()[0];
        assertTrue(finalPop > 9_000.0,
                "Well-fed pre-modern agrarian society (e_0 = 30 yr, P < 0.85) must not collapse at -0.9%/yr; got " + finalPop);
    }

    @Test
    @DisplayName("Cycle 10: Direct First-Law conserved power flux reads ThermodynamicPrimeMoversEngine Lavoisier combustion without hardcoded kpc tiers")
    public void testMineralGateUnlocksWithoutCircularActiveFireDeadlock() {
        WorldBuffer world = new WorldBuffer(2);
        for (int i = 0; i < 2; i++) {
            world.getHumanPopulation()[i] = 10_000.0f;
            world.getResourceCapital()[i] = 10_000.0f * 4500.0f; // 4500 kg/cap industrial
            world.getMetalResource()[i] = 10_000.0f;
            world.getBiomassNatural()[i] = 5_000.0f;
            world.getWoodResource()[i] = 2_000.0f;
            world.getTemperature()[i] = 15.0f;
            world.getEnergyFire()[i] = 0.0f;
        }
        world.getResourceCoal()[0] = 0.0f;       // Pure organic (zero fossil stocks)
        world.getResourceCoal()[1] = 500_000.0f; // Industrial with coal + oil + gas stocks
        world.getResourceOil()[1] = 500_000.0f;
        world.getResourceGas()[1] = 500_000.0f;

        org.ether.society.engines.tier1.ThermodynamicPrimeMoversEngine pm =
                new org.ether.society.engines.tier1.ThermodynamicPrimeMoversEngine();
        for (int yr = 0; yr < 3; yr++) {
            for (int c = 0; c < 2; c++) {
                org.ether.society.core.engine.DerivativeAccumulator acc = new org.ether.society.core.engine.DerivativeAccumulator();
                pm.accumulateCellularDerivatives(world, c, 1.0, 12.0, acc);
                world.getEnergyFire()[c] = Math.max(0.0f, world.getEnergyFire()[c] + acc.dEnergyFire);
                world.getResourceCoal()[c] = Math.max(0.0f, world.getResourceCoal()[c] + acc.dResourceCoal);
                world.getResourceOil()[c] = Math.max(0.0f, world.getResourceOil()[c] + acc.dResourceOil);
                world.getResourceGas()[c] = Math.max(0.0f, world.getResourceGas()[c] + acc.dResourceGas);
            }
        }

        float organicW = WorldBufferComponentAdapter.computeCellPowerWattsPerCapita(world, 0);
        float industrialW = WorldBufferComponentAdapter.computeCellPowerWattsPerCapita(world, 1);

        assertTrue(world.getResourceOil()[1] < 500_000.0f && world.getResourceGas()[1] < 500_000.0f,
                "ThermodynamicPrimeMoversEngine must debit fossil oil/gas stocks under First-Law Lavoisier conservation");
        assertTrue(industrialW > organicW + 500.0f,
                "Conserved fossil combustion energyFire must drive industrial power directly without arbitrary kpc tiers; diff="
                        + (industrialW - organicW));
    }

    @Test
    @DisplayName("Cycle 10: 4-Stage Leslie demographics produces realistic life-table e_0 and generational-lag boom when sanitation improves")
    public void testFourStageLeslieGenerationalLagDemographicBoom() {
        WorldBuffer world = new WorldBuffer(1);
        world.getBiomes()[0] = 5;
        world.getCellAreaKm2Array()[0] = 1770.49f;
        world.getWaterResource()[0] = 500.0f;
        world.getTemperature()[0] = 18.0f;
        world.getRainfall()[0] = 900.0f;
        world.getResourceCapital()[0] = 10_000.0f * 5000.0f; // Modern sanitation (q_0 drops rapidly to ~2%)
        world.getInformationBitsLog()[0] = 9.0f; // Modern medical & sanitation knowledge
        world.getBiomassAgriculture()[0] = 10_000_000.0f;
        world.getFoodResource()[0] = 50_000.0f;

        AgentBuffer agents = new AgentBuffer(4, 4);
        agents.getHexIds()[0] = 0;
        agents.getMass()[0] = 10_000.0f;
        agents.getEnergy()[0] = 95.0f;
        agents.getPerceivedImr()[0] = 0.25f; // Inherited pre-transition perceived IMR (Caldwell 1976 generational lag)
        agents.getAgeStage0_14()[0] = 0.34f;
        agents.getAgeStage15_44()[0] = 0.45f;
        agents.getAgeStage45_64()[0] = 0.15f;
        agents.getAgeStage65Plus()[0] = 0.06f;
        agents.getCulture()[1][0] = 0.5f;

        DemographicKernel kernel = new DemographicKernel();
        kernel.setTargetCohortSize(100_000.0f);
        for (int yr = 0; yr < 25; yr++) {
            world.getBiomassAgriculture()[0] = world.getHumanPopulation()[0] > 0
                    ? world.getHumanPopulation()[0] * 900.0f : 10_000_000.0f;
            kernel.tick(world, agents, SimulationTimeStep.ofYears(1.0));
        }
        double popAfter25Yr = world.getHumanPopulation()[0];
        double e0 = world.getLifespan()[0];
        assertTrue(popAfter25Yr > 12_500.0,
                "Rapid sanitation drop with 25-yr generational IMR lag must produce positive demographic boom; got " + popAfter25Yr);
        assertTrue(e0 > 65.0 && e0 < 85.0,
                "Abridged life-table period life expectancy e_0 under modern sanitation must lie in [65, 85] yr; got " + e0);
    }

    @Test
    @DisplayName("Cycle 10: Virgin-soil Cocoliztli epidemic enforces realistic Mesoamerican virulence and continental radius")
    public void testVirginSoilCocoliztliEpidemicVirulenceAndRadius() {
        double radiusKm = org.ether.society.core.EventCellularShockHelper.calculateDefaultRadiusKm(
                "disaster_pandemic",
                "Première Épidémie Dévastatrice de Cocoliztli (Mexique, Fièvre Hémorragique, 12-15M Morts)",
                8.8);
        assertEquals(2500.0, radiusKm, 1e-6, "Virgin-soil Americas pandemic epicenter seeding radius (continental spread via SEIR)");

        WorldBuffer wb = new WorldBuffer(1);
        wb.getHumanPopulation()[0] = 100_000.0f;
        wb.getResourceCapital()[0] = 10_000_000.0f;
        int lost = org.ether.society.core.EventCellularShockHelper.applyCellularShock(
                wb,
                0,
                "DISASTER_PANDEMIC",
                "première épidémie dévastatrice de cocoliztli (mexique, fièvre hémorragique, 12-15m morts)",
                8.8,
                0.90,
                100_000,
                null,
                null);
        assertTrue(lost >= 12_000 && lost <= 25_000,
                "Initial Cocoliztli epicenter shock (before SEIR wave propagation) must inflict ~15% index mortality; got " + lost);
    }

    @Test
    @DisplayName("Cycle 10: World3CouplingEngine uses exact cellAreaKm2 & metric tonnes without triggering ozone crop wipeout")
    public void testWorld3CouplingDimensionalIntegrityAndSmoothOzoneAttenuation() {
        WorldBuffer world = new WorldBuffer(1);
        world.getCellAreaKm2Array()[0] = 1770.49f;
        world.getHumanPopulation()[0] = 200_000.0f;
        world.getResourceCapital()[0] = 200_000.0f * 5200.0f; // 1.04e9 kg = 1.04e6 t (1950 industrial cell)
        world.getMetalResource()[0] = 50_000.0f;
        world.getBiomassAgriculture()[0] = 100_000_000.0f;
        world.getPollutionLevel()[0] = 0.0f;

        org.ether.society.engines.tier2.theories.World3CouplingEngine w3 =
                new org.ether.society.engines.tier2.theories.World3CouplingEngine();
        org.ether.society.engines.tier1.OzoneLayerDepletionEngine ozone =
                new org.ether.society.engines.tier1.OzoneLayerDepletionEngine();

        for (int q = 0; q < 20; q++) { // 5 years quarterly
            org.ether.society.core.engine.DerivativeAccumulator acc = new org.ether.society.core.engine.DerivativeAccumulator();
            w3.accumulateCellularDerivatives(world, 0, 0.25, 3.0, acc);
            world.getPollutionLevel()[0] = Math.max(0.0f, world.getPollutionLevel()[0] + acc.dPollutionLevel);

            org.ether.society.core.engine.DerivativeAccumulator accOz = new org.ether.society.core.engine.DerivativeAccumulator();
            ozone.accumulateCellularDerivatives(world, 0, 0.25, 3.0, accOz);
            world.getBiomassAgriculture()[0] = Math.max(0.0f, world.getBiomassAgriculture()[0] + accOz.dBiomassAgriculture);
        }

        assertTrue(world.getPollutionLevel()[0] < 50.0f,
                "Dimensionally correct World3 PPG (metric tonnes / cellAreaKm2) must not explode pollution; got " + world.getPollutionLevel()[0]);
        assertTrue(world.getBiomassAgriculture()[0] > 99_000_000.0f,
                "Normal industrial pollution must not trigger catastrophic ozone crop wipeout; remaining=" + world.getBiomassAgriculture()[0]);
    }
}
