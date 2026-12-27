package org.ether.society.analytics;

import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.telemetry.TelemetryEvaluationResult;
import org.ether.society.database.H3Cell;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.stream.Collectors;

/**
 * <h1>History Manager</h1>
 * <p>
 * Provides statistical analytics, empirical validation harnesses, and parameter calibration kernels.<br>
 * Manages full-world state replay snapshots with direct-to-disk streaming, bounded LRU in-memory caching,
 * on-the-fly fast-forward/rewind restoration, and explicit purge capabilities to eliminate OutOfMemory
 * heap saturation during multi-millennial simulations.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see VirtualSnapshotNavigableMap
 */
public class SimulationHistoryCoordinator {
    private static final Logger logger = LoggerFactory.getLogger(SimulationHistoryCoordinator.class);

    private final SimulationHistory history = new SimulationHistory();

    /** Unified snapshot scheduling policy governing GUI and headless runs */
    private org.ether.society.config.SnapshotPolicy snapshotPolicy = org.ether.society.config.SnapshotPolicy.autoSqrt();

    /** Resolved snapshot retention cap computed from {@link #snapshotPolicy} */
    private int resolvedSnapshotCap = 64;

    /** Maximum full-world snapshots kept simultaneously in JVM heap RAM (LRU eviction) */
    private int maxRamCacheSnapshots = 2;

    /** Isolated per-instance directory for compressed .bin.gz snapshots (prevents parallel batch collisions) */
    private static final java.util.concurrent.atomic.AtomicLong INSTANCE_SEQ = new java.util.concurrent.atomic.AtomicLong(0);
    private Path snapshotsDiskDir = Paths.get("saves/runtime_snapshots/run_" + INSTANCE_SEQ.incrementAndGet()).toAbsolutePath();
    private final java.util.concurrent.atomic.AtomicLong resetGeneration = new java.util.concurrent.atomic.AtomicLong(0);

