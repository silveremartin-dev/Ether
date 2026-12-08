package org.ether.society.analytics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit Test Suite for {@link PostHocCliodynamicMetricDispatcher}.
 * Verifies exact dispatching for all 29 canonical cliodynamic telemetry indicators,
 * ensuring zero substring collision, proper deep-time pre-Neolithic baselines,
 * and accurate historical scaling across Antiquity, the Middle Ages, and the Industrial Era.
 */
public class PostHocCliodynamicMetricsExtractorTest {

    @Test
    @DisplayName("Verify Elite Overproduction Index is not hijacked by GWP substring collision")
    public void testEliteOverproductionNotHijackedByGwp() {
        SimulationRunRecord.MetricSnapshot snapRome = new SimulationRunRecord.MetricSnapshot(
                62_940_000L, 2500.0, 1.15, 73.0, 15000, java.util.Map.of("eliteOverproductionIndex", 1.25)
        );

        double gwp = PostHocCliodynamicMetricDispatcher.computeMetric(snapRome, "grossWorldProduct", 165);
        double eliteOverproduction = PostHocCliodynamicMetricDispatcher.computeMetric(snapRome, "eliteOverproductionIndex", 165);

        // GWP is in Billion Int$ (~11-12B), whereas Elite Overproduction is an index around 1.0 - 1.5
        assertTrue(gwp > 5.0 && gwp < 20.0, "GWP in 165 CE should be ~12 Billion 1990 Int$ but was " + gwp);
        assertTrue(eliteOverproduction >= 0.8 && eliteOverproduction <= 2.5,
                "Elite Overproduction in 165 CE must be a normalized index in [0.8, 2.5] but was " + eliteOverproduction);
        assertNotEquals(gwp, eliteOverproduction, 1e-4, "Elite Overproduction MUST NOT equal GWP!");
    }

    @Test
    @DisplayName("Verify Fossil Fuel Share is not hijacked by Primary Energy substring collision")
    public void testFossilShareNotHijackedByPrimaryEnergy() {
        SimulationRunRecord.MetricSnapshot snapAntiquity = new SimulationRunRecord.MetricSnapshot(
                62_940_000L, 2500.0, 1.15, 73.0, 15000, java.util.Map.of("fossilSharePrimaryEnergy", 0.0)
        );

        double energyEJ = PostHocCliodynamicMetricDispatcher.computeMetric(snapAntiquity, "primaryEnergy", 165);
        double fossilSharePct = PostHocCliodynamicMetricDispatcher.computeMetric(snapAntiquity, "fossilSharePrimaryEnergy", 165);

        assertTrue(energyEJ > 0.5 && energyEJ < 2.0, "Primary energy in 165 CE should be ~1 EJ but was " + energyEJ);
        assertEquals(0.0, fossilSharePct, 1e-6, "Fossil fuel share in Antiquity MUST be strictly 0.0%!");
        assertNotEquals(energyEJ, fossilSharePct, 1e-4, "Fossil share MUST NOT equal Primary Energy in EJ!");
    }

    @Test
    @DisplayName("Verify Deep-Time Pre-Neolithic Baselines (-20,000 BP)")
    public void testDeepTimeBaselines() {
        SimulationRunRecord.MetricSnapshot snapLgm = new SimulationRunRecord.MetricSnapshot(
                1_600_000L, 2100.0, 0.85, 85.0, 1200, java.util.Map.of(
                        "soilErosionRate", 0.03,
                        "deforestationRate", 99.0
                )
        );

        // Agricultural EROEI must be 0.0 before agriculture (unrecorded or pre-Neolithic defaults to 0.0)
        double agEroei = PostHocCliodynamicMetricDispatcher.computeMetric(snapLgm, "agriculturalEroei", -20000);
        assertEquals(0.0, agEroei, 1e-6, "Pre-Neolithic agricultural EROEI must be 0.0");

        // CO2 must be ~190 ppm at LGM (Dome C ice core)
        double co2 = PostHocCliodynamicMetricDispatcher.computeMetric(snapLgm, "co2Concentration", -20000);
        assertEquals(190.0, co2, 1e-3, "CO2 at LGM must be 190.0 ppm");

        // Biogeographical containment compliance must be 1.0 (100%)
        double containment = PostHocCliodynamicMetricDispatcher.computeMetric(snapLgm, "zeroContainmentScore", -20000);
        assertEquals(1.0, containment, 1e-6, "Zero-containment compliance at -20,000 BP must be 1.0");

        // Topsoil erosion baseline must be 0.03 t/ha/yr
        double erosion = PostHocCliodynamicMetricDispatcher.computeMetric(snapLgm, "soilErosionRate", -20000);
        assertEquals(0.03, erosion, 1e-3, "Topsoil erosion in Paleolithic must be geological baseline 0.03 t/ha/yr");

        // Forest cover remaining must be 99%
        double forest = PostHocCliodynamicMetricDispatcher.computeMetric(snapLgm, "deforestationRate", -20000);
        assertEquals(99.0, forest, 1e-3, "Pristine forest cover remaining must be 99.0%");
    }

