/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvère Martin-Michiellot
 */
package org.ether.society.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Centralized Path Configuration Manager for Ether.
 *
 * Implements 12-Factor App principles: all directory paths are configurable
 * via environment variables with intelligent fallback defaults suited for both
 * local desktop execution (with user home storage) and Docker container execution
 * (with mounted volume storage).
 *
 * Environment variables:
 * - ETHER_DATA_DIR         : Read-only factory data (presets, maps, events, history)
 * - ETHER_SAVES_DIR        : Mutable simulation save files and cluster snapshots
 * - ETHER_LOGS_DIR         : Mutable runtime logs
 * - ETHER_USER_PRESETS_DIR : Mutable user-created custom presets and scenarios
 * - ETHER_CACHE_DIR        : Ephemeral tile and network caches
 */
public final class EtherPaths {
    private static final Logger logger = LoggerFactory.getLogger(EtherPaths.class);

    // Environment variable names
    /** Internal state: env data dir (String). */
    public static final String ENV_DATA_DIR = "ETHER_DATA_DIR";
    /** Internal state: env saves dir (String). */
    public static final String ENV_SAVES_DIR = "ETHER_SAVES_DIR";
    /** Internal state: env logs dir (String). */
    public static final String ENV_LOGS_DIR = "ETHER_LOGS_DIR";
    /** Internal state: env user presets dir (String). */
    public static final String ENV_USER_PRESETS_DIR = "ETHER_USER_PRESETS_DIR";
    /** Internal state: env cache dir (String). */
    public static final String ENV_CACHE_DIR = "ETHER_CACHE_DIR";

    private static Path dataDir;
    private static Path savesDir;
    private static Path logsDir;
    private static Path userPresetsDir;
    private static Path cacheDir;

    static {
        initPaths();
    }

    private EtherPaths() {
        // Utility class
    }

    /**
     * Initializes all paths from environment variables or sensible defaults.
     */
    public static synchronized void initPaths() {
        // 1. Data directory (Factory maps, presets, events)
        String envData = System.getenv(ENV_DATA_DIR);
        if (envData != null && !envData.isBlank()) {
            dataDir = Paths.get(envData).toAbsolutePath().normalize();
        } else {
            // Check if local ./data exists, otherwise fallback to project root data
            Path localData = Paths.get("data").toAbsolutePath().normalize();
            dataDir = localData;
        }

        // 2. Saves directory (Persistent simulation saves)
        String envSaves = System.getenv(ENV_SAVES_DIR);
        if (envSaves != null && !envSaves.isBlank()) {
            savesDir = Paths.get(envSaves).toAbsolutePath().normalize();
        } else {
            // Default: project ./saves directory for convenience and Docker compatibility
            savesDir = Paths.get("saves").toAbsolutePath().normalize();
        }

        // 3. Logs directory
        String envLogs = System.getenv(ENV_LOGS_DIR);
        if (envLogs != null && !envLogs.isBlank()) {
            logsDir = Paths.get(envLogs).toAbsolutePath().normalize();
        } else {
            logsDir = Paths.get("logs").toAbsolutePath().normalize();
        }

        // 4. User presets directory (User custom scenarios and planet presets)
        String envUserPresets = System.getenv(ENV_USER_PRESETS_DIR);
        if (envUserPresets != null && !envUserPresets.isBlank()) {
            userPresetsDir = Paths.get(envUserPresets).toAbsolutePath().normalize();
        } else {
            String userHome = System.getProperty("user.home", ".");
            userPresetsDir = Paths.get(userHome, ".ether_society", "user_presets").toAbsolutePath().normalize();
        }

        // 5. Ephemeral cache directory
        String envCache = System.getenv(ENV_CACHE_DIR);
        if (envCache != null && !envCache.isBlank()) {
            cacheDir = Paths.get(envCache).toAbsolutePath().normalize();
        } else {
            Path localDataCache = Paths.get("data", "cache").toAbsolutePath().normalize();
            if (Files.exists(localDataCache) || Files.exists(Paths.get("data"))) {
                cacheDir = localDataCache;
            } else {
                String userHome = System.getProperty("user.home", ".");
                cacheDir = Paths.get(userHome, ".ether_society", "cache").toAbsolutePath().normalize();
            }
        }

        ensureDirectories();
    }

