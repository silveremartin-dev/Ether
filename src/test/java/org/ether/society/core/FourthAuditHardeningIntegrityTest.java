package org.ether.society.core;

import org.ether.society.analytics.BenchmarkInterpolator;
import org.ether.society.analytics.SpatialFalsificationMetrics;
import org.ether.society.core.dod.NetworkFlowKernel;
import org.ether.society.core.dod.PolityEvolutionEngine;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.data.TemporalRasterInterpolator;
import org.ether.society.data.sync.GitHubContentSyncService;
import org.ether.society.database.Polity;
import org.ether.society.engines.compiler.DynamicEngineCompiler;
import org.ether.society.engines.tier1.MetallurgyEnthalpyEngine;
import org.ether.society.engines.tier1.PressurizedHabitatEngine;
import org.ether.society.engines.tier2.theories.BagehotFractionalReserveEngine;
import org.ether.society.engines.tier2.theories.IsruAutarkyAndSpaceColonizationEngine;
import org.ether.society.engines.tier2.theories.JevonsParadoxEngine;
import org.ether.society.engines.tier2.theories.KummelAyresExergyEngine;
import org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine;
import org.ether.society.engines.tier2.theories.WarDiplomacyDeterrenceHelper;
import org.ether.society.events.ActiveEvent;
import org.ether.society.events.EventSystem;
import org.ether.society.model.Scenario;
import org.ether.society.network.codec.WorldBufferWireCodec;
import org.ether.society.persistence.SimulationPersistenceService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guardrail suite locking down critical bugs remediated in Audit Pass 4 (Lots 13-16):
 * unmined ore trade saturation, EventSystem 100-event ring wrap, Metallurgy/ISRU/Jevons/Bagehot
 * conservation & large-dt stability, cultural affinity 100x inversion, PCHIP n<=3, and path containment.
 */
class FourthAuditHardeningIntegrityTest {

    @Test
    void testLot13NetworkFlowDoesNotDiffuseUnminedOreAndEventRingWrapsCleanly() {
        // 1. Unmined geological ore/coal/oil on uninhabited cells must produce ZERO commercial flux
        WorldBuffer wb = new WorldBuffer(2);
        wb.getElevation()[0] = 100.0f;
        wb.getElevation()[1] = 100.0f;
        wb.getNeighborIndexes()[0] = 1;
        wb.getNeighborIndexes()[6] = 0;
        wb.getMetalResource()[0] = 1.0e8f;
        wb.getMetalResource()[1] = 0.0f;
        wb.getResourceCoal()[0] = 1.0e8f;
        wb.getHumanPopulation()[0] = 0.0f;
        wb.getHumanPopulation()[1] = 0.0f;
        NetworkFlowKernel nfk = new NetworkFlowKernel();
        nfk.tick(wb, SimulationTimeStep.ofDays(30.4375));
        assertEquals(0.0f, wb.getCommercialFluxVolume()[0], 1e-6f,
                "Unmined crustal ore on empty cells must not generate commercial trade flux");
        assertEquals(1.0e8f, wb.getMetalResource()[0], 1.0f,
                "Unmined crustal ore must not smear across empty cells");

        // 2. EventSystem monotonic counter continues returning new events after > 100 recorded
        EventSystem es = new EventSystem();
        for (int i = 0; i < 105; i++) {
            es.recordSpatialEvent(new ActiveEvent("E_" + i, "Event " + i, "VOLCANO", 0.0, 0.0, 1500, 1, 1, 30.0, 7.5));
        }
        int mark = es.getRecentSpatialEventCount();
        es.recordSpatialEvent(new ActiveEvent("E_NEW", "Major Plagues", "PANDEMIC", 45.0, 2.0, 1501, 1, 1, 30.0, 8.5));
        List<ActiveEvent> recent = es.getRecentSpatialEventsSince(mark);
        assertEquals(1, recent.size(), "getRecentSpatialEventsSince must still return newly fired events after 100-item ring cap");
        assertEquals("E_NEW", recent.get(0).getId());
    }

