/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.model;

import org.ether.society.ui.scenario.ScenarioEngineRegistry;
import org.ether.society.ui.scenario.ScenarioEngineRegistry.EngineMeta;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the Automatic Epoch Scenario Generator and Tier 2 Type B Engine Domain Validity Catalog.
 * Verifies epistemic validity, demographic scalings, strict 1-to-1 bijection between UI checkboxes
 * and executable Java classes, and default domain activation across the -3,000,000 BP to post-2025 CE horizon.
 */
class AutoEpochScenarioTest {

    @Test
    @DisplayName("Generate Deep-Time Plio-Pleistocene & Paleolithic Scenarios (-3,000,000 BP and -100,000 BP)")
    void testPaleolithicScenario() {
        Scenario plioPleistocene = AutoEpochScenarioGenerator.generateScenarioForEpoch("earth", -3000000L);
        assertNotNull(plioPleistocene);
        assertEquals(-3000000L, plioPleistocene.getStartDateYear());
        assertEquals("AUSTRALOPITHECUS_AFARENSIS", plioPleistocene.getOrganismProfileId(),
                "Pre -2M BP epoch must default to Australopithecus afarensis");
        Map<String, Boolean> plioEngines = plioPleistocene.getTypeBEngineStates();
        // Non-Homo sapiens archaic hominin runs autonomously on Stratum 1 + Stratum 2 (all Homo sapiens Type B engines unchecked)
        assertTrue(plioEngines.values().stream().noneMatch(Boolean::booleanValue),
                "Archaic hominin scenario must have all Homo sapiens cultural Type B engines unchecked by default");

        Scenario s = AutoEpochScenarioGenerator.generateScenarioForEpoch("earth", -100000L);
        assertNotNull(s);
        assertEquals(-100000L, s.getStartDateYear());
        assertEquals("HOMO_SAPIENS", s.getOrganismProfileId());
        assertTrue(s.getEndDateYear() > s.getStartDateYear());
        assertEquals(15_000L, s.getInitialHumanCount());
        assertTrue(s.getInitialCapitalPerCapita() < 10.0);

        Map<String, Boolean> engines = s.getTypeBEngineStates();
        assertNotNull(engines);
        assertTrue(engines.get("SelfDomesticationEngine"));
        assertTrue(engines.get("LanguageLinguisticEngine"));
        assertFalse(engines.get("WienerCyberneticHomeostasisEngine"));
    }

    @Test
    @DisplayName("Generate LGM Earth Scenario (-20,000 BP)")
    void testLGMScenario() {
        Scenario s = AutoEpochScenarioGenerator.generateScenarioForEpoch("earth", -20000L);
        assertNotNull(s);
        assertEquals(-20000L, s.getStartDateYear());
        assertEquals(1_800_000L, s.getInitialHumanCount());

        Map<String, Boolean> engines = s.getTypeBEngineStates();
        assertTrue(engines.get("LanguageLinguisticEngine"));
        assertTrue(engines.get("DynamicMaritimeRoutingGraph"));
        assertFalse(engines.get("BoserupAgriculturalIntensificationEngine"));
        assertFalse(engines.get("TurchinGoldstoneSDTEngine"));
    }

    @Test
    @DisplayName("Generate Classical Antiquity Scenario (0 AD)")
    void testAntiquityScenario() {
        Scenario s = AutoEpochScenarioGenerator.generateScenarioForEpoch("earth", 0L);
        assertNotNull(s);
        assertEquals(0L, s.getStartDateYear());
        assertTrue(Math.abs(s.getInitialHumanCount() - 170_000_000L) <= 200_000L,
                "Expected ~170M at 0 CE (PCHIP between -200 BCE and 1 CE), got: " + s.getInitialHumanCount());
        assertTrue(s.getInitialCapitalPerCapita() >= 100.0);

        Map<String, Boolean> engines = s.getTypeBEngineStates();
        assertTrue(engines.get("HydrologicalEngineeringEngine"));
        assertTrue(engines.get("TurchinGoldstoneSDTEngine"));
        assertFalse(engines.get("PhysicalMediaPrintingEngine"));
        assertFalse(engines.get("SovereignTreasuryBondEngine"));
        assertFalse(engines.get("WienerCyberneticHomeostasisEngine"));
        assertFalse(engines.get("EdoJapanIsolationEngine"));
    }

