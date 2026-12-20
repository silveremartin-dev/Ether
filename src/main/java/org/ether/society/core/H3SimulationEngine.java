/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.analytics.SimulationHistoryCoordinator;
import org.ether.society.config.Configuration;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.CultureKernel;
import org.ether.society.core.dod.DemographicKernel;
import org.ether.society.core.dod.EnvironmentalKernel;
import org.ether.society.core.dod.StatisticsKernel;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.profiling.SimulationProfiler;
import org.ether.society.core.telemetry.CompiledTelemetryPlan;
import org.ether.society.core.telemetry.TelemetryAstCompiler;
import org.ether.society.core.telemetry.TelemetryEvaluationResult;
import org.ether.society.core.telemetry.TelemetrySubscription;
import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.events.EventSystem;
import org.ether.society.events.SimulationTickListener;
import org.ether.society.model.Scenario;
import org.ether.society.model.ScenarioTimeline;
import org.ether.society.network.ClusterCoordinator;
import org.ether.society.persistence.SimulationPersistenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * <h1>H3SimulationEngine</h1>
 * <p>
 * Core operational simulation engine for the Ether planetary and civilizational framework.<br>
 * Orchestrates the multi-scale simulation loop, Data-Oriented Design (DOD) kernels, Tier 1/2
 * physical and cliodynamic pipelines, event triggers, and historical snapshot recording.
 * </p>
 * <p>
 * Lifecycle and tick execution are coordinated via {@link H3EngineLifecycleAndTickCoordinator},
 * buffer synchronization and scenario shocks via {@link H3BufferAndEventCoordinator}, and
 * macro-social/thermodynamic telemetry via {@link SimulationMetricsAggregator}.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see H3EngineLifecycleAndTickCoordinator
 * @see H3BufferAndEventCoordinator
 * @see SimulationPipeline
 * @see SimulationMetricsAggregator
 */
public final class H3SimulationEngine implements ISimulationEngine {

    private static final Logger logger = LoggerFactory.getLogger(H3SimulationEngine.class);

    final Configuration config;
    final SimulationTimeCoordinator timeManager;
    final EventSystem eventSystem;
    final SimulationHistoryCoordinator historyManager;
    final List<Polity> nations = new CopyOnWriteArrayList<>();
    final SimulationPersistenceService simulationSaveManager;

    // DOD Layer
    final SimulationProfiler profiler = new SimulationProfiler();
    WorldBuffer worldBuffer;
    AgentBuffer agentBuffer;
    final DemographicKernel demographicKernel;
    final CultureKernel cultureKernel;
    final EnvironmentalKernel environmentalKernel;
    final StatisticsKernel statisticsKernel;
    final SimulationPipeline simulationPipeline;
    final SimulationMetricsAggregator metricsAggregator;

    long lastTickTime = 0;
    double currentTPS = 0;
    float currentGini = 0;
    float currentGDP = 0;
    float currentLifeExpectancy = 0;
    float currentFertility = 0;
    int[] densityDistribution = new int[20];

    // High-performance single-pass global aggregate cache (volatile for safe UI reads)
    volatile long cachedTotalPopulation = -1;
    volatile double cachedTotalFood = -1;
    volatile double cachedPotableWater = -1;
    volatile float cachedBiomassNatural = -1;
    volatile double cachedResourceCapital = -1;
    volatile long lastCacheTick = -1;

    List<H3Cell> cells;
    Scenario currentScenario;
    final Set<String> firedScenarioEventKeys = new HashSet<>();

    /**
     * Marks a {@link org.ether.society.model.ClimateEvent} (e.g., immediately executed in God Mode)
     * as already triggered so it stays in the scenario chronology without double-firing on subsequent ticks.
     *
     * @param evt triggered climate event
     */
    public void markScenarioEventFired(org.ether.society.model.ClimateEvent evt) {
        if (evt != null) {
            firedScenarioEventKeys.add(evt.computeScenarioEventKey());
        }
    }

