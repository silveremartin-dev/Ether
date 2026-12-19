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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Stratospheric Ozone Layer Depletion & CFC Photolysis Engine.
 * Models:
 * 1. <b>CFC Photolysis & Stratospheric Ozone Loss</b>: Industrial chlorofluorocarbons destroy O3, causing UV-B radiation influx.
 * 2. <b>UV-B Biological Impact</b>: UV-B influx damages crop photosynthetic DNA and increases human mortality.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class OzoneLayerDepletionEngine extends AbstractSimulationEngine {
    public OzoneLayerDepletionEngine() {
        super("OzoneLayerDepletionEngine", "OzoneLayerDepletionEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    private static final Logger logger = LoggerFactory.getLogger(OzoneLayerDepletionEngine.class);

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || acc == null || dtYears <= 0.0) return;
        double pollution = Math.max(0.0, buffer.getPollutionLevel()[i]);
        // Continuous Rowland-Molina (1974) / Teramura & Sullivan (1994) / Caldwell et al. (2007) UV-B crop attenuation:
        // smooth Hill-2 response (zero step cliff at 5000), max 12%/yr agricultural UV-B penalty under extreme ozone loss.
        double pNorm = pollution / 4000.0;
        double uvbStress = (pNorm * pNorm) / (1.0 + pNorm * pNorm);
        if (uvbStress > 1e-4) {
            double dtSafe = Math.max(0.0001, dtYears);
            double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
            double cropDecay = Math.exp(-0.12 * uvbStress * dtSafe);
            double currentAgri = buffer.getBiomassAgriculture()[i];
            if (currentAgri > 0.0) {
                double nextAgri = Math.max(1.0 * areaScale, currentAgri * cropDecay);
                acc.dBiomassAgriculture += (float) (nextAgri - currentAgri);
            }
        }
    }
}