    @Test
    @DisplayName("Generate Industrial Revolution Scenario (1800 AD)")
    void testIndustrialScenario() {
        Scenario s = AutoEpochScenarioGenerator.generateScenarioForEpoch("earth", 1800L);
        assertNotNull(s);
        assertEquals(1800L, s.getStartDateYear());
        assertEquals(900_000_000L, s.getInitialHumanCount());
        assertTrue(s.getInitialCapitalPerCapita() >= 1000.0);

        Map<String, Boolean> engines = s.getTypeBEngineStates();
        assertTrue(engines.get("PhysicalMediaPrintingEngine"));
        assertTrue(engines.get("SovereignTreasuryBondEngine"));
        assertTrue(engines.get("PomeranzGreatDivergenceEngine"));
        assertTrue(engines.get("RicardoDifferentialLandRentEngine"));
        assertTrue(engines.get("KondratievSchumpeterLongWaveEngine"));
        assertFalse(engines.get("PublicSanitationWaterGridEngine"));
    }

    @Test
    @DisplayName("Verify Type B Engine Domain Validity Conditions Across All 6 Epoch & Geopolitical Categories")
    void testTypeBEngineDomainValidityConditionsAcrossEpochs() {
        Map<String, Boolean> plio = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", -3000000L);
        Map<String, Boolean> paleo = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", -20000L);
        Map<String, Boolean> medieval = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", 1200L);
        Map<String, Boolean> earlyModern = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", 1680L);
        Map<String, Boolean> industrial1800 = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", 1800L);
        Map<String, Boolean> post1950 = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", 1960L);
        Map<String, Boolean> future2050 = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", 2050L);
        Map<String, Boolean> prospective2200 = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", 2200L);
        Map<String, Boolean> mars = AutoEpochScenarioHelper.calibrateTypeBEngines("mars", 2026L);

        // Category I: Deep-Time Biocultural, Evolutionary & Forager-Mobility Engines (non-consolidated Stratum 3)
        assertTrue(plio.get("SelfDomesticationEngine"));
        assertFalse(plio.get("LanguageLinguisticEngine"));
        assertTrue(paleo.get("LanguageLinguisticEngine"));
        assertTrue(paleo.get("DynamicMaritimeRoutingGraph"));
        assertTrue(mars.get("LanguageLinguisticEngine"));

        // Category II: Agrarian & classical state engines active from Neolithic/Bronze Age onward on Earth
        assertFalse(plio.get("TurchinGoldstoneSDTEngine"));
        assertFalse(paleo.get("TurchinGoldstoneSDTEngine"));
        assertTrue(medieval.get("TurchinGoldstoneSDTEngine"));
        assertTrue(medieval.get("DraftAnimalFodderAllocationEngine"));
        assertTrue(earlyModern.get("TurchinGoldstoneSDTEngine"));
        assertTrue(post1950.get("TurchinGoldstoneSDTEngine"));
        assertFalse(post1950.get("DraftAnimalFodderAllocationEngine")); // Superseded by tractor mechanization after 1950 CE
        assertFalse(mars.get("BarfieldNomadicSteppeEmpireEngine"));

        // Category III: Early Modern & Mercantile engines active within their realistic windows on Earth
        assertFalse(paleo.get("PhysicalMediaPrintingEngine"));
        assertFalse(medieval.get("PhysicalMediaPrintingEngine"));
        assertFalse(medieval.get("SovereignTreasuryBondEngine"));
        assertTrue(earlyModern.get("PhysicalMediaPrintingEngine"));
        assertTrue(earlyModern.get("SovereignTreasuryBondEngine"));
        assertTrue(earlyModern.get("CrosbyColumbianExchangeEngine"));
        assertTrue(post1950.get("PhysicalMediaPrintingEngine"));
        assertFalse(future2050.get("PhysicalMediaPrintingEngine")); // Superseded by digital InformationEntropyEngine after 2010 CE
        assertFalse(mars.get("CrosbyColumbianExchangeEngine"));

        // Category IV & V: Industrial, Modern & Prospective engines with realistic upper & lower bounds up to 2200 CE
        assertFalse(medieval.get("PomeranzGreatDivergenceEngine"));
        assertFalse(earlyModern.get("PomeranzGreatDivergenceEngine"));
        assertTrue(industrial1800.get("PomeranzGreatDivergenceEngine")); // Active [1750, 1914 CE]
        assertTrue(industrial1800.get("RicardoDifferentialLandRentEngine")); // Active [1750, 1950 CE]
        assertFalse(post1950.get("PomeranzGreatDivergenceEngine")); // Deactivates after 1914 CE
        assertFalse(post1950.get("RicardoDifferentialLandRentEngine")); // Deactivates after 1950 CE
        assertFalse(medieval.get("PublicSanitationWaterGridEngine"));
        assertFalse(earlyModern.get("PublicSanitationWaterGridEngine"));
        assertTrue(post1950.get("LewisDualSectorTurningPointEngine")); // Active [1850, 2050 CE]
        assertTrue(post1950.get("PublicSanitationWaterGridEngine"));
        assertFalse(post1950.get("GeoengineeringAlbedoFeedbackEngine"));
        assertFalse(post1950.get("NordhausDiceHybridEngine"));

        // Future 2050 CE: Lewis & Kurzweil still active; speculative geoengineering, terraforming & Earth ISRU stay unchecked (false)
        assertTrue(future2050.get("LewisDualSectorTurningPointEngine"));
        assertTrue(future2050.get("KurzweilAcceleratingReturnsEngine"));
        assertFalse(future2050.get("GeoengineeringAlbedoFeedbackEngine"));
        assertFalse(future2050.get("IsruAutarkyAndSpaceColonizationEngine"));
        assertFalse(future2050.get("TerraformingEngine"));

        // Deep Prospective 2200 CE: Transitional 20th/21st-century regimes deactivate; speculative engines remain unchecked (false) by default
        assertFalse(prospective2200.get("LewisDualSectorTurningPointEngine")); // Ends 2050 CE
        assertFalse(prospective2200.get("CordenNearyDutchDiseaseEngine")); // Ends 2060 CE
        assertFalse(prospective2200.get("KurzweilAcceleratingReturnsEngine")); // Ends 2060 CE
        assertTrue(prospective2200.get("PublicSanitationWaterGridEngine"));
        assertFalse(prospective2200.get("GeoengineeringAlbedoFeedbackEngine"));
        assertFalse(prospective2200.get("IsruAutarkyAndSpaceColonizationEngine"));
        assertFalse(prospective2200.get("TerraformingEngine"));
        // On Mars, sealed-dome ISRU autarky is active, whereas planetary Terraforming stays unchecked by default
        assertTrue(mars.get("IsruAutarkyAndSpaceColonizationEngine"));
        assertFalse(mars.get("TerraformingEngine"));

        // Category VI: Specialized regional, counterfactual, speculative & pure-theory sandbox engines ALWAYS unchecked by default
        for (Map<String, Boolean> cfg : List.of(plio, paleo, medieval, earlyModern, industrial1800, post1950, future2050, prospective2200, mars)) {
            assertFalse(cfg.get("AmerindianEcosystemEngine"));
            assertFalse(cfg.get("EdoJapanIsolationEngine"));
            assertFalse(cfg.get("RomanImperialCliodynamicEngine"));
            assertFalse(cfg.get("World3PureEngine"));
            assertFalse(cfg.get("HandyNasaPureEngine"));
            assertFalse(cfg.get("NordhausDiceHybridEngine"));
            assertFalse(cfg.get("NordhausDicePureEngine"));
            assertFalse(cfg.get("PinkerViolenceDeclinePureEngine"));
            assertFalse(cfg.get("NuclearWarfareClimateEngine"));
            assertFalse(cfg.get("GeoengineeringAlbedoFeedbackEngine"));
            assertFalse(cfg.get("TerraformingEngine"));
            assertFalse(cfg.get("BifurcationChaosEngine"));
        }
    }