    @Test
    void testLot14EngineConservationAndLargeDtStability() {
        // 1. JevonsParadoxEngine at dtYears=25.0 must never exceed available coal stock
        WorldBuffer wb = new WorldBuffer(1);
        wb.getHumanPopulation()[0] = 5000.0f;
        wb.getResourceCapital()[0] = 5.0e6f;
        wb.getResourceCoal()[0] = 100.0f;
        DerivativeAccumulator acc = new DerivativeAccumulator();
        new JevonsParadoxEngine().accumulateCellularDerivatives(wb, 0, 25.0, 300.0, acc);
        assertTrue(-acc.dResourceCoal <= 100.0f + 1e-4f,
                "Jevons coal debit at dtYears=25 must never exceed available coal stock");

        // 2. ISRU must debit clay/regolith when extracting metal on hostile worlds
        WorldBuffer mars = new WorldBuffer(1);
        mars.setHostileEnvironment(true);
        mars.getHumanPopulation()[0] = 1000.0f;
        mars.getResourceCapital()[0] = 500_000.0f;
        mars.getEnergySolar()[0] = 10_000.0f;
        mars.getClayResource()[0] = 500.0f;
        DerivativeAccumulator isruAcc = new DerivativeAccumulator();
        new IsruAutarkyAndSpaceColonizationEngine().accumulateCellularDerivatives(mars, 0, 1.0, 12.0, isruAcc);
        assertTrue(isruAcc.dMetalResource > 0.0f, "ISRU should extract metal");
        assertTrue(mars.getClayResource()[0] < 500.0f, "ISRU must debit regolith/clay feedstock");

        // 3. MetallurgyEnthalpyEngine must scale fuel debit proportionally (not wipe 40% of forest for tiny ore)
        WorldBuffer met = new WorldBuffer(1);
        met.getHumanPopulation()[0] = 1000.0f;
        met.getResourceCapital()[0] = 200_000.0f;
        met.getMetalResource()[0] = 10.0f; // small ore stock -> max 0.5 t refined
        met.getWoodResource()[0] = 100_000.0f;
        met.getBiomassNatural()[0] = 100_000.0f;
        DerivativeAccumulator metAcc = new DerivativeAccumulator();
        new MetallurgyEnthalpyEngine().accumulateCellularDerivatives(met, 0, 1.0, 12.0, metAcc);
        assertTrue(-metAcc.dWoodResource < 1000.0f,
                "Metallurgy must not destroy 40% of 100,000 t wood to smelt <= 0.5 t of ore");

        // 4. BagehotFractionalReserveEngine at dtYears=25 must not wipe > 100% of capital
        WorldBuffer bag = new WorldBuffer(1);
        bag.getHumanPopulation()[0] = 10_000.0f;
        bag.getResourceCapital()[0] = 10_000_000.0f;
        bag.getCommercialFluxVolume()[0] = 5000.0f;
        bag.getFoodResource()[0] = 100.0f;
        DerivativeAccumulator bagAcc = new DerivativeAccumulator();
        new BagehotFractionalReserveEngine().accumulateCellularDerivatives(bag, 0, 25.0, 300.0, bagAcc);
        assertTrue(-bagAcc.dResourceCapital < 10_000_000.0f,
                "Bagehot liquidity crisis at dtYears=25 must stay L-stable (< 100% capital loss)");
    }

    @Test
    void testLot15And16AffinityClonePchipAndSecurity() {
        // 1. Cultural affinity at 0.5% hostility must NOT flip to 50% alliance on read
        Scenario s = new Scenario();
        s.setName("Affinity Test");
        s.setUseRealEarthData(true);
        s.adjustPairwiseAffinity("Rome", "Carthage", -49.5); // 50.0 -> 0.5
        assertEquals(0.5, s.getPairwiseAffinity("Rome", "Carthage"), 1e-6,
                "Hostility 0.5% must not be multiplied by 100 into 50% alliance");

        // 2. SpatialFalsificationMetrics.cloneScenario must preserve useRealEarthData
        Scenario cloned = SpatialFalsificationMetrics.cloneScenario(s);
        assertTrue(cloned.isUseRealEarthData(), "cloneScenario must preserve useRealEarthData");

        // 3. BenchmarkInterpolator.pchipInterpolate must work for n = 2 and n = 3 without crashing
        Map<Integer, Double> pts2 = Map.of(1000, 10.0, 2000, 20.0);
        assertEquals(15.0, BenchmarkInterpolator.pchipInterpolate(pts2, List.of(1000, 2000), 1500.0), 1e-6);
        Map<Integer, Double> pts3 = Map.of(1000, 10.0, 1500, 15.0, 2000, 20.0);
        assertEquals(17.5, BenchmarkInterpolator.pchipInterpolate(pts3, List.of(1000, 1500, 2000), 1750.0), 1e-6);

        // 4. TemporalRasterInterpolator strips titan_ prefix
        assertEquals("elevation", TemporalRasterInterpolator.canonicalLayerTag("titan_elevation.png"));

        // 5. SimulationPersistenceService rejects absolute path outside saves dir
        SimulationPersistenceService svc = new SimulationPersistenceService();
        RuntimeException loadEx = assertThrows(RuntimeException.class,
                () -> svc.loadSimulation(java.nio.file.Paths.get(System.getProperty("java.io.tmpdir")).toAbsolutePath().toString(), null));
        assertTrue(loadEx instanceof SecurityException || loadEx.getCause() instanceof SecurityException,
                "Path traversal must throw SecurityException (directly or as cause)");
    }

