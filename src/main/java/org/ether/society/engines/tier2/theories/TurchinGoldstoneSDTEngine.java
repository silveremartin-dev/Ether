/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.engine.SimulationEngineModule;
import org.ether.society.database.H3Cell;

import org.ether.society.model.Scenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Structural-Demographic Theory (SDT) &amp; Political Stress Index Engine (Jack Goldstone &amp; Peter Turchin).
 *
 * <p>Models the secular cycles of socio-political instability, elite overproduction, and state breakdown:</p>
 * <pre>
 *   PSI = MMP · EMP · SF
 * </pre>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class TurchinGoldstoneSDTEngine extends AbstractSimulationEngine {
    public TurchinGoldstoneSDTEngine() {
        super("TurchinGoldstoneSDTEngine", "TurchinGoldstoneSDTEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public String id() {
        return "TurchinGoldstoneSDTEngine";
    }

    @Override
    public String name() {
        return getName();
    }

    @Override
    public EngineTier tier() {
        return EngineTier.TIER_2_CLIODYNAMIC;
    }

    @Override
    public boolean isEnabled(Scenario scenario) {
        return scenario != null && scenario.getTypeBEngineStates() != null
                && Boolean.TRUE.equals(scenario.getTypeBEngineStates().get(id()));
    }

    @Override
    public void tick(WorldBuffer buffer, double dtYears, double dtMonthly) {
        processBuffer(buffer, dtYears);
    }

    @Override
    public void reset() {
        // Stateless physical operator
    }

    @Override
    public String getName() {
        return "Turchin-Goldstone Structural-Demographic Theory (SDT)";
    }

    @Override
    public String getDescription() {
        return "Models secular political instability cycles, elite overproduction, mass immiseration, and state fiscal breakdown.";
    }

    @Override
    public String getEquationsTooltip() {
        return """
               [Goldstone-Turchin Political Stress Index (SDT / PSI)]
               • Political Stress Index:  PSI = MMP · EMP · SF
               • Mass Immiseration (MMP): MMP = (w_ref / RealWage) · UrbanFraction
               • Elite Overproduction:    EMP = (N_elites / Office_capacity) · Gini_index
               • State Fiscal Distress:   SF  = SovereignDebt / AnnualTaxRevenue
               • Secular Breakdown Trap:  If PSI > 10.0 -> State Fragmentation & Civil Conflict
               Units: PSI [dimensionless index [0, +inf]], MMP, EMP, SF [dimensionless multipliers]
               Ref: P. Turchin (2016) "Ages of Discord", J. A. Goldstone (1991) "Revolution and Rebellion"
               """;
    }

    @Override
    public String getCategory() {
        return "Tier 2: Structural Cliodynamics";
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(
            WorldBuffer buffer,
            int i,
            double dtYears,
            double dtMonthly,
            org.ether.society.core.engine.DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0 || i < 0 || i >= buffer.getCapacity()) return;
        float p = buffer.getHumanPopulation()[i];
        if (p < 5.0f) return;
        float capital = (buffer.getResourceCapital() != null) ? buffer.getResourceCapital()[i] : 10.0f;
        float gini = (buffer.getGiniIndex() != null) ? buffer.getGiniIndex()[i] : 0.35f;
        double psi = computeCellPsi(buffer, i, p, capital, gini);

        double psiSq = psi * psi;
        double psiStress = psiSq / (25.0 + psiSq);
        double unrestFrac = 1.0 - Math.exp(-0.08 * psiStress * dtYears);
        double unrestDamage = Math.min(Math.max(0.0, capital - 5.0), capital * unrestFrac);
        acc.dResourceCapital -= (float) unrestDamage;
        // Goldstone (1991) / Turchin (2016): smooth C^infty elite-leveling purge above baseline egalitarian floor 0.25
        double excessGini = org.ether.society.core.math.SmoothMath.softplus(gini - 0.25, 25.0);
        if (excessGini > 1e-4) {
            double psi3 = psiSq * psi;
            double purgeIntensity = psi3 / (200.0 + psi3);
            acc.dGiniIndex -= (float) Math.min(Math.max(0.0, gini - 0.25), excessGini * (1.0 - Math.exp(-0.04 * purgeIntensity * dtYears)));
        }
        if (buffer.getInstitutionalComplexity() != null) {
            float comp = buffer.getInstitutionalComplexity()[i];
            acc.dInstitutionalComplexity -= (float) (comp * (1.0 - Math.exp(-0.05 * psiStress * dtYears)));
        }
    }

    private static double computeCellPsi(WorldBuffer buffer, int i, float p, float capital, float gini) {
        double availFoodGJ = org.ether.society.core.dod.WorldBufferComponentAdapter.computeAvailableEdibleCaloricGJ(buffer, i);
        double density = buffer.getPopulationDensityPerKm2(i);
        double foodPerCap = availFoodGJ / Math.max(1.0, p);
        double mmp = Math.max(0.2, (1.9 / Math.max(0.2, foodPerCap)) * Math.tanh(density / 150.0));
        double empRatio = Math.max(0.0, gini - 0.25) / 0.20;
        double emp = Math.max(0.2, empRatio * empRatio);
        double kPerCap = capital / Math.max(1.0, p);
        double sf = Math.max(0.2, 0.4 * (1.9 / Math.max(0.2, foodPerCap)) * Math.tanh(kPerCap / 800.0));
        return mmp * emp * sf;
    }

    @Override
    public void processBuffer(WorldBuffer buffer, double deltaYears) {
        processSDTDynamics(buffer, deltaYears);
    }

    /**
     * Executes Turchin-Goldstone Structural-Demographic Theory directly over WorldBuffer.
     *
     * @param buffer contiguous world buffer
     * @param deltaYears time step fraction in years
     */
    public static void processSDTDynamics(WorldBuffer buffer, double deltaYears) {
        if (buffer == null || deltaYears <= 0.0) return;
        int n = buffer.getCapacity();
        float[] popArr = buffer.getHumanPopulation();
        float[] capArr = buffer.getResourceCapital();
        float[] giniArr = buffer.getGiniIndex();
        float[] compArr = buffer.getInstitutionalComplexity();

        for (int i = 0; i < n; i++) {
            float p = popArr[i];
            if (p < 5.0f) continue;
            float capital = (capArr != null) ? capArr[i] : 10.0f;
            float gini = (giniArr != null) ? giniArr[i] : 0.35f;
            double psi = computeCellPsi(buffer, i, p, capital, gini);

            double psiSq = psi * psi;
            double psiStress = psiSq / (25.0 + psiSq);
            double unrestDamage = capital * (1.0 - Math.exp(-0.08 * psiStress * deltaYears));
            if (capArr != null) {
                double newCap = Math.max(5.0, capital - unrestDamage);
                buffer.adjustCapitalMass(i, newCap - capital);
            }
            if (giniArr != null) {
                double psi3 = psiSq * psi;
                double purgeIntensity = psi3 / (200.0 + psi3);
                giniArr[i] = (float) Math.max(0.25, gini - ((gini - 0.25) * (1.0 - Math.exp(-0.04 * purgeIntensity * deltaYears))));
            }
            if (compArr != null) {
                compArr[i] = (float) Math.max(0.0, compArr[i] * Math.exp(-0.05 * psiStress * deltaYears));
            }
        }
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
