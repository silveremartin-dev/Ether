/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.dod.NativeRustBridge;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.engine.SimulationEngineModule;
import org.ether.society.core.engine.SimulationEngineRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Debug diagnostics writer emitted strictly in {@code --debug} runs or automated tests —
 * never embedded in user-facing scientific reports.
 *
 * <p>Writes a self-contained {@code debug.json} artifact into the target save directory
 * capturing active kernel backends (Java vs. Rust FFI 352B), Tier 1 SPI engine registration,
 * conservation/NaN invariants across {@link WorldBuffer}, and automated dead-subsystem alerts
 * for post-run engineering inspection.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.9
 */
public final class DebugDiagnosticsWriter {

    private static final Logger logger = LoggerFactory.getLogger(DebugDiagnosticsWriter.class);
    public static final String DEBUG_FILENAME = "debug.json";

    private DebugDiagnosticsWriter() {
        // Static utility
    }

    /**
     * Emits {@code debug.json} into {@code saveDir} for the given live engine state.
     *
     * @param engine       live simulation engine
     * @param scenarioName scenario identifier
     * @param saveTarget   save folder name
     * @param saveDir      destination save directory
     * @return path to the written debug file
     * @throws IOException if writing fails
     */
    public static Path write(H3SimulationEngine engine, String scenarioName, String saveTarget, Path saveDir)
            throws IOException {
        WorldBuffer buf = (engine != null) ? engine.getWorldBuffer() : null;
        long tick = (engine != null && engine.getTimeManager() != null)
                ? engine.getTimeManager().getTotalTicks() : 0L;
        long year = (engine != null && engine.getTimeManager() != null)
                ? engine.getTimeManager().getCurrentYear() : 0L;
        boolean rustActive = NativeRustBridge.isNativeAvailable() && (engine == null || engine.getPerformanceConfig() == null
                || engine.getPerformanceConfig().getExecutionEngineMode() == org.ether.society.config.SimulationPerformanceConfig.ExecutionEngineMode.RUST_NATIVE);
        return writeFromBuffer(buf, scenarioName, saveTarget, tick, year, saveDir, rustActive);
    }

    /**
     * Emits {@code debug.json} directly from a {@link WorldBuffer} (also callable from unit tests).
     */
    public static Path writeFromBuffer(
            WorldBuffer buf,
            String scenarioName,
            String saveTarget,
            long finalTick,
            long finalYear,
            Path saveDir) throws IOException {
        return writeFromBuffer(buf, scenarioName, saveTarget, finalTick, finalYear, saveDir, NativeRustBridge.isNativeAvailable());
    }

    public static Path writeFromBuffer(
            WorldBuffer buf,
            String scenarioName,
            String saveTarget,
            long finalTick,
            long finalYear,
            Path saveDir,
            boolean rustActive) throws IOException {
        Files.createDirectories(saveDir);
        String json = buildJson(buf, scenarioName, saveTarget, finalTick, finalYear, rustActive);
        Path out = saveDir.resolve(DEBUG_FILENAME);
        Files.writeString(out, json, StandardCharsets.UTF_8);
        logger.info("Wrote debug diagnostics artifact: {}", out.toAbsolutePath());
        return out;
    }

    /**
     * Builds the structured JSON diagnostic payload for {@link #DEBUG_FILENAME}.
     *
     * @param buf          world SoA buffer
     * @param scenarioName scenario identifier
     * @param saveTarget   save folder name
     * @param finalTick    current simulation tick
     * @param finalYear    current calendar year
     * @return formatted JSON string
     */
    public static String buildJson(
            WorldBuffer buf,
            String scenarioName,
            String saveTarget,
            long finalTick,
            long finalYear) {
        return buildJson(buf, scenarioName, saveTarget, finalTick, finalYear, NativeRustBridge.isNativeAvailable());
    }

