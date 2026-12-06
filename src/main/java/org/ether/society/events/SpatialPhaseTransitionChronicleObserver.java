/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.model.Biome;
import org.ether.society.model.Scenario;

import java.io.Serializable;
import java.util.*;

/**
 * <h1>SpatialPhaseTransitionChronicleObserver</h1>
 * <p>
 * Evaluates spatial and macrosociological phase transitions across the active simulation domain
 * to enrich generative historical chronicles. Detects emergent urban concentrations, acute
 * demographic collapses, local golden ages of material capital accumulation, and systemic
 * institutional bifurcations.
 * </p>
 * <p>
 * Calibrated against peer-reviewed cliodynamic models (Zipf's urban rank-size law, Bairoch 1988
 * historical urbanization thresholds, Peter Turchin 2016 Structural-Demographic Theory PSI indices,
 * and Garrett 2011 thermodynamic capital-exergy coupling).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class SpatialPhaseTransitionChronicleObserver implements Serializable {
    private static final long serialVersionUID = 1L;

    /** Evaluation cadence: observe phase transitions every N simulation years. */
    public static final int OBSERVATION_INTERVAL_YEARS = 1;

    /** Maximum chronicle events emitted per annual observation cycle to prevent spam. */
    public static final int MAX_EVENTS_PER_CYCLE = 2;

    /** Canonical urban agglomeration threshold tiers (Bairoch 1988, Zipf 1949). */
    private static final int[] CANONICAL_URBAN_TIERS = {
        5_000,       // Neolithic / Proto-urban settlement (Jericho, Çatalhöyük)
        25_000,      // Early Bronze Age city (Uruk, Ur, Eridu)
        100_000,     // Classical metropolis (Athens, Alexandria, Chang'an)
        500_000,     // Imperial megacity (Rome, Baghdad, Kaifeng)
        1_000_000,   // Early modern giant (Beijing, London, Edo)
        5_000_000,   // Industrial super-conurbation
        10_000_000   // Modern hyper-metropolis
    };

    private int lastEvaluationYear = Integer.MIN_VALUE;
    private final HashSet<Integer> firedUrbanTiers = new HashSet<>();
    private int[] previousPopulations = new int[0];
    private int[] cellCollapseCooldowns = new int[0];
    private final HashSet<String> firedPolityCrises = new HashSet<>();
    private double highestRecordedCapitalPerCapita = 150.0;

    /**
     * Resets all internal caches, cooldowns, and historical tracking state.
     */
    public void reset() {
        lastEvaluationYear = Integer.MIN_VALUE;
        firedUrbanTiers.clear();
        previousPopulations = new int[0];
        cellCollapseCooldowns = new int[0];
        firedPolityCrises.clear();
        highestRecordedCapitalPerCapita = 150.0;
    }

    /**
     * Evaluates spatial phase transitions across active domain cells in a single fused pass
     * and emits calibrated chronicle events.
     *
     * @param year simulation calendar year
     * @param month simulation calendar month (1-12)
     * @param cells active simulation mesh
     * @param eventSystem parent event coordinator
     * @param scenario active scenario definition
     * @param random seeded pseudo-random generator
     */
    public void evaluatePhaseTransitions(
            int year,
            int month,
            List<H3Cell> cells,
            EventSystem eventSystem,
            Scenario scenario,
            Random random) {

        if (cells == null || cells.isEmpty() || eventSystem == null) {
            return;
        }

        // Only evaluate on the first month (0 or 1) of each designated observation year
        if (month > 1) {
            return;
        }
        if (lastEvaluationYear != Integer.MIN_VALUE && (year - lastEvaluationYear) < OBSERVATION_INTERVAL_YEARS) {
            return;
        }
        lastEvaluationYear = year;

        int n = cells.size();
        if (previousPopulations.length < n) {
            int oldLen = previousPopulations.length;
            previousPopulations = Arrays.copyOf(previousPopulations, n);
            Arrays.fill(previousPopulations, oldLen, n, -1);
            cellCollapseCooldowns = Arrays.copyOf(cellCollapseCooldowns, n);
            Arrays.fill(cellCollapseCooldowns, oldLen, n, Integer.MIN_VALUE);
        }

        boolean clip = scenario != null && scenario.isClippingEnabled();
        double minLat = clip ? scenario.getMinLat() : -90.0;
        double maxLat = clip ? scenario.getMaxLat() : 90.0;
        double minLng = clip ? scenario.getMinLng() : -180.0;
        double maxLng = clip ? scenario.getMaxLng() : 180.0;

        H3Cell maxCityCell = null;
        int maxPop = 0;
        H3Cell peakCapitalCell = null;
        double highestLocalCapitalPerCapita = 0.0;
        ActiveEvent collapseEvent = null;
        ActiveEvent institutionalEvent = null;
        Set<Polity> evaluatedPolities = null;

        for (int i = 0; i < n; i++) {
            H3Cell c = cells.get(i);
            if (c == null) continue;
            if (clip) {
                Double latObj = c.getLatitude();
                Double lngObj = c.getLongitude();
                if (latObj == null || lngObj == null) continue;
                double lat = latObj;
                double lng = lngObj;
                if (lat < minLat || lat > maxLat || lng < minLng || lng > maxLng) continue;
            }

            Integer popObj = c.getPopulation();
            if (popObj != null) {
                int pop = popObj;
                Biome biome = c.getBiome();
                if (biome != Biome.OCEAN && biome != Biome.DEEP_OCEAN && pop > maxPop) {
                    maxPop = pop;
                    maxCityCell = c;
                }

                if (collapseEvent == null) {
                    int prevPop = previousPopulations[i];
                    int lastCollapse = cellCollapseCooldowns[i];
                    if (prevPop >= 800 && (lastCollapse == Integer.MIN_VALUE || (year - lastCollapse) >= 15)) {
                        double relativeDelta = (double) (pop - prevPop) / prevPop;
                        if (relativeDelta <= -0.40) {
                            cellCollapseCooldowns[i] = year;
                            double lossPct = Math.abs(relativeDelta) * 100.0;
                            double magnitude = Math.min(8.8, 5.5 + (lossPct / 100.0) * 2.5);
                            String title = String.format(Locale.ROOT,
                                    "📉 EFFONDREMENT DÉMOGRAPHIQUE : Décroissance brutale de -%.0f%% de la population locale!", lossPct);
                            collapseEvent = new ActiveEvent(
                                    "COLLAPSE_TRANSITION_" + i + "_" + year,
                                    title,
                                    "CHRONICLE_CRISIS",
                                    c.getLatitude(),
                                    c.getLongitude(),
                                    year, month, 1,
                                    25.0,
                                    magnitude
                            );
                        }
                    }
                }

                if (pop >= 500) {
                    Double capital = c.getResourceCapital();
                    if (capital != null && capital > 0.0) {
                        double capPerCapita = capital / pop;
                        if (capPerCapita > highestLocalCapitalPerCapita) {
                            highestLocalCapitalPerCapita = capPerCapita;
                            peakCapitalCell = c;
                        }
                    }
                }

                previousPopulations[i] = pop;
            }

            if (institutionalEvent == null) {
                Polity owner = c.getOwner();
                if (owner != null) {
                    if (evaluatedPolities == null) {
                        evaluatedPolities = new HashSet<>();
                    }
                    if (evaluatedPolities.add(owner)) {
                        double psi = owner.getPoliticalInstability();
                        String crisisKey = owner.getId() + "_" + (year / 20);
                        if (psi >= 0.80 && !firedPolityCrises.contains(crisisKey)) {
                            firedPolityCrises.add(crisisKey);
                            String title = String.format(Locale.ROOT,
                                    "⚔️ CRISE INSTITUTIONNELLE : Fracture politique et surproduction des élites (PSI: %.2f) dans %s!",
                                    psi, owner.getName());
                            institutionalEvent = new ActiveEvent(
                                    "INSTITUTIONAL_CRISIS_" + owner.getId() + "_" + year,
                                    title,
                                    "CHRONICLE_INSTITUTIONAL",
                                    c.getLatitude(),
                                    c.getLongitude(),
                                    year, month, 1,
                                    25.0,
                                    7.2
                            );
                        }
                    }
                }
            }
        }

        List<ActiveEvent> candidateEvents = new ArrayList<>(4);
        appendUrbanTransitionEvent(year, month, maxCityCell, maxPop, candidateEvents);
        if (collapseEvent != null) {
            candidateEvents.add(collapseEvent);
        }
        appendGoldenAgeEvent(year, month, peakCapitalCell, highestLocalCapitalPerCapita, candidateEvents);
        if (institutionalEvent != null) {
            candidateEvents.add(institutionalEvent);
        }

        int countToEmit = Math.min(MAX_EVENTS_PER_CYCLE, candidateEvents.size());
        for (int i = 0; i < countToEmit; i++) {
            eventSystem.recordSpatialEvent(candidateEvents.get(i));
        }
    }

    private void appendUrbanTransitionEvent(
            int year,
            int month,
            H3Cell maxCityCell,
            int maxPop,
            List<ActiveEvent> candidates) {
        if (maxCityCell == null || maxPop < CANONICAL_URBAN_TIERS[0]) {
            return;
        }
        int highestCrossedTier = -1;
        for (int tier : CANONICAL_URBAN_TIERS) {
            if (maxPop >= tier && !firedUrbanTiers.contains(tier)) {
                highestCrossedTier = tier;
            }
        }
        if (highestCrossedTier > 0) {
            for (int tier : CANONICAL_URBAN_TIERS) {
                if (tier <= highestCrossedTier) {
                    firedUrbanTiers.add(tier);
                }
            }
            double magnitude = Math.min(9.0, 5.0 + Math.log10(highestCrossedTier / 1000.0) * 1.2);
            String title = String.format(Locale.ROOT,
                    "🏛️ ÉMERGENCE URBAINE : Une métropole franchit le seuil de %,d habitants!", highestCrossedTier);
            candidates.add(new ActiveEvent(
                    "URBAN_TRANSITION_" + highestCrossedTier + "_" + year,
                    title,
                    "CHRONICLE_URBAN_EMERGENCE",
                    maxCityCell.getLatitude(),
                    maxCityCell.getLongitude(),
                    year, month, 1,
                    25.0,
                    magnitude
            ));
        }
    }

    private void appendGoldenAgeEvent(
            int year,
            int month,
            H3Cell peakCell,
            double highestLocalCapitalPerCapita,
            List<ActiveEvent> candidates) {
        if (peakCell != null && highestLocalCapitalPerCapita >= highestRecordedCapitalPerCapita * 1.50) {
            highestRecordedCapitalPerCapita = highestLocalCapitalPerCapita;
            double magnitude = Math.min(8.5, 5.5 + Math.log10(highestLocalCapitalPerCapita / 100.0));
            String title = String.format(Locale.ROOT,
                    "✨ ÂGE D'OR RÉGIONAL : Concentration record de capital matériel (%.0f unités/hab)!",
                    highestLocalCapitalPerCapita);
            candidates.add(new ActiveEvent(
                    "GOLDEN_AGE_TRANSITION_" + year,
                    title,
                    "CHRONICLE_GOLDEN_AGE",
                    peakCell.getLatitude(),
                    peakCell.getLongitude(),
                    year, month, 1,
                    25.0,
                    magnitude
            ));
        }
    }

    public boolean isTierFired(int tier) {
        return firedUrbanTiers.contains(tier);
    }
}
