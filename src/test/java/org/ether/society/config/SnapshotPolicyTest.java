/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.config;

import org.ether.society.cli.HeadlessCliOptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the unified {@link SnapshotPolicy} across GUI, Headless, and CLI modes.
 */
public class SnapshotPolicyTest {

    @Test
    @DisplayName("AUTO_SQRT scales proportionally to sqrt(totalTicks) and respects disk budget")
    public void testAutoSqrtScalingAndDiskCap() {
        SnapshotPolicy policy = SnapshotPolicy.autoSqrt();

        // 1 year monthly (12 ticks) -> round(sqrt(12)) = 3 snapshots
        assertEquals(3, policy.resolveTargetSnapshotCount(12, 2000));
        assertEquals(4, policy.resolveIntervalTicks(12, 2000));

        // 20 years monthly (244 ticks) -> round(sqrt(244)) = 16 snapshots
        assertEquals(16, policy.resolveTargetSnapshotCount(244, 2000));

        // 200 years monthly (2,435 ticks), regional (1,724 cells) -> round(sqrt(2435)) = 49 snapshots
        assertEquals(49, policy.resolveTargetSnapshotCount(2435, 1724));

        // 1,000 years weekly (52,178 ticks), global Res 4 (288,122 cells -> ~10 MB/snap):
        // sqrt(52178) = 228, but 500 MB disk cap limits to ~52 snapshots!
        int globalCap = policy.resolveTargetSnapshotCount(52_178, 288_122);
        assertTrue(globalCap >= 40 && globalCap <= 60,
                "Global Res 4 500 MB disk cap should keep snapshots around 50, got: " + globalCap);
    }

    @Test
    @DisplayName("FIXED_COUNT and PERCENTAGE modes produce exact user-requested snapshot schedules")
    public void testFixedAndPercentageModes() {
        SnapshotPolicy fixed = SnapshotPolicy.fixedCount(50);
        assertEquals(50, fixed.resolveTargetSnapshotCount(2000, 10000));
        assertEquals(40, fixed.resolveIntervalTicks(2000, 10000));
        // Never exceed totalTicks
        assertEquals(12, fixed.resolveTargetSnapshotCount(12, 10000));

        SnapshotPolicy pct = SnapshotPolicy.percentage(2.0);
        // 2% of 2,500 ticks = 50 snapshots (1 every 50 ticks)
        assertEquals(50, pct.resolveTargetSnapshotCount(2500, 10000));
        assertEquals(50, pct.resolveIntervalTicks(2500, 10000));
    }

    @Test
    @DisplayName("CLI options default to AUTO_SQRT and parse --snapshot-mode, --snapshot-count, --snapshot-percent")
    public void testCliParsing() {
        HeadlessCliOptions def = HeadlessCliOptions.parse(new String[]{}, null, null);
        assertEquals(SnapshotPolicy.Mode.AUTO_SQRT, def.toSnapshotPolicy().getMode());

        HeadlessCliOptions fixed = HeadlessCliOptions.parse(new String[]{"--snapshot-count=30"}, null, null);
        assertEquals(SnapshotPolicy.Mode.FIXED_COUNT, fixed.toSnapshotPolicy().getMode());
        assertEquals(30.0, fixed.toSnapshotPolicy().getValue(), 1e-6);

        HeadlessCliOptions pct = HeadlessCliOptions.parse(new String[]{"--snapshot-percent=5.0"}, null, null);
        assertEquals(SnapshotPolicy.Mode.PERCENTAGE, pct.toSnapshotPolicy().getMode());
        assertEquals(5.0, pct.toSnapshotPolicy().getValue(), 1e-6);

        HeadlessCliOptions disk = HeadlessCliOptions.parse(new String[]{"--snapshot-mode=auto", "--snapshot-max-disk-mb=250"}, null, null);
        assertEquals(SnapshotPolicy.Mode.AUTO_SQRT, disk.toSnapshotPolicy().getMode());
        assertEquals(250, disk.toSnapshotPolicy().getMaxDiskBudgetMB());
    }
}
