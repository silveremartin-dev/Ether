/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * <h1>FullTelemetryStreamWriter</h1>
 * <p>
 * Always-on, lossless, tick-by-tick scalar telemetry archive streaming directly to a compressed
 * {@code .csv.gz} file on disk with strictly zero RAM accumulation.
 * </p>
 *
 * <p>Every row records the full astronomical timestamp ({@code tick, year, month, day, dtDays}) so
 * both fixed-step and quantized adaptive multi-scale runs preserve exact physical time coordinates.
 * Any user-defined custom equations present in {@link HistorySnapshot#dynamicMetrics()} are written
 * as explicit columns (with mid-run newly added custom formulas preserved in {@code extraDynamicMetrics}).</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.6
 */
public final class FullTelemetryStreamWriter implements Closeable {

    private static final Logger logger = LoggerFactory.getLogger(FullTelemetryStreamWriter.class);

    private static final String BASE_HEADER =
            "tick,year,month,day,dtDays,totalPopulation,totalFood,totalWealth,avgLifespan,globalGini,"
                    + "avgTech,energyCapturedMw,kardashevScale,happinessIndex,conflictLevel,gdpTotal,"
                    + "divisionLabor,systemComplexity,collectiveMemory,carbonFootprint,collapseVulnerability,"
                    + "tps,resourceDepletion,naturalBiomass,potableWater,fertilityRate,cityStates,"
                    + "eliteOverproduction";

    private final Path outputPath;
    private BufferedWriter writer;
    private List<String> fixedDynamicKeys;
    private long rowsWritten = 0L;
    private boolean closed = false;

    /**
     * Creates a new streaming telemetry writer targeting {@code outputPath}.
     *
     * @param outputPath destination {@code .csv.gz} file
     */
    public FullTelemetryStreamWriter(Path outputPath) {
        this.outputPath = outputPath;
    }

    /** @return destination {@code .csv.gz} file path */
    public Path getOutputPath() {
        return outputPath;
    }

    /** @return total number of tick rows streamed to disk */
    public synchronized long getRowsWritten() {
        return rowsWritten;
    }

    /**
     * Appends one timestamped scalar telemetry row to the compressed disk stream.
     *
     * @param tick     monotonic simulation tick index
     * @param day      calendar day of month in {@code [1..30]}
     * @param dtDays   active time-step duration in Julian days (handles adaptive variable steps)
     * @param snapshot scalar telemetry snapshot (including any custom {@code dynamicMetrics})
     */
    public synchronized void appendRow(long tick, int day, double dtDays, HistorySnapshot snapshot) {
        if (closed || snapshot == null || outputPath == null) {
            return;
        }
        try {
            if (writer == null) {
                openWriter(snapshot);
            }
            StringBuilder sb = new StringBuilder(384);
            sb.append(tick).append(',')
                    .append(snapshot.year()).append(',')
                    .append(snapshot.month()).append(',')
                    .append(day).append(',')
                    .append(formatNum(dtDays)).append(',')
                    .append(snapshot.totalPopulation()).append(',')
                    .append(formatNum(snapshot.totalFood())).append(',')
                    .append(formatNum(snapshot.totalWealth())).append(',')
                    .append(formatNum(snapshot.avgLifespan())).append(',')
                    .append(formatNum(snapshot.globalGini())).append(',')
                    .append(formatNum(snapshot.avgTechnology())).append(',')
                    .append(formatNum(snapshot.energyCaptured())).append(',')
                    .append(formatNum(snapshot.kardashevScale())).append(',')
                    .append(formatNum(snapshot.happinessIndex())).append(',')
                    .append(formatNum(snapshot.conflictLevel())).append(',')
                    .append(formatNum(snapshot.gdpTotal())).append(',')
                    .append(formatNum(snapshot.divisionLabor())).append(',')
                    .append(formatNum(snapshot.systemComplexity())).append(',')
                    .append(formatNum(snapshot.collectiveMemory())).append(',')
                    .append(formatNum(snapshot.carbonFootprint())).append(',')
                    .append(formatNum(snapshot.collapseVulnerability())).append(',')
                    .append(formatNum(snapshot.tps())).append(',')
                    .append(formatNum(snapshot.resourceDepletion())).append(',')
                    .append(formatNum(snapshot.naturalBiomass())).append(',')
                    .append(formatNum(snapshot.potableWater())).append(',')
                    .append(formatNum(snapshot.fertilityRate())).append(',')
                    .append(snapshot.cityStates()).append(',')
                    .append(formatNum(snapshot.eliteOverproduction()));

            Map<String, Double> dyn = snapshot.dynamicMetrics();
            for (String key : fixedDynamicKeys) {
                sb.append(',');
                Double val = (dyn != null) ? dyn.get(key) : null;
                if (val != null && Double.isFinite(val)) {
                    sb.append(formatNum(val));
                }
            }

            // Preserve any custom equations registered mid-run in a trailing structured column
            sb.append(',');
            if (dyn != null && dyn.size() > fixedDynamicKeys.size()) {
                boolean firstExtra = true;
                for (Map.Entry<String, Double> e : dyn.entrySet()) {
                    if (!fixedDynamicKeys.contains(e.getKey()) && e.getValue() != null && Double.isFinite(e.getValue())) {
                        if (!firstExtra) sb.append(';');
                        sb.append(sanitizeKey(e.getKey())).append('=').append(formatNum(e.getValue()));
                        firstExtra = false;
                    }
                }
            }
            sb.append('\n');
            writer.write(sb.toString());
            rowsWritten++;
            if ((rowsWritten & 255L) == 0L) {
                writer.flush();
            }
        } catch (IOException e) {
            logger.warn("Failed to stream full telemetry row to {}: {}", outputPath, e.getMessage());
        }
    }

    private void openWriter(HistorySnapshot firstSnapshot) throws IOException {
        Path parent = outputPath.getParent();
        if (parent != null && !Files.exists(parent)) {
            Files.createDirectories(parent);
        }
        writer = new BufferedWriter(new OutputStreamWriter(
                new GZIPOutputStream(Files.newOutputStream(outputPath)), StandardCharsets.UTF_8), 16_384);
        fixedDynamicKeys = new ArrayList<>();
        if (firstSnapshot.dynamicMetrics() != null && !firstSnapshot.dynamicMetrics().isEmpty()) {
            fixedDynamicKeys.addAll(firstSnapshot.dynamicMetrics().keySet());
        }
        StringBuilder header = new StringBuilder(BASE_HEADER);
        for (String key : fixedDynamicKeys) {
            header.append(',').append(sanitizeKey(key));
        }
        header.append(",extraDynamicMetrics\n");
        writer.write(header.toString());
    }

    /** Flushes buffered telemetry rows to the underlying GZIP stream. */
    public synchronized void flush() {
        if (writer != null && !closed) {
            try {
                writer.flush();
            } catch (IOException e) {
                logger.warn("Failed to flush full telemetry stream {}: {}", outputPath, e.getMessage());
            }
        }
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (writer != null) {
            try {
                writer.flush();
                writer.close();
            } catch (IOException e) {
                logger.warn("Failed to close full telemetry stream {}: {}", outputPath, e.getMessage());
            } finally {
                writer = null;
            }
        }
    }

    private static String formatNum(double v) {
        if (!Double.isFinite(v)) {
            return "";
        }
        if (v == Math.rint(v) && Math.abs(v) < 1.0e15) {
            return Long.toString((long) v);
        }
        return String.format(Locale.ROOT, "%.6g", v);
    }

    private static String sanitizeKey(String k) {
        if (k == null) return "metric";
        return k.replace(',', '_').replace('\n', '_').replace('\r', '_').replace(';', '_');
    }
}
