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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Groundwater Table Depletion & 2D Darcy Porous Aquifer Filtration Engine.
 * 
 * <h2>Fundamental Model Physics Equations</h2>
 * <ul>
 *   <li><b>Piezometric Head</b>:
 *       $$h_i = z_i + \frac{W_{\text{aqua}, i}}{S_y \cdot A_{\text{cell}}}$$
 *   </li>
 *   <li><b>Darcy Lateral Filtration Flux on H3 Graph</b>:
 *       $$\vec{q}_{ij} = -K_{\text{perm}} \cdot \frac{h_j - h_i}{d_{ij}}$$
 *   </li>
 *   <li><b>Recharge vs Irrigation Extraction</b>:
 *       $$\frac{\partial W_{\text{aqua}, i}}{\partial t} = 0.15 \cdot R_i - 0.8 \cdot N_i + \sum_{j \in \mathcal{N}(i)} q_{ji}$$
 *   </li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class AquiferDepletionEngine extends AbstractSimulationEngine {
    public AquiferDepletionEngine() {
        super("AquiferDepletionEngine", "AquiferDepletionEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }


    /** Specific yield of unconfined porous aquifer S_y */
    public static final double SPECIFIC_YIELD_SY = 0.20;

    /** Baseline hydraulic conductivity K in m/s scaled to annual dt */
    public static final double HYDRAULIC_CONDUCTIVITY_K = 1e-4;

    private float[] snapAq = new float[0];

    @Override
    public void reset() {
        snapAq = new float[0];
    }

    @Override
    public void prepareTick(org.ether.society.core.dod.WorldBuffer buffer, double dtYears) {
        if (buffer == null || buffer.getFreshwaterAquifer() == null) return;
        int cap = buffer.getCapacity();
        if (snapAq.length < cap) {
            snapAq = new float[cap];
        }
        System.arraycopy(buffer.getFreshwaterAquifer(), 0, snapAq, 0, cap);
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(org.ether.society.core.dod.WorldBuffer buffer, int i, double dtYears, double dtMonthly, org.ether.society.core.engine.DerivativeAccumulator acc) {
        if (dtYears <= 0.0) return;
        float[] elevArr = buffer.getElevation();
        if (elevArr == null || i >= elevArr.length || elevArr[i] < 0.0f) return;
        double rawAquifer = Math.max(0.0, buffer.getFreshwaterAquifer()[i]);
        double rain = buffer.getRainfall()[i];
        double pop = buffer.getHumanPopulation()[i];
        double humanDensity = buffer.getPopulationDensityPerKm2(i);

        double naturalRecharge = (rain * 0.15) * dtYears;
        double irrigationExtraction = 0.0;
        if (humanDensity > 0.0) {
            double groundwaterFraction = 0.05 + 0.75 / (1.0 + Math.exp((rain - 550.0) / 120.0));
            irrigationExtraction = (humanDensity * 0.80 * groundwaterFraction) * dtYears;
        }

        // 2D Darcy-Boussinesq piezometric filtration across 6 H3 neighbors: D = K * b / S_y (b = 50 m saturated thickness)
        double darcyNetFlux = 0.0;
        int[] nbrs = buffer.getNeighborIndexes();
        int cap = buffer.getCapacity();
        float[] aqArr = snapAq.length >= cap ? snapAq : buffer.getFreshwaterAquifer();
        double rawAquiferSnap = Math.max(0.0, aqArr[i]);
        int nbBase = i * 6;
        if (nbrs != null && nbBase + 6 <= nbrs.length) {
            double cellKm = Math.sqrt(Math.max(1.0, buffer.getCellAreaKm2(i)));
            double cellDistM = Math.max(1000.0, cellKm * 1000.0);
            double kAnnualM = HYDRAULIC_CONDUCTIVITY_K * org.ether.society.model.PhysicalUnitsHelper.SECONDS_PER_JULIAN_YEAR;
            double aquiferThicknessM = 50.0;
            double darcyEdgeAlpha = Math.min(0.12, (kAnnualM * aquiferThicknessM / (SPECIFIC_YIELD_SY * cellDistM * cellDistM)) * dtYears);
            for (int d = 0; d < 6; d++) {
                int j = nbrs[nbBase + d];
                if (j >= 0 && j < cap && elevArr[j] >= 0.0f) {
                    double nbAq = Math.max(0.0, aqArr[j]);
                    darcyNetFlux += darcyEdgeAlpha * (nbAq - rawAquiferSnap);
                }
            }
        }

        double newAquifer = Math.clamp(rawAquifer + naturalRecharge - irrigationExtraction + darcyNetFlux, 0.0, 2000.0);
        acc.dFreshwaterAquifer += (float) (newAquifer - rawAquifer);

        if (pop > 0.0) {
            double currentAgri = buffer.getBiomassAgriculture()[i];
            if (currentAgri > 0.0) {
                double aquiferStress = 1.0 / (1.0 + Math.exp((newAquifer - 80.0) / 25.0));
                double aridityStress = 1.0 / (1.0 + Math.exp((rain - 400.0) / 60.0));
                double irrigationStress = aquiferStress * aridityStress;
                if (irrigationStress > 1e-4) {
                    double newAgri = Math.max(0.0, currentAgri * Math.exp(-0.15 * irrigationStress * dtYears));
                    acc.dBiomassAgriculture += (float) (newAgri - currentAgri);
                }
            }
        }
    }
}