    /**
     * Restores the engine tick counter when loading a persisted simulation save.
     *
     * @param restoredTick tick index restored from metadata
     */
    public void restoreTickCounter(int restoredTick) {
        this.tickCounter = Math.max(0, restoredTick);
    }
    SimulationPerformanceConfig performanceConfig = new SimulationPerformanceConfig(true);
    ClusterCoordinator clusterManager;
    private ScheduledExecutorService executorService;
    final AtomicBoolean running = new AtomicBoolean(false);
    final AtomicBoolean pauseAtNextEvent = new AtomicBoolean(false);
    private double speedMultiplier = 1.0;
    Runnable onTickCallback;
    volatile int tickCounter = 0;
    final List<SimulationTickListener> tickListeners = new CopyOnWriteArrayList<>();

    private TemporalScale temporalScale = TemporalScale.DAILY;

    final ExecutorService saveExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Ether-AutoSave-Thread");
        t.setDaemon(true);
        return t;
    });
    long lastAutoSaveTimeMs = 0;

    /**
     * Constructs a new {@link H3SimulationEngine} with the specified configuration.
     *
     * @param config global simulation configuration
     */
    public H3SimulationEngine(Configuration config) {
        this.config = config;
        this.timeManager = new SimulationTimeCoordinator(config.simulation().startYear());
        this.eventSystem = new EventSystem();
        this.historyManager = new SimulationHistoryCoordinator();
        this.simulationSaveManager = new SimulationPersistenceService();
        this.demographicKernel = new DemographicKernel();
        this.cultureKernel = new CultureKernel();
        this.environmentalKernel = new EnvironmentalKernel();
        this.statisticsKernel = new StatisticsKernel();
        this.simulationPipeline = new SimulationPipeline(
                demographicKernel, cultureKernel, environmentalKernel);
        this.metricsAggregator = new SimulationMetricsAggregator(this);
        initialize();
    }

    public EventSystem getEventSystem() { return eventSystem; }

    public ScenarioTimeline getTimeline() {
        return eventSystem != null ? eventSystem.getTimeline() : null;
    }

    public void setTimeline(ScenarioTimeline timeline) {
        if (eventSystem != null) {
            eventSystem.setTimeline(timeline);
        }
    }

    private void initialize() {
        logger.info("Initializing H3 simulation engine (idle state)...");
        this.cells = new ArrayList<>();
        nations.clear();
        this.worldBuffer = new WorldBuffer(0);
        this.agentBuffer = new AgentBuffer(0);
    }

    /**
     * Initializes the engine state, spatial Hilbert curve ordering, DOD buffers, and kernels from a scenario.
     *
     * @param scenario target scenario configuration
     * @param cells    spatial H3 cell list
     */
    public void initializeFromScenario(Scenario scenario, List<H3Cell> cells) {
        H3EngineLifecycleAndTickCoordinator.initializeFromScenario(this, scenario, cells);
    }

    public void setCurrentScenario(Scenario currentScenario) {
        this.currentScenario = currentScenario;
        if (this.eventSystem != null) {
            this.eventSystem.setScenario(currentScenario);
        }
    }
    public Scenario getCurrentScenario() { return currentScenario; }

    public SimulationPerformanceConfig getPerformanceConfig() { return performanceConfig; }
    public void setPerformanceConfig(SimulationPerformanceConfig performanceConfig) { this.performanceConfig = performanceConfig; }

    @Override
    public void start() {
        if (running.getAndSet(true)) return;
        startGameLoop();
    }

    @Override
    public void pause() {
        if (!running.getAndSet(false)) return;
        if (executorService != null) {
            executorService.shutdownNow();
            try {
                executorService.awaitTermination(200, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void reset() {
        pause();
        SimulationPipeline.resetGlobalSimulationState();
        firedScenarioEventKeys.clear();
        this.tickCounter = 0;
        this.lastCacheTick = -1;
        if (eventSystem != null) {
            eventSystem.reset();
        }
        timeManager.reset(config.simulation().startYear());
        historyManager.reset();
        initialize();
    }

    @Override
    public void setSpeed(int multiplier) { setSpeed((double) multiplier); }

    @Override
    public void setSpeed(double multiplier) {
        this.speedMultiplier = Math.max(0.01, multiplier);
        if (running.get()) {
            pause();
            start();
        }
    }

    @Override
    public int getSpeed() { return (int) Math.round(speedMultiplier); }

    @Override
    public double getSpeedMultiplier() { return speedMultiplier; }

    @Override
    public SimulationTimeCoordinator getTimeManager() { return timeManager; }

    public long getCurrentYear() { return timeManager != null ? timeManager.getCurrentYear() : 0; }

    @Override
    public boolean isRunning() { return running.get(); }

    @Override
    public void setPauseAtNextEvent(boolean pause) { this.pauseAtNextEvent.set(pause); }

    @Override
    public boolean isPauseAtNextEvent() { return this.pauseAtNextEvent.get(); }

    public List<H3Cell> getCells() { return cells; }

    /**
     * Replaces the active H3 cell list and re-initializes the DOD buffers accordingly.
     *
     * @param newCells new list of H3 cells
     */
    public void setCells(List<H3Cell> newCells) {
        H3EngineLifecycleAndTickCoordinator.setCells(this, newCells);
    }

    public void saveSimulation(String saveName) { saveSimulation(null, saveName); }

    public void saveSimulation(String saveId, String saveName) {
        boolean wasRunning = running.get();
        if (wasRunning) pause();
        simulationSaveManager.saveSimulation(this, saveId, saveName);
        if (wasRunning) start();
    }

    public void loadSimulation(String saveId) {
        boolean wasRunning = running.get();
        if (wasRunning) pause();
        simulationSaveManager.loadSimulation(saveId, this);
    }

    private void startGameLoop() {
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdownNow();
        }
        executorService = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "H3SimulationEngine-Thread");
            t.setDaemon(true);
            return t;
        });
        long delay = (speedMultiplier >= 999.0)
                ? 1L
                : Math.max(1L, Math.round(config.simulation().tickRateMs() / Math.max(0.01, speedMultiplier)));
        executorService.scheduleWithFixedDelay(this::tick, 0, delay, TimeUnit.MILLISECONDS);
    }

    public void shutdown() {
        running.set(false);
        if (executorService != null && !executorService.isShutdown()) executorService.shutdownNow();
        if (saveExecutor != null && !saveExecutor.isShutdown()) saveExecutor.shutdownNow();
        if (simulationPipeline != null) simulationPipeline.close();
        if (historyManager != null) historyManager.shutdown();
    }

    public void setClusterManager(ClusterCoordinator clusterManager) {
        this.clusterManager = clusterManager;
        if (this.clusterManager != null && this.worldBuffer != null) this.clusterManager.setWorldBuffer(this.worldBuffer);
    }
    public ClusterCoordinator getClusterManager() { return clusterManager; }
    public void setOnTickCallback(Runnable callback) { this.onTickCallback = callback; }

    public void addTickListener(SimulationTickListener listener) {
        if (listener != null) tickListeners.add(listener);
    }

    public void removeTickListener(SimulationTickListener listener) {
        if (listener != null) tickListeners.remove(listener);
    }

    public List<SimulationTickListener> getTickListeners() {
        return Collections.unmodifiableList(tickListeners);
    }

    public SimulationProfiler getProfiler() { return profiler; }
    public long getTickCounter() { return tickCounter; }

    public TemporalScale getTemporalScale() { return temporalScale; }
    public void setTemporalScale(TemporalScale scale) {
        if (scale != null) {
            this.temporalScale = scale;
            logger.info("Temporal scale updated to: {}", scale);
        }
    }

    private void tick() {
        H3EngineLifecycleAndTickCoordinator.executeTick(this);
    }

    @Override
    public void stepForward(int ticks) {
        H3EngineLifecycleAndTickCoordinator.stepForward(this, ticks);
    }

    @Override
    public void stepBackward(int ticks) { H3EngineLifecycleAndTickCoordinator.stepBackward(this, ticks); }

    @Override
    public void seekToEnd() { H3EngineLifecycleAndTickCoordinator.seekToEnd(this); }

    /**
     * Seeks simulation state and world snapshots to the specified tick index.
     *
     * @param targetTicks target tick index
     */
    public void seekToTick(long targetTicks) {
        H3EngineLifecycleAndTickCoordinator.seekToTick(this, targetTicks);
    }

    /** Synchronizes DOD {@link WorldBuffer} arrays into {@link H3Cell} entity instances. */
    public void syncBufferToCells() {
        H3BufferAndEventCoordinator.syncBufferToCells(worldBuffer, cells, performanceConfig);
    }

    /** Synchronizes domain states from {@link H3Cell} objects back into {@link WorldBuffer} and {@link AgentBuffer}. */
    public void syncCellsToBuffer() {
        H3BufferAndEventCoordinator.syncCellsToBuffer(worldBuffer, agentBuffer, cells, performanceConfig);
    }

    /** Updates cached scalar aggregates in a single fused $O(N)$ cache-aligned pass over {@link WorldBuffer}. */
    public void updateGlobalAggregatesCache() {
        H3EngineLifecycleAndTickCoordinator.updateGlobalAggregatesCache(this);
    }

    public long getTotalPopulation() {
        if (lastCacheTick != tickCounter) updateGlobalAggregatesCache();
        return cachedTotalPopulation >= 0 ? cachedTotalPopulation : 0L;
    }

    public double getTotalFood() {
        if (lastCacheTick != tickCounter) updateGlobalAggregatesCache();
        return cachedTotalFood >= 0.0 ? cachedTotalFood : 0.0;
    }

    public long getPopulatedCellCount() {
        if (worldBuffer == null) return 0;
        long count = 0; float[] pop = worldBuffer.getHumanPopulation();
        for (int i = 0; i < worldBuffer.getCapacity(); i++) { if (pop[i] > 0.1f) count++; }
        return count;
    }

    public List<Polity> getNations() { return nations; }
    public SimulationHistoryCoordinator getHistoryManager() { return historyManager; }
    public double getCurrentTPS() { return currentTPS; }

    public float getTotalBiomassNatural() {
        if (lastCacheTick == tickCounter && cachedBiomassNatural >= 0) return cachedBiomassNatural;
        if (worldBuffer == null) return 0;
        float total = 0; float[] bio = worldBuffer.getBiomassNatural();
        for (int i = 0; i < worldBuffer.getCapacity(); i++) total += bio[i];
        return total;
    }

    public float getAverageTechnology() {
        return metricsAggregator != null ? (float) metricsAggregator.getEmergentTechnologyLevel() : 1.0f;
    }

    public float getCurrentGini() { telemetryCoordinator.refreshUnbufferedMetricsIfStale(this); return currentGini; }
    public int[] getDensityDistribution() { return densityDistribution; }
    public float getCurrentGDP() { telemetryCoordinator.refreshUnbufferedMetricsIfStale(this); return currentGDP; }
    public float getCurrentLifeExpectancy() { telemetryCoordinator.refreshUnbufferedMetricsIfStale(this); return currentLifeExpectancy; }
    public float getCurrentFertility() { telemetryCoordinator.refreshUnbufferedMetricsIfStale(this); return currentFertility; }

    // --- EXTENDED CLIODYNAMIC & PHYSICAL METRICS (Delegated to SimulationMetricsAggregator) ---
    public double getEnergyCaptured() { return metricsAggregator.getEnergyCaptured(); } public double getResourceDepletionRate() { return metricsAggregator.getResourceDepletionRate(); } public double getEnergyPerCapita() { return metricsAggregator.getEnergyPerCapita(); }
    public double getFoodPerCapita() { return metricsAggregator.getFoodPerCapita(); } public double getBiomassDomesticated() { return metricsAggregator.getBiomassDomesticated(); } public double getPotableWaterTotal() { return metricsAggregator.getPotableWaterTotal(); }
    public double getRemainingResourcesRatio() { return metricsAggregator.getRemainingResourcesRatio(); } public double getSystemicEntropy() { return metricsAggregator.getSystemicEntropy(); } public double getPollutionLevel() { return metricsAggregator.getPollutionLevel(); }
    public double getOccupiedTerritoryArea() { return metricsAggregator.getOccupiedTerritoryArea(); } public double getOffspringPercentage() { return metricsAggregator.getOffspringPercentage(); } public double getAgeAtFirstChild() { return metricsAggregator.getAgeAtFirstChild(); }
    public double getImmigrationRate() { return metricsAggregator.getImmigrationRate(); } public double getEducationLevel() { return metricsAggregator.getEducationLevel(); } public double getHappinessIndex() { return metricsAggregator.getHappinessIndex(); }
    public double getConflictLevel() { return metricsAggregator.getConflictLevel(); } public int getCityStatesCount() { return metricsAggregator.getCityStatesCount(); } public double getInstitutionalMaturity() { return metricsAggregator.getInstitutionalMaturity(); }
    public double getDivisionOfLaborIndex() { return metricsAggregator.getDivisionOfLaborIndex(); } public double getEroiAlimentaire() { return metricsAggregator.getEroiAlimentaire(); } public double getNetSurplusFraction() { return metricsAggregator.getNetSurplusFraction(); }
    public double getTrophicMultiplier() { return metricsAggregator.getTrophicMultiplier(); } public double getBiomassMobilizedPerCapitaKg() { return metricsAggregator.getBiomassMobilizedPerCapitaKg(); } public int getMaxHierarchyLevel() { return metricsAggregator.getMaxHierarchyLevel(); }
    public long getLargestCulturalUnitSize() { return metricsAggregator.getLargestCulturalUnitSize(); } public double getLargestOrganizationComplexity() { return metricsAggregator.getLargestOrganizationComplexity(); } public double getLargestOrganizationEntropy() { return metricsAggregator.getLargestOrganizationEntropy(); }
    public double getKardashevScale() { return metricsAggregator.getKardashevScale(); } public double getBuiltCapitalTotal() { return metricsAggregator.getBuiltCapitalTotal(); } public double getEliteFormationRatio() { return metricsAggregator.getEliteFormationRatio(); }
    public double getElderCapitalShare() { return metricsAggregator.getElderCapitalShare(); } public double getLandRentIndex() { return metricsAggregator.getLandRentIndex(); } public long getToolsCount() { return metricsAggregator.getToolsCount(); }
    public long getProductsCount() { return metricsAggregator.getProductsCount(); } public double getSystemComplexityIndex() { return metricsAggregator.getSystemComplexityIndex(); } public double getReconstructionCapabilityIndex() { return metricsAggregator.getReconstructionCapabilityIndex(); }
    public double getSystemInterdependenceIndex() { return metricsAggregator.getSystemInterdependenceIndex(); } public int[] getAgePyramid() { return metricsAggregator.getAgePyramid(); } public double getShannonBandwidth() { return metricsAggregator.getShannonBandwidth(); }
    public double getCollectiveMemoryStock() { return metricsAggregator.getCollectiveMemoryStock(); } public double getInnovationDiffusionSpeed() { return metricsAggregator.getInnovationDiffusionSpeed(); } public double getKnowledgeDecayRate() { return metricsAggregator.getKnowledgeDecayRate(); }
    public double getSoilNPKQuality() { return metricsAggregator.getSoilNPKQuality(); } public double getCarbonFootprint() { return metricsAggregator.getCarbonFootprint(); } public double getWildBiodiversityIndex() { return metricsAggregator.getWildBiodiversityIndex(); }
    public double getWetBulbSafetyMargin() { return metricsAggregator.getWetBulbSafetyMargin(); } public double getEliteOverproductionIndex() { return metricsAggregator.getEliteOverproductionIndex(); } public double getFiscalStressIndex() { return metricsAggregator.getFiscalStressIndex(); }
    public double getGeopoliticalTension() { return metricsAggregator.getGeopoliticalTension(); } public double getCollapseVulnerability() { return metricsAggregator.getCollapseVulnerability(); } public double getAverageAsabiyyah() { return metricsAggregator.getAverageAsabiyyah(); }
    public double getPopulationSurvivalRate() { return metricsAggregator.getPopulationSurvivalRate(); } public double getUrbanizationRate() { return metricsAggregator.getUrbanizationRate(); } public double getLiteracyRate() { return metricsAggregator.getLiteracyRate(); }
    public double getAtmosphericCO2Ppm() { return metricsAggregator.getAtmosphericCO2Ppm(); } public double getTemperatureAnomaly() { return metricsAggregator.getTemperatureAnomaly(); }

    private final H3SimulationTelemetryCoordinator telemetryCoordinator = new H3SimulationTelemetryCoordinator();
    long initialPopulationBaseline = -1L;
    double initialCo2Baseline = 280.0;

    /** @return {@code true} if headless or GUI telemetry subscription is active */
    public boolean isHeadlessTelemetrySubscribed() { return telemetryCoordinator.isHeadlessTelemetrySubscribed(); }
    public void setHeadlessTelemetrySubscribed(boolean subscribed) { telemetryCoordinator.setHeadlessTelemetrySubscribed(subscribed); }

    /** @return immutable active telemetry subscription */
    public TelemetrySubscription getTelemetrySubscription() { return telemetryCoordinator.getTelemetrySubscription(); }
    public void setTelemetrySubscription(TelemetrySubscription subscription) {
        telemetryCoordinator.setTelemetrySubscription(subscription);
        if (subscription != null && !subscription.isEmpty() && worldBuffer != null) {
            evaluateTelemetryNow();
            if (historyManager != null && historyManager.getHistory().getSnapshots().size() == 1) {
                historyManager.getHistory().clear();
                historyManager.captureSnapshot(this);
            }
        }
    }

    /** @return pre-compiled topological DAG evaluation plan */
    public CompiledTelemetryPlan getCompiledTelemetryPlan() { return telemetryCoordinator.getCompiledTelemetryPlan(); }

    /** @return most recent memoized telemetry evaluation output (or {@link TelemetryEvaluationResult#EMPTY}) */
    public TelemetryEvaluationResult getCachedTelemetryResult() { return telemetryCoordinator.getCachedTelemetryResult(); }

    /** @return simulation tick index at which {@link #cachedTelemetryResult} was last evaluated */
    public long getLastTelemetryTick() { return telemetryCoordinator.getLastTelemetryTick(); }

    public TelemetryEvaluationResult evaluateTelemetryNow() {
        TelemetryEvaluationResult res = telemetryCoordinator.evaluateTelemetryNow(
                worldBuffer, agentBuffer, cells, nations, statisticsKernel,
                tickCounter, currentScenario, timeManager, initialPopulationBaseline, initialCo2Baseline, currentTPS);

        int mask = telemetryCoordinator.getCompiledTelemetryPlan() != null
                ? telemetryCoordinator.getCompiledTelemetryPlan().getInputMask() : 0;
        if ((mask & CompiledTelemetryPlan.MASK_POP_FOOD_WATER) != 0) {
            this.lastCacheTick = tickCounter;
            this.cachedTotalPopulation = res.getTotalPopulation();
            this.cachedTotalFood = res.getTotalFood();
            this.cachedPotableWater = res.getPotableWater();
            this.cachedBiomassNatural = (float) res.getNaturalBiomass();
        }
        if ((mask & CompiledTelemetryPlan.MASK_ENERGY_CAPITAL) != 0) {
            this.cachedResourceCapital = res.getBuiltCapitalTotal();
        }
        if (res.getGdp() > 0.0f) this.currentGDP = res.getGdp();
        if (res.getGini() > 0.0f) this.currentGini = res.getGini();
        if (res.getLifeExpectancy() > 0.0f) this.currentLifeExpectancy = res.getLifeExpectancy();
        if (res.getFertility() > 0.0f) this.currentFertility = res.getFertility();
        if (res.getDensityDistribution().length > 0) this.densityDistribution = res.getDensityDistribution();
        return res;
    }

    public WorldBuffer getWorldBuffer() { return worldBuffer; }
    public void setWorldBuffer(WorldBuffer worldBuffer) { this.worldBuffer = worldBuffer; }
    public AgentBuffer getAgentBuffer() { return agentBuffer; }
    public SimulationPersistenceService getSimulationSaveManager() { return simulationSaveManager; }

    public long getLastCacheTick() { return lastCacheTick; }
    public double getCachedPotableWater() { return cachedPotableWater; }
    public double getCachedResourceCapital() { return cachedResourceCapital; }
    public SimulationMetricsAggregator getMetricsAggregator() { return metricsAggregator; }
}
