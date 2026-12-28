/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.events.ActiveEvent;

import java.util.List;
import java.util.Locale;

/**
 * Quantized Multi-Scale Adaptive Time Step Controller for long-horizon planetary simulations
 * (e.g. \(-100\,000\,\text{BP} \to \text{Modernity}\)) with severity-aware catastrophe zoom-in,
 * hysteresis anti-oscillation hold, and scheduled-event pre-braking.
 *
 * <p>Never produces arbitrary fractional durations (such as 24 or 27 days); strictly quantizes
 * \(\Delta t\) onto clean astronomical calendar rungs:
 * {@code 1 day, 1 week, 1 month, 1 quarter (3 months), 1 year, 5 years, 10 years, 25 years}.</p>
 *
 * <p>Minor/frequent local events (local floods, chronicles, achievements) do <b>not</b> trigger
 * forced zoom-ins; only systemic shocks (epidemics/pandemics, nuclear/meteor/supervolcano cataclysms,
 * major wars/crises) or rapid physical state derivatives (\(|\dot{N}/N|\), \(|\dot{K}/K|\),
 * \(|\dot{I}/I|\)) refine \(\Delta t\), always erring on the finer side for acute transients.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.1.0
 */
public final class AdaptiveTimeStepController {

    /** Clean quantized astronomical calendar rungs (in Julian days). */
    public static final double[] QUANTIZED_RUNGS_DAYS = {
        1.0,              // 0: 1 day (extreme cataclysm / acute epidemic wave zoom-in)
        7.0,              // 1: 1 week (major crisis / severe shock zoom-in)
        30.4375,          // 2: 1 synodic month (standard historical / moderate crisis default)
        91.3125,          // 3: 1 quarter (3 months)
        365.25,           // 4: 1 Julian year
        365.25 * 5.0,     // 5: 5 years
        365.25 * 10.0,    // 6: 10 years
        365.25 * 25.0     // 7: 25 years (slow Pleistocene drift ceiling)
    };

    /**
     * Physical shock severity tier governing forced time-step refinement.
     */
    public enum ShockSeverity {
        /** Frequent/local/chronicle events: no forced zoom-in; purely derivative-driven. */
        NONE(-1, 0),
        /** Major systemic crisis (major war, famine, volcano/tsunami/cyclone mag >= 7.0): zoom to 1 week. */
        MAJOR_CRISIS(1, 6),
        /** Acute epidemic or pandemic (SEIR transmission wave): zoom to 1 day. */
        ACUTE_EPIDEMIC(0, 10),
        /** Extreme planetary cataclysm (nuclear, meteor/asteroid, supervolcano mag >= 8.0): zoom to 1 day. */
        EXTREME_CATACLYSM(0, 10);

        private final int targetRungIndex;
        private final int hysteresisHoldTicks;

        ShockSeverity(int targetRungIndex, int hysteresisHoldTicks) {
            this.targetRungIndex = targetRungIndex;
            this.hysteresisHoldTicks = hysteresisHoldTicks;
        }

        /** @return target rung index to snap down to, or {@code -1} if no forced snap applies */
        public int getTargetRungIndex() {
            return targetRungIndex;
        }

        /** @return minimum calm ticks held before stepping back up */
        public int getHysteresisHoldTicks() {
            return hysteresisHoldTicks;
        }
    }

    private boolean enabled = false;
    private int currentRungIndex = 2; // Default 1 month
    private int minRungIndex = 0;     // 1 day
    private int maxRungIndex = 7;     // 25 years
    private int calmTicksSinceStepUp = 0;
    private int holdTicksRemaining = 0;

    /** @return {@code true} if quantized adaptive time stepping is active */
    public boolean isEnabled() {
        return enabled;
    }

    /** @param enabled enables or disables adaptive stepping (when false, fixed step fallback is used) */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** @param minRung minimum rung index in {@code [0..7]} @param maxRung maximum rung index in {@code [0..7]} */
    public void setRungBounds(int minRung, int maxRung) {
        this.minRungIndex = Math.clamp(minRung, 0, QUANTIZED_RUNGS_DAYS.length - 1);
        this.maxRungIndex = Math.clamp(maxRung, this.minRungIndex, QUANTIZED_RUNGS_DAYS.length - 1);
        this.currentRungIndex = Math.clamp(this.currentRungIndex, this.minRungIndex, this.maxRungIndex);
    }