    @Test
    @DisplayName("Verify Strict 1-to-1 Bijection Between UI Checkboxes, AutoEpochScenarioHelper, and Java Engine Classes")
    void testStrictBijectionBetweenCatalogCheckboxesAndExecutableJavaClasses() {
        List<EngineMeta> uiCatalog = ScenarioEngineRegistry.getOptionalEngines();
        Map<String, Boolean> calibrated = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", 1800L);

        assertEquals(66, uiCatalog.size(), "UI Optional Engines Catalog must contain the 66 Stratum 3 institutional/historical engines");
        assertEquals(66, calibrated.size(), "AutoEpochScenarioHelper must calibrate the 66 Stratum 3 institutional/historical engines");

        Set<String> uiIds = uiCatalog.stream().map(EngineMeta::id).collect(Collectors.toSet());
        assertEquals(66, uiIds.size(), "UI Optional Engines Catalog must not contain duplicate engine IDs");
        assertEquals(uiIds, calibrated.keySet(), "UI Optional Engines Catalog IDs and AutoEpochScenarioHelper keys must match 1-to-1");

        // Verify deleted/phantom engines are completely absent
        List<String> deletedEngines = List.of(
                "PsychohistoryPureEngine",
                "KardashevPureEngine",
                "TechnologicalSingularityEngine",
                "AiAutonomousRegulationPureEngine",
                "SovereignAIGovernanceEngine",
                "AutoRegulationPureEngine",
                "FertileCrescentSalinizationEngine",
                "OldowanMarrowPercussionEngine",
                "MammothBoneHabitationEngine"
        );
        for (String deleted : deletedEngines) {
            assertFalse(uiIds.contains(deleted), "Deleted/phantom engine must not appear in UI catalog: " + deleted);
            assertFalse(calibrated.containsKey(deleted), "Deleted/phantom engine must not appear in AutoEpochScenarioHelper: " + deleted);
        }

        // Verify every single engine ID resolves to an actual compiled Java class in engines.tier2 or engines.tier1
        List<String> candidatePackages = List.of(
                "org.ether.society.engines.tier2.theories.",
                "org.ether.society.engines.tier2.historical.",
                "org.ether.society.engines.tier1."
        );
        for (String engineId : uiIds) {
            Class<?> resolvedClass = null;
            for (String pkg : candidatePackages) {
                try {
                    resolvedClass = Class.forName(pkg + engineId);
                    break;
                } catch (ClassNotFoundException ignored) {
                    // Try next package
                }
            }
            assertNotNull(resolvedClass, "Engine ID '" + engineId + "' in catalog does not correspond to any existing Java class!");
        }
    }

