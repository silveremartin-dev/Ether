/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.NativeRustBridge;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.telemetry.CompiledTelemetryPlan;
import org.ether.society.core.telemetry.TelemetryEvaluationResult;
import org.ether.society.core.telemetry.TelemetrySubscription;
import org.ether.society.data.DODDataGenerator;
import org.ether.society.database.H3Cell;
import org.ether.society.events.DomainEventBus;
import org.ether.society.events.SimulationTickEvent;
import org.ether.society.events.SimulationTickListener;
import org.ether.society.model.Scenario;
import org.ether.society.network.spatial.H3SpatialPartitioner;
import org.ether.society.ui.execution.ExecutionContextHardwareHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.prefs.Preferences;

/**
 * Package-private coordinator handling scenario initialization, Data-Oriented Design (DOD) buffer
 * allocation, multi-scale tick execution, timeline seeking, and single-pass scalar reductions
 * for {@link H3SimulationEngine}.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see H3SimulationEngine
 */
final class H3EngineLifecycleAndTickCoordinator {

    private static final Logger logger = LoggerFactory.getLogger(H3EngineLifecycleAndTickCoordinator.class);

    private H3EngineLifecycleAndTickCoordinator() {
        // Static package-private helper
    }

    /**
     * Initializes the engine state, Hilbert spatial ordering, DOD buffers, and kernels from a scenario.
     *
     * @param engine   owning {@link H3SimulationEngine}
     * @param scenario target scenario configuration
     * @param cells    spatial H3 cell list
     */
    static void initializeFromScenario(H3SimulationEngine engine, Scenario scenario, List<H3Cell> cells) {
        logger.info("Initializing from scenario: {}", scenario.getName());
        if (engine.isRunning()) engine.pause();
        SimulationPipeline.resetGlobalSimulationState();
        engine.currentScenario = scenario;
        engine.performanceConfig = scenario != null ? scenario.toPerformanceConfig() : new SimulationPerformanceConfig(true);
        try {
            String defaultHw = ExecutionContextHardwareHelper.isSimdAvailable() ? "JAVA_VECTOR_SIMD" : "CPU_JIT";
            String hwPref = Preferences.userRoot().node("org/ether/society/ui").get("ether_hardware_mode", defaultHw);
            if ("NATIVE_RUST".equalsIgnoreCase(hwPref) && NativeRustBridge.isNativeAvailable()) {
                engine.performanceConfig.setExecutionEngineMode(SimulationPerformanceConfig.ExecutionEngineMode.RUST_NATIVE);
            } else if ("CPU_JIT".equalsIgnoreCase(hwPref) || "GPU_OFF".equalsIgnoreCase(hwPref)) {
                engine.performanceConfig.setExecutionEngineMode(SimulationPerformanceConfig.ExecutionEngineMode.JAVA_STANDARD);
            } else {
                engine.performanceConfig.setExecutionEngineMode(SimulationPerformanceConfig.ExecutionEngineMode.JAVA_VECTOR_SIMD);
            }
        } catch (Throwable t) {
            logger.debug("Falling back to standard execution engine in restricted or headless context: {}", t.getMessage());
        }

        engine.cells = cells;
        double dtDays = (scenario != null && scenario.getTemporalResolutionDays() > 0) ? scenario.getTemporalResolutionDays() : 30.0;
        engine.timeManager.setTimeStep(SimulationTimeStep.ofDays(dtDays));
        engine.timeManager.getAdaptiveTimeStepController().setEnabled(scenario != null && scenario.isAdaptiveTimeStepEnabled());
        engine.timeManager.reset((int) scenario.getStartDateYear());
        engine.firedScenarioEventKeys.clear();
        engine.tickCounter = 0;
        engine.lastCacheTick = -1;

        if (engine.eventSystem != null) {
            engine.eventSystem.reset();
            engine.eventSystem.setScenario(scenario);
            engine.eventSystem.setEnableHistoricalMilestones(true);
            if (scenario != null) {
                engine.eventSystem.setSeed(scenario.getSeed());
                engine.eventSystem.setEnableRandomEvents(scenario.isRandomEventsEnabled());
                engine.eventSystem.setEnableEarthHistoricalLeaders(scenario.isEarthHistoricalLeadersEnabled());
                engine.eventSystem.setEnableProceduralLeaders(scenario.isProceduralLeadersEnabled());
                engine.eventSystem.setEnableChronicleSingularityObserver(scenario.isChronicleSingularityObserverEnabled());
            } else {
                engine.eventSystem.setEnableRandomEvents(true);
            }
        }

        engine.nations.clear();
        H3SpatialPartitioner.sortCellsByHilbertCurve(cells);
        new PreComputePhase(scenario).execute(cells);
        H3BufferAndEventCoordinator.initializePoliticalEntities(cells, engine.nations, scenario);

        int cohortSize = scenario != null && scenario.getTargetCohortSize() > 0 ? scenario.getTargetCohortSize()
                : org.ether.society.model.AutoEpochScenarioHelper.calibrateDefaultTargetCohortSize(
                        scenario != null && scenario.getPlanetPreset() != null ? scenario.getPlanetPreset().getCanonicalPlanet() : "earth",
                        scenario != null ? scenario.getStartDateYear() : -8000L, scenario != null ? scenario.getInitialHumanCount() : 0L);
        long sSeed = scenario != null && scenario.getSeed() != 0L ? scenario.getSeed() : 42L;
        if (engine.demographicKernel != null) {
            engine.demographicKernel.setTargetCohortSize(cohortSize);
            engine.demographicKernel.setBaseSeed(sSeed);
        }
        if (engine.cultureKernel != null) {
            engine.cultureKernel.resetState();
            long cSeed = scenario != null && scenario.getCulturalSeed() != 0L ? scenario.getCulturalSeed() : sSeed;
            engine.cultureKernel.setBaseSeed(cSeed);
        }
        if (engine.simulationPipeline != null) {
            engine.simulationPipeline.configureScenario(scenario);
        }

        // Deterministic scenario isolation: reset non-SPI router caches (SPI engines reset via SimulationPipeline -> SimulationEngineRegistry.resetAll)
        org.ether.society.engines.tier2.theories.TradeNetworkRouter.resetCumulativeStats();

        setupBuffersAndInitialStatistics(engine, cohortSize);

        if (engine.clusterManager != null) {
            engine.clusterManager.setWorldBuffer(engine.worldBuffer);
        }
        if (engine.historyManager != null) {
            engine.historyManager.reset();
            double stepDays = scenario.getTemporalResolutionDays() > 0.0
                    ? scenario.getTemporalResolutionDays()
                    : (org.ether.society.model.PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR / 12.0);
            long durationYears = Math.max(0L, scenario.getEndDateYear() - scenario.getStartDateYear());
            long plannedTicks = durationYears > 0L
                    ? Math.max(1L, (long) Math.ceil((durationYears * org.ether.society.model.PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR) / stepDays))
                    : 0L;
            org.ether.society.config.SnapshotPolicy policy = engine.performanceConfig != null
                    ? engine.performanceConfig.getSnapshotPolicy()
                    : scenario.toPerformanceConfig().getSnapshotPolicy();
            engine.historyManager.configureSnapshotPolicy(policy, plannedTicks, cells != null ? cells.size() : 0);
            engine.historyManager.captureSnapshot(engine);
            engine.historyManager.captureWorldSnapshot(engine);
        }
    }

