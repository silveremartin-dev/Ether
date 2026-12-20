/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.config;

import java.io.Serializable;
import java.util.Objects;

/**
 * <h1>Unified Snapshot Scheduling Policy (GUI &amp; Headless)</h1>
 * <p>
 * Governs intermediate full-world replay snapshot cadence across both interactive GUI sessions
 * and headless/CLI batch executions using a single mathematical contract:
 * </p>
 * <ul>
 *   <li>{@link Mode#AUTO_SQRT} (default): Proportional to the square root of planned simulation ticks,
 *       bounded by total ticks and a configurable disk-space safety budget:
 *       $$N_{\text{auto}} = \min\!\left(T_{\text{total}},\; \max\!\left(1,\; \operatorname{round}\!\left(\sqrt{T_{\text{total}}}\right)\right),\; N_{\text{disk}}\right)$$</li>
 *   <li>{@link Mode#FIXED_COUNT}: Explicit fixed target count $N \ge 1$ of evenly spaced snapshots.</li>
 *   <li>{@link Mode#PERCENTAGE}: Explicit percentage $p \in (0, 100]$ of total simulation ticks
 *       (e.g., $2.0\%$ produces 1 snapshot every 50 ticks, dividing worst-case replay recomputation cost by 50).</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.6
 */
public final class SnapshotPolicy implements Serializable {
    private static final long serialVersionUID = 1L;

    /** Default disk budget in megabytes applied to {@link Mode#AUTO_SQRT} runs (500 MB). */
    public static final int DEFAULT_MAX_DISK_BUDGET_MB = 500;

    /** Default user value when switching to {@link Mode#FIXED_COUNT} (25 snapshots). */
    public static final double DEFAULT_FIXED_COUNT = 25.0;

    /** Default user value when switching to {@link Mode#PERCENTAGE} (2.0% of ticks). */
    public static final double DEFAULT_PERCENTAGE = 2.0;

    /** Conservative compressed bytes-per-cell estimate for H3 world snapshot archives. */
    private static final long ESTIMATED_COMPRESSED_BYTES_PER_CELL = 35L;

    /** Minimum per-snapshot archive overhead in bytes (metadata + gzip header). */
    private static final long MIN_SNAPSHOT_BYTES = 65_536L;

    /**
     * Snapshot scheduling strategy mode.
     */
    public enum Mode {
        /** Automatic square-root cadence bounded by total ticks and disk budget. */
        AUTO_SQRT,
        /** Explicit fixed target number of snapshots across the simulation horizon. */
        FIXED_COUNT,
        /** Explicit percentage of total simulation ticks captured as snapshots. */
        PERCENTAGE
    }

    private final Mode mode;
    private final double value;
    private final int maxDiskBudgetMB;

    /**
     * Constructs a new {@link SnapshotPolicy}.
     *
     * @param mode            scheduling strategy mode (defaults to {@link Mode#AUTO_SQRT} if null)
     * @param value           target count (for {@link Mode#FIXED_COUNT}) or percentage in $(0, 100]$ (for {@link Mode#PERCENTAGE})
     * @param maxDiskBudgetMB maximum disk budget in megabytes for {@link Mode#AUTO_SQRT} ($\le 0$ disables disk cap)
     */
    public SnapshotPolicy(Mode mode, double value, int maxDiskBudgetMB) {
        this.mode = (mode != null) ? mode : Mode.AUTO_SQRT;
        this.value = Double.isFinite(value) ? value : DEFAULT_FIXED_COUNT;
        this.maxDiskBudgetMB = Math.max(0, maxDiskBudgetMB);
    }

    /**
     * Returns the default automatic square-root policy with the standard disk budget.
     *
     * @return default {@link SnapshotPolicy}
     */
    public static SnapshotPolicy autoSqrt() {
        return new SnapshotPolicy(Mode.AUTO_SQRT, DEFAULT_FIXED_COUNT, DEFAULT_MAX_DISK_BUDGET_MB);
    }

    /**
     * Returns an automatic square-root policy with a custom disk budget in megabytes.
     *
     * @param maxDiskBudgetMB maximum disk budget in MB ($\le 0$ disables disk cap)
     * @return configured {@link SnapshotPolicy}
     */
    public static SnapshotPolicy autoSqrt(int maxDiskBudgetMB) {
        return new SnapshotPolicy(Mode.AUTO_SQRT, DEFAULT_FIXED_COUNT, maxDiskBudgetMB);
    }

    /**
     * Returns a fixed-count snapshot policy.
     *
     * @param count desired number of snapshots ($\ge 1$)
     * @return configured {@link SnapshotPolicy}
     */
    public static SnapshotPolicy fixedCount(int count) {
        return new SnapshotPolicy(Mode.FIXED_COUNT, Math.max(1, count), DEFAULT_MAX_DISK_BUDGET_MB);
    }

    /**
     * Returns a percentage-based snapshot policy.
     *
     * @param percentage percentage of total ticks in $(0.01, 100.0]$
     * @return configured {@link SnapshotPolicy}
     */
    public static SnapshotPolicy percentage(double percentage) {
        double clamped = Math.clamp(Double.isFinite(percentage) ? percentage : DEFAULT_PERCENTAGE, 0.01, 100.0);
        return new SnapshotPolicy(Mode.PERCENTAGE, clamped, DEFAULT_MAX_DISK_BUDGET_MB);
    }

