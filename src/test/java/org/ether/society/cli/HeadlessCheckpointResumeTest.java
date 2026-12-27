/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.cli;

import org.ether.society.config.Configuration;
import org.ether.society.config.ConfigurationLoader;
import org.ether.society.config.SnapshotPolicy;
import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.SimulationPipeline;
import org.ether.society.core.telemetry.TelemetrySubscription;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.ether.society.model.Scenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies self-contained WorldBuffer checkpoint resumption ({@code --resume}) including
 * automatic fallback past truncated crash files and exact state/clock/telemetry restoration.
 */
class HeadlessCheckpointResumeTest {

    @Test
    void testCliParsesResumeOption() {
        HeadlessCliOptions o1 = HeadlessCliOptions.parse(new String[]{"--scenario=test", "--resume=saves/my_run"}, null, null);
        assertEquals("saves/my_run", o1.resumeFromPath);

        HeadlessCliOptions o2 = HeadlessCliOptions.parse(new String[]{"--resume", "saves/other_run"}, null, null);
        assertEquals("saves/other_run", o2.resumeFromPath);
    }

    @Test
    void testResumeRestoresWorldBufferClockAndSkipsCorruptedNewestSnapshot(@TempDir Path tempDir) throws Exception {
        SimulationPipeline.resetGlobalSimulationState();
        Configuration cfg = ConfigurationLoader.loadDefault();

        Scenario sc = new Scenario();
        sc.setName("Resume Verification Test");
        sc.setStartDateYear(1000);
        sc.setEndDateYear(1005);
        sc.setTemporalResolutionDays(365.25);
        sc.setSeed(12345L);
        sc.setH3Resolution(4);

        H3Cell cell = new H3Cell();
        cell.setH3Index(0x841f911ffffffffL);
        cell.setLatitude(45.0);
        cell.setLongitude(5.0);
        cell.setElevation(200.0);
        cell.setBiome(Biome.PLAINS);
        cell.setTemperature(14.0);
        cell.setRainfall(750.0);
        cell.setPopulation(50_000);
        cell.setHumanPopulation(50_000.0);
        cell.setResourceCapital(50_000.0 * 150.0);

        Path snapDir = tempDir.resolve("snapshots");
        H3SimulationEngine engineA = new H3SimulationEngine(cfg);
        engineA.initializeFromScenario(sc, List.of(cell.snapshot()));
        engineA.getHistoryManager().setSnapshotsDiskDir(snapDir);
        engineA.getHistoryManager().configureSnapshotPolicy(
                new SnapshotPolicy(SnapshotPolicy.Mode.FIXED_COUNT, 10, 500), 6, 1);
        engineA.setTelemetrySubscription(TelemetrySubscription.allCanonicalBenchmarks(1));

        // Run 3 ticks and capture snapshot explicitly at tick 3
        engineA.stepForward(3);
        engineA.getHistoryManager().captureWorldSnapshot(engineA);
        engineA.getHistoryManager().flushSnapshots();

        long expectedTick = engineA.getTickCounter();
        int expectedYear = engineA.getTimeManager().getCurrentYear();
        double expectedPop = engineA.getWorldBuffer().getHumanPopulation()[0];
        double expectedCo2 = engineA.getWorldBuffer().getGlobalCo2Ppm();

        // Verify single canonical ETHR snapshot file (zero duplicate wb_snapshot_tick_* files)
        Path canonicalSnap = snapDir.resolve(String.format("snapshot_tick_%010d.bin.gz", expectedTick));
        assertTrue(Files.exists(canonicalSnap), "Canonical snapshot_tick_*.bin.gz must exist on disk");
        assertTrue(org.ether.society.network.codec.WorldBufferWireCodec.hasMagicHeader(
                org.ether.society.persistence.SimulationSaveIOHelper.readGzipBytes(canonicalSnap)),
                "Canonical snapshot must use ETHR WorldBufferWireCodec format");
        try (var stream = Files.list(snapDir)) {
            long legacyCount = stream.filter(p -> p.getFileName().toString().startsWith("wb_snapshot_tick_")).count();
            assertEquals(0L, legacyCount, "No duplicate wb_snapshot_tick_* files should be written");
        }

        // Verify disk round-trip from ETHR snapshot back to List<H3Cell> after RAM cache eviction
        engineA.getHistoryManager().purgeMemoryCache();
        List<H3Cell> roundTripped = engineA.getHistoryManager().getWorldSnapshot(expectedTick);
        assertNotNull(roundTripped, "getWorldSnapshot must decode canonical ETHR snapshot from disk");
        assertEquals(1, roundTripped.size());
        assertEquals(expectedPop, roundTripped.get(0).getHumanPopulation(), 1.0,
                "Disk-decoded ETHR cell population must match live WorldBuffer");
        engineA.shutdown();

        // Simulate a Colab crash mid-write on a newer tick file: must be skipped automatically
        Files.write(snapDir.resolve("snapshot_tick_0000000099.bin.gz"), new byte[]{1, 2, 3, 4});

        // Fresh engine initialized from t0, then resumed from checkpoint directory
        SimulationPipeline.resetGlobalSimulationState();
        H3SimulationEngine engineB = new H3SimulationEngine(cfg);
        engineB.initializeFromScenario(sc, List.of(cell.snapshot()));
        engineB.setTelemetrySubscription(TelemetrySubscription.allCanonicalBenchmarks(1));

        HeadlessCheckpointResumeHelper.ResumeResult res =
                HeadlessCheckpointResumeHelper.resumeEngineFromCheckpoint(engineB, sc, tempDir);

        assertEquals(expectedTick, res.resumedTick(), "Restored tick must match latest intact checkpoint");
        assertEquals(expectedYear, res.resumedYear(), "Restored calendar year must match checkpoint");
        assertEquals(expectedPop, engineB.getWorldBuffer().getHumanPopulation()[0], 1.0,
                "Restored WorldBuffer population must match checkpoint");
        assertEquals(expectedCo2, engineB.getWorldBuffer().getGlobalCo2Ppm(), 1e-6,
                "Restored global CO2 must match checkpoint");
        assertTrue(res.restoredTelemetryRows() >= 3,
                "Prior telemetry rows from telemetry_full.csv.gz must be replayed, got: " + res.restoredTelemetryRows());

        // Stepping forward remaining ticks must advance cleanly without errors
        engineB.stepForward(2);
        assertEquals(expectedTick + 2, engineB.getTickCounter());
        assertEquals(expectedYear + 2, engineB.getTimeManager().getCurrentYear());
        engineB.shutdown();
    }
}