    /**
     * Replaces the active H3 cell list and re-initializes the DOD buffers accordingly.
     *
     * @param engine   owning {@link H3SimulationEngine}
     * @param newCells new list of H3 cells
     */
    static void setCells(H3SimulationEngine engine, List<H3Cell> newCells) {
        if (engine.isRunning()) engine.pause();
        engine.cells = newCells;
        engine.nations.clear();
        if (newCells != null && !newCells.isEmpty()) {
            if (engine.currentScenario != null) {
                new PreComputePhase(engine.currentScenario).execute(newCells);
            } else {
                H3BufferAndEventCoordinator.initializePopulation(newCells, engine.currentScenario, engine.nations);
            }
            int cohortSize = engine.currentScenario != null && engine.currentScenario.getTargetCohortSize() > 0
                    ? engine.currentScenario.getTargetCohortSize()
                    : org.ether.society.model.AutoEpochScenarioHelper.calibrateDefaultTargetCohortSize(
                            engine.currentScenario != null && engine.currentScenario.getPlanetPreset() != null ? engine.currentScenario.getPlanetPreset().getCanonicalPlanet() : "earth",
                            engine.currentScenario != null ? engine.currentScenario.getStartDateYear() : -8000L,
                            engine.currentScenario != null ? engine.currentScenario.getInitialHumanCount() : 0L);
            if (engine.demographicKernel != null) engine.demographicKernel.setTargetCohortSize(cohortSize);
            setupBuffersAndInitialStatistics(engine, cohortSize);
        } else {
            engine.worldBuffer = new WorldBuffer(0);
            engine.agentBuffer = new AgentBuffer(0);
        }
    }

