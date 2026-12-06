/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.historical;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.DerivativeAccumulator;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;


/**
 * Pre-Columbian Amerindian Ecosystem & Virgin-Soil Epidemics Engine Variant B32.1 (Pure) & B32.2 (Hybrid).
 * Models pre-Columbian Amerindian dynamics (Mesoamerica, Andes, North America):
 * 1. Lack of domesticated draft animals (due to Pleistocene megafauna overkill) limits mechanical work EROEI.
 * 2. Virgin-Soil Epidemic Shock: Old World pathogen contact causes catastrophic 85-95% demographic collapse.
 * 3. Agricultural intensification & drought vulnerability (e.g., Maya classic collapse).
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class AmerindianEcosystemEngine extends AbstractSimulationEngine {

    public AmerindianEcosystemEngine() {
        super("AmerindianEcosystemEngine", "Pre-Columbian Amerindian Ecosystem", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        applyPreColumbianConstraints(buffer, i, dtYears, acc, false);
    }

    /**
     * Applies Diamond (1997) / Crosby (1972) draft-megafauna deficit and virgin-soil epidemic contact derivatives.
     */
    static void applyPreColumbianConstraints(
            WorldBuffer buffer,
            int i,
            double dtYears,
            DerivativeAccumulator acc,
            boolean capInstitutionalComplexity) {
        if (dtYears <= 0.0) return;

        double humanPopulation = buffer.getHumanPopulation()[i];
        if (humanPopulation <= 0.0) return;

        double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double livestock = buffer.getBiomassLivestock()[i];
        double kpc = buffer.getResourceCapital()[i] / Math.max(1.0, humanPopulation);

        double noDraftGate = (1.0 - org.ether.society.core.math.SmoothMath.sigmoid(livestock, 1.0 * areaScale, 0.3 * areaScale))
                * (1.0 - org.ether.society.core.math.SmoothMath.sigmoid(kpc, 1500.0, 300.0));
        if (noDraftGate > 1e-4) {
            acc.dResourceCapital -= (float) (0.005 * noDraftGate * buffer.getResourceCapital()[i] * dtYears);
            if (capInstitutionalComplexity && buffer.getInstitutionalComplexity() != null
                    && buffer.getInstitutionalComplexity()[i] > 0.399f) {
                acc.dInstitutionalComplexity += (float) ((0.399f - buffer.getInstitutionalComplexity()[i]) * noDraftGate);
            }
        }

        if (oldWorldContactTriggered) {
            double naiveGate = 1.0 - org.ether.society.core.math.SmoothMath.sigmoid(livestock, 5.0 * areaScale, 1.5 * areaScale);
            if (naiveGate > 1e-4) {
                double survivalRate = Math.exp(-epidemicMortalityRate * 0.10 * naiveGate * dtYears);
                double newBiomass = Math.min(humanPopulation, Math.max(0.60 * areaScale, humanPopulation * survivalRate));
                acc.dHumanPopulation += (float) (newBiomass - humanPopulation);
            }
        }
    }

    @Override
    public void reset() {
        resetState();
    }

    /** Internal state: old world contact triggered (boolean). */
    private static boolean oldWorldContactTriggered = false;
    private static double epidemicMortalityRate = 0.90; // 90% virgin soil epidemic mortality upon contact

    /**
     * Resets mutable static state between scenario executions to guarantee isolation.
     */
    public static void resetState() {
        oldWorldContactTriggered = false;
        epidemicMortalityRate = 0.90;
    }

    /**
     * Is old world contact triggered.
     *
     * @return the resulting computation or state reference
     */
    public static boolean isOldWorldContactTriggered() { return oldWorldContactTriggered; }
    /**
     * Set old world contact triggered operation.
     * <p>
     * Executes operational logic for {@code AmerindianEcosystemEngine} within the Tier 2 cliodynamic and macroeconomic theoretical model.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     * @param contact the contact argument (boolean)
     */
    public static void setOldWorldContactTriggered(boolean contact) { oldWorldContactTriggered = contact; }

    /**
     * Get epidemic mortality rate.
     *
     * @return the resulting computation or state reference
     */
    public static double getEpidemicMortalityRate() { return epidemicMortalityRate; }
    /**
     * Set epidemic mortality rate operation.
     * <p>
     * Executes operational logic for {@code AmerindianEcosystemEngine} within the Tier 2 cliodynamic and macroeconomic theoretical model.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     * @param rate the rate argument (double)
     */
    public static void setEpidemicMortalityRate(double rate) { epidemicMortalityRate = Math.max(0.1, Math.min(0.99, rate)); }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}


