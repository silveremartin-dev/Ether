/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core;

/**
 * Quantized Multi-Scale Adaptive Time Step Controller for long-horizon planetary simulations
 * (e.g. \(-100\,000\,\text{BP} \to \text{Modernity}\)) with automatic catastrophe zoom-in.
 *
 * <p>Never produces arbitrary fractional durations (such as 24 or 27 days); strictly quantizes
 * \(\Delta t\) onto clean astronomical calendar rungs:
 * {@code 1 week, 1 month, 1 quarter (3 months), 1 year, 5 years, 10 years, 25 years}.</p>
 *
 * <p>Whenever a catastrophic event fires (epidemic, volcanic winter, war, megadrought) or
 * relative state-change rates spike, \(\Delta t\) snaps immediately down to {@code 1 month}
 * (or {@code 1 week} for extreme shocks) so transient dynamics are resolved at full fidelity
 * without sacrificing scientific accuracy for wall-clock speed.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public final class AdaptiveTimeStepController {

    /** Clean quantized astronomical calendar rungs (in Julian days). */
    public static final double[] QUANTIZED_RUNGS_DAYS = {
        1.0,              // 0: 1 day (extreme acute shock / fast epidemic wave zoom-in)
        7.0,              // 1: 1 week (severe catastrophe zoom-in)
        30.4375,          // 2: 1 synodic month (standard historical / catastrophe default)
        91.3125,          // 3: 1 quarter (3 months)
        365.25,           // 4: 1 Julian year
        365.25 * 5.0,     // 5: 5 years
        365.25 * 10.0,    // 6: 10 years
        365.25 * 25.0     // 7: 25 years (slow Pleistocene drift ceiling)
    };

    private boolean enabled = false;
    private int currentRungIndex = 2; // Default 1 month
    private int minRungIndex = 0;     // 1 day
    private int maxRungIndex = 7;     // 25 years
    private int calmTicksSinceStepUp = 0;

    /** @return {@code true} if quantized adaptive time stepping is active */
    public boolean isEnabled() {
        return enabled;
    }

    /** @param enabled enables or disables adaptive stepping (when false, fixed step fallback is used) */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** @param minRung minimum rung index in {@code [0..6]} @param maxRung maximum rung index in {@code [0..6]} */
    public void setRungBounds(int minRung, int maxRung) {
        this.minRungIndex = Math.clamp(minRung, 0, QUANTIZED_RUNGS_DAYS.length - 1);
        this.maxRungIndex = Math.clamp(maxRung, this.minRungIndex, QUANTIZED_RUNGS_DAYS.length - 1);
        this.currentRungIndex = Math.clamp(this.currentRungIndex, this.minRungIndex, this.maxRungIndex);
    }

    /** @return current canonical quantized {@link SimulationTimeStep} */
    public SimulationTimeStep getCurrentTimeStep() {
        return SimulationTimeStep.ofDays(QUANTIZED_RUNGS_DAYS[currentRungIndex]);
    }

    /**
     * Evaluates the next quantized {@link SimulationTimeStep} based on catastrophic event flags
     * and observed annualized relative rates of change.
     *
     * @param catastropheActive      {@code true} if a catastrophic historical/physical event is active
     * @param annualPopRelRate       \(|\dot{N}/N|\) in \(\text{yr}^{-1}\)
     * @param annualCapitalRelRate   \(|\dot{K}/K|\) in \(\text{yr}^{-1}\)
     * @param annualInfoRelRate      \(|\dot{I}/I|\) in \(\text{yr}^{-1}\)
     * @return next quantized {@link SimulationTimeStep}
     */
    public SimulationTimeStep evaluateNextStep(
            boolean catastropheActive,
            double annualPopRelRate,
            double annualCapitalRelRate,
            double annualInfoRelRate) {
        if (!enabled) {
            return getCurrentTimeStep();
        }
        double maxRate = Math.max(annualPopRelRate, Math.max(annualCapitalRelRate * 0.5, annualInfoRelRate * 0.5));

        // 1. Immediate catastrophe / rapid-transition zoom-in ("arrêt sur image"):
        // 1 day for acute extreme shock (>50%/yr), 1 week for severe shock (>20%/yr), 1 month for standard catastrophe
        if (catastropheActive || maxRate > 0.08) {
            int target = (maxRate > 0.50) ? 0 : (maxRate > 0.20 ? 1 : 2);
            currentRungIndex = Math.clamp(Math.min(currentRungIndex, target), minRungIndex, maxRungIndex);
            calmTicksSinceStepUp = 0;
            return getCurrentTimeStep();
        }

        // 2. Rate-driven refinement: keep relative state change per tick <= 4%
        double currentDtYr = QUANTIZED_RUNGS_DAYS[currentRungIndex] / 365.25;
        if (maxRate * currentDtYr > 0.045 && currentRungIndex > minRungIndex) {
            currentRungIndex--;
            calmTicksSinceStepUp = 0;
            return getCurrentTimeStep();
        }

        // 3. Gradual step-up when dynamics remain calm for >= 6 consecutive ticks
        if (currentRungIndex < maxRungIndex) {
            double nextDtYr = QUANTIZED_RUNGS_DAYS[currentRungIndex + 1] / 365.25;
            if (maxRate * nextDtYr < 0.025) {
                calmTicksSinceStepUp++;
                if (calmTicksSinceStepUp >= 6) {
                    currentRungIndex++;
                    calmTicksSinceStepUp = 0;
                }
            } else {
                calmTicksSinceStepUp = 0;
            }
        }
        return getCurrentTimeStep();
    }
}