    /** @return current canonical quantized {@link SimulationTimeStep} */
    public SimulationTimeStep getCurrentTimeStep() {
        return SimulationTimeStep.ofDays(QUANTIZED_RUNGS_DAYS[currentRungIndex]);
    }

    /** @return current quantized rung index in {@code [0..7]} */
    public int getCurrentRungIndex() {
        return currentRungIndex;
    }

    /**
     * Classifies a single {@link ActiveEvent} into a {@link ShockSeverity} tier.
     * Frequent local disasters (magnitude &lt; 7.0), achievements, and chronicle notes return {@link ShockSeverity#NONE}.
     *
     * @param event active event to classify (nullable)
     * @return resolved {@link ShockSeverity}
     */
    public static ShockSeverity classifyEventSeverity(ActiveEvent event) {
        if (event == null) {
            return ShockSeverity.NONE;
        }
        String type = event.getType() != null ? event.getType().toUpperCase(Locale.ROOT) : "";
        double mag = event.getMagnitude();

        // Non-catastrophic chronicle, achievement, and routine leader/ecological notes never force zoom-in
        if (type.contains("ACHIEVEMENT") || type.contains("CHRONICLE") || type.contains("HISTORICAL") || type.equals("GENERIC")) {
            return ShockSeverity.NONE;
        }
        // Multi-decade / centennial / millennial climate regime shifts (e.g., Younger Dryas, 8.2 ka, 4.2 ka BP)
        // must never force 1-day or 1-week zoom-in (which would stall deep-time runs for 36,500+ daily ticks).
        if (event.getDurationDays() >= 3650.0 && (type.contains("CLIMATE") || type.contains("DROUGHT") || type.contains("ARID"))) {
            return ShockSeverity.NONE;
        }
        if (type.contains("NUCLEAR") || type.contains("METEOR") || type.contains("ASTEROID")
                || type.contains("SUPER_VOLCANO") || type.contains("SUPERVOLCANO")) {
            return ShockSeverity.EXTREME_CATACLYSM;
        }
        if (type.contains("PANDEMIC") || type.contains("PLAGUE") || type.contains("EPIDEMIC")) {
            return ShockSeverity.ACUTE_EPIDEMIC;
        }
        if (mag >= 8.0) {
            return ShockSeverity.EXTREME_CATACLYSM;
        }
        if (type.contains("WAR") || type.contains("VOLCANO") || type.contains("TSUNAMI")
                || type.contains("CYCLONE") || type.contains("FAMINE") || type.contains("COLLAPSE")) {
            if (mag >= 7.0) {
                return ShockSeverity.MAJOR_CRISIS;
            }
        }
        if (mag >= 7.5) {
            return ShockSeverity.MAJOR_CRISIS;
        }
        return ShockSeverity.NONE;
    }

    /**
     * Resolves the highest {@link ShockSeverity} across a batch of newly fired events.
     *
     * @param events list of newly fired {@link ActiveEvent} instances
     * @return maximum severity observed, or {@link ShockSeverity#NONE}
     */
    public static ShockSeverity resolveMaxSeverity(List<ActiveEvent> events) {
        ShockSeverity max = ShockSeverity.NONE;
        if (events == null || events.isEmpty()) {
            return max;
        }
        for (ActiveEvent ev : events) {
            ShockSeverity s = classifyEventSeverity(ev);
            if (s.ordinal() > max.ordinal()) {
                max = s;
            }
        }
        return max;
    }

    /**
     * Backward-compatible evaluation entry point.
     *
     * @param catastropheActive    {@code true} if a major catastrophe is active
     * @param annualPopRelRate     \(|\dot{N}/N|\) in \(\text{yr}^{-1}\)
     * @param annualCapitalRelRate \(|\dot{K}/K|\) in \(\text{yr}^{-1}\)
     * @param annualInfoRelRate    \(|\dot{I}/I|\) in \(\text{yr}^{-1}\)
     * @return next quantized {@link SimulationTimeStep}
     */
    public SimulationTimeStep evaluateNextStep(
            boolean catastropheActive,
            double annualPopRelRate,
            double annualCapitalRelRate,
            double annualInfoRelRate) {
        ShockSeverity severity = catastropheActive ? ShockSeverity.MAJOR_CRISIS : ShockSeverity.NONE;
        return evaluateNextStep(severity, Double.POSITIVE_INFINITY, annualPopRelRate, annualCapitalRelRate, annualInfoRelRate);
    }

