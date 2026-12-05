/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.engine;

/**
 * Three-stratum categorical classification of planetary simulation modules:
 * <ol>
 *   <li>{@link #TIER_1_BIOPHYSICAL}: Stratum 1 — Universal physical, geophysical, chemical, and bioenergetic conservation laws (Kernels).</li>
 *   <li>{@link #TIER_2_COLLECTIVE_LAWS}: Stratum 2 — Universal cross-taxa collective-system operators (Cooperation, Information, Exergy-Capital, Constructal Flux, Collective Ecology).</li>
 *   <li>{@link #TIER_2_CLIODYNAMIC}: Stratum 3 — Context-specific human sociological, institutional, and historical modulators (Engines).</li>
 * </ol>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public enum EngineTier {
    /**
     * Stratum 1: Invariant biophysical, chemical, and thermodynamic conservation laws.
     * Always enabled by default, toggleable for scientific falsification and ablation studies.
     */
    TIER_1_BIOPHYSICAL,

    /**
     * Stratum 2: Universal cross-taxa collective-system operators expressed in dimensionless
     * biological/physical ratios (\(\Pi_P, \Pi_K, \Pi_I\)). Enabled by default across all epochs
     * and species profiles; toggleable for ablation studies.
     */
    TIER_2_COLLECTIVE_LAWS,

    /**
     * Stratum 3: Pluggable human historical, cliodynamic, macroeconomic, and institutional modulators.
     * Selectable per scenario via UI toggles and preset matrices.
     */
    TIER_2_CLIODYNAMIC;

    /**
     * Returns {@code true} if modules in this stratum represent universal laws enabled by default
     * unless explicitly disabled for ablation studies.
     *
     * @return {@code true} for Stratum 1 (Biophysical) and Stratum 2 (Collective Laws)
     */
    public boolean isUniversalDefaultEnabled() {
        return this == TIER_1_BIOPHYSICAL || this == TIER_2_COLLECTIVE_LAWS;
    }
}
