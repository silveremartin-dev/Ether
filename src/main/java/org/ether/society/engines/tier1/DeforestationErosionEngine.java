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


    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(org.ether.society.core.dod.WorldBuffer buffer, int i, double dtYears, double dtMonthly, org.ether.society.core.engine.DerivativeAccumulator acc) {
        if (dtYears <= 0.0) return;
        double safeDt = Math.max(0.0001, dtYears);
        double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double currentBioNat = Math.max(0.0, buffer.getBiomassNatural()[i]);
        double effectiveCanopyEq = Math.max(currentBioNat, buffer.getWoodResource()[i]) / areaScale;
        float[] baseBioArr = buffer.getBaselineBiomassNatural();
        double baseBioNat = (baseBioArr != null && i < baseBioArr.length) ? Math.max(0.0, baseBioArr[i]) : 0.0;
        double agrBioTonnes = org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(Math.max(0.0, buffer.getBiomassAgriculture()[i]));
        double soc = buffer.getSoilOrganicCarbon()[i];
        double rain = buffer.getRainfall()[i];
        double elev = buffer.getElevation()[i];
        double triM = buffer.getTerrainRuggedness()[i];
        double riverM3s = buffer.getRiverDischarge()[i];
        double soilFert = buffer.getSoilFertility()[i];

        // Smooth C^infty RUSLE C-factor & topographic/rainfall erosivity (Wischmeier & Smith 1978; Renard et al. 1997; Montgomery 2007):
        // Shallow manual/ard pre-industrial tillage (C ~ 0.08) transitions smoothly to deep mechanized plowing (C ~ 0.24)
        // as per-capita physical capital rises, preventing excessive medieval/ancient soil loss while keeping 20th-c. erosion accurate.
        double pop = Math.max(1.0, buffer.getHumanPopulation()[i]);
        double kpc = Math.max(0.0, buffer.getResourceCapital()[i]) / pop;
        double cCrop = 0.08 + 0.16 * org.ether.society.core.math.SmoothMath.sigmoid(kpc, 1200.0, 400.0);
        double bareSoilGate = 1.0 - org.ether.society.core.math.SmoothMath.sigmoid(effectiveCanopyEq, 100.0, 30.0);
        double canopyLossRatio = (baseBioNat > 1.0) ? Math.clamp(1.0 - (currentBioNat / baseBioNat), 0.0, 1.0) : 0.0;
        double tillageExposure = cCrop * Math.tanh(agrBioTonnes / (50.0 * areaScale));
        double disturbanceGate = Math.max(bareSoilGate * canopyLossRatio, tillageExposure);
        // Topographic slope LS factor using real sub-grid Terrain Ruggedness Index (fallback to elevation)
        double slopeFactor = (triM > 1.0)
                ? org.ether.society.core.math.SmoothMath.sigmoid(triM, 180.0, 65.0)
                : org.ether.society.core.math.SmoothMath.sigmoid(elev, 200.0, 60.0);
        double rainGate = org.ether.society.core.math.SmoothMath.sigmoid(rain, 400.0, 100.0);
        double erosionGate = disturbanceGate * slopeFactor * rainGate;

        // Pedogenic humus formation + alluvial river silt replenishment (Montgomery 2007)
        double alluvialReplenish = 0.045 * Math.tanh(riverM3s / 400.0) * (1.0 - 0.75 * slopeFactor);
        double naturalHumusTarget = Math.max(15.0, 95.0 * soilFert);
        double pedogenicGainRate = 0.012 * (1.0 - 0.5 * disturbanceGate) + alluvialReplenish;
        double annualDecayRate = (rain / 1000.0) * 0.075 * erosionGate;

        double netRate = annualDecayRate + pedogenicGainRate;
        if (netRate > 1e-6) {
            double eqSoc = (2.0 * annualDecayRate + naturalHumusTarget * pedogenicGainRate) / netRate;
            double newSoc = eqSoc + (soc - eqSoc) * Math.exp(-netRate * safeDt);
            acc.dSoilOrganicCarbon += (float) (newSoc - soc);
        }
    }
}
