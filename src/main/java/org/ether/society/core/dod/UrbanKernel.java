package org.ether.society.core.dod;

import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.PhysicalConstants;

/**
 * Data-Oriented Urban Agglomeration, Capital Accumulation &amp; Institutional Entropy Kernel.
 * <p>
 * Models urban emergence, Solow-Swan / Ayres-K-mmel physical capital accumulation ($K$),
 * and Tainter's thermodynamic maintenance constraints ($C$) across all active cells using
 * strictly smooth ($C^\infty$) differential equations of conserved physical observables
 * ({@code AGENTS.md} §10.1, §10.2). Zero state-level {@code technologyLevel} reads or mutations.
 * </p>
 * <p>
 * Mathematically synchronized with {@code native/ether-core-native/src/urban.rs}.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class UrbanKernel {

    /**
     * Updates global infrastructure physical capital ($K$) and institutional complexity ($C$)
     * across all active cells using the canonical {@link org.ether.society.core.SimulationTimeStep}.
     *
     * @param world    contiguous world state buffer
     * @param timeStep canonical time step representation
     */
    public void tick(WorldBuffer world, org.ether.society.core.SimulationTimeStep timeStep) {
        tickWithDtYears(world, timeStep != null ? timeStep.dtYearsF() : (1.0f / 12.0f));
    }

    /**
     * Updates global infrastructure physical capital ($K$) and institutional complexity ($C$)
     * across all active cells under thermodynamic conservation and entropic depreciation laws.
     *
     * @param world contiguous world state buffer
     * @param dt    integration time step (years if &le; 20, days if &le; 1000, seconds if &gt; 1000)
     */
    public void tick(WorldBuffer world, float dt) {
        float dtInYears = (float) Math.max(0.0001, dt > 1000.0f
                ? (dt / PhysicalConstants.SECONDS_PER_JULIAN_YEAR)
                : (dt > 20.0f ? org.ether.society.model.PhysicalUnitsHelper.daysToYears(dt) : dt));
        tickWithDtYears(world, dtInYears);
    }

    private void tickWithDtYears(WorldBuffer world, float dtYears) {
        float[] capital = world.getResourceCapital();
        float[] pop = world.getHumanPopulation();
        float[] complexity = world.getInstitutionalComplexity();
        float[] agri = world.getBiomassAgriculture();
        float[] metalArr = world.getMetalResource();
        float[] woodArr = world.getWoodResource();
        float[] clayArr = world.getClayResource();

        float dtInYears = dtYears;
        double dtClamped = Math.min(1.0, Math.max(0.0001, dtInYears));
        float decayCapital = (float) Math.pow(0.95, dtInYears);
        float decayComplexity = (float) Math.pow(0.90, dtInYears);

        int capacity = world.getCapacity();
        int[] landIndices = world.getLandIndices();
        int count = landIndices != null ? landIndices.length : capacity;
        org.ether.society.model.OrganismBiophysicalProfile organism = world.getOrganismProfile();
        double bodyMassKg = Math.max(1.0e-9, organism.adultBodyMassKg());
        double basalPowerW = Math.max(1.0e-9, organism.basalMetabolicPowerWatts());

        for (int idx = 0; idx < count; idx++) {
            int i = landIndices != null ? landIndices[idx] : idx;
            if (i < 0 || i >= capacity) continue;

            float p = pop[i];
            if (p <= 0.001f) {
                if (capital[i] > 0.0f) capital[i] = Math.max(0.0f, capital[i] * decayCapital);
                if (complexity[i] > 0.0f) complexity[i] = Math.max(0.0f, complexity[i] * decayComplexity);
                continue;
            }
            double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i));
            double pDensityEq = p / areaScale;
            // Smooth C^infty settlement activation gate requiring both intensive areal density AND minimum group size (Dunbar/clan floor)
            double activeSettlement = SmoothMath.sigmoid(pDensityEq, 12.0, 0.5) * SmoothMath.sigmoid(p, 10.0, 0.35);

            if (activeSettlement < 1e-6) {
                if (capital[i] > 0.0f) capital[i] = Math.max(0.0f, capital[i] * decayCapital);
                if (complexity[i] > 0.0f) complexity[i] = Math.max(0.0f, complexity[i] * decayComplexity);
                continue;
            }

            float capitalPerCapita = capital[i] / p;
            // Dimensionless Buckingham-Pi ratios: Pi_K = K / (N * M_b) and Pi_P = P_tot / B_basal(M_b)
            double piK = organism.computeExtendedPhenotypeRatio(capital[i], p);

            // 1. Institutional Complexity C (Tainter 1988, West-Bettencourt urban scaling):
            // Scales smoothly with dimensionless extended-phenotype ratio Pi_K and areal population density
            double targetComplexity = Math.log1p(piK * 16.25 + Math.log1p(pDensityEq * 0.005));
            float newComp = (float) (activeSettlement * targetComplexity + (1.0 - activeSettlement) * complexity[i] * decayComplexity);

            // 2. Institutional Maintenance Overhead (Tainter Law of Diminishing Marginal Returns):
            double cappedComp = SmoothMath.softmin(5.0, newComp, 4.0);
            double baselineTurnover = 0.04;
            double cappedCompPos = Math.max(0.0, cappedComp);
            double complexityOverhead = 0.0008 * cappedCompPos * Math.sqrt(cappedCompPos);
            double effectiveDepreciationRate = SmoothMath.softmin(0.075, baselineTurnover + complexityOverhead, 40.0);

            // 3. Dimensionless Extended-Phenotype Steady-State Convergence (Solow 1956; Garrett 2011; Krausmann 2017; Turner 2000):
            // Single-responsibility base physical capital ODE expressed in dimensionless ratios (Pi_P, Pi_K)
            // so Homo sapiens (M_b=65 kg, B_0=97 W) and non-human ecosystem engineers (termites, beavers) obey identical laws.
            double powerPerCapitaW = world.computeCellPowerWattsPerCapita(i);
            double piP = powerPerCapitaW / basalPowerW;
            // Dimensionless softplus scaling invariant: softplus(x/a, a*k) = softplus(x, k)/a (a = B_basal = 97 W)
            double piK0 = 0.0769230769;
            double piKPower = piK0
                    + 8.9230769 * Math.tanh(SmoothMath.softplus(piP - 4.30, 19.4) / 1.20)
                    + 0.9538462 * Math.pow(SmoothMath.softplus(piP - 4.80, 9.7) / 1.40, 1.95);
            // 20th-century autocatalytic high-exergy capital deepening (Garrett 2011; sublinear tanh saturation prevents finite-time blow-up)
            double autocatalyticDeepening = 45.0 * Math.tanh(SmoothMath.softplus(piP - 7.5, 5.0) / 18.0);
            double piKStar = piKPower + autocatalyticDeepening;

            // Mobile foraging band constraint: low areal population density limits extended phenotype to portable tools/nests
            double bandConstraint = SmoothMath.sigmoid(pDensityEq, 50.0, 15.0);
            piKStar = piK0 * (1.0 - bandConstraint) + piKStar * bandConstraint;

            // Sedentary infrastructure (masonry/granaries/mounds/dams) requires cultivated/stored biomass or high exosomatic power
            float cellAgri = (agri != null && i < agri.length) ? agri[i] : 0.0f;
            double agriDensityEq = cellAgri / areaScale;
            double agriActivation = SmoothMath.sigmoid(agriDensityEq, 150.0, 25.0);
            double industrialActivation = SmoothMath.sigmoid(piP, 5.3608247, 0.257732);
            // Non-human ecosystem engineers (high kin relatedness r >= 0.30, e.g., termites/beavers) build stationary mounds/dams directly from wild biomass
            double ecosystemEngineerBoost = organism.meanKinRelatedness() >= 0.30 ? 0.65 * bandConstraint : 0.0;
            double sedentaryCapability = Math.max(Math.max(agriActivation, industrialActivation), ecosystemEngineerBoost);
            // Krausmann et al. (2017): sedentary agrarian masonry/granaries sustain Pi_K ~ 2.23 (~145 kg/cap for 65 kg humans)
            double agrarianMasonryPiK = 2.2307692 * Math.tanh(Math.max(0.0, cellAgri) / (p * (2.7692308 * bodyMassKg) + 1.0)) * bandConstraint;
            piKStar = piK0 + (piKStar - piK0 + agrarianMasonryPiK) * sedentaryCapability;

            double kStar = organism.extendedPhenotypeKgForRatio(piKStar);
            double dCapitalPerCapita = (baselineTurnover * kStar - effectiveDepreciationRate * capitalPerCapita) * dtInYears;
            double targetCapital = Math.max(0.0, (capitalPerCapita + dCapitalPerCapita) * p);
            double decayedCap = capital[i] * decayCapital;
            float nextCap = (float) (activeSettlement * targetCapital + (1.0 - activeSettlement) * decayedCap);

            // Lavoisier mass conservation on net positive capital formation (Krausmann et al. 2017 stoichiometry: 5% metal, 7% timber, 10% clay)
            // Net capital gain is strictly throttled by available local raw material stocks (remaining 78% continental stone/sand aggregates).
            double netAddedKg = nextCap - capital[i];
            if (netAddedKg > 0.0) {
                double reqTonnes = org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(netAddedKg);
                double woodAvail = (woodArr != null && i < woodArr.length) ? Math.max(0.0, woodArr[i]) : 0.0;
                double clayAvail = (clayArr != null && i < clayArr.length) ? Math.max(0.0, clayArr[i]) : 0.0;
                double metalAvail = (metalArr != null && i < metalArr.length) ? Math.max(0.0, metalArr[i]) : 0.0;
                double woodSat = (reqTonnes * 0.07 > 1e-9) ? Math.min(1.0, (woodAvail * 0.05 * dtClamped) / (reqTonnes * 0.07)) : 1.0;
                double claySat = (reqTonnes * 0.10 > 1e-9) ? Math.min(1.0, (clayAvail * 0.05 * dtClamped) / (reqTonnes * 0.10)) : 1.0;
                double metalSat = (reqTonnes * 0.05 > 1e-9) ? Math.min(1.0, (metalAvail * 0.05 * dtClamped) / (reqTonnes * 0.05)) : 1.0;
                double metalWeight = SmoothMath.sigmoid(piKStar, 2.5, 0.8);
                double materialScale = Math.min(woodSat, claySat) * (1.0 - metalWeight + metalWeight * metalSat);
                double realizedAddedKg = netAddedKg * Math.clamp(materialScale, 0.0, 1.0);
                double consumedTonnes = org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(realizedAddedKg);
                if (metalArr != null && i < metalArr.length && metalArr[i] > 0.0f) {
                    metalArr[i] = (float) Math.max(0.0, metalArr[i] - Math.min(metalArr[i] * 0.05 * dtClamped, consumedTonnes * 0.05));
                }
                if (woodArr != null && i < woodArr.length && woodArr[i] > 0.0f) {
                    woodArr[i] = (float) Math.max(0.0, woodArr[i] - Math.min(woodArr[i] * 0.05 * dtClamped, consumedTonnes * 0.07));
                }
                if (clayArr != null && i < clayArr.length && clayArr[i] > 0.0f) {
                    clayArr[i] = (float) Math.max(0.0, clayArr[i] - Math.min(clayArr[i] * 0.05 * dtClamped, consumedTonnes * 0.10));
                }
                nextCap = (float) (capital[i] + realizedAddedKg);
            }
            capital[i] = nextCap;

            // 4. Smooth Tainter Simplification (L-stable exponential contraction when complexity overextends)
            double maintenanceDrag = SmoothMath.sigmoid(newComp, 4.0, 0.8);
            complexity[i] = (float) (newComp * Math.exp(-0.05 * maintenanceDrag * dtInYears));
        }
    }
}