    /** In-memory LRU cache: tickIndex -> List<H3Cell> */
    private final Map<Long, List<H3Cell>> ramSnapshotCache = Collections.synchronizedMap(
            new LinkedHashMap<Long, List<H3Cell>>(8, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, List<H3Cell>> eldest) {
                    return size() > maxRamCacheSnapshots;
                }
            }
    );

    /** Persistent on-disk index: tickIndex -> Path to canonical ETHR .bin.gz file */
    private final NavigableMap<Long, Path> diskSnapshotIndex = new ConcurrentSkipListMap<>();

    /** Cached static cell geometry template for projecting decoded ETHR WorldBuffer snapshots into H3Cell views */
    private volatile List<H3Cell> topologyTemplate;

    /** Virtual NavigableMap facade exposing on-demand cached snapshots */
    private final NavigableMap<Long, List<H3Cell>> virtualWorldSnapshots = new VirtualSnapshotNavigableMap(this);

    /** Planned total ticks for the active simulation run (0 = unbounded / interactive UI) */
    private long plannedTotalTicks = 0;

    /** Custom snapshot interval in ticks (0 = calculate from plannedTotalTicks / maxSnapshots) */
    private long snapshotIntervalTicks = 0;

    /** Background worker thread pool for non-blocking asynchronous disk serialization */
    private final java.util.concurrent.ExecutorService asyncDiskWriter = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Ether-Snapshot-Writer");
        t.setDaemon(true);
        return t;
    });

    /** Always-on lossless tick-by-tick scalar telemetry disk stream (zero RAM accumulation) */
    private volatile FullTelemetryStreamWriter fullTelemetryWriter;

    /**
     * Constructs a new {@link SimulationHistoryCoordinator} and initializes the snapshot storage directory.
     */
    public SimulationHistoryCoordinator() {
        ensureSnapshotDirectory();
    }

    private void ensureSnapshotDirectory() {
        try {
            if (!Files.exists(snapshotsDiskDir)) {
                Files.createDirectories(snapshotsDiskDir);
            }
        } catch (IOException e) {
            logger.warn("Could not create snapshots disk directory {}: {}", snapshotsDiskDir, e.getMessage());
        }
    }

    /**
     * Configures target snapshot cadence from the unified {@link org.ether.society.config.SnapshotPolicy}.
     *
     * @param policy     snapshot scheduling policy (defaults to {@code AUTO_SQRT} if null)
     * @param totalTicks planned total ticks ($\le 0$ for unbounded interactive sessions)
     * @param cellCount  number of H3 cells in the active grid
     */
    public synchronized void configureSnapshotPolicy(org.ether.society.config.SnapshotPolicy policy, long totalTicks, int cellCount) {
        this.snapshotPolicy = (policy != null) ? policy : org.ether.society.config.SnapshotPolicy.autoSqrt();
        this.plannedTotalTicks = Math.max(0L, totalTicks);
        this.resolvedSnapshotCap = Math.max(2, this.snapshotPolicy.resolveTargetSnapshotCount(this.plannedTotalTicks, cellCount));
        this.snapshotIntervalTicks = this.snapshotPolicy.resolveIntervalTicks(this.plannedTotalTicks, cellCount);
        logger.info("Snapshot Policy Configured: {} | interval = {} ticks (planned ticks = {}, target cap = {})",
                this.snapshotPolicy, this.snapshotIntervalTicks, this.plannedTotalTicks, this.resolvedSnapshotCap);
    }

    /**
     * Returns the active unified {@link org.ether.society.config.SnapshotPolicy}.
     *
     * @return active snapshot scheduling policy
     */
    public org.ether.society.config.SnapshotPolicy getSnapshotPolicy() {
        return snapshotPolicy;
    }

    /**
     * Determines whether a world snapshot should be captured at the given tick.
     *
     * @param tickIndex current tick
     * @param isFinal whether this is the final tick of the simulation
     * @param yearChanged whether the simulation calendar crossed a new year during this tick
     * @return true if snapshot should be captured
     */
    public boolean shouldCaptureWorldSnapshot(long tickIndex, boolean isFinal, boolean yearChanged) {
        if (tickIndex == 0 || isFinal) {
            return true;
        }
        if (snapshotIntervalTicks > 0) {
            return (tickIndex % snapshotIntervalTicks == 0);
        }
        // Fallback for unbounded interactive mode: capture on each discrete calendar year crossing
        return yearChanged;
    }

    /**
     * Sets the custom storage directory for disk-streamed snapshots.
     *
     * @param dir Path to the target directory
     */
    public synchronized void setSnapshotsDiskDir(Path dir) {
        if (dir != null) {
            this.snapshotsDiskDir = dir.toAbsolutePath();
            ensureSnapshotDirectory();
            closeFullTelemetryWriter();
        }
    }

    /** @return path to the always-on lossless tick-by-tick {@code telemetry_full.csv.gz} stream */
    public Path getFullTelemetryPath() {
        return snapshotsDiskDir.resolve("telemetry_full.csv.gz");
    }

    private void streamFullTelemetryAsync(H3SimulationEngine engine, HistorySnapshot snapshot) {
        if (engine == null || snapshot == null || asyncDiskWriter.isShutdown()) {
            return;
        }
        final long tick = engine.getTickCounter();
        final int day = engine.getTimeManager().getCurrentDay();
        final double dtDays = engine.getTimeManager().getTimeStep().dtDays();
        final long gen = resetGeneration.get();
        asyncDiskWriter.submit(() -> {
            if (resetGeneration.get() != gen) {
                return;
            }
            FullTelemetryStreamWriter w = fullTelemetryWriter;
            if (w == null) {
                synchronized (SimulationHistoryCoordinator.this) {
                    if (fullTelemetryWriter == null) {
                        fullTelemetryWriter = new FullTelemetryStreamWriter(getFullTelemetryPath());
                    }
                    w = fullTelemetryWriter;
                }
            }
            w.appendRow(tick, day, dtDays, snapshot);
        });
    }

    private synchronized void closeFullTelemetryWriter() {
        if (fullTelemetryWriter != null) {
            fullTelemetryWriter.close();
            fullTelemetryWriter = null;
        }
    }

    /**
     * Gets the snapshot storage directory.
     *
     * @return Path to the snapshot directory
     */
    public Path getSnapshotsDiskDir() {
        return snapshotsDiskDir;
    }

    /**
     * Gets the maximum number of live snapshots retained in JVM heap RAM.
     *
     * @return cache capacity in snapshots
     */
    public int getMaxRamCacheSnapshots() {
        return maxRamCacheSnapshots;
    }

    /**
     * Sets the maximum number of live snapshots retained in JVM heap RAM.
     *
     * @param maxRamCacheSnapshots cache capacity (minimum 1)
     */
    public synchronized void setMaxRamCacheSnapshots(int maxRamCacheSnapshots) {
        this.maxRamCacheSnapshots = Math.max(1, maxRamCacheSnapshots);
    }

    /**
     * Explicitly purges all live snapshot objects from JVM RAM cache.
     * All snapshots remain fully accessible and will be restored on-the-fly from disk upon request.
     */
    public synchronized void purgeMemoryCache() {
        int cleared = ramSnapshotCache.size();
        ramSnapshotCache.clear();
        logger.info("⚡ Snapshot RAM cache purged: {} entries evicted from heap. Retained {} snapshots on disk at: {}",
                cleared, diskSnapshotIndex.size(), snapshotsDiskDir);
    }

    /**
     * Gets the simulation history series.
     *
     * @return the SimulationHistory instance
     */
    public SimulationHistory getHistory() {
        return history;
    }

    /**
     * Capture a scalar telemetry snapshot of the current engine state.
     *
     * @param engine the simulation engine
     */
    public void captureSnapshot(H3SimulationEngine engine) {
        if (engine == null) return;
        int year = engine.getTimeManager().getCurrentYear();
        int month = engine.getTimeManager().getCurrentMonth();

        long totalPop = engine.getTotalPopulation(); double totalFood = engine.getTotalFood(); double totalWealth = engine.getBuiltCapitalTotal();
        double avgLifespan = engine.getCurrentLifeExpectancy(); double globalGini = engine.getCurrentGini(); double avgTech = engine.getAverageTechnology();
        double energyCaptured = engine.getEnergyCaptured(); double kardashevScale = engine.getKardashevScale(); double happinessIndex = engine.getHappinessIndex();
        double conflictLevel = engine.getConflictLevel(); double gdpTotal = engine.getCurrentGDP(); double divisionLabor = engine.getDivisionOfLaborIndex();
        double systemComplexity = engine.getSystemComplexityIndex(); double collectiveMemory = engine.getCollectiveMemoryStock(); double carbonFootprint = engine.getCarbonFootprint();
        double collapseVulnerability = engine.getCollapseVulnerability(); double tps = engine.getCurrentTPS(); double resourceDepletion = engine.getResourceDepletionRate();
        double naturalBiomass = engine.getTotalBiomassNatural(); double potableWater = engine.getPotableWaterTotal(); double fertilityRate = engine.getCurrentFertility();
        int cityStates = engine.getCityStatesCount(); double eliteOverproduction = engine.getEliteOverproductionIndex();

        TelemetryEvaluationResult cachedRes = engine.getCachedTelemetryResult();
        java.util.Map<String, Double> dynamicMetrics = (cachedRes != null && !cachedRes.isEmpty())
                ? new java.util.LinkedHashMap<>(cachedRes.getMetrics())
                : java.util.Collections.emptyMap();

        HistorySnapshot snap = new HistorySnapshot(
                year, month, totalPop, totalFood, totalWealth, avgLifespan, globalGini, avgTech,
                energyCaptured, kardashevScale, happinessIndex, conflictLevel, gdpTotal, divisionLabor,
                systemComplexity, collectiveMemory, carbonFootprint, collapseVulnerability, tps,
                resourceDepletion, naturalBiomass, potableWater, fertilityRate, cityStates, eliteOverproduction,
                dynamicMetrics
        );
        history.addSnapshot(snap);
        streamFullTelemetryAsync(engine, snap);
    }

    /**
     * Records a time-series snapshot directly from an already-evaluated {@link TelemetryEvaluationResult},
     * strictly evaluating zero additional engine getters for unsubscribed indicators.
     *
     * @param engine simulation engine supplying year/month clock and TPS
     * @param result pre-evaluated DAG telemetry result
     */
    public void captureSnapshot(H3SimulationEngine engine, TelemetryEvaluationResult result) {
        if (engine == null || result == null || result.isEmpty()) return;
        int year = engine.getTimeManager().getCurrentYear(), month = engine.getTimeManager().getCurrentMonth();
        Map<String, Double> m = result.getMetrics();

        long totalPop = m.containsKey("population") ? Math.round(m.get("population")) : result.getTotalPopulation();
        double totalFood = result.getTotalFood(), safePop = Math.max(1.0, (double) totalPop);
        double totalWealth = m.getOrDefault("builtCapital", result.getBuiltCapitalTotal());
        double avgLifespan = m.getOrDefault("lifeExpectancy", m.getOrDefault("lifeExpectancyAtBirth", (double) result.getLifeExpectancy()));
        double globalGini = m.getOrDefault("gini", m.getOrDefault("giniIndex", (double) result.getGini()));
        double avgTech = m.getOrDefault("avgTechLevel", m.getOrDefault("technology", result.getAvgTech()));
        double energyCaptured = m.getOrDefault("energyCaptured", result.getEnergyCapturedMw());
        double powerW = Math.max(80.0, (energyCaptured * 1.0e6) / safePop);
        double kardashevScale = m.containsKey("kardashevScale") ? m.get("kardashevScale") : CliodynamicFormulasRegistry.computeKardashevScale(powerW, totalPop);
        double potableWater = m.getOrDefault("potableWater", result.getPotableWater());
        double foodPerCapita = m.getOrDefault("foodPerCapita", totalFood / safePop);
        double happinessIndex = m.containsKey("happiness") ? m.get("happiness")
                : Math.clamp(Math.min(60.0, foodPerCapita * 30.0) + Math.min(40.0, (potableWater / safePop) * 2.0), 10.0, 100.0);
        double conflictLevel = m.containsKey("conflict") ? m.get("conflict") : engine.getConflictLevel();
        double gdpTotal = m.containsKey("gdp") ? m.get("gdp")
                : (m.containsKey("grossWorldProduct") ? m.get("grossWorldProduct") * 1.0e9
                : (result.getGdp() > 0.0f ? (double) result.getGdp() : CliodynamicFormulasRegistry.computeGrossWorldProduct(totalPop, avgTech) * 1.0e9));
        double divisionLabor = m.containsKey("divisionLabor") ? m.get("divisionLabor") : engine.getDivisionOfLaborIndex();
        double systemComplexity = m.containsKey("systemComplexity") ? m.get("systemComplexity") : engine.getSystemComplexityIndex();
        double collectiveMemory = m.containsKey("collectiveMemory") ? m.get("collectiveMemory") : engine.getCollectiveMemoryStock();
        double fossilFrac = (m.containsKey("fossilSharePrimaryEnergy") ? m.get("fossilSharePrimaryEnergy") : CliodynamicFormulasRegistry.computeFossilSharePrimaryEnergy(avgTech)) / 100.0;
        double carbonFootprint = m.containsKey("carbonFootprint") ? m.get("carbonFootprint") : Math.max(engine.getCarbonFootprint(), (energyCaptured * fossilFrac) / 1000.0);
        double psi = m.getOrDefault("politicalStressIndex", conflictLevel);
        double asab = m.containsKey("asabiyyah") ? m.get("asabiyyah") : m.getOrDefault("asabiyyahSocialCohesion", 0.70) * 100.0;
        double collapseVulnerability = m.containsKey("collapseRisk") ? m.get("collapseRisk")
                : m.getOrDefault("collapseVulnerability", Math.clamp(psi * 0.65 + (100.0 - asab) * 0.35, 0.0, 100.0));
        double resourceDepletion = m.getOrDefault("resourceDepletion", engine.getResourceDepletionRate());
        double naturalBiomass = m.getOrDefault("biomassNatural", result.getNaturalBiomass());
        double fertilityRate = m.getOrDefault("fertilityRate", (double) result.getFertility());
        int cityStates = m.containsKey("cityStates") ? (int) Math.round(m.get("cityStates")) : engine.getCityStatesCount();
        double eliteOverproduction = m.getOrDefault("eliteOverproduction", m.getOrDefault("eliteOverproductionIndex", 0.0));

        HistorySnapshot snap = new HistorySnapshot(
                year, month, totalPop, totalFood, totalWealth, avgLifespan, globalGini, avgTech,
                energyCaptured, kardashevScale, happinessIndex, conflictLevel, gdpTotal, divisionLabor,
                systemComplexity, collectiveMemory, carbonFootprint, collapseVulnerability, engine.getCurrentTPS(),
                resourceDepletion, naturalBiomass, potableWater, fertilityRate, cityStates, eliteOverproduction,
                m != null ? new java.util.LinkedHashMap<>(m) : java.util.Collections.emptyMap()
        );
        history.addSnapshot(snap);
        streamFullTelemetryAsync(engine, snap);
    }

    /**
     * Gets the resolved maximum number of snapshots retained in the persistent timeline index.
     *
     * @return resolved snapshot cap
     */
    public int getResolvedSnapshotCap() {
        return resolvedSnapshotCap;
    }

    /**
     * Checks if a snapshot exists for the given tick in either RAM cache or persistent disk index.
     *
     * @param tickIndex tick index to verify
     * @return true if snapshot exists
     */
    public boolean hasSnapshot(long tickIndex) {
        return ramSnapshotCache.containsKey(tickIndex) || diskSnapshotIndex.containsKey(tickIndex);
    }

    /**
     * Captures a world state snapshot:
     * - Immediate non-blocking RAM clone into bounded LRU rolling buffer.
     * - In planned batch runs or on disk intervals: offloads compression to background worker.
     * - In unbounded interactive mode: holds rolling buffer in memory and only persists to disk
     *   periodically or upon flush/shutdown, preventing unnecessary synchronous I/O churn.
     *
     * @param engine the simulation engine
     */
    public void captureWorldSnapshot(H3SimulationEngine engine) {
        if (engine.getCells() == null || engine.getCells().isEmpty()) return;
        long tickIndex = engine.getTickCounter();
        if (hasSnapshot(tickIndex)) {
            logger.debug("World snapshot for tick {} already captured. Skipping redundant capture.", tickIndex);
            return;
        }

        // 1. Non-blocking in-memory snapshot clone
        List<H3Cell> snapshot = engine.getCells().parallelStream()
                .map(H3Cell::snapshot)
                .collect(Collectors.toList());
        if (topologyTemplate == null || topologyTemplate.size() != snapshot.size()) {
            topologyTemplate = snapshot;
        }

        // 2. Put into LRU RAM cache (instantaneous, zero disk I/O)
        ramSnapshotCache.put(tickIndex, snapshot);

        // 3. Determine if this snapshot should be persisted to disk (single canonical ETHR WorldBufferWireCodec format)
        boolean shouldPersistToDisk = (plannedTotalTicks > 0)
                || (tickIndex == 0)
                || (snapshotIntervalTicks > 0 && tickIndex % snapshotIntervalTicks == 0)
                || (tickIndex % 240 == 0); // ~20 years in monthly ticks

        if (shouldPersistToDisk) {
            final long taskGen = resetGeneration.get();
            final org.ether.society.core.dod.WorldBuffer wb = engine.getWorldBuffer();
            final byte[] encodedWb;
            if (wb != null && wb.getCapacity() > 0) {
                encodedWb = org.ether.society.network.codec.WorldBufferWireCodec.encodeChunk(wb, 0, wb.getCapacity(), tickIndex);
            } else {
                org.ether.society.core.dod.WorldBuffer tmpWb = new org.ether.society.core.dod.WorldBuffer(snapshot.size());
                org.ether.society.data.DODDataGenerator.populateWorldBuffer(snapshot, tmpWb, false);
                encodedWb = org.ether.society.network.codec.WorldBufferWireCodec.encodeChunk(tmpWb, 0, snapshot.size(), tickIndex);
            }
            asyncDiskWriter.submit(() -> {
                if (resetGeneration.get() != taskGen) return;
                try {
                    ensureSnapshotDirectory();
                    Path snapFile = snapshotsDiskDir.resolve(String.format("snapshot_tick_%010d.bin.gz", tickIndex));
                    org.ether.society.persistence.SimulationSaveIOHelper.writeGzipBytes(snapFile, encodedWb);
                    if (resetGeneration.get() != taskGen) { Files.deleteIfExists(snapFile); return; }
                    diskSnapshotIndex.put(tickIndex, snapFile);

                    // Decimate timeline if exceeding resolved snapshot policy cap
                    synchronized (this) {
                        if (diskSnapshotIndex.size() > resolvedSnapshotCap) {
                            List<Long> keys = new ArrayList<>(diskSnapshotIndex.keySet());
                            int half = keys.size() / 2;
                            for (int i = 1; i < half; i += 2) {
                                deleteSnapshot(keys.get(i));
                            }
                            if (diskSnapshotIndex.size() > resolvedSnapshotCap) {
                                deleteSnapshot(diskSnapshotIndex.firstKey());
                            }
                        }
                    }
                } catch (Exception e) {
                    logger.warn("Failed to stream snapshot tick {} to disk asynchronously: {}", tickIndex, e.getMessage());
                }
            });
        }
    }

    /**
     * Flushes all pending asynchronous snapshot writes and waits for completion.
     */
    public void flushSnapshots() {
        try {
            java.util.concurrent.Future<?> barrier = asyncDiskWriter.submit(() -> {});
            barrier.get(15, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            logger.warn("Flush snapshots wait interrupted or timed out: {}", e.getMessage());
        }
    }

    synchronized void deleteSnapshot(long tick) {
        ramSnapshotCache.remove(tick);
        Path p = diskSnapshotIndex.remove(tick);
        if (p != null) {
            try {
                Files.deleteIfExists(p);
            } catch (Exception e) {
                logger.debug("Failed deleting snapshot file {}", p, e);
            }
        }
    }

    NavigableMap<Long, Path> getDiskSnapshotIndex() {
        return diskSnapshotIndex;
    }

    void putSnapshotSynchronously(Long key, List<H3Cell> value) {
        ramSnapshotCache.put(key, value);
        if (value != null && !value.isEmpty() && (topologyTemplate == null || topologyTemplate.size() != value.size())) {
            topologyTemplate = value;
        }
        try {
            ensureSnapshotDirectory();
            Path snapFile = snapshotsDiskDir.resolve(String.format("snapshot_tick_%010d.bin.gz", key));
            org.ether.society.core.dod.WorldBuffer tmpWb = new org.ether.society.core.dod.WorldBuffer(value.size());
            org.ether.society.data.DODDataGenerator.populateWorldBuffer(value, tmpWb, false);
            byte[] encoded = org.ether.society.network.codec.WorldBufferWireCodec.encodeChunk(tmpWb, 0, value.size(), key);
            org.ether.society.persistence.SimulationSaveIOHelper.writeGzipBytes(snapFile, encoded);
            diskSnapshotIndex.put(key, snapFile);
        } catch (Exception e) {
            logger.warn("Virtual map failed to write snapshot tick {}: {}", key, e.getMessage());
        }
    }

    /**
     * Restores a world snapshot for the given tick:
     * - Returns immediately if present in the LRU RAM cache.
     * - Decompresses and loads on-the-fly from disk if evicted from RAM (supports both canonical {@code ETHR}
     *   {@link org.ether.society.network.codec.WorldBufferWireCodec} snapshots and legacy {@code ETHT} archives).
     *
     * @param tickIndex the tick index
     * @return the list of H3Cells representing world state, or null if not found
     */
    public synchronized List<H3Cell> getWorldSnapshot(long tickIndex) {
        List<H3Cell> cached = ramSnapshotCache.get(tickIndex);
        if (cached != null) {
            return cached;
        }

        Path snapFile = diskSnapshotIndex.get(tickIndex);
        if (snapFile != null && Files.exists(snapFile)) {
            try {
                byte[] raw = org.ether.society.persistence.SimulationSaveIOHelper.readGzipBytes(snapFile);
                org.ether.society.core.dod.WorldBuffer wb = org.ether.society.network.codec.WorldBufferWireCodec.decodeNewBuffer(raw);
                List<H3Cell> loaded = projectWorldBufferToCells(wb);
                ramSnapshotCache.put(tickIndex, loaded);
                return loaded;
            } catch (Exception e) {
                logger.error("Failed to restore snapshot for tick {} from disk at {}: {}", tickIndex, snapFile, e.getMessage());
            }
        }
        return null;
    }

    private List<H3Cell> projectWorldBufferToCells(org.ether.society.core.dod.WorldBuffer wb) {
        int n = wb.getCapacity();
        List<H3Cell> tpl = topologyTemplate;
        List<H3Cell> projected = new ArrayList<>(n);
        if (tpl != null && tpl.size() == n) {
            for (int i = 0; i < n; i++) {
                projected.add(tpl.get(i).snapshot());
            }
        } else {
            long[] h3 = wb.getH3Indexes();
            for (int i = 0; i < n; i++) {
                H3Cell cell = new H3Cell();
                if (h3 != null && i < h3.length) {
                    cell.setH3Index(h3[i]);
                }
                projected.add(cell);
            }
        }
        org.ether.society.core.H3BufferSyncHelper.syncBufferToCells(wb, projected, null);
        return projected;
    }

    /**
     * Gets the virtual NavigableMap of all snapshots across the timeline.
     * Keys and entries are loaded on-the-fly without holding all snapshots in heap memory simultaneously.
     *
     * @return NavigableMap facade
     */
    public NavigableMap<Long, List<H3Cell>> getWorldSnapshots() {
        return virtualWorldSnapshots;
    }

    /** @return number of persisted snapshots on disk */
    public synchronized int getSnapshotCount() {
        return diskSnapshotIndex.size();
    }

    /** @return earliest recorded tick index or {@code null} */
    public synchronized Long getMinTick() { return diskSnapshotIndex.isEmpty() ? null : diskSnapshotIndex.firstKey(); }

    /** @return latest recorded tick index or {@code null} */
    public synchronized Long getMaxTick() { return diskSnapshotIndex.isEmpty() ? null : diskSnapshotIndex.lastKey(); }

    public synchronized Long getTickByIndex(int index) {
        if (diskSnapshotIndex.isEmpty() || index < 0 || index >= diskSnapshotIndex.size()) return null;
        int i = 0; for (Long tick : diskSnapshotIndex.keySet()) { if (i++ == index) return tick; } return null;
    }

    public synchronized List<H3Cell> getSnapshotByIndex(int index) {
        Long tick = getTickByIndex(index);
        return tick != null ? getWorldSnapshot(tick) : null;
    }

    public synchronized List<H3Cell> getNearestSnapshot(long targetTick) {
        if (diskSnapshotIndex.isEmpty()) return null;
        Long floor = diskSnapshotIndex.floorKey(targetTick);
        Long ceiling = diskSnapshotIndex.ceilingKey(targetTick);
        if (floor == null) return getWorldSnapshot(ceiling);
        if (ceiling == null) return getWorldSnapshot(floor);
        return getWorldSnapshot((targetTick - floor <= ceiling - targetTick) ? floor : ceiling);
    }

    public synchronized void truncateAfter(int year, int month, long tick) {
        history.truncateAfter(year, month);
        for (Long t : new ArrayList<>(diskSnapshotIndex.tailMap(tick, false).keySet())) {
            deleteSnapshot(t);
        }
    }

    /**
     * Returns the canonical {@code WorldBufferWireCodec} ({@code ETHR}) gzip snapshot file for {@code tickIndex}
     * if available on disk, enabling zero-reencode {@code O(1)} file copy during simulation save.
     *
     * @param tickIndex snapshot tick index
     * @return path to canonical {@code snapshot_tick_*.bin.gz} file, or {@code null} if unavailable
     */
    public Path getPreEncodedWorldBufferSnapshotPath(long tickIndex) {
        Path p = diskSnapshotIndex.get(tickIndex);
        return (p != null && Files.exists(p)) ? p : null;
    }

    /** Flushes pending asynchronous telemetry rows to disk without closing the stream. */
    public void flushFullTelemetry() {
        flushSnapshots();
        FullTelemetryStreamWriter w = fullTelemetryWriter;
        if (w != null) {
            w.flush();
        }
    }

    public void reset() {
        resetGeneration.incrementAndGet();
        flushSnapshots();
        synchronized (this) {
            closeFullTelemetryWriter();
            history.clear();
            ramSnapshotCache.clear();
            topologyTemplate = null;
            for (Path p : diskSnapshotIndex.values()) {
                try { Files.deleteIfExists(p); } catch (Exception e) { logger.debug("Failed deleting snapshot file {}", p, e); }
            }
            diskSnapshotIndex.clear();
        }
    }

    /** Flushes pending disk writes and shuts down the background snapshot writer thread. */
    public void shutdown() {
        resetGeneration.incrementAndGet();
        flushSnapshots();
        closeFullTelemetryWriter();
        asyncDiskWriter.shutdownNow();
    }
}