    /** Allocates DOD {@link WorldBuffer} and {@link AgentBuffer} arenas and evaluates baseline telemetry. */
    static void setupBuffersAndInitialStatistics(H3SimulationEngine engine, int cohortSize) {
        long initialPop = engine.currentScenario != null ? engine.currentScenario.getInitialHumanCount() : 1_000_000L;
        int estimatedAgents = (int) Math.max(engine.cells.size(), Math.min(10_000_000L, initialPop / Math.max(1, cohortSize)));
        engine.worldBuffer = new WorldBuffer(engine.cells.size());
        if (engine.currentScenario != null && engine.currentScenario.getPlanetRadiusKm() > 0.0) {
            engine.worldBuffer.setPlanetRadiusKm(engine.currentScenario.getPlanetRadiusKm());
        }
        int cDims = engine.currentScenario != null ? engine.currentScenario.getCultureVectorDimensions() : 9;
        int agentCapacity = Math.min(10_000_000, Math.max(8192, Math.max(engine.cells.size() * 24, estimatedAgents * 8)));
        engine.agentBuffer = new AgentBuffer(agentCapacity, cDims);
        DODDataGenerator.populateWorldBuffer(engine.cells, engine.worldBuffer);
        int appliedCohortSize = DODDataGenerator.initializeAgentBuffer(engine.worldBuffer, engine.agentBuffer, cohortSize,
                engine.currentScenario != null ? engine.currentScenario.getSeed() : 42L);
        if (engine.demographicKernel != null && appliedCohortSize != cohortSize) {
            engine.demographicKernel.setTargetCohortSize(appliedCohortSize);
        }

        engine.initialPopulationBaseline = initialPop;
        boolean hasPreset = engine.currentScenario != null && engine.currentScenario.getPlanetPreset() != null;
        double presetCo2 = hasPreset ? engine.currentScenario.getPlanetPreset().co2Ppm() : -1.0;
        boolean isEarthScenario = !hasPreset
                || "earth".equalsIgnoreCase(engine.currentScenario.getPlanetPreset().getCanonicalPlanet());
        if (hasPreset && (!isEarthScenario || presetCo2 > 0.0)) {
            // Respect explicit PlanetPreset CO2 (including 0.0 ppm on airless bodies like Moon/Mercury)
            engine.initialCo2Baseline = Math.max(0.0, presetCo2);
        } else if (isEarthScenario) {
            double histCo2 = engine.currentScenario != null ? org.ether.society.analytics.HistoricalValidationKernel
                    .getInterpolatedBenchmarkValue("co2Concentration", (double) engine.currentScenario.getStartDateYear()) : Double.NaN;
            engine.initialCo2Baseline = (Double.isNaN(histCo2) || histCo2 <= 0.0) ? 280.0 : histCo2;
        } else {
            engine.initialCo2Baseline = 0.0;
        }
        if (engine.worldBuffer != null && engine.initialCo2Baseline >= 50.0) {
            engine.worldBuffer.setGlobalCo2Ppm(engine.initialCo2Baseline);
        }
        if (!engine.getCompiledTelemetryPlan().isNoOp() && engine.worldBuffer != null) engine.evaluateTelemetryNow();
    }

