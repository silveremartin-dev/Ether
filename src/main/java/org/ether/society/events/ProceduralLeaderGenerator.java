/*
 * MIT License
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.model.Biome;
import org.ether.society.model.SpatialSurfaceHelper;
import org.ether.society.util.DeterministicPRNG;

import java.util.Arrays;

/**
 * Procedural Outlier Generator for emergent historical leaders, innovators, and reformers.
 * Operates directly on the Structure-of-Arrays {@link WorldBuffer} (100% DoD) using stateless
 * {@link DeterministicPRNG}.
 * Leaders are strictly constrained by the historical epoch:
 * - Paleolithic (-100,000 to -10,000 BP): Chieftains, master trackers, lithic innovators, shamans.
 * - Agrarian/Neolithic: Hydraulic innovators, city founders, legislators.
 * - Classical/Modern: Empire conquerors, legal reformers, industrial builders.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.8
 */
public class ProceduralLeaderGenerator {

    private static final byte BIOME_OCEAN = (byte) Biome.OCEAN.ordinal();
    private static final byte BIOME_DEEP_OCEAN = (byte) Biome.DEEP_OCEAN.ordinal();
    private static final byte BIOME_SAVANNAH = (byte) Biome.SAVANNAH.ordinal();
    private static final byte BIOME_PLAINS = (byte) Biome.PLAINS.ordinal();
    private static final byte BIOME_TUNDRA = (byte) Biome.TUNDRA.ordinal();
    private static final byte BIOME_HILLS = (byte) Biome.HILLS.ordinal();

    private long baseSeed = 42L;
    private long[] scratchPacked = new long[0];

    private static final String[] LEADER_TITLES_PALEOLITHIC_TRACKER = {"Chef de Clan", "Pisteur Émérite", "Maître du Silex", "Traqueur de Mégafaune", "Guide Nomade"};
    private static final String[] LEADER_TITLES_PALEOLITHIC_SHAMAN = {"Chamane des Grottes", "Gardien du Feu", "Vénérable Ancien", "Visionnaire Lithique"};

    private static final String[] LEADER_TITLES_CONQUEROR = {"Général", "Seigneur de Guerre", "Khan", "Stratège", "Conquérant", "Hégémon"};
    private static final String[] LEADER_TITLES_BUILDER = {"Grand Architecte", "Bâtisseur", "Consul", "Empereur des Travaux", "Penseur Urbain"};
    private static final String[] LEADER_TITLES_REFORMER = {"Législateur", "Grand Chancelier", "Codificateur", "Archonte", "Ministre Réformateur"};
    private static final String[] LEADER_TITLES_HYDRAULIC = {"Maître des Eaux", "Ingénieur Agraire", "Canalisateur", "Pionnier des Moissons"};
    private static final String[] LEADER_TITLES_SAGE = {"Prophète", "Sage Éclairé", "Patriarche", "Guide Spirituel", "Maître Moral"};
    private static final String[] LEADER_TITLES_PURGER = {"Autocrate", "Inquisiteur", "Purificateur", "Dictateur Central", "Commandeur"};

    /**
     * Sets the base seed for deterministic evaluations.
     *
     * @param seed base scenario seed
     */
    public void setSeed(long seed) {
        this.baseSeed = seed;
    }

    /**
     * Checks whether an emergent historical outlier should spawn at the given {@code (year, month, day)} date.
     * Monthly emergence probability is scaled by 1/12 of the annual baseline so monthly evaluation preserves
     * the canonical annual arrival rate.
     *
     * @param year            current simulation year
     * @param month           current simulation month (0–11 or 1–12)
     * @param day             current simulation day of month (1–30/31)
     * @param totalPopulation total population in world
     * @param buffer          DOD world buffer
     * @return a new HistoricalIntervention or null if no outlier emerges
     */
    public HistoricalIntervention evaluateEmergence(int year, int month, int day, long totalPopulation, WorldBuffer buffer) {
        if (buffer == null || buffer.getCapacity() == 0 || totalPopulation < 2000) {
            return null;
        }

        int safeMonth = (month >= 0 && month < 12) ? (month + 1) : Math.clamp(month, 1, 12);
        int safeDay = Math.clamp(day <= 0 ? 1 : day, 1, 31);
        long stream = (long) year * 7919L + (long) safeMonth * 31L + safeDay;
        double annualProb = Math.min(0.04, 0.01 + (totalPopulation / 100_000_000.0));
        double monthlyProb = annualProb / 12.0;
        double pRoll = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream, 801L);
        if (pRoll > monthlyProb) {
            return null;
        }

