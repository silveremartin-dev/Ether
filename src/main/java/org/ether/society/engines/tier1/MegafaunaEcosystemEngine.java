/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Megafauna Steppe Ecosystem Engineering & Overkill Feedback Engine.
 * Eliminates arbitrary threshold cutoffs in favor of continuous physical state equations:
 * 1. <b>Hunting Pressure Ratio</b>: Overhunting rate = f(Population Density / Wild Biomass Density).
 * 2. <b>Continuous Biomass & Soil Organic Carbon Depletion</b>.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class MegafaunaEcosystemEngine extends AbstractSimulationEngine {
    public MegafaunaEcosystemEngine() {
        super("MegafaunaEcosystemEngine", "MegafaunaEcosystemEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    private static final Logger logger = LoggerFactory.getLogger(MegafaunaEcosystemEngine.class);

    @Override
    public boolean supportsCellularDerivatives() { return true; }

    @Override
    public void accumulateCellularDerivatives(org.ether.society.core.dod.WorldBuffer buffer, int i, double dtYears, double dtMonthly, org.ether.society.core.engine.DerivativeAccumulator acc) {
        if (dtYears <= 0.0) return;
        // Smooth C^infty open-steppe/grassland habitat suitability (zero discrete biome switch; Zimov et al. 2012)
        double rain = buffer.getRainfall()[i];
        double openHabitatWeight = org.ether.society.core.math.SmoothMath.sigmoid(rain, 150.0, 60.0)
                * (1.0 - org.ether.society.core.math.SmoothMath.sigmoid(rain, 900.0, 200.0));
        if (openHabitatWeight < 1e-4) return;
        double safeDt = Math.max(1e-4, dtYears);
        double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double humanPop = buffer.getHumanPopulation()[i];
        double naturalBiomass = buffer.getBiomassNatural()[i];
        double domesticLivestock = buffer.getBiomassLivestock()[i];
        double wildGameReliance = 1.0 / (1.0 + (domesticLivestock / Math.max(1.0, humanPop * 0.5)));
        double huntingPressureRatio = (humanPop * wildGameReliance) / Math.max(10.0 * areaScale, naturalBiomass);
        double excessPressure = org.ether.society.core.math.SmoothMath.softplus(huntingPressureRatio - 0.10, 0.05) * openHabitatWeight;
        if (excessPressure > 1e-4) {
            double annualDepletionRate = Math.min(0.20, excessPressure * 0.02);
            double retention = Math.exp(-annualDepletionRate * safeDt);
            double minBio = 10.0 * areaScale;
            double newBio = minBio + Math.max(0.0, naturalBiomass - minBio) * retention;
            acc.dBiomassNatural += (float) (newBio - naturalBiomass);
            double soc = buffer.getSoilOrganicCarbon()[i];
            double newSoc = 2.0 + Math.max(0.0, soc - 2.0) * Math.exp(-annualDepletionRate * 0.5 * safeDt);
            acc.dSoilOrganicCarbon += (float) (newSoc - soc);
        }
    }
}
