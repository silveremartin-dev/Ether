/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Pure JDBC database configuration and HikariCP connection pool for optional PostgreSQL statistical exports.
 *
 * <p>Automatically latches offline mode on the first unreachable PostgreSQL probe so local standalone
 * simulations incur zero repeated connection timeout overhead.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
public final class DatabaseConfig {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseConfig.class);
    private static HikariDataSource dataSource;
    private static volatile boolean offlineModeDetected = false;

    private DatabaseConfig() {
        // Static JDBC configuration holder
    }

    /**
     * Gets or lazily initializes the HikariCP JDBC {@link DataSource}.
     *
     * @return active {@link DataSource}, or {@code null} when PostgreSQL is unavailable (offline mode)
     */
    public static synchronized DataSource getDataSource() {
        if (offlineModeDetected) {
            return null;
        }
        if (dataSource == null || dataSource.isClosed()) {
            dataSource = createDataSource();
            if (dataSource == null) {
                offlineModeDetected = true;
            }
        }
        return dataSource;
    }

    /**
     * Opens a JDBC {@link Connection} from the pool.
     *
     * @return live JDBC connection, or {@code null} when running offline
     * @throws SQLException if acquiring a pooled connection fails
     */
    public static Connection getConnection() throws SQLException {
        DataSource ds = getDataSource();
        return ds != null ? ds.getConnection() : null;
    }

    /**
     * Resets the latched offline database flag so the next call re-probes PostgreSQL availability.
     */
    public static synchronized void resetOfflineMode() {
        offlineModeDetected = false;
    }

    private static HikariDataSource createDataSource() {
        String envUrl = System.getenv("DB_URL");
        String dbUrl = (envUrl != null && !envUrl.isBlank()) ? envUrl : "jdbc:postgresql://localhost:54320/ether_simulation";
        String dbUser = System.getenv().getOrDefault("DB_USER", "ether");
        String envPass = System.getenv("DB_PASSWORD");
        String dbPass = (envPass != null) ? envPass : (envUrl == null || envUrl.isBlank() ? "dev_password" : "");

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(dbUrl);
        config.setUsername(dbUser);
        config.setPassword(dbPass);
        config.setDriverClassName("org.postgresql.Driver");
        config.setMinimumIdle(1);
        config.setMaximumPoolSize(5);
        config.setIdleTimeout(30_000L);
        config.setConnectionTimeout(2_000L);
        config.setInitializationFailTimeout(1_000L);
        config.setPoolName("ether-jdbc-export-pool");

        try {
            HikariDataSource ds = new HikariDataSource(config);
            logger.info("PostgreSQL JDBC export pool initialized at {}", dbUrl);
            return ds;
        } catch (Exception e) {
            logger.info("Database offline mode active: PostgreSQL not reachable at {} ({})", dbUrl, e.getMessage());
            return null;
        }
    }

    /**
     * Checks whether the optional PostgreSQL JDBC export target is reachable.
     *
     * @return {@code true} if an active JDBC pool is open
     */
    public static boolean isDatabaseAvailable() {
        DataSource ds = getDataSource();
        return ds instanceof HikariDataSource hds && !hds.isClosed();
    }

    /**
     * Closes the HikariCP connection pool cleanly.
     */
    public static synchronized void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            logger.info("Closing PostgreSQL JDBC export pool...");
            dataSource.close();
        }
        dataSource = null;
    }
}
