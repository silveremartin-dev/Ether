/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.core.dod.PluggableStatEngine;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.ui.analytics.ComparativeTimeSeriesChartCoordinator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated Analytics, Telemetry, Statistical Kernels &amp; Formula Integrity Guardrail Suite.
 *
 * <p>Prevents silent NaN/div-by-zero corruption, bogus perfect-fit {@code R^2 = 1.0}/{@code r = 1.0}
 * on empty or constant series, broken compound cell formulas, and wrong metric-to-benchmark fallbacks.</p>
 */
public class AnalyticsAndTelemetryIntegrityTest {

    @Test
    @DisplayName("1. PluggableStatEngine: built-in food/cap, median age, compound MAX(...) & NaN resilience")
    void testPluggableStatEngineFormulasAndNanResilience() {
        WorldBuffer wb = new WorldBuffer(3);
        wb.getHumanPopulation()[0] = 1000.0f;
        wb.getHumanPopulation()[1] = 2000.0f;
        wb.getHumanPopulation()[2] = 3000.0f; // total = 6000
        wb.getFoodResource()[0] = 6000.0f;
        wb.getFoodResource()[1] = 12000.0f;
        wb.getFoodResource()[2] = 18000.0f; // total = 36000 GJ -> 6.0 GJ/cap
        wb.getLifespan()[0] = 32.0f;
        wb.getLifespan()[1] = 40.0f;
        wb.getLifespan()[2] = 48.0f; // median = 40.0 yr
        wb.getGiniIndex()[0] = 0.25f;
        wb.getGiniIndex()[1] = 0.35f;
        wb.getGiniIndex()[2] = 0.45f;
        wb.getCapitalStructural()[0] = 500_000.0f;
        wb.getCapitalStructural()[1] = 2_000_000.0f;
        wb.getCapitalStructural()[2] = 6_000_000.0f;
        wb.getEnergyFire()[0] = 10_000.0f;
        wb.getEnergyFire()[1] = 30_000.0f;
        wb.getEnergyFire()[2] = 60_000.0f;
        for (int i = 0; i < 3; i++) wb.syncTotalCapitalSlot(i);

        PluggableStatEngine engine = new PluggableStatEngine();
        double foodPerCap = engine.computeValue(engine.getStat("custom_food_per_capita").getExpression(), null, wb);
        double medianAge = engine.computeValue(engine.getStat("custom_median_age").getExpression(), null, wb);
        double complexity = engine.computeValue(engine.getStat("largest_org_complexity").getExpression(), null, wb);

        assertEquals(6.0, foodPerCap, 1e-3,
                "custom_food_per_capita must divide SUM(food) by SUM(population), not cell COUNT");
        assertEquals(40.0, medianAge, 1e-3,
                "MEDIAN(age) must read lifespan [yr], never cell population headcount");
        assertTrue(complexity > 0.0,
                "Compound expression MAX(population * tech * (1 + giniindex)) must evaluate elementwise > 0");
        assertTrue(Double.isFinite(foodPerCap));

        // Inject a NaN in one cell and verify SUM/AVG/MAX do not poison to NaN
        wb.getFoodResource()[1] = Float.NaN;
        double foodPerCapNan = engine.computeValue(engine.getStat("custom_food_per_capita").getExpression(), null, wb);
        assertTrue(Double.isFinite(foodPerCapNan),
                "A single NaN cell must never poison PluggableStatEngine SUM/AVG results");
    }

    @Test
    @DisplayName("2. Statistical Kernels: zero bogus 1.0 on disjoint/flat series, finite antipodal Haversine & empty drift safety")
    void testStatisticalKernelsEdgeCases() {
        // Disjoint years -> R^2 = 0.0 (never 1.0)
        double r2Disjoint = BenchmarkStatisticalHelper.calculateRSquared(Map.of(1900, 100.0), Map.of(2000, 500.0));
        assertEquals(0.0, r2Disjoint, 1e-9, "Disjoint series must yield R^2 = 0.0, never 1.0");

        // Constant benchmark vs mismatched simulation -> R^2 = 0.0 (never 1.0)
        double r2FlatMismatch = BenchmarkStatisticalHelper.calculateRSquared(
                Map.of(1900, 100.0, 1950, 200.0), Map.of(1900, 50.0, 1950, 50.0));
        assertEquals(0.0, r2FlatMismatch, 1e-9, "Constant benchmark with non-zero residual must yield R^2 = 0.0");

        // MapComparisonMetrics: flat grid A vs varying grid B -> pearsonR = 0.0 (never 1.0)
        double[] flat = {5.0, 5.0, 5.0, 5.0};
        double[] vary = {1.0, 2.0, 3.0, 4.0};
        MapComparisonResult flatVsVary = MapComparisonMetrics.compareGrids(flat, vary, null, null, 2, 2);
        assertEquals(0.0, flatVsVary.getPearsonR(), 1e-9, "Flat vs varying grid must yield pearsonR = 0.0, never 1.0");

        // Empty grid guard -> no ArithmeticException / NaN
        MapComparisonResult emptyRes = MapComparisonMetrics.compareGrids(new double[0], new double[0], null, null, 0, 0);
        assertTrue(Double.isFinite(emptyRes.getRmse()));

        // SpatialFalsificationMetrics: disjoint maps -> 0.0; antipodal Haversine -> finite pi*R
        assertEquals(0.0, SpatialFalsificationMetrics.computeSpatialPearsonCorrelation(Map.of(1L, 10.0), Map.of(2L, 20.0)), 1e-9);
        double antipodal = SpatialFalsificationMetrics.calculateHaversineDistance(0.0, 0.0, 0.0, 180.0, 6371.0);
        assertTrue(Double.isFinite(antipodal) && antipodal > 19_000.0, "Antipodal Haversine must stay finite");

        // GroundTruthStatisticsKernel empty list safety -> no IndexOutOfBoundsException / NaN
        var emptyDrift = GroundTruthStatisticsKernel.finalizeDriftAnalysis(
                "Test", "worldPopulation", 0.0, 0, null, 0, 0.0, List.of(), List.of(), List.of());
        assertNotNull(emptyDrift);
        assertTrue(Double.isFinite(emptyDrift.mape));
    }

    @Test
    @DisplayName("3. Comparative Chart Benchmark Mapping: unbenchmarked metrics return null (never silent World Population overlay)")
    void testComparativeBenchmarkMappingNeverFallsBackToWorldPopulation() {
        assertNull(ComparativeTimeSeriesChartCoordinator.mapMetricToBenchmarkKey("nonExistentCustomMetric_xyz"),
                "Unbenchmarked metric must return null instead of silently overlaying worldPopulation");
        assertEquals("worldPopulation", ComparativeTimeSeriesChartCoordinator.mapMetricToBenchmarkKey("worldPopulation"));
    }
}