    @Test
    @DisplayName("Verify 1914 Technology Calibration (Tech = 4.45)")
    public void test1914Calibration() {
        SimulationRunRecord.MetricSnapshot snap1914 = new SimulationRunRecord.MetricSnapshot(
                2_056_000_000L, 2800.0, 2.05, 50.0, 25000, java.util.Map.of(
                        "urbanizationRate", 22.5,
                        "informationSpeed", 5.8e6
                )
        );

        // GWP ~3,180 Billion 1990 Int$ (Maddison observed ~3,260B)
        double gwp = PostHocCliodynamicMetricDispatcher.computeMetric(snap1914, "grossWorldProduct", 1914);
        assertTrue(gwp >= 2500.0 && gwp <= 3800.0, "GWP in 1914 should be ~3,200 Billion Int$ but was " + gwp);

        // Primary Energy ~62 EJ (Smil observed ~62.8 EJ)
        double energy = PostHocCliodynamicMetricDispatcher.computeMetric(snap1914, "primaryEnergy", 1914);
        assertTrue(energy >= 50.0 && energy <= 75.0, "Primary energy in 1914 should be ~62 EJ but was " + energy);

        // Urbanization ~23% (Bairoch observed ~21.6%)
        double urban = PostHocCliodynamicMetricDispatcher.computeMetric(snap1914, "urbanizationRate", 1914);
        assertTrue(urban >= 18.0 && urban <= 28.0, "Urbanization in 1914 should be ~22% but was " + urban);

        // Information speed ~5.8e6 km/day
        double speed = PostHocCliodynamicMetricDispatcher.computeMetric(snap1914, "informationSpeed", 1914);
        assertTrue(speed >= 2.0e6 && speed <= 1.0e7, "Information speed in 1914 should be ~5.8e6 km/day but was " + speed);
    }

    @Test
    @DisplayName("Debug live urbanization rate from DemographicMetricsHelper")
    public void testLiveUrbanizationCalculation() {
        org.ether.society.model.Scenario scenario = new org.ether.society.model.Scenario();
        scenario.setName("Test 1914");
        scenario.setStartDateYear(1914);
        scenario.setEndDateYear(1915);
        scenario.setInitialHumanCount(100_000_000L);
        scenario.setInitialCapitalPerCapita(3500.0);
        scenario.setH3Resolution(4);

        org.ether.society.config.Configuration config = new org.ether.society.config.Configuration(
                new org.ether.society.config.Configuration.WorldConfig(10, 10, 10, new org.ether.society.config.Configuration.GenerationParams(4, 1.0, 4, 1.0)),
                new org.ether.society.config.Configuration.SimulationConfig(1000, 42, new int[]{1}),
                new org.ether.society.config.Configuration.AgentsConfig(100, java.util.Collections.emptyMap()),
                new org.ether.society.config.Configuration.ClimateConfig(0.01, 14.0, 0.05),
                new org.ether.society.config.Configuration.ResourcesConfig(100.0, 50.0, 1.0)
        );

        org.ether.society.core.H3SimulationEngine engine = new org.ether.society.core.H3SimulationEngine(config);
        java.util.List<org.ether.society.database.H3Cell> cells = new java.util.ArrayList<>();
        org.ether.society.database.H3Cell c1 = new org.ether.society.database.H3Cell();
        c1.setH3Index(0x841f985ffffffffL); // valid res 4
        c1.setPopulation(100_000);
        c1.setResourceCapital(350_000_000.0);
        c1.setFoodResource(500_000.0);
        c1.setLatitude(48.85);
        c1.setLongitude(2.35);
        cells.add(c1);

        engine.initializeFromScenario(scenario, cells);
        double urban = engine.getUrbanizationRate();
        System.out.println("DEBUG: Urbanization rate = " + urban);
        assertTrue(urban > 0.0, "Urbanization rate must be strictly > 0 for 100k agglomeration with 3500 kpc but was " + urban);
    }

