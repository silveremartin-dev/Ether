package org.ether.society.core.dod;

import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.PhysicalConstants;

/**
 * Data-Oriented Environmental Kernel.
 * <p>
 * Models ecological biomass regeneration, agricultural yields, and natural resource decay
 * governed by smooth ($C^\infty$) differential equations anchored in Farquhar C3/C4 Photosynthesis
 * kinetics (FvCB), Priestley-Taylor Potential Evapotranspiration (PET), Lieth (1975) Miami NPP,
 * continuous topographic slope retention, and physical capital intensification ({@code AGENTS.md} §3, §10.1, §10.2).
 * </p>
 * <p>
 * Mathematically synchronized with {@code native/ether-core-native/src/environmental.rs}.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class EnvironmentalKernel {

    private static final int LUT_TEMP_MIN = -10;
    private static final int LUT_TEMP_MAX = 45;
    private static final int LUT_TEMP_STEPS = LUT_TEMP_MAX - LUT_TEMP_MIN + 1; // 56
    private static final int LUT_CO2_MIN = 150;
    private static final int LUT_CO2_MAX = 1000;
    private static final int LUT_CO2_STEP_SIZE = 25;
    private static final int LUT_CO2_STEPS = (LUT_CO2_MAX - LUT_CO2_MIN) / LUT_CO2_STEP_SIZE + 1; // 35

    private static final float[][] FVCB_PHOTOSYNTHESIS_LUT = new float[LUT_TEMP_STEPS][LUT_CO2_STEPS];

    static {
        // Pre-compute C^infty smooth Farquhar FvCB assimilation LUT (Medlyn et al. 2002 peaked response)
        for (int tIdx = 0; tIdx < LUT_TEMP_STEPS; tIdx++) {
            double tempC = LUT_TEMP_MIN + tIdx;
            double tempK = tempC + PhysicalConstants.KELVIN_ZERO_CELSIUS;
            double chillActivation = SmoothMath.sigmoid(tempC, -1.0, 1.8);
            double heatPreservation = 1.0 - SmoothMath.sigmoid(tempC, 39.5, 2.5);
            double invDiff = (1.0 / 298.15) - (1.0 / tempK);

            double vcmax = 60.0 * Math.exp((65000.0 / PhysicalConstants.R_GAS_CONSTANT) * invDiff);
            double gammaStar = 42.75 * Math.exp((37830.0 / PhysicalConstants.R_GAS_CONSTANT) * invDiff);
            double kc = 404.9 * Math.exp((79430.0 / PhysicalConstants.R_GAS_CONSTANT) * invDiff);
            double ko = 278.4 * Math.exp((36380.0 / PhysicalConstants.R_GAS_CONSTANT) * invDiff);
            double km = kc * (1.0 + 210.0 / ko);

            for (int cIdx = 0; cIdx < LUT_CO2_STEPS; cIdx++) {
                double co2Ppm = LUT_CO2_MIN + cIdx * LUT_CO2_STEP_SIZE;
                double ci = co2Ppm * 0.70;
                double netCi = SmoothMath.softplus(ci - gammaStar, 1.0);
                double ac = vcmax * netCi / SmoothMath.softmax(1.0, ci + km, 2.0);
                double aj = 0.5 * vcmax * netCi / SmoothMath.softmax(1.0, ci + 2.0 * gammaStar, 2.0);
                double anet = SmoothMath.softmin(ac, aj, 0.5) * chillActivation * heatPreservation;
                float normalizedYield = (float) Math.clamp(0.05 + anet / 25.0, 0.05, 1.50);
                FVCB_PHOTOSYNTHESIS_LUT[tIdx][cIdx] = normalizedYield;
            }
        }
    }

    /**
     * Evaluates photosynthetic assimilation factor via bilinear interpolation over the precomputed
     * Farquhar FvCB LUT for smooth $C^1$ temperature and $\text{CO}_2$ sensitivity.
     *
     * @param tempC  surface air temperature (°C)
     * @param co2Ppm atmospheric $\text{CO}_2$ concentration (ppm)
     * @return normalized photosynthetic assimilation multiplier in $[0.05, 1.50]$
     */
    public static float evaluateFarquharYield(float tempC, float co2Ppm) {
        float tPos = Math.clamp(tempC - LUT_TEMP_MIN, 0.0f, (float) (LUT_TEMP_STEPS - 1));
        float cPos = Math.clamp((co2Ppm - LUT_CO2_MIN) / (float) LUT_CO2_STEP_SIZE, 0.0f, (float) (LUT_CO2_STEPS - 1));
        int t0 = Math.min((int) tPos, LUT_TEMP_STEPS - 2);
        int c0 = Math.min((int) cPos, LUT_CO2_STEPS - 2);
        float ft = tPos - t0;
        float fc = cPos - c0;
        float v00 = FVCB_PHOTOSYNTHESIS_LUT[t0][c0];
        float v10 = FVCB_PHOTOSYNTHESIS_LUT[t0 + 1][c0];
        float v01 = FVCB_PHOTOSYNTHESIS_LUT[t0][c0 + 1];
        float v11 = FVCB_PHOTOSYNTHESIS_LUT[t0 + 1][c0 + 1];
        float v0 = v00 + ft * (v10 - v00);
        float v1 = v01 + ft * (v11 - v01);
        return v0 + fc * (v1 - v0);
    }

    /**
     * Calculates Beer-Lambert canopy light transmission fraction $I / I_0 = \exp(-k_{\text{ext}} \cdot \text{LAI})$.
     *
     * @param leafAreaIndex   Leaf Area Index ($\text{m}^2/\text{m}^2$)
     * @param extinctionCoeff canopy light extinction coefficient $k_{\text{ext}}$
     * @return light transmission fraction to understory in $[0.0, 1.0]$
     */
    public static float calculateBeerLambertCanopyTransmission(float leafAreaIndex, float extinctionCoeff) {
        if (leafAreaIndex <= 0.0f) return 1.0f;
        return (float) Math.exp(-extinctionCoeff * leafAreaIndex);
    }

    private static final int PET_LUT_MIN = -5;
    private static final int PET_LUT_MAX = 50;
    private static final int PET_LUT_STEPS = (PET_LUT_MAX - PET_LUT_MIN) * 2 + 1; // 111 steps (0.5A°C)
    private static final float[] PET_LUT = new float[PET_LUT_STEPS];

    static {
        for (int i = 0; i < PET_LUT_STEPS; i++) {
            double t = PET_LUT_MIN + i * 0.5;
            double delta = (4098.0 * (0.6108 * Math.exp(17.27 * t / (t + 237.3)))) / ((t + 237.3) * (t + 237.3));
            double gammaPsy = 0.066;
            double alphaPT = 1.26;
            double netSolarRadiationMmEquiv = SmoothMath.softmax(100.0, (t + 10.0) * 35.0, 0.05);
            PET_LUT[i] = (float) (alphaPT * (delta / (delta + gammaPsy)) * netSolarRadiationMmEquiv);
        }
    }

    /**
     * Calculates Priestley-Taylor Potential Evapotranspiration (PET in mm/year).
     *
     * @param tempC surface air temperature (°C)
     * @return annual potential evapotranspiration (mm/yr)
     */
    public static float calculatePriestleyTaylorPET(float tempC) {
        if (tempC <= -5.0f) return PET_LUT[0];
        if (tempC >= 50.0f) return PET_LUT[PET_LUT_STEPS - 1];
        float idxF = (tempC - PET_LUT_MIN) * 2.0f;
        int idx = Math.min((int) idxF, PET_LUT_STEPS - 2);
        float frac = idxF - idx;
        return PET_LUT[idx] + frac * (PET_LUT[idx + 1] - PET_LUT[idx]);
    }

    /**
     * Executes one environmental update tick with default month {@code 0}.
     */
    /**
     * Executes one environmental update tick over all active land cells in {@link WorldBuffer}
     * using the canonical {@link org.ether.society.core.SimulationTimeStep}.
     *
     * @param world    DOD buffer container for world state
     * @param month    current simulation month
     * @param timeStep canonical time step representation
     */
    public void tick(WorldBuffer world, int month, org.ether.society.core.SimulationTimeStep timeStep) {
        tickWithDtYears(world, timeStep != null ? timeStep.dtYearsF() : 1.0f / 12.0f);
    }

    /**
     * Legacy tick overload accepting raw time delta. Automatically normalizes via {@link org.ether.society.core.SimulationTimeStep}.
     *
     * @param world DOD buffer container for world state
     * @param dt    time delta in days or seconds (if &gt; 1000)
     */
    public void tick(WorldBuffer world, float dt) {
        tick(world, 0, dt);
    }

    /**
     * Executes one environmental update tick over all active land cells in {@link WorldBuffer}.
     *
     * @param world DOD buffer container for world state
     * @param month current simulation month
     * @param dt    time delta in days or seconds (if &gt; 1000)
     */
    public void tick(WorldBuffer world, int month, float dt) {
        float dtYears = dt > 1000.0f
                ? (float) (dt / PhysicalConstants.SECONDS_PER_JULIAN_YEAR)
                : (float) (dt > 20.0f ? dt / PhysicalConstants.DAYS_PER_JULIAN_YEAR : dt);
        tickWithDtYears(world, dtYears);
    }

    private float[] bioAgriSnapshot;

    private void tickWithDtYears(WorldBuffer world, float dtYears) {
        float[] food = world.getFoodResource();
        float[] temp = world.getTemperature();
        float[] rain = world.getRainfall();
        float[] elev = world.getElevation();

        int[] landIndices = world.getLandIndices();
        if (landIndices == null) return;

        // Law 1: Update continuous 100-kyr orbital/glacial paleoclimate forcing (CO2, sea level, volatility, Green Sahara)
        double currentYear = world.getCurrentYear();
        org.ether.society.data.PaleoForcing100KyrService.PaleoForcingSample paleo =
                org.ether.society.data.PaleoForcing100KyrService.sample(currentYear);
        // Anthropogenic fossil CO2 emissions accumulate on top of orbital background CO2
        float[] fossilFluxArr = world.getFossilEnergyFlux();
        double annualFossilGj = 0.0;
        if (fossilFluxArr != null) {
            for (int k = 0; k < landIndices.length; k++) {
                int idxCell = landIndices[k];
                if (idxCell >= 0 && idxCell < fossilFluxArr.length) {
                    annualFossilGj += Math.max(0.0, fossilFluxArr[idxCell]);
                }
            }
        }
        // ~0.025 tC/GJ average fossil carbon intensity; 2.12 GtC/ppm; ~55% ocean/biosphere airborne sink
        double anthroCo2RatePpmPerYr = (annualFossilGj * 0.025 * 1.0e-9 / 2.12) * 0.45;
        double bgCo2 = paleo.co2Ppm();
        double curCo2 = world.getGlobalCo2Ppm();
        // Relax naturally toward orbital background CO2 while integrating anthropogenic fossil forcing
        double nextCo2 = bgCo2 + (curCo2 - bgCo2) * Math.exp(-0.004 * dtYears) + anthroCo2RatePpmPerYr * dtYears;
        world.setGlobalCo2Ppm(nextCo2);
        world.setPaleoSeaLevelM(paleo.seaLevelM());
        world.setGlobalClimaticVolatility(paleo.climaticVolatility());
        world.setAfricanMonsoonIndex(paleo.africanMonsoonIndex());

        float activeCo2Ppm = (float) world.getGlobalCo2Ppm();
        float refAreaKm2 = (float) org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2;

        float dtInYears = Math.max(0.0001f, dtYears);
        float foodRetentionFactor = (float) Math.exp(-0.03 * dtInYears);
        float agRelaxation = (float) (1.0 - Math.exp(-1.5 * dtInYears));

        float[] waterArr = world.getWaterResource();
        float[] humanArr = world.getHumanPopulation();
        float[] capArr = world.getResourceCapital();
        float[] convCapArr = world.getCapitalConverter();
        float[] livestockArr = world.getBiomassLivestock();
        float[] bioNatArr = world.getBiomassNatural();
        float[] bioAgriArr = world.getBiomassAgriculture();
        float[] thetaAgriArr = world.getThetaAgri();
        float[] soilFertArr = world.getSoilFertility();
        float[] riverArr = world.getRiverDischarge();
        float[] climVolArr = world.getClimaticVolatility();
        float[] socArr = world.getSoilOrganicCarbon();

        for (int idx = 0; idx < landIndices.length; idx++) {
            int i = landIndices[idx];
            if (i < 0 || i >= world.getCapacity()) continue;

            float areaScale = (float) Math.clamp(
                    org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i),
                    1.0e-5, 20.0);

            float tempC = temp[i];
            float elevationM = (elev != null && i < elev.length) ? elev[i] : 0.0f;
            float waterAvail = (waterArr != null && i < waterArr.length) ? waterArr[i] : 0.0f;
            // Charney (1975) & Eltahir-Bras (1996) continental forest evapotranspiration precipitation recycling:
            // intact canopy maintains baseline precipitation (~1.00); severe deforestation reduces local rainfall by ~22%.
            double curBioNat = (bioNatArr != null && i < bioNatArr.length) ? Math.max(0.0, bioNatArr[i]) : 0.0;
            double pnvRefTonnes = computePotentialNaturalBiomassTonnes(tempC, Math.max(0.0, rain[i]), world.getCellAreaKm2(i));
            double forestCoverRatio = Math.clamp(curBioNat / Math.max(1.0, pnvRefTonnes), 0.0, 1.0);
            double charneyRainFactor = Math.clamp(0.78 + 0.26 * forestCoverRatio, 0.78, 1.04);

            // Hasselmann (1976) deterministic red-noise interannual climate variability (3-yr autocorrelation, +-12% rain):
            // keyed to (yearBucket, 15-deg climate cell) via SplitMix64 for 100% bitwise determinism and zero heap allocation.
            double simYear = currentYear;
            long yBucket = (long) Math.floor(simYear / 3.0);
            double yFrac = (simYear / 3.0) - yBucket;
            long cellRegionHash = ((long) Math.floor((world.getLatitude(i) + 90.0) / 15.0) * 31L)
                    + (long) Math.floor((world.getLongitude(i) + 180.0) / 15.0);
            double n0 = 2.0 * org.ether.society.util.DeterministicPRNG.nextDouble(0x9E3779B97F4A7C15L, yBucket, cellRegionHash, 71L) - 1.0;
            double n1 = 2.0 * org.ether.society.util.DeterministicPRNG.nextDouble(0x9E3779B97F4A7C15L, yBucket + 1L, cellRegionHash, 71L) - 1.0;
            double hasselmannRainMod = 1.0 + 0.12 * (n0 + (n1 - n0) * yFrac);

            double effectiveRain = Math.max(0.0, rain[i] * charneyRainFactor * hasselmannRainMod);
            // Alluvial riparian moisture from major river discharge (Nile, Tigris-Euphrates, Indus, Yellow River):
            // enters effectiveMoisture BEFORE Miami NPP so hyper-arid riverine floodplains sustain irrigated agriculture.
            float riverBoostMm = (riverArr != null && i < riverArr.length)
                    ? (float) (850.0 * Math.tanh(riverArr[i] / 450.0)) : 0.0f;
            float effectiveMoisture = (float) SmoothMath.softmax(
                    effectiveRain + riverBoostMm,
                    SmoothMath.softmin(1500.0, effectiveRain + riverBoostMm + waterAvail * 0.8, 0.02),
                    0.05);

            float npp = calculateMiamiNPP(tempC, effectiveMoisture);
            float frostFactor = SmoothMath.sigmoidF(tempC, -4.0f, 2.5f);
            float posElev = Math.max(0.0f, elevationM);
            float elevNorm = posElev / 1800.0f;
            float slopeRetention = 1.0f / (1.0f + elevNorm * elevNorm);

            float baseProd = Math.clamp(150.0f + npp * 1.95f * frostFactor, 150.0f, 3800.0f) * areaScale;
            float fvcbFactor = evaluateFarquharYield(tempC, activeCo2Ppm);
            float pet = calculatePriestleyTaylorPET(tempC);
            float moistureAridityRatio = (float) SmoothMath.smoothClamp(
                    effectiveMoisture / Math.max(100.0f, pet), 0.40, 1.35, 8.0);
            float soilFert = (soilFertArr != null && i < soilFertArr.length) ? Math.clamp(soilFertArr[i], 0.15f, 1.2f) : 0.50f;
            float socFactor = (socArr != null && i < socArr.length && socArr[i] > 0.0f)
                    ? (float) Math.clamp(0.45 + 0.75 * Math.tanh(socArr[i] / 55.0), 0.35, 1.25) : 1.0f;
            // Update local climatic volatility (global ice-core volatility modulated by local aridity, buffered by rivers)
            if (climVolArr != null && i < climVolArr.length) {
                float hydroMoisture = rain[i] + riverBoostMm;
                double aridVolBoost = 1.0 + 0.35 * (1.0 - SmoothMath.sigmoid(hydroMoisture, 350.0, 120.0));
                climVolArr[i] = (float) Math.clamp(paleo.climaticVolatility() * aridVolBoost, 0.06, 1.60);
            }

            float humanPop = (humanArr != null && i < humanArr.length) ? humanArr[i] : 0.0f;
            float capital = (capArr != null && i < capArr.length) ? capArr[i] : 0.0f;
            float capPerCap = humanPop > 0.001f ? (capital / humanPop) : 0.0f;

            // Pre-industrial draft animal traction land share (Wrigley 1988, Smil 2008) from domesticated livestock biomass
            float bioDom = (livestockArr != null && i < livestockArr.length) ? livestockArr[i] : 0.0f;
            float animalTractionRatio = humanPop > 0.0f
                    ? (float) Math.tanh(bioDom / (humanPop * 0.35f + 1.0f))
                    : 0.0f;
            float fodderFactor = 1.0f - (float) PhysicalConstants.PREINDUSTRIAL_FODDER_LAND_FRACTION * animalTractionRatio;

            // Pure biophysical Farquhar-Priestley-Taylor climate factor (applies to wild flora & crops alike)
            float biophysicalClimateFactor = (float) SmoothMath.smoothClamp(
                    fvcbFactor * moistureAridityRatio, 0.40, 2.0, 6.0);

            // Cultivated agrarian mechanical & irrigation intensification (never applied to wild NPP, and not crushed by climate 2.0 clamp;
            // synthetic Haber-Bosch nitrogen & Liebig NPK stoichiometry are solely owned by SoilNutrientNPKEngine)
            boolean hasCap = capPerCap > 0.0f;
            float industrialBoost = hasCap ? (1.0f + 2.5f * (float) Math.tanh(capPerCap / 600.0f)) : 1.0f;
            float agroCropFactor = biophysicalClimateFactor * fodderFactor * industrialBoost;
            float arableLandCap = hasCap ? (0.08f + 0.92f * (float) Math.tanh(capPerCap / 80.0f)) : 0.08f;

            // Biophysical crop calorie ceiling per Res-4 reference area (177,049 ha; Lieth 1975 Miami NPP & Smil 2008 harvest index)
            float baseAgPotential = Math.clamp(npp * 1800.0f * slopeRetention * frostFactor, 500.0f, 3_600_000.0f);
            float maxAgPotential = baseAgPotential * areaScale * agroCropFactor * arableLandCap
                    * (hasCap ? (1.0f + 0.20f * (float) Math.log1p(capPerCap / 50.0f)) : 1.0f);
            float naturalProd = baseProd * biophysicalClimateFactor * dtInYears;

            // Wild foraging granary replenishment bounded to perishable hunter-gatherer camp storage (~2 months/cap)
            // so wild forests never generate phantom urban grain surpluses; cultivated biomassAgriculture is harvested
            // once in DemographicKernel (preventing double-harvesting).
            float wildForageAddition = naturalProd * 0.004f;
            float retainedFood = food[i] * foodRetentionFactor;
            float maxCellFoodCeiling = Math.max(50000.0f * areaScale, humanPop * 6.5f);
            float maxWildStore = humanPop * 0.6f;
            float nextFood = (retainedFood < maxWildStore)
                    ? Math.min(maxWildStore, retainedFood + wildForageAddition)
                    : retainedFood;
            food[i] = Math.clamp(nextFood, 0.0f, maxCellFoodCeiling);

            // Compute cultivated land fraction first to enforce physical land-area conservation between
            // wild forest biomass (bioNat) and tilled farmland (bioAgri) on the same H3 cell.
            float tAgri = (thetaAgriArr != null && i < thetaAgriArr.length) ? Math.clamp(thetaAgriArr[i], 0.0f, 1.0f) : 0.0f;
            float farmers = humanPop * tAgri;
            double workedFrac = 0.0;
            if (farmers > 0.001f) {
                float convCapPerFarmer = (convCapArr != null && i < convCapArr.length)
                        ? (convCapArr[i] / Math.max(1.0f, farmers)) : 0.0f;
                // Mechanized & draft-animal area worked per farmer [ha/farmer]: 0.8 ha manual -> 2.5 ha plow -> 25 ha tractor
                double haPerFarmer = 0.8 + 1.8 * animalTractionRatio + 22.0 * Math.tanh(convCapPerFarmer / 1200.0);
                double cellHa = Math.max(1.0, world.getCellAreaKm2(i) * 100.0);
                double arableFrac = Math.clamp(slopeRetention * frostFactor * (0.25 + 0.75 * soilFert), 0.02, 0.85);
                workedFrac = Math.min(1.0, (farmers * haPerFarmer) / Math.max(1.0, cellHa * arableFrac));
            }

            if (bioNatArr != null && i < bioNatArr.length) {
                float landClearingFactor = (float) Math.clamp(1.0 - 0.85 * workedFrac, 0.15, 1.0);
                float analyticalCapacityTons = (float) (computePotentialNaturalBiomassTonnes(tempC, effectiveMoisture, world.getCellAreaKm2(i))
                        * landClearingFactor);
                float foragerDependence = hasCap ? (1.0f - (float) Math.tanh(capPerCap / 25.0f)) : 1.0f;
                float minForagerBiomassTons = humanPop * 48.0f * foragerDependence;
                float natCeiling = Math.max(analyticalCapacityTons, minForagerBiomassTons);
                if (bioNatArr[i] > natCeiling) {
                    // Smooth land-clearing relaxation when farmland expands into wild canopy
                    float clearAlpha = 1.0f - (float) Math.exp(-0.12 * dtInYears);
                    bioNatArr[i] = bioNatArr[i] + (natCeiling - bioNatArr[i]) * clearAlpha;
                } else {
                    // L-stable ecological succession recovery toward climatic PNV ceiling at physical woody residence time
                    double residenceYrs = computeWoodyResidenceYears(tempC, effectiveMoisture);
                    float regrowAlpha = 1.0f - (float) Math.exp(-(dtInYears / residenceYrs) * Math.clamp(biophysicalClimateFactor, 0.25f, 1.5f));
                    bioNatArr[i] = Math.min(natCeiling, bioNatArr[i] + (natCeiling - bioNatArr[i]) * regrowAlpha);
                }
            }
            if (bioAgriArr != null && i < bioAgriArr.length) {
                float currentAgri = bioAgriArr[i];
                if (farmers > 0.001f || currentAgri > 0.0f) {
                    // Standing annual dry-grain crop biomass [kg] strictly bounded by biophysical yield, worked area,
                    // and Richerson, Boyd & Bettinger (2001) climatic stability exp(-6.0 * sigma_clim^2)
                    double localClimVol = (climVolArr != null && i < climVolArr.length) ? Math.max(0.05, climVolArr[i]) : 0.12;
                    double cropClimateStability = Math.exp(-6.0 * localClimVol * localClimVol);
                    float maxCellAgriKg = (float) ((maxAgPotential / 0.0105) * (0.55 + 0.75 * soilFert) * socFactor * cropClimateStability);
                    float targetAgriKg = (float) Math.min(maxCellAgriKg, maxCellAgriKg * workedFrac);
                    float updatedAgri = currentAgri + (targetAgriKg - currentAgri) * agRelaxation;
                    // Ecological succession when fields are abandoned (targetAgriKg < currentAgri)
                    if (updatedAgri < currentAgri && bioNatArr != null && i < bioNatArr.length) {
                        double abandonedTonnes = org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(currentAgri - updatedAgri);
                        bioNatArr[i] += (float) (abandonedTonnes * 0.25);
                    }
                    bioAgriArr[i] = Math.clamp(updatedAgri, 0.0f, Math.max(1.0f, maxCellAgriKg));
                }
            }
            // Parton et al. (1987) CENTURY Soil Organic Carbon (SOC) slow-pool balance (L-stable exponential integration):
            // continuous unfertilized monoculture tillage slowly oxidizes SOC; forest regrowth, fallow & alluvial river
            // flood-silt deposition (Nile, Tigris-Euphrates, Indus, Yellow River; Montgomery 2007) restore it.
            if (socArr != null && i < socArr.length && socArr[i] > 0.0f) {
                double riverM3s = (riverArr != null && i < riverArr.length) ? Math.max(0.0, riverArr[i]) : 0.0;
                double alluvialSiltInput = 0.032 * Math.tanh(riverM3s / 300.0) * slopeRetention;
                double litterInput = 0.040 * forestCoverRatio + 0.018 * workedFrac + alluvialSiltInput + 0.008;
                double kOxidation = (0.010 + 0.024 * workedFrac) * Math.exp(0.035 * Math.clamp(tempC - 15.0, -25.0, 25.0));
                double socEquilibrium = Math.clamp(55.0 * (litterInput / Math.max(0.005, kOxidation)), 15.0, 110.0);
                double socDecayRate = 0.012 * (1.0 + 2.0 * workedFrac);
                double socAlpha = 1.0 - Math.exp(-socDecayRate * dtInYears);
                socArr[i] = (float) Math.clamp(socArr[i] + (socEquilibrium - socArr[i]) * socAlpha, 10.0, 120.0);
            }
        }
    }

    /**
     * Computes undisturbed climatic Potential Natural Vegetation (PNV) standing biomass in metric tonnes
     * for a land cell from Lieth (1975) Miami NPP and climate-modulated woody residence time
     * (zero anthropogenic clearing, {@code landClearingFactor = 1.0}).
     *
     * @param tempC               mean surface air temperature (°C)
     * @param effectiveMoistureMm effective annual moisture (mm/yr)
     * @param cellAreaKm2         geodesic cell area (\(\text{km}^2\))
     * @return undisturbed climatic PNV standing biomass in metric tonnes
     */
    private static double computeWoodyResidenceYears(double tempC, double effectiveMoistureMm) {
        double forestAffinity = SmoothMath.sigmoid(Math.max(0.0, effectiveMoistureMm), 450.0, 166.67)
                * SmoothMath.sigmoid(tempC, 2.0, 4.0);
        return 25.0 * forestAffinity + 4.0 * (1.0 - forestAffinity);
    }

    public static double computePotentialNaturalBiomassTonnes(double tempC, double effectiveMoistureMm, double cellAreaKm2) {
        double safeAreaKm2 = Math.max(1.0e-3, cellAreaKm2);
        double areaScale = Math.clamp(safeAreaKm2 / org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2, 1.0e-5, 20.0);
        double npp = calculateMiamiNPP((float) tempC, (float) Math.max(0.0, effectiveMoistureMm));
        double residenceYears = computeWoodyResidenceYears(tempC, effectiveMoistureMm);
        return Math.max(10000.0 * areaScale, npp * safeAreaKm2 * residenceYears * 0.025);
    }

    /**
     * Computes smooth ($C^\infty$) Net Primary Productivity (NPP in $\text{g DM}/\text{m}^2/\text{yr}$)
     * analytically via the Lieth (1975) Miami Climate Model using soft-minimum coupling:
     * $$\text{NPP}(T, P) = \text{softmin}\!\left(\frac{3000}{1 + \exp(1.315 - 0.119\,T)},\; 3000\,(1 - \exp(-0.000664\,P))\right)$$
     *
     * @param tempC             mean surface temperature (°C)
     * @param effectivePrecipMm effective moisture / precipitation (mm/yr)
     * @return analytical NPP in metric tons of dry matter per $\text{km}^2$ per year
     */
    public static float calculateMiamiNPP(float tempC, float effectivePrecipMm) {
        double nppTemp = 3000.0 / (1.0 + Math.exp(1.315 - 0.119 * tempC));
        double posPrecip = SmoothMath.softplus(effectivePrecipMm, 0.2);
        double nppPrecip = 3000.0 * (1.0 - Math.exp(-0.000664 * posPrecip));
        return (float) Math.clamp(SmoothMath.softmin(nppTemp, nppPrecip, 0.02), 15.0, 3000.0);
    }
}
