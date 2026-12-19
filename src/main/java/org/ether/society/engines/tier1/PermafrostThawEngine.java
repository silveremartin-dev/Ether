/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Permafrost Thaw & Methane (CH₄) Outgassing Engine.
 * Models:
 * 1. Polar & tundra permafrost thaw when temperature exceeds 0°C.
 * 2. Methane gas (CH₄) release into atmosphere, accelerating global greenhouse warming.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class PermafrostThawEngine extends AbstractSimulationEngine {
    public PermafrostThawEngine() {
        super("PermafrostThawEngine", "PermafrostThawEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    private static final Logger logger = LoggerFactory.getLogger(PermafrostThawEngine.class);

    /**
     * Executes one permafrost thaw update step with default monthly step.
     *
     * @param cells List of H3 cells
     * @return Total methane outgassing amount in abstract units (ppm equivalent)
     */
    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || acc == null || dtYears <= 0.0) return;
        // Smooth C^infty cryogenic baseline gate & thaw activation (Schuur et al. 2015; zero discrete biome switch)
        float[] baseTempArr = buffer.getBaselineTemperature();
        double temp = buffer.getTemperature()[i];
        double baseTemp = (baseTempArr != null && i < baseTempArr.length && !Float.isNaN(baseTempArr[i]))
                ? baseTempArr[i]
                : temp;
        if (baseTemp >= 17.5 || temp <= -9.3) return;
        double permafrostPresence = 1.0 - org.ether.society.core.math.SmoothMath.sigmoid(baseTemp, -1.0, 2.0);
        if (permafrostPresence <= 1e-4) return;
        double thawActivation = org.ether.society.core.math.SmoothMath.sigmoid(temp, 0.0, 1.0);
        double thawRate = permafrostPresence * thawActivation;
        if (thawRate > 1e-4) {
            double dtSafe = Math.max(0.0001, dtYears);
            double soc = buffer.getSoilOrganicCarbon()[i];
            double nextSoc = 5.0 + Math.max(0.0, soc - 5.0) * Math.exp(-0.02 * thawRate * dtSafe);
            acc.dSoilOrganicCarbon += (float) (nextSoc - soc);
        }
    }
}
