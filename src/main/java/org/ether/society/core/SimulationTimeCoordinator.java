/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 *
 * Author: Silvere Martin-Michiellot (silvere.martin@gmail.com)
 * Contributors: AI Assistant (Antigravity/Claude)
 */
package org.ether.society.core;

import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Manages simulation time progression with year and month tracking.
 * Starts at 20,000 BC by default.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3-beta.1
 * @since 1.0.0
 */
public class SimulationTimeCoordinator {
    /** Internal state: initial anchor year (int). */
    private int startYear;
    /** Internal state: exact accumulated astronomical Julian days since startYear. */
    private double elapsedJulianDays;
    /** Internal state: current year (int). */
    private int currentYear;
    private int currentMonth; // 0-11 (0 = January)
    private int currentDay;   // 1-30
    /** Internal state: total ticks (long). */
    private long totalTicks;
    /** Current canonical simulation time step. */
    private SimulationTimeStep timeStep = SimulationTimeStep.ofDays(org.ether.society.model.PhysicalConstants.DAYS_PER_SYNODIC_MONTH);
    /** Quantized multi-scale adaptive time-step controller (opt-in; fixed step remains default fallback). */
    private final AdaptiveTimeStepController adaptiveController = new AdaptiveTimeStepController();

    /**
     * Creates a SimulationTimeCoordinator starting at the specified year.
     *
     * @param startYear The starting year (negative for BC)
     */
    public SimulationTimeCoordinator(int startYear) {
        this.startYear = startYear;
        this.elapsedJulianDays = 0.0;
        this.currentYear = startYear;
        this.currentMonth = 0;
        this.currentDay = 1;
        this.totalTicks = 0;
        this.adaptiveController.reset();
    }

    /**
     * Gets the active canonical simulation time step.
     *
     * @return current {@link SimulationTimeStep}
     */
    public SimulationTimeStep getTimeStep() {
        return timeStep;
    }

    /**
     * Sets the active canonical simulation time step.
     *
     * @param timeStep non-null time step representation
     */
    public void setTimeStep(SimulationTimeStep timeStep) {
        if (timeStep != null) {
            this.timeStep = timeStep;
        }
    }

    /** @return quantized multi-scale adaptive time-step controller */
    public AdaptiveTimeStepController getAdaptiveTimeStepController() {
        return adaptiveController;
    }

    /**
     * Updates {@code timeStep} from {@link AdaptiveTimeStepController} when adaptive stepping is enabled.
     *
     * @param catastropheActive    {@code true} when a catastrophic event is active (forces zoom-in)
     * @param annualPopRelRate     annualized relative population change rate
     * @param annualCapitalRelRate annualized relative capital change rate
     * @param annualInfoRelRate    annualized relative information change rate
     */
    public void updateAdaptiveTimeStep(boolean catastropheActive, double annualPopRelRate,
                                       double annualCapitalRelRate, double annualInfoRelRate) {
        if (adaptiveController.isEnabled()) {
            this.timeStep = adaptiveController.evaluateNextStep(
                    catastropheActive, annualPopRelRate, annualCapitalRelRate, annualInfoRelRate);
        }
    }

    /**
     * Updates {@code timeStep} from {@link AdaptiveTimeStepController} using severity-aware shock classification
     * and scheduled-event pre-braking.
     *
     * @param shockSeverity         highest physical shock severity on the current tick
     * @param yearsToNextMajorEvent years remaining until the next scheduled major scenario event ({@code +Inf} if none)
     * @param annualPopRelRate      annualized relative population change rate
     * @param annualCapitalRelRate  annualized relative capital change rate
     * @param annualInfoRelRate     annualized relative information change rate
     */
    public void updateAdaptiveTimeStep(AdaptiveTimeStepController.ShockSeverity shockSeverity,
                                       double yearsToNextMajorEvent,
                                       double annualPopRelRate,
                                       double annualCapitalRelRate,
                                       double annualInfoRelRate) {
        if (adaptiveController.isEnabled()) {
            this.timeStep = adaptiveController.evaluateNextStep(
                    shockSeverity, yearsToNextMajorEvent, annualPopRelRate, annualCapitalRelRate, annualInfoRelRate);
        }
    }

    /**
     * Advances time by one exact canonical simulation time step without calendar rounding drift.
     * Uses exact IAU Julian years ($365.25\text{ days}$) and synodic months ($30.4375\text{ days}$),
     * guaranteeing zero multi-millennial drift between {@link SimulationTimeStep#dtYears()} and calendar year.
     */
    public void advanceTick() {
        elapsedJulianDays += timeStep.dtDays();
        totalTicks++;
        final double daysPerYear = org.ether.society.model.PhysicalConstants.DAYS_PER_JULIAN_YEAR;
        final double daysPerMonth = org.ether.society.model.PhysicalConstants.DAYS_PER_SYNODIC_MONTH;
        long fullYears = (long) Math.floor((elapsedJulianDays + 1.0e-9) / daysPerYear);
        double remDaysInYear = Math.max(0.0, elapsedJulianDays - fullYears * daysPerYear);
        int m = Math.min(11, (int) Math.floor((remDaysInYear + 1.0e-9) / daysPerMonth));
        double remDaysInMonth = Math.max(0.0, remDaysInYear - m * daysPerMonth);
        this.currentYear = (int) (this.startYear + fullYears);
        this.currentMonth = m;
        this.currentDay = Math.clamp((int) Math.floor(remDaysInMonth + 1.0e-9) + 1, 1, 30);
    }

