/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.DerivativeAccumulator;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


/**
 * <h1>Physical Media Printing &amp; Information Transmission Engine</h1>
 * <p>
 * Models the material economics of textual transmission and knowledge accumulation across civilizational eras.
 * Replaces synthetic multi-stage literacy sigmoids with the physical production cost of information carriers
 * (parchment, rag paper, movable lead type, and high-speed rotary presses).
 * </p>
 *
 * <h2>Scientific Foundations</h2>
 * <ul>
 *   <li><b>Eltjo Buringh &amp; Jan Luiten van Zanden (2009)</b> <i>Charting the “Rise of the West”: Manuscripts and Printed Books in Europe, a Long-Term Perspective from the Sixth through Eighteenth Centuries</i>, J. Econ. Hist. 69(2): 409–445.</li>
 *   <li><b>Elizabeth L. Eisenstein (1979)</b> <i>The Printing Press as an Agent of Change</i>, Cambridge University Press.</li>
 *   <li><b>Jack Goody (1986)</b> <i>The Logic of Writing and the Organization of Society</i>, Cambridge University Press.</li>
 * </ul>
 *
 * <h2>Material Mechanics of Information Reproduction</h2>
 * <ul>
 *   <li><b>Manuscript Scriptoria (Parchment/Papyrus)</b>: Animal hide/reed input, manual labor $\sim 2\text{--}3$ pages/day per scribe.
 *       Extreme per-book cost ($\approx 1\text{--}3$ years of unskilled wages). Limits literacy to a scribal/clerical elite ($2\text{--}6\%$).</li>
 *   <li><b>Water-Powered Paper Mills + Movable Lead/Tin Type (Gutenberg)</b>: Rag pulp beating mills and lead casting capital ($k_{\text{pc}} \ge 400$).
 *       Reduces book reproduction costs by a factor of $100\times$, expanding vernacular literacy to $15\text{--}25\%$.</li>
 *   <li><b>Steam Rotary Cylinder Press &amp; Wood Pulp Paper (19th Century)</b>: Mechanical power ($P \ge 800\text{ W}$) and chemical pulping.
 *       Mass circulation newspapers, primary school textbooks, driving mass literacy to $> 80\%$.</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class PhysicalMediaPrintingEngine extends AbstractSimulationEngine {
    public PhysicalMediaPrintingEngine() {
        super("PhysicalMediaPrintingEngine", "PhysicalMediaPrintingEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }

    private static final Logger logger = LoggerFactory.getLogger(PhysicalMediaPrintingEngine.class);

    @Override
    public String getName() {
        return "PhysicalMediaPrintingEngine";
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || buffer.getHumanPopulation() == null || dtYears <= 0.0) return;
        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 1.0) return;

        org.ether.society.model.OrganismBiophysicalProfile organism = buffer.getOrganismProfile();
        double capital = buffer.getResourceCapital() != null ? buffer.getResourceCapital()[i] : 0.0;
        double piK = organism.computeExtendedPhenotypeRatio(capital, pop);
        double woodResource = buffer.getWoodResource() != null ? Math.max(0.0, buffer.getWoodResource()[i]) : 0.0;
        double metalStock = buffer.getMetalResource() != null ? Math.max(0.0, buffer.getMetalResource()[i]) : 0.0;

        // C^infty smooth media throughput transitions expressed in dimensionless Pi_K (softplus sharpness scaled by M_b=65)
        double scribal = 0.05 * Math.tanh(org.ether.society.core.math.SmoothMath.softplus(piK - 0.384615, 6.5) / 1.538462);
        double metalAvail = metalStock / (metalStock + 0.5);
        double print = 0.25 * metalAvail * Math.tanh(org.ether.society.core.math.SmoothMath.softplus(piK - 5.384615, 1.3) / 12.307692);
        double woodAvail = woodResource / (woodResource + 2.0);
        double industrial = 0.65 * woodAvail * Math.tanh(org.ether.society.core.math.SmoothMath.softplus(piK - 23.076923, 0.65) / 46.153846);

        double totalMediaCapacity = scribal + print + industrial;
        if (totalMediaCapacity > 1e-4) {
            acc.dInstitutionalComplexity += (float) (0.01 * totalMediaCapacity * dtYears);
            // Modulate Stratum 2 non-rival information channel directly (Buringh & van Zanden 2009; Eisenstein 1979)
            if (buffer.getInformationBits() != null) {
                double basalBits = organism.basalInformationBitsPerIndividual();
                acc.dInformationBits += (float) (basalBits * 0.35 * totalMediaCapacity * dtYears);
            }
        }
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