    static void executeTick(H3SimulationEngine engine) {
        if (!engine.running.get()) return;
        long tickStartNanos = System.nanoTime();
        if (engine.lastTickTime != 0) {
            double diff = (tickStartNanos - engine.lastTickTime) / 1_000_000_000.0;
            if (diff > 0) {
                double instantTPS = 1.0 / diff;
                engine.currentTPS = (engine.currentTPS <= 0) ? instantTPS : (engine.currentTPS * 0.90 + instantTPS * 0.10);
            }
        }
        engine.lastTickTime = tickStartNanos;

        try {
            SimulationTimeStep step = engine.timeManager.getTimeStep();
            int stepDays = Math.max(1, (int) Math.round(step.dtDays()));
            final double dtTickSeconds = step.dtSeconds();

            // 1. Fast-scale temporal advancement
            engine.profiler.beginPhase("1_FastScaleFlux");
            int yearBeforeTick = engine.timeManager.getCurrentYear();
            engine.timeManager.advanceTick();
            boolean yearChanged = (engine.timeManager.getCurrentYear() != yearBeforeTick);
            engine.profiler.endPhase("1_FastScaleFlux");

            // 2. Slow-scale physicalist & cliodynamic dynamics
            boolean multiFreq = engine.performanceConfig != null
                    && engine.performanceConfig.isEnableMultiFreqClimateTicks()
                    && !engine.performanceConfig.isStrictDeterminism();
            int slowModulo = multiFreq ? Math.max(1, 30 / stepDays) : 1;
            boolean runSlowScale = (stepDays >= 30) || (engine.tickCounter % slowModulo == 0);

            if (runSlowScale) {
                if (engine.currentScenario != null && engine.timeManager.getCurrentYear() > engine.currentScenario.getEndDateYear()) {
                    logger.info("Simulation reached scenario target end date (Year {}). Auto-pausing.", engine.currentScenario.getEndDateYear());
                    if (engine.historyManager != null) {
                        H3BufferSyncHelper.syncBufferToCells(engine.worldBuffer, engine.cells, engine.performanceConfig);
                        engine.historyManager.captureSnapshot(engine);
                        engine.historyManager.captureWorldSnapshot(engine);
                    }
                    engine.pause();
                    return;
                }

                double dtSlowSeconds = multiFreq ? Math.max(dtTickSeconds, slowModulo * dtTickSeconds) : dtTickSeconds;
                long popBeforeTick = engine.getTotalPopulation();
                double capBeforeTick = engine.getCachedResourceCapital();
                double infoLogBeforeTick = computePopWeightedInfoLog(engine.worldBuffer);
                engine.simulationPipeline.executeTick(
                        engine, engine.worldBuffer, engine.agentBuffer,
                        engine.profiler, engine.performanceConfig, Math.round(dtSlowSeconds)
                );
                // Invalidate pre-tick scalar cache so telemetry, adaptive dt & logs read fresh post-tick values
                engine.lastCacheTick = -1;

                // 5. Statistics, Telemetry & History Snapshots (Zero-cost when unsubscribed or skipped by subsampling)
                TelemetrySubscription activeSub = engine.getTelemetrySubscription();
                CompiledTelemetryPlan telemetryPlan = engine.getCompiledTelemetryPlan();
                if (!telemetryPlan.isNoOp() && activeSub.shouldEvaluateAtTick(engine.tickCounter)) {
                    engine.profiler.beginPhase("5_StatisticsAndHistory");
                    TelemetryEvaluationResult evalRes = engine.evaluateTelemetryNow();
                    if (engine.historyManager != null) {
                        engine.historyManager.captureSnapshot(engine, evalRes);
                    }
                    engine.profiler.endPhase("5_StatisticsAndHistory");
                }

                if (engine.historyManager != null && engine.historyManager.shouldCaptureWorldSnapshot(engine.tickCounter, false, yearChanged)) {
                    H3BufferSyncHelper.syncBufferToCells(engine.worldBuffer, engine.cells, engine.performanceConfig);
                    engine.historyManager.captureWorldSnapshot(engine);
                }

                int eventCountBefore = engine.eventSystem.getEventQueueSize();
                int spatialEventsBefore = engine.eventSystem.getRecentSpatialEventCount();
                H3BufferAndEventCoordinator.checkScenarioClimateEvents(
                        engine.currentScenario, engine.timeManager, engine.tickCounter, engine.firedScenarioEventKeys,
                        engine.eventSystem, engine.worldBuffer, engine.agentBuffer);
                long tickTotalPop = engine.getTotalPopulation();
                engine.eventSystem.checkEvents(
                        engine.timeManager.getCurrentYear(), engine.timeManager.getCurrentMonth(), engine.timeManager.getCurrentDay(),
                        tickTotalPop, engine.getTotalFood(),
                        engine.worldBuffer, engine.agentBuffer, engine.nations);
                engine.eventSystem.checkCellEvents(
                        engine.timeManager.getCurrentYear(), engine.timeManager.getCurrentMonth(), engine.timeManager.getCurrentDay(),
                        engine.worldBuffer);
                engine.eventSystem.checkPhaseTransitions(
                        engine.timeManager.getCurrentYear(), engine.timeManager.getCurrentMonth(),
                        engine.worldBuffer, engine.nations, engine.currentScenario);
                engine.lastCacheTick = -1;
                tickTotalPop = engine.getTotalPopulation();
                int eventCountAfter = engine.eventSystem.getEventQueueSize();

                // Quantized adaptive multi-scale time-step update with severity-aware zoom-in & event pre-braking
                if (engine.timeManager.getAdaptiveTimeStepController().isEnabled()) {
                    AdaptiveTimeStepController.ShockSeverity shockSev = AdaptiveTimeStepController.resolveMaxSeverity(
                            engine.eventSystem.getRecentSpatialEventsSince(spatialEventsBefore));
                    double yearsToNextEvent = computeYearsToNextScheduledScenarioEvent(
                            engine.currentScenario, engine.timeManager.getCurrentYear() + engine.timeManager.getCurrentMonth() / 12.0);
                    double dtYrSafe = Math.max(1.0e-4, engine.timeManager.getTimeStep().dtYears());
                    double popRelRate = Math.abs(tickTotalPop - popBeforeTick) / Math.max(1.0, (double) popBeforeTick) / dtYrSafe;
                    double capAfterTick = engine.getCachedResourceCapital();
                    double capRelRate = (capBeforeTick > 1.0 && capAfterTick >= 0.0)
                            ? Math.abs(capAfterTick - capBeforeTick) / capBeforeTick / dtYrSafe : 0.0;
                    double infoLogAfterTick = computePopWeightedInfoLog(engine.worldBuffer);
                    double infoRelRate = Math.abs(infoLogAfterTick - infoLogBeforeTick) / dtYrSafe;
                    engine.timeManager.updateAdaptiveTimeStep(shockSev, yearsToNextEvent, popRelRate, capRelRate, infoRelRate);
                }

                if (engine.pauseAtNextEvent.get() && eventCountAfter > eventCountBefore) {
                    logger.info("[Step {}] Automatic simulation pause on event (pauseAtNextEvent=true)", engine.tickCounter);
                    engine.pause();
                }

                if (yearChanged) {
                    logger.info("[Step {}] Year {} Month {} | Pop: {} | TPS: {} it/s",
                            engine.tickCounter, engine.timeManager.getCurrentYear(),
                            String.format("%02d", engine.timeManager.getCurrentMonth() + 1),
                            String.format("%,d", tickTotalPop),
                            String.format("%.1f", engine.currentTPS));
                }
            }

            long eventTotalPop = engine.getTotalPopulation();
            if (engine.tickCounter > 0 && engine.tickCounter % 60 == 0) {
                autoSaveCheckpoint(engine);
            }
            engine.tickCounter++;

            SimulationTickEvent tickEvent = new SimulationTickEvent(
                    engine.tickCounter,
                    engine.timeManager.getCurrentYear(),
                    engine.timeManager.getCurrentMonth(),
                    eventTotalPop,
                    engine.currentTPS,
                    engine.currentGDP,
                    engine.currentGini,
                    yearChanged
            );

            for (SimulationTickListener listener : engine.tickListeners) {
                try {
                    listener.onTick(tickEvent);
                } catch (Exception ex) {
                    logger.error("Error notifying SimulationTickListener: {}", ex.getMessage(), ex);
                }
            }
            DomainEventBus.getInstance().publishNow(tickEvent);

            long tickDuration = System.nanoTime() - tickStartNanos;
            long renderStartNanos = System.nanoTime();
            if (engine.onTickCallback != null) {
                engine.onTickCallback.run();
            }
            long renderDuration = System.nanoTime() - renderStartNanos;
            engine.profiler.recordTick(tickDuration, renderDuration);
        } catch (Exception e) {
            logger.error("Error during simulation tick", e);
        }
    }

