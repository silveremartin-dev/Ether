package org.ether.society.core;

import org.ether.society.config.EtherPaths;
import org.ether.society.config.SnapshotPolicy;
import org.ether.society.core.dod.InvariantConservationGuard;
import org.ether.society.core.dod.NativeTier1BatchDispatcher;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.vector.VectorThermodynamicsKernel;
import org.ether.society.data.H3RasterAggregator;
import org.ether.society.data.ImageMapLoader;
import org.ether.society.data.PaleoClimateMapRasterizer;
import org.ether.society.data.WorldClimEmpiricalRasterLoader;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.h3.H3Service;
import org.ether.society.model.EcologyPreset;
import org.ether.society.model.EtherScenarioBundle;
import org.ether.society.model.Scenario;
import org.ether.society.network.codec.CellTopologyWireCodec;
import org.ether.society.network.codec.WorldBufferWireCodec;
import org.ether.society.persistence.PresetStorageService;
import org.ether.society.security.EtherBundleSigner;
import org.ether.society.ui.DisplayMode;
import org.ether.society.ui.heatmap.SpatialHeatmapColorPalette;
import org.ether.society.util.SimulationInvariantGuard;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guardrail verification suite locking down all critical and high-severity bugs
 * remediated across Audit Pass 3 (Lots 9–12: Core DOD/Rust FFM, Climate Rasters/H3,
 * Security/Codecs/Config, and UI/Heatmap/Presets).
 */
class ThirdAuditHardeningIntegrityTest {

    @Test
    void testLot9CoreDodFfmNanAndVectorStability() {
        // 1. ManningStricklerHydrodynamicsEngine must stay on unified Java watershed integrator
        assertEquals(0, NativeTier1BatchDispatcher.nativeBitForEngineId("ManningStricklerHydrodynamicsEngine"),
                "ManningStrickler must not dispatch to obsolete global-averaging Rust BIT_MANNING");

        // 2. InvariantConservationGuard must reject NaN (no IEEE-754 comparison bypass)
        WorldBuffer wb = new WorldBuffer(2);
        wb.getH3Indexes()[0] = 0x831fb4fffffffffL;
        wb.getHumanPopulation()[0] = 100.0f;
        wb.getResourceCapital()[0] = Float.NaN;
        wb.getGiniIndex()[0] = 0.35f;
        InvariantConservationGuard guard = new InvariantConservationGuard();
        InvariantConservationGuard.ConservationSnapshot snap = guard.captureSnapshot(wb);
        assertFalse(snap.boundsValid(), "NaN in resourceCapital must fail boundsValid");
        int sanitized = InvariantConservationGuard.enforcePositivityAndBounds(wb);
        assertTrue(sanitized >= 1 && Float.isFinite(wb.getResourceCapital()[0]),
                "enforcePositivityAndBounds must sanitize NaN capital");

        // 3. VectorThermodynamicsKernel must remain L-stable even at dtYears = 10.0
        H3Cell c = new H3Cell(0x831fb4fffffffffL, 45.0, 2.0);
        c.setTemperature(15.0);
        c.setDynamicAlbedo(0.30);
        VectorThermodynamicsKernel.computeRadiativeEquilibrium(List.of(c), 1361.0, 20.0, 10.0);
        assertTrue(Double.isFinite(c.getTemperature()) && Math.abs(c.getTemperature()) < 100.0,
                "VectorThermodynamicsKernel must not diverge at dtYears=10.0");

        // 4. SimulationTimeCoordinator.reset() must reset adaptive time-step state
        SimulationTimeCoordinator tc = new SimulationTimeCoordinator(1800);
        tc.getAdaptiveTimeStepController().setEnabled(true);
        tc.updateAdaptiveTimeStep(true, 0.5, 0.5, 0.5);
        tc.reset(1500);
        assertEquals(1500, tc.getCurrentYear());
        assertEquals(0L, tc.getTotalTicks());
    }

