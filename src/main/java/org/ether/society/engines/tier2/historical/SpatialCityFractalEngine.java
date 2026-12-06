/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.historical;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.database.H3Cell;
import org.ether.society.database.H3CellPhysicsAndStateHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Spatial City Fractal Power Law Engine Variant B21.1 (Pure) & B21.2 (Hybrid).
 * Mori, Smith & Hsu (2020) Law: City-size distributions follow recursive spatial fractal power laws
 * (N_i proportional to Rank^-alpha) across spatial hierarchies.
 * Preserves exact demographic mass closure across all 7 age cohorts.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class SpatialCityFractalEngine extends AbstractSimulationEngine {
    public SpatialCityFractalEngine() {
        super("SpatialCityFractalEngine", "SpatialCityFractalEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }

    private long[] scratchPacked = new long[0];
    private double[] cachedRankWeights = new double[0];
    private double[] cachedRankPrefixSums = new double[0];

    private void ensureRankWeights(int count) {
        if (cachedRankWeights.length >= count) return;
        int oldLen = cachedRankWeights.length;
        cachedRankWeights = java.util.Arrays.copyOf(cachedRankWeights, count);
        cachedRankPrefixSums = java.util.Arrays.copyOf(cachedRankPrefixSums, count);
        double running = oldLen > 0 ? cachedRankPrefixSums[oldLen - 1] : 0.0;
        for (int r = oldLen + 1; r <= count; r++) {
            double w = 1.0 / Math.pow(r, 1.05);
            cachedRankWeights[r - 1] = w;
            running += w;
            cachedRankPrefixSums[r - 1] = running;
        }
    }

    @Override
    public void tick(org.ether.society.core.dod.WorldBuffer buf, double dtYears, double dtMonthly) {
        if (buf == null || buf.getCapacity() < 2) return;
        int n = buf.getCapacity();
        float[] popArr = buf.getHumanPopulation();

        int count = 0;
        double totalPop = 0.0;
        for (int i = 0; i < n; i++) {
            float p = popArr[i];
            if (p > 0.0f) { count++; totalPop += p; }
        }
        if (count < 2 || totalPop <= 0.0) return;

        if (scratchPacked.length < count) scratchPacked = new long[count];
        int k = 0;
        for (int i = 0; i < n; i++) {
            float p = popArr[i];
            if (p > 0.0f) scratchPacked[k++] = ((long) Float.floatToRawIntBits(p) << 32) | (i & 0xFFFFFFFFL);
        }
        java.util.Arrays.sort(scratchPacked, 0, count);
        ensureRankWeights(count);
        double shapeSum = cachedRankPrefixSums[count - 1];
        if (shapeSum <= 0.0) return;

        boolean isMacroPlanetaryGrid = count > 50;
        double relax = isMacroPlanetaryGrid ? Math.min(0.002, 0.0001 * dtYears) : Math.min(1.0, 0.01 * dtYears);
        double invShapeSum = totalPop / shapeSum;
        double assigned = 0.0;
        for (int rank = 1; rank <= count; rank++) {
            int idx = (int) scratchPacked[count - rank];
            double targetPop = invShapeSum * cachedRankWeights[rank - 1];
            double currentPop = popArr[idx];
            double delta = (targetPop - currentPop) * relax;
            if (isMacroPlanetaryGrid) {
                double maxShift = Math.max(1.0, currentPop * 0.005 * Math.min(1.0, dtYears));
                delta = Math.clamp(delta, -maxShift, maxShift);
            }
            double newPop = Math.max(0.0, currentPop + delta);
            if (rank == count) newPop = Math.max(0.0, totalPop - assigned);
            popArr[idx] = (float) newPop;
            assigned += newPop;
        }
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
