/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.core.dod.*;
import org.ether.society.core.profiling.SimulationProfiler;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.model.Scenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * High-Performance Declarative Simulation Pipeline.
 * Orchestrates deterministic phase transitions for physical, demographic, and cliodynamic sub-systems
 * using Data-Oriented Design (DOD) buffers and single-pass cellular kernel fusion.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
public class SimulationPipeline implements AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(SimulationPipeline.class);

    private final DemographicKernel demographicKernel;
    private final UrbanKernel urbanKernel;
    private final CultureKernel cultureKernel;
    private final EnvironmentalKernel environmentalKernel;
    private final FluxKernel fluxKernel;
    // Ether v2 unified universal laws
    private final ActivityAllocationKernel activityAllocationKernel = new ActivityAllocationKernel();
    private final ThermodynamicCapitalKernel thermodynamicCapitalKernel = new ThermodynamicCapitalKernel();
    private final NetworkFlowKernel networkFlowKernel = new NetworkFlowKernel();

    private Scenario configuredScenario;
    private final TypeBEnginePassRunner typeBPassRunner = new TypeBEnginePassRunner();

    private NativeWorldArena cachedNativeArena = null;
    private int cachedNativeArenaCapacity = -1;
    private int cachedNativeArenaAgentCapacity = -1;
    private float[] cachedPopBeforeEngines = null;
    private boolean[] cachedModifiedScratch = null;
    private float[] cachedCohortSumScratch = null;
    private java.util.Map<Long, Integer> cachedH3ToSlot = null;
    private long cachedH3FirstIndex = 0L;
    private int cachedH3SlotCapacity = -1;

    public SimulationPipeline(DemographicKernel demographicKernel,
                              UrbanKernel urbanKernel,
                              CultureKernel cultureKernel,
                              EnvironmentalKernel environmentalKernel) {
        this(demographicKernel, urbanKernel, cultureKernel, environmentalKernel, new FluxKernel());
    }

    public SimulationPipeline(DemographicKernel demographicKernel,
                              UrbanKernel urbanKernel,
                              CultureKernel cultureKernel,
                              EnvironmentalKernel environmentalKernel,
                              FluxKernel fluxKernel) {
        this.demographicKernel = demographicKernel != null ? demographicKernel : new DemographicKernel();
        this.urbanKernel = urbanKernel != null ? urbanKernel : new UrbanKernel();
        this.cultureKernel = cultureKernel != null ? cultureKernel : new CultureKernel();
        this.environmentalKernel = environmentalKernel != null ? environmentalKernel : new EnvironmentalKernel();
        this.fluxKernel = fluxKernel != null ? fluxKernel : new FluxKernel();
    }

    /**
     * Resets all mutable static simulation states, caches, and registers to guarantee strict inter-scenario isolation.
     */
    public static void resetGlobalSimulationState() {
        TypeBEnginePassRunner.resetGlobalSimulationState();
    }

    /**
     * Configures and JIT-compiles active Type B scenario theories into a single fused execution kernel.
     * Also binds all underlying physical and cliodynamic RNGs to the scenario seed.
     *
     * @param scenario the active simulation scenario
     */
    public void configureScenario(Scenario scenario) {
        this.configuredScenario = scenario;

        long sSeed = scenario != null && scenario.getSeed() != 0L ? scenario.getSeed() : 42L;
        if (this.cultureKernel != null) {
            this.cultureKernel.resetState();
            long cSeed = scenario != null && scenario.getCulturalSeed() != 0L ? scenario.getCulturalSeed() : sSeed;
            this.cultureKernel.setBaseSeed(cSeed);
        }
        if (this.demographicKernel != null) {
            this.demographicKernel.setBaseSeed(sSeed);
        }
        typeBPassRunner.configure(scenario, sSeed);
    }

    /**
     * Releases any cached off-heap Panama FFM native arena owned by this pipeline.
     */
    @Override
    public void close() {
        if (cachedNativeArena != null) {
            cachedNativeArena.close();
            cachedNativeArena = null;
            cachedNativeArenaCapacity = -1;
            cachedNativeArenaAgentCapacity = -1;
        }
    }

    /**
     * Executes the complete deterministic cliodynamic pipeline for a single monthly simulation tick
     * directly from conserved physical and biological buffers, with zero synthetic technology input.
     */
    public void executeTick(H3SimulationEngine engine,
                            WorldBuffer worldBuffer,
                            AgentBuffer agentBuffer,
                            SimulationProfiler profiler,
                            SimulationPerformanceConfig perfConfig,
                            long dtSlow) {
        if (worldBuffer == null) return;

        Scenario activeScenario = engine != null ? engine.getCurrentScenario() : null;
        if (activeScenario != configuredScenario) {
            configureScenario(activeScenario);
        }

        if (activeScenario != null) {
            worldBuffer.setOrganismProfile(activeScenario.resolveOrganismProfile());
        }
        if (engine != null && engine.getTimeManager() != null) {
            worldBuffer.setCurrentYear(engine.getCurrentYear());
        } else if (activeScenario != null) {
            worldBuffer.setCurrentYear(activeScenario.getStartDateYear());
        }
        worldBuffer.setSimulationTick(engine != null ? engine.getTickCounter() : 0L);
        worldBuffer.setDemographicKernelManaged(agentBuffer != null);
        worldBuffer.setHostileEnvironment(activeScenario != null
                && org.ether.society.engines.tier1.PressurizedHabitatEngine.isHostileEnvironment(activeScenario.getPlanetPreset()));

        SimulationTimeStep timeStep = SimulationTimeStep.ofSeconds(dtSlow);
        double dtYears = timeStep.dtYears();
        double dtMonthly = timeStep.dtMonths();
        worldBuffer.setLastTickDtYears(dtYears);

        // Ensure planetary static geophysics rasters are populated once per WorldBuffer (Earth + Mars/Moon/Mercury/Venus/Titan)
        if (!worldBuffer.isStaticGeophysicsLoaded()) {
            String planetKey = (activeScenario != null && activeScenario.getPlanetPreset() != null
                    && activeScenario.getPlanetPreset().getCanonicalPlanet() != null)
                    ? activeScenario.getPlanetPreset().getCanonicalPlanet() : "earth";
            org.ether.society.data.StaticGeophysicsRasterLoader.populateWorldBuffer(worldBuffer, planetKey);
        }

        // --- Phase 1: Ether v2 Six Coupled Universal Laws (100% Reversible, Pure-Flux, Anisotropic G_ij) ---
        profiler.beginPhase("3_DemographicsAndCulture");
        boolean executedNative = false;
        if (perfConfig != null && perfConfig.getExecutionEngineMode() == org.ether.society.config.SimulationPerformanceConfig.ExecutionEngineMode.RUST_NATIVE
                && org.ether.society.core.dod.NativeRustBridge.isNativeAvailable() && agentBuffer != null) {
            try {
                int cap = worldBuffer.getCapacity();
                int aCap = agentBuffer.getCapacity();
                if (cachedNativeArena == null || cachedNativeArenaCapacity != cap || cachedNativeArenaAgentCapacity != aCap) {
                    if (cachedNativeArena != null) {
                        cachedNativeArena.close();
                    }
                    cachedNativeArena = new NativeWorldArena(cap, aCap);
                    cachedNativeArenaAgentCapacity = aCap;
                    cachedNativeArenaCapacity = cap;
                }
                long sSeed = activeScenario != null && activeScenario.getSeed() != 0L ? activeScenario.getSeed() : 42L;
                long cSeed = cultureKernel.getBaseSeed();
                long tickCount = engine != null ? engine.getTickCounter() : 1L;
                float dtY = timeStep.dtYearsF();
                float dtSec = timeStep.dtSecondsF();

                // Run Law 1 & Law 2 before native demographic pass so reversible theta_i & 100kyr climate drive harvest
                environmentalKernel.tick(worldBuffer, 0, timeStep);
                activityAllocationKernel.tick(worldBuffer, timeStep);

                cachedNativeArena.syncFromJavaBuffers(worldBuffer, agentBuffer);
                cachedNativeArena.tickPhase1(dtY, dtSec, demographicKernel.getTargetCohortSize(), sSeed,
                        cultureKernel.getDiffusionRate(), cultureKernel.getForcingRate(), cultureKernel.getMutationRate(),
                        cSeed, tickCount);
                cachedNativeArena.syncToJavaBuffers(worldBuffer, agentBuffer);

                // Run Law 3 (Pure-Flux Bi-Class Capital) & Law 5 (Anisotropic G_ij Trade/Migration/Knowledge)
                thermodynamicCapitalKernel.tick(worldBuffer, timeStep);
                networkFlowKernel.tick(worldBuffer, timeStep);
                executedNative = true;
            } catch (Throwable t) {
                logger.warn("Native Rust execution encountered an issue, falling back to Java SIMD: {}", t.getMessage());
                executedNative = false;
            }
        }

        if (!executedNative) {
            environmentalKernel.tick(worldBuffer, 0, timeStep);
            activityAllocationKernel.tick(worldBuffer, timeStep);
            if (agentBuffer != null) {
                demographicKernel.tick(worldBuffer, agentBuffer, timeStep);
            }
            thermodynamicCapitalKernel.tick(worldBuffer, timeStep);
            networkFlowKernel.tick(worldBuffer, timeStep);
            if (agentBuffer != null) {
                cultureKernel.tick(worldBuffer, agentBuffer, timeStep);
            }
        }

        profiler.endPhase("3_DemographicsAndCulture");

        // Snapshot living human population prior to Tier 1 & Tier 2 passes so any exogenous/cliodynamic
        // demographic changes (SEIR epidemics, wet-bulb lethality, warfare, SDT crises) are closed onto AgentBuffer.mass
        int wbCap = worldBuffer.getCapacity();
        if (agentBuffer != null && worldBuffer.getHumanPopulation() != null) {
            if (cachedPopBeforeEngines == null || cachedPopBeforeEngines.length < wbCap) {
                cachedPopBeforeEngines = new float[wbCap];
            }
            System.arraycopy(worldBuffer.getHumanPopulation(), 0, cachedPopBeforeEngines, 0, wbCap);
        }

        worldBuffer.captureInitialBiomassNaturalIfUnset();

        // --- Phase 1b: Stratum 1 Biophysical Engines (Thermodynamics, Degradation, Pollution, Metallurgy) ---
        boolean useRustNative = perfConfig != null
                && perfConfig.getExecutionEngineMode() == org.ether.society.config.SimulationPerformanceConfig.ExecutionEngineMode.RUST_NATIVE;
        profiler.beginPhase("3b_Tier1Biophysical");
        typeBPassRunner.executeActiveTier1Engines(worldBuffer, dtYears, dtMonthly, activeScenario, useRustNative);
        profiler.endPhase("3b_Tier1Biophysical");

        // --- Phase 1c: Stratum 2 Universal Cross-Taxa Collective Law Operators ---
        profiler.beginPhase("3c_CollectiveLawOperators");
        typeBPassRunner.executeActiveCollectiveLawOperators(worldBuffer, dtYears, dtMonthly, activeScenario, useRustNative, cachedNativeArena);
        profiler.endPhase("3c_CollectiveLawOperators");

        // --- Phase 2: Active Cliodynamic Sub-Systems (Data-Oriented DoD) ---
        profiler.beginPhase("4_ProceduralEngines");

        boolean runTier2 = perfConfig == null || perfConfig.isEnableTier2Cliodynamics();
        if (runTier2) {
            WorldBuffer wb = (engine != null && engine.getWorldBuffer() != null) ? engine.getWorldBuffer() : worldBuffer;
            typeBPassRunner.executeActiveTypeBEngines(wb, dtYears, dtMonthly, activeScenario);

            // Law 6: Endogenous Polity Genesis, Conductance-Bounded Borders, War-Fiscal Co-Evolution & Fragmentation
            if (engine != null && engine.getNations() != null) {
                long sSeed = activeScenario != null && activeScenario.getSeed() != 0L ? activeScenario.getSeed() : 42L;
                org.ether.society.core.dod.PolityEvolutionEngine.tick(engine.getNations(), wb, null, sSeed, dtYears);
            }

            if (engine != null && engine.getNations() != null && !engine.getNations().isEmpty()) {
                long[] h3Idx = wb.getH3Indexes();
                long firstH3 = (h3Idx != null && h3Idx.length > 0) ? h3Idx[0] : 0L;
                if (cachedH3ToSlot == null || cachedH3SlotCapacity != wb.getCapacity() || cachedH3FirstIndex != firstH3) {
                    cachedH3ToSlot = new java.util.HashMap<>(wb.getCapacity());
                    if (h3Idx != null) {
                        for (int s = 0; s < wb.getCapacity() && s < h3Idx.length; s++) {
                            if (h3Idx[s] != 0L) cachedH3ToSlot.put(h3Idx[s], s);
                        }
                    }
                    cachedH3SlotCapacity = wb.getCapacity();
                    cachedH3FirstIndex = firstH3;
                }
                for (org.ether.society.database.Polity p : engine.getNations()) {
                    if (p != null) p.syncBufferIndices(cachedH3ToSlot);
                }
                java.util.Map<String, Boolean> states = activeScenario != null ? activeScenario.getTypeBEngineStates() : null;
                // Always update macro Polity state (asabiyyah, eliteOverproduction, politicalInstability) when
                // CliodynamicsEngine or cellular-only TurchinGoldstoneSDTEngine is active.
                if (states == null
                        || Boolean.TRUE.equals(states.get("CliodynamicsEngine"))
                        || Boolean.TRUE.equals(states.get("TurchinGoldstoneSDTEngine"))) {
                    org.ether.society.engines.tier2.theories.CliodynamicsEngine.updateCliodynamics(engine.getNations(), wb, dtYears);
                }
                if (states == null || Boolean.TRUE.equals(states.get("WarDiplomacyEngine"))) {
                    if (wb.getCapacity() > 0) {
                        org.ether.society.engines.tier2.theories.WarDiplomacyEngine.processGeopoliticalConflicts(
                                engine.getNations(), wb, cachedH3ToSlot, activeScenario, dtYears);
                    }
                }
                if (states == null || Boolean.TRUE.equals(states.get("SovereignTreasuryBondEngine"))) {
                    org.ether.society.engines.tier2.theories.SovereignTreasuryBondEngine.processPolityFiscalCycles(engine.getNations(), wb, dtYears);
                }
            }
        }

        // Enforce strict demographic mass conservation closure between WorldBuffer.humanPopulation and AgentBuffer.mass
        if (agentBuffer != null && cachedPopBeforeEngines != null && worldBuffer.getHumanPopulation() != null) {
            if (cachedModifiedScratch == null || cachedModifiedScratch.length < wbCap) {
                cachedModifiedScratch = new boolean[wbCap];
                cachedCohortSumScratch = new float[wbCap];
            }
            H3BufferSyncHelper.reconcileEngineDemographicDeltas(
                    worldBuffer, agentBuffer, cachedPopBeforeEngines, wbCap, dtYears,
                    cachedModifiedScratch, cachedCohortSumScratch);
        }
        org.ether.society.core.dod.InvariantConservationGuard.enforcePositivityAndBounds(worldBuffer);

        profiler.endPhase("4_ProceduralEngines");
    }
}