    @Test
    void testLot10ClimateRastersBiomesAndH3Bounds() {
        // 1. Canonical Ether biome palette exact round-trip (no JUNGLE->FOREST or GLACIER<->SNOW swap)
        assertEquals(Biome.JUNGLE, ImageMapLoader.matchBiomeArgb(0xFF000000 | WorldClimEmpiricalRasterLoader.BIOME_JUNGLE));
        assertEquals(Biome.HILLS, ImageMapLoader.matchBiomeArgb(0xFF000000 | WorldClimEmpiricalRasterLoader.BIOME_HILLS));
        assertEquals(Biome.OCEAN, ImageMapLoader.matchBiomeArgb(0xFF000000 | PaleoClimateMapRasterizer.BIOME_OCEAN));
        assertEquals(Biome.GLACIER, ImageMapLoader.matchBiomeArgb(0xFF000000 | WorldClimEmpiricalRasterLoader.BIOME_GLACIER));
        assertEquals(Biome.SNOW, ImageMapLoader.matchBiomeArgb(0xFF000000 | WorldClimEmpiricalRasterLoader.BIOME_SNOW));

        // 2. Precipitation sqrt(P/4000) round-trip and seasonality must NOT corrupt mean annual temperature
        BufferedImage rainImg = new BufferedImage(32, 16, BufferedImage.TYPE_INT_RGB);
        BufferedImage seasonImg = new BufferedImage(32, 16, BufferedImage.TYPE_INT_RGB);
        BufferedImage climateImg = new BufferedImage(32, 16, BufferedImage.TYPE_INT_RGB);
        int rainGray = (int) Math.round(Math.sqrt(100.0 / 4000.0) * 255.0); // 100 mm/yr desert
        int rainRgb = (rainGray << 16) | (rainGray << 8) | rainGray;
        int seasonGray = (int) Math.round(((40.0 - 1.0) / 60.0) * 255.0); // 40 C seasonal amplitude
        int seasonRgb = (seasonGray << 16) | (seasonGray << 8) | seasonGray;
        int tempRed = (int) Math.round(((0.0 + 50.0) / 100.0) * 255.0); // 0 C mean annual temp
        int climRgb = (tempRed << 16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 32; x++) {
                rainImg.setRGB(x, y, rainRgb);
                seasonImg.setRGB(x, y, seasonRgb);
                climateImg.setRGB(x, y, climRgb);
            }
        }
        H3Cell siberia = new H3Cell(H3Service.getInstance().latLngToCell(62.0, 100.0), 62.0, 100.0);
        H3RasterAggregator.mapRastersToCells(List.of(siberia), null, null, null,
                H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(climateImg),
                H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(rainImg),
                H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(seasonImg), -11000, 8848);
        assertEquals(100.0, siberia.getRainfall(), 12.0, "100 mm/yr desert must decode near 100 mm/yr (not 474 mm/yr)");
        assertEquals(0.0, siberia.getTemperature(), 1.5, "Seasonality must not add +15..+20 C to Northern Hemisphere mean temperature");
        assertNotNull(siberia.getSeasonality());
        assertTrue(siberia.getSeasonality() > 0.5 && siberia.getSeasonality() <= 1.0);

        // 3. SimulationInvariantGuard fixes Double.NaN
        siberia.setGiniIndex(Double.NaN);
        int fixed = SimulationInvariantGuard.validateAndEnforceInvariants(List.of(siberia));
        assertTrue(fixed >= 1 && Double.isFinite(siberia.getGiniIndex()));

