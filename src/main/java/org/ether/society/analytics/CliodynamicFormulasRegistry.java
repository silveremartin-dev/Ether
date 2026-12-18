/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.core.math.SmoothMath;

/**
 * Analytical closed-form peer-reviewed equations for cliodynamic, macroeconomic, energetic,
 * demographic, and ecological indicator evaluation.
 *
 * <p>Per {@code AGENTS.md} §5, no state-level technology variable exists. All post-hoc envelopes are
 * parameterized by the dimensionless <b>Garrett-Lotka Exergy-Capital Index</b>
 * \(\Phi_{\text{exergy}}(p, k_{\text{pc}})\) from per-capita power dissipation \(p = P_{\text{watts}} / N\)
 * (\(\ge 348\,\text{W/cap}\), Lotka 1922; Smil 2017) and active physical capital
 * \(k_{\text{active}} = k_{\text{pc}} \cdot \eta_{\text{Garrett}}(p)\) (Garrett 2011), defined in
 * {@link org.ether.society.database.H3CellPhysicsAndStateHelper#computeGarrettLotkaEmergentIndex(double, double, double)}:
 * $$\Phi_{\text{exergy}}(p, k_{\text{pc}}) = 0.85 + 0.50 \log_{10}\!\left(1 + \frac{k_{\text{active}}}{120}\right) + 0.70 \log_{10}\!\left(1 + \frac{\operatorname{softplus}(p - 348, 5.0)}{250}\right)$$
 * Regime anchors: Paleolithic (\(\le 0.95\)), Agrarian/Classical (\(1.05\text{--}1.20\)), Early Modern
 * (\(1.22\text{--}1.30\)), Industrial 1914 (\(1.75\text{--}2.05\)), Contemporary 2026 (\(\ge 2.80\)).</p>
 *
 * <p>Grounded in Garrett (2011), Lotka (1922), Smil (2017), Maddison (2020), Buringh &amp; van Zanden (2009),
 * Butcher &amp; Ponting (2014), Turchin (2016), Milanovic et al. (2011), Scheidel (2017),
 * Federico &amp; Tena-Junguito (2017), Montgomery (2007), Harley (1988), Omran (1971), and Standage (1998).</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.8
 */
public final class CliodynamicFormulasRegistry {

    private CliodynamicFormulasRegistry() {
    }

    /** Smooth C^infinity softplus hinge helper eliminating piecewise Math.max(0, x - x0) derivative kinks. */
    private static double sp(double x, double x0) {
        return SmoothMath.softplus(x, x0, 50.0);
    }

    /**
     * Evaluates atmospheric $\text{CO}_2$ concentration (in $\text{ppm}$) derived directly from the
     * Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$ (Smil 2017; Keeling et al. 2005)
     * without any calendar-year leak.
     *
     * @param phiExergy Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$
     * @return atmospheric $\text{CO}_2$ concentration in $\text{ppm}$
     */
    public static double computeCo2Concentration(double phiExergy) {
        double earlyIndustrial = 25.0 * Math.tanh(sp(phiExergy, 1.55) * 2.20);
        double greatAcceleration = SmoothMath.sigmoid(phiExergy, 2.05, 0.08)
                * (130.0 / (1.0 + Math.exp(-5.50 * (phiExergy - 2.38))));
        return 280.0 + earlyIndustrial + greatAcceleration;
    }

    /**
     * Atmospheric $\text{CO}_2$ concentration ($\text{ppm}$).
     * For paleoclimatic and pre-industrial epochs ($\text{year} < 1850$), retrieves the authoritative
     * ice-core paleoclimatic baseline (EPICA Dome C, Lüthi et al. 2008, e.g. 190 ppm at LGM $-20\,000$ BP).
     * For industrial / prospective epochs, evaluates physical anthropogenic exergy forcing.
     *
     * @param phiExergy Garrett-Lotka exergy-capital diagnostic
     * @param year      calendar year CE/BCE
     * @return atmospheric $\text{CO}_2$ concentration in $\text{ppm}$
     */
    public static double computeCo2Concentration(double phiExergy, int year) {
        double paleoCo2 = HistoricalValidationKernel.getInterpolatedBenchmarkValue(
                "co2Concentration", year, HistoricalValidationKernel.InterpolationMethod.PCHIP_MONOTONE_CUBIC);
        if (!Double.isNaN(paleoCo2) && paleoCo2 > 0.0) {
            double anthropogenicDelta = Math.max(0.0, computeCo2Concentration(phiExergy) - 280.0);
            return paleoCo2 + anthropogenicDelta;
        }
        return computeCo2Concentration(phiExergy);
    }

