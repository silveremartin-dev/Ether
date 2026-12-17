/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.engine;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.model.Scenario;

import java.util.Locale;
import java.util.Set;

/**
 * Common operational contract for all planetary simulation engines across Tier 1 (biophysical
 * conservation laws) and Tier 2 (cliodynamic, macroeconomic, and historical scenario hypotheses).
 *
 * <p>Enforces zero static state leaks, standardized per-tick execution over continuous
 * Data-Oriented Design {@link WorldBuffer} primitive memory tensors, and deterministic resets.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public interface SimulationEngineModule {

    /** Wildcard taxon identifier indicating universal cross-taxa physical or collective validity. */
    String UNIVERSAL_TAXON = "*";

    /**
     * Unique alphanumeric identifier for this engine module, matching scenario engine state keys.
     *
     * @return unique engine identifier (e.g., {@code "KummelAyresExergyEngine"})
     */
    String id();

    /**
     * Human-readable title of this engine module.
     *
     * @return display title
     */
    String name();

    /**
     * Categorical classification tier of this simulation engine.
     *
     * @return {@link EngineTier#TIER_1_BIOPHYSICAL} or {@link EngineTier#TIER_2_CLIODYNAMIC}
     */
    EngineTier tier();

    /**
     * Returns the immutable set of organism taxon identifiers supported by this engine module.
     *
     * <p>Universal Stratum 1 biophysical kernels and Stratum 2 collective law operators return
     * {@code Set.of(UNIVERSAL_TAXON)}. Stratum 3 cultural/institutional engines explicitly declare
     * the taxa they govern (e.g. {@code Set.of("HOMO_SAPIENS")} or a custom user taxon list).</p>
     *
     * @return set of supported taxon identifiers, or {@code Set.of("*")} for cross-taxa universality
     */
    default Set<String> getSupportedTaxa() {
        return Set.of(UNIVERSAL_TAXON);
    }

    /**
     * Checks whether this engine module is applicable to the specified organism taxon identifier.
     *
     * @param taxonId modeled species identifier (null or blank defaults to {@code "HOMO_SAPIENS"})
     * @return {@code true} if the engine is universal or explicitly lists {@code taxonId}
     */
    default boolean supportsTaxon(String taxonId) {
        Set<String> supported = getSupportedTaxa();
        if (supported == null || supported.isEmpty() || supported.contains(UNIVERSAL_TAXON)) {
            return true;
        }
        String normalized = (taxonId == null || taxonId.isBlank())
                ? "HOMO_SAPIENS"
                : taxonId.trim().toUpperCase(Locale.ROOT);
        for (String candidate : supported) {
            if (UNIVERSAL_TAXON.equals(candidate) || normalized.equalsIgnoreCase(candidate)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines whether this engine is active for the specified scenario.
     *
     * @param scenario active scenario configuration, or {@code null}
     * @return {@code true} if this engine should participate in the current tick
     */
    boolean isEnabled(Scenario scenario);

    /**
     * Returns a human-readable tooltip or documentation of the scientific equations implemented by this engine.
     *
     * @return equations tooltip documentation
     */
    default String getEquationsTooltip() {
        return "";
    }

    /**
     * Returns the thematic or functional subcategory of this engine.
     *
     * @return engine category
     */
    default String getCategory() {
        return tier() != null ? tier().name() : "General";
    }

    /**
     * Optional temporal applicability guard for rare epoch-bounded custom engines.
     * Universal physical, biophysical, and general cliodynamic engines return {@code true}.
     *
     * @param currentYear current astronomical simulation year (negative = BCE, positive = CE)
     * @return {@code true} if this engine is applicable at {@code currentYear}
     */
    default boolean appliesAtYear(double currentYear) {
        return true;
    }

    /**
     * Optional spatial applicability guard for rare region-bounded custom engines.
     * Universal physical, biophysical, and general cliodynamic engines return {@code true}.
     *
     * @param buffer    contiguous world memory buffer
     * @param cellIndex slot index of the H3 cell
     * @return {@code true} if this engine is applicable to cell {@code cellIndex}
     */
    default boolean appliesToCell(WorldBuffer buffer, int cellIndex) {
        return true;
    }

    /**
     * Optional pre-tick preparation hook for computing global aggregates before fused cellular passes.
     *
     * @param buffer  contiguous world buffer
     * @param dtYears time step duration in Julian years
     */
    default void prepareTick(WorldBuffer buffer, double dtYears) {
        // Default no-op
    }

    /**
     * Executes one temporal simulation step over the data-oriented planetary buffers.
     *
     * @param buffer    data-oriented world memory buffer
     * @param dtYears   elapsed time step in Julian years
     * @param dtMonthly elapsed time step as a monthly fraction
     */
    void tick(WorldBuffer buffer, double dtYears, double dtMonthly);

    /**
     * Binds this engine's deterministic PRNG to the active scenario seed.
     * Stateless deterministic engines may ignore this hook.
     *
     * @param seed scenario base seed
     */
    default void setSeed(long seed) {
        // Default no-op for deterministic non-stochastic engines
    }

    /**
     * Resets all internal instance states, cumulative accumulators, and caches.
     * Guarantees zero cross-scenario state leakage.
     */
    void reset();

    /**
     * Determines whether this engine supports cell-local derivative accumulation
     * for single-pass Kernel Fusion over {@link WorldBuffer}.
     *
     * @return {@code true} if this engine implements {@link #accumulateCellularDerivatives}
     */
    default boolean supportsCellularDerivatives() {
        return false;
    }

    /**
     * Accumulates local derivative increments for a single cell slot during the fused DoD pass.
     *
     * @param buffer      contiguous world memory buffer
     * @param cellIndex   index of the cell in the contiguous buffer
     * @param dtYears     elapsed time step in Julian years
     * @param dtMonthly   elapsed time step as a monthly fraction
     * @param accumulator target derivative accumulator
     */
    default void accumulateCellularDerivatives(WorldBuffer buffer, int cellIndex, double dtYears, double dtMonthly, DerivativeAccumulator accumulator) {
        // Default no-op for non-cellular or whole-buffer stencil engines
    }
}
