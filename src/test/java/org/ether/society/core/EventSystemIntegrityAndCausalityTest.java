/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.data.WikidataEventsFetcher;
import org.ether.society.database.Polity;
import org.ether.society.engines.tier1.AlbedoClimateEngine;
import org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine;
import org.ether.society.events.EventSystem;
import org.ether.society.events.HistoricalIntervention;
import org.ether.society.events.HistoricalInterventionRegistry;
import org.ether.society.events.LeaderArchetype;
import org.ether.society.model.Biome;
import org.ether.society.model.ClimateEvent;
import org.ether.society.model.EventCategory;
import org.ether.society.model.PhysicalShockType;
import org.ether.society.model.Scenario;
import org.ether.society.persistence.EtherJsonHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated Event System Integrity, Catalog Schema &amp; Physical Causality Guardrail Suite.
 *
 * <p>Enforces the same rigor on the historical/stochastic event pipeline as
 * {@code ArchitectureIntegrityAuditTest} and {@code PhysicalCausalitySmokeTest} enforce on kernels:
 * zero malformed catalog JSON, zero unmapped {@code PhysicalShockType.UNKNOWN} physical events,
 * verified non-zero physical impact for every shock type, spatial attenuation, magnitude monotonicity,
 * end-to-end calendar triggering without double-firing, and strict counterfactual What-If isolation.</p>
 */
public class EventSystemIntegrityAndCausalityTest {

    private static final ObjectMapper MAPPER = EtherJsonHelper.getMapper();

    private static WorldBuffer createTemperateCoastalBuffer(int capacity) {
        WorldBuffer wb = new WorldBuffer(capacity);
        Arrays.fill(wb.getElevation(), 15.0f); // Coastal-eligible (<= 25 m) and terrestrial
        Arrays.fill(wb.getTemperature(), 18.0f);
        Arrays.fill(wb.getRainfall(), 900.0f);
        Arrays.fill(wb.getBiomes(), (byte) Biome.PLAINS.ordinal());
        Arrays.fill(wb.getCellAreaKm2Array(), 1770.49f);
        Arrays.fill(wb.getHumanPopulation(), 100_000.0f);
        Arrays.fill(wb.getCapitalStructural(), 40_000_000.0f);
        Arrays.fill(wb.getCapitalConverter(), 10_000_000.0f);
        for (int i = 0; i < capacity; i++) wb.syncTotalCapitalSlot(i);
        Arrays.fill(wb.getMetalResource(), 50_000.0f);
        Arrays.fill(wb.getFluxPressure(), 1.0f);
        Arrays.fill(wb.getFoodResource(), 500_000.0f);
        Arrays.fill(wb.getBiomassAgriculture(), 200_000.0f);
        Arrays.fill(wb.getBiomassNatural(), 50_000.0f);
        Arrays.fill(wb.getBiomassFish(), 10_000.0f);
        Arrays.fill(wb.getWoodResource(), 20_000.0f);
        Arrays.fill(wb.getFreshwaterAquifer(), 10_000.0f);
        Arrays.fill(wb.getPollutionLevel(), 10.0f);
        wb.setLastTickDtYears(1.0 / 12.0);
        for (int i = 0; i < capacity; i++) {
            wb.getLatitudes()[i] = 20.0f + i * 2.0f; // lat ~20..24 (cyclones, locusts, terrestrial)
            wb.getLongitudes()[i] = 15.0f;
        }
        return wb;
    }

    private static AgentBuffer createSingleCohortAgentBuffer(int hexId, float mass) {
        AgentBuffer ab = new AgentBuffer(4);
        ab.getHexIds()[0] = hexId;
        ab.getMass()[0] = mass;
        ab.setActiveHighWaterMark(1);
        return ab;
    }