    @Test
    void testPass5HardeningInvariants() {
        // 1. WorldBufferWireCodec.decodeChunkInto(..., false) preserves master global scalars
        WorldBuffer worker = new WorldBuffer(2);
        worker.getHumanPopulation()[0] = 4200.0f;
        worker.setCurrentYear(1500.0);
        worker.setGlobalCo2Ppm(280.0);
        worker.setDynamicSeaLevelM(-1.0);
        byte[] encoded = WorldBufferWireCodec.encodeChunk(worker, 0, 1, 7L);

        WorldBuffer master = new WorldBuffer(2);
        master.setCurrentYear(1850.0);
        master.setGlobalCo2Ppm(310.0);
        master.setDynamicSeaLevelM(0.25);
        WorldBufferWireCodec.decodeChunkInto(encoded, master, false);
        assertEquals(4200.0f, master.getHumanPopulation()[0], 1e-3f, "Worker cell slice must be merged");
        assertEquals(1850.0, master.getCurrentYear(), 1e-9, "Master currentYear must not be clobbered");
        assertEquals(310.0, master.getGlobalCo2Ppm(), 1e-9, "Master globalCo2Ppm must not be clobbered");
        assertEquals(0.25, master.getDynamicSeaLevelM(), 1e-9, "Master dynamicSeaLevelM must not be clobbered");

        // 2. WorldBuffer.adjustCapitalMass on uninitialized bi-class arrays must not wipe resourceCapital
        WorldBuffer uninit = new WorldBuffer(1);
        uninit.getResourceCapital()[0] = 1000.0f;
        uninit.adjustCapitalMass(0, -100.0);
        assertEquals(900.0f, uninit.getResourceCapital()[0], 1e-3f,
                "Negative delta on uninitialized bi-class buffer must preserve remaining capital");
        assertEquals(900.0f, uninit.getCapitalStructural()[0] + uninit.getCapitalConverter()[0], 1e-3f);

        // 3. AbstractSimulationEngine.applyAccumulatorToCell keeps institutionalComplexity in [0, 6] and syncs bi-class capital
        WorldBuffer accBuf = new WorldBuffer(1);
        accBuf.getInstitutionalComplexity()[0] = 3.5f;
        accBuf.getCapitalStructural()[0] = 800.0f;
        accBuf.getCapitalConverter()[0] = 200.0f;
        accBuf.syncTotalCapitalSlot(0);
        DerivativeAccumulator acc = new DerivativeAccumulator();
        acc.dInstitutionalComplexity = 0.5f;
        acc.dResourceCapital = 500.0f;
        AbstractSimulationEngine.applyAccumulatorToCell(accBuf, 0, acc);
        assertEquals(4.0f, accBuf.getInstitutionalComplexity()[0], 1e-5f,
                "institutionalComplexity must not be truncated to 1.0");
        assertEquals(1500.0f, accBuf.getResourceCapital()[0], 1e-3f);
        assertEquals(1500.0f, accBuf.getCapitalStructural()[0] + accBuf.getCapitalConverter()[0], 1e-3f,
                "Bi-class capital must remain synchronized after applyAccumulatorToCell");

        // 4. PressurizedHabitatEngine at dtYears=25.0 uses L-stable exponential mortality (no instant 0% overshoot)
        WorldBuffer hostile = new WorldBuffer(1);
        hostile.setHostileEnvironment(true);
        hostile.getHumanPopulation()[0] = 1000.0f;
        hostile.getResourceCapital()[0] = 0.0f;
        hostile.getMetalResource()[0] = 0.0f;
        new PressurizedHabitatEngine().tick(hostile, 25.0, 300.0);
        assertTrue(hostile.getHumanPopulation()[0] > 0.0f && hostile.getHumanPopulation()[0] < 1000.0f,
                "PressurizedHabitatEngine must use L-stable exponential decay on large adaptive steps");

        // 5. EventSystem.reset() clears totalSpatialEventsRecorded
        EventSystem es = new EventSystem();
        es.recordSpatialEvent(new ActiveEvent("E1", "Quake", "EARTHQUAKE", 0.0, 0.0, 1500, 1, 1, 10.0, 6.0));
        assertEquals(1, es.getRecentSpatialEventCount());
        es.reset();
        assertEquals(0, es.getRecentSpatialEventCount(), "EventSystem.reset() must reset totalSpatialEventsRecorded");
    }