        int n = buffer.getCapacity();
        byte[] biomes = buffer.getBiomes();
        float[] popArr = buffer.getHumanPopulation();
        if (popArr == null) return null;

        int count = 0;
        for (int i = 0; i < n; i++) {
            byte b = biomes != null ? biomes[i] : 0;
            if (b != BIOME_OCEAN && b != BIOME_DEEP_OCEAN && popArr[i] > 0.0f) {
                count++;
            }
        }
        if (count == 0) {
            return null;
        }

        if (scratchPacked.length < count) {
            scratchPacked = new long[count];
        }
        int k = 0;
        for (int i = 0; i < n; i++) {
            byte b = biomes != null ? biomes[i] : 0;
            float p = popArr[i];
            if (b != BIOME_OCEAN && b != BIOME_DEEP_OCEAN && p > 0.0f) {
                scratchPacked[k++] = ((long) Float.floatToRawIntBits(p) << 32) | (i & 0xFFFFFFFFL);
            }
        }
        Arrays.sort(scratchPacked, 0, count);

        int topK = Math.max(1, (int) Math.ceil(count * 0.20));
        long totalHubPop = 0;
        for (int r = 0; r < topK; r++) {
            int slot = (int) scratchPacked[count - 1 - r];
            totalHubPop += Math.max(1L, Math.round(popArr[slot]));
        }
        double weightFrac = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream, 802L);
        long randWeight = (long) (weightFrac * totalHubPop);
        long cumWeight = 0;
        int originSlot = (int) scratchPacked[count - 1];
        for (int r = 0; r < topK; r++) {
            int slot = (int) scratchPacked[count - 1 - r];
            cumWeight += Math.max(1L, Math.round(popArr[slot]));
            if (cumWeight >= randWeight) {
                originSlot = slot;
                break;
            }
        }

        LeaderArchetype archetype = determineArchetype(buffer, originSlot, year);

        double zMag = DeterministicPRNG.nextGaussian(baseSeed, (long) year, stream);
        double uMag = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream, 804L);
        double rawMag = 5.5 + (zMag * 1.2) + (uMag * 2.0);
        double magnitude = Math.clamp(rawMag, 5.0, 9.5);

        double uDur = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream, 805L);
        int duration = (int) (archetype.getDefaultDurationYears() * (0.7 + (uDur * 0.6)));
        double radiusKm = 300.0 + (magnitude * 150.0);

        int leaderRandId = DeterministicPRNG.nextInt(baseSeed, (long) year, stream, 10000);
        String id = "PROC_LEADER_" + year + "_" + safeMonth + "_" + safeDay + "_" + Math.abs(leaderRandId);
        String title = generateTitle(archetype, year);
        String name = org.ether.society.i18n.I18n.getOrDefault("leader.proc.name_format", "{0} (Year {1})", title, year);
        String desc = org.ether.society.i18n.I18n.getOrDefault("leader.proc.desc_format", "Emergence of a major historical figure ({1}) in Year {0} with macro-regional impact.", year, archetype.getDisplayName());

        HistoricalIntervention hi = new HistoricalIntervention(
                id, name, desc, year, duration,
                buffer.getLatitude(originSlot), buffer.getLongitude(originSlot),
                radiusKm, archetype, magnitude
        );
        hi.setMonthStart(safeMonth);
        hi.setDayStart(safeDay);
        return hi;
    }

    private LeaderArchetype determineArchetype(WorldBuffer buffer, int slot, int year) {
        long h3Idx = buffer.getH3Indexes() != null ? buffer.getH3Indexes()[slot] : 0L;
        long stream = (long) year * 7919L + (h3Idx != 0L ? h3Idx : 1L);
        double r = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream, 810L);

        if (year < -10000) {
            if (r < 0.55) return LeaderArchetype.MILITARY_CONQUEROR;
            return LeaderArchetype.MORAL_RELIGIOUS_SAGE;
        }

        byte biome = buffer.getBiomes() != null ? buffer.getBiomes()[slot] : 0;
        if (biome == BIOME_SAVANNAH || biome == BIOME_PLAINS || biome == BIOME_TUNDRA || biome == BIOME_HILLS) {
            if (r < 0.45) return LeaderArchetype.MILITARY_CONQUEROR;
            if (r < 0.70) return LeaderArchetype.MORAL_RELIGIOUS_SAGE;
        }

        double cellAreaScale = Math.max(1e-5, SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, slot));
        float elev = buffer.getElevation() != null ? buffer.getElevation()[slot] : 0.0f;
        float water = buffer.getWaterResource() != null ? buffer.getWaterResource()[slot] : 0.0f;
        if (year >= -10000 && elev < 400.0f && water > 0.3 * cellAreaScale) {
            if (r < 0.35) return LeaderArchetype.HYDRAULIC_AGRARIAN_INNOVATOR;
            if (r < 0.65) return LeaderArchetype.INFRASTRUCTURE_BUILDER;
        }

        float gini = buffer.getGiniIndex() != null ? buffer.getGiniIndex()[slot] : 0.0f;
        if (gini > 0.5f) {
            if (r < 0.35) return LeaderArchetype.TOTALITARIAN_PURGER;
            if (r < 0.70) return LeaderArchetype.MORAL_RELIGIOUS_SAGE;
        }

        if (r < 0.20) return LeaderArchetype.MILITARY_CONQUEROR;
        if (r < 0.38) return LeaderArchetype.INFRASTRUCTURE_BUILDER;
        if (r < 0.56) return LeaderArchetype.INSTITUTIONAL_REFORMER;
        if (r < 0.74) return LeaderArchetype.HYDRAULIC_AGRARIAN_INNOVATOR;
        if (r < 0.88) return LeaderArchetype.MORAL_RELIGIOUS_SAGE;
        return LeaderArchetype.TOTALITARIAN_PURGER;
    }

    private String generateTitle(LeaderArchetype archetype, int year) {
        long stream = (long) year * 7919L + archetype.ordinal();
        if (year < -10000) {
            if (archetype == LeaderArchetype.MILITARY_CONQUEROR) {
                int idx = DeterministicPRNG.nextInt(baseSeed, (long) year, stream, LEADER_TITLES_PALEOLITHIC_TRACKER.length);
                return LEADER_TITLES_PALEOLITHIC_TRACKER[idx];
            } else {
                int idx = DeterministicPRNG.nextInt(baseSeed, (long) year, stream, LEADER_TITLES_PALEOLITHIC_SHAMAN.length);
                return LEADER_TITLES_PALEOLITHIC_SHAMAN[idx];
            }
        }

        int idx = DeterministicPRNG.nextInt(baseSeed, (long) year, stream, 5) + 1;
        String key = "leader.title." + archetype.name().toLowerCase() + "." + idx;
        return org.ether.society.i18n.I18n.getOrDefault(key, switch (archetype) {
            case MILITARY_CONQUEROR -> LEADER_TITLES_CONQUEROR[DeterministicPRNG.nextInt(baseSeed, (long) year, stream, LEADER_TITLES_CONQUEROR.length)];
            case INFRASTRUCTURE_BUILDER -> LEADER_TITLES_BUILDER[DeterministicPRNG.nextInt(baseSeed, (long) year, stream, LEADER_TITLES_BUILDER.length)];
            case INSTITUTIONAL_REFORMER -> LEADER_TITLES_REFORMER[DeterministicPRNG.nextInt(baseSeed, (long) year, stream, LEADER_TITLES_REFORMER.length)];
            case HYDRAULIC_AGRARIAN_INNOVATOR -> LEADER_TITLES_HYDRAULIC[DeterministicPRNG.nextInt(baseSeed, (long) year, stream, LEADER_TITLES_HYDRAULIC.length)];
            case MORAL_RELIGIOUS_SAGE -> LEADER_TITLES_SAGE[DeterministicPRNG.nextInt(baseSeed, (long) year, stream, LEADER_TITLES_SAGE.length)];
            case TOTALITARIAN_PURGER -> LEADER_TITLES_PURGER[DeterministicPRNG.nextInt(baseSeed, (long) year, stream, LEADER_TITLES_PURGER.length)];
        });
    }
}
