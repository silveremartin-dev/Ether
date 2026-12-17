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
 * Physical Laws & Constants Customization Engine.
 * Allows altering fundamental physical parameters (Photosynthetic efficiency, room-temp superconductivity,
 * entropy generation rate) to simulate alternate physical realities.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class PhysicalLawEngine extends AbstractSimulationEngine {
    public PhysicalLawEngine() {
        super("PhysicalLawEngine", "PhysicalLawEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    @Override
    public void reset() {
        resetState();
    }


    private static double photosyntheticEfficiencyMultiplier = 1.0; // 1.0 = standard, 2.0 = double biomass yield
    private static double entropyGenerationScale = 1.0; // Scale factor for waste heat generation

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || acc == null) return;
        if (photosyntheticEfficiencyMultiplier == 1.0 && entropyGenerationScale == 1.0) {
            return;
        }
        double dtSafe = Math.max(0.0001, dtYears);
        if (photosyntheticEfficiencyMultiplier != 1.0) {
            double naturalBiomass = buffer.getBiomassNatural()[i];
            acc.dBiomassNatural += (float) (naturalBiomass * (photosyntheticEfficiencyMultiplier - 1.0) * 0.02 * dtSafe);
        }
        if (entropyGenerationScale != 1.0 && buffer.getPollutionLevel() != null) {
            double fireEnergy = buffer.getEnergyFire()[i];
            acc.dPollutionLevel += (float) (fireEnergy * (entropyGenerationScale - 1.0) * 1e-4 * dtSafe);
        }
    }

    /**
     * Apply physical laws across DoD WorldBuffer.
     *
     * @param buffer WorldBuffer DoD state
     * @param deltaYears time step in years
     */
    public static void applyPhysicalLaws(WorldBuffer buffer, double deltaYears) {
        if (buffer == null || buffer.getCapacity() == 0) return;
        if (photosyntheticEfficiencyMultiplier == 1.0 && entropyGenerationScale == 1.0) {
            return;
        }

        double dtSafe = Math.max(0.0001, deltaYears);
        float[] bioNat = buffer.getBiomassNatural();
        float[] energyFire = buffer.getEnergyFire();
        float[] pollution = buffer.getPollutionLevel();
        int n = buffer.getCapacity();

        for (int i = 0; i < n; i++) {
            if (photosyntheticEfficiencyMultiplier != 1.0) {
                bioNat[i] = (float) (bioNat[i] * (1.0 + (photosyntheticEfficiencyMultiplier - 1.0) * 0.02 * dtSafe));
            }
            if (entropyGenerationScale != 1.0 && pollution != null) {
                pollution[i] = (float) Math.max(0.0, pollution[i] + energyFire[i] * (entropyGenerationScale - 1.0) * 1e-4 * dtSafe);
            }
        }
    }

    // Getters and Setters
    public static double getPhotosyntheticEfficiencyMultiplier() { return photosyntheticEfficiencyMultiplier; }
    public static void setPhotosyntheticEfficiencyMultiplier(double mult) { photosyntheticEfficiencyMultiplier = Math.max(0.1, mult); }

    public static double getEntropyGenerationScale() { return entropyGenerationScale; }
    public static void setEntropyGenerationScale(double scale) { entropyGenerationScale = Math.max(0.01, scale); }

    public static void resetState() {
        photosyntheticEfficiencyMultiplier = 1.0;
        entropyGenerationScale = 1.0;
    }
}