    /**
     * Advances simulation state deterministically by {@code ticks} steps while paused.
     *
     * @param engine owning {@link H3SimulationEngine}
     * @param ticks  number of steps to advance
     */
    static void stepForward(H3SimulationEngine engine, int ticks) {
        engine.pause();
        for (int i = 0; i < Math.max(1, ticks); i++) {
            if (engine.currentScenario != null && engine.timeManager.getCurrentYear() > engine.currentScenario.getEndDateYear()) {
                logger.info("stepForward terminating early: scenario target end date (Year {}) reached.", engine.currentScenario.getEndDateYear());
                break;
            }
            engine.running.set(true);
            try {
                executeTick(engine);
            } finally {
                if (!engine.running.get()) {
                    break;
                }
                engine.running.set(false);
            }
            if (engine.currentScenario != null && engine.timeManager.getCurrentYear() > engine.currentScenario.getEndDateYear()) {
                logger.info("stepForward terminating: scenario target end date (Year {}) reached after tick.", engine.currentScenario.getEndDateYear());
                break;
            }
        }
        engine.running.set(false);
        H3BufferSyncHelper.syncBufferToCells(engine.worldBuffer, engine.cells, engine.performanceConfig);
        if (engine.historyManager != null) {
            engine.historyManager.captureWorldSnapshot(engine);
            engine.historyManager.flushSnapshots();
        }
    }