    /**
     * Evaluates the next quantized {@link SimulationTimeStep} using severity-aware shock zoom-in,
     * scheduled-event pre-braking, derivative-driven refinement, and hysteresis anti-oscillation hold.
     *
     * @param shockSeverity         highest physical shock severity observed on the current tick
     * @param yearsToNextMajorEvent years remaining until the next scheduled major scenario event ({@code <= 0} or {@code +Inf} if none)
     * @param annualPopRelRate      \(|\dot{N}/N|\) in \(\text{yr}^{-1}\)
     * @param annualCapitalRelRate  \(|\dot{K}/K|\) in \(\text{yr}^{-1}\)
     * @param annualInfoRelRate     \(|\dot{I}/I|\) in \(\text{yr}^{-1}\)
     * @return next quantized {@link SimulationTimeStep}
     */
    public SimulationTimeStep evaluateNextStep(
            ShockSeverity shockSeverity,
            double yearsToNextMajorEvent,
            double annualPopRelRate,
            double annualCapitalRelRate,
            double annualInfoRelRate) {
        if (!enabled) {
            return getCurrentTimeStep();
        }
        ShockSeverity sev = (shockSeverity != null) ? shockSeverity : ShockSeverity.NONE;
        double maxRate = Math.max(annualPopRelRate, Math.max(annualCapitalRelRate * 0.5, annualInfoRelRate * 0.5));

        // 1. Severity-aware immediate zoom-in (always errs on the finer side for acute transients)
        if (sev != ShockSeverity.NONE) {
            int target = sev.getTargetRungIndex();
            currentRungIndex = Math.clamp(Math.min(currentRungIndex, target), minRungIndex, maxRungIndex);
            holdTicksRemaining = Math.max(holdTicksRemaining, sev.getHysteresisHoldTicks());
            calmTicksSinceStepUp = 0;
            return getCurrentTimeStep();
        }

        // 2. Rapid derivative-driven zoom-in (even without an explicit named event)
        if (maxRate > 0.08) {
            int target = (maxRate > 0.50) ? 0 : (maxRate > 0.20 ? 1 : 2);
            currentRungIndex = Math.clamp(Math.min(currentRungIndex, target), minRungIndex, maxRungIndex);
            holdTicksRemaining = Math.max(holdTicksRemaining, 4);
            calmTicksSinceStepUp = 0;
            return getCurrentTimeStep();
        }

        // 3. Scheduled-event pre-braking: avoid overshooting an upcoming dated scenario event at coarse rungs
        double currentDtYr = QUANTIZED_RUNGS_DAYS[currentRungIndex] / org.ether.society.model.PhysicalConstants.DAYS_PER_JULIAN_YEAR;
        if (Double.isFinite(yearsToNextMajorEvent) && yearsToNextMajorEvent > 0.0
                && currentDtYr > 0.5 * yearsToNextMajorEvent && currentRungIndex > minRungIndex) {
            currentRungIndex--;
            calmTicksSinceStepUp = 0;
            return getCurrentTimeStep();
        }

        // 4. Rate-driven refinement: keep relative state change per tick <= 4.5%
        if (maxRate * currentDtYr > 0.045 && currentRungIndex > minRungIndex) {
            currentRungIndex--;
            calmTicksSinceStepUp = 0;
            return getCurrentTimeStep();
        }

        // 5. Hysteresis hold after a shock before allowing gradual step-up
        if (holdTicksRemaining > 0) {
            holdTicksRemaining--;
            calmTicksSinceStepUp = 0;
            return getCurrentTimeStep();
        }

        // 6. Gradual step-up when dynamics remain calm for >= 6 consecutive ticks
        //    and stepping up will not immediately overshoot an upcoming scheduled event
        if (currentRungIndex < maxRungIndex) {
            double nextDtYr = QUANTIZED_RUNGS_DAYS[currentRungIndex + 1] / org.ether.society.model.PhysicalConstants.DAYS_PER_JULIAN_YEAR;
            boolean safeFromEvent = !Double.isFinite(yearsToNextMajorEvent)
                    || yearsToNextMajorEvent <= 0.0
                    || nextDtYr <= 0.5 * yearsToNextMajorEvent;
            if (safeFromEvent && maxRate * nextDtYr < 0.025) {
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

    /**
     * Resets adaptive step hysteresis state for clean inter-scenario isolation.
     */
    public void reset() {
        this.currentRungIndex = Math.clamp(this.minRungIndex, 0, QUANTIZED_RUNGS_DAYS.length - 1);
        this.calmTicksSinceStepUp = 0;
        this.holdTicksRemaining = 0;
    }
}
