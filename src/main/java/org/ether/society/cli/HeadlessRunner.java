/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.cli;

import org.ether.society.benchmark.EmpiricalEngineBenchmarkRunner;
import org.ether.society.benchmark.RealPlanetaryEngineBenchmarkRunner;
import org.ether.society.config.Configuration;
import org.ether.society.config.ConfigurationLoader;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.SimulationPipeline;
import org.ether.society.core.profiling.SimulationProfiler;
import org.ether.society.data.SampleDataGenerator;
import org.ether.society.database.H3Cell;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.generation.ProceduralGenerator;
import org.ether.society.i18n.I18n;
import org.ether.society.model.Scenario;
import org.ether.society.network.ClusterCoordinator;
import org.ether.society.network.cluster.ClusterSnapshotService;
import org.ether.society.network.cluster.WorkerGPUOffloader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Paths;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Headless &amp; CLI Execution Engine Runner for Master Servers and Worker Nodes.
 * Delegates CLI option parsing to {@link HeadlessCliOptions} and scenario matching
 * to {@link HeadlessScenarioResolver}.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class HeadlessRunner {

    private static final Logger logger = LoggerFactory.getLogger(HeadlessRunner.class);
    private static final Preferences i18nPrefs = Preferences.userNodeForPackage(I18n.class);
    private static final Preferences themePrefs = Preferences.userRoot().node("org/ether/society/ui");

    public enum CliEngineMode {
        RUST_NATIVE,
        JAVA_VECTOR_SIMD,
        CPU_JIT,
        SAFE_FALLBACK
    }

    /**
     * CLI entry point.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        run(args);
    }

    /**
     * Executes the headless simulation or cluster worker lifecycle from CLI arguments.
     *
     * @param args command-line arguments
     */
    public static void run(String[] args) {
        System.out.println("================================================================================");
        System.out.println("           ETHER PLANETARY SIMULATION ENGINE — HIGH-PERFORMANCE CLI             ");
        System.out.println("================================================================================");

        HeadlessCliOptions opts = HeadlessCliOptions.parse(args, i18nPrefs, themePrefs);
        switch (opts.earlyAction) {
            case HELP -> {
                HeadlessCliOptions.printHelp();
                return;
            }
            case BENCHMARK_REAL -> {
                RealPlanetaryEngineBenchmarkRunner.runBenchmarks();
                return;
            }
            case BENCHMARK_DOD -> {
                EmpiricalEngineBenchmarkRunner.runBenchmarks();
                return;
            }
            default -> {
            }
        }

        configureRuntimePreferences(opts);

        try {
            ClusterCoordinator clusterManager = startClusterIfEnabled(opts);
            if (opts.isClusterMode && opts.clusterRole == ClusterCoordinator.ClusterRole.WORKER) {
                runWorkerNodeBlocking(clusterManager);
                return;
            }

            SimulationPipeline.resetGlobalSimulationState();
            Configuration config = ConfigurationLoader.loadDefault();
            H3SimulationEngine engine = new H3SimulationEngine(config);

            Scenario scenario = HeadlessScenarioResolver.resolveAndConfigure(opts);
            SimulationPerformanceConfig effectivePerfConfig = scenario.toPerformanceConfig();
            effectivePerfConfig.setParallelThreadCount(opts.threadCount);
            effectivePerfConfig.setExecutionEngineMode(switch (opts.engineMode) {
                case RUST_NATIVE -> SimulationPerformanceConfig.ExecutionEngineMode.RUST_NATIVE;
                case JAVA_VECTOR_SIMD -> SimulationPerformanceConfig.ExecutionEngineMode.JAVA_VECTOR_SIMD;
                case CPU_JIT, SAFE_FALLBACK -> SimulationPerformanceConfig.ExecutionEngineMode.JAVA_STANDARD;
            });

            int ticksToRun = opts.ticksExplicitlySet ? opts.ticksToRun : scenario.calculateScenarioTicks();
            if (!opts.ticksExplicitlySet) {
                logger.info("Computed Scenario Duration: {} ticks (from Year {} to Year {})",
                        ticksToRun, scenario.getStartDateYear(), scenario.getEndDateYear());
            }

            int effectiveRes = resolveEffectiveResolution(opts, scenario);
            scenario.setH3Resolution(effectiveRes);
            printConfigurationSummary(opts, effectivePerfConfig, scenario, effectiveRes);

            List<H3Cell> cells = buildGridCells(scenario, effectiveRes);
            if (clusterManager != null) {
                clusterManager.setTotalGridCellCount(cells.size());
                clusterManager.dispatchScenarioToCluster(scenario);
                engine.setClusterManager(clusterManager);
            }


            System.out.printf("Initializing grid with %,d cells (H3 Res: %d)...%n", cells.size(), effectiveRes);
            org.ether.society.config.SnapshotPolicy snapshotPolicy = opts.toSnapshotPolicy();
            effectivePerfConfig.setSnapshotPolicy(snapshotPolicy);
            engine.initializeFromScenario(scenario, cells);
            // Re-apply CLI performance config AFTER initializeFromScenario so explicit RUST_NATIVE / threadCount / snapshotPolicy are preserved
            engine.setPerformanceConfig(effectivePerfConfig);
            if (engine.getHistoryManager() != null) {
                if (opts.saveEnabled) {
                    String saveTarget = opts.customSaveName != null ? opts.customSaveName : "Headless_" + opts.scenarioName;
                    java.nio.file.Path liveSnapDir = org.ether.society.config.EtherPaths.getSavesDir()
                            .resolve(saveTarget).resolve("snapshots");
                    engine.getHistoryManager().setSnapshotsDiskDir(liveSnapDir);
                }
                engine.getHistoryManager().configureSnapshotPolicy(snapshotPolicy, ticksToRun, cells.size());
            }
            // Always-on tick-by-tick full telemetry decoupled from spatial SnapshotPolicy
            engine.setTelemetrySubscription(org.ether.society.core.telemetry.TelemetrySubscription.allCanonicalBenchmarks(1));

            int remainingTicks = ticksToRun;
            if (opts.resumeFromPath != null && !opts.resumeFromPath.isBlank()) {
                java.nio.file.Path resumePath = java.nio.file.Paths.get(opts.resumeFromPath);
                if (!java.nio.file.Files.exists(resumePath)) {
                    resumePath = org.ether.society.config.EtherPaths.getSavesDir().resolve(opts.resumeFromPath);
                }
                HeadlessCheckpointResumeHelper.ResumeResult resumed =
                        HeadlessCheckpointResumeHelper.resumeEngineFromCheckpoint(engine, scenario, resumePath);
                remainingTicks = Math.max(0, ticksToRun - (int) resumed.resumedTick());
                System.out.printf("Resumed from '%s' at Tick %,d (Year %d, %,d prior telemetry rows); %,d ticks remaining.%n",
                        resumed.snapshotFile().getFileName(), resumed.resumedTick(), resumed.resumedYear(),
                        resumed.restoredTelemetryRows(), remainingTicks);
            }

            SimulationProfiler profiler = engine.getProfiler();
            profiler.reset();

            System.out.printf("Starting Headless Execution for %,d Ticks...%n", remainingTicks);
            long startNanos = System.nanoTime();
            if (remainingTicks > 0) {
                engine.stepForward(remainingTicks);
            }
            double totalSec = (System.nanoTime() - startNanos) / 1_000_000_000.0;
            double actualTPS = remainingTicks / Math.max(0.0001, totalSec);

            System.out.println("\n--------------------------------------------------------------------------------");
            System.out.printf("Headless Execution Completed in %.3f seconds!%n", totalSec);
            System.out.printf("Throughput      : %.2f TPS (Ticks Per Second)%n", actualTPS);
            System.out.printf("Cell Throughput : %,d cell-updates/sec%n", (long) (actualTPS * cells.size()));
            System.out.printf("Final Pop       : %,d humans (Year %d)%n",
                    engine.getTotalPopulation(), engine.getTimeManager().getCurrentYear());
            System.out.println("--------------------------------------------------------------------------------\n");

            if (opts.showProfile) {
                System.out.println(profiler.generateReport());
            }
            if (opts.saveEnabled) {
                persistRun(engine, opts);
            }
            if (opts.debug) {
                writeDebugDiagnostics(engine, scenario, opts);
            }
            if (opts.generateReport) {
                generateAndWriteHeadlessReport(engine, scenario, opts);
            }
            if (clusterManager != null) {
                clusterManager.stop();
            }
            engine.shutdown();
            System.out.println("Headless Engine Shutdown Complete.");
        } catch (Exception e) {
            logger.error("Fatal error during Headless simulation run", e);
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void configureRuntimePreferences(HeadlessCliOptions opts) {
        // Configure JVM ForkJoinPool thread limit for this process only without mutating persistent OS user Preferences
        System.setProperty("java.util.concurrent.ForkJoinPool.common.parallelism",
                opts.isSingleCore ? "1" : String.valueOf(opts.threadCount));
    }

    private static ClusterCoordinator startClusterIfEnabled(HeadlessCliOptions opts) throws Exception {
        if (!opts.isClusterMode) return null;
        ClusterCoordinator cm = new ClusterCoordinator(opts.clusterRole, opts.masterHost, opts.port, opts.secretToken);
        cm.setPartitionStrategy(opts.partitionStrategy);
        cm.setBarrierTimeoutMs(opts.barrierTimeoutMs);
        cm.setSyncInterval(opts.syncInterval);
        cm.setHeartbeatIntervalSec(opts.heartbeatIntervalSec);
        cm.setHeartbeatTimeoutSec(opts.heartbeatTimeoutSec);
        cm.setHaloExchangeEnabled(opts.haloExchangeEnabled);
        if (opts.workerNodeId != null && !opts.workerNodeId.isBlank()) cm.setCustomWorkerId(opts.workerNodeId);
        if (opts.workerCapacity != null && !opts.workerCapacity.isBlank()) cm.setCustomWorkerCapacity(opts.workerCapacity);
        if (opts.snapshotsEnabled && opts.clusterRole == ClusterCoordinator.ClusterRole.MASTER) {
            int clusterSnapCap = opts.toSnapshotPolicy().resolveTargetSnapshotCount(opts.ticksToRun, 40_000);
            ClusterSnapshotService snapMgr = new ClusterSnapshotService(Paths.get(opts.snapshotDir), clusterSnapCap);
            cm.setSnapshotManager(snapMgr);
            cm.setSnapshotIntervalTicks(opts.snapshotIntervalTicks > 0 ? opts.snapshotIntervalTicks : 50);
        }
        cm.start();
        logger.info("Headless Cluster Manager active (Role: {}).", opts.clusterRole);
        return cm;
    }

    private static void runWorkerNodeBlocking(ClusterCoordinator clusterManager) throws InterruptedException {
        final WorkerGPUOffloader gpuOffloader = new WorkerGPUOffloader();
        clusterManager.setWorkerComputeDelegate((buf, dt) -> gpuOffloader.computeChunk(buf, dt));
        System.out.println("Worker node listening for remote compute tasks from Master... (Press Ctrl+C to terminate)");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down worker node...");
            clusterManager.stop();
        }));
        while (true) {
            Thread.sleep(5000L);
        }
    }

    private static int resolveEffectiveResolution(HeadlessCliOptions opts, Scenario scenario) {
        if (opts.h3Resolution >= 0) return opts.h3Resolution;
        if (scenario.isClippingEnabled() && scenario.getH3Resolution() >= 5) return scenario.getH3Resolution();
        return scenario.getH3Resolution() > 0 ? scenario.getH3Resolution() : 4;
    }

    private static List<H3Cell> buildGridCells(Scenario scenario, int effectiveRes) {
        if (effectiveRes < 0) return SampleDataGenerator.generateEuropeSample();
        scenario.setH3Resolution(effectiveRes);
        return org.ether.society.core.ScenarioGridInitializer.initializeCellsForScenario(scenario, null, null);
    }

    private static void persistRun(H3SimulationEngine engine, HeadlessCliOptions opts) {
        try {
            String saveTarget = opts.customSaveName != null ? opts.customSaveName : "Headless_" + opts.scenarioName;
            System.out.printf("Persisting simulation save '%s'...%n", saveTarget);
            if (engine.getSimulationSaveManager() != null) {
                engine.getSimulationSaveManager().saveSimulation(engine, saveTarget, saveTarget);
                System.out.println("Simulation state successfully persisted to disk & database.");
            }
        } catch (Exception e) {
            logger.warn("Could not persist simulation save: {}", e.getMessage());
        }
    }

    private static void writeDebugDiagnostics(H3SimulationEngine engine, Scenario scenario, HeadlessCliOptions opts) {
        try {
            String saveTarget = opts.customSaveName != null ? opts.customSaveName : "Headless_" + opts.scenarioName;
            java.nio.file.Path saveDir = org.ether.society.config.EtherPaths.getSavesDir().resolve(saveTarget);
            java.nio.file.Path debugPath = org.ether.society.analytics.DebugDiagnosticsWriter.write(
                    engine, scenario.getName(), saveTarget, saveDir);
            System.out.printf("[--debug] Debug diagnostics written to: %s%n", debugPath.toAbsolutePath());
        } catch (Exception e) {
            logger.warn("Could not write debug.json: {}", e.getMessage());
        }
    }

    private static void generateAndWriteHeadlessReport(H3SimulationEngine engine, Scenario scenario, HeadlessCliOptions opts) {
        try {
            if (!opts.saveEnabled) {
                logger.info("Skipping disk-backed report reload because --no-save is active.");
                return;
            }
            String saveTarget = opts.customSaveName != null ? opts.customSaveName : "Headless_" + opts.scenarioName;
            var repo = org.ether.society.analytics.SimulationRunRepository.getInstance();
            org.ether.society.ui.analytics.ComparativeTelemetryDataLoader.ensureHistoryLoadedForSave(
                    saveTarget, scenario.getName(), repo);
            org.ether.society.analytics.SimulationRunRecord run = repo.getRun(saveTarget);
            if (run == null || run.getTimeSeriesData().isEmpty()) {
                run = org.ether.society.analytics.HeadlessBatchRunner.executeScenarioHeadless(
                        scenario, opts.computeEngineContributions);
            } else if (opts.computeEngineContributions && run.getEngineContributionReport() == null) {
                var contrib = org.ether.society.analytics.Tier2EngineContributionAnalyzer.analyze(scenario, true, run);
                if (contrib != null) {
                    run.setEngineContributionReport(contrib);
                    org.ether.society.analytics.Tier2EngineContributionAnalyzer.saveReport(
                            org.ether.society.config.EtherPaths.getSavesDir().resolve(saveTarget), contrib);
                }
            }
            if (run == null) return;

            final org.ether.society.analytics.SimulationRunRecord finalRun = run;
            org.ether.society.analytics.ScenarioBenchmarkItem item = new org.ether.society.analytics.ScenarioBenchmarkItem() {
                @Override public String getName() { return scenario.getName(); }
                @Override public String getRunId() { return finalRun.getRunId(); }
            };
            var audit = org.ether.society.analytics.GroundTruthAuditGenerator.generateMultiScenarioGroundTruthAudit(
                    List.of(item),
                    org.ether.society.analytics.HistoricalValidationKernel.InterpolationMethod.PCHIP_MONOTONE_CUBIC,
                    ignored -> finalRun);

            // 2D Spatial Fidelity Evaluation directly against empirical rasters on disk (Start / Mid / End)
            StringBuilder fullReport = new StringBuilder(audit.reportMarkdown());
            try {
                int startYear = (int) scenario.getStartDateYear();
                int actualEndYear = (engine != null && engine.getTimeManager() != null)
                        ? (int) engine.getTimeManager().getCurrentYear()
                        : (int) scenario.getEndDateYear();
                int midYear = startYear + (actualEndYear - startYear) / 2;
                int[] evalYears = (actualEndYear > startYear + 1)
                        ? new int[]{startYear, midYear, actualEndYear}
                        : new int[]{startYear, actualEndYear};
                String[] phaseLabels = (evalYears.length == 3)
                        ? new String[]{"Start", "Mid", "End"}
                        : new String[]{"Start", "End"};

                fullReport.append("\n## 🗺️ 4. Multi-Epoch 2D Empirical Spatial Raster Fidelity\n\n");
                fullReport.append("| Phase | Horizon Year | Ground-Truth Raster | Spatial Pearson r | SSIM | Jaccard Overlap | Dice Coeff | Spatial RMSE | Max Cell Delta | Lat/Lng Peak Delta |\n");
                fullReport.append("|:---:|:---:|:---|:---:|:---:|:---:|:---:|:---:|:---:|:---:|\n");

                // Resolve persisted .bin.gz spatial snapshots in saveDir/snapshots (Start / Mid / End)
                java.nio.file.Path saveBaseDir = (saveTarget != null && !saveTarget.isBlank())
                        ? new org.ether.society.persistence.SimulationPersistenceService()
                                .getSaveDirectory().resolve(saveTarget)
                        : null;
                java.nio.file.Path saveSnapshotsDir = (saveBaseDir != null && java.nio.file.Files.isDirectory(saveBaseDir.resolve("snapshots")))
                        ? saveBaseDir.resolve("snapshots")
                        : saveBaseDir;
                java.util.List<java.nio.file.Path> diskSnapshots = new java.util.ArrayList<>();
                if (saveSnapshotsDir != null && java.nio.file.Files.isDirectory(saveSnapshotsDir)) {
                    try (var st = java.nio.file.Files.list(saveSnapshotsDir)) {
                        st.filter(p -> p.getFileName().toString().startsWith("snapshot_tick_")
                                        && p.getFileName().toString().endsWith(".bin.gz"))
                                .sorted()
                                .forEach(diskSnapshots::add);
                    } catch (Exception scanEx) {
                        logger.debug("Optional snapshot directory scan skipped: {}", scanEx.getMessage());
                    }
                }

                for (int idx = 0; idx < evalYears.length; idx++) {
                    int yr = evalYears[idx];
                    var snapCells = finalRun.getSpatialSnapshotAt(yr);
                    if ((snapCells == null || snapCells.isEmpty()) && !diskSnapshots.isEmpty()) {
                        java.nio.file.Path snapFile = switch (idx) {
                            case 0 -> diskSnapshots.get(0);
                            default -> (idx == evalYears.length - 1)
                                    ? diskSnapshots.get(diskSnapshots.size() - 1)
                                    : diskSnapshots.get(diskSnapshots.size() / 2);
                        };
                        try {
                            byte[] rawState = org.ether.society.persistence.SimulationSaveIOHelper.readGzipBytes(snapFile);
                            var baseCells = engine.getCells();
                            if (baseCells != null && !baseCells.isEmpty() && rawState != null && rawState.length > 0) {
                                var tempWb = new org.ether.society.core.dod.WorldBuffer(baseCells.size());
                                org.ether.society.network.codec.WorldBufferWireCodec.decodeChunkInto(rawState, tempWb);
                                float[] snapPop = tempWb.getHumanPopulation();
                                java.util.List<org.ether.society.database.H3Cell> projected = new java.util.ArrayList<>(baseCells.size());
                                for (int cIdx = 0; cIdx < baseCells.size(); cIdx++) {
                                    var srcCell = baseCells.get(cIdx);
                                    var copy = new org.ether.society.database.H3Cell(srcCell.getH3Index(), srcCell.getLatitude(), srcCell.getLongitude());
                                    copy.setHumanPopulation(snapPop != null && cIdx < snapPop.length ? Math.max(0.0, snapPop[cIdx]) : 0.0);
                                    projected.add(copy);
                                }
                                snapCells = projected;
                            }
                        } catch (Exception snapEx) {
                            logger.warn("Snapshot reload failed for {}: {}", snapFile.getFileName(), snapEx.getMessage());
                        }
                    }
                    if ((snapCells == null || snapCells.isEmpty()) && idx == evalYears.length - 1) {
                        snapCells = engine.getCells();
                    }
                    if (snapCells == null || snapCells.isEmpty()) {
                        continue;
                    }
                    var boundedRef = org.ether.society.analytics.SpatialRasterFidelityAuditHelper
                            .loadEmpiricalDensityBoundedRaster(scenario, yr);
                    String refLabel = (boundedRef != null && boundedRef.image() != null)
                            ? String.format(java.util.Locale.US, "`%s` (%dx%d, ep %d)",
                                    boundedRef.regionKey(), boundedRef.image().getWidth(),
                                    boundedRef.image().getHeight(), boundedRef.resolvedEpoch())
                            : "`unavailable`";
                    var spatialComp = org.ether.society.analytics.SpatialRasterFidelityAuditHelper
                            .evaluateEndStateRasterFidelity(snapCells, scenario, yr);
                    fullReport.append(String.format(java.util.Locale.US,
                            "| %s | %d | %s | **%+.3f** | **%.3f** | **%.1f%%** | **%.1f%%** | %.2f | %.1f hab/km² | [%.2f°, %.2f°] |\n",
                            phaseLabels[idx], yr, refLabel,
                            spatialComp.getPearsonR(), spatialComp.getSsim(),
                            spatialComp.getJaccardIndex() * 100.0, spatialComp.getDiceCoefficient() * 100.0,
                            spatialComp.getRmse(), spatialComp.getMaxDeltaValue(),
                            spatialComp.getMaxDeltaLat(), spatialComp.getMaxDeltaLng()));
                }
                fullReport.append("\n> **Ground-Truth Source**: Automatic bounded regional high-res raster lookup (`data/maps/ether/<planet>/regions/`) with global `2048x1024` fallback.\n\n");
            } catch (Exception se) {
                logger.warn("Could not compute multi-epoch 2D spatial comparison: {}", se.getMessage());
            }

            System.out.println(fullReport.toString());

            java.nio.file.Path reportsDir = java.nio.file.Paths.get("target/reports");
            java.nio.file.Files.createDirectories(reportsDir);
            String safeFile = saveTarget.replaceAll("[^a-zA-Z0-9._-]", "_");
            java.nio.file.Path outFile = reportsDir.resolve("headless_report_" + safeFile + ".md");
            var histSnaps = (engine != null && engine.getHistoryManager() != null && engine.getHistoryManager().getHistory() != null)
                    ? engine.getHistoryManager().getHistory().getSnapshots()
                    : java.util.List.<org.ether.society.analytics.HistorySnapshot>of();
            if (histSnaps.size() >= 2) {
                java.io.File svgFile = reportsDir.resolve("headless_report_" + safeFile + "_evolution.svg").toFile();
                org.ether.society.analytics.TelemetryEvolutionChartGenerator.writeHistoryDashboardSvg(
                        "Ether Variable Evolution: " + scenario.getName(), histSnaps, svgFile);
                fullReport.append("\n## 📈 Variable Evolution Curves\n\n")
                        .append("![Simulation Variable Evolution](").append(svgFile.getName()).append(")\n\n");
            }
            java.nio.file.Files.writeString(outFile, fullReport.toString(), java.nio.charset.StandardCharsets.UTF_8);
            // Also persist report.md + report_evolution.svg directly inside the save directory when saved
            if (saveTarget != null && !saveTarget.isBlank()) {
                java.nio.file.Path saveDir = new org.ether.society.persistence.SimulationPersistenceService()
                        .getSaveDirectory().resolve(saveTarget);
                if (java.nio.file.Files.isDirectory(saveDir)) {
                    String saveReport = fullReport.toString().replace(
                            "headless_report_" + safeFile + "_evolution.svg", "report_evolution.svg");
                    java.nio.file.Files.writeString(saveDir.resolve("report.md"), saveReport,
                            java.nio.charset.StandardCharsets.UTF_8);
                    java.nio.file.Path srcSvg = reportsDir.resolve("headless_report_" + safeFile + "_evolution.svg");
                    if (java.nio.file.Files.exists(srcSvg)) {
                        java.nio.file.Files.copy(srcSvg, saveDir.resolve("report_evolution.svg"),
                                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            System.out.println("Headless comparative report written to: " + outFile.toAbsolutePath());
        } catch (Exception e) {
            logger.warn("Could not generate headless comparative report: {}", e.getMessage());
        }
    }

    private static void printConfigurationSummary(HeadlessCliOptions opts,
                                                   SimulationPerformanceConfig cfg,
                                                   Scenario scenario,
                                                   int effectiveRes) {
        System.out.println("Configuration Summary:");
        System.out.printf("   • Engine Backend      : %s%n", opts.engineMode);
        System.out.printf("   • Threading Mode      : %s (%d worker threads)%n",
                opts.isSingleCore ? "Single-Core" : "Multi-Core", opts.threadCount);
        System.out.printf("   • Topology Mode       : %s%n",
                opts.isClusterMode ? "Distributed Cluster (" + opts.clusterRole + ")" : "Local Standalone");
        System.out.printf("   • Strict Determinism  : %s%n", cfg.isStrictDeterminism() ? "ON" : "OFF");
        System.out.printf("   • Scenario Epoch      : %s (Start: %d, End: %d, H3 Res: %d)%n",
                opts.scenarioName, scenario.getStartDateYear(), scenario.getEndDateYear(), effectiveRes);
        System.out.println("--------------------------------------------------------------------------------");
    }
}