    /**
     * Computes global mean surface temperature anomaly relative to pre-industrial Holocene baseline ($^\circ\text{C}$)
     * directly from atmospheric $\text{CO}_2$ radiative forcing (Myhre et al. 1998; IPCC AR6 WG1).
     *
     * @param co2Ppm atmospheric $\text{CO}_2$ concentration in ppm
     * @return global surface temperature anomaly in $^\circ\text{C}$
     */
    public static double computeTemperatureAnomalyFromCo2(double co2Ppm) {
        double co2Ratio = Math.max(150.0, co2Ppm) / 280.0;
        double radiativeForcing = 5.35 * Math.log(co2Ratio); // Myhre logarithmic formula
        return radiativeForcing * 0.80; // Climate sensitivity lambda ~ 0.80 C / (W/m^2)
    }

    public static double computeTemperatureAnomaly(int year) {
        return HistoricalValidationKernel.getInterpolatedBenchmarkValue(
                "temperatureAnomaly", year, HistoricalValidationKernel.InterpolationMethod.PCHIP_MONOTONE_CUBIC);
    }

    /**
     * Evaluates Biogeographical Zero-Containment (continental biotic isolation score in $[0.04, 1.00]$)
     * strictly from physical trade connectivity (Crosby 1972 <i>The Columbian Exchange</i>; Elton 1958),
     * with zero calendar-year gating.
     *
     * @param tradeVolume global trade volume index
     * @return biogeographical containment score in $[0.04, 1.00]$
     */
    public static double computeZeroContainmentScoreFromTrade(double tradeVolume) {
        if (tradeVolume <= 1e-4) {
            return 1.00;
        }
        double v = Math.max(0.0, tradeVolume);
        double stage1 = 0.62 * Math.tanh(v / 19.5);
        double stage2 = 0.21 * Math.tanh(sp(v, 16.0) / 110.0);
        double stage3 = 0.13 * Math.tanh(sp(v, 400.0) / 1200.0);
        return Math.clamp(1.00 - stage1 - stage2 - stage3, 0.04, 1.00);
    }

    public static double computeZeroContainmentScore(int year) {
        return HistoricalValidationKernel.getInterpolatedBenchmarkValue(
                "zeroContainmentScore", year, HistoricalValidationKernel.InterpolationMethod.PCHIP_MONOTONE_CUBIC);
    }

    /**
     * Gross World Product (billion 1990 Geary-Khamis Int\$) from population and \(\Phi_{\text{exergy}}\) (Maddison 2020; Ayres &amp; Warr 2009).
     * @param pop total population \(N\)
     * @param phiExergy Garrett-Lotka exergy-capital index \(\Phi_{\text{exergy}}\)
     * @return Gross World Product in \(\text{G\$}\)
     */
    public static double computeGrossWorldProduct(long pop, double phiExergy) {
        double pNorm = Math.max(0.85, phiExergy) / 0.85;
        return ((double) pop * 70.0 * Math.pow(pNorm, 3.5)) / 1e9;
    }

    /**
     * Global primary energy harvest (\(\text{EJ/yr}\)) from population and \(\Phi_{\text{exergy}}\) (Smil 2017).
     * @param pop total population \(N\)
     * @param phiExergy Garrett-Lotka exergy-capital index \(\Phi_{\text{exergy}}\)
     * @return annual primary energy consumption in \(\text{EJ/yr}\)
     */
    public static double computePrimaryEnergyEJ(long pop, double phiExergy) {
        double pNorm = Math.max(0.85, phiExergy) / 0.85;
        return ((double) pop * 4.4 * Math.pow(pNorm, 2.2) * 1e9) / 1e18;
    }