        // 4. H3Service.generateRegionalMetadata handles antimeridian-crossing box
        List<H3Cell> pacific = H3Service.getInstance().generateRegionalMetadata(1, -20.0, 20.0, 170.0, -170.0);
        assertFalse(pacific.isEmpty(), "Antimeridian-crossing bounding box must return H3 cells");
    }

    @Test
    void testLot11SecurityCodecsPathsAndSnapshotPolicy(@TempDir Path tempDir) throws Exception {
        // 1. EtherBundleSigner rejects unsigned bundles, handles null author, and detects payload tampering
        Scenario s = new Scenario();
        s.setName("Signer Test");
        s.setStartDateYear(1492);
        EtherScenarioBundle unsigned = new EtherScenarioBundle("1.0", PlanetPreset.EARTH_LIKE, null, s, null, null, null, 0L);
        assertFalse(EtherBundleSigner.verifyBundle(unsigned), "Unsigned bundle must be rejected by default");
        assertTrue(EtherBundleSigner.verifyBundle(unsigned, true), "Explicit opt-in allows legacy unsigned bundle");

        EtherScenarioBundle signedNullAuthor = EtherBundleSigner.signBundle(unsigned, null);
        assertTrue(EtherBundleSigner.verifyBundle(signedNullAuthor), "Signed bundle with null author must self-verify");

        s.setStartDateYear(1950); // Tamper with scenario payload without changing scenario name
        assertFalse(EtherBundleSigner.verifyBundle(signedNullAuthor), "Tampered scenario parameter must fail verification");

        // 2. EtherPaths traversal protection
        assertThrows(SecurityException.class, () -> EtherPaths.resolveSourceFile("../../etc/passwd"));
        assertThrows(SecurityException.class, () -> EtherPaths.resolveSafeChildPath(tempDir, "."));

        // 3. CellTopologyWireCodec empty world round-trip & forged cellCount guard
        Path emptySnap = tempDir.resolve("empty.bin.gz");
        CellTopologyWireCodec.saveToFile(emptySnap, List.of());
        assertTrue(CellTopologyWireCodec.loadFromFile(emptySnap).isEmpty(), "Empty world snapshot must round-trip cleanly");

        byte[] forged = new byte[12];
        java.nio.ByteBuffer.wrap(forged).putInt(0x45544854).put((byte) 2).putInt(5_000_000);
        assertThrows(IllegalArgumentException.class, () -> CellTopologyWireCodec.decodeTopology(forged));

        // 4. WorldBufferWireCodec integer overflow guard
        byte[] overflowPayload = new byte[21];
        java.nio.ByteBuffer.wrap(overflowPayload).putInt(0x45544852).put((byte) 3).putLong(1L).putInt(Integer.MAX_VALUE - 1).putInt(10);
        assertThrows(IllegalArgumentException.class, () -> WorldBufferWireCodec.decodeChunkInto(overflowPayload, new WorldBuffer(4)));

        // 5. SnapshotPolicy PERCENTAGE monotonicity for unbounded runs (totalTicks <= 0)
        int lowPct = SnapshotPolicy.percentage(5.0).resolveTargetSnapshotCount(0L, 1000);
        int highPct = SnapshotPolicy.percentage(50.0).resolveTargetSnapshotCount(0L, 1000);
        assertTrue(highPct > lowPct, "50% snapshot policy must yield more snapshots than 5%");
    }

    @Test
    void testLot12HeatmapUnitsAndEcologyPresetPersistence() throws Exception {
        // 1. COLLAPSE_RISK must compare food [GJ] against pop * 3.362 GJ/person/yr
        H3Cell famineCell = new H3Cell(0x831fb4fffffffffL, 30.0, 31.0);
        famineCell.setPopulation(100);
        famineCell.setFoodResource(168.1); // Half of 336.2 GJ/yr demand -> ~50% collapse risk
        double risk = SpatialHeatmapColorPalette.getCellValue(famineCell, DisplayMode.COLLAPSE_RISK);
        assertTrue(risk > 40.0 && risk < 60.0, "Half-ration cell must report ~50% collapse risk, got: " + risk);

        // 2. EcologyPreset disk save & delete round-trip
        EcologyPreset testPreset = new EcologyPreset(
                "Guardrail_Temp_Ecology_Test", "Temporary test preset",
                500.0, 1500.0, 2.0, 5.0, 100.0, 10.0, 0.08, 1000.0, 42L,
                null, null, null, null, null, null);
        try {
            PresetStorageService.saveEcologyPreset(testPreset);
            assertTrue(PresetStorageService.loadAllEcologyPresets().stream()
                    .anyMatch(p -> "Guardrail_Temp_Ecology_Test".equals(p.name())),
                    "Saved ecology preset must be reloaded from disk");
        } finally {
            assertTrue(PresetStorageService.deleteEcologyPreset(testPreset), "Deleted ecology preset file must be removed");
        }
    }
}
