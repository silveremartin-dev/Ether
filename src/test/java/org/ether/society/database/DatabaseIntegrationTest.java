/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.database;

import org.ether.society.model.Biome;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests for the pure-JDBC statistical export layer ({@link DatabaseConfig} &amp; {@link H3CellJdbcExporter}).
 *
 * <p>Requires a running PostgreSQL instance on {@code localhost:54320}; skipped automatically when offline.</p>
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DatabaseIntegrationTest {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseIntegrationTest.class);

    private H3CellJdbcExporter exporter;

    @BeforeAll
    void setup() {
        if (!DatabaseConfig.isDatabaseAvailable()) {
            logger.warn("PostgreSQL not available - skipping JDBC integration tests");
            Assumptions.assumeTrue(false, "Database not available");
        }
        exporter = new H3CellJdbcExporter(DatabaseConfig.getDataSource());
        exporter.ensureSchema();
    }

    @BeforeEach
    void cleanDatabase() {
        exporter.clearCells();
    }

    @AfterAll
    void tearDown() {
        DatabaseConfig.close();
    }

    @Test
    @DisplayName("Should export and reload H3 cells via pure JDBC")
    void testExportAndLoadCells() {
        List<H3Cell> cells = createSampleCells(100);
        int exported = exporter.exportCells("test_run", 10, cells);
        assertEquals(100, exported);
        assertEquals(100L, exporter.countCells());

        List<H3Cell> loaded = exporter.loadCells("test_run");
        assertEquals(100, loaded.size());
    }

    @Test
    @DisplayName("Should handle 10k H3 cell batch export via JDBC")
    void testBatchExport() {
        List<H3Cell> cells = createSampleCells(10_000);
        long start = System.currentTimeMillis();
        int exported = exporter.exportCells("large_run", 0, cells);
        long duration = System.currentTimeMillis() - start;

        assertEquals(10_000, exported);
        assertEquals(10_000L, exporter.countCells());
        assertTrue(duration < 30_000L, "10k JDBC batch export took " + duration + "ms");
    }

    @Test
    @DisplayName("Should list distinct exported runs")
    void testListRuns() {
        exporter.exportCells("run_a", 0, createSampleCells(10));
        exporter.exportCells("run_b", 5, createSampleCells(20));

        List<String> runs = exporter.listRuns();
        assertFalse(runs.isEmpty());
        assertTrue(runs.contains("run_a"));
        assertTrue(runs.contains("run_b"));
    }

    private List<H3Cell> createSampleCells(int count) {
        List<H3Cell> cells = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            H3Cell cell = new H3Cell(
                    613_000_000_000_000_000L + i,
                    48.0 + (i % 100) * 0.01,
                    2.0 + (i / 100) * 0.01);
            cell.setElevation(100.0 + (i % 50));
            cell.setTemperature(15.0);
            cell.setRainfall(800.0);
            cell.setBiome(Biome.PLAINS);
            cell.setPopulation(1000 + i);
            cell.setHumanPopulation(1000.0 + i);
            cells.add(cell);
        }
        return cells;
    }
}