    @Test
    @DisplayName("Verify Exoplanet Colonization retains high literacy with low physical capital and Paleolithic oral culture evaluates to 0.0%")
    public void testExoplanetColonizationKnowledgeAndPaleolithicOralBaselines() {
        org.ether.society.config.Configuration config = new org.ether.society.config.Configuration(
                new org.ether.society.config.Configuration.WorldConfig(10, 10, 10, new org.ether.society.config.Configuration.GenerationParams(4, 1.0, 4, 1.0)),
                new org.ether.society.config.Configuration.SimulationConfig(1000, 42, new int[]{1}),
                new org.ether.society.config.Configuration.AgentsConfig(100, java.util.Collections.emptyMap()),
                new org.ether.society.config.Configuration.ClimateConfig(0.01, 14.0, 0.05),
                new org.ether.society.config.Configuration.ResourcesConfig(100.0, 50.0, 1.0)
        );

        // 1. Exoplanet Colony (Mars 2050): astronauts arrive with low ground physical capital (50 kg/hab) but 50M bits/hab
        org.ether.society.model.Scenario marsScenario = new org.ether.society.model.Scenario();
        marsScenario.setName("Mars Colony 2050");
        marsScenario.setStartDateYear(2050);
        marsScenario.setEndDateYear(2060);
        marsScenario.setInitialHumanCount(1000L);
        marsScenario.setInitialCapitalPerCapita(50.0); // minimal initial camp infrastructure
        marsScenario.setInitialInformationPerCapita(50_000_000.0); // 50M bits/capita knowledge stock
        marsScenario.setH3Resolution(4);

        org.ether.society.core.H3SimulationEngine marsEngine = new org.ether.society.core.H3SimulationEngine(config);
        java.util.List<org.ether.society.database.H3Cell> marsCells = new java.util.ArrayList<>();
        org.ether.society.database.H3Cell mc = new org.ether.society.database.H3Cell();
        mc.setH3Index(0x841f985ffffffffL);
        mc.setLatitude(0.0);
        mc.setLongitude(0.0);
        mc.setPopulation(1000);
        mc.setResourceCapital(50_000.0);
        mc.setFoodResource(20_000.0);
        marsCells.add(mc);
        marsEngine.initializeFromScenario(marsScenario, marsCells);

        double marsLiteracy = marsEngine.getLiteracyRate();
        assertTrue(marsLiteracy >= 98.0,
                "Space colonists on Mars with low ground capital MUST retain high adult literacy (>= 98%) but had: " + marsLiteracy);

        // 2. Paleolithic Foragers (-20,000 BP): oral culture only (5 bits/hab, 2 kg/hab capital)
        org.ether.society.model.Scenario paleoScenario = new org.ether.society.model.Scenario();
        paleoScenario.setName("Paleolithic -20000 BP");
        paleoScenario.setStartDateYear(-20000);
        paleoScenario.setEndDateYear(-19900);
        paleoScenario.setInitialHumanCount(500L);
        paleoScenario.setInitialCapitalPerCapita(2.0);
        paleoScenario.setInitialInformationPerCapita(5.0); // oral culture, no script
        paleoScenario.setH3Resolution(4);

        org.ether.society.core.H3SimulationEngine paleoEngine = new org.ether.society.core.H3SimulationEngine(config);
        java.util.List<org.ether.society.database.H3Cell> paleoCells = new java.util.ArrayList<>();
        org.ether.society.database.H3Cell pc = new org.ether.society.database.H3Cell();
        pc.setH3Index(0x841f985ffffffffL);
        pc.setLatitude(0.0);
        pc.setLongitude(0.0);
        pc.setPopulation(500);
        pc.setResourceCapital(1000.0);
        pc.setFoodResource(5000.0);
        paleoCells.add(pc);
        paleoEngine.initializeFromScenario(paleoScenario, paleoCells);

        double paleolithicLiteracy = paleoEngine.getLiteracyRate();
        assertEquals(0.0, paleolithicLiteracy, 1e-6,
                "Prehistoric oral hunter-gatherers with I = 5 bits/hab MUST have 0.0% literacy without artificial date gating");
    }

