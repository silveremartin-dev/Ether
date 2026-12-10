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
import org.ether.society.model.PhysicalUnitsHelper;

/**
 * <h1>Stratum 2 — Collective Exergy, Useful Work &amp; Extended-Phenotype Operator</h1>
 * <p>
 * Unifies Kümmel-Ayres-Warr useful exergy economics, Leslie White energy evolution, Vaclav Smil
 * material transition inertia, Jevons efficiency rebound, and Hotelling crustal scarcity into a
 * single non-double-counting cross-taxa operator expressed in dimensionless ratios
 * (\(\Pi_P, \Pi_K, \Pi_I\)).
 * </p>
 * <p>
 * Tracks physical annual metallurgy/smelting extraction flux ({@code metalExtractionFlux} in \(\text{t/yr}\))
 * directly from Lavoisier stock debits so post-hoc telemetry never relies on scalar \(\Phi_{\text{exergy}}\) proxies.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class CollectiveExergyCapitalOperator extends AbstractSimulationEngine {

    /**
     * Constructs the universal collective exergy &amp; extended-phenotype operator.
     */
    public CollectiveExergyCapitalOperator() {
        super("CollectiveExergyCapitalOperator", "Collective Exergy & Extended-Phenotype Law", EngineTier.TIER_2_COLLECTIVE_LAWS);
    }

    @Override
    public String getCategory() {
        return "Stratum 2: Collective Laws";
    }

    @Override
    public String getEquationsTooltip() {
        return """
               [Universal Exergy-Capital & Material Conversion (Ayres & Warr 2009; Garrett 2011; Krausmann 2017)]
               • Useful Work Efficiency:  ε_u(Π_K, Π_I) = ε_0 + (ε_max - ε_0) · tanh(Π_K / 25 + 0.15 ln(1 + Π_I))
               • Autocatalytic Deepening: dK/dt bounded by Carnot surplus & Krausmann Lavoisier stoichiometry
               • Hotelling Scarcity Drag: Smooth reserve-exhaustion attenuation as fossil/mineral stocks deplete
               """;
    }

    private double cachedMetalRelax = 0.0;
    private double cachedMetalRelaxDt = -1.0;

    @Override
    public void prepareTick(WorldBuffer buffer, double dtYears) {
        if (dtYears > 0.0) {
            cachedMetalRelax = 1.0 - Math.exp(-2.0 * dtYears);
            cachedMetalRelaxDt = dtYears;
        }
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) {
            return;
        }
        // Single responsibility: when Ether v2 Law 3 (ThermodynamicCapitalKernel) is active on this cell,
        // yield completely to avoid double-counting resourceCapital and metalExtractionFlux.
        if (buffer.getUsefulWorkFlux() != null && buffer.getUsefulWorkFlux()[i] > 0.0f) {
            return;
        }
        double relax = (dtYears == cachedMetalRelaxDt) ? cachedMetalRelax : (1.0 - Math.exp(-2.0 * dtYears));
        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.001) {
            if (buffer.getMetalExtractionFlux() != null) {
                double curMetalFlux = buffer.getMetalExtractionFlux()[i];
                if (curMetalFlux > 0.0) {
                    acc.dMetalExtractionFlux -= (float) (curMetalFlux * relax);
                }
            }
            return;
        }

        OrganismBiophysicalProfile organism = buffer.getOrganismProfile();
        double piK = organism.computeExtendedPhenotypeRatio(buffer.getResourceCapital()[i], pop);
        double powerW = buffer.computeCellPowerWattsPerCapita(i);
        double piP = organism.computeMetabolicRatio(powerW);

        double infoBits = buffer.getInformationBits() != null ? Math.max(0.0, buffer.getInformationBits()[i]) : 0.0;
        double piI = infoBits / Math.max(1.0, organism.basalInformationBitsPerIndividual());
        double logPiI = Math.log1p(piI);

        // 1. Ayres-Warr (2009) useful exergy conversion efficiency rising with Pi_K and non-rival know-how Pi_I
        double usefulWorkEfficiency = 0.08 + 0.34 * Math.tanh(piK / 35.0 + 0.08 * logPiI);

        // 2. Autocatalytic extended-phenotype capital deepening above true exosomatic prime-mover floor (Pi_P > 4.30)
        // Aligned with UrbanKernel (piP > 4.30) and sedentary capital threshold (Pi_K >= 0.45, ~29 kg/cap for humans)
        // so mobile Paleolithic bands (k_pc ~ 4 kg/cap, hearth Pi_P ~ 3.59-3.85) never trigger industrial capital runaway.
        double sedentaryGate = SmoothMath.sigmoid(piK, 0.45, 0.12);
        double exergySurplusRatio = 25.0 * Math.tanh(SmoothMath.softplus(piP - 4.30, 12.0) / 25.0) * sedentaryGate;
        double capitalDeepeningKg = 0.0;
        if (exergySurplusRatio > 1.0e-4) {
            double infoProductivityMultiplier = 1.0 + 0.18 * logPiI;
            double fossilStocksT = Math.max(0.0, buffer.getResourceCoal()[i])
                    + Math.max(0.0, buffer.getResourceOil()[i])
                    + (buffer.getResourceGas() != null ? Math.max(0.0, buffer.getResourceGas()[i]) : 0.0);
            // Hotelling scarcity & Leontief physical input-output bottleneck:
            // Smooth attenuation when either energy carriers or structural mineral inputs approach depletion
            double metalStocksT = Math.max(0.0, buffer.getMetalResource()[i]);
            double woodStocksT = Math.max(0.0, buffer.getWoodResource()[i]) + Math.max(0.0, buffer.getBiomassNatural()[i]);
            double energyAvailability = 0.35 + 0.65 * (fossilStocksT / (fossilStocksT + 50.0));
            double materialBottleneck = 0.40 + 0.60 * Math.min(metalStocksT / (metalStocksT + 5.0), woodStocksT / (woodStocksT + 20.0));
            double resourceAvailability = Math.min(energyAvailability, materialBottleneck);
            double embodiedGjPerKg = PhysicalUnitsHelper.megajoulesToGigajoules(15.0);
            double surplusGj = PhysicalUnitsHelper.wattsToGjPerYear(
                    pop * organism.powerWattsForRatio(exergySurplusRatio)) * dtYears;
            capitalDeepeningKg = (0.08 * usefulWorkEfficiency * infoProductivityMultiplier * resourceAvailability * surplusGj)
                    / embodiedGjPerKg;
            acc.dResourceCapital += (float) capitalDeepeningKg;
        }

        // 3. Real physical metal extraction / smelting flux tracking (t/yr) for post-hoc telemetry (Cat B #1)
        if (buffer.getMetalExtractionFlux() != null) {
            double metalStock = Math.max(0.0, buffer.getMetalResource()[i]);
            // Metallurgy requires Pi_K >= 0.45 (~30 kg/cap for humans) and available ore reserves
            double smeltingGate = SmoothMath.sigmoid(piK, 0.46, 0.15) * (metalStock / (metalStock + 1.0));
            double targetSmeltingTonnesPerYr = smeltingGate * (
                    PhysicalUnitsHelper.kgToMetricTonnes(Math.max(0.0, capitalDeepeningKg) / Math.max(1.0e-4, dtYears)) * 0.05
                            + PhysicalUnitsHelper.kgToMetricTonnes(buffer.getResourceCapital()[i]) * 0.002);
            double curMetalFlux = buffer.getMetalExtractionFlux()[i];
            acc.dMetalExtractionFlux += (float) ((targetSmeltingTonnesPerYr - curMetalFlux) * relax);
        }
    }
}
