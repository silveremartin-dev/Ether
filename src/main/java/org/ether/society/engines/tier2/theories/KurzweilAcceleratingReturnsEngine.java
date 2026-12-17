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
import org.ether.society.database.H3Cell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Kurzweil Law of Accelerating Returns (LOAR) &amp; Paradigm Shift S-Curve Engine.
 *
 * <p>Formally models:
 * 1. Double Exponential Knowledge Growth: \(W(t) = \exp(e^{c \cdot t})\)
 * 2. Nested S-Curve Paradigm Shifts: Logistic envelope transition when physical silicon/lithography limits are reached.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class KurzweilAcceleratingReturnsEngine extends AbstractSimulationEngine {

    /** Exponential knowledge acceleration rate per Julian year (Kurzweil 2005). */
    private static final double DEFAULT_ACCELERATION_RATE = 0.05;

    public KurzweilAcceleratingReturnsEngine() {
        super("KurzweilAcceleratingReturnsEngine", "Kurzweil Law of Accelerating Returns", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || buffer.getHumanPopulation() == null || dtYears <= 0.0) return;
        float pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.001f) return;

        // Contract 4: read non-rival knowledge directly from conserved WorldBuffer.informationBits (zero mutable static state)
        double basalBits = Math.max(1.0, buffer.getOrganismProfile().basalInformationBitsPerIndividual());
        double infoBits = (buffer.getInformationBits() != null && i < buffer.getInformationBits().length)
                ? Math.max(basalBits, buffer.getInformationBits()[i])
                : basalBits;
        double knowledgeRatio = Math.min(1.0e6, infoBits / basalBits);
        double dKnowledgeRatio = DEFAULT_ACCELERATION_RATE * knowledgeRatio * Math.log1p(knowledgeRatio) * dtYears;
        double paradigmCapacity = 100_000.0 / (1.0 + Math.exp(-0.01 * knowledgeRatio));

        float currentCap = buffer.getResourceCapital() != null ? buffer.getResourceCapital()[i] : 0.0f;
        double capPerCapita = currentCap / pop;
        double headroom = Math.max(0.0, 1.0 - capPerCapita / paradigmCapacity);
        double dCapPerCapita = Math.min(2_500.0 * dtYears, dKnowledgeRatio * 10.0 * headroom);
        acc.dResourceCapital += (float) (dCapPerCapita * pop);
        acc.dInformationBits += (float) (dKnowledgeRatio * basalBits * 0.25);
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