    /**
     * Advances time by one schematic calendar day (30-day schematic month for step-by-step UI controls).
     */
    public void advanceDay() {
        currentDay++;
        if (currentDay > 30) {
            currentDay = 1;
            advanceMonth();
        } else {
            totalTicks++;
            syncElapsedJulianDaysFromCalendar();
        }
    }

    /**
     * Advances time by the specified number of schematic days.
     */
    public void advanceDays(int days) {
        int count = Math.max(1, days);
        for (int i = 0; i < count; i++) {
            advanceDay();
        }
    }

    /**
     * Advances time by one calendar month.
     */
    public void advanceMonth() {
        currentDay = 1;
        currentMonth++;
        if (currentMonth >= 12) {
            currentMonth = 0;
            currentYear++;
        }
        totalTicks++;
        syncElapsedJulianDaysFromCalendar();
    }

    private void syncElapsedJulianDaysFromCalendar() {
        long yearDelta = (long) this.currentYear - (long) this.startYear;
        this.elapsedJulianDays = yearDelta * org.ether.society.model.PhysicalConstants.DAYS_PER_JULIAN_YEAR
                + this.currentMonth * org.ether.society.model.PhysicalConstants.DAYS_PER_SYNODIC_MONTH
                + Math.max(0, this.currentDay - 1);
    }

    /**
     * Advances time by the specified number of years.
     *
     * @param years Number of years to advance
     */
    public void advanceYears(int years) {
        for (int i = 0; i < years * 12; i++) {
            advanceMonth();
        }
    }

    /**
     * Gets the current year.
     *
     * @return Current year (negative = BC, positive = AD)
     */
    public int getCurrentYear() {
        return currentYear;
    }

    /**
     * Gets the current month (0-11).
     *
     * @return Current month index
     */
    public int getCurrentMonth() {
        return currentMonth;
    }

    /**
     * Gets the current day of the month (1-30).
     *
     * @return Current day
     */
    public int getCurrentDay() {
        return currentDay;
    }

    /**
     * Gets total simulation ticks.
     *
     * @return Total ticks
     */
    public long getTotalTicks() {
        return totalTicks;
    }

    /**
     * Returns a formatted date string with era (BC/AD) and Day.
     *
     * @param locale Locale for month formatting
     * @return Formatted date (e.g., "Day 1, Jan 20000 BC")
     */
    public String getFormattedDate(Locale locale) {
        String era = currentYear < 0 ? "BC" : "AD";
        int year = Math.abs(currentYear);
        Month month = Month.of(currentMonth + 1);
        String monthName = month.getDisplayName(TextStyle.SHORT, locale != null ? locale : Locale.ENGLISH);
        if (currentDay == 1) {
            return String.format("%s %d %s (An %d)", monthName, year, era, currentYear);
        }
        return String.format("J.%d %s %d %s (An %d)", currentDay, monthName, year, era, currentYear);
    }

    /**
     * Returns a formatted date string with default locale (English).
     *
     * @return Formatted date
     */
    public String getFormattedDate() {
        return getFormattedDate(Locale.ENGLISH);
    }

    /**
     * Formats simulation date according to the scenario's temporal resolution.
     * For annual resolutions (>= 360 days), returns only the year (e.g. "An -100000" or "-100000 BC").
     * For monthly resolutions (>= 28 days), returns year and month (e.g. "An -2500, Mois 4").
     * For daily resolutions (< 28 days), returns full date.
     *
     * @param temporalResolutionDays Step size in days
     * @return Formatted contextual date string
     */
    public String formatContextualDate(double temporalResolutionDays) {
        if (temporalResolutionDays >= 360.0) {
            return String.format(Locale.ROOT, "An %d", currentYear);
        } else if (temporalResolutionDays >= 28.0) {
            return String.format(Locale.ROOT, "An %d (Mois %d)", currentYear, currentMonth + 1);
        } else {
            return String.format(Locale.ROOT, "An %d (Mois %d, Jour %d)", currentYear, currentMonth + 1, currentDay);
        }
    }

    /**
     * Sets the simulation time and total ticks directly (used during rewind, seek, or snapshot restore).
     *
     * @param year Current year (negative for BC)
     * @param month Current month (0-11)
     * @param day Current day (1-30)
     * @param totalTicks Total ticks counter
     */
    public void setTime(int year, int month, int day, long totalTicks) {
        this.currentYear = year;
        this.currentMonth = Math.max(0, Math.min(11, month));
        this.currentDay = Math.max(1, Math.min(30, day));
        this.totalTicks = Math.max(0, totalTicks);
        syncElapsedJulianDaysFromCalendar();
    }

    /**
     * Sets the total ticks counter directly.
     *
     * @param totalTicks Total ticks counter
     */
    public void setTotalTicks(long totalTicks) {
        this.totalTicks = Math.max(0, totalTicks);
    }

    /**
     * Resets time to the initial starting year.
     *
     * @param startYear The year to reset to
     */
    public void reset(int startYear) {
        this.startYear = startYear;
        this.elapsedJulianDays = 0.0;
        this.currentYear = startYear;
        this.currentMonth = 0;
        this.currentDay = 1;
        this.totalTicks = 0;
        this.adaptiveController.reset();
    }
}


