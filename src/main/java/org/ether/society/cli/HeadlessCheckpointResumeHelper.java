/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.cli;

import org.ether.society.analytics.HistorySnapshot;
import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.SimulationTimeCoordinator;
import org.ether.society.core.SimulationTimeStep;
import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.data.DODDataGenerator;
import org.ether.society.model.ClimateEvent;
import org.ether.society.model.Scenario;
import org.ether.society.network.codec.WorldBufferWireCodec;
import org.ether.society.persistence.SimulationSaveIOHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

/**
 * Self-contained checkpoint resume helper for {@link HeadlessRunner}.
 * <p>
 * Restores full simulation state directly from the canonical {@link WorldBufferWireCodec}
 * binary snapshots ({@code wb_snapshot_tick_XXXXXXXXXX.bin.gz} or {@code state.bin.gz})
 * and the lossless {@code telemetry_full.csv.gz} stream, with zero auxiliary metadata files
 * and automatic fallback to the previous intact snapshot if the newest file was truncated
 * during an unexpected shutdown.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.14
 */
public final class HeadlessCheckpointResumeHelper {

    private static final Logger logger = LoggerFactory.getLogger(HeadlessCheckpointResumeHelper.class);
    private static final Pattern WB_SNAP_PATTERN = Pattern.compile("^wb_snapshot_tick_(\\d+)\\.bin\\.gz$");
    private static final int TELEMETRY_BASE_COLS = 28;

    private HeadlessCheckpointResumeHelper() {
    }

    /**
     * Summary of a restored checkpoint state.
     *
     * @param resumedTick          tick index restored from the snapshot
     * @param resumedYear          calendar year at the restored tick
     * @param snapshotFile         validated {@code .bin.gz} file loaded
     * @param restoredTelemetryRows number of historical telemetry rows replayed into memory
     */
    public record ResumeResult(long resumedTick, int resumedYear, Path snapshotFile, int restoredTelemetryRows) {
    }

    /**
     * Locates the latest intact {@link WorldBufferWireCodec} snapshot in {@code resumePath},
     * restores {@link WorldBuffer}, {@link SimulationTimeCoordinator}, {@link AgentBuffer},
     * fired event markers, and prior scalar telemetry into {@code engine}.
     *
     * @param engine     initialized simulation engine for the target scenario
     * @param scenario   active scenario configuration
     * @param resumePath save directory, snapshots directory, or explicit {@code .bin.gz} snapshot file
     * @return restored checkpoint summary
     * @throws IOException if no valid snapshot is found or decoding fails
     */
    public static ResumeResult resumeEngineFromCheckpoint(H3SimulationEngine engine, Scenario scenario, Path resumePath)
            throws IOException {
        if (engine == null || scenario == null || resumePath == null) {
            throw new IllegalArgumentException("Engine, scenario, and resumePath must be non-null.");
        }
        List<Path> candidates = discoverSnapshotCandidates(resumePath);
        if (candidates.isEmpty()) {
            throw new IOException("No WorldBuffer checkpoint (wb_snapshot_tick_*.bin.gz or state.bin.gz) found under: "
                    + resumePath.toAbsolutePath());
        }

        WorldBuffer wb = engine.getWorldBuffer();
        if (wb == null || wb.getCapacity() <= 0) {
            throw new IllegalStateException("WorldBuffer must be initialized before resuming from a checkpoint.");
        }

        WorldBufferWireCodec.ChunkPayload loadedPayload = null;
        Path loadedFile = null;
        IOException lastError = null;
        for (Path candidate : candidates) {
            try {
                byte[] raw = SimulationSaveIOHelper.readGzipBytes(candidate);
                WorldBufferWireCodec.ChunkPayload payload = WorldBufferWireCodec.decodeChunkInto(raw, wb, true);
                loadedPayload = payload;
                loadedFile = candidate;
                break;
            } catch (Exception ex) {
                logger.warn("Skipping corrupted or truncated checkpoint '{}': {}", candidate.getFileName(), ex.getMessage());
                lastError = new IOException("Failed to decode checkpoint " + candidate, ex);
            }
        }
        if (loadedPayload == null || loadedFile == null) {
            throw new IOException("All candidate checkpoints under " + resumePath + " failed validation.", lastError);
        }

        long resumedTick = Math.max(0L, loadedPayload.getTickId());
        advanceClockToTick(engine.getTimeManager(), scenario, resumedTick);
        int resumedYear = engine.getTimeManager().getCurrentYear();
        int resumedMonth = engine.getTimeManager().getCurrentMonth();
        engine.restoreTickCounter((int) resumedTick);

        // Prevent already-elapsed scheduled scenario events from double-firing on resumed ticks
        if (scenario.getClimateEvents() != null) {
            for (ClimateEvent evt : scenario.getClimateEvents()) {
                if (evt == null) continue;
                int evtYear = (int) evt.getYear();
                int evtMonth = Math.max(1, evt.getMonth());
                if (evtYear < resumedYear || (evtYear == resumedYear && evtMonth <= resumedMonth)) {
                    engine.markScenarioEventFired(evt);
                }
            }
        }

        // Rebuild AgentBuffer cohorts cleanly from restored WorldBuffer population
        AgentBuffer agentBuffer = engine.getAgentBuffer();
        if (agentBuffer != null) {
            DODDataGenerator.initializeAgentBuffer(wb, agentBuffer, 150, scenario.getSeed());
        }
        engine.syncBufferToCells();

        // Replay prior scalar telemetry rows up to resumedTick so final comparative audit covers [startYear .. endYear]
        int restoredRows = restorePriorTelemetry(engine, resumePath, resumedTick);

        logger.info("Resumed '{}' from checkpoint '{}' at tick {} (Year {}, {} prior telemetry rows restored).",
                scenario.getName(), loadedFile.getFileName(), resumedTick, resumedYear, restoredRows);
        return new ResumeResult(resumedTick, resumedYear, loadedFile, restoredRows);
    }

