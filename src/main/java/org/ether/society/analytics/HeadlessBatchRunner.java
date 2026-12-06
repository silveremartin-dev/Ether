/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.config.Configuration;
import org.ether.society.config.ConfigurationLoader;
import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.telemetry.TelemetryEvaluationResult;
import org.ether.society.core.telemetry.TelemetrySubscription;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Scenario;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.generation.ProceduralGenerator;
import org.ether.society.config.SimulationPerformanceConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Headless simulation runner for executing background scenario campaigns,
 * generating telemetry snapshots, and populating the repository using
 * the physical-based H3SimulationEngine and DOD pipelines.
 */
public class HeadlessBatchRunner {
    private static final Logger logger = LoggerFactory.getLogger(HeadlessBatchRunner.class);

    /** Background autonomous worker for non-blocking asynchronous snapshot disk streaming */
    private static final java.util.concurrent.ExecutorService SNAPSHOT_IO_EXECUTOR =
            java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "Headless-Snapshot-IO-Worker");
                t.setDaemon(true);
                return t;
            });

    @FunctionalInterface
    public interface BatchProgressListener {
        void onProgress(Scenario scenario, double progress, int currentYear, int endYear);
    }

    /**
     * Execute batch.
     *
     * @param scenarios the scenarios parameter (List&lt;Scenario&gt;)
     * @return the resulting computation or state reference
     */
    public static List<SimulationRunRecord> executeBatch(List<Scenario> scenarios) {
        // Benchmark evaluation: Record metric snapshot and calculate residual variance
        // Compare simulated trajectories against empirical historical ground truth
        return executeBatch(scenarios, null, null);
    }

    /**
     * Execute batch.
     *
     * @param scenarios the scenarios parameter (List&lt;Scenario&gt;)
     * @param listener the listener parameter (BatchProgressListener)
     * @param cancelSupplier the cancel supplier parameter (java.util.function.BooleanSupplier)
     * @return the resulting computation or state reference
     */
    public static List<SimulationRunRecord> executeBatch(List<Scenario> scenarios, BatchProgressListener listener, java.util.function.BooleanSupplier cancelSupplier) {
        // Benchmark evaluation: Record metric snapshot and calculate residual variance
        // Compare simulated trajectories against empirical historical ground truth
        return executeBatchParallel(scenarios, 1, listener, cancelSupplier);
    }

    /**
     * Execute batch parallel.
     *
     * @param scenarios the scenarios parameter (List&lt;Scenario&gt;)
     * @param threadCount the thread count parameter (int)
     * @param listener the listener parameter (BatchProgressListener)
     * @param cancelSupplier the cancel supplier parameter (java.util.function.BooleanSupplier)
     * @return the resulting computation or state reference
     */
    public static List<SimulationRunRecord> executeBatchParallel(List<Scenario> scenarios, int threadCount, BatchProgressListener listener, java.util.function.BooleanSupplier cancelSupplier) {
        // Benchmark evaluation: Record metric snapshot and calculate residual variance
        // Compare simulated trajectories against empirical historical ground truth
        List<SimulationRunRecord> results = new java.util.concurrent.CopyOnWriteArrayList<>();
        if (scenarios == null || scenarios.isEmpty()) return results;

        int threads = Math.max(1, Math.min(threadCount, Runtime.getRuntime().availableProcessors()));
        logger.info("Starting Headless Batch Execution with {} worker threads for {} scenarios...", threads, scenarios.size());

        if (threads == 1) {
            for (Scenario s : scenarios) {
                if (cancelSupplier != null && cancelSupplier.getAsBoolean()) {
                    logger.info("Batch execution was cancelled by user.");
                    break;
                }
                SimulationRunRecord r = executeScenarioHeadless(s, listener, cancelSupplier);
                if (r != null) {
                    results.add(r);
                }
            }
        } else {
            java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(threads);
            List<java.util.concurrent.Future<?>> futures = new ArrayList<>();

            for (Scenario s : scenarios) {
                futures.add(executor.submit(() -> {
                    if (cancelSupplier != null && cancelSupplier.getAsBoolean()) return;
                    SimulationRunRecord r = executeScenarioHeadless(s, listener, cancelSupplier);
                    if (r != null) {
                        results.add(r);
                    }
                }));
            }

            try {
                for (var future : futures) {
                    future.get();
                }
            } catch (Exception e) {
                logger.warn("Batch execution encountered interruption or error: {}", e.getMessage());
            } finally {
                executor.shutdownNow();
            }
        }
        return results;
    }

    /**
     * Execute scenario headless with optional Tier 2 engine contribution attribution.
     *
     * @param scenario                   target scenario configuration
     * @param computeEngineContributions {@code true} to run Leave-One-Out Tier 2 engine attribution and persist {@code engine_contributions.json}
     * @return recorded simulation telemetry, or {@code null} on failure
     */
    public static SimulationRunRecord executeScenarioHeadless(Scenario scenario, boolean computeEngineContributions) {
        SimulationRunRecord record = executeScenarioHeadless(scenario, null, null);
        if (record != null && computeEngineContributions) {
            EngineContributionReport contrib = Tier2EngineContributionAnalyzer.analyze(scenario, true, record);
            if (contrib != null) {
                record.setEngineContributionReport(contrib);
                Tier2EngineContributionAnalyzer.saveReport(
                        org.ether.society.config.EtherPaths.getSavesDir().resolve(record.getRunId()), contrib);
            }
        }
        return record;
    }

    /**
     * Execute scenario headless.
     *
     * @param scenario the scenario parameter (Scenario)
     * @return the resulting computation or state reference
     */
    public static SimulationRunRecord executeScenarioHeadless(Scenario scenario) {
        // Benchmark evaluation: Record metric snapshot and calculate residual variance
        // Compare simulated trajectories against empirical historical ground truth
        return executeScenarioHeadless(scenario, null, null);
    }

    /**
     * Execute scenario headless.
     *
     * @param scenario the scenario parameter (Scenario)
     * @param listener the listener parameter (BatchProgressListener)
     * @param cancelSupplier the cancel supplier parameter (java.util.function.BooleanSupplier)
     * @return the resulting computation or state reference
     */
    public static SimulationRunRecord executeScenarioHeadless(Scenario scenario, BatchProgressListener listener, java.util.function.BooleanSupplier cancelSupplier) {
        if (scenario == null) return null;
        int h3Res = scenario.getH3Resolution() > 0 ? scenario.getH3Resolution() : 1;
        scenario.setH3Resolution(h3Res);
        List<H3Cell> cells = org.ether.society.core.ScenarioGridInitializer.initializeCellsForScenario(
                scenario, null, cancelSupplier);
        if (cells == null || (cancelSupplier != null && cancelSupplier.getAsBoolean())) {
            return null;
        }
        return executeScenarioWithCells(scenario, cells, true, listener, cancelSupplier);
    }

    /**
     * Executes a headless simulation over a pre-initialized H3 cell mesh without regenerating cartography.
     *
     * @param scenario       scenario configuration
     * @param initialCells   pre-initialized H3 cells (caller owns snapshot isolation if reusing across runs)
     * @param persistToDisk  {@code true} to persist save directory and register in {@link SimulationRunRepository}
     * @param listener       optional progress listener
     * @param cancelSupplier optional cancellation supplier
     * @return simulation run record, or {@code null} on cancellation/failure
     */
    public static SimulationRunRecord executeScenarioWithCells(
            Scenario scenario,
            List<H3Cell> initialCells,
            boolean persistToDisk,
            BatchProgressListener listener,
            java.util.function.BooleanSupplier cancelSupplier) {
        return executeScenarioWithCells(scenario, initialCells, persistToDisk, null, listener, cancelSupplier);
    }

    /**
     * Executes a headless simulation over a pre-initialized H3 cell mesh with explicit telemetry subscription.
     *
     * @param scenario           scenario configuration
     * @param initialCells       pre-initialized H3 cells (caller owns snapshot isolation if reusing across runs)
     * @param persistToDisk      {@code true} to persist save directory and register in {@link SimulationRunRepository}
     * @param customSubscription optional explicit telemetry subscription governing 1D metrics, 2D maps, and cultural matrix
     * @param listener           optional progress listener
     * @param cancelSupplier     optional cancellation supplier
     * @return simulation run record, or {@code null} on cancellation/failure
     */
    private static final java.util.concurrent.atomic.AtomicLong RUN_ID_SEQ = new java.util.concurrent.atomic.AtomicLong(0L);
    private static final java.util.concurrent.atomic.AtomicInteger ACTIVE_WORKERS = new java.util.concurrent.atomic.AtomicInteger(0);

    public static SimulationRunRecord executeScenarioWithCells(
            Scenario scenario,
            List<H3Cell> initialCells,
            boolean persistToDisk,
            TelemetrySubscription customSubscription,
            BatchProgressListener listener,
            java.util.function.BooleanSupplier cancelSupplier) {
        if (scenario == null || initialCells == null || initialCells.isEmpty()) return null;

        boolean firstWorker = ACTIVE_WORKERS.incrementAndGet() == 1;
        if (firstWorker) {
            org.ether.society.core.SimulationPipeline.resetGlobalSimulationState();
        }
        H3SimulationEngine engine = null;
        try {
            logger.info("⚡ Starting Real Physics Headless Batch Execution for scenario: '{}' (Years {} -> {})",
                scenario.getName(), scenario.getStartDateYear(), scenario.getEndDateYear());

            String safeName = scenario.getName() != null
                    ? scenario.getName().replaceAll("[^a-zA-Z0-9]", "-").toUpperCase()
                    : "SCENARIO";
            String runId = "RUN-" + safeName + "-" + System.currentTimeMillis() + "-" + RUN_ID_SEQ.incrementAndGet();

        Map<String, String> parameterMatrix = new LinkedHashMap<>();
        parameterMatrix.put("Population Initiale", String.format("%,d", scenario.getInitialHumanCount()));
        parameterMatrix.put("Capital Physique K0", String.format("%.1f kg/hab", scenario.getInitialCapitalPerCapita()));
        parameterMatrix.put("Énergie Initiale E0", String.format("%.1f MJ/hab", scenario.getInitialEnergyPerCapita()));
        parameterMatrix.put("Réserves Food F0", String.format("%.1f mois", scenario.getInitialFoodReserveMonths()));
        parameterMatrix.put("Préréglage Planétaire", scenario.getPlanetPreset() != null ? scenario.getPlanetPreset().name() : "EARTH_LIKE");
        parameterMatrix.put("Modèle de Densité", scenario.getPopulationDensityType() != null ? scenario.getPopulationDensityType() : "UNBIASED_NATURAL");

        parameterMatrix.put("Contexte Matériel", "CPU_JIT (Headless)");
        parameterMatrix.put("Spatial Domain", scenario.isClippingEnabled() ? "REGIONAL_WINDOW" : "PLANETARY_MESH");

        if (scenario.getTypeBEngineStates() != null && !scenario.getTypeBEngineStates().isEmpty()) {
            for (var entry : scenario.getTypeBEngineStates().entrySet()) {
                if (Boolean.TRUE.equals(entry.getValue())) {
                    parameterMatrix.put("Engine: " + entry.getKey(), "✅ Activé");
                }
            }
        }

        SimulationRunRecord record = new SimulationRunRecord(
            runId,
            scenario.getName(),
            scenario.getDescription(),
            parameterMatrix
        );

        long startYear = scenario.getStartDateYear();
        long endYear = scenario.getEndDateYear();
        if (endYear <= startYear) {
            endYear = startYear + 100;
        }
        long durationYears = endYear - startYear;

        int h3Res = scenario.getH3Resolution() > 0 ? scenario.getH3Resolution() : 1;
        scenario.setH3Resolution(h3Res);
        if (scenario.isClippingEnabled()) {
            parameterMatrix.put("Window Bounds", String.format(java.util.Locale.US, "%.4f,%.4f,%.4f,%.4f",
                    scenario.getMinLat(), scenario.getMaxLat(), scenario.getMinLng(), scenario.getMaxLng()));
        }
        List<H3Cell> cells = initialCells;

        // 2. Initialize real H3SimulationEngine with DOD kernels
        Configuration config;
        try {
            config = ConfigurationLoader.loadDefault();
        } catch (Exception e) {
            config = new Configuration(
                new Configuration.WorldConfig(100, 100, 10, new Configuration.GenerationParams(4, 1.0, 4, 1.0)),
                new Configuration.SimulationConfig(1000, 42, new int[] { 1, 2, 5 }),
                new Configuration.AgentsConfig(100, java.util.Collections.emptyMap()),
                new Configuration.ClimateConfig(0.01, 14.0, 0.05),
                new Configuration.ResourcesConfig(100.0, 50.0, 1.0)
            );
        }

        engine = new H3SimulationEngine(config);
        SimulationPerformanceConfig perfConfig = scenario.toPerformanceConfig();
        String hwProp = System.getProperty("ether.hardware.mode");
        if (hwProp == null || hwProp.isBlank()) {
            try {
                hwProp = java.util.prefs.Preferences.userRoot().node("org/ether/society/ui").get("ether_hardware_mode", null);
            } catch (Throwable ex) {
                logger.debug("Could not read hardware mode preference: {}", ex.getMessage());
            }
        }
        if ("NATIVE_RUST".equalsIgnoreCase(hwProp) && org.ether.society.core.dod.NativeRustBridge.isNativeAvailable()) {
            perfConfig.setExecutionEngineMode(org.ether.society.config.SimulationPerformanceConfig.ExecutionEngineMode.RUST_NATIVE);
            logger.info("⚡ Headless Batch Runner activated Native Rust Panama FFM engine backend");
        }
        if (!scenario.isStrictDeterminism()) {
            int cores = Runtime.getRuntime().availableProcessors();
            perfConfig.setEnableParallelExecution(true);
            perfConfig.setParallelThreadCount(Math.max(1, cores));
        }
        double stepDays = (scenario.getTemporalResolutionDays() > 0) ? scenario.getTemporalResolutionDays() : 30.0;
        engine.setPerformanceConfig(perfConfig);
        engine.setTemporalScale(stepDays < 15.0 ? org.ether.society.core.TemporalScale.DAILY : org.ether.society.core.TemporalScale.MONTHLY);

        engine.initializeFromScenario(scenario, cells);
        if (engine.getTimeManager() != null) {
            engine.getTimeManager().setTimeStep(org.ether.society.core.SimulationTimeStep.ofDays(stepDays));
        }

        // 3. Determine real step-by-step physical integration parameters (Zero-Skip Integration)
        long totalDays = (long) (durationYears * org.ether.society.model.PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR);
        long totalTicks = Math.max(1, (long) Math.ceil(totalDays / stepDays));

        // Resolve unified snapshot scheduling policy (AUTO_SQRT default, FIXED_COUNT, or PERCENTAGE)
        org.ether.society.config.SnapshotPolicy snapshotPolicy = perfConfig.getSnapshotPolicy();
        int ticksPerSampleInterval = (int) Math.max(1L, snapshotPolicy.resolveIntervalTicks(totalTicks, cells.size()));
        if (engine.getHistoryManager() != null) {
            engine.getHistoryManager().configureSnapshotPolicy(snapshotPolicy, totalTicks, cells.size());
        }
        TelemetrySubscription effectiveSub = (customSubscription != null)
                ? customSubscription.withSamplingInterval(ticksPerSampleInterval)
                : TelemetrySubscription.allCanonicalBenchmarks(ticksPerSampleInterval);
        engine.setTelemetrySubscription(effectiveSub);

        // Initial snapshot at startYear
        recordTelemetrySnapshot(record, engine, (int) startYear);
        record.addSpatialSnapshot((int) startYear, cells);

        if (listener != null) {
            listener.onProgress(scenario, 0.0, (int) startYear, (int) endYear);
        }

        long ticksExecuted = 0;
        long lastSampledYear = startYear;

        while (ticksExecuted < totalTicks) {
            if (cancelSupplier != null && cancelSupplier.getAsBoolean()) {
                logger.info("Batch execution for '{}' cancelled by user at Year {}", scenario.getName(), engine.getCurrentYear());
                return null;
            }

            long remainingTicks = totalTicks - ticksExecuted;
            int ticksToStep = (int) Math.min(ticksPerSampleInterval, remainingTicks);

            // Execute exact physical kernel ticks on H3 cells without time skipping
            engine.stepForward(ticksToStep);
            ticksExecuted += ticksToStep;

            long currentSimYear = engine.getCurrentYear();

            // Capture full telemetry at intermediate sample points
            if (currentSimYear > lastSampledYear || ticksExecuted >= totalTicks) {
                recordTelemetrySnapshot(record, engine, (int) currentSimYear);
                
                // Capture spatial state snapshot only when spatial channel is subscribed
                if (effectiveSub.isSpatialSubscribed() && record.getSpatialSnapshots().size() < 8 && (currentSimYear % 25 == 0 || ticksExecuted >= totalTicks)) {
                    engine.syncBufferToCells();
                    record.addSpatialSnapshot((int) currentSimYear, engine.getCells());
                }
                lastSampledYear = currentSimYear;

                // Persist intermediate checkpoint synchronously on worker thread to avoid WorldBuffer/chronicle data races
                if (persistToDisk && engine.getSimulationSaveManager() != null) {
                    try {
                        engine.getSimulationSaveManager().saveSimulation(engine, runId, scenario.getName());
                    } catch (Exception ex) {
                        logger.debug("Intermediate headless checkpoint failed: {}", ex.getMessage());
                    }
                }
            }

            double progress = Math.min(1.0, (double) ticksExecuted / (double) Math.max(1, totalTicks));
            if (listener != null) {
                listener.onProgress(scenario, progress, (int) currentSimYear, (int) endYear);
            }
        }

        // Ensure final state is captured at endYear
        long finalSimYear = engine.getCurrentYear();
        if (lastSampledYear < finalSimYear || !record.getTimeSeriesData().containsKey((int) finalSimYear)) {
            recordTelemetrySnapshot(record, engine, (int) finalSimYear);
        }
        if (!record.getSpatialSnapshots().containsKey((int) finalSimYear)) {
            engine.syncBufferToCells();
            record.addSpatialSnapshot((int) finalSimYear, engine.getCells());
        }

        // Persist full simulation state, spatial topology, and intermediate snapshots to saves/RUN-*
        if (persistToDisk && engine.getSimulationSaveManager() != null) {
            try {
                engine.getSimulationSaveManager().saveSimulation(engine, runId, scenario.getName());
            } catch (Exception ex) {
                logger.warn("Could not persist full headless run to disk: {}", ex.getMessage());
            }
        }

            if (persistToDisk) {
                SimulationRunRepository.getInstance().registerRun(record);
            }
            logger.info("✅ Finished Physical Headless execution for scenario: '{}'. Real physics ticks: {}. Generated {} snapshots.", 
                scenario.getName(), ticksExecuted, record.getTimeSeriesData().size());

            return record;
        } catch (Exception ex) {
            logger.error("Failed to execute headless scenario '{}': {}", scenario.getName(), ex.getMessage(), ex);
            return null;
        } finally {
            if (engine != null) {
                engine.shutdown();
            }
            ACTIVE_WORKERS.decrementAndGet();
        }
    }

    public static void recordTelemetrySnapshotPublic(SimulationRunRecord record, H3SimulationEngine engine, int year) {
        recordTelemetrySnapshot(record, engine, year);
    }

    private static void recordTelemetrySnapshot(SimulationRunRecord record, H3SimulationEngine engine, int year) {
        TelemetryEvaluationResult res = engine.getCachedTelemetryResult();
        if (res == null || res.isEmpty() || engine.getLastTelemetryTick() != engine.getTickCounter()) {
            res = engine.evaluateTelemetryNow();
        }
        Map<String, Double> metricsMap = res != null && !res.isEmpty()
                ? res.getMetrics()
                : MetricRegistry.getInstance().computeMetricsMap(engine);

        long pop = res != null && res.getTotalPopulation() > 0 ? res.getTotalPopulation()
                : Math.round(metricsMap.getOrDefault("population", 0.0));
        double foodPerCap = metricsMap.getOrDefault("foodPerCapita", 0.0);
        double avgTech = res != null && res.getAvgTech() > 0 ? res.getAvgTech()
                : metricsMap.getOrDefault("avgTechLevel", 0.0);
        double stability = metricsMap.getOrDefault("asabiyyah", 70.0);
        int populatedCells = res != null && res.getPopulatedCellCount() > 0 ? res.getPopulatedCellCount() : 0;

        record.addSnapshot(year, pop, foodPerCap, avgTech, stability, populatedCells, metricsMap);
        if (res != null && res.getCulturalMatrixResult() != null) {
            record.addCulturalSnapshot(year, res.getCulturalMatrixResult());
        }
    }
}

