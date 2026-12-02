/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.config;

import java.io.Serializable;

/**
 * Simulation Performance & Approximation Configuration Mode.
 * Controls performance shortcuts and heuristic approximations that impact simulation determinism.
 * <p>
 * When <b>strictDeterminism</b> is true, all performance shortcuts (sparse cell skipping,
 * multi-frequency climate ticks, floating-point reordering, downwind range truncation) are disabled,
 * guaranteeing bit-identical simulation evolution trajectories for identical initial conditions.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class SimulationPerformanceConfig implements Serializable {
    private static final long serialVersionUID = 1L;

    /** Enforce strict bit-identical determinism (disables all approximations) */
    private boolean strictDeterminism = true;

    /** Enable sparse cell skipping (skip updates for empty deep ocean/desert cells without events) */
    private boolean enableSparseCellSkipping = false;

    /** Enable ocean macro aggregation (group deep abyssal cells z < -200m) */
    private boolean enableOceanMacroAggregation = false;

    /** Enable exclusive coastal navigation (pathfinding focused on coasts & straits) */
    private boolean enableCoastalNavigationOnly = false;

    /** Enable multi-frequency climate ticks (e.g. run climate diffusion every N ticks instead of every tick) */
    private boolean enableMultiFreqClimateTicks = false;
    /** Internal state: climate tick frequency (int). */
    private int climateTickFrequency = 5;

    /** Enable parallel stream execution (may introduce non-deterministic floating-point summation order) */
    private boolean enableParallelExecution = false;

    /** Enable downwind spatial range truncation in dust storm & pollution dispersion */
    private boolean enableSpatialRangeTruncation = false;

    /** Enable Tier 2 sociological & macroeconomic cliodynamics (SDT, Tainter, World3, Institutions, Trade). When false, executes Tier 1 physical conservation PDEs only. */
    private boolean enableTier2Cliodynamics = true;

    /**
     * Compute and Execution Engine backend selection.
     */
    public enum ExecutionEngineMode {
        /** Standard JVM HotSpot JIT multi-threaded scalar execution. */
        JAVA_STANDARD,
        /** Direct CPU hardware vector registers via jdk.incubator.vector. */
        JAVA_VECTOR_SIMD,
        /** Compiled Native Rust multi-core library (AVX-512/AVX2 + Rayon). */
        RUST_NATIVE
    }

    /** Execution engine backend mode (default: JAVA_VECTOR_SIMD for in-process SIMD acceleration without FFM overhead, or RUST_NATIVE) */
    private ExecutionEngineMode executionEngineMode = ExecutionEngineMode.JAVA_VECTOR_SIMD;

    /** Unified world replay snapshot scheduling policy (shared across GUI and Headless/CLI). */
    private SnapshotPolicy snapshotPolicy = SnapshotPolicy.autoSqrt();

    /**
     * Simulation performance config.
     *
     */
    public SimulationPerformanceConfig() {}

    /**
     * Simulation performance config.
     *
     * @param strictDeterminism the strict determinism parameter (boolean)
     */
    public SimulationPerformanceConfig(boolean strictDeterminism) {
        setStrictDeterminism(strictDeterminism);
    }

    /**
     * Is strict determinism.
     *
     * @return the resulting computation or state reference
     */
    public boolean isStrictDeterminism() {
        return strictDeterminism;
    }

    /**
     * Set strict determinism.
     *
     * @param strictDeterminism the strict determinism parameter (boolean)
     */
    public void setStrictDeterminism(boolean strictDeterminism) {
        this.strictDeterminism = strictDeterminism;
        if (strictDeterminism) {
            this.enableSparseCellSkipping = false;
            this.enableOceanMacroAggregation = false;
            this.enableCoastalNavigationOnly = false;
            this.enableMultiFreqClimateTicks = false;
            this.enableParallelExecution = false;
            this.enableSpatialRangeTruncation = false;
        }
    }

    /**
     * Is enable sparse cell skipping.
     *
     * @return the resulting computation or state reference
     */
    public boolean isEnableSparseCellSkipping() {
        return enableSparseCellSkipping;
    }

    /**
     * Is sparse cell skipping.
     *
     * @return the resulting computation or state reference
     */
    public boolean isSparseCellSkipping() {
        return enableSparseCellSkipping;
    }

    /**
     * Set enable sparse cell skipping.
     *
     * @param enableSparseCellSkipping the enable sparse cell skipping parameter (boolean)
     */
    public void setEnableSparseCellSkipping(boolean enableSparseCellSkipping) {
        this.enableSparseCellSkipping = enableSparseCellSkipping;
        if (enableSparseCellSkipping) {
            this.strictDeterminism = false;
        }
    }

    /**
     * Is enable ocean macro aggregation.
     *
     * @return the resulting computation or state reference
     */
    public boolean isEnableOceanMacroAggregation() {
        return enableOceanMacroAggregation;
    }

    /**
     * Set enable ocean macro aggregation.
     *
     * @param enableOceanMacroAggregation the enable ocean macro aggregation parameter (boolean)
     */
    public void setEnableOceanMacroAggregation(boolean enableOceanMacroAggregation) {
        this.enableOceanMacroAggregation = enableOceanMacroAggregation;
        if (enableOceanMacroAggregation) {
            this.strictDeterminism = false;
        }
    }

    /**
     * Is enable coastal navigation only.
     *
     * @return the resulting computation or state reference
     */
    public boolean isEnableCoastalNavigationOnly() {
        return enableCoastalNavigationOnly;
    }

    /**
     * Set enable coastal navigation only.
     *
     * @param enableCoastalNavigationOnly the enable coastal navigation only parameter (boolean)
     */
    public void setEnableCoastalNavigationOnly(boolean enableCoastalNavigationOnly) {
        this.enableCoastalNavigationOnly = enableCoastalNavigationOnly;
        if (enableCoastalNavigationOnly) {
            this.strictDeterminism = false;
        }
    }

    /**
     * Is enable multi freq climate ticks.
     *
     * @return the resulting computation or state reference
     */
    public boolean isEnableMultiFreqClimateTicks() {
        return enableMultiFreqClimateTicks;
    }

    /**
     * Set enable multi freq climate ticks.
     *
     * @param enableMultiFreqClimateTicks the enable multi freq climate ticks parameter (boolean)
     */
    public void setEnableMultiFreqClimateTicks(boolean enableMultiFreqClimateTicks) {
        this.enableMultiFreqClimateTicks = enableMultiFreqClimateTicks;
        if (enableMultiFreqClimateTicks) {
            this.strictDeterminism = false;
        }
    }

    /**
     * Get climate tick frequency.
     *
     * @return the resulting computation or state reference
     */
    public int getClimateTickFrequency() {
        return climateTickFrequency;
    }

    /**
     * Set climate tick frequency.
     *
     * @param climateTickFrequency the climate tick frequency parameter (int)
     */
    public void setClimateTickFrequency(int climateTickFrequency) {
        this.climateTickFrequency = Math.max(1, climateTickFrequency);
    }

    /**
     * Is enable parallel execution.
     *
     * @return the resulting computation or state reference
     */
    public boolean isEnableParallelExecution() {
        return enableParallelExecution;
    }

    /**
     * Set enable parallel execution.
     *
     * @param enableParallelExecution the enable parallel execution parameter (boolean)
     */
    public void setEnableParallelExecution(boolean enableParallelExecution) {
        this.enableParallelExecution = enableParallelExecution;
        if (enableParallelExecution) {
            this.strictDeterminism = false;
        }
    }

    /** Number of parallel execution threads (0 = auto-detect all available CPU cores, 1 = single-threaded deterministic) */
    private int parallelThreadCount = 0;

    /**
     * Is enable spatial range truncation.
     *
     * @return the resulting computation or state reference
     */
    public boolean isEnableSpatialRangeTruncation() {
        return enableSpatialRangeTruncation;
    }

    /**
     * Set enable spatial range truncation.
     *
     * @param enableSpatialRangeTruncation the enable spatial range truncation parameter (boolean)
     */
    public void setEnableSpatialRangeTruncation(boolean enableSpatialRangeTruncation) {
        this.enableSpatialRangeTruncation = enableSpatialRangeTruncation;
        if (enableSpatialRangeTruncation) {
            this.strictDeterminism = false;
        }
    }

    /**
     * Get parallel thread count.
     *
     * @return the resulting computation or state reference
     */
    public int getParallelThreadCount() {
        return parallelThreadCount;
    }

    /**
     * Set parallel thread count.
     *
     * @param parallelThreadCount the parallel thread count parameter (int)
     */
    public void setParallelThreadCount(int parallelThreadCount) {
        this.parallelThreadCount = Math.max(0, parallelThreadCount);
    }

    /**
     * Checks if Tier 2 sociological & macroeconomic cliodynamics are enabled.
     *
     * @return true if Tier 2 theories are enabled, false if Tier 1 physics only
     */
    public boolean isEnableTier2Cliodynamics() {
        return enableTier2Cliodynamics;
    }

    /**
     * Configures whether Tier 2 sociological & macroeconomic cliodynamics are enabled.
     *
     * @param enableTier2Cliodynamics true to enable Tier 2, false to restrict to Tier 1 physics
     */
    public void setEnableTier2Cliodynamics(boolean enableTier2Cliodynamics) {
        this.enableTier2Cliodynamics = enableTier2Cliodynamics;
    }

    /**
     * Gets the configured execution engine backend.
     *
     * @return active execution engine mode
     */
    public ExecutionEngineMode getExecutionEngineMode() {
        return executionEngineMode;
    }

    /**
     * Sets the execution engine backend (Java Standard, Java SIMD, or Native Rust).
     *
     * @param executionEngineMode target engine mode
     */
    public void setExecutionEngineMode(ExecutionEngineMode executionEngineMode) {
        this.executionEngineMode = executionEngineMode != null ? executionEngineMode : ExecutionEngineMode.JAVA_VECTOR_SIMD;
    }

    /**
     * Gets the unified world replay snapshot scheduling policy.
     *
     * @return active {@link SnapshotPolicy}
     */
    public SnapshotPolicy getSnapshotPolicy() {
        return snapshotPolicy != null ? snapshotPolicy : SnapshotPolicy.autoSqrt();
    }

    /**
     * Sets the unified world replay snapshot scheduling policy.
     *
     * @param snapshotPolicy target {@link SnapshotPolicy} (defaults to {@link SnapshotPolicy#autoSqrt()} if null)
     */
    public void setSnapshotPolicy(SnapshotPolicy snapshotPolicy) {
        this.snapshotPolicy = snapshotPolicy != null ? snapshotPolicy : SnapshotPolicy.autoSqrt();
    }
}