    /**
     * Collects candidate WorldBuffer snapshot files ordered newest-first (highest tick first).
     *
     * @param resumePath file or directory to inspect
     * @return ordered list of candidate snapshot files
     */
    public static List<Path> discoverSnapshotCandidates(Path resumePath) {
        List<Path> candidates = new ArrayList<>();
        if (resumePath == null || !Files.exists(resumePath)) {
            return candidates;
        }
        if (Files.isRegularFile(resumePath)) {
            candidates.add(resumePath);
            return candidates;
        }
        List<Path> searchDirs = new ArrayList<>();
        Path snapSubdir = resumePath.resolve("snapshots");
        if (Files.isDirectory(snapSubdir)) {
            searchDirs.add(snapSubdir);
        }
        searchDirs.add(resumePath);

        List<TickPath> tickSnaps = new ArrayList<>();
        for (Path dir : searchDirs) {
            try (Stream<Path> s = Files.list(dir)) {
                s.filter(Files::isRegularFile).forEach(p -> {
                    String name = p.getFileName().toString();
                    Matcher m = WB_SNAP_PATTERN.matcher(name);
                    if (m.matches()) {
                        tickSnaps.add(new TickPath(Long.parseLong(m.group(1)), p));
                    }
                });
            } catch (IOException ignored) {
                // Non-fatal directory listing skip
            }
        }
        tickSnaps.sort(Comparator.comparingLong(TickPath::tick).reversed());
        for (TickPath tp : tickSnaps) {
            candidates.add(tp.path());
        }
        Path stateFile = resumePath.resolve("state.bin.gz");
        if (Files.isRegularFile(stateFile)) {
            candidates.add(stateFile);
        }
        return candidates;
    }

    private record TickPath(long tick, Path path) {
    }

    private static void advanceClockToTick(SimulationTimeCoordinator clock, Scenario scenario, long targetTick) {
        if (clock == null || scenario == null) return;
        double dtDays = scenario.getTemporalResolutionDays() > 0.0
                ? scenario.getTemporalResolutionDays()
                : org.ether.society.model.PhysicalConstants.DAYS_PER_SYNODIC_MONTH;
        SimulationTimeStep step = SimulationTimeStep.ofDays(dtDays);
        clock.reset((int) scenario.getStartDateYear());
        clock.setTimeStep(step);
        for (long t = 0; t < targetTick; t++) {
            clock.advanceTick();
        }
    }

