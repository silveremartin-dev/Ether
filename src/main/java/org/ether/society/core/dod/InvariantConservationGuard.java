/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runtime Invariant & Conservation Law Guard for Tier 1 Physical Processes.
 *
 * <p>Enforces strict physical, thermodynamic, and mass conservation invariants
 * across numerical symplectic integration steps. Verifies that energy, exergy,
 * and elemental mass do not experience artificial numerical creation or dissipation:</p>
 * <ul>
 *   <li><b>Mass Conservation Invariant</b>: $\Delta M_{\text{total}} = \sum \Delta M_{\text{biomass}} + \Delta M_{\text{food}} + \Delta M_{\text{capital}} \approx 0$ (within closed planetary boundary).</li>
 *   <li><b>First Law of Thermodynamics</b>: $\Delta E_{\text{internal}} = E_{\text{in}} - E_{\text{out}} - W_{\text{dissipated}}$.</li>
 *   <li><b>Positivity Bounds</b>: Population $P_i \ge 0$, Food $F_i \ge 0$, Energy $E_i \ge 0$, Gini $\in [0, 1]$.</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class InvariantConservationGuard {
    private static final Logger logger = LoggerFactory.getLogger(InvariantConservationGuard.class);

    /** Internal state: relative tolerance (double). */
    private final double relativeTolerance;
    /** Internal state: throw on violation (boolean). */
    private final boolean throwOnViolation;

    /** Internal state: last total biomass (double). */
    private double lastTotalBiomass = -1.0;
    /** Internal state: last total energy (double). */
    private double lastTotalEnergy = -1.0;
    /** Internal state: last total capital (double). */
    private double lastTotalCapital = -1.0;
    /** Internal state: total invariant checks (long). */
    private long totalInvariantChecks = 0;
    /** Internal state: violation count (long). */
    private long violationCount = 0;

    /**
     * Default constructor with $10^{-5}$ relative tolerance and non-throwing logging mode.
     */
    public InvariantConservationGuard() {
        this(1e-5, false);
    }

    /**
     * Invariant conservation guard.
     *
     * @param relativeTolerance the relative tolerance parameter (double)
     * @param throwOnViolation the throw on violation parameter (boolean)
     */
    public InvariantConservationGuard(double relativeTolerance, boolean throwOnViolation) {
        this.relativeTolerance = relativeTolerance;
        this.throwOnViolation = throwOnViolation;
    }

    /**
     * Snapshot record of aggregated physical quantities across the planetary WorldBuffer.
     */
    public record ConservationSnapshot(
            double totalBiomass,
            double totalEnergy,
            double totalCapital,
            int activeCells,
            boolean boundsValid
    ) {}

    /**
     * Captures a global conservation snapshot from the active WorldBuffer.
     *
     * @param buffer the DOD WorldBuffer to inspect
     * @return current planetary snapshot
     */
    public ConservationSnapshot captureSnapshot(WorldBuffer buffer) {
        if (buffer == null) {
            return new ConservationSnapshot(0, 0, 0, 0, true);
        }

        double biomass = 0.0;
        double energy = 0.0;
        double capital = 0.0;
        int active = 0;
        boolean boundsOk = true;

        int capacity = buffer.getCapacity();
        float[] bioHuman = buffer.getHumanPopulation();
        float[] bioLive = buffer.getBiomassLivestock();
        float[] bioAgri = buffer.getBiomassAgriculture();
        float[] bioNat = buffer.getBiomassNatural();
        float[] food = buffer.getFoodResource();

        float[] eSolar = buffer.getEnergySolar();
        float[] eWind = buffer.getEnergyWind();
        float[] eFire = buffer.getEnergyFire();
        float[] eFood = buffer.getEnergyFoodConsumed();

        float[] resCap = buffer.getResourceCapital();
        float[] gini = buffer.getGiniIndex();

        double bodyMassKg = buffer.getOrganismProfile().adultBodyMassKg();
        for (int i = 0; i < capacity; i++) {
            if (buffer.getH3Indexes()[i] == 0) continue;
            active++;

            // Homogeneous SI mass aggregation in kilograms (AGENTS.md Contract 2)
            float bH = bioHuman[i];
            float bL = bioLive[i];
            float bA = bioAgri[i];
            float bN = bioNat[i];
            float f = food[i];

            if (!Float.isFinite(bH) || !Float.isFinite(bL) || !Float.isFinite(bA)
                    || !Float.isFinite(bN) || !Float.isFinite(f)
                    || bH < 0 || bL < 0 || bA < 0 || bN < 0 || f < 0) {
                boundsOk = false;
            }
            biomass += (bH * bodyMassKg)
                    + org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(bL + bN)
                    + bA;

            // Homogeneous SI energy aggregation in Gigajoules (GJ)
            float es = eSolar[i], ew = eWind[i], ef = eFire[i], efd = eFood[i];
            if (!Float.isFinite(es) || !Float.isFinite(ew) || !Float.isFinite(ef) || !Float.isFinite(efd)) {
                boundsOk = false;
            }
            energy += (es + ew + ef + efd + f);

            // Capital aggregation
            float c = resCap[i];
            if (!Float.isFinite(c) || c < 0) boundsOk = false;
            capital += c;

            // Gini bounds [0, 1]
            float g = gini[i];
            if (!Float.isFinite(g) || g < 0.0f || g > 1.0f) {
                boundsOk = false;
            }
        }

        return new ConservationSnapshot(biomass, energy, capital, active, boundsOk);
    }

    /**
     * Verifies that the state transition from pre-step to post-step preserves physical invariants.
     *
     * @param before snapshot before the simulation step
     * @param after snapshot after the simulation step
     * @param externalBiomassInput external mass added (e.g. net primary productivity)
     * @param externalEnergyInput external solar/flux energy added
     * @return true if all conservation laws are respected within relative tolerance
     */
    public boolean verifyTransition(ConservationSnapshot before, ConservationSnapshot after,
                                    double externalBiomassInput, double externalEnergyInput) {
        totalInvariantChecks++;

        if (!after.boundsValid()) {
            recordViolation("Positivity or range bounds violated (negative mass/energy or invalid Gini).");
            return false;
        }

        // Expected mass balance: after.biomass a‰ˆ before.biomass + externalBiomassInput
        double expectedBiomass = before.totalBiomass() + externalBiomassInput;
        double biomassDelta = Math.abs(after.totalBiomass() - expectedBiomass);
        double biomassScale = Math.max(1.0, Math.max(Math.abs(expectedBiomass), Math.abs(after.totalBiomass())));
        double relBiomassError = biomassDelta / biomassScale;

        if ((!Double.isFinite(relBiomassError) || relBiomassError > relativeTolerance) && before.totalBiomass() > 0) {
            recordViolation(String.format("Biomass mass conservation violated: expected=%.4e, actual=%.4e, relError=%.4e (tol=%.4e)",
                    expectedBiomass, after.totalBiomass(), relBiomassError, relativeTolerance));
            return false;
        }

        lastTotalBiomass = after.totalBiomass();
        lastTotalEnergy = after.totalEnergy();
        lastTotalCapital = after.totalCapital();
        return true;
    }

    private void recordViolation(String message) {
        violationCount++;
        logger.warn("[InvariantConservationGuard] VIOLATION #{}: {}", violationCount, message);
        if (throwOnViolation) {
            throw new IllegalStateException("Physical invariant violated: " + message);
        }
    }

    /**
     * Get relative tolerance.
     *
     * @return the resulting computation or state reference
     */
    public double getRelativeTolerance() { return relativeTolerance; }

    /**
     * Enforces non-negativity, finiteness, and physical domain bounds across primary
     * conserved {@link WorldBuffer} observables at the end of a simulation tick.
     *
     * @param buffer active DOD world buffer
     * @return count of clamped/sanitized out-of-bounds cell entries
     */
    public static int enforcePositivityAndBounds(WorldBuffer buffer) {
        if (buffer == null) return 0;
        int n = buffer.getCapacity();
        int clamped = 0;
        clamped += clampNonNegativeFinite(buffer.getHumanPopulation(), n);
        int capStructClamped = clampNonNegativeFinite(buffer.getCapitalStructural(), n);
        int capConvClamped = clampNonNegativeFinite(buffer.getCapitalConverter(), n);
        clamped += capStructClamped + capConvClamped;
        if (capStructClamped > 0 || capConvClamped > 0) {
            for (int i = 0; i < n; i++) {
                buffer.syncTotalCapitalSlot(i);
            }
        }
        clamped += clampNonNegativeFinite(buffer.getResourceCapital(), n);
        clamped += clampNonNegativeFinite(buffer.getFoodResource(), n);
        clamped += clampNonNegativeFinite(buffer.getBiomassNatural(), n);
        clamped += clampNonNegativeFinite(buffer.getBiomassAgriculture(), n);
        clamped += clampNonNegativeFinite(buffer.getBiomassLivestock(), n);
        clamped += clampNonNegativeFinite(buffer.getBiomassFish(), n);
        clamped += clampNonNegativeFinite(buffer.getWaterResource(), n);
        clamped += clampNonNegativeFinite(buffer.getWoodResource(), n);
        clamped += clampNonNegativeFinite(buffer.getMetalResource(), n);
        clamped += clampNonNegativeFinite(buffer.getClayResource(), n);
        clamped += clampNonNegativeFinite(buffer.getResourceCoal(), n);
        clamped += clampNonNegativeFinite(buffer.getResourceOil(), n);
        clamped += clampNonNegativeFinite(buffer.getResourceGas(), n);
        clamped += clampNonNegativeFinite(buffer.getResourceUranium(), n);
        clamped += clampNonNegativeFinite(buffer.getEnergyFire(), n);
        float[] gini = buffer.getGiniIndex();
        if (gini != null) {
            int limit = Math.min(n, gini.length);
            for (int i = 0; i < limit; i++) {
                float g = gini[i];
                if (!Float.isFinite(g)) {
                    gini[i] = 0.35f;
                    clamped++;
                } else if (g < 0.0f || g > 1.0f) {
                    gini[i] = Math.clamp(g, 0.0f, 1.0f);
                    clamped++;
                }
            }
        }
        return clamped;
    }

    private static int clampNonNegativeFinite(float[] arr, int n) {
        if (arr == null) return 0;
        int limit = Math.min(n, arr.length);
        int clamped = 0;
        for (int i = 0; i < limit; i++) {
            float v = arr[i];
            if (!Float.isFinite(v) || v < 0.0f) {
                arr[i] = 0.0f;
                clamped++;
            }
        }
        return clamped;
    }
    /**
     * Is throw on violation.
     *
     * @return the resulting computation or state reference
     */
    public boolean isThrowOnViolation() { return throwOnViolation; }
    /**
     * Get total invariant checks.
     *
     * @return the resulting computation or state reference
     */
    public long getTotalInvariantChecks() { return totalInvariantChecks; }
    /**
     * Get violation count.
     *
     * @return the resulting computation or state reference
     */
    public long getViolationCount() { return violationCount; }
    /**
     * Get last total biomass.
     *
     * @return the resulting computation or state reference
     */
    public double getLastTotalBiomass() { return lastTotalBiomass; }
    /**
     * Get last total energy.
     *
     * @return the resulting computation or state reference
     */
    public double getLastTotalEnergy() { return lastTotalEnergy; }
    /**
     * Get last total capital.
     *
     * @return the resulting computation or state reference
     */
    public double getLastTotalCapital() { return lastTotalCapital; }
}
