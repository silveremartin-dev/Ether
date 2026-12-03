/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Deforestation Soil Erosion & Root Retention Loss Engine.
 * Models:
 * 1. <b>Root Retention Loss</b>: Clear-cutting timber biomass removes root soil binding.
 * 2. <b>Runoff Soil Carbon Washout</b>: Rainfall on deforested slopes washes away soil organic carbon (SOC).
 * 3. <b>Arid Biome Degradation</b>: Severe SOC loss converts fertile forest/hills into barren desert terrain.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class DeforestationErosionEngine extends AbstractSimulationEngine {
    public DeforestationErosionEngine() {
        super("DeforestationErosionEngine", "DeforestationErosionEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    private static final Logger logger = LoggerFactory.getLogger(DeforestationErosionEngine.class);

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(org.ether.society.core.dod.WorldBuffer buffer, int i, double dtYears, double dtMonthly, org.ether.society.core.engine.DerivativeAccumulator acc) {
        if (dtYears <= 0.0) return;
        double safeDt = Math.max(0.0001, dtYears);
        double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double effectiveCanopyEq = Math.max(buffer.getBiomassNatural()[i], buffer.getWoodResource()[i]) / areaScale;
        double soc = buffer.getSoilOrganicCarbon()[i];
        double rain = buffer.getRainfall()[i];
        double elev = buffer.getElevation()[i];

        // Smooth C^infty RUSLE C-factor & topographic/rainfall erosivity (Wischmeier & Smith 1978; Renard et al. 1997)
        double bareSoilGate = 1.0 - org.ether.society.core.math.SmoothMath.sigmoid(effectiveCanopyEq, 100.0, 30.0);
        double slopeGate = org.ether.society.core.math.SmoothMath.sigmoid(elev, 200.0, 60.0);
        double rainGate = org.ether.society.core.math.SmoothMath.sigmoid(rain, 400.0, 100.0);
        double erosionGate = bareSoilGate * slopeGate * rainGate;
        if (erosionGate > 1e-4 && soc > 2.0) {
            double annualDecayRate = (rain / 1000.0) * 0.12 * erosionGate;
            double newSoc = 2.0 + (soc - 2.0) * Math.exp(-annualDecayRate * safeDt);
            acc.dSoilOrganicCarbon += (float) (newSoc - soc);
        }
    }
}