    @Test
    void testPass6HardeningInvariants() {
        // 1. DynamicEngineCompiler blocks comment-split bypasses and wildcard java.io imports
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity(
                "public class Evil { void f() { Runtime/**/.getRuntime(); } }"),
                "Comment-split Runtime.getRuntime() must be blocked");
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity(
                "import java.io.*; public class Evil { void f() throws Exception { new FileOutputStream(\"x\"); } }"),
                "Wildcard java.io.* / FileOutputStream must be blocked");

        // 2. WorldBuffer additive paleo + thermosteric sea level (no dual-writer overwrite)
        WorldBuffer seaBuf = new WorldBuffer(1);
        seaBuf.setPaleoSeaLevelM(-120.0);
        seaBuf.setThermostericSeaLevelDeltaM(1.5);
        assertEquals(-118.5, seaBuf.getDynamicSeaLevelM(), 1e-9,
                "Paleo eustatic and thermosteric sea level must combine additively");

        // 3. KummelAyresExergyEngine at dtYears=25 must stay L-stable (< 100% capital depreciation)
        WorldBuffer kaBuf = new WorldBuffer(1);
        kaBuf.getHumanPopulation()[0] = 100.0f;
        kaBuf.getResourceCapital()[0] = 1_000_000.0f;
        DerivativeAccumulator kaAcc = new DerivativeAccumulator();
        new KummelAyresExergyEngine().accumulateCellularDerivatives(kaBuf, 0, 25.0, 300.0, kaAcc);
        assertTrue(1_000_000.0f + kaAcc.dResourceCapital > 300_000.0f,
                "KummelAyresExergyEngine at dt=25yr must use L-stable exponential depreciation");

        // 4. BenchmarkInterpolator clamps out-of-range queries on PCHIP & Catmull-Rom
        Map<Integer, Double> pts = Map.of(1000, 10.0, 1500, 20.0, 2000, 40.0);
        List<Integer> xs = List.of(1000, 1500, 2000);
        assertEquals(10.0, BenchmarkInterpolator.pchipInterpolate(pts, xs, 500.0), 1e-6);
        assertEquals(40.0, BenchmarkInterpolator.pchipInterpolate(pts, xs, 2500.0), 1e-6);
        assertEquals(10.0, BenchmarkInterpolator.catmullRomInterpolate(pts, xs, 500.0), 1e-6);
        assertEquals(40.0, BenchmarkInterpolator.catmullRomInterpolate(pts, xs, 2500.0), 1e-6);
        assertEquals(0.0, BenchmarkInterpolator.catmullRomInterpolate(pts, List.of(), 1500.0), 1e-6);

        // 5. PolityEvolutionEngine syncs territoryBufferIndices from WorldBuffer.polityId[] and preserves secessions
        WorldBuffer polBuf = new WorldBuffer(2);
        polBuf.getElevation()[0] = 100.0f;
        polBuf.getElevation()[1] = 100.0f;
        polBuf.getHumanPopulation()[0] = 500.0f;
        polBuf.getHumanPopulation()[1] = 500.0f;
        polBuf.getPolityId()[0] = 0;
        polBuf.getPolityId()[1] = -1; // seceded slot
        Polity p0 = new Polity("TestPolity", 0xFF0000FF, null);
        p0.setTerritoryBufferIndicesFromWorld(new int[]{0, 1}, 0);
        PolityEvolutionEngine.tick(new java.util.ArrayList<>(List.of(p0)), polBuf, null, 42L, 1.0, null, null);
        assertEquals(-1, polBuf.getPolityId()[1], "Seceded cell must not be re-annexed by stale Polity.territoryBufferIndices");
        assertArrayEquals(new int[]{0}, p0.getTerritoryBufferIndices(),
                "Polity.territoryBufferIndices must be synchronized authoritatively from WorldBuffer.polityId[]");

        // 6. NetworkFlowKernel.resetState() clears persistent maritime reach arrays
        NetworkFlowKernel nfk = new NetworkFlowKernel();
        WorldBuffer navBuf = new WorldBuffer(2);
        nfk.tick(navBuf, SimulationTimeStep.ofDays(30.4375));
        nfk.getOceanOriginPort()[0] = 1;
        nfk.getOceanNavStrength()[0] = 0.9f;
        nfk.resetState();
        assertEquals(-1, nfk.getOceanOriginPort()[0], "resetState must clear oceanOriginPort");
        assertEquals(0.0f, nfk.getOceanNavStrength()[0], 1e-6f, "resetState must zero oceanNavReach");
    }

    @Test
    void testPass7HardeningInvariants() {
        // 1. DynamicEngineCompiler lexical scanner blocks string-literal comment smuggling ("/*" ... "*/" and "//")
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity(
                "public class Evil { void f() { String a = \"/*\"; Runtime.getRuntime(); String b = \"*/\"; } }"),
                "String-literal /* ... */ smuggling must be blocked");
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity(
                "public class Evil { void f() { String a = \"//\"; System.exit(0); } }"),
                "String-literal // smuggling must be blocked");
        assertNull(DynamicEngineCompiler.validateSourceCodeSecurity(
                "public class Safe { /* benign comment */ double x = 1.0 + 2.0; }"),
                "Benign source with genuine comments must pass validation");

        // 2. Polity.syncBufferIndices preserves DoD capital & slots for endogenous Law 6 polities
        Polity endo = new Polity("EndoPolity", 0xFF00FF00, null);
        endo.setTerritoryBufferIndicesFromWorld(new int[]{2, 5, 8}, 5);
        endo.syncBufferIndices(Map.of(100L, 2, 200L, 5, 300L, 8));
        assertArrayEquals(new int[]{2, 5, 8}, endo.getTerritoryBufferIndices(),
                "syncBufferIndices must preserve DoD slots when H3Cell territory set is empty");
        assertEquals(5, endo.getCapitalBufferIndex(),
                "syncBufferIndices must preserve DoD capitalBufferIndex on endogenous polities");

        // 3. Pass-8 DynamicEngineCompiler blocks reflection, static import, and Thread subclass bypasses
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity(
                "public class Evil { void f() throws Exception { var c = Class.class.getMethod(\"forName\", String.class).invoke(null, \"x\"); } }"),
                "Reflective getMethod/invoke bypass must be blocked");
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity(
                "import static java.lang.System.*; public class Evil { void f() { exit(0); } }"),
                "import static java.lang.System bypass must be blocked");
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity(
                "public class Evil extends Thread { public void run() {} }"),
                "extends Thread bypass must be blocked");

        // 4. Pass-8 GitHubContentSyncService rejects path traversal segments
        assertFalse(GitHubContentSyncService.isAuthorizedSyncPath("data/presets/../../evil.txt"),
                "Path traversal in data/presets must be rejected");
        assertFalse(GitHubContentSyncService.isAuthorizedSyncPath("saves/run-1/..\\..\\evil.txt"),
                "Backslash path traversal in saves must be rejected");
        assertTrue(GitHubContentSyncService.isAuthorizedSyncPath("data/presets/earth_1492.json"),
                "Canonical relative preset path must remain authorized");

        // 5. Pass-8 WarDiplomacyDeterrenceHelper evaluates nuclear/exosomatic deterrence on pure-DoD endogenous polities
        WorldBuffer detBuf = new WorldBuffer(1);
        detBuf.getHumanPopulation()[0] = 1000.0f;
        detBuf.getEnergyFire()[0] = 500_000.0f; // high exosomatic power per capita -> Pi_P >> 5.2
        detBuf.getResourceUranium()[0] = 50.0f;
        Polity endoNuc = new Polity("EndoNuclear", 0xFFFF0000, null);
        endoNuc.setTerritoryBufferIndicesFromWorld(new int[]{0}, 0);
        double det = WarDiplomacyDeterrenceHelper.computePolityDeterrence(endoNuc, detBuf, null);
        assertTrue(det > 0.5, "Endogenous Law 6 polity with uranium & high Pi_P must yield positive deterrence; got " + det);
    }

    @Test
    @DisplayName("Colab Batch Remediation: Metallurgy flux wiring, SEIR IFR/sanitation/endemicity, and dasymetric desert filtering")
    void testColabBatchCalibrationRemediationInvariants() {
        // 1. MetallurgyEnthalpyEngine must couple smelted ore into acc.dMetalExtractionFlux
        org.ether.society.engines.tier1.MetallurgyEnthalpyEngine met = new org.ether.society.engines.tier1.MetallurgyEnthalpyEngine();
        WorldBuffer mb = new WorldBuffer(1);
        mb.getHumanPopulation()[0] = 50_000.0f;
        mb.getResourceCapital()[0] = 15_000_000.0f; // 300 kg/cap (> 65 kg/cap furnace gate)
        mb.getMetalResource()[0] = 5_000.0f;
        mb.getWoodResource()[0] = 10_000.0f;
        mb.getEnergyFire()[0] = 500_000.0f;
        org.ether.society.core.engine.DerivativeAccumulator acc = new org.ether.society.core.engine.DerivativeAccumulator();
        met.accumulateCellularDerivatives(mb, 0, 1.0 / 12.0, 1.0, acc);
        assertTrue(acc.dMetalResource < 0.0f, "MetallurgyEnthalpyEngine must debit ore stock");
        assertTrue(acc.dMetalExtractionFlux > 0.0f, "MetallurgyEnthalpyEngine must record positive dMetalExtractionFlux");

        // 2. SEIR Cholera population-wide IFR must stay realistic (< 5% annual loss, not 25% extinction)
        SpatialMetapopulationSEIREngine seir = new SpatialMetapopulationSEIREngine();
        WorldBuffer sb = new WorldBuffer(2);
        sb.getHumanPopulation()[0] = 100_000.0f;
        sb.getHumanPopulation()[1] = 100_000.0f;
        sb.getResourceCapital()[0] = 50_000_000.0f;
        sb.getResourceCapital()[1] = 50_000_000.0f;
        seir.seedInfection(0, 500.0f, SpatialMetapopulationSEIREngine.PathogenProfile.CHOLERA);
        for (int m = 0; m < 12; m++) {
            seir.tick(sb, 1.0 / 12.0, 1.0);
        }
        double choleraSurvival = sb.getHumanPopulation()[0] / 100_000.0;
        assertTrue(choleraSurvival > 0.95 && choleraSurvival < 1.0,
                "Cholera population-wide survival over 1 year must be in (0.95, 1.0); got " + choleraSurvival);

        // 3. SEIR Smallpox endemic zoonotic pre-immunity (Diamond 1997): livestock-rich Old World cell vs naive cell
        SpatialMetapopulationSEIREngine sp = new SpatialMetapopulationSEIREngine();
        WorldBuffer spb = new WorldBuffer(2);
        spb.getHumanPopulation()[0] = 100_000.0f;
        spb.getHumanPopulation()[1] = 100_000.0f;
        spb.getBiomassLivestock()[0] = 0.0f;       // Naive New World cell
        spb.getBiomassLivestock()[1] = 50_000.0f;  // Livestock-rich Old World cell (0.5 t/cap)
        spb.getNeighborIndexes()[0] = 1;
        spb.getNeighborIndexes()[6] = 0;
        spb.getEdgeConductance()[0] = 2.0f;
        spb.getEdgeConductance()[6] = 2.0f;
        sp.seedInfection(0, 500.0f, SpatialMetapopulationSEIREngine.PathogenProfile.SMALLPOX);
        for (int m = 0; m < 6; m++) {
            sp.tick(spb, 1.0 / 12.0, 1.0);
        }
        assertTrue(spb.getHumanPopulation()[1] > spb.getHumanPopulation()[0] + 10_000.0f,
                "Livestock-rich Old World cell must have substantially higher survival than naive cell; old="
                        + spb.getHumanPopulation()[1] + ", naive=" + spb.getHumanPopulation()[0]);

        // 4. Dasymetric habitability must reject arid desert cells (< 25 mm/yr) and preserve alluvial river cells
        org.ether.society.database.H3Cell desert = new org.ether.society.database.H3Cell();
        desert.setBiome(org.ether.society.model.Biome.DESERT);
        desert.setRainfall(5.0);
        desert.setWaterResource(0.0);
        desert.setAccessibleAquifer(0.0);
        org.ether.society.database.H3Cell nile = new org.ether.society.database.H3Cell();
        nile.setBiome(org.ether.society.model.Biome.PLAINS);
        nile.setRainfall(20.0);
        nile.setWaterResource(250.0);
        assertEquals(0.0, PreComputePhase.computeCellHabitability(desert), 1e-9,
                "Arid desert cell with < 25 mm/yr total water must have zero dasymetric habitability");
        assertTrue(PreComputePhase.computeCellHabitability(nile) > 0.9,
                "Alluvial Nile cell with 250 water must have high dasymetric habitability");
    }

    @Test
    @DisplayName("Category A Remediation: Unmined ore conservation, metallurgy dt-invariance, and high-res regional 1D reference")
    void testCategoryAMetalConservationDtInvarianceAndRegionalReference() {
        // A1: EntropicMetalDissipationEngine must conserve unmined geological ore when resourceCapital == 0
        org.ether.society.engines.tier1.EntropicMetalDissipationEngine diss =
                new org.ether.society.engines.tier1.EntropicMetalDissipationEngine();
        org.ether.society.engines.tier1.EntropicMetalDissipationEngine.resetState();
        WorldBuffer oreBuf = new WorldBuffer(2);
        oreBuf.getMetalResource()[0] = 50_000.0f;
        oreBuf.getResourceCapital()[0] = 0.0f; // Uninhabited geological ore deposit
        oreBuf.getMetalResource()[1] = 50_000.0f;
        oreBuf.getResourceCapital()[1] = 2_000_000.0f; // 2,000 t capital -> 100 t Krausmann in-use metal
        org.ether.society.core.engine.DerivativeAccumulator unminedAcc = new org.ether.society.core.engine.DerivativeAccumulator();
        org.ether.society.core.engine.DerivativeAccumulator inUseAcc = new org.ether.society.core.engine.DerivativeAccumulator();
        diss.accumulateCellularDerivatives(oreBuf, 0, 1.0, 12.0, unminedAcc);
        diss.accumulateCellularDerivatives(oreBuf, 1, 1.0, 12.0, inUseAcc);
        assertEquals(0.0f, unminedAcc.dMetalResource, 1e-9f,
                "Unmined geological metal ore in uninhabited cells must experience zero entropic dissipation");
        assertTrue(inUseAcc.dMetalResource < 0.0f && Math.abs(inUseAcc.dMetalResource) < 2.0f,
                "In-use metal dissipation must scale with Krausmann 5% capital stock (~1.49 t/yr), got " + inUseAcc.dMetalResource);

        // A2: MetallurgyEnthalpyEngine ore extraction cap must be dt-invariant (5%/yr, so <= 0.05/12 per monthly tick)
        org.ether.society.engines.tier1.MetallurgyEnthalpyEngine met = new org.ether.society.engines.tier1.MetallurgyEnthalpyEngine();
        WorldBuffer metBuf = new WorldBuffer(1);
        metBuf.getHumanPopulation()[0] = 500_000.0f;
        metBuf.getResourceCapital()[0] = 200_000_000.0f;
        metBuf.getMetalResource()[0] = 100.0f; // Small ore deposit so ore-cap binds
        metBuf.getWoodResource()[0] = 1_000_000.0f;
        metBuf.getEnergyFire()[0] = 50_000_000.0f;
        org.ether.society.core.engine.DerivativeAccumulator monthAcc = new org.ether.society.core.engine.DerivativeAccumulator();
        met.accumulateCellularDerivatives(metBuf, 0, 1.0 / 12.0, 1.0, monthAcc);
        double maxMonthlyOreTonnes = 100.0 * (0.05 / 12.0) + 1e-4;
        assertTrue(-monthAcc.dMetalResource <= maxMonthlyOreTonnes,
                "Monthly ore extraction must not exceed 5%/12 of ore stock; got " + (-monthAcc.dMetalResource));

        // A4: RegionalRasterBenchmarkExtractor must use high-res ancient_egypt density raster when available
        double[] egyptBounds = {21.0, 32.0, 24.0, 36.0};
        java.util.Map<Integer, Double> series = org.ether.society.analytics.RegionalRasterBenchmarkExtractor
                .extractRegionalSeries("worldPopulation", egyptBounds, java.util.List.of(-3000));
        if (!series.isEmpty()) {
            assertTrue(series.get(-3000) > 0.85,
                    "Ancient Egypt -3000 regional reference must reflect high-res HYDE 3.4 (> 0.85M), got " + series.get(-3000));
        }

        // A5: RegionalRasterBenchmarkExtractor must clamp asabiyyahSocialCohesion to [0.0, 1.0]
        double[] fertileBounds = {30.0, 38.5, 34.0, 46.5};
        java.util.Map<Integer, Double> asabSeries = org.ether.society.analytics.RegionalRasterBenchmarkExtractor
                .extractRegionalSeries("asabiyyahSocialCohesion", fertileBounds, java.util.List.of(-8000, -6500, -5000));
        for (double v : asabSeries.values()) {
            assertTrue(v >= 0.0 && v <= 1.0,
                    "Regional asabiyyahSocialCohesion reference must stay in [0.0, 1.0]; got " + v);
        }

        // A6: Global atmospheric events (8.2 ka BP climate cooling, VEI-7 volcano) must fire in windowed regional scenarios
        double prevSoot = org.ether.society.engines.tier1.AlbedoClimateEngine.getGlobalSootOpticalDepth();
        try {
            org.ether.society.engines.tier1.AlbedoClimateEngine.setGlobalSootOpticalDepth(0.0);
            org.ether.society.model.Scenario clipped = new org.ether.society.model.Scenario();
            clipped.setName("Clipped Fertile Crescent");
            clipped.setClippingEnabled(true);
            clipped.setMinLat(30.0);
            clipped.setMaxLat(38.5);
            clipped.setMinLng(34.0);
            clipped.setMaxLng(46.5);
            clipped.setHistoricalNaturalEventsEnabled(true);
            org.ether.society.model.ClimateEvent cooling82ka = new org.ether.society.model.ClimateEvent();
            cooling82ka.setName("8.2 ka BP Cooling");
            cooling82ka.setType("disaster_climate");
            cooling82ka.setYear(-6200);
            cooling82ka.setMonth(1);
            cooling82ka.setDay(1);
            cooling82ka.setLatitude(50.0);
            cooling82ka.setLongitude(-50.0);
            cooling82ka.setMagnitude(7.5);
            cooling82ka.setDurationDays(3650);
            cooling82ka.setCategory(org.ether.society.model.EventCategory.NATURAL);
            org.ether.society.model.ClimateEvent remoteQuake = new org.ether.society.model.ClimateEvent();
            remoteQuake.setName("Remote Quake");
            remoteQuake.setType("disaster_earthquake");
            remoteQuake.setYear(-6200);
            remoteQuake.setMonth(1);
            remoteQuake.setDay(1);
            remoteQuake.setLatitude(50.0);
            remoteQuake.setLongitude(-50.0);
            remoteQuake.setMagnitude(7.5);
            remoteQuake.setDurationDays(3);
            remoteQuake.setCategory(org.ether.society.model.EventCategory.NATURAL);
            clipped.setClimateEvents(java.util.List.of(cooling82ka, remoteQuake));
            SimulationTimeCoordinator timeCoord = new SimulationTimeCoordinator(-6200);
            java.util.Set<String> fired = new java.util.HashSet<>();
            org.ether.society.events.EventSystem evtSys = new org.ether.society.events.EventSystem();
            WorldBuffer wbEvt = new WorldBuffer(1);
            wbEvt.getLatitudes()[0] = 34.0f;
            wbEvt.getLongitudes()[0] = 39.0f;
            H3BufferAndEventCoordinator.checkScenarioClimateEvents(
                    clipped, timeCoord, 1L, fired, evtSys, wbEvt, new org.ether.society.core.dod.AgentBuffer(1));
            assertTrue(fired.contains(cooling82ka.computeScenarioEventKey()),
                    "Global 8.2 ka BP climate cooling must fire even when epicenter is outside clipped regional window");
            assertFalse(fired.contains(remoteQuake.computeScenarioEventKey()),
                    "Local out-of-bounds earthquake must still be skipped in clipped regional window");
            assertTrue(org.ether.society.engines.tier1.AlbedoClimateEngine.getGlobalSootOpticalDepth() > 0.0,
                    "8.2 ka BP global climate event must inject atmospheric cooling forcing");
        } finally {
            org.ether.society.engines.tier1.AlbedoClimateEngine.setGlobalSootOpticalDepth(prevSoot);
        }
    }
}