    /**
     * Parses a CLI or configuration string into a {@link Mode}.
     *
     * @param raw raw mode token (e.g. {@code "auto"}, {@code "sqrt"}, {@code "fixed"}, {@code "percent"})
     * @return resolved {@link Mode} (defaults to {@link Mode#AUTO_SQRT})
     */
    public static Mode parseMode(String raw) {
        if (raw == null || raw.isBlank()) {
            return Mode.AUTO_SQRT;
        }
        String norm = raw.trim().toUpperCase();
        if (norm.contains("FIX") || norm.contains("COUNT") || norm.equals("N")) {
            return Mode.FIXED_COUNT;
        }
        if (norm.contains("PCT") || norm.contains("PERC") || norm.equals("%")) {
            return Mode.PERCENTAGE;
        }
        return Mode.AUTO_SQRT;
    }

    /**
     * Computes the target number of snapshots to capture for a given horizon and grid size.
     *
     * @param totalTicks planned total ticks ($\le 0$ for unbounded interactive GUI sessions)
     * @param cellCount  number of H3 cells in the active grid
     * @return resolved target snapshot count ($\ge 1$)
     */
    public int resolveTargetSnapshotCount(long totalTicks, int cellCount) {
        long safeCells = Math.max(1L, cellCount);
        long estimatedBytesPerSnap = Math.max(MIN_SNAPSHOT_BYTES, safeCells * ESTIMATED_COMPRESSED_BYTES_PER_CELL);
        long diskCap = (maxDiskBudgetMB > 0)
                ? Math.max(2L, ((long) maxDiskBudgetMB * 1024L * 1024L) / estimatedBytesPerSnap)
                : Long.MAX_VALUE;

        if (totalTicks <= 0L) {
            return switch (mode) {
                case FIXED_COUNT -> (int) Math.clamp(Math.round(value), 1L, Integer.MAX_VALUE);
                case PERCENTAGE -> {
                    long cap = Math.min(diskCap, 500L);
                    double pct = Math.clamp(value, 0.01, 100.0);
                    yield (int) Math.clamp(Math.round(cap * (pct / 100.0)), 1L, cap);
                }
                case AUTO_SQRT -> (int) Math.min(diskCap, 64L);
            };
        }

        long rawTarget = switch (mode) {
            case FIXED_COUNT -> Math.max(1L, Math.round(value));
            case PERCENTAGE -> {
                double pct = Math.clamp(value, 0.01, 100.0);
                yield Math.max(1L, Math.round(totalTicks * (pct / 100.0)));
            }
            case AUTO_SQRT -> {
                long sqrtTarget = Math.max(1L, Math.round(Math.sqrt((double) totalTicks)));
                yield Math.min(sqrtTarget, diskCap);
            }
        };

        return (int) Math.clamp(rawTarget, 1L, Math.min(totalTicks, (long) Integer.MAX_VALUE));
    }

    /**
     * Computes the spacing in ticks between consecutive world replay snapshots.
     *
     * @param totalTicks planned total ticks ($\le 0$ for unbounded interactive GUI sessions)
     * @param cellCount  number of H3 cells in the active grid
     * @return interval in ticks ($\ge 1$ when bounded, or {@code 0} to signal adaptive interactive cadence)
     */
    public long resolveIntervalTicks(long totalTicks, int cellCount) {
        if (totalTicks <= 0L) {
            if (mode == Mode.PERCENTAGE) {
                double pct = Math.clamp(value, 0.01, 100.0);
                return Math.max(1L, Math.round(100.0 / pct));
            }
            return 0L;
        }
        int targetCount = resolveTargetSnapshotCount(totalTicks, cellCount);
        return Math.max(1L, (long) Math.ceil((double) totalTicks / Math.max(1, targetCount)));
    }

    /** @return scheduling strategy mode */
    public Mode getMode() {
        return mode;
    }

    /** @return numeric parameter (fixed count or percentage) */
    public double getValue() {
        return value;
    }

    /** @return maximum disk budget in megabytes for {@link Mode#AUTO_SQRT} */
    public int getMaxDiskBudgetMB() {
        return maxDiskBudgetMB;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SnapshotPolicy that)) return false;
        return Double.compare(that.value, value) == 0
                && maxDiskBudgetMB == that.maxDiskBudgetMB
                && mode == that.mode;
    }

    @Override
    public int hashCode() {
        return Objects.hash(mode, value, maxDiskBudgetMB);
    }

    @Override
    public String toString() {
        return switch (mode) {
            case AUTO_SQRT -> "AUTO_SQRT(diskCap=" + maxDiskBudgetMB + "MB)";
            case FIXED_COUNT -> "FIXED_COUNT(" + Math.max(1, Math.round(value)) + ")";
            case PERCENTAGE -> String.format(java.util.Locale.ROOT, "PERCENTAGE(%.2f%%)", value);
        };
    }
}
