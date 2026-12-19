/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.DerivativeAccumulator;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;

import org.ether.society.core.math.SmoothMath;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


/**
 * Nikolai Kondratiev &amp; Joseph Schumpeter Infrastructure Long-Wave &amp; Creative Destruction Engine.
 *
 * <p>Implements the secular 50-year macroeconomic infrastructure lifecycle and creative destruction
 * dynamics formulated by Nikolai Kondratiev (1925, <i>The Major Economic Cycles</i>),
 * Joseph Schumpeter (1939, <i>Business Cycles</i>), and Carlota Perez (2002):</p>
 * <ul>
 *   <li><b>Infrastructural Capital Durability:</b> Foundational macro-infrastructures (canals, steam railways,
 *       electrical grids, telecommunication backbones) possess a 45–60 year physical depreciation cycle.</li>
 *   <li><b>Installation &amp; Deployment Phases:</b> In the first half of the cycle, newly deployed infrastructure
 *       drastically reduces transport/communication friction, expanding capital productivity.</li>
 *   <li><b>Maturity, Exhaustion &amp; Creative Destruction:</b> As infrastructure reaches physical fatigue,
 *       diminishing returns set in, culminating in capital liquidation and creative destruction that clears
 *       obsolete fixed assets to make way for the next infrastructural surge.</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see <a href="https://doi.org/10.2307/1928486">Kondratiev, N. D. (1935), The Review of Economics and Statistics</a>
 * @see ArthurCombinatorialTechnologyEngine
 * @see KummelAyresExergyEngine
 */
public class KondratievSchumpeterLongWaveEngine extends AbstractSimulationEngine {
    public KondratievSchumpeterLongWaveEngine() {
        super("KondratievSchumpeterLongWaveEngine", "KondratievSchumpeterLongWaveEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }


    /** Canonical wavelength of Kondratiev infrastructural wave (years). */
    public static final double KONDRATIEV_CYCLE_YEARS = 52.0;

    /** Minimum capital per capita threshold where complex infrastructure waves emerge (kg/cap). */
    public static final double INFRASTRUCTURE_KPC_FLOOR = 120.0;

    @Override
    public String getName() {
        return "KondratievSchumpeterLongWaveEngine";
    }

    @Override
    public String getDescription() {
        return "Models Kondratiev (1925) and Schumpeter (1939) 50-year long waves: physical infrastructure replacement cycles driving recurring installation, deployment, and creative destruction phases.";
    }

    @Override
    public String getEquationsTooltip() {
        return """
               [Endogenous Schumpeter-Perez Technological Surge & Creative Destruction (Schumpeter 1939; Perez 2002)]
               • Techno-Capital Gap:  G_inv = ln(1 + Π_I) - 0.85 · ln(1 + Π_K)
               • Surge vs Exhaustion: W_k = tanh(G_inv / 2.0) · σ(Π_K; 1.85, 0.45)
               • Gross Investment:    dK/dt = (0.012 + 0.020 · W_k) · K (bounded by Carnot-Krausmann closure)
               • Creative Shakeout:   W_k < 0 -> Scrapping obsolete fixed assets (15% metal recovery)
               Ref: J. A. Schumpeter (1939); C. Perez (2002), "Technological Revolutions and Financial Capital".
               """;
    }

    @Override
    public String getCategory() {
        return "Tier 2: Macroeconomic Dynamics";
    }

    @Override
    public void reset() {
        // Purely state-driven endogenous dynamics (zero exogenous calendar clock)
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || buffer.getHumanPopulation() == null || dtYears <= 0.0) return;
        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.0) return;
        var organism = buffer.getOrganismProfile();
        double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double densityRatio = (pop / areaScale) / ((pop / areaScale) + 20.0);

        double capital = buffer.getResourceCapital() != null ? buffer.getResourceCapital()[i] : 0.0;
        if (capital <= 0.0) return;
        double piK = organism.computeExtendedPhenotypeRatio(capital, pop);
        double waveActivation = densityRatio;

        // Endogenous Schumpeter-Perez innovation-vs-capital gap (zero piK masking sigmoid)
        double infoBits = buffer.getInformationBits() != null ? Math.max(0.0, buffer.getInformationBits()[i]) : 0.0;
        double piI = infoBits / Math.max(1.0, organism.basalInformationBitsPerIndividual());
        double innovationCapitalGap = Math.log1p(piI) - 0.85 * Math.log1p(piK);
        double effectiveModulator = Math.tanh(innovationCapitalGap / 2.0) * waveActivation;

        double capitalGrowthRate = (0.012 + 0.020 * effectiveModulator) * waveActivation * dtYears;
        double deltaK = capital * capitalGrowthRate;
        acc.dFluxPressure -= (float) (0.05 * effectiveModulator * dtYears);

        double obsolescencePressure = Math.max(0.0, -effectiveModulator);
        if (obsolescencePressure > 1e-4) {
            double scrapRate = 1.0 - Math.exp(-0.015 * obsolescencePressure * dtYears);
            double scrappedKg = Math.max(0.0, (capital + deltaK) * scrapRate);
            deltaK -= scrappedKg;
            // Lavoisier closure: recovery capped at 4% (< 5% Krausmann construction metal share),
            // emitted only when net cell capital change is strictly negative AND metallic converters exist.
            double metalStock = buffer.getMetalResource() != null ? buffer.getMetalResource()[i] : 0.0;
            if (deltaK < 0.0 && scrappedKg > 0.0 && metalStock > 0.0) {
                acc.dMetalResource += (float) org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(
                        Math.min(scrappedKg, -deltaK) * 0.04);
            }
        }
        acc.dResourceCapital += (float) deltaK;
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
