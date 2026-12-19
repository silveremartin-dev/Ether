/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;

/**
 * Stateless Physical Conservation Law Guard Module.
 *
 * <p>Per {@code AGENTS.md §7.3}, mutable static god-mode multipliers are strictly forbidden;
 * physical invariants are governed exclusively by conserved {@link WorldBuffer} state and
 * {@link org.ether.society.model.OrganismBiophysicalProfile}.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.9
 */
public class PhysicalLawEngine extends AbstractSimulationEngine {

    public PhysicalLawEngine() {
        super("PhysicalLawEngine", "PhysicalLawEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    @Override
    public void reset() {
        // Stateless module (zero mutable static state per AGENTS.md §7.3)
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        // Pure conservation identity: no exogenous god-mode perturbation
    }
}
