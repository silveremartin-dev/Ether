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
 * <h1>Law 2 — Reversible Time-Energy Activity Allocation Kernel (Optimal Foraging &amp; Replicator Dynamics)</h1>
 * <p>
 * Eliminates all hardcoded societal stages (forager/pastoral/horticultural/agrarian/urban) and one-way
 * forward ratchets. Every cell independently partitions its finite active time-energy budget across
 * 6 physical activities on the simplex \(\boldsymbol{\theta}_i \in \Delta^5\):
 * </p>
 * <ol>
 *   <li>\(\theta_0\) ({@code thetaForage}): wild hunting, gathering, and fishing (Holling Type II).</li>
 *   <li>\(\theta_1\) ({@code thetaPastoral}): mobile herding &amp; grazing (resilient to climatic volatility).</li>
 *   <li>\(\theta_2\) ({@code thetaAgri}): horticulture &amp; cereal cultivation (sensitive to soil, climate &amp; \(\sigma_{\text{clim}}^2\)).</li>
 *   <li>\(\theta_3\) ({@code thetaExtract}): forestry, mining, and primary energy extraction (Hall 2014 EROI cliff).</li>
 *   <li>\(\theta_4\) ({@code thetaCraft}): craft, construction, trade, and urban manufacturing (Bairoch surplus + Bettencourt scaling).</li>
 *   <li>\(\theta_5 = 1 - \sum_{k=0}^4 \theta_k\): coordination, defense, governance, and human capital investment.</li>
 * </ol>
 * <p>
 * Allocation evolves bidirectionally via risk-adjusted replicator dynamics (Charnov 1976; Taylor &amp; Jonker 1978;
 * Richerson, Boyd &amp; Bettinger 2001; Bowles 2011; Mayshar, Moav &amp; Pascali 2022) plus conductance-weighted
 * bioclimatic neighbor diffusion and exploration \(\mu\), enabling multiple independent inventions AND complete
 * spontaneous abandonment of agriculture or cities whenever local marginal returns flip.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class ActivityAllocationKernel {

    private float[] snap0, snap1, snap2, snap3, snap4;

    /**
     * Executes one reversible allocation step using the canonical {@link SimulationTimeStep}.
     *
     * @param world    contiguous world buffer
     * @param timeStep canonical simulation time step
     */
    public void tick(WorldBuffer world, SimulationTimeStep timeStep) {
        if (world == null) {
            return;
        }
        double dtYears = timeStep != null ? timeStep.dtYears() : (1.0 / 12.0);
        tickWithDtYears(world, dtYears);
    }

    /**
     * Executes one reversible allocation step with explicit {@code dtYears}.
     *
     * @param world   contiguous world buffer
     * @param dtYears time step in Julian years
     */
    public void tickWithDtYears(WorldBuffer world, double dtYears) {
        if (world == null || dtYears <= 0.0) {
            return;
        }
        int cap = world.getCapacity();
        if (cap == 0) {
            return;
        }
        double seaLevelM = world.getDynamicSeaLevelM();

        float[] t0Arr = world.getThetaForage();
        float[] t1Arr = world.getThetaPastoral();
        float[] t2Arr = world.getThetaAgri();
        float[] t3Arr = world.getThetaExtract();
        float[] t4Arr = world.getThetaCraft();

        // Jacobi snapshots for order-independent parallel/deterministic neighbor diffusion
        if (snap0 == null || snap0.length < cap) {
            snap0 = new float[cap];
            snap1 = new float[cap];
            snap2 = new float[cap];
            snap3 = new float[cap];
            snap4 = new float[cap];
        }
        System.arraycopy(t0Arr, 0, snap0, 0, cap);
        System.arraycopy(t1Arr, 0, snap1, 0, cap);
        System.arraycopy(t2Arr, 0, snap2, 0, cap);
        System.arraycopy(t3Arr, 0, snap3, 0, cap);
        System.arraycopy(t4Arr, 0, snap4, 0, cap);

        float[] popArr = world.getHumanPopulation();
        float[] bioNatArr = world.getBiomassNatural();
        float[] bioFishArr = world.getBiomassFish();
        float[] bioLiveArr = world.getBiomassLivestock();
        float[] tempArr = world.getTemperature();
        float[] rainArr = world.getRainfall();
        float[] elevArr = world.getElevation();
        float[] soilFertArr = world.getSoilFertility();
        float[] socArr = world.getSoilOrganicCarbon();
        float[] climVolArr = world.getClimaticVolatility();
        float[] wildFloraArr = world.getWildFloraPotential();
        float[] wildFaunaArr = world.getWildFaunaPotential();
        float[] appArr = world.getSeasonalAppropriability();
        float[] riverArr = world.getRiverDischarge();
        float[] foodArr = world.getFoodResource();
        float[] commArr = world.getCommercialFluxVolume();
        float[] kStructArr = world.getCapitalStructural();
        float[] kConvArr = world.getCapitalConverter();
        float[] infoArr = world.getInformationBits();
        float[] usefulWorkArr = world.getUsefulWorkFlux();
        float[] woodArr = world.getWoodResource();
        float[] metalArr = world.getMetalResource();
        float[] coalArr = world.getResourceCoal();
        float[] oilArr = world.getResourceOil();
        float[] realWageArr = world.getRealWageBasket();
        float[] netEroiArr = world.getNetEroi();
        int[] nbrs = world.getNeighborIndexes();
        float[] edgeCond = world.getEdgeConductance();

        OrganismBiophysicalProfile organism = world.getOrganismProfile();
        double basalGJ = Math.max(1.0e-6, organism.annualBasalMetabolicEnergyGJ());
        double basalInfo = Math.max(1.0, organism.basalInformationBitsPerIndividual());
        double activeFraction = 0.55; // Productive adult workforce share

        // L-stable step size bound for replicator stability even at dt = 25 yr
        double stepScale = 1.0 - Math.exp(-0.35 * dtYears);
        double diffAlpha = 1.0 - Math.exp(-0.06 * dtYears);
        double exploreRate = 0.004 * stepScale;

        for (int i = 0; i < cap; i++) {
            double pop = popArr[i];
            if (pop <= 0.001 || elevArr[i] <= seaLevelM) {
                continue;
            }
            double workers = Math.max(1.0e-3, pop * activeFraction);
            double areaKm2 = Math.max(0.01, world.getCellAreaKm2(i));
            double tempC = tempArr[i];
            double rainMm = rainArr[i];
            double climVol = Math.max(0.05, climVolArr[i]);
            double soilFert = Math.clamp(soilFertArr[i], 0.05, 1.2);
            double socFactor = (socArr[i] > 0.0f) ? Math.clamp(0.4 + 0.7 * Math.tanh(socArr[i] / 50.0), 0.3, 1.2) : 0.8;
            double infoLogNats = world.resolveInformationLogNats(i);
            double knowHowFactor = Math.tanh(infoLogNats / 3.5);

            double t0 = Math.max(1.0e-4, snap0[i]);
            double t1 = Math.max(1.0e-4, snap1[i]);
            double t2 = Math.max(1.0e-4, snap2[i]);
            double t3 = Math.max(1.0e-4, snap3[i]);
            double t4 = Math.max(1.0e-4, snap4[i]);
            double t5 = Math.max(1.0e-4, 1.0 - (t0 + t1 + t2 + t3 + t4));

            // 1. R_forage [GJ/(worker*yr)]: Holling Type II on wild flora/game + fisheries (high at low density, falls as density rises)
            double wildForageWorkers = Math.max(1.0e-3, workers * t0);
            double wildTotalGJ = DemographicForagingHelper.computeHollingTypeIIWildHarvestGJ(
                    bioNatArr[i], wildForageWorkers, areaKm2, tempC, rainMm)
                    + PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                            Math.max(0.0, bioFishArr[i]) * 0.25, PhysicalConstants.BIOMASS_ENERGY_DENSITY_MARINE_MJ_PER_KG);
            double rForage = Math.min(4.5 * basalGJ, wildTotalGJ / wildForageWorkers);

            // 2. R_pastoral [GJ/(worker*yr)]: trophic-level-2 mobile herding (Lindeman 10% efficiency vs crops);
            // beats agriculture on arid/cold/volatile steppes, loses to cereals on fertile stable rain-fed land.
            double pastureNpp = EnvironmentalKernel.calculateMiamiNPP((float) tempC, (float) Math.min(900.0, rainMm));
            double faunaAccess = Math.max(wildFaunaArr[i], Math.tanh(bioLiveArr[i] / (0.15 * pop + 1.0)));
            double pastoralYield = (1.85 * basalGJ) * faunaAccess * Math.tanh(pastureNpp / 600.0)
                    * (1.0 - 0.15 * Math.min(1.0, climVol));
            double pastoralDensityPenalty = 1.0 / (1.0 + (workers * t1) / (areaKm2 * 1.8));
            double rPastoral = pastoralYield * pastoralDensityPenalty;

            // 3. R_agri [GJ/(worker*yr)]: trophic-level-1 Farquhar-soil-water crop return penalized by Pleistocene climate
            // variance sigma_clim^2 (Richerson, Boyd & Bettinger 2001) and bounded by wild/diffused crop flora availability.
            double fvcb = EnvironmentalKernel.evaluateFarquharYield((float) tempC, (float) world.getGlobalCo2Ppm());
            double frostGate = SmoothMath.sigmoid(tempC, 1.0, 2.5);
            double waterSupply = rainMm + 450.0 * Math.tanh(riverArr[i] / 600.0);
            double moistureGate = waterSupply / (waterSupply + 320.0);
            double floraAccess = Math.max(wildFloraArr[i], Math.tanh(world.getBiomassAgriculture()[i] / (100.0 * pop + 1.0)));
            // Richerson, Boyd & Bettinger (2001): Pleistocene climatic variance (sigma ~ 0.68) destroys seed stocks
            // across generations (exp(-6.0 * 0.68^2) = 0.06), while Holocene stability (sigma ~ 0.12) preserves 92%.
            double climateStability = Math.exp(-6.0 * climVol * climVol);
            double convPerWorker = Math.max(0.0, kConvArr[i]) / workers;
            double mechAgriMult = 1.0 + 3.5 * Math.tanh(convPerWorker / 800.0);
            double landCrowding = 1.0 / (1.0 + (workers * t2) / (areaKm2 * 65.0 * Math.max(0.1, soilFert)));
            double rAgri = (5.8 * basalGJ) * fvcb * frostGate * moistureGate * soilFert * socFactor
                    * (0.25 + 0.75 * floraAccess) * climateStability * mechAgriMult * landCrowding;

            // 4. R_extract [GJ/(worker*yr)]: forestry, mining & primary energy capture subject to Hall (2014) Net Energy Cliff
            double fuelReserves = Math.max(0.0, woodArr[i]) * PhysicalConstants.BIOMASS_ENERGY_DENSITY_GRAIN_DRY_MJ_PER_KG
                    + Math.max(0.0, coalArr[i]) * 24.0
                    + Math.max(0.0, oilArr[i]) * 42.0;
            double eroi = Math.max(1.05, 1.2 + 18.0 * Math.tanh(fuelReserves / (50.0 * workers + 100.0))
                    * (0.35 + 0.65 * Math.tanh(convPerWorker / 300.0)));
            netEroiArr[i] = (float) eroi;
            double hallNetFrac = Math.max(0.0, 1.0 - 1.0 / eroi);
            double rExtract = (2.2 * basalGJ) * hallNetFrac * (0.25 + 0.75 * knowHowFactor)
                    * (1.0 + 2.0 * Math.tanh(convPerWorker / 600.0)) / (1.0 + 3.0 * t3);

            // 5. R_craft [GJ/(worker*yr)]: urban/craft/manufacturing return gated by Bairoch caloric surplus & Bettencourt agglomeration
            double annualBasalNeedGJ = Math.max(1.0, pop * basalGJ);
            double edibleAgriGJ = PhysicalUnitsHelper.biomassKgToEnergyGJ(
                    Math.max(0.0, world.getBiomassAgriculture()[i]) * 0.70, PhysicalConstants.BIOMASS_ENERGY_DENSITY_GRAIN_DRY_MJ_PER_KG);
            double edibleLivestockGJ = PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                    Math.max(0.0, bioLiveArr[i]) * 0.15, PhysicalConstants.BIOMASS_ENERGY_DENSITY_FAUNA_MJ_PER_KG);
            double edibleFishGJ = PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                    Math.max(0.0, bioFishArr[i]) * 0.25, PhysicalConstants.BIOMASS_ENERGY_DENSITY_MARINE_MJ_PER_KG);
            double edibleCaloricGJ = Math.max(0.0, foodArr[i]) + edibleAgriGJ + edibleLivestockGJ + edibleFishGJ + wildTotalGJ;
            double caloricAdequacy = edibleCaloricGJ / annualBasalNeedGJ;
            double tradeSupport = Math.tanh(commArr[i] / (20.0 * pop + 50.0));
            double bairochSurplusGate = Math.tanh(
                    Math.max(0.0, caloricAdequacy - 0.65) * 0.90
                            + tradeSupport * 0.65 * Math.tanh(caloricAdequacy / 0.85));
            double usefulWorkPerWorker = Math.max(0.0, usefulWorkArr[i]) / workers;
            double densityAgglom = Math.pow(Math.max(1.0, pop / areaKm2), 0.12);
            double congestionDrag = 1.0 / (1.0 + Math.max(0.0, (pop / areaKm2) - 500.0) / 4000.0);
            double rCraft = bairochSurplusGate * densityAgglom * congestionDrag
                    * (1.6 * basalGJ + 0.55 * usefulWorkPerWorker) * (0.15 + 0.85 * knowHowFactor)
                    / (1.0 + 1.8 * t4);

            // 6. R_coord [GJ/(worker*yr)]: governance, defense & human capital investment
            // Boosted by seasonal appropriability (Mayshar-Moav-Pascali 2022), surplus, and urban complexity
            double appropriableSurplus = appArr[i] * bairochSurplusGate * Math.tanh(Math.max(0.0, kStructArr[i]) / (50.0 * pop + 10.0));
            double rCoord = (1.5 * basalGJ + 0.25 * usefulWorkPerWorker) * appropriableSurplus / (1.0 + 5.0 * t5);

            // Level 1 Basal Metabolic Priority / Engel's Law (1857) & Stone-Geary Subsistence Preferences
            // (Stone 1954; Matsuyama 1992; Gollin, Parente & Rogerson 2002):
            // Marginal rate of substitution p_food = c_m / (c_a - c_bar_a) rises hyperbolically as caloric adequacy
            // s_cal approaches basal subsistence (~1.15), strictly exceeding r_craft below subsistence while releasing
            // labor smoothly into craft/industry whenever mechanized farming maintains s_cal > 1.8.
            double rFoodMax = Math.max(rForage, Math.max(rPastoral, rAgri));
            double stoneGearyWeight = 1.0 / (0.25 + SmoothMath.softplus(caloricAdequacy - 1.15, 3.0));
            double engelFoodShadowPrice = 1.0 + stoneGearyWeight * (0.8 + rCraft / (rFoodMax + basalGJ));

            // Direct physical real wage in subsistence baskets (Allen welfare ratio) from unweighted physical outputs
            double physicalMeanR = t0 * rForage + t1 * rPastoral + t2 * rAgri + t3 * rExtract + t4 * rCraft + t5 * rCoord;
            realWageArr[i] = (float) Math.clamp(physicalMeanR / basalGJ, 0.25, 40.0);

            // Shadow-price-weighted allocation utilities U_k
            double u0 = rForage * engelFoodShadowPrice;
            double u1 = rPastoral * engelFoodShadowPrice;
            double u2 = rAgri * engelFoodShadowPrice;
            double u3 = rExtract;
            double u4 = rCraft;
            double u5 = rCoord;

            double meanU = t0 * u0 + t1 * u1 + t2 * u2 + t3 * u3 + t4 * u4 + t5 * u5;

            // Neighbor bioclimatic + conductance diffusion of allocation practices (all 6 simplex activities)
            double d0 = 0.0, d1 = 0.0, d2 = 0.0, d3 = 0.0, d4 = 0.0, d5 = 0.0, wSum = 0.0;
            int nbBase = i * 6;
            if (nbrs != null && nbBase + 6 <= nbrs.length) {
                for (int dir = 0; dir < 6; dir++) {
                    int nb = nbrs[nbBase + dir];
                    if (nb >= 0 && nb < cap && popArr[nb] > 0.001f) {
                        double climCompat = Math.exp(-Math.abs(tempC - tempArr[nb]) / 8.0 - Math.abs(rainMm - rainArr[nb]) / 600.0);
                        double g = (edgeCond != null && nbBase + dir < edgeCond.length) ? Math.max(0.05, edgeCond[nbBase + dir]) : 1.0;
                        double w = climCompat * Math.min(2.0, g);
                        double nbT5 = Math.max(0.0, 1.0 - (snap0[nb] + snap1[nb] + snap2[nb] + snap3[nb] + snap4[nb]));
                        d0 += w * (snap0[nb] - t0);
                        d1 += w * (snap1[nb] - t1);
                        d2 += w * (snap2[nb] - t2);
                        d3 += w * (snap3[nb] - t3);
                        d4 += w * (snap4[nb] - t4);
                        d5 += w * (nbT5 - t5);
                        wSum += w;
                    }
                }
            }
            double invW = (wSum > 1.0e-6) ? (diffAlpha / wSum) : 0.0;

            // Normalized replicator step (bounded by +/- 0.35 per step for unconditional positivity & stability)
            double normScale = stepScale / Math.max(basalGJ, meanU);
            double n0 = t0 * Math.exp(Math.clamp((u0 - meanU) * normScale, -0.8, 0.8)) + d0 * invW + exploreRate * (1.0 / 6.0 - t0);
            double n1 = t1 * Math.exp(Math.clamp((u1 - meanU) * normScale, -0.8, 0.8)) + d1 * invW + exploreRate * (1.0 / 6.0 - t1);
            double n2 = t2 * Math.exp(Math.clamp((u2 - meanU) * normScale, -0.8, 0.8)) + d2 * invW + exploreRate * (1.0 / 6.0 - t2);
            double n3 = t3 * Math.exp(Math.clamp((u3 - meanU) * normScale, -0.8, 0.8)) + d3 * invW + exploreRate * (1.0 / 6.0 - t3);
            double n4 = t4 * Math.exp(Math.clamp((u4 - meanU) * normScale, -0.8, 0.8)) + d4 * invW + exploreRate * (1.0 / 6.0 - t4);
            double n5 = t5 * Math.exp(Math.clamp((u5 - meanU) * normScale, -0.8, 0.8)) + d5 * invW + exploreRate * (1.0 / 6.0 - t5);

            world.setAllocationSimplex(i, n0, n1, n2, n3, n4, n5);

            // Smooth C^infty L-stable co-evolutionary crop/livestock domestication enrichment (zero binary threshold)
            double floraGate = SmoothMath.sigmoid(t2, 0.25, 0.06);
            if (wildFloraArr[i] < 0.85f && floraGate > 1.0e-3) {
                double alphaF = 1.0 - Math.exp(-0.08 * floraGate * dtYears);
                wildFloraArr[i] = (float) (wildFloraArr[i] + (0.85 - wildFloraArr[i]) * alphaF);
            }
            double faunaGate = SmoothMath.sigmoid(t1, 0.20, 0.06);
            if (wildFaunaArr[i] < 0.85f && faunaGate > 1.0e-3) {
                double alphaA = 1.0 - Math.exp(-0.06 * faunaGate * dtYears);
                wildFaunaArr[i] = (float) (wildFaunaArr[i] + (0.85 - wildFaunaArr[i]) * alphaA);
            }
        }
    }
}
