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
 * Nordhaus DICE Climate Damage Model (William Nordhaus, 1992, 2017).
 * Stateless cellular implementation applying the quadratic climate damage function
 * \(D(\Delta T) = 0.00236 \, \Delta T^2\) to per-cell physical capital over {@link WorldBuffer}.
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class NordhausDiceEngine extends AbstractSimulationEngine {

    public NordhausDiceEngine() {
        super("NordhausDiceEngine", "Nordhaus DICE Climate Damages (Nordhaus 1992)", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) return;
        double temp = buffer.getTemperature()[i];
        double tempAnomaly = org.ether.society.core.math.SmoothMath.softplus(temp - 15.0, 2.0);
        double damageFraction = Math.min(0.50, 0.00236 * tempAnomaly * tempAnomaly);
        float capital = buffer.getResourceCapital()[i];
        if (capital > 0.0f && damageFraction > 0.0) {
            acc.dResourceCapital += (float) (Math.max(0.0, capital * Math.exp(-damageFraction * dtYears)) - capital);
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