    public static String buildJson(
            WorldBuffer buf,
            String scenarioName,
            String saveTarget,
            long finalTick,
            long finalYear,
            boolean rustActive) {

        boolean rustNative = NativeRustBridge.isNativeAvailable();
        SimulationEngineRegistry reg = SimulationEngineRegistry.getInstance();
        List<String> tier1Ids = new ArrayList<>();
        int tier2Count = 0;
        for (SimulationEngineModule mod : reg.getAllEngines()) {
            if (mod.tier() == EngineTier.TIER_1_BIOPHYSICAL) {
                tier1Ids.add(mod.id());
            } else if (mod.tier() == EngineTier.TIER_2_CLIODYNAMIC) {
                tier2Count++;
            }
        }
        SimulationEngineModule seir = reg.getEngine("SpatialMetapopulationSEIREngine");
        boolean seirActive = seir != null && seir.tier() == EngineTier.TIER_1_BIOPHYSICAL;

        int cellCount = (buf != null) ? buf.getCapacity() : 0;
        int nanCount = 0;
        int negPop = 0;
        int negCap = 0;
        int negBio = 0;
        double totalPop = 0.0;
        double totalCap = 0.0;
        double totalFood = 0.0;
        double sumTemp = 0.0;
        double sumFert = 0.0;
        double sumLandFert = 0.0;
        int landCellCount = 0;
        double maxInfoLog = 0.0;
        double meanConductance = 0.0;
        double globalCo2 = (buf != null) ? buf.getGlobalCo2Ppm() : 0.0;
        Set<Integer> distinctPolities = new HashSet<>();

        if (buf != null && cellCount > 0) {
            float[] popArr = buf.getHumanPopulation();
            float[] capArr = buf.getResourceCapital();
            float[] foodArr = buf.getFoodResource();
            float[] bioArr = buf.getBiomassNatural();
            float[] tempArr = buf.getTemperature();
            float[] fertArr = buf.getSoilFertility();
            float[] elevArr = buf.getElevation();
            float[] infoArr = buf.getInformationBitsLog();
            int[] polityArr = buf.getPolityId();
            float[] condArr = buf.getEdgeConductance();

            for (int i = 0; i < cellCount; i++) {
                float pop = popArr[i];
                float cap = capArr[i];
                float food = foodArr[i];
                float bio = bioArr[i];
                float temp = tempArr[i];
                float fert = fertArr[i];
                float info = infoArr[i];

                if (!Float.isFinite(pop) || !Float.isFinite(cap) || !Float.isFinite(food)
                        || !Float.isFinite(bio) || !Float.isFinite(temp) || !Float.isFinite(fert)
                        || !Float.isFinite(info)) {
                    nanCount++;
                    continue;
                }
                if (pop < 0.0f) negPop++;
                if (cap < 0.0f) negCap++;
                if (bio < 0.0f) negBio++;

                totalPop += pop;
                totalCap += cap;
                totalFood += food;
                sumTemp += temp;
                sumFert += fert;
                if (elevArr != null && elevArr[i] > 0.0f) {
                    sumLandFert += fert;
                    landCellCount++;
                }
                if (info > maxInfoLog) maxInfoLog = info;
                if (polityArr != null && polityArr[i] >= 0) {
                    distinctPolities.add(polityArr[i]);
                }
            }
            if (condArr != null && condArr.length > 0) {
                double sumCond = 0.0;
                for (float c : condArr) {
                    if (Float.isFinite(c) && c > 0.0f) sumCond += c;
                }
                meanConductance = sumCond / condArr.length;
            }
        }

        double meanTemp = cellCount > 0 ? sumTemp / cellCount : 0.0;
        double meanFert = cellCount > 0 ? sumFert / cellCount : 0.0;
        double meanLandFert = landCellCount > 0 ? sumLandFert / landCellCount : meanFert;
        org.ether.society.core.metrics.MortalityCauseLedger.Snapshot mortSnap = (buf != null && buf.getMortalityLedger() != null)
                ? buf.getMortalityLedger().snapshot()
                : new org.ether.society.core.metrics.MortalityCauseLedger.Snapshot(0.0, 0.0, 0.0, 0.0, 0.0);

        List<String> alerts = new ArrayList<>();
        if (!seirActive) alerts.add("SEIR_ENGINE_NOT_TIER1_ACTIVE");
        if (tier1Ids.isEmpty()) alerts.add("NO_TIER1_SPI_ENGINES_REGISTERED");
        if (nanCount > 0) alerts.add("NON_FINITE_WORLDBUFFER_VALUES:" + nanCount);
        if (negPop > 0) alerts.add("NEGATIVE_POPULATION_CELLS:" + negPop);
        if (negCap > 0) alerts.add("NEGATIVE_CAPITAL_CELLS:" + negCap);
        if (negBio > 0) alerts.add("NEGATIVE_BIOMASS_CELLS:" + negBio);
        if (cellCount > 0 && (meanTemp < -80.0 || meanTemp > 80.0)) {
            alerts.add(String.format(Locale.US, "OUT_OF_RANGE_MEAN_TEMP_C:%.2f", meanTemp));
        }

        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\n");
        sb.append("  \"schemaVersion\": 1,\n");
        sb.append("  \"generatedAtUtc\": \"").append(Instant.now().toString()).append("\",\n");
        sb.append("  \"scenarioName\": \"").append(escape(scenarioName)).append("\",\n");
        sb.append("  \"saveTarget\": \"").append(escape(saveTarget)).append("\",\n");
        sb.append("  \"finalTick\": ").append(finalTick).append(",\n");
        sb.append("  \"finalYear\": ").append(finalYear).append(",\n");
        sb.append("  \"cellCount\": ").append(cellCount).append(",\n");
        sb.append("  \"activePolities\": ").append(distinctPolities.size()).append(",\n");
        sb.append("  \"pipelineBackend\": {\n");
        sb.append("    \"rustNativeAvailable\": ").append(rustNative).append(",\n");
        sb.append("    \"rustAbiBytes\": 352,\n");
        sb.append("    \"law1_environment\": \"JAVA\",\n");
        sb.append("    \"law2_activity\": \"JAVA\",\n");
        sb.append("    \"law3_capital\": \"JAVA\",\n");
        sb.append("    \"law4_demographics\": \"").append(rustActive ? "RUST_FFI" : (rustNative ? "JAVA_SELECTED" : "JAVA_FALLBACK")).append("\",\n");
        sb.append("    \"law5_transport\": \"JAVA\",\n");
        sb.append("    \"law5_culture\": \"").append(rustActive ? "RUST_FFI" : (rustNative ? "JAVA_SELECTED" : "JAVA_FALLBACK")).append("\",\n");
        sb.append("    \"law6_polity\": \"JAVA\"\n");
        sb.append("  },\n");
        sb.append("  \"registeredEngines\": {\n");
        sb.append("    \"tier1Count\": ").append(tier1Ids.size()).append(",\n");
        sb.append("    \"tier2Count\": ").append(tier2Count).append(",\n");
        sb.append("    \"seirTier1Active\": ").append(seirActive).append(",\n");
        sb.append("    \"tier1Engines\": [");
        for (int i = 0; i < tier1Ids.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append('"').append(escape(tier1Ids.get(i))).append('"');
        }
        sb.append("]\n");
        sb.append("  },\n");
        sb.append("  \"worldBufferDebug\": {\n");
        sb.append("    \"nonFiniteCells\": ").append(nanCount).append(",\n");
        sb.append("    \"negativePopulationCells\": ").append(negPop).append(",\n");
        sb.append("    \"negativeCapitalCells\": ").append(negCap).append(",\n");
        sb.append("    \"negativeBiomassCells\": ").append(negBio).append(",\n");
        sb.append(String.format(Locale.US, "    \"totalPopulation\": %.2f,\n", totalPop));
        sb.append(String.format(Locale.US, "    \"totalCapitalKg\": %.4e,\n", totalCap));
        sb.append(String.format(Locale.US, "    \"totalFoodGj\": %.4e,\n", totalFood));
        sb.append(String.format(Locale.US, "    \"meanTemperatureC\": %.3f,\n", meanTemp));
        sb.append(String.format(Locale.US, "    \"meanSoilFertility\": %.4f,\n", meanFert));
        sb.append(String.format(Locale.US, "    \"meanLandSoilFertility\": %.4f,\n", meanLandFert));
        sb.append(String.format(Locale.US, "    \"landCellCount\": %d,\n", landCellCount));
        sb.append(String.format(Locale.US, "    \"globalCo2Ppm\": %.3f,\n", Double.isFinite(globalCo2) ? globalCo2 : 280.0));
        sb.append(String.format(Locale.US, "    \"meanEdgeConductance\": %.4f,\n", meanConductance));
        sb.append(String.format(Locale.US, "    \"maxInformationBitsLog\": %.4f\n", maxInfoLog));
        sb.append("  },\n");
        sb.append("  \"mortalityCauseLedger\": {\n");
        sb.append(String.format(Locale.US, "    \"naturalBaselineDeaths\": %.2f,\n", mortSnap.naturalBaselineDeaths()));
        sb.append(String.format(Locale.US, "    \"famineCaloricDeaths\": %.2f,\n", mortSnap.famineCaloricDeaths()));
        sb.append(String.format(Locale.US, "    \"epidemicSeirDeaths\": %.2f,\n", mortSnap.epidemicSeirDeaths()));
        sb.append(String.format(Locale.US, "    \"warfareCollateralDeaths\": %.2f,\n", mortSnap.warfareCollateralDeaths()));
        sb.append(String.format(Locale.US, "    \"civilStrifeStateCoercionDeaths\": %.2f,\n", mortSnap.civilStrifeStateCoercionDeaths()));
        sb.append(String.format(Locale.US, "    \"totalRecordedDeaths\": %.2f\n", mortSnap.totalRecordedDeaths()));
        sb.append("  },\n");
        sb.append("  \"deadSubsystemAlerts\": [");
        for (int i = 0; i < alerts.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append('"').append(escape(alerts.get(i))).append('"');
        }
        sb.append("]\n");
        sb.append("}\n");
        return sb.toString();
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