    @Test
    @DisplayName("1. Historical Events Catalog: flat JSON array, valid schema, zero UNKNOWN shock types, 100% PathogenProfile coverage")
    void testCatalogSchemaAndPathogenProfileCoverage() throws Exception {
        File catalogFile = new File(WikidataEventsFetcher.CATALOG_FILE_PATH);
        assertTrue(catalogFile.exists(), "Authoritative historical_events_catalog.json must exist");

        JsonNode root = MAPPER.readTree(catalogFile);
        assertTrue(root.isArray(),
                "historical_events_catalog.json MUST be a flat JSON array (never wrapped in {\"value\": [...]})");
        assertTrue(root.size() >= 1800,
                "historical_events_catalog.json must contain >= 1800 events; found " + root.size());

        Set<String> validCategories = Set.of("NATURAL", "ANTHROPIC", "CHRONICLE_MILESTONE");
        List<String> failures = new ArrayList<>();
        int physicalCount = 0;
        int pandemicCount = 0;

        for (int idx = 0; idx < root.size(); idx++) {
            JsonNode n = root.get(idx);
            String name = n.path("name").asText("");
            String type = n.path("type").asText("");
            String cat = n.path("category").asText("");
            double lat = n.path("latitude").asDouble(Double.NaN);
            double lon = n.path("longitude").asDouble(Double.NaN);
            String profField = n.path("pathogenProfile").asText("");

            int year = n.path("year").asInt(0);
            if (year > 2025) {
                failures.add("idx=" + idx + " (" + name + "): future speculative event (year=" + year + ") forbidden in historical catalog; must live in scenario preset JSON");
            }
            if (name.isBlank()) failures.add("idx=" + idx + ": blank name");
            if (type.isBlank()) failures.add("idx=" + idx + " (" + name + "): blank type");
            if (!validCategories.contains(cat)) {
                failures.add("idx=" + idx + " (" + name + "): non-canonical category='" + cat + "'");
            }
            if (!Double.isFinite(lat) || lat < -90.0 || lat > 90.0
                    || !Double.isFinite(lon) || lon < -180.0 || lon > 180.0) {
                failures.add("idx=" + idx + " (" + name + "): invalid coords (" + lat + ", " + lon + ")");
            }
            if ("VIRGIN_SOIL".equalsIgnoreCase(profField)) {
                failures.add("idx=" + idx + " (" + name + "): obsolete VIRGIN_SOIL profile still present");
            }
            if (name.toLowerCase().contains("grand mourir")) {
                failures.add("idx=" + idx + " (" + name + "): forbidden 'Grand Mourir' phrasing");
            }

            if (!"CHRONICLE_MILESTONE".equals(cat)) {
                physicalCount++;
                PhysicalShockType shock = PhysicalShockType.fromString(type);
                if (shock == PhysicalShockType.UNKNOWN) {
                    failures.add("idx=" + idx + " (" + name + "): physical event type='" + type + "' maps to UNKNOWN");
                }
                if (shock == PhysicalShockType.PANDEMIC) {
                    pandemicCount++;
                    SpatialMetapopulationSEIREngine.PathogenProfile resolved =
                            SpatialMetapopulationSEIREngine.PathogenProfile.resolve(name);
                    if (resolved == SpatialMetapopulationSEIREngine.PathogenProfile.DEFAULT) {
                        failures.add("idx=" + idx + " (" + name + "): pandemic resolves to DEFAULT PathogenProfile");
                    }
                }
            }
        }

        assertTrue(failures.isEmpty(),
                "Catalog integrity violations (" + failures.size() + "):\n"
                        + String.join("\n", failures.subList(0, Math.min(20, failures.size()))));
        assertTrue(physicalCount >= 240, "Catalog must contain >= 240 physical events; got " + physicalCount);
        assertTrue(pandemicCount >= 28, "Catalog must contain >= 28 specific pandemics; got " + pandemicCount);

        List<ClimateEvent> loadedAll = WikidataEventsFetcher.getOrBuildFullCatalog();
        assertEquals(root.size(), loadedAll.size(),
                "WikidataEventsFetcher.getOrBuildFullCatalog() must parse every entry of historical_events_catalog.json");
        List<ClimateEvent> loadedPhys = WikidataEventsFetcher.loadPhysicalEvents(-100_000, true, true);
        assertEquals(physicalCount, loadedPhys.size(),
                "WikidataEventsFetcher.loadPhysicalEvents() must return all physical catalog events");
    }

