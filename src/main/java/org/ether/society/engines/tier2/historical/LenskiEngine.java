/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.historical;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;

/**
 * Gerhard Lenski &amp; Branko Milanovic Inequality Possibility Frontier (IPF)
 * coupled with Thomas Piketty (2014) $r &gt; g$ dynamic capital extraction and
 * Walter Scheidel (2017) leveling shocks.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
public class LenskiEngine extends AbstractSimulationEngine {
    private static final double MIN_MAINTENANCE_CAPITAL_KG_PER_CAP = 15.0;

    /** Constructs the LenskiEngine Tier 2 cliodynamic engine. */
    public LenskiEngine() {
        super("LenskiEngine", "LenskiEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(
            WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) return;
        float[] popArr = buffer.getHumanPopulation();
        float p = popArr != null ? popArr[i] : 0.0f;
        if (p <= 0.001f) return;

        float[] capArr = buffer.getResourceCapital();
        float[] giniArr = buffer.getGiniIndex();
        float[] compArr = buffer.getInstitutionalComplexity();

        float capital = capArr != null ? capArr[i] : 10.0f;
        float kPerCap = capital / p;
        double complexity = compArr != null ? compArr[i] : 0.0;
        double targetGini = computeTargetGini(kPerCap, complexity);

        if (giniArr != null) {
            float currentGini = giniArr[i] > 0.0f ? giniArr[i] : 0.35f;
            float nextGini = (float) Math.clamp(currentGini + 0.04 * (targetGini - currentGini) * dtYears, 0.18, 0.80);
            acc.dGiniIndex += (nextGini - currentGini);
        }
        if (capArr != null) {
            double excessGini = SmoothMath.softplus(targetGini - 0.45, 20.0);
            double surplusShare = Math.max(0.0, kPerCap - MIN_MAINTENANCE_CAPITAL_KG_PER_CAP)
                    / Math.max(1.0, kPerCap);
            if (excessGini > 1e-4 && surplusShare > 1e-4) {
                double drag = Math.min(0.25, 0.025 * excessGini * surplusShare * dtYears);
                double nextCap = Math.max(p * MIN_MAINTENANCE_CAPITAL_KG_PER_CAP, capital * (1.0 - drag));
                acc.dResourceCapital += (float) (nextCap - capital);
            }
        }
    }

    @Override
    public void tick(WorldBuffer buf, double dtYears, double dtMonthly) {
        processLenskiPikettyInequality(buf, dtYears);
    }

    /**
     * Evaluates dynamic Piketty-Milanovic-Scheidel inequality dynamics over {@link WorldBuffer}.
     *
     * @param buffer contiguous world buffer
     * @param deltaYears time step fraction in years
     */
    public static void processLenskiPikettyInequality(WorldBuffer buffer, double deltaYears) {
        if (buffer == null || deltaYears <= 0.0) return;
        int n = buffer.getCapacity();
        float[] popArr = buffer.getHumanPopulation();
        float[] capArr = buffer.getResourceCapital();
        float[] giniArr = buffer.getGiniIndex();
        float[] compArr = buffer.getInstitutionalComplexity();

        for (int i = 0; i < n; i++) {
            float p = popArr[i];
            if (p <= 0.001f) continue;
            float capital = (capArr != null) ? capArr[i] : 10.0f;
            float kPerCap = capital / p;
            double complexity = (compArr != null) ? compArr[i] : 0.0;
            double targetGini = computeTargetGini(kPerCap, complexity);

            if (giniArr != null) {
                float currentGini = giniArr[i] > 0.0f ? giniArr[i] : 0.35f;
                giniArr[i] = (float) Math.clamp(currentGini + 0.04 * (targetGini - currentGini) * deltaYears, 0.18, 0.80);
            }
            if (capArr != null) {
                double excessGini = SmoothMath.softplus(targetGini - 0.45, 20.0);
                double surplusShare = Math.max(0.0, kPerCap - MIN_MAINTENANCE_CAPITAL_KG_PER_CAP)
                    / Math.max(1.0, kPerCap);
                if (excessGini > 1e-4 && surplusShare > 1e-4) {
                    double drag = Math.min(0.25, 0.025 * excessGini * surplusShare * deltaYears);
                    capArr[i] = (float) Math.max(p * MIN_MAINTENANCE_CAPITAL_KG_PER_CAP, capital * (1.0 - drag));
                }
            }
        }
    }

    private static double computeTargetGini(float kPerCap, double complexity) {
        double gMax = Math.clamp(
                1.0 - (MIN_MAINTENANCE_CAPITAL_KG_PER_CAP / Math.max(MIN_MAINTENANCE_CAPITAL_KG_PER_CAP + 1.0, (double) kPerCap)),
                0.0, 0.85);
        double rMinusG = 0.05 - 0.02 * Math.tanh(kPerCap / 1000.0);
        double muExtract = 0.20 + 0.70 * SmoothMath.sigmoid(rMinusG, 0.0, 0.02)
                * SmoothMath.sigmoid(complexity, 0.25, 0.10);
        return Math.clamp(Math.max(calculateLenskiGini(kPerCap), 0.20 + muExtract * gMax), 0.20, 0.75);
    }

    /**
     * Computes theoretical Lenski-Milanovic biophysical Gini coefficient directly from per-capita
     * physical capital stock \(k_{\text{pc}} = K/N\) (\(\text{kg/capita}\)).
     *
     * @param capitalPerCapitaKg per-capita physical capital stock \(k_{\text{pc}} = K/N\) in \(\text{kg/capita}\)
     * @return theoretical Gini index in \([0.18, 0.75]\)
     */
    public static double calculateLenskiGini(double capitalPerCapitaKg) {
        double kpc = SmoothMath.softplus(capitalPerCapitaKg, 0.0, 10.0);
        double gForager = 0.25;
        double logRatio = Math.log((kpc + 10.0) / (280.0 + 10.0));
        double agrarianSurge = 0.40 * Math.exp(-(logRatio * logRatio) / (2.0 * 1.25 * 1.25));
        double industrialShift = 0.13 * (kpc * kpc) / (kpc * kpc + 2500.0 * 2500.0);
        return Math.clamp(gForager + agrarianSurge + industrialShift, 0.18, 0.70);
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
