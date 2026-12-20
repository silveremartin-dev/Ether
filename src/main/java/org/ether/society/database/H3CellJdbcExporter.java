/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.database;

import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure JDBC batch exporter for {@link H3Cell} planetary datasets into PostgreSQL for downstream
 * statistical analysis (SQL, R, Python/Pandas).
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
public class H3CellJdbcExporter {
    private static final Logger logger = LoggerFactory.getLogger(H3CellJdbcExporter.class);
    private static final int BATCH_SIZE = 1000;

    private static final String DDL_CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS ether_h3_cells (" +
            "run_label VARCHAR(128) NOT NULL, " +
            "tick_index BIGINT NOT NULL, " +
            "h3_index BIGINT NOT NULL, " +
            "latitude DOUBLE PRECISION NOT NULL, " +
            "longitude DOUBLE PRECISION NOT NULL, " +
            "elevation DOUBLE PRECISION NOT NULL, " +
            "temperature DOUBLE PRECISION NOT NULL, " +
            "rainfall DOUBLE PRECISION NOT NULL, " +
            "biome VARCHAR(32) NOT NULL, " +
            "population INTEGER NOT NULL, " +
            "human_population DOUBLE PRECISION NOT NULL, " +
            "food_resource DOUBLE PRECISION NOT NULL, " +
            "water_resource DOUBLE PRECISION NOT NULL, " +
            "wood_resource DOUBLE PRECISION NOT NULL, " +
            "resource_capital DOUBLE PRECISION NOT NULL, " +
            "energy_fire DOUBLE PRECISION NOT NULL, " +
            "gini_index DOUBLE PRECISION NOT NULL, " +
            "PRIMARY KEY (run_label, tick_index, h3_index)" +
            ")";

    private static final String SQL_UPSERT =
            "INSERT INTO ether_h3_cells (" +
            "run_label, tick_index, h3_index, latitude, longitude, elevation, temperature, rainfall, " +
            "biome, population, human_population, food_resource, water_resource, wood_resource, " +
            "resource_capital, energy_fire, gini_index" +
            ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
            "ON CONFLICT (run_label, tick_index, h3_index) DO UPDATE SET " +
            "elevation = EXCLUDED.elevation, temperature = EXCLUDED.temperature, rainfall = EXCLUDED.rainfall, " +
            "biome = EXCLUDED.biome, population = EXCLUDED.population, human_population = EXCLUDED.human_population, " +
            "food_resource = EXCLUDED.food_resource, water_resource = EXCLUDED.water_resource, " +
            "wood_resource = EXCLUDED.wood_resource, resource_capital = EXCLUDED.resource_capital, " +
            "energy_fire = EXCLUDED.energy_fire, gini_index = EXCLUDED.gini_index";

    private final DataSource dataSource;
    private volatile boolean schemaInitialized;

    /**
     * Creates a pure-JDBC H3 cell exporter backed by the given {@link DataSource}.
     *
     * @param dataSource active JDBC data source, or {@code null} in offline mode
     */
    public H3CellJdbcExporter(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Ensures the {@code ether_h3_cells} analytical table exists in PostgreSQL.
     *
     * @return {@code true} if the schema is ready
     */
    public boolean ensureSchema() {
        if (dataSource == null) return false;
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(DDL_CREATE_TABLE);
            return true;
        } catch (SQLException e) {
            logger.error("Failed to initialize ether_h3_cells JDBC schema", e);
            return false;
        }
    }

    /**
     * Exports a list of {@link H3Cell} snapshots to PostgreSQL using batched JDBC upserts.
     *
     * @param runLabel simulation run identifier
     * @param tickIndex simulation tick index
     * @param cells H3 cells to export
     * @return number of exported rows
     */
    public int exportCells(String runLabel, long tickIndex, List<H3Cell> cells) {
        if (dataSource == null || cells == null || cells.isEmpty()) return 0;
        String safeRun = normalizeRunLabel(runLabel);
        if (!schemaInitialized) {
            synchronized (this) {
                if (!schemaInitialized) {
                    if (!ensureSchema()) return 0;
                    schemaInitialized = true;
                }
            }
        }

        int exported = 0;
        try (Connection conn = dataSource.getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(SQL_UPSERT)) {
                int inBatch = 0;
                for (H3Cell cell : cells) {
                    if (cell == null) continue;
                    ps.setString(1, safeRun);
                    ps.setLong(2, tickIndex);
                    ps.setLong(3, cell.getH3Index() != null ? cell.getH3Index() : 0L);
                    ps.setDouble(4, safeDouble(cell.getLatitude()));
                    ps.setDouble(5, safeDouble(cell.getLongitude()));
                    ps.setDouble(6, safeDouble(cell.getElevation()));
                    ps.setDouble(7, safeDouble(cell.getTemperature()));
                    ps.setDouble(8, safeDouble(cell.getRainfall()));
                    ps.setString(9, cell.getBiome() != null ? cell.getBiome().name() : Biome.OCEAN.name());
                    ps.setInt(10, cell.getPopulation() != null ? cell.getPopulation() : 0);
                    ps.setDouble(11, safeDouble(cell.getHumanPopulation()));
                    ps.setDouble(12, safeDouble(cell.getFoodResource()));
                    ps.setDouble(13, safeDouble(cell.getWaterResource()));
                    ps.setDouble(14, safeDouble(cell.getWoodResource()));
                    ps.setDouble(15, safeDouble(cell.getResourceCapital()));
                    ps.setDouble(16, safeDouble(cell.getEnergyFire()));
                    ps.setDouble(17, safeDouble(cell.getGiniIndex()));
                    ps.addBatch();
                    inBatch++;
                    exported++;
                    if (inBatch >= BATCH_SIZE) {
                        ps.executeBatch();
                        inBatch = 0;
                    }
                }
                if (inBatch > 0) {
                    ps.executeBatch();
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prevAutoCommit);
            }
        } catch (SQLException e) {
            logger.error("Failed to export {} H3 cells via JDBC for run '{}'", cells.size(), safeRun, e);
            return 0;
        }
        return exported;
    }