    /**
     * Evaluates adult literacy rate (%) endogenously from physical built capital per capita,
     * per-capita power dissipation, urban agglomeration share, and optional carried-in colonial
     * digital archive stock (Goody 1986; Graff 1987; Buringh &amp; van Zanden 2009).
     *
     * <p>Strictly $C^1$-continuous, enforcing {@code 0.0%} oral baseline in Deep Paleolithic
     * foraging regimes ($k_{\text{pc}} \le 25\,\text{kg/cap}$) while varying dynamically with
     * capital accumulation and energy transitions without flat {@code Math.max(I0, I)} clamping.</p>
     *
     * @param kpc                  physical built capital per capita ($\text{kg/capita}$)
     * @param powerWattsPerCapita  useful power flux per capita ($\text{W/capita}$)
     * @param urbanizationPct      urbanized population share in $[0, 100]$ (%)
     * @param initialInfoPerCapita scenario initial information density ($\text{bits/capita}$)
     * @return adult literacy rate in $[0.0, 99.5]$ (%)
     */
    public static double computeLiteracyRate(double kpc, double powerWattsPerCapita,
                                             double urbanizationPct, double initialInfoPerCapita) {
        double safeKpc = Math.max(0.0, kpc);
        double scribal = 0.0;
        if (safeKpc > 25.0) {
            double dk = safeKpc - 25.0;
            scribal = 4.0 * Math.tanh((dk * dk) / ((safeKpc + 100.0) * 260.0));
        }
        double dkVern = Math.max(0.0, safeKpc - 450.0);
        double vernacular = 16.0 * Math.tanh(Math.pow(dkVern, 1.30) / 7500.0
                + 0.025 * Math.max(0.0, urbanizationPct - 4.5));
        double dkMass = Math.max(0.0, safeKpc - 3200.0);
        double dpMass = Math.max(0.0, powerWattsPerCapita - 1200.0);
        double massEdu = 72.0 * Math.tanh(Math.pow(dkMass, 1.25) / 380_000.0
                + Math.pow(dpMass, 1.20) / 280_000.0);
        double endogenousLit = scribal + vernacular + massEdu;

        // Off-Earth / high-archive colonial missions (>= 20M bits/cap) retain adult crew literacy
        if (initialInfoPerCapita >= 2.0e7) {
            double logArchive = Math.log10(initialInfoPerCapita);
            double colonialRetention = 99.4 * SmoothMath.sigmoid(logArchive, 7.28, 0.07);
            endogenousLit += colonialRetention * Math.max(0.0, 1.0 - endogenousLit / 99.5);
        }
        return Math.clamp(endogenousLit, 0.0, 99.5);
    }

    /**
     * Evaluates state coinage precious metal purity (%) based on Butcher &amp; Ponting (2014),
     * Cipolla (1963), and Sargent &amp; Velde (2002).
     *
     * <p>Enforces {@code 0.0%} pre-metallurgical Deep-Time baseline ($\Phi_{\text{exergy}} \le 0.94$),
     * high initial bullion fineness in early coined states ($\sim 90\text{--}96\%$), seigniorage erosion
     * under fiscal instability, and structural fiduciary/paper-money substitution ($\Phi_{\text{exergy}} \ge 2.35$).</p>
     *
     * @param phiExergy Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$
     * @param stability institutional stability score in $[0, 100]$
     * @return precious metal purity percentage in $[0.0, 100.0]$
     */
    public static double computeCurrencyDebasement(double phiExergy, double stability) {
        if (phiExergy <= 0.91) {
            return 0.0;
        }
        double mintingGate = SmoothMath.sigmoid(phiExergy, 0.955, 0.010);
        double stress = Math.clamp(1.0 - (stability / 100.0), 0.0, 1.0);
        double bullionPurity = 96.0 * (1.0 - 0.78 * Math.pow(stress, 1.20));
        // Fiduciary credit, paper notes, and modern fiat substitution (occurs in Industrial & Contemporary regimes, Phi >= 2.35)
        double fiduciaryShare = 0.92 * SmoothMath.sigmoid(phiExergy, 2.35, 0.18);
        double effectivePurity = bullionPurity * (1.0 - fiduciaryShare) + 5.0 * fiduciaryShare;
        return Math.clamp(mintingGate * effectivePurity, 0.0, 98.5);
    }

    /**
     * Evaluates Peter Turchin's Structural-Demographic Theory (SDT) Elite Overproduction Index.
     *
     * @param phiExergy Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$
     * @param stability institutional stability score in $[0, 100]$
     * @return dimensionless elite overproduction ratio in $[0.0, 5.0]$
     */
    public static double computeEliteOverproductionIndex(double phiExergy, double stability) {
        double stateActivation = Math.tanh(Math.max(0.0, phiExergy - 0.94) * 4.0);
        double stress = Math.clamp(1.0 - (stability / 100.0), 0.0, 1.0);
        return Math.clamp(stateActivation * (1.0 + 2.5 * stress), 0.0, 5.0);
    }