    private static void ensureDirectories() {
        createDirSafely(dataDir, "Data");
        createDirSafely(savesDir, "Saves");
        createDirSafely(logsDir, "Logs");
        createDirSafely(userPresetsDir, "User Presets");
        createDirSafely(cacheDir, "Cache");

        // Ensure preset sub-directories exist in data directory
        createDirSafely(getPresetsPlanetsDir(), "Presets - Planets");
        createDirSafely(getPresetsEcologyDir(), "Presets - Ecology");
        createDirSafely(getPresetsScenariosDir(), "Presets - Scenarios");
        createDirSafely(getPresetsTaxaDir(), "Presets - Taxa");
        createDirSafely(getUserPresetsTaxaDir(), "User Presets - Taxa");
        createDirSafely(getPluginsDir(), "User Plugins");

        // Ensure Earth planetary sub-directories exist
        createDirSafely(getEarthEventsDir(), "Earth - Events");
        createDirSafely(getEarthHistoryDir(), "Earth - History");
        createDirSafely(getEarthTreatiesDir(), "Earth - Treaties");
        createDirSafely(getEarthPaleoDir(), "Earth - Paleo");
        createDirSafely(getEarthLeadersDir(), "Earth - Leaders");
        createDirSafely(getEarthVariablesHistoricalDir(), "Earth - Variables Historical");
        createDirSafely(getEarthVariablesProjectionsDir(), "Earth - Variables Projections");
    }

