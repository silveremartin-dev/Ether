/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.engines.operators;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.OrganismBiophysicalProfile;
import org.ether.society.model.SpatialSurfaceHelper;

/**
 * <h1>Stratum 2 — Collective Cooperation, Hierarchy &amp; Complexity Operator</h1>
 * <p>
 * Unifies Hamilton (1964) kin selection (\(rB > C\)), Price (1970) multilevel group selection,
 * Hare (2017) / Wrangham (2019) density-driven self-domestication (reactive aggression reduction),
 * Trivers (1972) / Buss (1989) resource-inequality mating variance, Lenski (1966) / Milanovic (2011)
 * surplus extraction inequality frontier, Granovetter (1978) collective-action threshold cascades,
 * Schelling (1971) spatial homophily segregation, and Tainter (1988) diminishing marginal returns
 * on complexity into a single non-double-counting cross-taxa operator.
 * </p>
 * <p>
 * Applies seamlessly from eusocial colonies (high relatedness \(r = 0.50\), low internal Gini,
 * high cooperative synergy) to archaic hominins and human agrarian/industrial states.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.1.0
 */
public class CollectiveCooperationHierarchyOperator extends AbstractSimulationEngine {

    /**
     * Constructs the universal cooperation, hierarchy &amp; complexity operator.
     */
    public CollectiveCooperationHierarchyOperator() {
        super("CollectiveCooperationHierarchyOperator", "Collective Cooperation, Hierarchy & Complexity Law", EngineTier.TIER_2_COLLECTIVE_LAWS);
    }

    @Override
    public String getCategory() {
        return "Stratum 2: Collective Laws";
    }

    @Override
    public String getEquationsTooltip() {
        return """
               [Universal Multilevel Cooperation & Complexity (Hamilton 1964; Price 1970; Tainter 1988; Milanovic 2011)]
               • Kin-Scale Synergy:     S_coop = r_kin + (1 - r_kin) · exp(-ln(1 + N_eq) / 9)
               • Extraction Frontier:   G* = (1 - r_kin) · G_frontier(Π_K, Π_P)
               • Tainter Overhead Drag: Diminishing marginal returns on complexity C > C_crit
               """;
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    private double cachedGiniRelax = 0.0;
    private double cachedGiniRelaxDt = -1.0;

    @Override
    public void prepareTick(WorldBuffer buffer, double dtYears) {
        if (dtYears > 0.0) {
            cachedGiniRelax = 1.0 - Math.exp(-0.08 * dtYears);
            cachedGiniRelaxDt = dtYears;
        }
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) {
            return;
        }
        // Contract 4 Single Responsibility: when Law 3 (ThermodynamicCapitalKernel) is active on this cell,
        // it owns both cellular Hamilton-Milanovic Gini evolution and Tainter maintenance drag.
        if (buffer.getUsefulWorkFlux() != null && buffer.getUsefulWorkFlux()[i] > 0.0f) {
            return;
        }
        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.001) {
            return;
        }

        OrganismBiophysicalProfile organism = buffer.getOrganismProfile();
        double rKin = organism.meanKinRelatedness();
        double piK = organism.computeExtendedPhenotypeRatio(buffer.getResourceCapital()[i], pop);
        double piP = organism.computeMetabolicRatio(buffer.computeCellPowerWattsPerCapita(i));
        double areaScale = Math.max(1.0e-5, SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double popDensityEq = pop / areaScale;

        // 1. Milanovic (2011) / Lenski (1966) Inequality Extraction Frontier modulated by Hamilton kin relatedness r
        // High relatedness (eusocial termites r=0.50) suppresses intra-colony wealth extraction;
        // low-relatedness surplus societies (humans r=0.08) stratify with Pi_K, then moderate under mass-education Pi_I.
        double surplusPotential = SmoothMath.sigmoid(piK, 0.75, 0.35) * SmoothMath.sigmoid(popDensityEq, 80.0, 30.0);
        double infoBits = buffer.getInformationBits() != null ? Math.max(0.0, buffer.getInformationBits()[i]) : 0.0;
        double piI = infoBits / Math.max(1.0, organism.basalInformationBitsPerIndividual());
        double massEducationCompression = 0.22 * SmoothMath.sigmoid(Math.log1p(piI), 5.5, 1.2);
        double targetGini = 0.14 * (1.0 - 0.6 * rKin)
                + (1.0 - rKin) * surplusPotential * Math.max(0.15, 0.44 * Math.tanh(piK / 6.0) - massEducationCompression);
        targetGini = Math.clamp(targetGini, 0.05, 0.82);

        double curGini = buffer.getGiniIndex()[i];
        double giniRelax = (dtYears == cachedGiniRelaxDt) ? cachedGiniRelax : (1.0 - Math.exp(-0.08 * dtYears));
        acc.dGiniIndex += (float) ((targetGini - curGini) * giniRelax);

        // 2. Hare (2017) / Wrangham (2019) density-driven self-domestication & Trivers (1972) mating variance
        // High social density selects for prosocial tolerance; extreme resource monopoly (curGini) increases reproductive skew
        double selfDomesticationCohesion = 0.12 * SmoothMath.sigmoid(popDensityEq, 60.0, 25.0) * (0.5 + 0.5 * rKin);
        double matingSkewStress = SmoothMath.softplus(curGini - 0.58, 25.0) * (1.0 - rKin);

        // 3. Price (1970), Tainter (1988) & Granovetter (1978) Threshold Cascade Coordination Overhead
        double complexity = buffer.getInstitutionalComplexity()[i];
        // Excess stratification (curGini > 0.52) combined with high coordination complexity triggers nonlinear cascade drag
        double eliteFriction = (SmoothMath.softplus(curGini - 0.52, 30.0) + 0.35 * matingSkewStress)
                * SmoothMath.sigmoid(complexity, 0.55, 0.15)
                * Math.max(0.5, 1.0 - selfDomesticationCohesion);
        if (eliteFriction > 1.0e-4 && piP > 1.2) {
            // Coordination drag dampens capital accumulation without violating Lavoisier conservation
            double capitalDragKg = buffer.getResourceCapital()[i] * 0.012 * eliteFriction * (1.0 - rKin) * dtYears;
            acc.dResourceCapital -= (float) capitalDragKg;
        }
    }
}