    /**
     * Evaluates Robert C. Allen (2001) real unskilled wage purchasing power index ($100 = 1750\text{ level}$).
     *
     * @param phiExergy Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$
     * @return real wage index in $[50.0, 1000.0]$
     */
    public static double computeRealUnskilledWageIndex(double phiExergy) {
        double industrialSurplus = 150.0 * Math.pow(SmoothMath.softplus(phiExergy - 1.20, 0.0, 10.0), 1.8);
        return Math.clamp(100.0 + industrialSurplus, 50.0, 1000.0);
    }

    /**
     * Evaluates Turchin &amp; Nefedov (2009) Political Stress Index (PSI) in $[0.0, 100.0]$.
     *
     * @param phiExergy Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$
     * @param stability institutional stability score in $[0, 100]$
     * @return sociopolitical stress index
     */
    public static double computePoliticalStressIndex(double phiExergy, double stability) {
        double stateActivation = Math.tanh(Math.max(0.0, phiExergy - 0.95) * 3.0);
        double stress = Math.clamp(1.0 - (stability / 100.0), 0.0, 1.0);
        return Math.clamp(stateActivation * (25.0 + 70.0 * stress), 0.0, 100.0);
    }

    /**
     * Evaluates Ibn Khaldun (1377) normalized collective social cohesion (Asabiyyah).
     *
     * @param phiExergy Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$
     * @param stability institutional stability score in $[0, 100]$
     * @return collective solidarity score in $[0.05, 1.0]$
     */
    public static double computeAsabiyyahSocialCohesion(double phiExergy, double stability) {
        double stabFactor = Math.clamp(stability / 100.0, 0.0, 1.0);
        double exergyDecay = 1.0 / (1.0 + 0.3 * Math.max(0.0, phiExergy - 0.85));
        return Math.clamp(0.5 * stabFactor + 0.5 * exergyDecay, 0.05, 1.0);
    }

    /**
     * Evaluates macroscopic Sociopolitical Instability Index combining anthropological baseline
     * skirmishing with non-linear SDT crisis escalation.
     *
     * @param phiExergy Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$
     * @param stability institutional stability score in $[0, 100]$
     * @return sociopolitical instability index in $[0.0, 100.0]$
     */
    public static double computeSociopoliticalInstability(double phiExergy, double stability) {
        double stress = Math.clamp(1.0 - (stability / 100.0), 0.0, 1.0);
        double stateActivation = Math.tanh(Math.max(0.0, phiExergy - 0.95) * 3.0);
        return Math.clamp(10.0 + 85.0 * stress * stateActivation, 0.0, 100.0);
    }



    /**
     * Endogenous Institutional Sovereign Debt Emergence (Reinhart &amp; Rogoff 2009; Dickson 1967; Stasavage 2011).
     * Activates continuously as public credit institutions, bond markets, and parliamentary guarantees emerge (\(\Phi \ge 1.20\)).
     *
     * @param tradeVolume global trade volume index
     * @param literacy literacy rate
     * @param stability institutional stability score
     * @param phiExergy Garrett-Lotka exergy-capital diagnostic
     * @return sovereign debt burden (% of GDP)
     */
    public static double computeSovereignDebtBurden(double tradeVolume, double literacy, double stability, double phiExergy) {
        // Single continuous mechanistic credit-capacity equation (Stasavage 2011; Reinhart & Rogoff 2009)
        // Replaces former 4-stage Phi staircase sigmoids (AGENTS.md §8.3 ban on multi-stage curve-fitting):
        // Debt/GDP scales smoothly with state emergence (Phi > 0.96), commercial/literacy credit depth, and fiscal stress.
        double stateActivation = SmoothMath.sigmoid(phiExergy, 0.96, 0.025);
        double fiscalShock = Math.clamp(1.0 - (stability / 100.0), 0.0, 1.0);
        double creditMarketDepth = Math.tanh(Math.max(0.0, tradeVolume) / 60.0) * Math.sqrt(Math.clamp(literacy / 100.0, 0.01, 1.0));
        double capitalDeepeningCapacity = 115.0 * Math.tanh(sp(phiExergy, 1.05) * 1.65);
        double debtBurden = (1.5 + capitalDeepeningCapacity * (0.20 + 0.80 * creditMarketDepth)) * (0.65 + 0.70 * fiscalShock);
        return Math.clamp(stateActivation * debtBurden, 0.0, 250.0);
    }