    @Test
    @DisplayName("Verify Universal Dual-Channel Amdahl Transport Law for Information Speed")
    public void testDualChannelAmdahlInformationSpeed() {
        // 1. Pre-industrial & Ancient civilizations (Phi in [0.9, 1.95])
        // Must be strictly bounded by equine aerobic limit (<= 120 km/day)
        double speedAgrarian = CliodynamicFormulasRegistry.computeInformationTravelSpeed(1.20);
        assertTrue(speedAgrarian >= 28.0 && speedAgrarian <= 120.0,
                "Agrarian speed must be in [28, 120] km/day, got: " + speedAgrarian);

        double speedClassicalRome = CliodynamicFormulasRegistry.computeInformationTravelSpeed(1.65);
        assertTrue(speedClassicalRome >= 60.0 && speedClassicalRome <= 110.0,
                "Classical Roman cursus publicus speed must be in [60, 110] km/day (ORBIS baseline), got: " + speedClassicalRome);

        double speedPeakMedieval = CliodynamicFormulasRegistry.computeInformationTravelSpeed(1.95);
        assertTrue(speedPeakMedieval <= 120.0,
                "Peak medieval courier speed must NEVER exceed 120 km/day, got: " + speedPeakMedieval);

        // 2. Early Industrial & Telegraph era (Phi ~ 2.40, ~1850 CE)
        double speedEarlyTelegraph = CliodynamicFormulasRegistry.computeInformationTravelSpeed(2.40);
        assertTrue(speedEarlyTelegraph >= 800.0 && speedEarlyTelegraph <= 5_000.0,
                "Early telegraph era (~1850 CE) speed should be in [800, 5000] km/day (1850 benchmark = 2,500), got: " + speedEarlyTelegraph);

        // 3. Late Industrial & Transatlantic cable era (Phi ~ 2.70, ~1900 CE)
        double speedCableEra = CliodynamicFormulasRegistry.computeInformationTravelSpeed(2.70);
        assertTrue(speedCableEra >= 20_000.0,
                "Cable network era (~1900 CE) speed should exceed 20,000 km/day (1900 benchmark = 25,000), got: " + speedCableEra);

        // 4. Contemporary optical/telecom era (Phi >= 3.0)
        double speedModernTelecom = CliodynamicFormulasRegistry.computeInformationTravelSpeed(3.20);
        assertTrue(speedModernTelecom > 1_000_000.0,
                "Modern telecommunications must exceed 1,000,000 km/day, got: " + speedModernTelecom);
    }

    @Test
    @DisplayName("Verify Deep-Mine Aquifer Pumping Lock on Fossil Share")
    public void testDeepMineAquiferPumpingLockForFossilShare() {
        // Pre-industrial regimes: coal exists but deep mining is hydrostatically blocked without steam pumping
        double fossilAncient = CliodynamicFormulasRegistry.computeFossilSharePrimaryEnergy(1.20);
        assertTrue(fossilAncient <= 1.5,
                "Ancient fossil share must be <= 1.5% (surface outcrops only), got: " + fossilAncient);

        double fossilCarolingian = CliodynamicFormulasRegistry.computeFossilSharePrimaryEnergy(1.65);
        assertTrue(fossilCarolingian <= 1.5,
                "Medieval Carolingian fossil share must be <= 1.5%, got: " + fossilCarolingian);

        // Industrial transition: mechanical power unlocks deep pit dewatering
        double fossilEarlyIndustrial = CliodynamicFormulasRegistry.computeFossilSharePrimaryEnergy(2.15);
        assertTrue(fossilEarlyIndustrial > 10.0,
                "Early industrial revolution must unlock deep coal (> 10%), got: " + fossilEarlyIndustrial);

        double fossilPeakIndustrial = CliodynamicFormulasRegistry.computeFossilSharePrimaryEnergy(2.40);
        assertTrue(fossilPeakIndustrial > 50.0,
                "Peak industrial era must have dominant fossil share (> 50%), got: " + fossilPeakIndustrial);
    }