    /**
     * Seeks simulation state and world snapshots to the specified tick index.
     *
     * @param engine      owning {@link H3SimulationEngine}
     * @param targetTicks target tick index
     */
    static void seekToTick(H3SimulationEngine engine, long targetTicks) {
        engine.pause();
        if (engine.historyManager == null || engine.cells == null || engine.cells.isEmpty()) return;
        float[] preRewindPop = (engine.worldBuffer != null && engine.worldBuffer.getHumanPopulation() != null)
                ? engine.worldBuffer.getHumanPopulation().clone() : null;
        H3BufferAndEventCoordinator.restoreWorldSnapshotAtTick(
                engine.historyManager, engine.cells, engine.worldBuffer, targetTicks);
        if (engine.worldBuffer != null && engine.agentBuffer != null && preRewindPop != null) {
            int cap = engine.worldBuffer.getCapacity();
            double dtYr = engine.worldBuffer.getLastTickDtYears() > 0.0 ? engine.worldBuffer.getLastTickDtYears() : (1.0 / 12.0);
            H3BufferSyncHelper.reconcileEngineDemographicDeltas(
                    engine.worldBuffer, engine.agentBuffer, preRewindPop, cap, dtYr, new boolean[cap], new float[cap]);
        }

        long initialYear = engine.currentScenario != null ? engine.currentScenario.getStartDateYear() : -20000;
        double stepDaysVal = (engine.currentScenario != null && engine.currentScenario.getTemporalResolutionDays() > 0)
                ? engine.currentScenario.getTemporalResolutionDays() : 1.0;
        double totalDays = targetTicks * stepDaysVal;
        double totalYears = org.ether.society.model.PhysicalUnitsHelper.daysToYears(totalDays);
        int elapsedWholeYears = (int) Math.floor(totalYears);
        double remainingDaysInYear = totalDays - org.ether.society.model.PhysicalUnitsHelper.yearsToDays(elapsedWholeYears);
        double daysPerMonth = org.ether.society.model.PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR / 12.0;
        int targetYear = (int) (initialYear + elapsedWholeYears);
        int targetMonth = Math.clamp((int) Math.floor(remainingDaysInYear / daysPerMonth), 0, 11);
        int targetDay = Math.clamp((int) Math.floor(remainingDaysInYear - targetMonth * daysPerMonth) + 1, 1, 31);
        engine.timeManager.setTime(targetYear, targetMonth, targetDay, targetTicks);
        engine.tickCounter = (int) targetTicks;
        engine.lastCacheTick = -1;

        if (engine.worldBuffer != null && engine.statisticsKernel != null) {
            engine.currentGini = engine.statisticsKernel.calculateGini(
                    engine.worldBuffer.getResourceCapital(), engine.worldBuffer.getHumanPopulation());
            engine.densityDistribution = engine.statisticsKernel.calculateDistribution(
                    engine.worldBuffer.getHumanPopulation(), 20, 1000.0f);
            engine.currentGDP = engine.statisticsKernel.calculateGDP(
                    engine.worldBuffer.getResourceCapital(), engine.worldBuffer.getHumanPopulation());
            if (engine.agentBuffer != null) {
                float foodPerCapVal = (float) engine.getFoodPerCapita();
                float foodSatVal = Math.min(1.0f, foodPerCapVal > 0 ? foodPerCapVal / 2.0f : 1.0f);
                engine.currentLifeExpectancy = engine.statisticsKernel.calculateLifeExpectancy(
                        engine.worldBuffer, foodSatVal);
                engine.currentFertility = engine.statisticsKernel.calculateFertilityRate(
                        engine.agentBuffer.getBirths(), engine.agentBuffer.getMass(), engine.agentBuffer.getActiveSlotLimit());
            }
        }
    }