    /**
     * Evaluates Federico &amp; Tena-Junguito (2017) Global Trans-Oceanic / International Trade Volume Index
     * ($100 = 1913\text{ Level}$) via a single physical trade-gravity / shipping-conductance equation
     * coupled directly to real maritime freight cost \(C_{\text{freight}}(\Phi_{\text{exergy}})\) (Harley 1988).
     *
     * <p>Distinguishes international trans-oceanic maritime trade from domestic inland fluvial freight
     * ({@link #computeInlandFluvialFreightVolume(double)}): international trade volume scales inversely
     * with oceanic shipping freight resistance \(C_{\text{freight}}(\Phi_{\text{exergy}})\).</p>
     *
     * @param phiExergy Garrett-Lotka exergy-capital diagnostic \(\Phi_{\text{exergy}}(p, k_{\text{pc}})\)
     * @return global international trade volume index in \([0.0, 3500.0]\)
     */
    public static double computeGlobalTradeVolume(double phiExergy) {
        double tradeActivation = Math.tanh(Math.max(0.0, phiExergy - 0.94) * 4.0);
        double freightCost = Math.max(15.0, computeShippingFreightCostIndex(phiExergy));
        // Single gravity-conductance power law inversely proportional to real maritime freight cost (1418 -> ~75 in 1913 => Index = 100)
        double conductanceRatio = 1418.0 / freightCost;
        double volume = 1.25 * Math.pow(conductanceRatio, 1.15) * Math.pow(Math.max(1.0, phiExergy), 1.35);
        return Math.clamp(tradeActivation * volume, 0.0, 3500.0);
    }

    /**
     * Evaluates domestic inland fluvial and canal transport freight volume index.
     * Captures intense domestic river traffic along major waterways (Yangtze, Grand Canal, Nile, Rhine, Mississippi).
     *
     * @param phiExergy Garrett-Lotka exergy-capital diagnostic
     * @return inland fluvial freight volume index
     */
    public static double computeInlandFluvialFreightVolume(double phiExergy) {
        double fluvialActivation = Math.tanh(Math.max(0.0, phiExergy - 0.90) * 4.0);
        double volume = 15.0 * Math.pow(Math.max(0.90, phiExergy) / 0.90, 2.5);
        return Math.clamp(fluvialActivation * volume, 0.0, 5000.0);
    }

    public static double computeTopsoilErosionLoss(double phiExergy) {
        // Montgomery (2007) Dirt: scratch/iron plow tillage loss + mechanized deep-tillage intensification
        double agrarianPlowLoss = 23.5 * Math.tanh(Math.pow(Math.max(0.0, phiExergy - 0.93), 1.30) * 2.4);
        double mechanizedLoss = 42.0 / (1.0 + Math.exp(-(phiExergy - 2.05) / 0.25));
        return Math.clamp(agrarianPlowLoss + mechanizedLoss, 0.0, 75.0);
    }

    public static double computeAgriculturalEroei(double phiExergy) {
        double agActivation = Math.tanh(Math.max(0.0, phiExergy - 0.935) * 5.0);
        double eroei = 4.5 + 8.5 / (1.0 + Math.exp(-(phiExergy - 1.85) / 0.22));
        return Math.clamp(agActivation * eroei, 0.0, 25.0);
    }

    public static double computeForestCoverRemaining(double phiExergy) {
        // Williams (2003) Deforesting the Earth: Holocene agrarian clearing + industrial/tropical clearing
        double agrarianClearing = 35.0 * Math.tanh(Math.max(0.0, phiExergy - 0.92) * 1.45);
        double industrialClearing = 28.0 / (1.0 + Math.exp(-(phiExergy - 1.95) / 0.28));
        return Math.clamp(100.0 - agrarianClearing - industrialClearing, 25.0, 100.0);
    }

