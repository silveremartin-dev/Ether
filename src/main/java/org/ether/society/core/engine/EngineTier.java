/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.engine;

/**
 * Two-tier categorical classification of planetary simulation modules:
 * <ol>
 *   <li>{@link #TIER_1_BIOPHYSICAL}: Universal physical, geophysical, chemical, ecological, and cross-taxa biophysical conservation laws.</li>
 *   <li>{@link #TIER_2_CLIODYNAMIC}: Pluggable cultural, institutional, off-Earth ISRU, and \(H_0/H_1\) debate engines.</li>
 * </ol>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public enum EngineTier {
    /**
     * Tier 1: Invariant physical, geophysical, ecological, and cross-taxa biophysical laws.
     * Always enabled by default across all epochs and species profiles; toggleable for ablation studies.
     */
    TIER_1_BIOPHYSICAL,

    /**
     * Tier 2: Pluggable human cultural, cliodynamic, macroeconomic, and institutional modulators.
     * Selectable per scenario via UI toggles and preset matrices.
     */
    TIER_2_CLIODYNAMIC;

    /**
     * Returns {@code true} if modules in this tier represent universal laws enabled by default
     * unless explicitly disabled for ablation studies.
     *
     * @return {@code true} for {@link #TIER_1_BIOPHYSICAL}
     */
    public boolean isUniversalDefaultEnabled() {
        return this == TIER_1_BIOPHYSICAL;
    }
}