    @Test
    @DisplayName("2. All Scenario Presets: valid JSON, monotonic dates, non-UNKNOWN embedded events, What-If isolation flags")
    void testAllScenarioPresetsIntegrityAndShockTypes() throws Exception {
        Path presetsDir = Path.of("src/main/resources/data/presets/scenarios");
        assertTrue(Files.isDirectory(presetsDir), "Scenario presets directory must exist");

        List<Path> presetFiles;
        try (Stream<Path> s = Files.list(presetsDir)) {
            presetFiles = s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        assertTrue(presetFiles.size() >= 50, "Expected >= 50 scenario presets; found " + presetFiles.size());

        List<String> failures = new ArrayList<>();
        boolean checkedSupervolcano = false;
        boolean checkedToba = false;
        boolean checkedBronzeAge = false;
        boolean checkedWhatIf1492 = false;
        boolean checkedIso1200 = false;

        for (Path p : presetFiles) {
            String fname = p.getFileName().toString();
            JsonNode j = MAPPER.readTree(p.toFile());
            long startY = j.path("startDateYear").asLong(0);
            long endY = j.path("endDateYear").asLong(0);
            double dtDays = j.path("temporalResolutionDays").asDouble(0.0);
            double kpc = j.path("initialCapitalPerCapita").asDouble(0.0);

            if (startY >= endY) failures.add(fname + ": startDateYear (" + startY + ") >= endDateYear (" + endY + ")");
            if (dtDays <= 0.0) failures.add(fname + ": non-positive temporalResolutionDays=" + dtDays);
            if (kpc <= 0.0) failures.add(fname + ": non-positive initialCapitalPerCapita=" + kpc);

            JsonNode evts = j.path("climateEvents");
            if (evts.isArray()) {
                for (JsonNode ev : evts) {
                    String type = ev.path("type").asText("");
                    PhysicalShockType shock = PhysicalShockType.fromString(type);
                    if (shock == PhysicalShockType.UNKNOWN) {
                        failures.add(fname + ": embedded ClimateEvent type='" + type + "' maps to UNKNOWN");
                    }
                }
            }

            if (fname.equals("earth_+2060_supervolcano_2060.json")) {
                checkedSupervolcano = true;
                assertTrue(evts.isArray() && evts.size() >= 1,
                        "Supervolcano 2060 preset must include at least one scheduled VOLCANO event");
                assertEquals(PhysicalShockType.VOLCANO, PhysicalShockType.fromString(evts.get(0).path("type").asText("")));
            }
            if (fname.equals("earth_-74000_toba_cataclysm_74k.json")) {
                checkedToba = true;
                assertTrue(evts.isArray() && evts.size() >= 1);
                assertEquals(PhysicalShockType.VOLCANO, PhysicalShockType.fromString(evts.get(0).path("type").asText("")));
            }
            if (fname.equals("earth_-1200_bronze_age_collapse_1200bc.json")) {
                checkedBronzeAge = true;
                assertTrue(evts.isArray() && evts.size() >= 1);
                assertEquals(PhysicalShockType.DROUGHT, PhysicalShockType.fromString(evts.get(0).path("type").asText("")));
            }
            if (fname.equals("earth_+1492_whatif_americas_no_contact.json")) {
                checkedWhatIf1492 = true;
                assertFalse(j.path("randomEventsEnabled").asBoolean(true));
                assertFalse(j.path("historicalNaturalEventsEnabled").asBoolean(true),
                        "What-If 1492 Americas must disable historicalNaturalEventsEnabled to prevent Old World pathogen leakage");
                assertFalse(j.path("historicalAnthropicEventsEnabled").asBoolean(true),
                        "What-If 1492 Americas must disable historicalAnthropicEventsEnabled");
            }
            if (fname.equals("earth_+1200_americas_isolation_1200.json")) {
                checkedIso1200 = true;
                assertFalse(j.path("historicalNaturalEventsEnabled").asBoolean(true));
                assertFalse(j.path("historicalAnthropicEventsEnabled").asBoolean(true));
            }
        }

        assertTrue(failures.isEmpty(), "Scenario preset violations:\n" + String.join("\n", failures));
        assertTrue(checkedSupervolcano && checkedToba && checkedBronzeAge && checkedWhatIf1492 && checkedIso1200,
                "All 5 signature scenario presets must have been verified");
    }

    @Test
    @DisplayName("3. Exhaustive PhysicalShockType Causality: every physical shock type mutates WorldBuffer cleanly with zero NaN/negatives")
    void testEveryPhysicalShockTypeProducesNonZeroImpactAndNoNaN() {
        double savedSoot = AlbedoClimateEngine.getGlobalSootOpticalDepth();
        double savedSai = AlbedoClimateEngine.getGlobalSaiAerosolLoadingTg();
        try {
            List<String> noOpTypes = new ArrayList<>();
            for (PhysicalShockType shock : PhysicalShockType.values()) {
                if (shock == PhysicalShockType.UNKNOWN
                        || shock == PhysicalShockType.TECH_SINGULARITY
                        || shock == PhysicalShockType.RENAISSANCE_BOOM) {
                    continue;
                }
                AlbedoClimateEngine.setGlobalSootOpticalDepth(0.0);
                AlbedoClimateEngine.setGlobalSaiAerosolLoadingTg(0.0);

                WorldBuffer wb = createTemperateCoastalBuffer(1);
                AgentBuffer ab = createSingleCohortAgentBuffer(0, 100_000.0f);
                String sampleName = (shock == PhysicalShockType.PANDEMIC) ? "Black Death (Yersinia pestis)" : shock.name();

                float pop0 = wb.getHumanPopulation()[0];
                float cap0 = wb.getResourceCapital()[0];
                float food0 = wb.getFoodResource()[0];
                float bioAgr0 = wb.getBiomassAgriculture()[0];
                float bioNat0 = wb.getBiomassNatural()[0];
                float bioFish0 = wb.getBiomassFish()[0];
                float wood0 = wb.getWoodResource()[0];
                float aq0 = wb.getFreshwaterAquifer()[0];
                float temp0 = wb.getTemperature()[0];
                float rain0 = wb.getRainfall()[0];
                float pol0 = wb.getPollutionLevel()[0];
                float elev0 = wb.getElevation()[0];

                EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(
                        wb, ab, null, shock.name(), sampleName, 8.0, 20.0, 15.0, 0.0, 500.0, 365);

                boolean changed = wb.getHumanPopulation()[0] != pop0
                        || wb.getResourceCapital()[0] != cap0
                        || wb.getFoodResource()[0] != food0
                        || wb.getBiomassAgriculture()[0] != bioAgr0
                        || wb.getBiomassNatural()[0] != bioNat0
                        || wb.getBiomassFish()[0] != bioFish0
                        || wb.getWoodResource()[0] != wood0
                        || wb.getFreshwaterAquifer()[0] != aq0
                        || wb.getTemperature()[0] != temp0
                        || wb.getRainfall()[0] != rain0
                        || wb.getPollutionLevel()[0] != pol0
                        || wb.getElevation()[0] != elev0
                        || AlbedoClimateEngine.getGlobalSootOpticalDepth() != 0.0
                        || AlbedoClimateEngine.getGlobalSaiAerosolLoadingTg() != 0.0;

                if (!changed) {
                    noOpTypes.add(shock.name());
                }

                // Positivity, finiteness & Law-3 bi-class capital closure invariants
                assertTrue(Float.isFinite(wb.getHumanPopulation()[0]) && wb.getHumanPopulation()[0] >= 0.0f, shock + ": invalid pop");
                assertTrue(Float.isFinite(wb.getResourceCapital()[0]) && wb.getResourceCapital()[0] >= 0.0f, shock + ": invalid cap");
                assertEquals(wb.getCapitalStructural()[0] + wb.getCapitalConverter()[0], wb.getResourceCapital()[0], 10.0f,
                        shock + ": Law-3 bi-class capital (K_struct + K_conv) must stay synchronized with resourceCapital");
                assertTrue(Float.isFinite(wb.getFoodResource()[0]) && wb.getFoodResource()[0] >= 0.0f, shock + ": invalid food");
                assertTrue(Float.isFinite(wb.getTemperature()[0]), shock + ": NaN temp");
                assertTrue(Float.isFinite(ab.getMass()[0]) && ab.getMass()[0] >= 0.0f, shock + ": invalid agent mass");
            }
            assertTrue(noOpTypes.isEmpty(),
                    "PhysicalShockTypes with ZERO physical effect (silent no-op): " + noOpTypes);
        } finally {
            AlbedoClimateEngine.setGlobalSootOpticalDepth(savedSoot);
            AlbedoClimateEngine.setGlobalSaiAerosolLoadingTg(savedSai);
        }
    }

    @Test
    @DisplayName("4. Spatial Attenuation & Magnitude Monotonicity: epicenter > mid-range > out-of-range, mag 9 > mag 5")
    void testSpatialAttenuationAndMagnitudeMonotonicity() {
        double savedSoot = AlbedoClimateEngine.getGlobalSootOpticalDepth();
        try {
            WorldBuffer wb = createTemperateCoastalBuffer(3);
            wb.getLatitudes()[0] = 40.0f; wb.getLongitudes()[0] = 14.0f;   // Epicenter (0 km)
            wb.getLatitudes()[1] = 42.0f; wb.getLongitudes()[1] = 14.0f;   // Mid-range (~222 km)
            wb.getLatitudes()[2] = 0.0f;  wb.getLongitudes()[2] = -60.0f;  // Far away (>8,000 km)

            EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(
                    wb, null, null, "EARTHQUAKE", "Test Quake", 8.5, 40.0, 14.0, 0.0, 600.0, 7);

            double loss0 = 50_000_000.0 - wb.getResourceCapital()[0];
            double loss1 = 50_000_000.0 - wb.getResourceCapital()[1];
            double loss2 = 50_000_000.0 - wb.getResourceCapital()[2];

            assertTrue(loss0 > loss1 && loss1 > 0.0,
                    "Capital loss must attenuate strictly with distance: epicenter=" + loss0 + ", mid=" + loss1);
            assertEquals(0.0, loss2, 1e-3, "Cell outside event radius must experience zero shock");

            // Magnitude monotonicity across 4 distinct shock categories
            for (String shockType : List.of("VOLCANO", "WAR", "DROUGHT", "PANDEMIC")) {
                WorldBuffer wbLow = createTemperateCoastalBuffer(1);
                WorldBuffer wbHigh = createTemperateCoastalBuffer(1);
                String evName = shockType.equals("PANDEMIC") ? "Smallpox Outbreak" : shockType;

                EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(
                        wbLow, null, null, shockType, evName, 4.0, 20.0, 15.0, 0.0, 500.0, 180);
                EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(
                        wbHigh, null, null, shockType, evName, 9.0, 20.0, 15.0, 0.0, 500.0, 180);

                double impactLow = (100_000.0 - wbLow.getHumanPopulation()[0])
                        + (500_000.0 - wbLow.getFoodResource()[0])
                        + (50_000_000.0 - wbLow.getResourceCapital()[0]) * 1e-3;
                double impactHigh = (100_000.0 - wbHigh.getHumanPopulation()[0])
                        + (500_000.0 - wbHigh.getFoodResource()[0])
                        + (50_000_000.0 - wbHigh.getResourceCapital()[0]) * 1e-3;

                assertTrue(impactHigh > impactLow && impactLow > 0.0,
                        shockType + ": mag 9.0 impact (" + impactHigh + ") must strictly exceed mag 4.0 (" + impactLow + ")");
            }
        } finally {
            AlbedoClimateEngine.setGlobalSootOpticalDepth(savedSoot);
        }
    }

    @Test
    @DisplayName("5. Pathogen Profile Differentiation & AgentBuffer Closure: acute (Plague/Smallpox) > chronic (Leprosy/Malaria)")
    void testPathogenProfilesDifferentiationAndAgentBufferClosure() {
        WorldBuffer wbPlague = createTemperateCoastalBuffer(1);
        AgentBuffer abPlague = createSingleCohortAgentBuffer(0, 100_000.0f);
        EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(
                wbPlague, abPlague, null, "PANDEMIC", "Black Death (Yersinia pestis)", 9.0, 20.0, 15.0, 0.0, 500.0, 365);

        WorldBuffer wbLeprosy = createTemperateCoastalBuffer(1);
        AgentBuffer abLeprosy = createSingleCohortAgentBuffer(0, 100_000.0f);
        EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(
                wbLeprosy, abLeprosy, null, "PANDEMIC", "Endemic Leprosy (Mycobacterium leprae)", 9.0, 20.0, 15.0, 0.0, 500.0, 365);

        double plagueLoss = 100_000.0 - wbPlague.getHumanPopulation()[0];
        double leprosyLoss = 100_000.0 - wbLeprosy.getHumanPopulation()[0];

        assertTrue(plagueLoss > leprosyLoss * 3.0,
                "Acute Yersinia pestis mortality (" + plagueLoss + ") must far exceed chronic Leprosy (" + leprosyLoss + ")");
        assertEquals(wbPlague.getHumanPopulation()[0], abPlague.getMass()[0], 2.0f,
                "AgentBuffer.mass must stay exactly closed with WorldBuffer.humanPopulation after pandemic shock");
        assertEquals(wbLeprosy.getHumanPopulation()[0], abLeprosy.getMass()[0], 2.0f,
                "AgentBuffer.mass must stay closed after chronic pathogen shock");
    }

    @Test
    @DisplayName("6. End-to-End Event Firing (1492 Columbian Exchange) & Strict What-If Counterfactual Isolation")
    void testEndToEndCatalogFiringAndWhatIfIsolation() {
        double savedSoot = AlbedoClimateEngine.getGlobalSootOpticalDepth();
        try {
            // A. Historical 1492-1650 Earth scenario: must auto-load catalog events (1495 Syphilis, 1520 Smallpox, 1600 Huaynaputina, etc.)
            Scenario hist1492 = new Scenario();
            hist1492.setName("Test Historical 1492");
            hist1492.setStartDateYear(1492);
            hist1492.setEndDateYear(1650);
            hist1492.setHistoricalNaturalEventsEnabled(true);
            hist1492.setHistoricalAnthropicEventsEnabled(true);
            hist1492.setClimateEvents(new ArrayList<>());

            PreComputeClimateAndResourceHelper.ensureCanonicalHistoricalEvents(hist1492);
            List<ClimateEvent> scheduled = hist1492.getClimateEvents();
            assertTrue(scheduled.size() >= 15,
                    "1492-1650 historical scenario must schedule >= 15 physical catalog events; got " + scheduled.size());
            assertTrue(scheduled.stream().anyMatch(e -> e.getYear() == 1495 && e.getName().toLowerCase().contains("syphilis")),
                    "1492-1650 must include 1495 Naples Syphilis outbreak");
            assertTrue(scheduled.stream().anyMatch(e -> e.getYear() == 1520 && e.getName().toLowerCase().contains("variole")),
                    "1492-1650 must include 1520 Americas Smallpox outbreak");
            assertTrue(scheduled.stream().anyMatch(e -> e.getYear() == 1600 && e.getName().toLowerCase().contains("huaynaputina")),
                    "1492-1650 must include 1600 Huaynaputina VEI-6 eruption");

            // Fire 1495 Syphilis at Naples (40.85, 14.27) via H3BufferAndEventCoordinator and verify single-fire + physical impact
            WorldBuffer wb = createTemperateCoastalBuffer(1);
            wb.getLatitudes()[0] = 40.85f; wb.getLongitudes()[0] = 14.27f;
            AgentBuffer ab = createSingleCohortAgentBuffer(0, 100_000.0f);
            SimulationTimeCoordinator clock = new SimulationTimeCoordinator(1495);
            clock.setTimeStep(SimulationTimeStep.ofDays(30.4375));
            // Advance 3 months (0->Jan, 1->Feb, 2->Mar) so 1495-03-01 is due
            clock.advanceTick();
            clock.advanceTick();
            clock.advanceTick();

            EventSystem eventSystem = new EventSystem();
            Set<String> firedKeys = new HashSet<>();
            H3BufferAndEventCoordinator.checkScenarioClimateEvents(hist1492, clock, 1L, firedKeys, eventSystem, wb, ab);

            float popAfterFire = wb.getHumanPopulation()[0];
            int firedCountAfterTick1 = firedKeys.size();
            assertTrue(firedKeys.stream().anyMatch(k -> k.contains("1495") && k.toLowerCase().contains("syphilis")),
                    "1495 Syphilis event must trigger when clock passes 1495-03-01");
            assertTrue(popAfterFire < 100_000.0f,
                    "Triggered 1495 Syphilis event must measurably impact Naples cell population");
            assertFalse(eventSystem.getChronicleHistory().isEmpty(),
                    "Triggered scenario event must be recorded in EventSystem chronicle");

            // Calling checkScenarioClimateEvents again at same date must NOT double-fire
            H3BufferAndEventCoordinator.checkScenarioClimateEvents(hist1492, clock, 2L, firedKeys, eventSystem, wb, ab);
            assertEquals(firedCountAfterTick1, firedKeys.size(), "Already-fired events must never double-fire");
            assertEquals(popAfterFire, wb.getHumanPopulation()[0], 1e-6f, "No double-shock on repeated tick");

            // B. Counterfactual What-If 1492 Americas: historicalNaturalEventsEnabled=false & Anthropic=false -> ZERO events scheduled
            Scenario whatIf1492 = new Scenario();
            whatIf1492.setName("Test What-If 1492 Americas");
            whatIf1492.setStartDateYear(1492);
            whatIf1492.setEndDateYear(1850);
            whatIf1492.setHistoricalNaturalEventsEnabled(false);
            whatIf1492.setHistoricalAnthropicEventsEnabled(false);
            whatIf1492.setClimateEvents(new ArrayList<>());

            PreComputeClimateAndResourceHelper.ensureCanonicalHistoricalEvents(whatIf1492);
            assertTrue(whatIf1492.getClimateEvents().isEmpty(),
                    "What-If counterfactual with historical events disabled MUST schedule 0 catalog events");
        } finally {
            AlbedoClimateEngine.setGlobalSootOpticalDepth(savedSoot);
        }
    }

    @Test
    @DisplayName("7. God Mode Chronology Integration & Zero Hardcoded Java Event Catalogs")
    void testGodModeChronologyAndZeroHardcodedJavaCatalogs() throws Exception {
        // A. Zero hardcoded event/leader fallback catalogs in Java source
        String preComputeSrc = Files.readString(Path.of("src/main/java/org/ether/society/core/PreComputeClimateAndResourceHelper.java"));
        assertFalse(preComputeSrc.contains("new ClimateEvent("),
                "PreComputeClimateAndResourceHelper must NOT hardcode ClimateEvent entries (all events must come from JSON)");
        String leaderRegSrc = Files.readString(Path.of("src/main/java/org/ether/society/events/HistoricalInterventionRegistry.java"));
        assertFalse(leaderRegSrc.contains("ALEXANDER_FALLBACK"),
                "HistoricalInterventionRegistry must NOT hardcode fallback leaders in Java");

        // B. God Mode user-injected event scheduled on a What-If scenario (historicalNaturalEventsEnabled=false) MUST fire
        Scenario whatIf = new Scenario();
        whatIf.setName("God Mode What-If Test");
        whatIf.setStartDateYear(1500);
        whatIf.setEndDateYear(1600);
        whatIf.setHistoricalNaturalEventsEnabled(false);
        whatIf.setHistoricalAnthropicEventsEnabled(false);
        whatIf.setClimateEvents(new ArrayList<>());

        ClimateEvent gmScheduled = new ClimateEvent(
                EventCategory.NATURAL, "VOLCANO", "God Mode Custom Eruption", 1510, 6, 15, 20.0, 15.0, 10.0, 8.5, 365);
        gmScheduled.setUserInjected(true);
        whatIf.getClimateEvents().add(gmScheduled);

        // Also add an immediately-executed God Mode event (already marked fired in firedKeys) -> stays in chronology, never double-fires
        ClimateEvent gmImmediate = new ClimateEvent(
                EventCategory.NATURAL, "EARTHQUAKE", "God Mode Immediate Quake", 1505, 1, 1, 20.0, 15.0, 10.0, 8.0, 7);
        gmImmediate.setUserInjected(true);
        whatIf.getClimateEvents().add(gmImmediate);

        WorldBuffer wb = createTemperateCoastalBuffer(1);
        AgentBuffer ab = createSingleCohortAgentBuffer(0, 100_000.0f);
        EventSystem eventSystem = new EventSystem();
        Set<String> firedKeys = new HashSet<>();
        firedKeys.add(gmImmediate.computeScenarioEventKey()); // Simulated immediate God Mode execution

        double savedSoot = AlbedoClimateEngine.getGlobalSootOpticalDepth();
        try {
            SimulationTimeCoordinator clock = new SimulationTimeCoordinator(1510);
            clock.setTimeStep(SimulationTimeStep.ofDays(30.4375));
            for (int m = 0; m < 6; m++) clock.advanceTick(); // reaches 1510-07

            H3BufferAndEventCoordinator.checkScenarioClimateEvents(whatIf, clock, 1L, firedKeys, eventSystem, wb, ab);

            assertTrue(firedKeys.contains(gmScheduled.computeScenarioEventKey()),
                    "God Mode user-injected event must fire even when historicalNaturalEventsEnabled=false");
            assertEquals(1, eventSystem.getChronicleHistory().size(),
                    "Only the newly due scheduled God Mode event should trigger (immediate event must not double-fire)");
            assertTrue(wb.getFoodResource()[0] < 500_000.0f,
                    "Triggered God Mode volcano must physically impact WorldBuffer");
        } finally {
            AlbedoClimateEngine.setGlobalSootOpticalDepth(savedSoot);
        }
    }

    @Test
    @DisplayName("8. Historical Leaders (Great Man Counterfactual): JSON schema, Lavoisier capital closure & Polity effects")
    void testHistoricalLeadersCatalogTriggeringAndGreatManCausality() {
        List<HistoricalIntervention> leaders = HistoricalInterventionRegistry.getInstance().getInterventions();
        assertTrue(leaders.size() >= 50,
                "earth_historical_leaders.json must contain >= 50 historical leaders; got " + leaders.size());

        Set<LeaderArchetype> archetypesSeen = new HashSet<>();
        for (HistoricalIntervention hi : leaders) {
            assertNotNull(hi.getId());
            assertFalse(hi.getId().isBlank());
            assertNotNull(hi.getName());
            assertFalse(hi.getName().isBlank());
            assertNotNull(hi.getArchetype());
            assertTrue(hi.getDurationYears() > 0, hi.getId() + ": durationYears must be > 0");
            assertTrue(hi.getRadiusKm() > 0.0, hi.getId() + ": radiusKm must be > 0");
            assertTrue(hi.getMagnitude() > 0.0, hi.getId() + ": magnitude must be > 0");
            assertTrue(hi.getLatitude() >= -90.0 && hi.getLatitude() <= 90.0, hi.getId() + ": invalid lat");
            assertTrue(hi.getLongitude() >= -180.0 && hi.getLongitude() <= 180.0, hi.getId() + ": invalid lng");
            archetypesSeen.add(hi.getArchetype());
        }
        assertEquals(LeaderArchetype.values().length, archetypesSeen.size(),
                "earth_historical_leaders.json must cover all LeaderArchetype categories");

        // Verify disabled by default
        EventSystem disabledEs = new EventSystem();
        assertFalse(disabledEs.isEnableEarthHistoricalLeaders(),
                "Earth historical leaders must remain disabled by default (epiphenomenon counterfactual toggle)");

        // Enable Great Man counterfactual around Augustus (-27 BCE, Rome 41.90, 12.49)
        Scenario romeScenario = new Scenario();
        romeScenario.setName("Great Man Counterfactual Test");
        romeScenario.setStartDateYear(-50);
        romeScenario.setEndDateYear(50);

        EventSystem es = new EventSystem();
        es.setScenario(romeScenario);
        es.setEnableHistoricalMilestones(false);
        es.setEnableRandomEvents(false);
        es.setEnableEarthHistoricalLeaders(true);

        WorldBuffer wb = createTemperateCoastalBuffer(1);
        wb.getLatitudes()[0] = 41.90f;
        wb.getLongitudes()[0] = 12.49f;
        wb.setLastTickDtYears(1.0);
        float capBefore = wb.getResourceCapital()[0];
        float metalBefore = wb.getMetalResource()[0];
        float woodBefore = wb.getWoodResource()[0];
        float fluxBefore = wb.getFluxPressure()[0];

        org.ether.society.database.H3Cell romeCell = new org.ether.society.database.H3Cell();
        romeCell.setH3Index(1L);
        Polity rome = new Polity("Roman Empire", 0xAA0000, romeCell);
        rome.setStateCapacity(0.50);
        rome.setAsabiyyah(0.50);
        rome.syncBufferIndices(java.util.Map.of(1L, 0));
        List<Polity> nations = List.of(rome);

        es.checkEvents(-27, 0, 15, 100_000L, 500_000.0, wb, null, nations);

        assertFalse(es.getActiveInterventions().isEmpty(),
                "Enabling earthHistoricalLeaders must trigger Augustus at -27 BCE");
        assertTrue(es.getChronicleHistory().stream().anyMatch(e -> "LEADER".equals(e.getType())),
                "Triggered leader must be recorded in EventSystem chronicle");

        // Verify Law-3 bi-class capital persistence, Lavoisier debit, and/or institutional impact
        boolean anyPhysicalOrInstitutionalChange =
                wb.getResourceCapital()[0] != capBefore
                        || wb.getFluxPressure()[0] < fluxBefore
                        || rome.getStateCapacity() != 0.50
                        || rome.getAsabiyyah() != 0.50;
        assertTrue(anyPhysicalOrInstitutionalChange,
                "Active leader intervention must apply measurable physical or institutional deltas");
        assertEquals(wb.getCapitalStructural()[0] + wb.getCapitalConverter()[0], wb.getResourceCapital()[0], 10.0f,
                "Leader capital bonus must stay synchronized with Law-3 bi-class capital");
        if (wb.getResourceCapital()[0] > capBefore) {
            assertTrue(wb.getMetalResource()[0] < metalBefore && wb.getWoodResource()[0] < woodBefore,
                    "Positive leader capital formation must obey Lavoisier metal & wood debit");
        }
    }

    @Test
    @DisplayName("9. Chronicle Singularity Observer: strict read-only bifurcation detection (zero WorldBuffer mutation)")
    void testChronicleSingularityObserverReadOnlyDetection() {
        EventSystem es = new EventSystem();
        assertFalse(es.isEnableChronicleSingularityObserver(),
                "Chronicle singularity observer must default to false (opt-in diagnostic)");
        es.setEnableChronicleSingularityObserver(true);

        Scenario sc = new Scenario();
        sc.setName("Singularity Observer Test");
        sc.setStartDateYear(1000);
        sc.setEndDateYear(1100);

        WorldBuffer wb = createTemperateCoastalBuffer(1);
        wb.getHumanPopulation()[0] = 30_000.0f; // Crosses 25,000 Bronze-Age/city tier

        // Snapshot physical arrays BEFORE observation (Year 1000)
        float[] popSnap1 = wb.getHumanPopulation().clone();
        float[] kStructSnap1 = wb.getCapitalStructural().clone();
        float[] kConvSnap1 = wb.getCapitalConverter().clone();
        float[] capSnap1 = wb.getResourceCapital().clone();
        float[] foodSnap1 = wb.getFoodResource().clone();
        float[] tempSnap1 = wb.getTemperature().clone();

        es.checkPhaseTransitions(1000, 0, wb, List.of(), sc);

        // Strict read-only check
        assertArrayEquals(popSnap1, wb.getHumanPopulation(), "Singularity observer MUST NOT mutate humanPopulation");
        assertArrayEquals(kStructSnap1, wb.getCapitalStructural(), "Singularity observer MUST NOT mutate capitalStructural");
        assertArrayEquals(kConvSnap1, wb.getCapitalConverter(), "Singularity observer MUST NOT mutate capitalConverter");
        assertArrayEquals(capSnap1, wb.getResourceCapital(), "Singularity observer MUST NOT mutate resourceCapital");
        assertArrayEquals(foodSnap1, wb.getFoodResource(), "Singularity observer MUST NOT mutate foodResource");
        assertArrayEquals(tempSnap1, wb.getTemperature(), "Singularity observer MUST NOT mutate temperature");

        int eventsYear1 = es.getChronicleHistory().size();
        assertTrue(eventsYear1 >= 1,
                "Singularity observer must detect urban agglomeration tier crossing (>= 25,000) in chronicle");

        // Year 1001: simulate acute demographic collapse (-67%) and verify observer detects bifurcation read-only
        wb.getHumanPopulation()[0] = 10_000.0f;
        float[] popSnap2 = wb.getHumanPopulation().clone();
        es.checkPhaseTransitions(1001, 0, wb, List.of(), sc);

        assertArrayEquals(popSnap2, wb.getHumanPopulation(), "Singularity observer MUST remain read-only during collapse detection");
        assertTrue(es.getChronicleHistory().size() > eventsYear1,
                "Singularity observer must detect -67% demographic collapse bifurcation");
    }
}