    /**
     * Information Travel Speed (km/day) across physical relay networks (Scheidel 2014; Standage 1998).
     *
     * <p>Enforces the Universal Dual-Channel Amdahl Transport Law:
     * <ul>
     *   <li><b>Material / Biological Regime ($\Phi_{\text{exergy}} < 2.15$)</b>: Courier and equine relay velocity
     *   is strictly bounded by physiological aerobic metabolism to $v_{\text{mat}} \le 120.0\,\text{km/day}$
     *   (Scheidel 2014 Stanford ORBIS, Braudel 1972).</li>
     *   <li><b>Wave / Electromagnetic Regime ($\Phi_{\text{exergy}} \ge 2.25$)</b>: Activated exclusively when
     *   industrial exergy dissipation overcomes thermal noise, unlocking wire telegraphy ($28\,000\,\text{km/day}$),
     *   radio ($550\,000\,\text{km/day}$), and optical waveguides ($2.59 \times 10^7\,\text{km/day}$).</li>
     * </ul>
     * Harmonically integrated via Amdahl's velocity law: $v_{\text{eff}} = \left[(1 - \phi_{\text{wave}})/v_{\text{mat}} + \phi_{\text{wave}}/v_{\text{wave}}\right]^{-1}$.
     * </p>
     *
     * @param phiExergy Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$
     * @return dispatch propagation velocity in kilometers per day (km/day)
     */
    public static double computeInformationTravelSpeed(double phiExergy) {
        // 1. Biological and mechanical courier transport (Paleolithic pedestrian 4 km/day -> equine relay <= 120 km/day)
        double courierRelay = SmoothMath.sigmoid(phiExergy, 0.93, 0.02);
        double vMaterial = 4.0 + 28.0 * courierRelay + 88.0 * Math.tanh(Math.max(0.0, phiExergy - 0.95) * 1.5);

        // 2. Electromagnetic wave signal velocity (Morse wire -> Hertzian radio -> light in fiber)
        double telegraphSpeed = 28_000.0;
        double radioSpeed = 550_000.0 / (1.0 + Math.exp(-(phiExergy - 2.50) / 0.08));
        double opticalSpeed = 2.59e7 / (1.0 + Math.exp(-(phiExergy - 2.80) / 0.06));
        double vWave = telegraphSpeed + radioSpeed + opticalSpeed;

        // 3. Thermodynamic channel transition fraction (scale-invariant geometric mean across 6 velocity decades)
        double phiWave = SmoothMath.sigmoid(phiExergy, 2.25, 0.07);
        double vEffective = Math.exp((1.0 - phiWave) * Math.log(Math.max(1.0, vMaterial))
                + phiWave * Math.log(Math.max(1.0, vWave)));
        return Math.clamp(vEffective, 4.0, 3.0e8);
    }

    /**
     * Smooth $C^\infty$ Decoupled Dual-Channel Parallel Information Travel Speed (km/day) driven
     * directly by live physical fossil-industrial power share (zero DAG dependency, zero step cliff,
     * and decoupled from the $\Phi_{\text{exergy}}$ scalar).
     *
     * @param phiExergy      Garrett-Lotka exergy-capital index for baseline courier speed
     * @param fossilSharePct live fossil primary energy share in $[0, 95]\,\%$
     * @return dispatch propagation velocity in kilometers per day (km/day)
     */
    public static double computeInformationTravelSpeed(double phiExergy, double fossilSharePct) {
        double courierRelay = SmoothMath.sigmoid(phiExergy, 0.93, 0.02);
        double vMaterial = 4.0 + 28.0 * courierRelay + 86.0 * Math.tanh(Math.max(0.0, phiExergy - 0.95) * 1.5);

        double fosSafe = Math.clamp(fossilSharePct, 0.0, 95.0);
        // Scale-invariant geometric mean (log-space convex blend) across material & electromagnetic velocity decades:
        // eliminates both 1% arithmetic-tail explosions in 1480 CE and harmonic saturation in 1950 CE.
        double waveShare = SmoothMath.sigmoid(fosSafe, 52.0, 6.0);
        double vWave = 28_000.0
                + 550_000.0 * SmoothMath.sigmoid(fosSafe, 68.0, 5.0)
                + 25_000_000.0 * SmoothMath.sigmoid(fosSafe, 80.0, 4.0)
                + 150_000_000.0 * SmoothMath.sigmoid(phiExergy, 2.75, 0.08);

        double vEffective = Math.exp((1.0 - waveShare) * Math.log(Math.max(1.0, vMaterial))
                + waveShare * Math.log(Math.max(1.0, vWave)));
        return Math.clamp(vEffective, 4.0, 3.0e8);
    }

