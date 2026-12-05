/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.engine;


import org.ether.society.config.EtherPaths;
import org.ether.society.engines.operators.*;
import org.ether.society.engines.tier2.theories.*;
import org.ether.society.engines.tier2.historical.*;
import org.ether.society.model.Scenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * Central thread-safe registry and execution dispatcher for all {@link SimulationEngineModule} instances.
 *
 * <p>Completely decouples scenario execution and engine lifecycle management from hardcoded
 * conditional chains. Enables seamless ablation studies and uniform resetting across runs.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class SimulationEngineRegistry {

    private static final Logger logger = LoggerFactory.getLogger(SimulationEngineRegistry.class);
    private static final SimulationEngineRegistry INSTANCE = new SimulationEngineRegistry();

    private final Map<String, SimulationEngineModule> enginesById = new LinkedHashMap<>();
    private final List<SimulationEngineModule> allEngines = new ArrayList<>();
    private final List<SimulationEngineModule> tier1Engines = new ArrayList<>();
    private final List<SimulationEngineModule> collectiveLawOperators = new ArrayList<>();
    private final List<SimulationEngineModule> tier2Engines = new ArrayList<>();
    private final Set<String> externalPluginIds = new LinkedHashSet<>();

    public static SimulationEngineRegistry getInstance() {
        return INSTANCE;
    }

    private SimulationEngineRegistry() {
        registerBuiltInEngines();
    }

    /**
     * Registers a new simulation engine module.
     *
     * @param module engine module instance
     */
    public synchronized void register(SimulationEngineModule module) {
        if (module == null) return;
        enginesById.put(module.id(), module);
        allEngines.removeIf(e -> e.id().equals(module.id()));
        allEngines.add(module);

        if (module.tier() == EngineTier.TIER_1_BIOPHYSICAL) {
            tier1Engines.removeIf(e -> e.id().equals(module.id()));
            tier1Engines.add(module);
        } else if (module.tier() == EngineTier.TIER_2_COLLECTIVE_LAWS) {
            collectiveLawOperators.removeIf(e -> e.id().equals(module.id()));
            collectiveLawOperators.add(module);
        } else {
            tier2Engines.removeIf(e -> e.id().equals(module.id()));
            tier2Engines.add(module);
        }
    }

    /**
     * Retrieves an engine module by its unique identifier, dynamically resolving and adapting
     * any existing class if not yet formally registered.
     *
     * @param id engine ID
     * @return module instance, or {@code null}
     */
    public synchronized SimulationEngineModule getEngine(String id) {
        if (id == null) return null;
        SimulationEngineModule engine = enginesById.get(id);
        if (engine != null) return engine;

        // Dynamic automatic resolution: if an engine is declared or requested by a scenario,
        // resolve it from known packages and adapt it seamlessly!
        engine = attemptDynamicEngineResolution(id);
        if (engine != null) {
            register(engine);
            return engine;
        }
        return null;
    }

    /**
     * Returns an unmodifiable list of all registered engines.
     *
     * @return list of all engines
     */
    public synchronized List<SimulationEngineModule> getAllEngines() {
        return Collections.unmodifiableList(new ArrayList<>(allEngines));
    }

    /**
     * Returns an unmodifiable list of registered Tier 1 biophysical engines.
     *
     * @return list of Tier 1 engines
     */
    public synchronized List<SimulationEngineModule> getTier1Engines() {
        return Collections.unmodifiableList(new ArrayList<>(tier1Engines));
    }

    /**
     * Returns an unmodifiable list of registered Stratum 2 universal collective law operators.
     *
     * @return list of Stratum 2 collective law operators
     */
    public synchronized List<SimulationEngineModule> getCollectiveLawOperators() {
        return Collections.unmodifiableList(new ArrayList<>(collectiveLawOperators));
    }

    /**
     * Returns an unmodifiable list of registered Stratum 3 sociological/cliodynamic engines.
     *
     * @return list of Stratum 3 engines
     */
    public synchronized List<SimulationEngineModule> getTier2Engines() {
        return Collections.unmodifiableList(new ArrayList<>(tier2Engines));
    }

    /**
     * Returns an unmodifiable list of externally discovered user plugin engine modules.
     *
     * @return list of plugin {@link SimulationEngineModule} instances
     */
    public synchronized List<SimulationEngineModule> getExternalPluginEngines() {
        List<SimulationEngineModule> plugins = new ArrayList<>();
        for (String id : externalPluginIds) {
            SimulationEngineModule mod = enginesById.get(id);
            if (mod != null) {
                plugins.add(mod);
            }
        }
        return Collections.unmodifiableList(plugins);
    }

    /**
     * Resolves all active engines for the given tier and scenario.
     *
     * @param tier     engine tier (Tier 1 or Tier 2)
     * @param scenario active scenario
     * @return list of active engines for that tier
     */
    public synchronized List<SimulationEngineModule> getActiveEngines(EngineTier tier, Scenario scenario) {
        if (scenario != null && scenario.getTypeBEngineStates() != null) {
            for (Map.Entry<String, Boolean> entry : scenario.getTypeBEngineStates().entrySet()) {
                if (Boolean.TRUE.equals(entry.getValue())) {
                    getEngine(entry.getKey());
                }
            }
        }
        List<SimulationEngineModule> active = new ArrayList<>();
        for (SimulationEngineModule e : allEngines) {
            if (e.tier() == tier && e.isEnabled(scenario)) {
                active.add(e);
            }
        }
        return active;
    }

    /**
     * Resolves all active Tier 2 engines enabled for the given scenario.
     *
     * @param scenario active scenario
     * @return list of active Tier 2 engines
     */
    public synchronized List<SimulationEngineModule> getActiveTier2Engines(Scenario scenario) {
        return getActiveEngines(EngineTier.TIER_2_CLIODYNAMIC, scenario);
    }

    /**
     * Attempts to dynamically discover, instantiate, or adapt any engine class by ID.
     */
    private SimulationEngineModule attemptDynamicEngineResolution(String id) {
        String[] searchPackages = {
                "org.ether.society.engines.operators.",
                "org.ether.society.engines.tier2.theories.",
                "org.ether.society.engines.tier2.historical.",
                "org.ether.society.engines.tier1.",
                "org.ether.society.engines.",
                "org.ether.society.core.engine.",
                "org.ether.society.core."
        };

        for (String pkg : searchPackages) {
            try {
                Class<?> clazz = Class.forName(pkg + id);
                if (SimulationEngineModule.class.isAssignableFrom(clazz)) {
                    return (SimulationEngineModule) clazz.getDeclaredConstructor().newInstance();
                }
            } catch (ClassNotFoundException ignored) {
                logger.trace("Engine '{}' not found in package '{}'", id, pkg);
            } catch (Throwable t) {
                logger.warn("Could not dynamically instantiate engine '{}': {}", id, t.getMessage());
            }
        }

        logger.debug("No registered or classpath SimulationEngineModule found for ID '{}'", id);
        return null;
    }

    /**
     * Resolves all active engines (Tier 1 + Tier 2) enabled for the given scenario.
     *
     * @param scenario active scenario
     * @return list of active engines
     */
    public List<SimulationEngineModule> getActiveEngines(Scenario scenario) {
        List<SimulationEngineModule> active = new ArrayList<>();
        for (SimulationEngineModule e : allEngines) {
            if (e.isEnabled(scenario)) {
                active.add(e);
            }
        }
        return active;
    }

    /**
     * Resets all registered engines to ensure zero cross-scenario state leakage.
     */
    public void resetAll() {
        for (SimulationEngineModule e : allEngines) {
            try {
                e.reset();
            } catch (Throwable t) {
                logger.warn("Error resetting engine {}: {}", e.id(), t.getMessage());
            }
        }
    }

    /**
     * Registers all standard built-in Tier 1 and Tier 2 simulation engines.
     */
    private void registerBuiltInEngines() {
        // --- Stratum 2: Universal Cross-Taxa Collective Law Operators (Enabled by Default) ---
        register(new NonRivalInformationOperator());
        register(new CollectiveExergyCapitalOperator());
        register(new CollectiveCooperationHierarchyOperator());
        register(new SpatialConstructalNetworkOperator());
        register(new CollectiveEcologyAndSanitationOperator());

        // --- Stratum 3: Sociological & Historical Modulator Engines ---
        register(new KummelAyresExergyEngine());
        register(new PomeranzGreatDivergenceEngine());
        register(new TurchinGoldstoneSDTEngine());
        register(new PublicSanitationWaterGridEngine());
        register(new LenskiEcologicalEvolutionaryEngine());
        register(new StructuralDemographicBifurcationEngine());
        register(new PhysicalCapitalDiffusionEngine());

        // --- Unified Tier 2 Cliodynamic Theories & Historical Models ---
        register(new SmilMaterialTransitionsPureEngine());
        register(new JevonsParadoxEngine());
        register(new TasmanianCulturalRegressionEngine());
        register(new CoGovernanceTradeEngine());
        register(new KurzweilAcceleratingReturnsEngine());
        register(new World3CouplingEngine());
        register(new RomanImperialCliodynamicEngine());
        register(new EdoJapanIsolationEngine());
        register(new BoserupAgriculturalIntensificationEngine());
        register(new SpatialMetapopulationSEIREngine());
        register(new DynamicMaritimeRoutingGraph());
        register(new TradeNetworkRouter());
        register(new CliodynamicAdvisor());

        // --- Discover and register all SPI SimulationEngineModule instances automatically ---
        try {
            ServiceLoader<SimulationEngineModule> loader = ServiceLoader.load(SimulationEngineModule.class);
            var it = loader.iterator();
            while (it.hasNext()) {
                try {
                    SimulationEngineModule module = it.next();
                    register(module);
                } catch (Throwable t) {
                    logger.warn("Skipping unresolvable SPI module: {}", t.getMessage());
                }
            }
        } catch (Throwable t) {
            logger.warn("Could not discover SPI engines into SimulationEngineRegistry: {}", t.getMessage());
        }
        // --- Discover and register external user plugin JARs from drop-in plugins directories ---
        loadPluginJarsFromDirectory(Path.of("plugins"));
        loadPluginJarsFromDirectory(EtherPaths.getPluginsDir());
    }

    /**
     * Scans a drop-in directory for external {@code *.jar} plugins implementing
     * {@link SimulationEngineModule} via {@code META-INF/services/org.ether.society.core.engine.SimulationEngineModule}.
     *
     * @param pluginsDir directory to scan for plugin JAR files
     */
    public synchronized void loadPluginJarsFromDirectory(Path pluginsDir) {
        if (pluginsDir == null || !Files.isDirectory(pluginsDir)) {
            return;
        }
        try (Stream<Path> stream = Files.list(pluginsDir)) {
            List<URL> jarUrls = new ArrayList<>();
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .forEach(p -> {
                        try {
                            jarUrls.add(p.toUri().toURL());
                        } catch (Exception ex) {
                            logger.warn("Skipping invalid plugin JAR {}: {}", p.getFileName(), ex.getMessage());
                        }
                    });
            if (jarUrls.isEmpty()) {
                return;
            }
            URLClassLoader pluginLoader = new URLClassLoader(
                    jarUrls.toArray(new URL[0]), SimulationEngineRegistry.class.getClassLoader());
            ServiceLoader<SimulationEngineModule> loader = ServiceLoader.load(SimulationEngineModule.class, pluginLoader);
            for (SimulationEngineModule module : loader) {
                register(module);
                externalPluginIds.add(module.id());
                logger.info("Loaded external SimulationEngineModule plugin '{}' (taxa={})",
                        module.id(), module.getSupportedTaxa());
            }
        } catch (Throwable t) {
            logger.warn("Could not scan plugin JAR directory {}: {}", pluginsDir, t.getMessage());
        }
    }
}