    /**
     * Asynchronously persists a periodic simulation checkpoint at most once every 30 seconds.
     *
     * @param engine owning {@link H3SimulationEngine}
     */
    static void autoSaveCheckpoint(H3SimulationEngine engine) {
        if (engine.cells == null || engine.cells.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now - engine.lastAutoSaveTimeMs < 30_000L) {
            return;
        }
        engine.lastAutoSaveTimeMs = now;
        final int currentTick = engine.tickCounter;
        engine.saveExecutor.submit(() -> {
            try {
                engine.simulationSaveManager.saveCheckpoint(engine, currentTick);
            } catch (Exception ex) {
                logger.error("Failed to save periodic checkpoint", ex);
            }
        });
    }

    /**
     * Updates cached scalar aggregates in a single fused $O(N)$ cache-aligned pass over {@link WorldBuffer}.
     *
     * @param engine owning {@link H3SimulationEngine}
     */
    static void updateGlobalAggregatesCache(H3SimulationEngine engine) {
        WorldBuffer wb = engine.worldBuffer;
        if (wb == null) return;
        int cap = wb.getCapacity();
        float[] pop = wb.getHumanPopulation();
        float[] food = wb.getFoodResource();
        float[] water = wb.getWaterResource();
        float[] bio = wb.getBiomassNatural();
        float[] res = wb.getResourceCapital();

        double sumPop = 0.0;
        double sumFood = 0.0;
        double sumWater = 0.0;
        float sumBio = 0.0f;
        double sumRes = 0.0;

        for (int i = 0; i < cap; i++) {
            if (pop != null && pop[i] > 0.0f) sumPop += pop[i];
            if (food != null) sumFood += food[i];
            if (water != null) sumWater += water[i];
            if (bio != null) sumBio += bio[i];
            if (res != null) sumRes += res[i];
        }

        engine.cachedTotalPopulation = Math.round(sumPop);
        engine.cachedTotalFood = sumFood;
        engine.cachedPotableWater = sumWater;
        engine.cachedBiomassNatural = sumBio;
        engine.cachedResourceCapital = sumRes;
        engine.lastCacheTick = engine.tickCounter;
    }

    static void stepBackward(H3SimulationEngine engine, int ticks) {
        engine.pause();
        if (engine.historyManager != null && engine.cells != null && !engine.cells.isEmpty()) {
            seekToTick(engine, Math.max(0, engine.timeManager.getTotalTicks() - ticks));
        }
    }

    static void seekToEnd(H3SimulationEngine engine) {
        engine.pause();
        if (engine.historyManager != null && !engine.historyManager.getWorldSnapshots().isEmpty()) {
            seekToTick(engine, engine.historyManager.getWorldSnapshots().lastKey());
        } else if (engine.currentScenario != null) {
            double totalDays = Math.max(0.0, (engine.currentScenario.getEndDateYear() - engine.currentScenario.getStartDateYear())
                    * org.ether.society.model.PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR);
            double stepDays = Math.max(1.0, engine.currentScenario.getTemporalResolutionDays());
            seekToTick(engine, Math.round(totalDays / stepDays));
        }
    }

    private static double computePopWeightedInfoLog(WorldBuffer wb) {
        if (wb == null || wb.getCapacity() == 0) {
            return 0.0;
        }
        float[] pop = wb.getHumanPopulation();
        float[] infoLog = wb.getInformationBitsLog();
        if (pop == null || infoLog == null) {
            return 0.0;
        }
        double sumPop = 0.0;
        double sumWeighted = 0.0;
        int cap = wb.getCapacity();
        for (int i = 0; i < cap; i++) {
            double p = pop[i];
            if (p > 0.0) {
                sumPop += p;
                sumWeighted += p * infoLog[i];
            }
        }
        return sumPop > 0.0 ? (sumWeighted / sumPop) : 0.0;
    }

    private static double computeYearsToNextScheduledScenarioEvent(Scenario scenario, double currentDecimalYear) {
        if (scenario == null || scenario.getClimateEvents() == null || scenario.getClimateEvents().isEmpty()) {
            return Double.POSITIVE_INFINITY;
        }
        double minDelta = Double.POSITIVE_INFINITY;
        for (org.ether.society.model.ClimateEvent ev : scenario.getClimateEvents()) {
            if (ev == null) continue;
            double delta = ev.getYear() - currentDecimalYear;
            if (delta > 0.0 && delta < minDelta) {
                minDelta = delta;
            }
        }
        return minDelta;
    }
}
