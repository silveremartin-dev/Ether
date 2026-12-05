/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.historical;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Meadows / Forrester World3 Hybrid Engine Variant B21.2.
 * Couples local cell extraction/pollution directly into resource capital and life expectancy.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class World3HybridEngine extends AbstractSimulationEngine {
    public World3HybridEngine() {
        super("World3HybridEngine", "World3HybridEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }

    private static final Logger logger = LoggerFactory.getLogger(World3HybridEngine.class);

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(org.ether.society.core.dod.WorldBuffer buffer, int i, double dtYears, double dtMonthly, org.ether.society.core.engine.DerivativeAccumulator acc) {
        if (buffer.getHumanPopulation()[i] <= 0.0f) return;

        double metal = buffer.getMetalResource()[i];
        double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        float capital = buffer.getResourceCapital()[i];
        double pollution = buffer.getPollutionLevel()[i];

        double fcaor = 0.05 + 0.85 * Math.pow(Math.max(0.0, 1.0 - (metal / (50.0 * areaScale))), 2.0);
        double netCapitalOutput = capital * Math.exp(-fcaor * Math.max(0.0001, dtYears));
        acc.dResourceCapital += (float) (netCapitalOutput - capital);

        double pollExcess = org.ether.society.core.math.SmoothMath.softplus(pollution - 20.0, 5.0);
        if (pollExcess > 1e-4 && !buffer.isDemographicKernelManaged()) {
            float lifespan = buffer.getLifespan()[i];
            double retention = Math.exp(-0.005 * pollExcess * Math.max(0.0001, dtYears));
            double newLifespan = 20.0 + Math.max(0.0, lifespan - 20.0) * retention;
            acc.dLifespan += (float) (newLifespan - lifespan);
        }
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