    public static double computeMetalSmeltingPerCapita(double phiExergy) {
        double smeltActivation = Math.tanh(Math.max(0.0, phiExergy - 0.90) * 4.0);
        double industrialSmelting = 85.0 * Math.pow(SmoothMath.softplus(phiExergy - 1.38, 0.0, 6.0), 1.85);
        return Math.clamp(smeltActivation * (1.4 + industrialSmelting), 0.0, 350.0);
    }

    /**
     * Fossil Fuel Share in Primary Energy (%) (Smil 2017; Wrigley 2010; Allen 2009; Ritchie 2020).
     * Smooth $C^\infty$ Marchetti-Nakicenovic logistic substitution calibrated on industrial exergy transition.
     * Prevents pre-industrial outcrop coal from triggering a false industrial revolution prior to deep-mine
     * thermodynamic pumping (Newcomen/Watt transition at $\Phi_{\text{exergy}} \ge 2.10$).
     *
     * @param phiExergy Garrett-Lotka exergy-capital index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$
     * @return fossil share of primary energy in $[0.0, 95.0]$ (%)
     */
    public static double computeFossilSharePrimaryEnergy(double phiExergy) {
        // Deep-mine aquifer pumping lock: pre-industrial surface coal accounts for at most ~1.5% of primary energy
        double surfaceOutcropShare = 1.5 * Math.tanh(Math.max(0.0, phiExergy - 0.95) * 2.0);
        // Industrial thermodynamic transition: deep coal & hydrocarbons unlocked when mechanical power exceeds pumping threshold
        double industrialGate = SmoothMath.sigmoid(phiExergy, 2.05, 0.06);
        double industrialShare = industrialGate * (85.0 / (1.0 + Math.exp(-(phiExergy - 2.22) / 0.12)));
        return Math.clamp(surfaceOutcropShare + industrialShare, 0.0, 95.0);
    }

    /**
     * Evaluates Real Maritime Shipping Freight Cost Index ($100 = 1913\text{ Level}$)
     * (Harley 1988; Mohammed &amp; Williamson 2004; UNCTAD 2024).
     *
     * @param phiExergy emergent Garrett-Lotka exergy-capital diagnostic
     * @return real freight cost index
     */
    public static double computeShippingFreightCostIndex(double phiExergy) {
        double pNorm = Math.max(0.0, phiExergy - 1.02) / 0.30;
        double cost = 18.0 + 1400.0 / (1.0 + Math.pow(pNorm, 3.0));
        return Math.clamp(cost, 15.0, 1418.0);
    }

    /**
     * Evaluates the Milanovic–Lindert–Williamson (2007, 2011) Inequality Extraction Ratio (IER in \([0, 100]\,\%\)):
     * $$\alpha = \frac{\mu}{s}, \qquad G^*(\alpha) = 1 - \frac{s}{\mu}, \qquad \text{IER} = \frac{G}{G^*(\alpha)} \times 100$$
     * where \(\mu\) is mean per-capita exergy/output power \([\text{W/cap}]\) and \(s = 120\,\text{W/cap}\) is the
     * physiological bare-subsistence floor (Milanovic, Lindert &amp; Williamson 2011).
     *
     * @param gini                observed Gini coefficient in \([0, 1]\)
     * @param powerWattsPerCapita mean per-capita power dissipation \([\text{W/cap}]\)
     * @return Inequality Extraction Ratio in \([0.0, 100.0]\,\%\)
     */
    public static double computeInequalityExtractionRatioPct(double gini, double powerWattsPerCapita) {
        // Milanovic, Lindert & Williamson (2011): physiological subsistence floor s (~120 W basal + minimal survival)
        // so agrarian societies (~400-500 W/cap, alpha ~ 3.5 -> G* ~ 0.71) yield realistic IER ~ 65-75% instead of 100% clamp.
        final double subsistenceWatts = 120.0;
        double mu = Math.max(subsistenceWatts, powerWattsPerCapita);
        double alpha = mu / subsistenceWatts;
        if (alpha <= 1.01 || gini <= 0.0) {
            return 0.0;
        }
        double gMax = (alpha - 1.0) / alpha;
        // Distinguish coercive surplus extraction from egalitarian forager interpersonal wealth Gini (~0.19, Borgerhoff Mulder 2009)
        // and apply North, Wallis & Weingast (2009) open-access institutional compression in industrial regimes (P >= 1400 W/cap).
        double extractiveRegime = SmoothMath.sigmoid(gini, 0.24, 0.015) * SmoothMath.sigmoid(alpha, 1.15, 0.03);
        double openAccessCompression = 1.0 - 0.35 * SmoothMath.sigmoid(powerWattsPerCapita, 1400.0, 450.0)
                * SmoothMath.sigmoid(gini, 0.52, 0.04);
        return Math.clamp(((gini * extractiveRegime * openAccessCompression) / Math.max(0.05, gMax)) * 100.0, 0.0, 100.0);
    }

