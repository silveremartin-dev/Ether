/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.core.metrics;

/**
 * Lightweight, zero-per-tick-allocation cause-of-death telemetry ledger attached to
 * {@link org.ether.society.core.dod.WorldBuffer}.
 *
 * <p>Partitions cumulative demographic mortality into five orthogonal causal channels:
 * <ol>
 *   <li><b>Natural / Senescence:</b> Baseline age-structured mortality.</li>
 *   <li><b>Famine / Caloric Deficit:</b> Endogenous starvation and acute nutritional stress.</li>
 *   <li><b>Epidemic / Pathogen:</b> SEIR metapopulation infectious disease mortality.</li>
 *   <li><b>Warfare &amp; Collateral:</b> Interstate military combat and civilian collateral casualties.</li>
 *   <li><b>Civil Strife &amp; State Coercion:</b> State breakdown, internal conflict, and democide/purges.</li>
 * </ol></p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class MortalityCauseLedger {

    /**
     * Immutable point-in-time snapshot of cumulative mortality counts by cause [persons].
     *
     * @param naturalBaselineDeaths          age / baseline mortality
     * @param famineCaloricDeaths            caloric / starvation mortality
     * @param epidemicSeirDeaths             pathogen / SEIR mortality
     * @param warfareCollateralDeaths        interstate combat and civilian collateral deaths
     * @param civilStrifeStateCoercionDeaths civil strife, state breakdown, and state coercion / democide deaths
     */
    public record Snapshot(
            double naturalBaselineDeaths,
            double famineCaloricDeaths,
            double epidemicSeirDeaths,
            double warfareCollateralDeaths,
            double civilStrifeStateCoercionDeaths) {

        /** @return sum of all recorded deaths across all five causal channels [persons] */
        public double totalRecordedDeaths() {
            return naturalBaselineDeaths + famineCaloricDeaths + epidemicSeirDeaths
                    + warfareCollateralDeaths + civilStrifeStateCoercionDeaths;
        }
    }

    private double naturalBaselineDeaths;
    private double famineCaloricDeaths;
    private double epidemicSeirDeaths;
    private double warfareCollateralDeaths;
    private double civilStrifeStateCoercionDeaths;

    /** Resets all cumulative mortality counters to zero (called on scenario reset). */
    public synchronized void reset() {
        naturalBaselineDeaths = 0.0;
        famineCaloricDeaths = 0.0;
        epidemicSeirDeaths = 0.0;
        warfareCollateralDeaths = 0.0;
        civilStrifeStateCoercionDeaths = 0.0;
    }

    public synchronized void recordNaturalBaselineDeaths(double deaths) {
        if (deaths > 0.0 && Double.isFinite(deaths)) naturalBaselineDeaths += deaths;
    }

    public synchronized void recordFamineCaloricDeaths(double deaths) {
        if (deaths > 0.0 && Double.isFinite(deaths)) famineCaloricDeaths += deaths;
    }

    public synchronized void recordEpidemicSeirDeaths(double deaths) {
        if (deaths > 0.0 && Double.isFinite(deaths)) epidemicSeirDeaths += deaths;
    }

    public synchronized void recordWarfareCollateralDeaths(double deaths) {
        if (deaths > 0.0 && Double.isFinite(deaths)) warfareCollateralDeaths += deaths;
    }

    public synchronized void recordCivilStrifeStateCoercionDeaths(double deaths) {
        if (deaths > 0.0 && Double.isFinite(deaths)) civilStrifeStateCoercionDeaths += deaths;
    }

    /** @return immutable snapshot of cumulative deaths by cause */
    public synchronized Snapshot snapshot() {
        return new Snapshot(
                naturalBaselineDeaths,
                famineCaloricDeaths,
                epidemicSeirDeaths,
                warfareCollateralDeaths,
                civilStrifeStateCoercionDeaths);
    }
}
