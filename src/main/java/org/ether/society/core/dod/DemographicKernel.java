package org.ether.society.core.dod;

import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.OrganismBiophysicalProfile;
import org.ether.society.model.PhysicalConstants;

/**
 * <h1>Data-Oriented Demographic Simulation Kernel</h1>
 * <p>
 * Simulates cellular population metabolism, caloric energy consumption, mortality curves,
 * reproductive mitosis, and cohort splitting across the global H3 hexagonal grid.
 * </p>
 * <p>
 * <b>Governing Principles &amp; Universal Biophysical Laws ({@code AGENTS.md} Â§10.1â€“Â§10.3):</b>
 * <ul>
 *   <li><b>Kleiber Allometric Metabolism</b>: Metabolic demand, primiparity, gestation load, and
 *       reproductive cadence scale universally via {@link OrganismBiophysicalProfile} (supporting
 *       {@code Homo sapiens}, eusocial insects, and arbitrary allometric collective organisms).</li>
 *   <li><b>Physical Observable Regime Transitions ($C^\infty$)</b>: Trophic mobilization, Bocquet-Appel
 *       weaning fertility transition, Omran sanitary infant-mortality decline, and Lotka equilibrium age
 *       derive smoothly from conserved physical observables ($K/N$, $B_{\text{agr}}$, $B_{\text{nat}}$,
 *       $W_{\text{water}}$) with zero {@code technologyLevel} state variables or step discontinuities.</li>
 * </ul>
 * Mathematically synchronized with {@code native/ether-core-native/src/demographic.rs}.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class DemographicKernel {

    /** Target individual population threshold per cohort (Dunbar / colony fission pivot). */
    private float targetCohortSize = 150.0f;

    /** @return target population per cohort */
    public float getTargetCohortSize() {
        return targetCohortSize;
    }

    /** @param targetCohortSize target cohort size threshold, bounded below by 0.1 */
    public void setTargetCohortSize(float targetCohortSize) {
        this.targetCohortSize = Math.max(0.1f, targetCohortSize);
    }

    private long baseSeed = 42L;

    /** @param seed scenario seed for deterministic cohort fission */
    public void setBaseSeed(long seed) {
        this.baseSeed = seed;
    }

    /** @return base deterministic scenario seed */
    public long getBaseSeed() {
        return baseSeed;
    }

    /**
     * Resets internal state variables for inter-scenario isolation.
     */
    public void resetState() {
        this.baseSeed = 42L;
    }

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(DemographicKernel.class);

    static final float SILER_CRUDE_JUVENILE_RATE = 0.0028f;
    static final float SILER_CRUDE_BACKGROUND_RATE = 0.0127f;
    static final float SILER_CRUDE_SENESCENT_RATE = 0.0095f;

    private float[] cachedCellHumanPop;
    private float[] cachedCellDemand;
    private float[] cachedCellSatisfaction;
    private int[] activeCellIndices;
    private int activeCellCount = 0;

    /**
     * Executes one complete demographic simulation cycle across all active cohorts
     * using the canonical {@link org.ether.society.core.SimulationTimeStep}.
     *
     * @param world    global world buffer containing conserved cell states
     * @param agents   agent/cohort contiguous memory buffer
     * @param timeStep canonical time step representation
     */
    public void tick(WorldBuffer world, AgentBuffer agents, org.ether.society.core.SimulationTimeStep timeStep) {
        float dtYears = timeStep != null ? timeStep.dtYearsF() : (1.0f / 12.0f);
        tickWithDtYears(world, agents, dtYears);
    }

    /**
     * Executes one complete demographic simulation cycle across all active cohorts.
     *
     * @param world  global world buffer containing conserved cell states
     * @param agents agent/cohort contiguous memory buffer
     * @param dt     time step duration in days or seconds (if &gt; 1000)
     */
    public void tick(WorldBuffer world, AgentBuffer agents, float dt) {
        float dtYears = dt > 1000.0f
                ? (float) (dt / PhysicalConstants.SECONDS_PER_JULIAN_YEAR)
                : (float) (dt > 20.0f ? dt / PhysicalConstants.DAYS_PER_JULIAN_YEAR : dt);
        tickWithDtYears(world, agents, dtYears);
    }

    private void tickWithDtYears(WorldBuffer world, AgentBuffer agents, float dtYears) {
        processMetabolism(world, agents, dtYears);
        double lifespanScale = world.getOrganismProfile().referenceLifespanYears()
                / OrganismBiophysicalProfile.HOMO_SAPIENS.referenceLifespanYears();
        CohortMitosisProcessor.processMitosis(agents, targetCohortSize, baseSeed, 0, lifespanScale);
    }

    /**
     * Computes the smooth ($C^\infty$) trophic biomass mobilization ratio relative to baseline foraging
     * from physical capital per capita ($K/N$) and aquatic/marine biomass availability.
     */
    private static double computeSmoothTrophicRatio(double capPerCap, double fishBiomass, double areaScale) {
        // Coastal marine protein subsidy transitions smoothly with areal fish stock density (Contract 3)
        double fishHalfSat = Math.max(1e-3, 250.0 * areaScale);
        double coastalShare = Math.tanh(Math.max(0.0, fishBiomass) / fishHalfSat);
        double foragerRatio = 1.0 + 0.22222222 * coastalShare;
        // Exosomatic agricultural/livestock/cold-chain trophic expansion driven smoothly by K/N
        double agrarianDraftExpansion = 1.22 * SmoothMath.sigmoid(capPerCap, 45.0, 18.0);
        double industrialColdChainExpansion = 5.60 * SmoothMath.sigmoid(capPerCap, 1200.0, 450.0);
        return foragerRatio + agrarianDraftExpansion + industrialColdChainExpansion;
    }

    /**
     * Evaluates caloric consumption, mass updates, age progression, births, and deaths per cohort.
     */
    private void processMetabolism(WorldBuffer world, AgentBuffer agents, float dtYears) {
        OrganismBiophysicalProfile organism = world.getOrganismProfile();
        final double annualMetabolicGJ = organism.annualBasalMetabolicEnergyGJ();
        final double minPrimiparityYears = organism.minPrimiparityAgeYears();
        final double gestationEnergyGJ = organism.gestationBroodEnergyGJ();
        // Quarter-power allometric time scale relative to Homo sapiens (1.0 for Homo sapiens)
        final double lifespanScale = organism.referenceLifespanYears() / OrganismBiophysicalProfile.HOMO_SAPIENS.referenceLifespanYears();

        float[] mass = agents.getMass();
        float[] energy = agents.getEnergy();
        float[] sigma = agents.getSigmaCost();
        int[] hexIds = agents.getHexIds();
        float[] food = world.getFoodResource();
        float[] age = agents.getAge();
        float[] births = agents.getBirths();
        float[] deaths = agents.getDeaths();

        float[] humanPopulation = world.getHumanPopulation();
        java.util.Arrays.fill(humanPopulation, 0.0f);

        float dtInYears = Math.max(0.0001f, dtYears);
        float dtMonthlyEquivalent = dtInYears * 12.0f;
        float minMassThreshold = Math.max(0.0001f, Math.min(0.05f, targetCohortSize * 0.001f));

        int worldCap = world.getCapacity();
        if (cachedCellDemand == null || cachedCellDemand.length < worldCap) {
            cachedCellDemand = new float[worldCap];
            cachedCellSatisfaction = new float[worldCap];
            cachedCellHumanPop = new float[worldCap];
            java.util.Arrays.fill(cachedCellSatisfaction, 1.0f);
            activeCellIndices = new int[worldCap];
        }
        activeCellCount = 0;

        float[] capArr = world.getResourceCapital();
        float[] bioAgriArr = world.getBiomassAgriculture();
        float[] bioNatArr = world.getBiomassNatural();
        float[] bioLivestockArr = world.getBiomassLivestock();
        float[] bioFishArr = world.getBiomassFish();
        float[] waterArr = world.getWaterResource();
        float[] lifespanArr = world.getLifespan();
        float[] foodConsumedArr = world.getEnergyFoodConsumed();

        // Step 1: Accumulate active cohort population per cell
        for (int i = 0; i < agents.getCapacity(); i++) {
            int hIdx = hexIds[i];
            if (hIdx < 0 || hIdx >= worldCap) continue;
            float m = mass[i];
            if (m < minMassThreshold) continue;
            if (cachedCellHumanPop[hIdx] == 0.0f) {
                activeCellIndices[activeCellCount++] = hIdx;
            }
            cachedCellHumanPop[hIdx] += m;
        }

        // Step 2: Compute cell-level metabolic demand and food satisfaction from physical observables
        for (int k = 0; k < activeCellCount; k++) {
            int h = activeCellIndices[k];
            float cellPop = cachedCellHumanPop[h];
            if (cellPop > 0.0001f) {
                float cellCap = (capArr != null && h < capArr.length) ? capArr[h] : 0.0f;
                double capPerCap = cellCap / cellPop;
                double fishBio = (bioFishArr != null && h < bioFishArr.length) ? bioFishArr[h] : 0.0;
                // Primary caloric intake demand scales smoothly with physical processing regime
                double demandTrophicFactor = 1.0 + 0.15 * Math.tanh(capPerCap / 120.0);
                float cellDemand = (float) (cellPop * annualMetabolicGJ * demandTrophicFactor * dtInYears);
                cachedCellDemand[h] = cellDemand;

                double cellAreaKm2 = Math.max(1e-3, world.getCellAreaKm2(h));
                float livestockBio = (bioLivestockArr != null && h < bioLivestockArr.length) ? bioLivestockArr[h] : 0.0f;
                float totalAnnualFoodFluxGJ = (float) computeAnnualEdibleFoodFluxGJ(
                        bioNatArr[h], bioAgriArr[h], livestockBio, fishBio, cellPop, cellAreaKm2);

                float foodHarvestTickGJ = totalAnnualFoodFluxGJ * dtInYears;
                float totalAvailableFoodGJ = food[h] + foodHarvestTickGJ;

                cachedCellSatisfaction[h] = Math.clamp(totalAvailableFoodGJ / Math.max(1e-6f, cellDemand), 0.0f, 1.0f);
                float consumed = Math.min(totalAvailableFoodGJ, cellDemand);
                float surplus = Math.max(0.0f, totalAvailableFoodGJ - consumed);

                float storageLogistic = (float) Math.tanh(capPerCap / 35.0);
                float storageYears = 0.083f + 1.417f * storageLogistic;
                float maxGranaryCapacity = cellDemand * (storageYears / dtInYears);
                food[h] = Math.min(maxGranaryCapacity, surplus);
                foodConsumedArr[h] += consumed;
            } else {
                cachedCellSatisfaction[h] = 1.0f;
            }
        }

        // Step 3: Cohort Metabolic & Demographic Evolution Pass
        float[][] culture = agents.getCulture();
        for (int i = 0; i < agents.getCapacity(); i++) {
            int hIdx = hexIds[i];
            if (hIdx < 0 || hIdx >= worldCap) continue;
            float m = mass[i];
            if (m < minMassThreshold) {
                hexIds[i] = -1;
                continue;
            }

            float ageYears = age[i];
            sigma[i] = (float) Math.pow(m, 1.05) * 0.01f;

            float totalCellPop = Math.max(m, cachedCellHumanPop[hIdx]);
            double capPerCap = (capArr != null && hIdx < capArr.length) ? (capArr[hIdx] / totalCellPop) : 0.0;
            double fishBio = (bioFishArr != null && hIdx < bioFishArr.length) ? bioFishArr[hIdx] : 0.0;
            double cellAreaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, hIdx));
            double trophicRatio = computeSmoothTrophicRatio(capPerCap, fishBio, cellAreaScale);

            float foodSatisfaction = cachedCellSatisfaction[hIdx];
            double baseMetabolicNeed = m * annualMetabolicGJ * dtInYears;
            float foodTaken = (float) (baseMetabolicNeed * trophicRatio * foodSatisfaction);

            // Smooth Total Anatomical Exploitation (Binford 1978, Speth 1983): portable bone/sinew/hide tools in foraging regimes
            // Strictly bounded by somatic mobility carrying limit (<= 5 kg/cap portable toolkit, Kelly 2013)
            double foragerWeight = 1.0 - Math.tanh(capPerCap / 20.0);
            if (foodTaken > 0.0f && capPerCap < 5.0) {
                double portableCapCeiling = totalCellPop * 5.0;
                double deltaToolKg = foodTaken * PhysicalConstants.CARCASS_MATERIAL_BYPRODUCT_FRACTION * 0.05 * foragerWeight;
                capArr[hIdx] = (float) Math.min(portableCapCeiling, capArr[hIdx] + deltaToolKg);
            }

            // Smooth C^infty L-stable exponential somatic energy relaxation in [0, 100] (Contract 1 dt-invariant)
            double satGate = SmoothMath.sigmoid(foodSatisfaction, 0.80, 0.05);
            double targetEnergy = 100.0 * satGate * foodSatisfaction;
            double energyRelaxRateYr = 1.8 * satGate + 3.6 * (1.0 - satGate);
            double relaxAlpha = 1.0 - Math.exp(-energyRelaxRateYr * dtInYears);
            energy[i] = Math.clamp((float) (energy[i] + (targetEnergy - energy[i]) * relaxAlpha), 0.0f, 100.0f);

            // 1. Smooth Primiparity & Fecundity Curve (Zero step discontinuity at primiparityAge - 1.5)
            float kinshipNatalism = (culture != null && culture.length > 1 && culture[1] != null)
                    ? Math.clamp(culture[1][i], 0.0f, 1.0f)
                    : 0.5f;
            double delayedMarriageShift = 6.0 * lifespanScale * Math.tanh(capPerCap / 450.0);
            double primiparityAge = minPrimiparityYears + (10.0 * lifespanScale) * (1.0 - kinshipNatalism) + delayedMarriageShift;
            double peakFertilityAge = primiparityAge + 8.0 * lifespanScale;
            double maturityGate = SmoothMath.sigmoid(ageYears, primiparityAge - 1.0 * lifespanScale, 0.75 * lifespanScale);
            double ageDiff = (ageYears - peakFertilityAge) / lifespanScale;
            float fecundityAgeFactor = (float) (maturityGate * Math.exp(-(ageDiff * ageDiff) / 338.0));

            // 2. Bio-energetic & cultural fertility factors
            float nutritionalFactor = Math.clamp(0.15f + 0.85f * (energy[i] / 75.0f) * foodSatisfaction, 0.05f, 1.25f);
            float culturalFertilityMultiplier = 0.40f + 1.20f * kinshipNatalism;

            // 3. Malthusian density-dependent negative feedback from Holling Type II foraging + cultivated biomass
            double cellAreaKm2 = Math.max(1e-3, world.getCellAreaKm2(hIdx));
            double edibleAgriBiomassGJ = org.ether.society.model.PhysicalUnitsHelper.biomassKgToEnergyGJ(
                    bioAgriArr[hIdx] * 0.70, PhysicalConstants.BIOMASS_ENERGY_DENSITY_GRAIN_DRY_MJ_PER_KG);
            double livestockBioCell = (bioLivestockArr != null && hIdx < bioLivestockArr.length) ? bioLivestockArr[hIdx] : 0.0;
            double renewableAnnualFlowGJ = computeAnnualEdibleFoodFluxGJ(
                    bioNatArr[hIdx], bioAgriArr[hIdx], livestockBioCell, fishBio, totalCellPop, cellAreaKm2);
            // Contract 3 spatial invariance: carrying capacity reflects actual available caloric supply
            // (local renewable harvest + traded/imported food stock) so high-res urban hexes fed by trade remain viable
            double importedFoodFlowGJ = food[hIdx] / Math.max(0.25, dtInYears);
            double annualCellProductivityGJ = renewableAnnualFlowGJ + importedFoodFlowGJ;

            // Smooth Boserupian intensification driven by physical capital per capita (synthetic N is already in bioAgriArr via EnvironmentalKernel)
            double boserupIntensification = 1.0 + 0.36 * Math.tanh(capPerCap / 80.0);
            double carryingCapacity = Math.max(1.0, (annualCellProductivityGJ * boserupIntensification) / annualMetabolicGJ);
            double malthusianPressure = totalCellPop / carryingCapacity;
            float densityFeedback = (float) (1.0 / (1.0 + malthusianPressure * malthusianPressure));

            // 4. Bocquet-Appel (2011) Neolithic Demographic Transition driven smoothly by cultivated agrarian caloric share
            // with Paleolithic mobility lactational-amenorrhea IBI (Bentley et al. 1993; Gurven & Kaplan 2007)
            // followed by van de Kaa (1987) modern fertility transition at post-industrial capital depths (K/N > 2400)
            double agriCaloricShare = edibleAgriBiomassGJ / (renewableAnnualFlowGJ + 1e-4);
            double neolithicWeight = SmoothMath.sigmoid(agriCaloricShare + 0.35 * Math.tanh(capPerCap / 30.0), 0.25, 0.10);
            double baseCadence = 1.0 / lifespanScale;
            double foragerFertility = 0.022 * baseCadence;
            double agrarianFertility = (0.042 - 0.016 * SmoothMath.sigmoid(capPerCap, 2400.0, 600.0)) * baseCadence;
            float maxBiologicalFertility = (float) ((1.0 - neolithicWeight) * foragerFertility + neolithicWeight * agrarianFertility);
            float fertilityModulation = fecundityAgeFactor * Math.min(1.0f, nutritionalFactor) * culturalFertilityMultiplier * densityFeedback;

            // Maximum biological fecundity bound (Wood 1994, Dynamics of Human Reproduction, max biological CBR ~ 48 per mille)
            float birthRate = (float) Math.min(0.048 / lifespanScale, maxBiologicalFertility * Math.clamp(fertilityModulation, 0.0f, 1.25f));
            float newBirths = m * birthRate * dtInYears;
            births[i] = m * birthRate;

            // 5. Maternal bioenergetic reproductive burden
            float reproductionMetabolicLoad = (float) (newBirths * gestationEnergyGJ);
            float reproductionFoodTaken = Math.min(food[hIdx], reproductionMetabolicLoad);
            food[hIdx] -= reproductionFoodTaken;
            foodConsumedArr[hIdx] += reproductionFoodTaken;

            // 6. Omran (1971) / Cutler & Miller (2005) Sanitary & Potable Water Infant Mortality (Canonical Eq. 99)
            // Evaluates clean water and sewer penetration fractions via Hill/Michaelis-Menten kinetics over physical capital
            float cellWater = (waterArr != null && hIdx < waterArr.length) ? waterArr[hIdx] : 10.0f;
            double areaScale = org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, hIdx);
            double waterHalfSat = Math.max(1e-4, 10.0 * areaScale);
            double waterSecurity = 0.30 + 0.70 * (cellWater / (waterHalfSat + Math.max(0.0, cellWater)));
            double fClean = (capPerCap / (capPerCap + 1200.0)) * Math.min(1.0, waterSecurity);
            double kCapSq = capPerCap * capPerCap;
            double fSewer = kCapSq / (kCapSq + (2500.0 * 2500.0));
            double unsanitaryExposure = Math.pow(Math.max(0.0, 1.0 - fClean), 1.5) * (1.0 - 0.5 * fSewer);
            double nutritionalStress = 1.5 - 0.5 * foodSatisfaction;
            double waterStress = 1.5 - 0.5 * waterSecurity;
            float infantMortalityRate = (float) Math.clamp(
                    (0.015 + 0.305 * unsanitaryExposure) * nutritionalStress * waterStress,
                    0.015, 0.55
            );

            float lifespanRatio = 1.0f;
            if (lifespanArr != null && hIdx < lifespanArr.length && lifespanArr[hIdx] > (float) (5.0 * lifespanScale)) {
                lifespanRatio = (float) Math.clamp((40.0 * lifespanScale) / lifespanArr[hIdx], 0.40, 2.50);
                infantMortalityRate = Math.clamp(infantMortalityRate * (0.85f + 0.15f * lifespanRatio), 0.015f, 0.55f);
            }

            float survivingNewborns = newBirths * (1.0f - infantMortalityRate);
            float nonSurvivingInfants = newBirths - survivingNewborns;

            // 7. Gompertz-Makeham Adult & Senescent Hazard Law (Canonical Eq. 25)
            double scaledAge = ageYears / lifespanScale;
            float gompertzSenescence = (float) ((0.0001 / lifespanScale) * Math.exp(0.08 * scaledAge));
            double acuteDeficit = SmoothMath.softplus(1.0 - foodSatisfaction, 20.0);
            double deficitMortality = 0.35 * SmoothMath.sigmoid(acuteDeficit, 0.40, 0.08);
            double energyMortality = 0.45 * (1.0 - SmoothMath.sigmoid(energy[i], 15.0, 4.0));
            double starvationMortality = (deficitMortality + energyMortality) / lifespanScale;
            double baselineHazard = ((0.008 + 0.016 * unsanitaryExposure) / lifespanScale) * lifespanRatio;
            float adultHazardRate = (float) Math.max(0.008 / lifespanScale, baselineHazard + gompertzSenescence + starvationMortality);

            float survivalFraction = (float) Math.exp(-adultHazardRate * dtInYears);
            float adultDeaths = m * (1.0f - survivalFraction);
            deaths[i] = adultDeaths + nonSurvivingInfants;

            float newMass = (m * survivalFraction) + survivingNewborns;
            mass[i] = Math.max(0.0f, newMass);

            // 8. Continuous Lotka Age Renewal Dynamics
            if (newMass > minMassThreshold) {
                float senescentDeaths = Math.min(adultDeaths, m * gompertzSenescence * dtInYears);
                float meanSenescentDeathAge = (float) Math.max(ageYears + 10.0 * lifespanScale, 62.0 * lifespanScale);
                float ageSumAfterEvents = (ageYears + dtInYears) * m
                        - ageYears * Math.max(0.0f, adultDeaths - senescentDeaths)
                        - meanSenescentDeathAge * senescentDeaths;
                float updatedMeanAge = (float) Math.max(16.0 * lifespanScale, ageSumAfterEvents / newMass);

                float targetEquilibriumAge = (float) ((24.5 + 12.0 * Math.tanh(capPerCap / 450.0)) * lifespanScale);
                float generationalTurnoverRate = Math.min(1.0f, (float) (0.08 / lifespanScale) * dtInYears);
                updatedMeanAge += (targetEquilibriumAge - updatedMeanAge) * generationalTurnoverRate;
                age[i] = Math.clamp(updatedMeanAge, (float) (18.0 * lifespanScale), (float) (50.0 * lifespanScale));
            }

            humanPopulation[hIdx] += mass[i];
            if (mass[i] < minMassThreshold) {
                hexIds[i] = -1;
            }
        }

        for (int k = 0; k < activeCellCount; k++) {
            int h = activeCellIndices[k];
            cachedCellDemand[h] = 0.0f;
            cachedCellHumanPop[h] = 0.0f;
            cachedCellSatisfaction[h] = 1.0f;
        }

        if (logger.isDebugEnabled()) {
            int activeCohorts = 0;
            float totalMassVal = 0.0f;
            for (int i = 0; i < agents.getCapacity(); i++) {
                if (hexIds[i] != -1) {
                    activeCohorts++;
                    totalMassVal += mass[i];
                }
            }
            if (activeCohorts < 100 || activeCohorts % 1000 == 0) {
                logger.debug("DemographicKernel: Active cohorts: {}, Total mass: {}", activeCohorts, (long) totalMassVal);
            }
        }
    }

    private void processMitosis(AgentBuffer agents) {
        CohortMitosisProcessor.processMitosis(agents, targetCohortSize, baseSeed, 0);
    }

    /**
     * Computes annual wild foraging caloric harvest flux (\(\text{GJ}\cdot\text{yr}^{-1}\)) under a
     * Holling Type II functional response (Holling 1959; Charnov 1976; Kelly 2013; Tallavaara et al. 2018).
     * Only the non-lignocellulosic edible fraction (\(\eta_{\text{edible}} = 5 \times 10^{-4}\)) of standing
     * terrestrial phytomass is human-digestible, and per-forager intake saturates with handling time \(h\).
     *
     * @param bioNaturalTons standing wild terrestrial biomass in metric tonnes
     * @param cellPop        human population in the cell (persons)
     * @param cellAreaKm2    geodesic cell area in \(\text{km}^2\)
     * @return annual wild edible food flux in \(\text{GJ}\cdot\text{yr}^{-1}\)
     */
    static double computeHollingTypeIIWildHarvestGJ(double bioNaturalTons, double cellPop, double cellAreaKm2) {
        if (bioNaturalTons <= 0.0 || cellPop <= 0.0) {
            return 0.0;
        }
        final double edibleTrophicFraction = 0.0005;
        double maxEdibleWildGJ = org.ether.society.model.PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                bioNaturalTons * edibleTrophicFraction, PhysicalConstants.BIOMASS_ENERGY_DENSITY_FLORA_WILD_MJ_PER_KG);
        double edibleDensityGJPerKm2 = maxEdibleWildGJ / Math.max(1e-3, cellAreaKm2);
        // Holling Type II parameters: search efficiency a = 1.8 km^2/yr, handling time h = 0.20 yr/GJ (max 5.0 GJ/pers/yr)
        final double searchRateKm2PerYr = 1.8;
        final double handlingTimeYrPerGJ = 0.20;
        double perCapitaIntakeGJ = (searchRateKm2PerYr * edibleDensityGJPerKm2)
                / (1.0 + searchRateKm2PerYr * handlingTimeYrPerGJ * edibleDensityGJPerKm2);
        return Math.min(maxEdibleWildGJ, cellPop * perCapitaIntakeGJ);
    }

    /**
     * Computes annual edible caloric food harvest flux (GJ/yr) from cellular agricultural grain stocks
     * (stored in kg dry grain) and terrestrial/aquatic biomass pools (stored in metric tonnes)
     * via {@link org.ether.society.model.PhysicalUnitsHelper}.
     */
    static double computeAnnualEdibleFoodFluxGJ(
            double bioNaturalTons, double bioAgriKg, double bioLivestockTons, double bioFishTons,
            double cellPop, double cellAreaKm2) {
        double edibleNaturalGJ = computeHollingTypeIIWildHarvestGJ(bioNaturalTons, cellPop, cellAreaKm2);
        double edibleAgriGJ = org.ether.society.model.PhysicalUnitsHelper.biomassKgToEnergyGJ(
                bioAgriKg * 0.70, PhysicalConstants.BIOMASS_ENERGY_DENSITY_GRAIN_DRY_MJ_PER_KG);
        double edibleFaunaGJ = org.ether.society.model.PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                bioLivestockTons * 0.15, PhysicalConstants.BIOMASS_ENERGY_DENSITY_FAUNA_MJ_PER_KG);
        double edibleFishGJ = org.ether.society.model.PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                bioFishTons * 0.25, PhysicalConstants.BIOMASS_ENERGY_DENSITY_MARINE_MJ_PER_KG);
        return edibleNaturalGJ + edibleAgriGJ + edibleFaunaGJ + edibleFishGJ;
    }
}