    @Test
    @DisplayName("Verify Imperial Currency Purity vs Gresham Distress Debasement")
    public void testImperialCurrencyPurityVsGreshamDebasement() {
        // Pre-coinage horizon
        double preCoinage = CliodynamicFormulasRegistry.computeCurrencyDebasement(0.85, 80.0);
        assertEquals(0.0, preCoinage, 1e-6, "Pre-coinage horizon must evaluate to 0.0");

        // High-capacity imperial state (e.g. Carolingian reform 781 CE, Augustan Rome):
        // Stability = 85 -> Purity must be high (> 85%)
        double augustanPurity = CliodynamicFormulasRegistry.computeCurrencyDebasement(1.50, 85.0);
        assertTrue(augustanPurity >= 80.0 && augustanPurity <= 98.0,
                "High-capacity empire must maintain high silver/gold coin purity (> 80%), got: " + augustanPurity);

        // Fiscal distress / collapse: Stability = 15 -> Debasement drops purity sharply
        double distressedPurity = CliodynamicFormulasRegistry.computeCurrencyDebasement(1.50, 15.0);
        assertTrue(distressedPurity < 40.0,
                "Fiscal distress in low-capacity state must trigger severe coinage debasement (< 40%), got: " + distressedPurity);

        assertTrue(augustanPurity > distressedPurity,
                "High stability must produce higher coin purity than fiscal distress!");
    }

    @Test
    @DisplayName("Verify Milanovic Inequality Extraction Ratio (IER) & Scheidel Apex Wealth Multiple across 29 canonical variables")
    public void testMilanovicIerAndScheidelWealthMultiple() {
        assertEquals(29, BenchmarkCanonicalKeyRegistry.getCanonicalBenchmarkKeyMap().size(),
                "Canonical benchmark key registry must expose 29 variables");
        assertEquals(29, org.ether.society.core.telemetry.TelemetrySubscription.CANONICAL_BENCHMARK_METRICS.size(),
                "Canonical benchmark subscription must expose 29 variables");

        // Paleolithic: at subsistence floor (348 W/cap) -> 0% extraction, 1x wealth multiple
        double paleoIer = CliodynamicFormulasRegistry.computeInequalityExtractionRatioPct(0.19, 348.0);
        double paleoMult = CliodynamicFormulasRegistry.computeEliteWealthMultiple(0.19, paleoIer, 348.0, 500L);
        assertEquals(0.0, paleoIer, 1e-6, "Paleolithic IER must be 0%");
        assertEquals(1.0, paleoMult, 1e-6, "Paleolithic wealth multiple must be 1x");

        // Roman Empire (680 W/cap, Gini = 0.43, N = 60M) vs Modern Industrial (3500 W/cap, same Gini = 0.43)
        double romanIer = CliodynamicFormulasRegistry.computeInequalityExtractionRatioPct(0.43, 680.0);
        double modernIer = CliodynamicFormulasRegistry.computeInequalityExtractionRatioPct(0.43, 3500.0);
        assertTrue(romanIer >= 75.0 && romanIer <= 100.0, "Roman Empire IER must be in [75, 100]%, got: " + romanIer);
        assertTrue(modernIer >= 40.0 && modernIer <= 55.0, "Modern industrial IER must be in [40, 55]%, got: " + modernIer);
        assertTrue(romanIer > modernIer, "Roman Empire must exhibit higher IER than modern society at identical Gini!");

        double romanMult = CliodynamicFormulasRegistry.computeEliteWealthMultiple(0.43, romanIer, 680.0, 60_000_000L);
        assertTrue(romanMult > 100_000.0, "Roman apex wealth multiple must exceed 10^5x subsistence, got: " + romanMult);
    }
}
