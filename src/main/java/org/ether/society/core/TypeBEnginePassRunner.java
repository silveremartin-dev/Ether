/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.SimulationEngineModule;
import org.ether.society.core.engine.SimulationEngineRegistry;

import org.ether.society.engines.tier1.*;
import org.ether.society.engines.tier2.historical.*;
import org.ether.society.engines.tier2.theories.*;
import org.ether.society.model.Scenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Encapsulates JIT compilation, global state reset, and per-tick execution of pluggable
 * Tier 2 cliodynamic, macroeconomic, and historical scenario engines for {@link SimulationPipeline}.
 *
 * <p>Delegates engine execution dynamically to {@link SimulationEngineRegistry}, completely
 * eliminating hardcoded engine execution chains and manual reset lists.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see SimulationPipeline
 * @see SimulationEngineRegistry
 */
public final class TypeBEnginePassRunner {

    private static final Logger logger = LoggerFactory.getLogger(TypeBEnginePassRunner.class);
    private static final ThreadLocal<org.ether.society.core.engine.DerivativeAccumulator> THREAD_LOCAL_ACC =
            ThreadLocal.withInitial(org.ether.society.core.engine.DerivativeAccumulator::new);

    /**
     * Explicit Stratum 2 -> Stratum 3 consolidation ownership table preventing double-counting.
     * Whenever the owning Stratum 2 Collective Law Operator is enabled for a scenario, the
     * redundant legacy Stratum 3 engine is automatically skipped in Phase 2 (while remaining
     * runnable if the Stratum 2 operator is explicitly disabled for ablation or H0/H1 falsification).
     */
    private static final Map<String, String> CONSOLIDATED_BY_STRATUM_2 = Map.ofEntries(
            // Owned by CollectiveExergyCapitalOperator
            Map.entry("KummelAyresExergyEngine", "CollectiveExergyCapitalOperator"),
            Map.entry("WhiteEnergyEvolutionEngine", "CollectiveExergyCapitalOperator"),
            Map.entry("SmilMaterialTransitionsPureEngine", "CollectiveExergyCapitalOperator"),
            Map.entry("JevonsParadoxEngine", "CollectiveExergyCapitalOperator"),
            Map.entry("HotellingResourceDepletionEngine", "CollectiveExergyCapitalOperator"),
            Map.entry("World3CouplingEngine", "CollectiveExergyCapitalOperator"),
            Map.entry("World3HybridEngine", "CollectiveExergyCapitalOperator"),
            Map.entry("NordhausDiceHybridEngine", "CollectiveExergyCapitalOperator"),
            Map.entry("PhysicalLeontiefInputOutputEngine", "CollectiveExergyCapitalOperator"),
            Map.entry("BifurcationChaosEngine", "CollectiveExergyCapitalOperator"),
            // Owned by NonRivalInformationOperator
            Map.entry("CulturalSociologyEngine", "NonRivalInformationOperator"),
            Map.entry("TasmanianCulturalRegressionEngine", "NonRivalInformationOperator"),
            Map.entry("ArthurCombinatorialTechnologyEngine", "NonRivalInformationOperator"),
            Map.entry("InformationEntropyEngine", "NonRivalInformationOperator"),
            // Owned by CollectiveCooperationHierarchyOperator
            Map.entry("KinSelectionHamiltonEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("PriceMultilevelSelectionEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("SelfDomesticationEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("SexualSelectionMatingEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("GranovetterThresholdCascadeEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("SchellingAxelrodSegregationEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("TainterComplexityCollapseEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("LenskiEcologicalEvolutionaryEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("HarrisCulturalMaterialismEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("FrontierAsabiyyahEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("ThermodynamicWarfareEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("HandyNasaHybridEngine", "CollectiveCooperationHierarchyOperator"),
            Map.entry("StructuralDemographicBifurcationEngine", "TurchinGoldstoneSDTEngine"),
            Map.entry("CliodynamicsEngine", "TurchinGoldstoneSDTEngine"),
            // Owned by SpatialConstructalNetworkOperator
            Map.entry("ConstructalFlowArchitectureEngine", "SpatialConstructalNetworkOperator"),
            Map.entry("TradeNetworkRouter", "SpatialConstructalNetworkOperator"),
            Map.entry("WestBettencourtAllometryEngine", "SpatialConstructalNetworkOperator"),
            Map.entry("SpatialCityFractalEngine", "SpatialConstructalNetworkOperator"),
            Map.entry("VonThunenAgriculturalRingsEngine", "SpatialConstructalNetworkOperator"),
            Map.entry("KrugmanCorePeripheryEngine", "SpatialConstructalNetworkOperator"),
            Map.entry("DynamicMaritimeRoutingGraph", "SpatialConstructalNetworkOperator"),
            Map.entry("MaritimeHighwayEngine", "SpatialConstructalNetworkOperator"),
            Map.entry("NavalHydrodynamicsFreightEngine", "SpatialConstructalNetworkOperator"),
            Map.entry("PhysicalSupplyChainEngine", "SpatialConstructalNetworkOperator"),
            // Owned by CollectiveEcologyAndSanitationOperator
            Map.entry("WienerCyberneticHomeostasisEngine", "CollectiveEcologyAndSanitationOperator"),
            Map.entry("UrbanThermodynamicsEngine", "CollectiveEcologyAndSanitationOperator"),
            Map.entry("SoilSalinizationHydrologyEngine", "CollectiveEcologyAndSanitationOperator"),
            Map.entry("EcotoxicologyFertilityEngine", "CollectiveEcologyAndSanitationOperator"),
            Map.entry("SpatialMetapopulationSEIREngine", "CollectiveEcologyAndSanitationOperator"),
            Map.entry("BoserupAgriculturalIntensificationEngine", "CollectiveEcologyAndSanitationOperator"),
            Map.entry("HydrologicalEngineeringEngine", "CollectiveEcologyAndSanitationOperator"),
            Map.entry("LandReclamationEngine", "CollectiveEcologyAndSanitationOperator"),
            Map.entry("MarineSubmersionEngine", "CollectiveEcologyAndSanitationOperator")
    );

    /**
     * Returns {@code true} if the specified legacy engine ID has been consolidated into one of
     * the 5 universal Stratum 2 Collective Law Operators.
     *
     * @param engineId engine identifier
     * @return {@code true} if consolidated into Stratum 2
     */
    public static boolean isConsolidatedByStratum2(String engineId) {
        return engineId != null && CONSOLIDATED_BY_STRATUM_2.containsKey(engineId);
    }

    /**
     * Returns {@code true} if the specified Stratum 3 engine is superseded by an active Stratum 2
     * Collective Law Operator in the given scenario, eliminating double-counting.
     *
     * @param engineId Stratum 3 engine identifier
     * @param scenario active scenario (may be {@code null})
     * @return {@code true} if consolidated and skipped in Phase 2
     */
    public static boolean isSupersededByActiveStratum2(String engineId, Scenario scenario) {
        String ownerOpId = CONSOLIDATED_BY_STRATUM_2.get(engineId);
        if (ownerOpId == null) {
            return false;
        }
        SimulationEngineModule owner = SimulationEngineRegistry.getInstance().getEngine(ownerOpId);
        return owner != null && owner.isEnabled(scenario);
    }

    /**
     * Resets all mutable simulation states, caches, and registries across all registered engines.
     */
    public static void resetGlobalSimulationState() {
        SimulationEngineRegistry.getInstance().resetAll();
    }

    private final DerivativeAccumulator reusableAcc = new DerivativeAccumulator();
    private Scenario cachedPartitionScenario = null;
    private int cachedEngineStatesHash = 0;
    private final java.util.EnumMap<org.ether.society.core.engine.EngineTier, SimulationEngineModule[]> cachedCellularByTier =
            new java.util.EnumMap<>(org.ether.society.core.engine.EngineTier.class);
    private final java.util.EnumMap<org.ether.society.core.engine.EngineTier, SimulationEngineModule[]> cachedCellularManagedByTier =
            new java.util.EnumMap<>(org.ether.society.core.engine.EngineTier.class);
    private final java.util.EnumMap<org.ether.society.core.engine.EngineTier, SimulationEngineModule[]> cachedBufferByTier =
            new java.util.EnumMap<>(org.ether.society.core.engine.EngineTier.class);
    private SimulationEngineModule[] cachedStratum2CustomCellular = new SimulationEngineModule[0];
    private int cachedStratum2Mask = 0;
    private SimulationEngineModule[] cachedTier1NonNativeBuffer = new SimulationEngineModule[0];
    private int cachedTier1NativeMask = 0;

    /**
     * Configures active scenario theories, seeds stochastic engines, and invalidates cached tier partitions.
     *
     * @param scenario active scenario configuration
     * @param seed     deterministic base seed
     */
    public void configure(Scenario scenario, long seed) {
        cachedPartitionScenario = null;
        cachedCellularByTier.clear();
        cachedCellularManagedByTier.clear();
        cachedBufferByTier.clear();
        cachedStratum2CustomCellular = new SimulationEngineModule[0];
        cachedStratum2Mask = 0;
        cachedTier1NonNativeBuffer = new SimulationEngineModule[0];
        cachedTier1NativeMask = 0;
        SimulationEngineModule sde = SimulationEngineRegistry.getInstance().getEngine("StructuralDemographicBifurcationEngine");
        if (sde instanceof StructuralDemographicBifurcationEngine sdb) {
            sdb.setSeed(seed);
        }
        NuclearSafetyRadiotoxicityEngine.setBaseSeed(seed);
        NuclearWarfareClimateEngine.setBaseSeed(seed);
        LanguageLinguisticEngine.setBaseSeed(seed);

        if (scenario != null && scenario.getTypeBEngineStates() != null) {
            EdoJapanIsolationEngine.setSakokuIsolationActive(
                    Boolean.TRUE.equals(scenario.getTypeBEngineStates().get("EdoJapanIsolationEngine")));
        } else {
            EdoJapanIsolationEngine.setSakokuIsolationActive(false);
        }

        if (scenario == null || scenario.getTypeBEngineStates() == null || scenario.getTypeBEngineStates().isEmpty()) {
            return;
        }

        List<SimulationEngineModule> activeTier2 = SimulationEngineRegistry.getInstance().getActiveTier2Engines(scenario);
        if (!activeTier2.isEmpty()) {
            logger.info("Fused Tier 2 Cliodynamic Kernel active for '{}' with {} enabled theories.",
                    scenario.getName(), activeTier2.size());
        }
    }

    private void ensureTierPartitionsCached(Scenario scenario) {
        int statesHash = (scenario != null) ? scenario.getTypeBEngineStatesVersion() : 0;
        if (scenario == cachedPartitionScenario && statesHash == cachedEngineStatesHash && !cachedCellularByTier.isEmpty()) {
            return;
        }
        cachedCellularByTier.clear();
        cachedCellularManagedByTier.clear();
        cachedBufferByTier.clear();
        cachedStratum2CustomCellular = new SimulationEngineModule[0];
        cachedStratum2Mask = 0;
        cachedTier1NonNativeBuffer = new SimulationEngineModule[0];
        cachedTier1NativeMask = 0;
        SimulationEngineRegistry registry = SimulationEngineRegistry.getInstance();
        for (org.ether.society.core.engine.EngineTier t : org.ether.society.core.engine.EngineTier.values()) {
            List<SimulationEngineModule> active = registry.getActiveEngines(t, scenario);
            boolean checkSupersede = (t != org.ether.society.core.engine.EngineTier.TIER_2_COLLECTIVE_LAWS);
            List<SimulationEngineModule> cel = new java.util.ArrayList<>(active.size());
            List<SimulationEngineModule> celManaged = new java.util.ArrayList<>(active.size());
            List<SimulationEngineModule> customS2 = new java.util.ArrayList<>();
            List<SimulationEngineModule> buf = new java.util.ArrayList<>(active.size());
            List<SimulationEngineModule> nonNativeT1Buf = new java.util.ArrayList<>();
            for (SimulationEngineModule engine : active) {
                if (checkSupersede && isSupersededByActiveStratum2(engine.id(), scenario)) continue;
                boolean isNativeS2 = false;
                if (t == org.ether.society.core.engine.EngineTier.TIER_2_COLLECTIVE_LAWS) {
                    switch (engine.id()) {
                        case "NonRivalInformationOperator" -> { cachedStratum2Mask |= 1; isNativeS2 = true; }
                        case "CollectiveExergyCapitalOperator" -> { cachedStratum2Mask |= 2; isNativeS2 = true; }
                        case "CollectiveCooperationHierarchyOperator" -> { cachedStratum2Mask |= 4; isNativeS2 = true; }
                        case "SpatialConstructalNetworkOperator" -> { cachedStratum2Mask |= 8; isNativeS2 = true; }
                        case "CollectiveEcologyAndSanitationOperator" -> { cachedStratum2Mask |= 16; isNativeS2 = true; }
                        default -> { /* custom Stratum 2 operator handled in JVM */ }
                    }
                }
                if (engine.supportsCellularDerivatives()) {
                    cel.add(engine);
                    if (!engine.requiresUnmanagedDemographics()) celManaged.add(engine);
                    if (t == org.ether.society.core.engine.EngineTier.TIER_2_COLLECTIVE_LAWS && !isNativeS2) customS2.add(engine);
                } else {
                    buf.add(engine);
                    if (t == org.ether.society.core.engine.EngineTier.TIER_1_BIOPHYSICAL) {
                        int t1Bit = org.ether.society.core.dod.NativeTier1BatchDispatcher.nativeBitForEngineId(engine.id());
                        if (t1Bit != 0) cachedTier1NativeMask |= t1Bit; else nonNativeT1Buf.add(engine);
                    }
                }
            }
            cachedCellularByTier.put(t, cel.toArray(new SimulationEngineModule[0]));
            cachedCellularManagedByTier.put(t, celManaged.toArray(new SimulationEngineModule[0]));
            cachedBufferByTier.put(t, buf.toArray(new SimulationEngineModule[0]));
            if (t == org.ether.society.core.engine.EngineTier.TIER_2_COLLECTIVE_LAWS) cachedStratum2CustomCellular = customS2.toArray(new SimulationEngineModule[0]);
            else if (t == org.ether.society.core.engine.EngineTier.TIER_1_BIOPHYSICAL) cachedTier1NonNativeBuffer = nonNativeT1Buf.toArray(new SimulationEngineModule[0]);
        }
        cachedPartitionScenario = scenario;
        cachedEngineStatesHash = statesHash;
    }

    /**
     * Executes active Tier 2 cliodynamic theories directly over the Data-Oriented WorldBuffer
     * using Single-Pass Cellular Kernel Fusion for maximal CPU cache locality.
     *
     * @param worldBuffer contiguous world buffer
     * @param dtYears     time step in Julian years
     * @param dtMonthly   monthly-scaled year fraction
     * @param scenario    active scenario configuration
     */
    public void executeActiveTypeBEngines(WorldBuffer worldBuffer, double dtYears, double dtMonthly, Scenario scenario) {
        executeActiveEngines(org.ether.society.core.engine.EngineTier.TIER_2_CLIODYNAMIC, worldBuffer, dtYears, dtMonthly, scenario);
    }

    /**
     * Executes active Stratum 2 universal cross-taxa collective law operators over the
     * Data-Oriented {@link WorldBuffer} using Single-Pass Cellular Kernel Fusion.
     */
    public void executeActiveCollectiveLawOperators(WorldBuffer worldBuffer, double dtYears, double dtMonthly, Scenario scenario) {
        executeActiveCollectiveLawOperators(worldBuffer, dtYears, dtMonthly, scenario, false, null);
    }

    public void executeActiveCollectiveLawOperators(WorldBuffer worldBuffer, double dtYears, double dtMonthly, Scenario scenario, boolean useRustNative) {
        executeActiveCollectiveLawOperators(worldBuffer, dtYears, dtMonthly, scenario, useRustNative, null);
    }

    public void executeActiveCollectiveLawOperators(WorldBuffer worldBuffer, double dtYears, double dtMonthly, Scenario scenario,
                                                    boolean useRustNative, org.ether.society.core.dod.NativeWorldArena sharedArena) {
        if (useRustNative && worldBuffer != null && worldBuffer.getCapacity() >= 256
                && org.ether.society.core.dod.NativeRustBridge.isStratum2NativeAvailable()) {
            ensureTierPartitionsCached(scenario);
            int effectiveMask = cachedStratum2Mask;
            // Single-Responsibility Yield (Contract 4 Maxwell Unification): when the Six Coupled Laws are active
            // (usefulWorkFlux > 0), mask out native Rust bits 0 (NonRivalInformation -> Law 5),
            // 1 (CollectiveExergyCapital -> Law 3), 2 (CollectiveCooperationHierarchy -> Law 3 Gini),
            // and 3 (SpatialConstructalNetwork -> Law 5 trade flux), and set bit 5 (32) so bit 4
            // (CollectiveEcologyAndSanitation) skips Law 1 forest & Law 4 crowding-mortality duplicates.
            float[] uw = worldBuffer.getUsefulWorkFlux();
            if (uw != null) {
                for (int k = 0; k < uw.length; k++) {
                    if (uw[k] > 0.0f) {
                        effectiveMask = (effectiveMask & ~15) | 32;
                        break;
                    }
                }
            }
            if (cachedStratum2Mask != 0
                    && ((effectiveMask & 31) == 0
                        || org.ether.society.core.dod.NativeRustBridge.executeStratum2Native(worldBuffer, effectiveMask, dtYears, sharedArena))) {
                SimulationEngineModule[] customBuf = cachedBufferByTier.get(org.ether.society.core.engine.EngineTier.TIER_2_COLLECTIVE_LAWS);
                if (cachedStratum2CustomCellular.length == 0 && (customBuf == null || customBuf.length == 0)) return;
                executeActiveEngines(org.ether.society.core.engine.EngineTier.TIER_2_COLLECTIVE_LAWS,
                        worldBuffer, dtYears, dtMonthly, cachedStratum2CustomCellular, customBuf);
                return;
            }
        }
        executeActiveEngines(org.ether.society.core.engine.EngineTier.TIER_2_COLLECTIVE_LAWS, worldBuffer, dtYears, dtMonthly, scenario);
    }

    /**
     * Executes active Tier 1 biophysical engines over the Data-Oriented {@link WorldBuffer}
     * using the unified Single-Pass Cellular Kernel Fusion + whole-buffer pipeline.
     *
     * @param worldBuffer contiguous world memory buffer
     * @param dtYears     time step in Julian years
     * @param dtMonthly   monthly-scaled year fraction
     * @param scenario    active scenario configuration (may be {@code null})
     */
    public void executeActiveTier1Engines(WorldBuffer worldBuffer, double dtYears, double dtMonthly, Scenario scenario) {
        executeActiveTier1Engines(worldBuffer, dtYears, dtMonthly, scenario, false);
    }

    public void executeActiveTier1Engines(WorldBuffer worldBuffer, double dtYears, double dtMonthly, Scenario scenario, boolean useRustNative) {
        if (useRustNative && worldBuffer != null && worldBuffer.getCapacity() >= 256
                && org.ether.society.core.dod.NativeRustBridge.isTier1BatchNativeAvailable()) {
            ensureTierPartitionsCached(scenario);
            if (cachedTier1NativeMask != 0
                    && org.ether.society.core.dod.NativeTier1BatchDispatcher.executeTier1Batch(worldBuffer, cachedTier1NativeMask, dtYears)) {
                SimulationEngineModule[] cel = cachedCellularByTier.get(org.ether.society.core.engine.EngineTier.TIER_1_BIOPHYSICAL);
                executeActiveEngines(org.ether.society.core.engine.EngineTier.TIER_1_BIOPHYSICAL,
                        worldBuffer, dtYears, dtMonthly, cel, cachedTier1NonNativeBuffer);
                return;
            }
        }
        executeActiveEngines(org.ether.society.core.engine.EngineTier.TIER_1_BIOPHYSICAL, worldBuffer, dtYears, dtMonthly, scenario);
    }

    /**
     * Unified execution pipeline for all simulation engines of a given {@link org.ether.society.core.engine.EngineTier}.
     * Both Tier 1 biophysical engines and Tier 2 cliodynamic engines share this exact same
     * Single-Pass Cellular Kernel Fusion + whole-buffer stencil execution path, differing only in
     * their {@code EngineTier} metadata and default enablement policy.
     *
     * @param tier        engine tier to execute
     * @param worldBuffer contiguous world memory buffer
     * @param dtYears     time step in Julian years
     * @param dtMonthly   monthly-scaled year fraction
     * @param scenario    active scenario configuration (may be {@code null})
     */
    public void executeActiveEngines(org.ether.society.core.engine.EngineTier tier,
                                     WorldBuffer worldBuffer,
                                     double dtYears,
                                     double dtMonthly,
                                     Scenario scenario) {
        if (worldBuffer == null || tier == null) return;

        ensureTierPartitionsCached(scenario);
        SimulationEngineModule[] cellularEngines = worldBuffer.isDemographicKernelManaged()
                ? cachedCellularManagedByTier.get(tier) : cachedCellularByTier.get(tier);
        SimulationEngineModule[] bufferEngines = cachedBufferByTier.get(tier);
        executeActiveEngines(tier, worldBuffer, dtYears, dtMonthly, cellularEngines, bufferEngines);
    }

    private void executeActiveEngines(org.ether.society.core.engine.EngineTier tier,
                                      WorldBuffer worldBuffer,
                                      double dtYears,
                                      double dtMonthly,
                                      SimulationEngineModule[] cellularEngines,
                                      SimulationEngineModule[] bufferEngines) {
        if ((cellularEngines == null || cellularEngines.length == 0)
                && (bufferEngines == null || bufferEngines.length == 0)) {
            return;
        }

        // --- SINGLE-PASS KERNEL FUSION FOR CELLULAR DERIVATIVES ---
        if (cellularEngines != null && cellularEngines.length > 0) {
            int capacity = worldBuffer.getCapacity();
            SimulationEngineModule[] activeCellular = cellularEngines;
            int engineCount = cellularEngines.length;
            for (int e = 0; e < engineCount; e++) {
                activeCellular[e].prepareTick(worldBuffer, dtYears);
            }

            DerivativeAccumulator acc = reusableAcc;
            final double embodiedEnergyGjPerKg = org.ether.society.model.PhysicalUnitsHelper.megajoulesToGigajoules(15.0);
            final double maxMarginalExergyInvestmentShare = 0.12;
            final boolean isEnvelopeTier = (tier == org.ether.society.core.engine.EngineTier.TIER_2_CLIODYNAMIC
                    || tier == org.ether.society.core.engine.EngineTier.TIER_2_COLLECTIVE_LAWS);
            final org.ether.society.model.OrganismBiophysicalProfile organism = worldBuffer.getOrganismProfile();
            final double somaticAndHearthWattsPerInd = organism.powerWattsForRatio(3.5876288659793816);

            // Hoist contiguous WorldBuffer array references out of the per-cell hot loop
            final float[] popArr = worldBuffer.getHumanPopulation();
            final float[] capArr = worldBuffer.getResourceCapital();
            final float[] fireArr = worldBuffer.getEnergyFire();
            final float[] windArr = worldBuffer.getEnergyWind();
            final float[] solarArr = worldBuffer.getEnergySolar();
            final float[] foodEnergyArr = worldBuffer.getEnergyFoodConsumed();
            final float[] woodArr = worldBuffer.getWoodResource();
            final float[] bioNatArr = worldBuffer.getBiomassNatural();
            final float[] metalArr = worldBuffer.getMetalResource();
            final float[] clayArr = worldBuffer.getClayResource();
            final float[] elevArr = worldBuffer.getElevation();

            final int chunkSize = 512;
            if (capacity >= 1024) {
                int chunks = (capacity + chunkSize - 1) / chunkSize;
                java.util.stream.IntStream.range(0, chunks).parallel().forEach(c -> {
                    int start = c * chunkSize;
                    int end = Math.min(capacity, start + chunkSize);
                    org.ether.society.core.engine.DerivativeAccumulator localAcc = THREAD_LOCAL_ACC.get();
                    runCellularRange(worldBuffer, activeCellular, engineCount, dtYears, dtMonthly, isEnvelopeTier,
                            embodiedEnergyGjPerKg, maxMarginalExergyInvestmentShare, somaticAndHearthWattsPerInd,
                            popArr, capArr, fireArr, windArr, solarArr, foodEnergyArr, woodArr, bioNatArr, metalArr, clayArr, elevArr,
                            localAcc, start, end);
                });
            } else {
                runCellularRange(worldBuffer, activeCellular, engineCount, dtYears, dtMonthly, isEnvelopeTier,
                        embodiedEnergyGjPerKg, maxMarginalExergyInvestmentShare, somaticAndHearthWattsPerInd,
                        popArr, capArr, fireArr, windArr, solarArr, foodEnergyArr, woodArr, bioNatArr, metalArr, clayArr, elevArr,
                        acc, 0, capacity);
            }
        }

        // --- WHOLE BUFFER / STENCIL PASSES (DIFFUSION, WATER GRID, ETC.) ---
        if (bufferEngines != null) {
            for (SimulationEngineModule engine : bufferEngines) {
                engine.tick(worldBuffer, dtYears, dtMonthly);
            }
        }
    }

    private static void runCellularRange(WorldBuffer worldBuffer, SimulationEngineModule[] activeCellular, int engineCount,
            double dtYears, double dtMonthly, boolean isEnvelopeTier, double embodiedEnergyGjPerKg,
            double maxMarginalExergyInvestmentShare, double somaticAndHearthWattsPerInd,
            float[] popArr, float[] capArr, float[] fireArr, float[] windArr, float[] solarArr, float[] foodEnergyArr,
            float[] woodArr, float[] bioNatArr, float[] metalArr, float[] clayArr, float[] elevArr,
            org.ether.society.core.engine.DerivativeAccumulator acc, int start, int end) {
        double dtSafe = Math.max(0.0001, dtYears);
        double dtClamped = Math.min(1.0, dtSafe);
        for (int i = start; i < end; i++) {
            acc.clear();
            double maxPosCap = 0.0, minNegCap = 0.0, maxPosNatBio = 0.0, minNegNatBio = 0.0;
            for (int e = 0; e < engineCount; e++) {
                float beforeCap = acc.dResourceCapital;
                float beforeNat = acc.dBiomassNatural;
                activeCellular[e].accumulateCellularDerivatives(worldBuffer, i, dtYears, dtMonthly, acc);
                if (isEnvelopeTier) {
                    double contrib = acc.dResourceCapital - beforeCap;
                    if (contrib > maxPosCap) maxPosCap = contrib; else if (contrib < minNegCap) minNegCap = contrib;
                    double natContrib = acc.dBiomassNatural - beforeNat;
                    if (natContrib > maxPosNatBio) maxPosNatBio = natContrib; else if (natContrib < minNegNatBio) minNegNatBio = natContrib;
                }
            }
            if (isEnvelopeTier && (maxPosNatBio > 0.0 || minNegNatBio < 0.0)) {
                acc.dBiomassNatural = (float) (maxPosNatBio + minNegNatBio);
            }
            if (isEnvelopeTier && (maxPosCap > 0.0 || minNegCap < 0.0)) {
                double actualPosK = 0.0;
                if (maxPosCap > 0.0) {
                    double pop = popArr[i], curCap = capArr[i];
                    double cellEnergyGjYr = fireArr[i] + windArr[i] + solarArr[i] + foodEnergyArr[i];
                    if (pop > 0.0) {
                        double cellWatts = org.ether.society.core.dod.WorldBufferComponentAdapter.computeCellPowerWattsPerCapita(worldBuffer, i) * pop;
                        cellEnergyGjYr = Math.max(cellEnergyGjYr, org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(cellWatts));
                    }
                    double domesticAndSomaticGjYr = org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(pop * somaticAndHearthWattsPerInd);
                    double maintGjYr = org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(
                            curCap * org.ether.society.database.H3CellPhysicsAndStateHelper.GARRETT_CAPITAL_MAINTENANCE_WATTS_PER_UNIT);
                    double phase1ReplacementGjYr = (curCap * 0.04) * embodiedEnergyGjPerKg;
                    double netExergySurplusGj = Math.max(0.0, cellEnergyGjYr - domesticAndSomaticGjYr - maintGjYr - phase1ReplacementGjYr)
                            * dtSafe;
                    double carnotMaxDeltaKg = (maxMarginalExergyInvestmentShare * netExergySurplusGj) / embodiedEnergyGjPerKg;
                    double woodT = Math.max(0.0, woodArr[i]);
                    double bioNatT = bioNatArr != null ? Math.max(0.0, bioNatArr[i]) : 0.0;
                    double metalT = Math.max(0.0, metalArr[i]);
                    double clayT = clayArr != null ? Math.max(0.0, clayArr[i]) : 0.0;
                    boolean isLand = elevArr != null && elevArr[i] >= 0.0f;
                    actualPosK = Math.min(maxPosCap, carnotMaxDeltaKg);
                    if (!isLand) {
                        double lavoisierOceanMaxKg = org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(
                                (woodT + metalT + clayT) * 0.05 * dtSafe);
                        actualPosK = Math.min(actualPosK, lavoisierOceanMaxKg);
                    }
                    double consumedTonnes = org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(actualPosK);
                    if (consumedTonnes > 0.0) {
                        double metalDebit = Math.min(metalT * 0.05 * dtClamped, consumedTonnes * 0.05);
                        if (metalDebit > 0.0) acc.dMetalResource -= (float) metalDebit;
                        double timberNeed = consumedTonnes * 0.07;
                        double woodDebit = Math.min(woodT * 0.05 * dtClamped, timberNeed);
                        if (woodDebit > 0.0) acc.dWoodResource -= (float) woodDebit;
                        double forestDebit = Math.min(bioNatT * 0.02 * dtClamped, Math.max(0.0, timberNeed - woodDebit));
                        if (forestDebit > 0.0) acc.dBiomassNatural -= (float) forestDebit;
                        double clayDebit = Math.min(clayT * 0.05 * dtClamped, consumedTonnes * 0.10);
                        if (clayDebit > 0.0 && clayArr != null) clayArr[i] = (float) Math.max(0.0, clayArr[i] - clayDebit);
                    }
                }
                acc.dResourceCapital = (float) (actualPosK + minNegCap);
            }
            if (acc.hasNonZeroDerivatives()) {
                org.ether.society.core.engine.AbstractSimulationEngine.applyAccumulatorToCell(worldBuffer, i, acc);
            }
        }
    }
}
