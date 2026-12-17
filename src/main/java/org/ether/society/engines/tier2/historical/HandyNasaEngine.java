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

/**
 * NASA HANDY Model (Human and Nature Dynamics — Motesharrei, Rivas &amp; Kalnay 2014).
 * Stateless cellular implementation coupling per-cell inequality-amplified resource depletion
 * and elite-extraction overshoot directly over {@link WorldBuffer}.
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class HandyNasaEngine extends AbstractSimulationEngine {

    public HandyNasaEngine() {
        super("HandyNasaEngine", "HANDY Human & Nature Dynamics (Motesharrei 2014)", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) return;
        float pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.0f) return;

        double dtSafe = Math.max(0.0001, dtYears);
        // Motesharrei, Rivas & Kalnay (2014): inequality-amplified nature depletion & elite overshoot
        double gini = buffer.getGiniIndex() != null ? Math.clamp(buffer.getGiniIndex()[i], 0.0, 0.95) : 0.35;
        double areaKm2 = Math.max(0.1, buffer.getCellAreaKm2(i));
        double density = pop / areaKm2;
        double eliteAmplifier = 1.0 + 3.0 * gini * gini;
        double bioNat = buffer.getBiomassNatural()[i];
        if (bioNat > 0.0 && density > 1.0) {
            double depleteRate = 0.0004 * eliteAmplifier * Math.log1p(density);
            double nextBio = bioNat * Math.exp(-depleteRate * dtSafe);
            acc.dBiomassNatural += (float) (nextBio - bioNat);
        }
        double cap = buffer.getResourceCapital()[i];
        if (cap > 0.0 && gini > 0.55) {
            double overshootDrag = 0.03 * (gini - 0.55) * dtSafe;
            acc.dResourceCapital -= (float) (cap * (1.0 - Math.exp(-overshootDrag)));
        }
    }

    @Override
    public void reset() {
        // Purely stateless cellular engine
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