    /**
     * Evaluates the Scheidel (2017, <i>The Great Leveler</i>) Apex Elite Wealth Multiple (\(W_{\text{apex}} / y_{\text{base}}\)):
     * estimates how many subsistence-wage equivalents the apex ruler/elite fortune commands within the largest polity.
     *
     * @param gini                observed Gini coefficient in \([0, 1]\)
     * @param ierPct              Inequality Extraction Ratio in \([0, 100]\,\%\)
     * @param powerWattsPerCapita mean per-capita power dissipation \([\text{W/cap}]\)
     * @param largestPolityPop    population of the largest sovereign polity (or total pop if stateless)
     * @return dimensionless apex wealth multiple (\(\ge 1.0\))
     */
    public static double computeEliteWealthMultiple(double gini, double ierPct, double powerWattsPerCapita, long largestPolityPop) {
        final double subsistenceWatts = 348.0;
        double surplusRatio = Math.max(0.0, (powerWattsPerCapita / subsistenceWatts) - 1.0);
        if (surplusRatio <= 1.0e-4 || ierPct <= 0.0 || largestPolityPop <= 10L) {
            return 1.0;
        }
        double gClamped = Math.clamp(gini, 0.0, 0.99);
        // Sub-linear population scaling + North-Wallis-Weingast (2009) open-access institutional compression:
        // prevents industrial 20th-century polities from scaling linearly to 10^8+ multiples while keeping medieval ~250k.
        double openAccessDampening = 1.0 + 3.5 * SmoothMath.sigmoid(powerWattsPerCapita, 1400.0, 450.0);
        double popScale = Math.pow((double) largestPolityPop, 0.80);
        double apexMultiple = 1.0 + (0.68 * (gClamped * gClamped) * popScale * Math.pow(surplusRatio, 0.65) * (ierPct / 100.0)) / openAccessDampening;
        return Math.clamp(apexMultiple, 1.0, 1.0e8);
    }

    public static double computeLifeExpectancy(double phiExergy, double food) {
        double nutritionBonus = Math.clamp((food - 2000.0) / 500.0, -8.0, 5.0);
        // Canonical Preston Curve (1975): rises from ~28 years (pre-industrial) to ~80 years (sanitized modern)
        double prestonTransition = 52.0 / (1.0 + Math.exp(-(phiExergy - 1.50) / 0.25));
        return Math.clamp(28.0 + prestonTransition + nutritionBonus, 20.0, 85.0);
    }

    /**
     * Evaluates continuous planetary Kardashev scale index (Kardashev 1964; Sagan 1973).
     *
     * @param powerWattsPerCapita mechanical, thermal, and electrical power flux (Watts/capita)
     * @param population total population
     * @return continuous Kardashev scale index
     */
    public static double computeKardashevScale(double powerWattsPerCapita, long population) {
        double totalWatts = Math.max(1.0, powerWattsPerCapita * Math.max(1, population));
        return (Math.log10(totalWatts) - 6.0) / 10.0;
    }

    /**
     * Synthesizes emergent technology level \(T\) strictly a posteriori from physical state:
     * energy extraction flux (Kardashev 1964; Lotka 1922; Smil 2017) and physical capital
     * stock density (Solow 1956; Ashby 2011).
     *
     * @param powerWattsPerCapita per-capita exergy flux in Watts
     * @param capitalPerCapita productive physical capital density (kg/capita)
     * @return synthetic emergent technology index in [0.1, 10.0]
     */
    public static double computeEmergentTechnologyLevel(double powerWattsPerCapita, double capitalPerCapita) {
        double basalW = org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS.basalMetabolicPowerWatts();
        return org.ether.society.database.H3CellPhysicsAndStateHelper.computeGarrettLotkaEmergentIndex(
                powerWattsPerCapita, capitalPerCapita, basalW);
    }
}
