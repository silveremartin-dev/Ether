/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.SpatialSurfaceHelper;

/**
 * Post-1971 Fiat &amp; Electronic Money Financial Instability Engine (Hyman Minsky 1986;
 * Steve Keen 1995; Bernanke &amp; Gertler 1989; Taylor 1993).
 *
 * <p>Succeeds the metallic/gold-standard {@link BagehotFractionalReserveEngine} (1873–1971)
 * after the end of Bretton Woods convertibility. Under fiat and electronic banking:</p>
 * <ul>
 *   <li><b>Zero Specie/Metal Debit:</b> Central-bank liquidity creation does not consume physical
 *       {@code metalResource}; its binding constraint is institutional credibility and real
 *       exergy-to-capital solvency rather than bullion reserves.</li>
 *   <li><b>Endogenous Financial Fragility (Minsky Moment):</b> When real exergy flux per capita
 *       lags the maintenance requirements of built capital and inequality depresses mass demand,
 *       financial fragility \(F_{\text{Minsky}} \in [0, 1]\) rises smoothly.</li>
 *   <li><b>Fiat Lender of Last Resort vs. Real Erosion:</b> High institutional complexity
 *       (\(\eta_{\text{CB}} = C_{\text{inst}} / (C_{\text{inst}} + 2)\)) arrests Fisher debt-deflation
 *       capital liquidation via fiat liquidity injection, trading immediate collapse for gradual
 *       institutional-trust erosion (real inflation drag) and Cantillon inequality drift.</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class MinskyFiatCreditEngine extends AbstractSimulationEngine {

    /** Maintenance exergy intensity of physical capital (0.04 yr^-1 * 0.015 GJ/kg). */
    private static final double CAPITAL_MAINTENANCE_EXERGY_GJ_PER_KG_YR = 0.0006;

    public MinskyFiatCreditEngine() {
        super("MinskyFiatCreditEngine", "MinskyFiatCreditEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public String getName() {
        return "MinskyFiatCreditEngine";
    }

    @Override
    public String getDescription() {
        return "Models post-1971 fiat and electronic credit expansion, Minsky financial fragility, and central-bank fiat stabilization (zero metal debit).";
    }

    @Override
    public String getEquationsTooltip() {
        return """
               [Post-1971 Fiat Credit & Minsky Financial Instability (Minsky 1986; Keen 1995; Taylor 1993)]
               • Fiat Activation:     φ_fiat = [Trade / (Trade + 15)] · σ(ln(1 + k_pc); 4.5, 0.8)
               • Real Exergy Margin:  S_real = p_exergy / (p_exergy + 3 · e_maint + 1)
               • Minsky Fragility:    F_Minsky = clamp((1 - S_real) · (1 + 1.5 · max(0, Gini - 0.35)), 0, 1)
               • Central Bank Cap:    η_CB = C_inst / (C_inst + 2.0)  [Zero bullion/metal debit]
               • Crisis Trade-Off:    Unbacked (1 - η_CB) -> capital liquidation; Backed η_CB -> real trust/Gini drift
               Ref: H. P. Minsky (1986), "Stabilizing an Unstable Economy"; S. Keen (1995), J. Post Keynesian Econ.
               """;
    }

    @Override
    public String getCategory() {
        return "Tier 2: Institutional Macroeconomics";
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || buffer.getHumanPopulation() == null || dtYears <= 0.0) return;
        double pop = buffer.getHumanPopulation()[i];
        double areaScale = Math.max(1e-5, SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        if (pop <= 0.0 || (pop / areaScale) <= 20.0) return;

        double cap = buffer.getResourceCapital() != null ? buffer.getResourceCapital()[i] : 0.0;
        if (cap <= 0.0) return;

        double trade = buffer.getCommercialFluxVolume() != null ? Math.max(0.0, buffer.getCommercialFluxVolume()[i]) : 0.0;
        double kPc = cap / pop;
        double fiatActivation = (trade / (trade + 15.0)) * ((kPc * kPc) / (kPc * kPc + 8_100.0));
        if (fiatActivation <= 0.02) return;

        // Real exergy flux per capita [GJ/cap/yr] vs capital maintenance requirement
        double eFire = buffer.getEnergyFire() != null ? Math.max(0.0, buffer.getEnergyFire()[i]) : 0.0;
        double eSolar = buffer.getEnergySolar() != null ? Math.max(0.0, buffer.getEnergySolar()[i]) : 0.0;
        double eWind = buffer.getEnergyWind() != null ? Math.max(0.0, buffer.getEnergyWind()[i]) : 0.0;
        double eFood = buffer.getFoodResource() != null ? Math.max(0.0, buffer.getFoodResource()[i]) : 0.0;
        double pExergy = (eFire + eSolar + eWind + eFood) / pop;
        double eMaint = kPc * CAPITAL_MAINTENANCE_EXERGY_GJ_PER_KG_YR;

        double realSolvency = pExergy / (pExergy + 3.0 * eMaint + 1.0);
        double gini = buffer.getGiniIndex() != null ? Math.clamp(buffer.getGiniIndex()[i], 0.0, 0.95) : 0.35;
        double minskyFragility = Math.clamp((1.0 - realSolvency) * (1.0 + 1.5 * Math.max(0.0, gini - 0.35)), 0.0, 1.0);

        // Smooth C^inf Hill kinetics transition between hedge/speculative expansion and Minsky liquidity stress
        double f4 = minskyFragility * minskyFragility * minskyFragility * minskyFragility;
        double crisisWeight = f4 / (f4 + 0.04100625);
        double expansionWeight = 1.0 - crisisWeight;

        // 1. Electronic credit expansion in low-fragility regime (bounded downstream by Carnot/Krausmann)
        if (expansionWeight > 1e-4) {
            double creditExpansion = Math.min(0.35, 0.025 * fiatActivation * expansionWeight * dtYears);
            acc.dResourceCapital += (float) (cap * creditExpansion);
        }

        // 2. Minsky moment: fiat central-bank stabilization vs Fisher debt deflation (zero metal debit)
        if (crisisWeight > 1e-4) {
            double cInst = buffer.getInstitutionalComplexity() != null ? Math.max(0.0, buffer.getInstitutionalComplexity()[i]) : 0.0;
            double cbCapacity = cInst / (cInst + 2.0);
            double unbackedShare = 1.0 - cbCapacity;

            // Unarrested debt-deflation liquidation of active capital
            double bustLossFrac = 1.0 - Math.exp(-0.08 * fiatActivation * crisisWeight * unbackedShare * dtYears);
            acc.dResourceCapital -= (float) (cap * bustLossFrac);

            // Fiat liquidity injection cost: institutional credibility / real purchasing-power drag + Cantillon Gini drift
            if (cbCapacity > 1e-4) {
                double trustErosionFrac = 1.0 - Math.exp(-0.045 * fiatActivation * crisisWeight * cbCapacity * dtYears);
                acc.dInstitutionalComplexity -= (float) (cInst * trustErosionFrac);
                double cantillonDrift = (0.85 - gini) * (1.0 - Math.exp(-0.015 * fiatActivation * crisisWeight * cbCapacity * dtYears));
                if (cantillonDrift > 0.0) {
                    acc.dGiniIndex += (float) cantillonDrift;
                }
            }
        }
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