    @Test
    @DisplayName("Generate Mars Outpost Scenario")
    void testMarsScenario() {
        Scenario s = AutoEpochScenarioGenerator.generateScenarioForEpoch("mars", 2026L);
        assertNotNull(s);
        assertEquals(2026L, s.getStartDateYear());
        assertNotNull(s.getPlanetPreset());
        assertTrue(s.getName().toLowerCase().contains("mars"));
    }

    @Test
    @DisplayName("Verify DataFallbackStrategy options in scenario generation")
    void testFallbackStrategies() {
        Scenario sInterp = AutoEpochScenarioGenerator.generateScenarioForEpoch("earth", 1450L, false,
                org.ether.society.data.TemporalTensorRepository.DataFallbackStrategy.CONTINUOUS_INTERPOLATION);
        assertNotNull(sInterp);
        assertEquals(1450L, sInterp.getStartDateYear());

        Scenario sEarlier = AutoEpochScenarioGenerator.generateScenarioForEpoch("earth", 1450L, false,
                org.ether.society.data.TemporalTensorRepository.DataFallbackStrategy.PREVIOUS_EARLIER_EPOCH);
        assertNotNull(sEarlier);
        assertEquals(1450L, sEarlier.getStartDateYear());

        Scenario sClosest = AutoEpochScenarioGenerator.generateScenarioForEpoch("earth", 1450L, false,
                org.ether.society.data.TemporalTensorRepository.DataFallbackStrategy.CLOSEST_ANCHOR_EPOCH);
        assertNotNull(sClosest);
        assertEquals(1450L, sClosest.getStartDateYear());
    }
}