    private static void createDirSafely(Path path, String name) {
        if (path == null) return;
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path);
            }
        } catch (IOException e) {
            logger.warn("Could not create directory for {}: {} ({})", name, path, e.getMessage());
        }
    }

    // -----------------------------------------------------------------------------

    /**
     * Get data dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getDataDir() {
        return dataDir;
    }

    /**
     * Get saves dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getSavesDir() {
        return savesDir;
    }

    /**
     * Get logs dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getLogsDir() {
        return logsDir;
    }

    /**
     * Get user presets dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getUserPresetsDir() {
        return userPresetsDir;
    }

    /**
     * Get cache dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getCacheDir() {
        return cacheDir;
    }

    // -----------------------------------------------------------------------------

    /**
     * Get presets dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getPresetsDir() {
        return dataDir.resolve("presets");
    }

    /**
     * Get presets planets dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getPresetsPlanetsDir() {
        return getPresetsDir().resolve("planets");
    }

    /**
     * Returns the factory directory containing one JSON file per biophysical taxon preset.
     *
     * @return path to {@code data/presets/taxa}
     */
    public static Path getPresetsTaxaDir() {
        return getPresetsDir().resolve("taxa");
    }

    /**
     * Returns the user drop-in directory for custom JSON taxon profiles.
     *
     * @return path to {@code <user_presets>/taxa}
     */
    public static Path getUserPresetsTaxaDir() {
        return userPresetsDir.resolve("taxa");
    }

    /**
     * Returns the user drop-in directory for custom Java {@code SimulationEngineModule} plugin JARs.
     *
     * @return path to {@code <user_presets>/../plugins}
     */
    public static Path getPluginsDir() {
        Path parent = userPresetsDir.getParent();
        return (parent != null ? parent : userPresetsDir).resolve("plugins");
    }

    /**
     * Get presets ecology dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getPresetsEcologyDir() {
        return getPresetsDir().resolve("ecology");
    }

    /**
     * Get presets scenarios dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getPresetsScenariosDir() {
        return getPresetsDir().resolve("scenarios");
    }

    /**
     * Get presets leaders dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getPresetsLeadersDir() {
        return getEarthLeadersDir();
    }

    // -----------------------------------------------------------------------------

    /**
     * Retrieves the root directory for planetary simulation data ({@code data/maps/ether/}).
     *
     * @return absolute path to data/maps/ether/
     */
    public static Path getEtherDir() {
        return getMapsDir().resolve("ether");
    }

    /**
     * Retrieves the root directory for Earth-specific simulation data ({@code data/maps/ether/earth/}).
     *
     * @return absolute path to data/maps/ether/earth/
     */
    public static Path getEarthDir() {
        return getEtherDir().resolve("earth");
    }

    /**
     * Retrieves the central history root directory ({@code data/history/}).
     *
     * @return absolute path to data/history/
     */
    public static Path getHistoryDir() {
        return getDataDir().resolve("history");
    }

    /**
     * Retrieves the Earth historical root directory ({@code data/history/ether/earth/}).
     *
     * @return absolute path to data/history/ether/earth/
     */
    public static Path getEarthHistoryDir() {
        return getHistoryDir().resolve("ether").resolve("earth");
    }

    /**
     * Retrieves the Earth historical events directory ({@code data/history/ether/earth/events/}).
     *
     * @return absolute path to data/history/ether/earth/events/
     */
    public static Path getEarthEventsDir() {
        return getEarthHistoryDir().resolve("events");
    }

    /**
     * Retrieves the Earth historical geopolitical treaties directory ({@code data/history/ether/earth/treaties/}).
     *
     * @return absolute path to data/history/ether/earth/treaties/
     */
    public static Path getEarthTreatiesDir() {
        return getEarthHistoryDir().resolve("treaties");
    }

    /**
     * Retrieves the Earth paleogeography and archaeological directory ({@code data/history/ether/earth/paleo/}).
     *
     * @return absolute path to data/history/ether/earth/paleo/
     */
    public static Path getEarthPaleoDir() {
        return getEarthHistoryDir().resolve("paleo");
    }

    /**
     * Retrieves the Earth historical leaders directory ({@code data/history/ether/earth/leaders/}).
     *
     * @return absolute path to data/history/ether/earth/leaders/
     */
    public static Path getEarthLeadersDir() {
        return getEarthHistoryDir().resolve("leaders");
    }

    /**
     * Retrieves the central 1D variables root directory ({@code data/variables/}).
     *
     * @return absolute path to data/variables/
     */
    public static Path getVariablesDir() {
        return dataDir.resolve("variables");
    }

    /**
     * Retrieves the Earth 1D variables root directory ({@code data/variables/}).
     *
     * @return absolute path to data/variables/
     */
    public static Path getEarthVariablesDir() {
        return getVariablesDir();
    }

    /**
     * Retrieves the Earth 1D historical variables directory ({@code data/variables/historical/}).
     *
     * @return absolute path to data/variables/historical/
     */
    public static Path getEarthVariablesHistoricalDir() {
        return getVariablesDir().resolve("historical");
    }

    /**
     * Retrieves the Earth 1D projection variables directory ({@code data/variables/projections/}).
     *
     * @return absolute path to data/variables/projections/
     */
    public static Path getEarthVariablesProjectionsDir() {
        return getVariablesDir().resolve("projections");
    }

    // -----------------------------------------------------------------------------

    /**
     * Get engines compiled dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getEnginesCompiledDir() {
        return savesDir.resolve(Paths.get("engines", "compiled"));
    }

    /**
     * Get cluster snapshots dir.
     *
     * @return the resulting computation or state reference
     */
    public static Path getClusterSnapshotsDir() {
        return savesDir.resolve("cluster_snapshots");
    }

    // -----------------------------------------------------------------------------

    /**
     * Retrieves the root directory for external empirical data sources ({@code data/sources/}).
     *
     * @return absolute normalized path to the sources directory
     */
    public static Path getSourcesDir() {
        return dataDir.resolve("sources");
    }

    /**
     * Retrieves the root directory for standardized planetary map tensors ({@code data/maps/}).
     *
     * @return absolute normalized path to the maps directory
     */
    public static Path getMapsDir() {
        return dataDir.resolve("maps");
    }

    /**
     * Resolves an empirical source file from the dedicated sources directory ({@code data/sources/<subpath>}).
     *
     * @param subpath relative subpath under sources (e.g. "worldclim/bio_10m/wc2.1_10m_bio_1.tif")
     * @return resolved {@link File} handle targeting the file in data/sources/
     */
    public static File resolveSourceFile(String subpath) {
        if (subpath == null || subpath.isBlank()) {
            throw new IllegalArgumentException("Source subpath cannot be null or blank");
        }
        Path base = getSourcesDir().toAbsolutePath().normalize();
        Path target = base.resolve(subpath).normalize();
        if (!target.startsWith(base)) {
            throw new SecurityException("Path traversal detected in resolveSourceFile: " + subpath);
        }
        return target.toFile();
    }

    /**
     * Retrieves the root directory for comparative analysis exports (reports, CSV telemetry, cartography ZIPs).
     * Automatically creates the directory if it does not yet exist.
     *
     * @return normalized path to the exports directory
     */
    public static Path getExportsDir() {
        Path p = Paths.get("exports");
        try {
            if (!Files.exists(p)) {
                Files.createDirectories(p);
            }
        } catch (IOException ignored) { org.slf4j.LoggerFactory.getLogger(EtherPaths.class).debug("Non-fatal condition in EtherPaths: {}", ignored.getMessage()); }
        return p;
    }

    /**
     * Sanitizes a user-provided or network-provided file name to prevent directory traversal (CWE-22).
     * Replaces any path separators, parent traversal sequences ({@code ..}), or illegal filesystem characters.
     *
     * @param fileName raw file name or scenario identifier
     * @return sanitized base file name safe for filesystem operations
     */
    private static final java.util.regex.Pattern SANITIZE_CONTROL_PATTERN = java.util.regex.Pattern.compile("[\\\\/\\r\\n\\t\\u0000]");
    private static final java.util.regex.Pattern SANITIZE_DOTS_PATTERN = java.util.regex.Pattern.compile("\\.{2,}");
    private static final java.util.regex.Pattern SANITIZE_CHARS_PATTERN = java.util.regex.Pattern.compile("[^a-zA-Z0-9._\\-\\s]");

    public static String sanitizeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "unnamed";
        }
        // Strip path traversal sequences and illegal characters
        String safe = SANITIZE_CONTROL_PATTERN.matcher(fileName).replaceAll("_");
        safe = SANITIZE_DOTS_PATTERN.matcher(safe).replaceAll("_");
        safe = SANITIZE_CHARS_PATTERN.matcher(safe).replaceAll("_").trim();
        return safe.isEmpty() ? "unnamed" : safe;
    }

    /**
     * Safely resolves a child path within a parent directory, enforcing that the resolved path
     * strictly resides within the parent directory hierarchy (preventing directory traversal attacks).
     *
     * @param parentDirectory trusted parent directory
     * @param childRelativePath untrusted relative child path
     * @return normalized resolved path strictly located within {@code parentDirectory}
     * @throws SecurityException if the resolved path escapes the parent directory boundary
     */
    public static Path resolveSafeChildPath(Path parentDirectory, String childRelativePath) {
        if (parentDirectory == null) {
            throw new IllegalArgumentException("Parent directory cannot be null");
        }
        String cleanName = sanitizeFileName(childRelativePath);
        if (".".equals(cleanName) || "..".equals(cleanName)) {
            throw new SecurityException("Invalid child path targeting parent directory: " + childRelativePath);
        }
        Path normalizedParent = parentDirectory.toAbsolutePath().normalize();
        Path resolved = normalizedParent.resolve(cleanName).normalize();
        if (!resolved.startsWith(normalizedParent) || resolved.equals(normalizedParent)) {
            throw new SecurityException("Potential directory traversal attack detected: " + childRelativePath);
        }
        return resolved;
    }
}