    private static int restorePriorTelemetry(H3SimulationEngine engine, Path resumePath, long maxTickInclusive) {
        if (engine.getHistoryManager() == null) return 0;
        Path telPath = resolveTelemetryFile(resumePath);
        if (telPath == null || !Files.isRegularFile(telPath)) {
            return 0;
        }
        int restored = 0;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(telPath)), StandardCharsets.UTF_8))) {
            String headerLine = br.readLine();
            if (headerLine == null || headerLine.isBlank()) return 0;
            String[] headers = headerLine.split(",", -1);
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] cols = line.split(",", -1);
                if (cols.length < TELEMETRY_BASE_COLS) continue;
                long tick = parseLongSafe(cols[0], -1L);
                if (tick < 0 || tick > maxTickInclusive) continue;
                Map<String, Double> dyn = new LinkedHashMap<>();
                for (int c = TELEMETRY_BASE_COLS; c < Math.min(headers.length, cols.length); c++) {
                    String h = headers[c];
                    if ("extraDynamicMetrics".equals(h) || cols[c].isEmpty()) continue;
                    double v = parseDoubleSafe(cols[c], Double.NaN);
                    if (Double.isFinite(v)) {
                        dyn.put(h, v);
                    }
                }
                HistorySnapshot snap = new HistorySnapshot(
                        (int) parseLongSafe(cols[1], 0L),
                        (int) parseLongSafe(cols[2], 1L),
                        parseLongSafe(cols[5], 0L),
                        parseDoubleSafe(cols[6], 0.0),
                        parseDoubleSafe(cols[7], 0.0),
                        parseDoubleSafe(cols[8], 0.0),
                        parseDoubleSafe(cols[9], 0.0),
                        parseDoubleSafe(cols[10], 0.0),
                        parseDoubleSafe(cols[11], 0.0),
                        parseDoubleSafe(cols[12], 0.0),
                        parseDoubleSafe(cols[13], 0.0),
                        parseDoubleSafe(cols[14], 0.0),
                        parseDoubleSafe(cols[15], 0.0),
                        parseDoubleSafe(cols[16], 0.0),
                        parseDoubleSafe(cols[17], 0.0),
                        parseDoubleSafe(cols[18], 0.0),
                        parseDoubleSafe(cols[19], 0.0),
                        parseDoubleSafe(cols[20], 0.0),
                        parseDoubleSafe(cols[21], 0.0),
                        parseDoubleSafe(cols[22], 0.0),
                        parseDoubleSafe(cols[23], 0.0),
                        parseDoubleSafe(cols[24], 0.0),
                        parseDoubleSafe(cols[25], 0.0),
                        (int) parseLongSafe(cols[26], 0L),
                        parseDoubleSafe(cols[27], 0.0),
                        dyn
                );
                engine.getHistoryManager().getHistory().addSnapshot(snap);
                restored++;
            }
        } catch (IOException ex) {
            logger.warn("Partial/truncated telemetry_full.csv.gz at {} (restored {} rows): {}",
                    telPath.getFileName(), restored, ex.getMessage());
        }
        return restored;
    }

    private static Path resolveTelemetryFile(Path resumePath) {
        if (Files.isRegularFile(resumePath)) {
            Path p = resumePath.getParent();
            return p != null ? p.resolve("telemetry_full.csv.gz") : null;
        }
        Path inSnapshots = resumePath.resolve("snapshots").resolve("telemetry_full.csv.gz");
        if (Files.isRegularFile(inSnapshots)) return inSnapshots;
        Path inRoot = resumePath.resolve("telemetry_full.csv.gz");
        return Files.isRegularFile(inRoot) ? inRoot : null;
    }

    private static long parseLongSafe(String s, long fallback) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static double parseDoubleSafe(String s, double fallback) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
