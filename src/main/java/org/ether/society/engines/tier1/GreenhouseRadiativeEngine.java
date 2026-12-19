package org.ether.society.engines.tier1;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;
import org.ether.society.model.PhysicalConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Radiative Greenhouse Effect, Stefan-Boltzmann Equilibrium &amp; Clausius-Clapeyron Dynamics Engine.
 * <p>
 * Strictly governed by physical atmospheric concentrations ($[\text{CO}_2]$, $[\text{CH}_4]$) and
 * surface radiative physics ({@code AGENTS.md} §7.2, §10.1, §10.2), with zero dependency on
 * synthetic {@code avgTechLevel} mitigation cliffs.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class GreenhouseRadiativeEngine extends AbstractSimulationEngine {

    private static final double BASELINE_CO2_PPM = 280.0;
    private static final double BASELINE_CH4_PPB = 720.0;
    private static final double CLIMATE_SENSITIVITY_LAMBDA = 0.8; // °C per W/m² (ECS ~ 3.0 °C for 2x CO2)
    /** Held et al. (2010) / Geoffroy et al. (2013) 2-box ocean mixed-layer heat capacity [W·yr/(m²·K)]. */
    private static final double MIXED_LAYER_HEAT_CAP = 7.3;
    /** Deep ocean heat capacity [W·yr/(m²·K)]. */
    private static final double DEEP_OCEAN_HEAT_CAP = 106.0;
    /** Ocean vertical heat exchange coefficient gamma [W/(m²·K)]. */
    private static final double OCEAN_HEAT_EXCHANGE_GAMMA = 0.73;

    public static final double STEFAN_BOLTZMANN_SIGMA = 5.670374e-8;
    public static final double EMISSIVITY_EPSILON = 0.98;
    public static final double SOLAR_CONSTANT_TOA = 1361.0;
    public static final double LATENT_HEAT_VAPORIZATION_LV = 2.501e6;
    public static final double GAS_CONSTANT_VAPOR_RV = 461.5;
    public static final double REFERENCE_VAPOR_PRESSURE_E0 = 611.3;

    private double currentCo2Ppm = 280.0;
    private double currentCh4Ppb = 720.0;
    private double surfaceTempAnomalyC = 0.0;
    private double deepOceanTempAnomalyC = 0.0;
    private boolean thermalBoxesInitialized = false;
    private double seaLevelDeltaMeters = 0.0;
    private double previousAppliedDeltaT = 0.0;

    /** Constructs a radiative engine initialized to pre-industrial Holocene equilibrium (280 ppm CO2, 720 ppb CH4). */
    public GreenhouseRadiativeEngine() {
        this(280.0, 720.0);
    }

    /**
     * Constructs a radiative engine with explicit atmospheric greenhouse gas concentrations.
     *
     * @param initialCo2Ppm initial $\text{CO}_2$ concentration in ppm
     * @param initialCh4Ppb initial $\text{CH}_4$ concentration in ppb
     */
    public GreenhouseRadiativeEngine(double initialCo2Ppm, double initialCh4Ppb) {
        super("GreenhouseRadiativeEngine", "GreenhouseRadiativeEngine", EngineTier.TIER_1_BIOPHYSICAL);
        this.currentCo2Ppm = initialCo2Ppm;
        this.currentCh4Ppb = initialCh4Ppb;
    }

    @Override
    public void reset() {
        this.currentCo2Ppm = BASELINE_CO2_PPM;
        this.currentCh4Ppb = BASELINE_CH4_PPB;
        this.surfaceTempAnomalyC = 0.0;
        this.deepOceanTempAnomalyC = 0.0;
        this.thermalBoxesInitialized = false;
        this.seaLevelDeltaMeters = 0.0;
        this.previousAppliedDeltaT = 0.0;
    }

    /**
     * Calculates net radiative forcing in $\text{W/m}^2$ directly from physical atmospheric
     * $\text{CO}_2$ and $\text{CH}_4$ concentrations (Myhre et al. 1998; IPCC AR6):
     * $$\Delta F = 5.35 \ln\!\left(\frac{[\text{CO}_2]}{[\text{CO}_2]_0}\right) + 0.036\left(\sqrt{[\text{CH}_4]} - \sqrt{[\text{CH}_4]_0}\right)$$
     * Note: Negative anomalies ($[\text{CO}_2] < 280\,\text{ppm}$, e.g. glacial LGM $185\,\text{ppm}$)
     * produce authentic negative radiative forcing without artificial zero-clipping.
     *
     * @return radiative forcing anomaly in $\text{W/m}^2$
     */
    public double computeRadiativeForcingWpm2() {
        double co2Ratio = SmoothMath.softmax(50.0, currentCo2Ppm, 0.2) / BASELINE_CO2_PPM;
        double co2Forcing = 5.35 * Math.log(co2Ratio);
        double ch4Forcing = 0.036 * (Math.sqrt(SmoothMath.softplus(currentCh4Ppb, 0.2)) - Math.sqrt(BASELINE_CH4_PPB));
        return co2Forcing + ch4Forcing;
    }

    /**
     * Computes the global mean surface temperature anomaly (°C) relative to Holocene baseline.
     */
    public double computeTemperatureAnomalyC() {
        return computeRadiativeForcingWpm2() * CLIMATE_SENSITIVITY_LAMBDA;
    }

    /**
     * Calculates saturation vapor pressure $e_s(T)$ in Pascals using Clausius-Clapeyron.
     */
    public static double calculateClausiusClapeyronVaporPressurePa(double tempCelsius) {
        double tempK = SmoothMath.softmax(150.0, org.ether.society.model.PhysicalUnitsHelper.celsiusToKelvin(tempCelsius), 0.2);
        double refZeroK = org.ether.society.model.PhysicalUnitsHelper.celsiusToKelvin(0.0);
        double exponent = (LATENT_HEAT_VAPORIZATION_LV / GAS_CONSTANT_VAPOR_RV)
                * ((1.0 / refZeroK) - (1.0 / tempK));
        return REFERENCE_VAPOR_PRESSURE_E0 * Math.exp(Math.clamp(exponent, -15.0, 15.0));
    }

    /**
     * Computes radiative equilibrium surface temperature in Kelvin using Stefan-Boltzmann.
     */
    public static double calculateStefanBoltzmannEquilibriumTempK(double albedo, double greenhouseForcingWpm2) {
        double absorbedSolarFlux = (SOLAR_CONSTANT_TOA / 4.0) * (1.0 - Math.clamp(albedo, 0.05, 0.95));
        double totalDownwardFlux = absorbedSolarFlux + SmoothMath.softplus(greenhouseForcingWpm2, 2.0);
        double radiativeDenominator = EMISSIVITY_EPSILON * STEFAN_BOLTZMANN_SIGMA;
        return Math.pow(totalDownwardFlux / radiativeDenominator, 0.25);
    }

    /**
     * Computes equilibrium eustatic sea level rise in meters from thermal expansion and ice-sheet melt.
     */
    public double computeSeaLevelDeltaMeters() {
        return computeTemperatureAnomalyC() * 42.5;
    }

    /**
     * Advances radiative state by adding net greenhouse gas flux (emissions minus physical biosphere/CCS sinks).
     */
    public void addEmissions(double deltaCo2Ppm, double deltaCh4Ppb) {
        this.currentCo2Ppm = Math.max(50.0, this.currentCo2Ppm + deltaCo2Ppm);
        this.currentCh4Ppb = Math.max(50.0, this.currentCh4Ppb + deltaCh4Ppb);
        this.seaLevelDeltaMeters = computeSeaLevelDeltaMeters();
    }

    @Override
    public void tick(org.ether.society.core.dod.WorldBuffer buf, double dtYears, double dtMonthly) {
        if (buf == null || buf.getCapacity() == 0) return;

        // 1. Sync atmospheric CO2 directly from conserved WorldBuffer state (closes CO2 -> radiative forcing chain)
        double bufCo2 = buf.getGlobalCo2Ppm();
        if (bufCo2 > 50.0) {
            this.currentCo2Ppm = bufCo2;
        }

        // 2. Held et al. (2010) / Geoffroy et al. (2013) 2-box ocean thermal inertia model
        double forcingWpm2 = computeRadiativeForcingWpm2();
        double eqDeltaT = forcingWpm2 * CLIMATE_SENSITIVITY_LAMBDA;
        double glacialAlbedoBoost = 1.0 + 0.85 * SmoothMath.sigmoid(245.0 - this.currentCo2Ppm, 0.0, 10.0);
        double targetEqDeltaT = eqDeltaT * glacialAlbedoBoost;

        if (!thermalBoxesInitialized) {
            // Initialize boxes at t0 equilibrium anomaly without applying an unphysical jump on top of t0 rasters
            this.surfaceTempAnomalyC = targetEqDeltaT;
            this.deepOceanTempAnomalyC = targetEqDeltaT;
            this.previousAppliedDeltaT = targetEqDeltaT;
            this.thermalBoxesInitialized = true;
            buf.setGlobalGreenhouseDeltaTC(this.surfaceTempAnomalyC);
            return;
        }

        double dtSafe = Math.clamp(dtYears, 1.0e-4, 10.0);
        double lambdaInv = 1.0 / (CLIMATE_SENSITIVITY_LAMBDA * glacialAlbedoBoost);
        // Sub-step explicit Euler with dt <= 0.5 yr for unconditional stability of C_m = 7.3 W*yr/(m^2*K)
        int subSteps = Math.max(1, (int) Math.ceil(dtSafe / 0.5));
        double h = dtSafe / subSteps;
        for (int s = 0; s < subSteps; s++) {
            double dTs = (forcingWpm2 - lambdaInv * surfaceTempAnomalyC
                    - OCEAN_HEAT_EXCHANGE_GAMMA * (surfaceTempAnomalyC - deepOceanTempAnomalyC)) / MIXED_LAYER_HEAT_CAP;
            double dTd = (OCEAN_HEAT_EXCHANGE_GAMMA * (surfaceTempAnomalyC - deepOceanTempAnomalyC)) / DEEP_OCEAN_HEAT_CAP;
            surfaceTempAnomalyC = Math.clamp(surfaceTempAnomalyC + dTs * h, -15.0, 25.0);
            deepOceanTempAnomalyC = Math.clamp(deepOceanTempAnomalyC + dTd * h, -15.0, 25.0);
        }

        buf.setGlobalGreenhouseDeltaTC(this.surfaceTempAnomalyC);
        // Smooth thermosteric sea-level expansion (~0.30 m/C) tracked in dynamicSeaLevelM (never instant terrain erasure)
        this.seaLevelDeltaMeters = this.surfaceTempAnomalyC * 0.30;

        double incrementalDeltaT = this.surfaceTempAnomalyC - previousAppliedDeltaT;
        this.previousAppliedDeltaT = this.surfaceTempAnomalyC;
        if (Math.abs(incrementalDeltaT) < 1.0e-5) return;

        int n = buf.getCapacity();
        float[] tempArr = buf.getTemperature();
        for (int i = 0; i < n; i++) {
            tempArr[i] = (float) Math.clamp(tempArr[i] + incrementalDeltaT, -250.0, 600.0);
        }
    }

    /** @return current atmospheric $\text{CO}_2$ concentration in ppm */
    public double getCurrentCo2Ppm() { return currentCo2Ppm; }
    /** @return current atmospheric $\text{CH}_4$ concentration in ppb */
    public double getCurrentCh4Ppb() { return currentCh4Ppb; }
    /** @return cumulative sea level delta in meters */
    public double getSeaLevelDeltaMeters() { return seaLevelDeltaMeters; }
}
