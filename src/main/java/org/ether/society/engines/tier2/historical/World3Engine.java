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
 * World3 Limits-to-Growth Model (Meadows et al., MIT / Club of Rome 1972).
 * Stateless cellular implementation coupling per-cell non-renewable resource depletion (FCAOR)
 * and persistent pollution drag directly over {@link WorldBuffer}.
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class World3Engine extends AbstractSimulationEngine {

    public World3Engine() {
        super("World3Engine", "World3 Limits to Growth (Meadows 1972)", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) return;
        float pop = buffer.getHumanPopulation()[i];
        float cap = buffer.getResourceCapital()[i];
        if (pop <= 0.0f || cap <= 0.0f) return;

        double dtSafe = Math.max(0.0001, dtYears);
        // Meadows et al. (1972) FCAOR mineral-depletion drag & persistent-pollution lifespan drag
        double nonRenewT = Math.max(0.0, buffer.getMetalResource()[i]
                + buffer.getResourceCoal()[i] + buffer.getResourceOil()[i] + buffer.getResourceGas()[i]);
        double resourceRatio = Math.min(1.0, nonRenewT / Math.max(100.0, cap * 0.001));
        double fcaor = Math.min(0.95, 0.05 + 0.90 * Math.pow(Math.max(0.0, 1.0 - resourceRatio), 2.0));
        double netCap = cap * Math.exp(-0.04 * fcaor * dtSafe);
        acc.dResourceCapital += (float) (netCap - cap);

        double pol = buffer.getPollutionLevel() != null ? buffer.getPollutionLevel()[i] : 0.0;
        if (pol > 20.0 && buffer.getLifespan() != null) {
            double polPenalty = 0.02 * Math.tanh((pol - 20.0) / 200.0) * dtSafe;
            acc.dLifespan -= (float) Math.min(Math.max(0.0, buffer.getLifespan()[i] - 18.0), buffer.getLifespan()[i] * polPenalty);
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