    /**
     * Loads exported {@link H3Cell} rows for a specific run label.
     *
     * @param runLabel simulation run identifier
     * @return list of reconstructed {@link H3Cell} instances
     */
    public List<H3Cell> loadCells(String runLabel) {
        if (dataSource == null) return Collections.emptyList();
        String safeRun = normalizeRunLabel(runLabel);
        String sql = "SELECT h3_index, latitude, longitude, elevation, temperature, rainfall, biome, " +
                "population, human_population, food_resource, water_resource, wood_resource, " +
                "resource_capital, energy_fire, gini_index FROM ether_h3_cells " +
                "WHERE run_label = ? AND tick_index = (SELECT MAX(tick_index) FROM ether_h3_cells WHERE run_label = ?)";
        List<H3Cell> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, safeRun);
            ps.setString(2, safeRun);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Biome biome;
                    String biomeStr = rs.getString(7);
                    try {
                        biome = biomeStr != null ? Biome.valueOf(biomeStr) : Biome.OCEAN;
                    } catch (IllegalArgumentException ex) {
                        biome = Biome.OCEAN;
                    }
                    H3Cell cell = new H3Cell(rs.getLong(1), rs.getDouble(2), rs.getDouble(3));
                    cell.setElevation(rs.getDouble(4));
                    cell.setTemperature(rs.getDouble(5));
                    cell.setRainfall(rs.getDouble(6));
                    cell.setBiome(biome);
                    cell.setPopulation(rs.getInt(8));
                    cell.setHumanPopulation(rs.getDouble(9));
                    cell.setFoodResource(rs.getDouble(10));
                    cell.setWaterResource(rs.getDouble(11));
                    cell.setWoodResource(rs.getDouble(12));
                    cell.setResourceCapital(rs.getDouble(13));
                    cell.setEnergyFire(rs.getDouble(14));
                    cell.setGiniIndex(rs.getDouble(15));
                    result.add(cell);
                }
            }
        } catch (SQLException e) {
            logger.error("Failed to load H3 cells for run '{}'", runLabel, e);
        }
        return result;
    }

    /**
     * Lists distinct exported run labels present in {@code ether_h3_cells}.
     *
     * @return list of run labels
     */
    public List<String> listRuns() {
        if (dataSource == null) return Collections.emptyList();
        List<String> runs = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT DISTINCT run_label FROM ether_h3_cells ORDER BY run_label")) {
            while (rs.next()) {
                runs.add(rs.getString(1));
            }
        } catch (SQLException e) {
            logger.error("Failed to list exported JDBC runs", e);
        }
        return runs;
    }

    /**
     * Counts total exported rows in {@code ether_h3_cells}.
     *
     * @return total row count
     */
    public long countCells() {
        if (dataSource == null) return 0L;
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM ether_h3_cells")) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException e) {
            logger.error("Failed to count ether_h3_cells rows", e);
            return 0L;
        }
    }

    /**
     * Truncates all exported rows from {@code ether_h3_cells}.
     */
    public void clearCells() {
        if (dataSource == null) return;
        if (!ensureSchema()) return;
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("DELETE FROM ether_h3_cells");
        } catch (SQLException e) {
            logger.error("Failed to clear ether_h3_cells table", e);
        }
    }

    private static String normalizeRunLabel(String runLabel) {
        String safe = (runLabel == null || runLabel.isBlank()) ? "default" : runLabel.trim();
        return safe.length() > 128 ? safe.substring(0, 128) : safe;
    }

    private static double safeDouble(Double value) {
        return value != null && Double.isFinite(value) ? value : 0.0;
    }
}
