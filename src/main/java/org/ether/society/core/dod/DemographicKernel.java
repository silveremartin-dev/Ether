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
 * <b>Governing Principles &amp; Universal Biophysical Laws ({@code AGENTS.md} §10.1–§10.3):</b>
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
        this.nextFreeSlotHint = 0;
    }

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(DemographicKernel.class);

    static final float SILER_CRUDE_JUVENILE_RATE = 0.0028f;
    static final float SILER_CRUDE_BACKGROUND_RATE = 0.0127f;
    static final float SILER_CRUDE_SENESCENT_RATE = 0.0095f;

    /** Precomputed Gompertz-Siler exponential constants: exp(0.08 * {29.5, 54.5, 78.0}). */
    private static final double EXP_008_295 = Math.exp(0.08 * 29.5);
    private static final double EXP_008_545 = Math.exp(0.08 * 54.5);
    private static final double EXP_008_780 = Math.exp(0.08 * 78.0);

    private float[] cachedCellHumanPop;
    private float[] cachedCellDemand;
    private float[] cachedCellSatisfaction;
    private float[] cachedCellRenewableFlowGJ;
    private int[] activeCellIndices;
    private int activeCellCount = 0;
    private int nextFreeSlotHint = 0;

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
        nextFreeSlotHint = CohortMitosisProcessor.processMitosis(agents, targetCohortSize, baseSeed, 0, lifespanScale);
    }

    /**
     * Computes the smooth ($C^\infty$) trophic biomass mobilization ratio relative to baseline foraging
     * from dimensionless extended-phenotype ratio \(\Pi_K = K / (N \cdot M_b)\) and aquatic/marine biomass availability.
     */
    private static double computeSmoothTrophicRatio(double piK, double fishBiomass, double areaScale) {
        // Coastal marine protein subsidy transitions smoothly with areal fish stock density (Contract 3)
        double fishHalfSat = Math.max(1e-3, 250.0 * areaScale);
        double coastalShare = Math.tanh(Math.max(0.0, fishBiomass) / fishHalfSat);
        double foragerRatio = 1.0 + 0.22222222 * coastalShare;
        // Continuous C^infty Michaelis-Menten exosomatic trophic mobilization driven by dimensionless Pi_K
        double piKPos = Math.max(0.0, piK);
        double exosomaticExpansion = 6.82 * (piKPos / (piKPos + 14.0));
        return foragerRatio + exosomaticExpansion;
    }

    /**
     * Evaluates caloric consumption, mass updates, age progression, births, and deaths per cohort.
     */
    private void processMetabolism(WorldBuffer world, AgentBuffer agents, float dtYears) {
        OrganismBiophysicalProfile organism = world.getOrganismProfile();
        final double annualMetabolicGJ = organism.annualBasalMetabolicEnergyGJ();
        final double gestationEnergyGJ = organism.gestationBroodEnergyGJ();
        // Quarter-power allometric time scale relative to Homo sapiens (1.0 for Homo sapiens)
        final double lifespanScale = organism.referenceLifespanYears() / OrganismBiophysicalProfile.HOMO_SAPIENS.referenceLifespanYears();

        float[] mass = agents.getMass();
        float[] energy = agents.getEnergy();
        float[] sigma = agents.getSigmaCost();
        float[] perceivedImrArr = agents.getPerceivedImr();
        float[] stage0Arr = agents.getAgeStage0_14();
        float[] stage1Arr = agents.getAgeStage15_44();
        float[] stage2Arr = agents.getAgeStage45_64();
        float[] stage3Arr = agents.getAgeStage65Plus();
        int[] hexIds = agents.getHexIds();
        float[] food = world.getFoodResource();
        float[] age = agents.getAge();
        float[] births = agents.getBirths();
        float[] deaths = agents.getDeaths();

        float[] humanPopulation = world.getHumanPopulation();
        java.util.Arrays.fill(humanPopulation, 0.0f);
        float[] foodConsumedInit = world.getEnergyFoodConsumed();
        if (foodConsumedInit != null) {
            java.util.Arrays.fill(foodConsumedInit, 0.0f);
        }

        float dtInYears = Math.max(0.0001f, dtYears);
        float minMassThreshold = Math.max(0.0001f, Math.min(0.05f, targetCohortSize * 0.001f));

        int worldCap = world.getCapacity();
        if (cachedCellDemand == null || cachedCellDemand.length < worldCap) {
            cachedCellDemand = new float[worldCap];
            cachedCellSatisfaction = new float[worldCap];
            cachedCellHumanPop = new float[worldCap];
            cachedCellRenewableFlowGJ = new float[worldCap];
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
        float[] tempArr = world.getTemperature();
        float[] rainArr = world.getRainfall();
        float[] lifespanArr = world.getLifespan();
        float[] foodConsumedArr = world.getEnergyFoodConsumed();

        int activeLimit = agents.getActiveSlotLimit();
        // Step 1: Accumulate active cohort population per cell
        for (int i = 0; i < activeLimit; i++) {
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
                double cellTempC = (tempArr != null && h < tempArr.length) ? tempArr[h] : 15.0;
                double cellRainMm = (rainArr != null && h < rainArr.length) ? rainArr[h] : 800.0;
                float totalAnnualFoodFluxGJ = (float) computeAnnualEdibleFoodFluxGJ(
                        bioNatArr[h], bioAgriArr[h], livestockBio, fishBio, cellPop, cellAreaKm2, cellTempC, cellRainMm);
                cachedCellRenewableFlowGJ[h] = totalAnnualFoodFluxGJ;

                float foodHarvestTickGJ = totalAnnualFoodFluxGJ * dtInYears;
                float totalAvailableFoodGJ = food[h] + foodHarvestTickGJ;

                cachedCellSatisfaction[h] = Math.clamp(totalAvailableFoodGJ / Math.max(1e-6f, cellDemand), 0.0f, 1.0f);
                float consumed = Math.min(totalAvailableFoodGJ, cellDemand);
                float surplus = Math.max(0.0f, totalAvailableFoodGJ - consumed);

                float storageLogistic = (float) Math.tanh(capPerCap / 35.0);
                float storageYears = 0.083f + 1.417f * storageLogistic;
                float maxGranaryCapacity = cellDemand * (storageYears / dtInYears);
                food[h] = Math.min(maxGranaryCapacity, surplus);
                foodConsumedArr[h] = consumed / dtInYears;
            } else {
                cachedCellSatisfaction[h] = 1.0f;
            }
        }

        // Step 3: Cohort Metabolic & Demographic Evolution Pass (hoist tick-invariant constants)
        float[][] culture = agents.getCulture();
        float[] infoBitsArr = world.getInformationBits();
        double basalInfoBits = Math.max(1.0, organism.basalInformationBitsPerIndividual());
        double genTauYears = 25.0 * lifespanScale;
        double genDecay = Math.exp(-dtInYears / genTauYears);
        double w0 = 14.0 * lifespanScale;
        double w1 = 30.0 * lifespanScale;
        double w2 = 20.0 * lifespanScale;
        double alpha0 = 1.0 / (15.0 * lifespanScale);
        double alpha1 = 1.0 / (30.0 * lifespanScale);
        double alpha2 = 1.0 / (20.0 * lifespanScale);
        double stay0 = Math.exp(-alpha0 * dtInYears);
        double stay1 = Math.exp(-alpha1 * dtInYears);
        double stay2 = Math.exp(-alpha2 * dtInYears);
        double gompertz1 = (0.0001 / lifespanScale) * EXP_008_295;
        double gompertz2 = (0.0001 / lifespanScale) * EXP_008_545;
        double gompertz3 = (0.0001 / lifespanScale) * EXP_008_780;
        double invFoodHorizon = 1.0 / Math.max(0.25, dtInYears);

        double tickNaturalDeaths = 0.0;
        double tickFamineDeaths = 0.0;

        for (int i = 0; i < activeLimit; i++) {
            int hIdx = hexIds[i];
            if (hIdx < 0 || hIdx >= worldCap) continue;
            float m = mass[i];
            if (m < minMassThreshold) {
                hexIds[i] = -1;
                continue;
            }

            sigma[i] = (float) Math.pow(m, 1.05) * 0.01f;

            float totalCellPop = Math.max(m, cachedCellHumanPop[hIdx]);
            double piK = organism.computeExtendedPhenotypeRatio(
                    (capArr != null && hIdx < capArr.length) ? capArr[hIdx] : 0.0, totalCellPop);
            double fishBio = (bioFishArr != null && hIdx < bioFishArr.length) ? bioFishArr[hIdx] : 0.0;
            double cellAreaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, hIdx));
            double trophicRatio = computeSmoothTrophicRatio(piK, fishBio, cellAreaScale);

            float foodSatisfaction = cachedCellSatisfaction[hIdx];
            double baseMetabolicNeed = m * annualMetabolicGJ * dtInYears;
            float foodTaken = (float) (baseMetabolicNeed * trophicRatio * foodSatisfaction);

            // Smooth Total Anatomical Exploitation (Binford 1978, Speth 1983): portable tools/nests bounded by Pi_K <= 0.076923
            if (foodTaken > 0.0f && piK < 0.076923) {
                double foragerWeight = 1.0 - Math.tanh(piK / 0.307692);
                double portableCapCeiling = totalCellPop * organism.extendedPhenotypeKgForRatio(0.076923);
                double deltaToolKg = foodTaken * PhysicalConstants.CARCASS_MATERIAL_BYPRODUCT_FRACTION * 0.05 * foragerWeight;
                double cappedDelta = Math.max(0.0, Math.min(portableCapCeiling, capArr[hIdx] + deltaToolKg) - capArr[hIdx]);
                if (cappedDelta > 0.0) {
                    world.adjustCapitalMass(hIdx, cappedDelta);
                }
            }

            // Smooth C^infty L-stable exponential somatic energy relaxation in [0, 100] (Contract 1 dt-invariant)
            double satGate = SmoothMath.sigmoid(foodSatisfaction, 0.80, 0.05);
            double targetEnergy = 100.0 * satGate * foodSatisfaction;
            double energyRelaxRateYr = 1.8 * satGate + 3.6 * (1.0 - satGate);
            double relaxAlpha = 1.0 - Math.exp(-energyRelaxRateYr * dtInYears);
            energy[i] = Math.clamp((float) (energy[i] + (targetEnergy - energy[i]) * relaxAlpha), 0.0f, 100.0f);

            // 1. 4-Stage Leslie Age Structure & Siler (1979) Competing-Risks Mortality + Exact Life Table e_0
            float f0 = stage0Arr[i];
            float f1 = stage1Arr[i];
            float f2 = stage2Arr[i];
            float f3 = stage3Arr[i];
            float fSum = f0 + f1 + f2 + f3;
            if (fSum <= 0.01f) {
                // Lazy initialization for standalone unit tests that did not populate Leslie stages
                double initMod = SmoothMath.sigmoid(piK, 18.461538, 4.615385);
                f0 = (float) (0.38 - 0.10 * initMod);
                f1 = (float) (0.43 + 0.02 * initMod);
                f2 = (float) (0.14 + 0.05 * initMod);
                f3 = Math.max(0.01f, 1.0f - f0 - f1 - f2);
            } else {
                f0 /= fSum;
                f1 /= fSum;
                f2 /= fSum;
                f3 /= fSum;
            }
            double m0 = m * f0;
            double m1 = m * f1;
            double m2 = m * f2;
            double m3 = m * f3;

            // Omran (1971) / Cutler & Miller (2005) Sanitary, Potable Water & Non-Rival Medical Knowledge Infant Mortality q_0
            // Coupling q_0 to dimensionless Pi_K AND non-rival medical/sanitation informationBits enables the rapid 1950-1980
            // mortality drop while perceivedImr lags by 25 years (Cat B #2 demographic boom).
            float cellWater = (waterArr != null && hIdx < waterArr.length) ? waterArr[hIdx] : 10.0f;
            double waterHalfSat = Math.max(1e-4, 10.0 * cellAreaScale);
            double waterSecurity = 0.30 + 0.70 * (cellWater / (waterHalfSat + Math.max(0.0, cellWater)));
            // Omran (1971) / Cutler, Deaton & Lleras-Muney (2006) Sanitary, Potable Water & Modern Medical Transition:
            // O(1) log-space lookup via canonical informationBitsLog (zero transcendental log10 per cell):
            // (800 CE: log10PiInfo ~ 1.5, 1800 CE: ~ 2.3, 1914 CE: ~ 3.05, post-1950 antibiotics/vaccines: >= 3.3).
            double infoLogNats = (hIdx >= 0 && hIdx < world.getCapacity())
                    ? world.resolveInformationLogNats(hIdx) : 0.0;
            double log10PiInfo = org.ether.society.model.PhysicalUnitsHelper.informationLogNatsToLog10Ratio(infoLogNats);
            double modernMedicine = SmoothMath.sigmoid(log10PiInfo, 3.35, 0.30) * SmoothMath.sigmoid(piK, 20.0, 6.0);
            // Cutler & Miller (2005) / Deaton (2013): sanitary water filtration & municipal sewerage require BOTH
            // physical infrastructure (piK) and public-health / germ-theory engineering know-how (log10PiInfo ~ 2.35),
            // preventing pre-industrial masonry/palace capital from inflating e_0 to 40+ yr before 1850 while
            // preserving 20th-century Global South sanitation gains.
            double sanitationKnowHow = SmoothMath.sigmoid(log10PiInfo, 2.35, 0.25);
            double fClean = Math.min(1.0, sanitationKnowHow * (piK / (piK + 35.0)) * Math.min(1.0, waterSecurity) + 0.55 * modernMedicine);
            double piKSq = piK * piK;
            double fSewer = sanitationKnowHow * (piKSq / (piKSq + (45.0 * 45.0)));
            double oneMinusClean = Math.max(0.0, 1.0 - fClean);
            double unsanitaryExposure = oneMinusClean * Math.sqrt(oneMinusClean) * (1.0 - 0.5 * fSewer);
            double nutritionalStress = 1.5 - 0.5 * foodSatisfaction;
            double waterStress = 1.0 + 0.5 * (1.0 - waterSecurity) * (1.0 - 0.70 * fClean);
            double q0 = Math.clamp((0.005 + 0.295 * unsanitaryExposure) * nutritionalStress * waterStress, 0.005, 0.55);

            // Unsanitized urban crowding endemic disease hazard (McNeill 1976; Woods 2003; Contract 3 exact geodesic area):
            // Scale 250 hab/km^2 separates rural irrigated floodplains (Nile/Ganges) from dense urban graveyards.
            double popDensityKm2 = totalCellPop / Math.max(1e-3, world.getCellAreaKm2(hIdx));
            double crowdingDiseaseHazard = (0.016 * Math.tanh(popDensityKm2 / 250.0) * (1.0 - fSewer) * (1.0 - 0.85 * modernMedicine)) / lifespanScale;

            // Siler (1979) / Coale-Demeny Model West stage-specific hazards (mu0: 0-14, mu1: 15-44, mu2: 45-64, mu3: 65+)
            double acuteDeficit = Math.max(0.0, 1.0 - foodSatisfaction);
            double deficitMortality = acuteDeficit > 1e-4 ? 0.35 * SmoothMath.sigmoid(acuteDeficit, 0.40, 0.06) : 0.0;
            double energyMortality = energy[i] < 40.0f ? 0.45 * (1.0 - SmoothMath.sigmoid(energy[i], 15.0, 4.0)) : 0.0;
            double starvationMortality = (deficitMortality + energyMortality) / lifespanScale;
            double medAdultFactor = 1.0 - 0.55 * modernMedicine;
            double medSenescenceFactor = 1.0 - 0.32 * modernMedicine;
            double muChild = ((0.0012 + 0.0185 * unsanitaryExposure) * medAdultFactor) / lifespanScale + crowdingDiseaseHazard;
            double muBg = ((0.0010 + 0.0138 * unsanitaryExposure) * medAdultFactor) / lifespanScale + crowdingDiseaseHazard * 0.75;
            double mu0 = muChild + starvationMortality;
            double mu1 = muBg + gompertz1 * medAdultFactor + starvationMortality;
            double mu2 = muBg + gompertz2 * medSenescenceFactor + starvationMortality;
            double mu3 = muBg + gompertz3 * medSenescenceFactor + starvationMortality;

            // Exact abridged life-table period life expectancy e_0 (Preston et al. 2001)
            double l1 = 1.0 - q0;
            double s0Life = Math.exp(-w0 * mu0);
            double l15 = l1 * s0Life;
            double s1Life = Math.exp(-w1 * mu1);
            double l45 = l15 * s1Life;
            double s2Life = Math.exp(-w2 * mu2);
            double l65 = l45 * s2Life;
            double e0 = (0.5 * q0 + l1) * lifespanScale
                    + l1 * (1.0 - s0Life) / Math.max(1e-6, mu0)
                    + l15 * (1.0 - s1Life) / Math.max(1e-6, mu1)
                    + l45 * (1.0 - s2Life) / Math.max(1e-6, mu2)
                    + l65 / Math.max(1e-6, mu3);
            if (lifespanArr != null && hIdx < lifespanArr.length) {
                lifespanArr[hIdx] = (float) Math.clamp(e0, 12.0 * lifespanScale, 110.0 * lifespanScale);
            }

            // 2. Generational-Lag Perceived Infant Mortality (Becker 1960; Caldwell 1976; Chesnais 1992; Lee 2003)
            // When initialized mid-transition (e.g., 1950 CE with modern medicine already lowering q0),
            // parental mortality perception starts from the prior 25-year pre-antibiotic cohort memory rather than instantaneous q0.
            double initPerceivedImr = Math.min(0.32, q0 + 0.24 * modernMedicine);
            double prevPerceivedImr = perceivedImrArr[i] > 0.001f ? perceivedImrArr[i] : initPerceivedImr;
            double perceivedImr = q0 + (prevPerceivedImr - q0) * genDecay;
            perceivedImrArr[i] = (float) Math.clamp(perceivedImr, 0.01, 0.55);

            // 3. Malthusian density-dependent negative feedback from Holling Type II foraging + cultivated biomass (reuses Step 2 cache)
            float kinshipNatalism = (culture != null && culture.length > 1 && culture[1] != null)
                    ? Math.clamp(culture[1][i], 0.0f, 1.0f)
                    : 0.5f;
            float nutritionalFactor = Math.clamp(0.15f + 0.85f * (energy[i] / 75.0f) * foodSatisfaction, 0.05f, 1.25f);
            float culturalFertilityMultiplier = 0.85f + 0.30f * kinshipNatalism;

            double edibleAgriBiomassGJ = org.ether.society.model.PhysicalUnitsHelper.biomassKgToEnergyGJ(
                    bioAgriArr[hIdx] * 0.70, PhysicalConstants.BIOMASS_ENERGY_DENSITY_GRAIN_DRY_MJ_PER_KG);
            double renewableAnnualFlowGJ = cachedCellRenewableFlowGJ[hIdx];
            double importedFoodFlowGJ = food[hIdx] * invFoodHorizon;
            double annualCellProductivityGJ = renewableAnnualFlowGJ + importedFoodFlowGJ;

            // Contract 4 Single-Responsibility: EnvironmentalKernel + SoilNutrientNPKEngine are the sole owners of
            // primary agricultural intensification (no duplicate boserupIntensification multiplier in DemographicKernel).
            double carryingCapacity = Math.max(1.0, annualCellProductivityGJ / annualMetabolicGJ);
            double malthusianPressure = totalCellPop / carryingCapacity;
            double pNorm = malthusianPressure / 0.94;
            double pNorm2 = pNorm * pNorm;
            double densityFeedback = 1.0 / (1.0 + pNorm2 * pNorm2);

            // 4. Stage-1 (15-44) Replacement-Insurance Fertility & Bocquet-Appel Neolithic Transition
            double agriCaloricShare = edibleAgriBiomassGJ / (renewableAnnualFlowGJ + 1e-4);
            double neolithicWeight = SmoothMath.sigmoid(agriCaloricShare + 0.35 * Math.tanh(piK / 0.461538), 0.25, 0.10);
            // Exact Lotka-Leslie reproductive survival identity with Chesnais (1992) & Lee (2003) generational
            // perception lag and Coale-Demeny proportional child-to-infant mortality scaling (zero 2.5x clamp):
            double perceivedMuChild = Math.max(muChild, (0.065 * perceivedImr) / lifespanScale);
            double perceivedMuAdult = Math.max(mu1, (0.045 * perceivedImr) / lifespanScale + gompertz1 * medAdultFactor);
            double perceivedAdultSurv = Math.max(0.20,
                    (1.0 - perceivedImr) * (alpha0 / (alpha0 + perceivedMuChild)) * (alpha1 / (alpha1 + perceivedMuAdult)));
            // Becker (1960) / Caldwell (1976) / Galor & Weil (2000) Unified Growth Theory Quantity-Quality Trade-off (zero sigmoids):
            float[] humanCapArr = world.getHumanCapital();
            double humanCapYr = (humanCapArr != null && hIdx < humanCapArr.length) ? Math.max(0.0, humanCapArr[hIdx]) : 0.0;
            double hNorm = humanCapYr / 9.5;
            double quantityQualityAtten = 1.0 - 0.30 * ((hNorm * hNorm) / (1.0 + hNorm * hNorm));
            double desiredSurvivingChildren = (2.02 + 0.10 * Math.min(1.0, perceivedImr / 0.25)) * quantityQualityAtten;
            double agrarianTfr = Math.clamp(desiredSurvivingChildren / perceivedAdultSurv, 1.15, 8.0);
            double foragerTfr = Math.clamp(2.35 / perceivedAdultSurv, 3.8, 6.2); // Bentley et al. (1993) lactational-amenorrhea IBI (~3.5-4 yr)
            double effectiveTfr = ((1.0 - neolithicWeight) * foragerTfr + neolithicWeight * agrarianTfr)
                    * Math.min(1.0, nutritionalFactor) * culturalFertilityMultiplier * densityFeedback;
            float[] fertilityArr = world.getFertility();
            if (fertilityArr != null && hIdx < fertilityArr.length) {
                fertilityArr[hIdx] = (float) Math.clamp(effectiveTfr, 0.5, 9.0);
            }
            // Births arise strictly from reproductive Stage 1 (15-44, width 30*s_life, 50% female -> / (60*s_life))
            double stage1BirthRate = Math.min(8.0 / (60.0 * lifespanScale), Math.max(0.0, effectiveTfr) / (60.0 * lifespanScale));
            float newBirths = (float) (m1 * stage1BirthRate * dtInYears);
            births[i] = (float) (m1 * stage1BirthRate);

            // 5. Maternal bioenergetic reproductive burden (acute starvation bounds viable live births)
            float reproductionMetabolicLoad = (float) (newBirths * gestationEnergyGJ);
            float reproductionFoodTaken = Math.min(food[hIdx], reproductionMetabolicLoad);
            food[hIdx] -= reproductionFoodTaken;
            foodConsumedArr[hIdx] += reproductionFoodTaken / dtInYears;
            double maternalViability = (reproductionMetabolicLoad > 1.0e-6f && foodSatisfaction < 0.5)
                    ? Math.clamp(0.35 + 0.65 * (reproductionFoodTaken / reproductionMetabolicLoad), 0.35, 1.0)
                    : 1.0;

            float survivingNewborns = (float) (newBirths * maternalViability * (1.0 - q0));
            float nonSurvivingInfants = newBirths - survivingNewborns;

            // 6. L-Stable 4-Stage Leslie Aging & Survival Integration (strictly positive & dt-invariant)

            double surv0 = Math.exp(-mu0 * dtInYears);
            double surv1 = Math.exp(-mu1 * dtInYears);
            double surv2 = Math.exp(-mu2 * dtInYears);
            double surv3 = Math.exp(-mu3 * dtInYears);

            double m0Next = m0 * surv0 * stay0 + survivingNewborns;
            double m1Next = m1 * surv1 * stay1 + m0 * surv0 * (1.0 - stay0);
            double m2Next = m2 * surv2 * stay2 + m1 * surv1 * (1.0 - stay1);
            double m3Next = m3 * surv3 + m2 * surv2 * (1.0 - stay2);

            double stageDeaths = m0 * (1.0 - surv0) + m1 * (1.0 - surv1) + m2 * (1.0 - surv2) + m3 * (1.0 - surv3);
            deaths[i] = (float) ((stageDeaths + nonSurvivingInfants) / dtInYears);
            if (stageDeaths > 0.0) {
                double meanMu = Math.max(1e-9, 0.25 * (mu0 + mu1 + mu2 + mu3));
                double famineShare = Math.clamp(starvationMortality / meanMu, 0.0, 1.0);
                tickFamineDeaths += stageDeaths * famineShare;
                tickNaturalDeaths += stageDeaths * (1.0 - famineShare);
            }
            if (nonSurvivingInfants > 0.0f) {
                tickNaturalDeaths += nonSurvivingInfants;
            }

            float newMass = (float) Math.max(0.0, m0Next + m1Next + m2Next + m3Next);
            mass[i] = newMass;

            if (newMass > minMassThreshold) {
                float nf0 = (float) (m0Next / newMass);
                float nf1 = (float) (m1Next / newMass);
                float nf2 = (float) (m2Next / newMass);
                float nf3 = Math.max(0.0f, 1.0f - nf0 - nf1 - nf2);
                stage0Arr[i] = nf0;
                stage1Arr[i] = nf1;
                stage2Arr[i] = nf2;
                stage3Arr[i] = nf3;
                age[i] = (float) ((7.5 * nf0 + 29.5 * nf1 + 54.5 * nf2 + 74.0 * nf3) * lifespanScale);
            }

            if (mass[i] < minMassThreshold) {
                hexIds[i] = -1;
                mass[i] = 0.0f;
                births[i] = 0.0f;
                deaths[i] = 0.0f;
            } else {
                humanPopulation[hIdx] += mass[i];
            }
        }

        if (tickNaturalDeaths > 0.0) {
            world.getMortalityLedger().recordNaturalBaselineDeaths(tickNaturalDeaths);
        }
        if (tickFamineDeaths > 0.0) {
            world.getMortalityLedger().recordFamineCaloricDeaths(tickFamineDeaths);
        }

        for (int k = 0; k < activeCellCount; k++) {
            int h = activeCellIndices[k];
            cachedCellDemand[h] = 0.0f;
            cachedCellHumanPop[h] = 0.0f;
            cachedCellSatisfaction[h] = 1.0f;
            cachedCellRenewableFlowGJ[h] = 0.0f;
        }

        if (logger.isDebugEnabled()) {
            int activeCohorts = 0;
            float totalMassVal = 0.0f;
            for (int i = 0; i < activeLimit; i++) {
                if (hexIds[i] != -1) { activeCohorts++; totalMassVal += mass[i]; }
            }
            if (activeCohorts < 100 || activeCohorts % 1000 == 0) {
                logger.debug("DemographicKernel: Active cohorts: {}, Total mass: {}", activeCohorts, (long) totalMassVal);
            }
        }
    }

    static double computeClimateEdibleWildFractionPerYear(double tempC, double rainMm) { return DemographicForagingHelper.computeClimateEdibleWildFractionPerYear(tempC, rainMm); }
    static double computeHollingTypeIIWildHarvestGJ(double bioNaturalTons, double cellPop, double cellAreaKm2) { return DemographicForagingHelper.computeHollingTypeIIWildHarvestGJ(bioNaturalTons, cellPop, cellAreaKm2, 15.0, 800.0); }
    static double computeHollingTypeIIWildHarvestGJ(double bioNaturalTons, double cellPop, double cellAreaKm2, double tempC, double rainMm) { return DemographicForagingHelper.computeHollingTypeIIWildHarvestGJ(bioNaturalTons, cellPop, cellAreaKm2, tempC, rainMm); }
    static double computeAnnualEdibleFoodFluxGJ(double bioNaturalTons, double bioAgriKg, double bioLivestockTons, double bioFishTons, double cellPop, double cellAreaKm2, double tempC, double rainMm) {
        return DemographicForagingHelper.computeAnnualEdibleFoodFluxGJ(bioNaturalTons, bioAgriKg, bioLivestockTons, bioFishTons, cellPop, cellAreaKm2, tempC, rainMm);
    }
}
