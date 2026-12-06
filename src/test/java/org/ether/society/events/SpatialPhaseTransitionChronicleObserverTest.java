/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.model.Biome;
import org.ether.society.model.Scenario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit Test Suite verifying the Spatial Phase Transition Chronicle Observer on DOD {@link WorldBuffer},
 * default disabled status, rate limiting, and regional clipping.
 */
public class SpatialPhaseTransitionChronicleObserverTest {

    private EventSystem eventSystem;
    private SpatialPhaseTransitionChronicleObserver observer;
    private Scenario scenario;
    private WorldBuffer testBuffer;
    private Random random;

    @BeforeEach
    public void setUp() {
        eventSystem = new EventSystem();
        observer = new SpatialPhaseTransitionChronicleObserver();
        scenario = new Scenario();
        scenario.setSeed(42L);
        random = new Random(42L);

        testBuffer = new WorldBuffer(20);
        for (int i = 0; i < 20; i++) {
            testBuffer.getH3Indexes()[i] = 1000L + i;
            testBuffer.getLatitudes()[i] = (float) (45.0 + i * 0.5);
            testBuffer.getLongitudes()[i] = (float) (5.0 + i * 0.5);
            testBuffer.getBiomes()[i] = (byte) Biome.PLAINS.ordinal();
            testBuffer.getElevation()[i] = 150.0f;
            testBuffer.getHumanPopulation()[i] = 1_000.0f;
            testBuffer.getResourceCapital()[i] = 100_000.0f;
        }
    }

    @Test
    @DisplayName("Observer stays dormant when disabled by default in EventSystem")
    public void testObserverDefaultDisabled() {
        assertFalse(eventSystem.isEnableChronicleSingularityObserver());
        eventSystem.checkPhaseTransitions(100, 0, testBuffer, List.of(), scenario);
        assertTrue(eventSystem.getChronicleHistory().isEmpty());
    }

    @Test
    @DisplayName("Detects urban agglomeration phase transition crossing canonical Bairoch tier")
    public void testUrbanTransitionDetection() {
        eventSystem.setEnableChronicleSingularityObserver(true);
        scenario.setChronicleSingularityObserverEnabled(true);

        testBuffer.getHumanPopulation()[0] = 120_000.0f;

        observer.evaluatePhaseTransitions(50, 0, testBuffer, List.of(), eventSystem, scenario, random);

        assertTrue(observer.isTierFired(100_000));
        assertFalse(eventSystem.getChronicleHistory().isEmpty());
        assertTrue(eventSystem.getChronicleHistory().getFirst().getTitle().contains("ÉMERGENCE URBAINE"));
    }

    @Test
    @DisplayName("Detects acute local demographic collapse phase transition (> 40% loss)")
    public void testDemographicCollapseDetection() {
        eventSystem.setEnableChronicleSingularityObserver(true);
        scenario.setChronicleSingularityObserverEnabled(true);

        observer.evaluatePhaseTransitions(1, 0, testBuffer, List.of(), eventSystem, scenario, random);

        testBuffer.getHumanPopulation()[5] = 200.0f;
        observer.evaluatePhaseTransitions(2, 0, testBuffer, List.of(), eventSystem, scenario, random);

        assertFalse(eventSystem.getChronicleHistory().isEmpty());
        assertTrue(eventSystem.getChronicleHistory().stream().anyMatch(e -> e.getTitle().contains("EFFONDREMENT DÉMOGRAPHIQUE")));
    }
}
