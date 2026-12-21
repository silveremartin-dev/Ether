/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.core.EventPhysicalImpactExecutor;
import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.Polity;
import org.ether.society.model.Biome;
import org.ether.society.util.DeterministicPRNG;

import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * <h1>NaturalDisasterHelper</h1>
 * <p>
 * Evaluates stochastic and triggered natural disasters (volcanism along tectonic faults,
 * droughts, famines, plagues, earthquakes, tsunamis, and regional ecological stress)
 * directly on the Structure-of-Arrays {@link WorldBuffer} (100% DoD).
 * All evaluations use strictly stateless deterministic PRNG anchored to scenario seed, year, and tick.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.8
 */
public final class NaturalDisasterHelper {

    private static final byte BIOME_OCEAN = (byte) Biome.OCEAN.ordinal();
    private static final byte BIOME_DEEP_OCEAN = (byte) Biome.DEEP_OCEAN.ordinal();
    private static final byte BIOME_DESERT = (byte) Biome.DESERT.ordinal();
    private static final byte BIOME_GLACIER = (byte) Biome.GLACIER.ordinal();
    private static final byte BIOME_MOUNTAINS = (byte) Biome.MOUNTAINS.ordinal();
    private static final byte BIOME_SNOW = (byte) Biome.SNOW.ordinal();
    private static final byte BIOME_FOREST = (byte) Biome.FOREST.ordinal();
    private static final byte BIOME_JUNGLE = (byte) Biome.JUNGLE.ordinal();
    private static final byte BIOME_SAVANNAH = (byte) Biome.SAVANNAH.ordinal();
    private static final byte BIOME_PLAINS = (byte) Biome.PLAINS.ordinal();

    private final EventSystem eventSystem;
    private long baseSeed = 42L;

    private static final long NO_PRIOR_DISASTER_YEAR = -1_000_000_000L;
    private long lastPlagueYear = NO_PRIOR_DISASTER_YEAR;
    private long lastDroughtYear = NO_PRIOR_DISASTER_YEAR;
    private long lastVolcanoYear = NO_PRIOR_DISASTER_YEAR;

    /**
     * Constructs a disaster evaluator bound to the parent event system.
     *
     * @param eventSystem parent event system
     */
    public NaturalDisasterHelper(EventSystem eventSystem) {
        this.eventSystem = eventSystem;
    }

    /**
     * Sets the base scenario seed for deterministic evaluation.
     *
     * @param seed scenario seed
     */
    public void setSeed(long seed) {
        this.baseSeed = seed;
    }

    /**
     * Resets disaster cooldown timers between scenario runs.
     */
    public void reset() {
        this.lastPlagueYear = NO_PRIOR_DISASTER_YEAR;
        this.lastDroughtYear = NO_PRIOR_DISASTER_YEAR;
        this.lastVolcanoYear = NO_PRIOR_DISASTER_YEAR;
    }

    /**
     * Finds the most physically plausible volcanic or tectonic fault slot near coordinates.
     */
    public int findBestVolcanicFaultSlot(WorldBuffer wb, double targetLat, double targetLng, boolean coastalPreference) {
        if (wb == null || wb.getCapacity() == 0) return -1;
        int n = wb.getCapacity();
        byte[] biomes = wb.getBiomes();
        float[] elev = wb.getElevation();
        float[] temp = wb.getTemperature();
        long[] h3 = wb.getH3Indexes();

        int best = -1;
        double bestScore = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (!isLandSlot(biomes, elev, i)) continue;
            float e = elev != null ? elev[i] : 0.0f;
            if (e <= 200.0f) continue;

            double elevScore = Math.min(100.0, e / 35.0);
            double heatScore = Math.max(0.0, (temp != null ? temp[i] : 15.0) * 1.5);
            byte b = biomes != null ? biomes[i] : 0;
            double mountainBonus = (b == BIOME_MOUNTAINS || b == BIOME_SNOW) ? 40.0 : 0.0;
            double coastalArcBonus = (coastalPreference && e < 1200.0f && e > 50.0f) ? 25.0 : 0.0;

            double dLat = wb.getLatitude(i) - targetLat;
            double dLng = wb.getLongitude(i) - targetLng;
            double distPenalty = Math.sqrt(dLat * dLat + dLng * dLng) * 0.15;
            long h3Idx = h3 != null ? h3[i] : i;
            double jitter = DeterministicPRNG.nextDouble(baseSeed, 0L, h3Idx, 11L) * 15.0;

            double totalScore = (heatScore * 1.5) + elevScore + mountainBonus + coastalArcBonus - distPenalty + jitter;
            if (totalScore > bestScore) {
                bestScore = totalScore;
                best = i;
            }
        }
        return best >= 0 ? best : getRandomLandSlot(wb, 0L);
    }

    /**
     * Picks a random land slot deterministically from the {@link WorldBuffer}.
     */
    public int getRandomLandSlot(WorldBuffer wb, long streamId) {
        if (wb == null || wb.getCapacity() == 0) return -1;
        int[] land = wb.getLandIndices();
        if (land != null && land.length > 0) {
            return land[DeterministicPRNG.nextInt(baseSeed, 0L, streamId, land.length)];
        }
        int n = wb.getCapacity();
        byte[] biomes = wb.getBiomes();
        float[] elev = wb.getElevation();
        int count = 0;
        for (int i = 0; i < n; i++) {
            if (isLandSlot(biomes, elev, i)) count++;
        }
        if (count == 0) {
            return DeterministicPRNG.nextInt(baseSeed, 0L, streamId, n);
        }
        int rank = DeterministicPRNG.nextInt(baseSeed, 0L, streamId, count);
        int seen = 0;
        for (int i = 0; i < n; i++) {
            if (isLandSlot(biomes, elev, i)) {
                if (seen == rank) return i;
                seen++;
            }
        }
        return 0;
    }

    /**
     * Finds the closest populated or land slot to target coordinates in a single linear pass.
     */
    public int findBestPopulatedOrLandSlotNear(WorldBuffer wb, double targetLat, double targetLng) {
        if (wb == null || wb.getCapacity() == 0) return -1;
        int n = wb.getCapacity();
        byte[] biomes = wb.getBiomes();
        float[] elev = wb.getElevation();
        float[] pop = wb.getHumanPopulation();

        int closestPop = -1;
        double minPopDist = Double.MAX_VALUE;
        int closestLand = -1;
        double minLandDist = Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (!isLandSlot(biomes, elev, i)) continue;
            double dLat = wb.getLatitude(i) - targetLat;
            double dLng = wb.getLongitude(i) - targetLng;
            double dist = dLat * dLat + dLng * dLng;
            if (pop != null && pop[i] > 0.0f) {
                if (dist < minPopDist) {
                    minPopDist = dist;
                    closestPop = i;
                }
            }
            if (closestPop < 0 && dist < minLandDist) {
                minLandDist = dist;
                closestLand = i;
            }
        }
        if (closestPop >= 0) return closestPop;
        return closestLand >= 0 ? closestLand : getRandomLandSlot(wb, 0L);
    }

    /**
     * Checks zoonotic and epidemic emergence gated strictly on local biophysical observables:
     * human density, livestock/wild-fauna zoonotic reservoir (Wolfe et al. 2007), and active
     * commercial trade connectivity ({@code commercialFluxVolume}). Without an active trade
     * network, outbreaks remain strictly localized zoonoses rather than continental pandemics.
     */
    public void checkPlague(
            int year,
            int month,
            int day,
            long totalPopulation,
            WorldBuffer worldBuffer,
            AgentBuffer agentBuffer,
            List<Polity> nations) {
        if (year - lastPlagueYear < 50 || worldBuffer == null || worldBuffer.getCapacity() == 0) return;

        double plagueRisk = Math.min(0.01, totalPopulation / 20_000_000.0);
        long stream = (long) year * 100L + month;
        double pVal = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream, 201L);

        if (totalPopulation > 50_000 && pVal < plagueRisk) {
            float[] popArr = worldBuffer.getHumanPopulation();
            if (popArr == null) return;
            float[] liveArr = worldBuffer.getBiomassLivestock();
            float[] natArr = worldBuffer.getBiomassNatural();
            float[] tradeArr = worldBuffer.getCommercialFluxVolume();

            // Biophysical zoonotic reservoir weighting: human density * (livestock + wild fauna contact)
            int n = worldBuffer.getCapacity();
            double totalWeight = 0.0;
            for (int i = 0; i < n; i++) {
                if (popArr[i] <= 5.0f) continue;
                double live = liveArr != null ? Math.max(0.0, liveArr[i]) : 0.0;
                double nat = natArr != null ? Math.max(0.0, natArr[i]) : 0.0;
                if (live < 0.1 && nat < 20.0) continue;
                double density = worldBuffer.getPopulationDensityPerKm2(i);
                totalWeight += density * (1.0 + 3.0 * Math.log1p(live) + 0.35 * Math.log1p(nat));
            }
            if (totalWeight <= 1e-6) return;

            double targetDraw = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream + 2L, 202L) * totalWeight;
            int targetSlot = -1;
            double accum = 0.0;
            for (int i = 0; i < n; i++) {
                if (popArr[i] <= 5.0f) continue;
                double live = liveArr != null ? Math.max(0.0, liveArr[i]) : 0.0;
                double nat = natArr != null ? Math.max(0.0, natArr[i]) : 0.0;
                if (live < 0.1 && nat < 20.0) continue;
                double density = worldBuffer.getPopulationDensityPerKm2(i);
                accum += density * (1.0 + 3.0 * Math.log1p(live) + 0.35 * Math.log1p(nat));
                if (accum >= targetDraw) {
                    targetSlot = i;
                    break;
                }
            }
            if (targetSlot < 0) return;

            double lat = worldBuffer.getLatitude(targetSlot);
            double lng = worldBuffer.getLongitude(targetSlot);
            double targetDensity = worldBuffer.getPopulationDensityPerKm2(targetSlot);
            double tradeFlux = tradeArr != null ? Math.max(0.0, tradeArr[targetSlot]) : 0.0;

            double pMajor = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream + 3L, 203L);
            String msg;
            double mag;
            double radiusKm;
            int durationDays;
            if (tradeFlux < 5.0 || targetDensity < 5.0) {
                // No active trade network or sparse population: strictly localized zoonotic spillover
                msg = "🤒 ZOONOSE LOCALE : Foyer zoonotique isolé (absence de réseau commercial dense).";
                mag = 4.0;
                radiusKm = 180.0;
                durationDays = 180;
            } else if (pMajor < 0.25 && tradeFlux >= 40.0 && targetDensity >= 25.0 && totalPopulation >= 500_000) {
                // Major pandemic epicenter gated strictly on dense urban-pastoral hub + active trade corridor
                msg = "☠️ PANDÉMIE MAJEURE : Foyer pandémique à haute connectivité commerciale!";
                mag = 8.2;
                radiusKm = 900.0;
                durationDays = 730;
            } else {
                msg = "🤒 ÉPIDÉMIE RÉGIONALE : Foyer infectieux propagé le long des voies d'échange.";
                mag = 5.8;
                radiusKm = 550.0;
                durationDays = 365;
            }

            eventSystem.recordSpatialEvent(new ActiveEvent("PLAGUE_" + year, msg, "PANDEMIC", lat, lng, year, month, day, 20.0, mag, durationDays));
            EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(worldBuffer, agentBuffer, nations, "PANDEMIC", msg, mag, lat, lng, 0.0, radiusKm, durationDays);
            lastPlagueYear = year;
        }
    }

    /**
     * Checks geophysical natural disasters deterministically on exact {@code (year, month, day)} dates.
     */
    public void checkNaturalDisasters(
            int year,
            int month,
            int day,
            long totalPopulation,
            WorldBuffer wb,
            AgentBuffer ab,
            List<Polity> nations) {
        if (wb == null || wb.getCapacity() == 0) return;
        int n = wb.getCapacity();
        long stream = (long) year * 100L + month;
        byte[] biomes = wb.getBiomes();
        float[] elev = wb.getElevation();
        float[] pop = wb.getHumanPopulation();
        float[] food = wb.getFoodResource();
        float[] water = wb.getWaterResource();
        float[] temp = wb.getTemperature();
        float[] bioAgr = wb.getBiomassAgriculture();
        float[] bioNat = wb.getBiomassNatural();
        float[] bioLive = wb.getBiomassLivestock();
        float[] bioFish = wb.getBiomassFish();

        // Drought
        if (year - lastDroughtYear > 20 && DeterministicPRNG.nextDouble(baseSeed, year, stream, 301L) < 0.005) {
            int target = pickSlot(n, year, stream + 11L, i -> isLandSlot(biomes, elev, i)
                    && ((pop != null && pop[i] > 0.0f) || (food != null && food[i] > 10.0f)));
            if (target < 0) target = getRandomLandSlot(wb, stream + 12L);
            fireDisaster(target, wb, ab, nations, year, month, day, "DROUGHT_" + year, "☀️ DROUGHT: Prolonged water stress and aquifer depletion.", "DROUGHT", "Drought", 20.0, 5.5, 0.0, 180);
            lastDroughtYear = year;
        }
        // Volcanic eruption
        if (year - lastVolcanoYear > 100 && DeterministicPRNG.nextDouble(baseSeed, year, stream, 401L) < 0.001) {
            int vSlot = findBestVolcanicFaultSlot(wb, 0.0, 0.0, false);
            fireDisaster(vSlot, wb, ab, nations, year, month, day, "VOLCANO_" + year, "🌋 VOLCANIC ERUPTION: Massive ash ejection along a tectonic fault!", "VOLCANO", "Volcano", 25.0, 8.0, 10.0, 365);
            lastVolcanoYear = year;
        }
        // Earthquake
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 501L) < 0.002) {
            fireDisaster(getRandomLandSlot(wb, stream + 51L), wb, ab, nations, year, month, day, "EARTHQUAKE_" + year, "🌍 EARTHQUAKE: Local cataclysmic seismic tremor.", "EARTHQUAKE", "Earthquake", 20.0, 6.8, 10.0, 3);
        }
        // Flood
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 601L) < 0.003) {
            int target = pickSlot(n, year, stream + 61L, i -> {
                byte b = biomes != null ? biomes[i] : 0;
                return isLandSlot(biomes, elev, i) && b != BIOME_DESERT && b != BIOME_GLACIER
                        && ((water != null && water[i] > 0.2f) || (pop != null && pop[i] > 0.0f)
                        || (elev != null && elev[i] >= 0.0f && elev[i] < 400.0f));
            });
            if (target < 0) target = getRandomLandSlot(wb, stream + 62L);
            fireDisaster(target, wb, ab, nations, year, month, day, "FLOOD_" + year, "🌊 MAJOR FLOOD: River basins overflow their banks.", "FLOOD", "Flood", 20.0, 5.2, 0.0, 30);
        }
        // Tsunami
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 701L) < 0.0015) {
            int tSlot = pickSlot(n, year, stream + 71L, i -> !isLandSlot(biomes, elev, i) || (elev != null && elev[i] <= 50.0f));
            if (tSlot >= 0) {
                fireDisaster(tSlot, wb, ab, nations, year, month, day, "TSUNAMI_" + year, "🌊 TSUNAMI: Oceanic wave surging across coastal lowlands.", "TSUNAMI", "Tsunami", 25.0, 7.8, 0.0, 1);
            }
        }
        // Locust Swarm
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 801L) < 0.0025) {
            int lSlot = pickSlot(n, year, stream + 81L, i -> {
                byte b = biomes != null ? biomes[i] : 0;
                return Math.abs(wb.getLatitude(i)) <= 42.0 && (temp == null || temp[i] >= 15.0f)
                        && ((bioAgr != null && bioAgr[i] > 0.1f) || (bioLive != null && bioLive[i] > 0.1f))
                        && (b == BIOME_DESERT || b == BIOME_SAVANNAH || b == BIOME_PLAINS);
            });
            if (lSlot >= 0) fireDisaster(lSlot, wb, ab, nations, year, month, day, "LOCUST_" + year, "🦗 LOCUST SWARM: Devastating swarm consuming crops and pastures.", "LOCUST_SWARM", "Locust Swarm", 20.0, 6.8, 0.0, 60);
        }
        // Crop Blight & Rot
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 821L) < 0.0025) {
            int bSlot = pickSlot(n, year, stream + 83L, i -> {
                byte b = biomes != null ? biomes[i] : 0;
                return isLandSlot(biomes, elev, i) && b != BIOME_DESERT && b != BIOME_GLACIER && bioAgr != null && bioAgr[i] > 0.1f;
            });
            if (bSlot >= 0) fireDisaster(bSlot, wb, ab, nations, year, month, day, "BLIGHT_" + year, "🌾 CROP BLIGHT: Epiphytic fungal rot destroying standing harvests.", "CROP_BLIGHT", "Crop Blight", 20.0, 6.5, 0.0, 90);
        }
        // Wildlife Die-Off
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 841L) < 0.0020) {
            int wSlot = pickSlot(n, year, stream + 85L, i -> {
                byte b = biomes != null ? biomes[i] : 0;
                return isLandSlot(biomes, elev, i) && b != BIOME_DESERT && bioNat != null && bioNat[i] > 25.0f;
            });
            if (wSlot >= 0) fireDisaster(wSlot, wb, ab, nations, year, month, day, "WILDLIFE_" + year, "🦌 WILDLIFE EPIZOOTIC: Acute mortality wave across wild terrestrial fauna.", "WILDLIFE_DIE_OFF", "Wildlife Die-Off", 25.0, 6.2, 0.0, 180);
        }
        // Fishery Collapse
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 861L) < 0.0020) {
            int mSlot = pickSlot(n, year, stream + 87L, i -> !isLandSlot(biomes, elev, i)
                    || EventPhysicalImpactExecutor.isCoastalSlot(wb, i)
                    || (bioFish != null && bioFish[i] > 10.0f));
            if (mSlot >= 0) fireDisaster(mSlot, wb, ab, nations, year, month, day, "FISHERY_" + year, "🐟 MARINE ANOXIA: Sudden collapse of fish stocks and coastal fisheries.", "FISHERY_COLLAPSE", "Fishery Collapse", 30.0, 6.5, 0.0, 365);
        }
        // Tropical Cyclone
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 881L) < 0.0030) {
            int cycSlot = pickSlot(n, year, stream + 89L, i -> {
                double absLat = Math.abs(wb.getLatitude(i));
                byte b = biomes != null ? biomes[i] : 0;
                return absLat >= 5.0 && absLat <= 35.0
                        && (b == BIOME_OCEAN || EventPhysicalImpactExecutor.isCoastalSlot(wb, i))
                        && (temp == null || temp[i] >= 22.0f);
            });
            if (cycSlot >= 0) fireDisaster(cycSlot, wb, ab, nations, year, month, day, "CYCLONE_" + year, "🌀 TROPICAL CYCLONE: Destructive hurricane striking tropical coastlines.", "TROPICAL_CYCLONE", "Tropical Cyclone", 25.0, 7.5, 0.0, 7);
        }
        // Natural Wildfire
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 901L) < 0.0025) {
            int wfSlot = pickSlot(n, year, stream + 91L, i -> {
                byte b = biomes != null ? biomes[i] : 0;
                return (b == BIOME_FOREST || b == BIOME_JUNGLE || b == BIOME_SAVANNAH || b == BIOME_PLAINS)
                        && bioNat != null && bioNat[i] > 30.0f;
            });
            if (wfSlot >= 0) fireDisaster(wfSlot, wb, ab, nations, year, month, day, "WILDFIRE_" + year, "🔥 MEGA-WILDFIRE: Uncontrolled forest fires consuming wild biomass.", "WILDFIRE", "Wildfire", 20.0, 6.5, 0.0, 30);
        }
    }

    private static boolean isLandSlot(byte[] biomes, float[] elev, int i) {
        if (biomes != null) {
            byte b = biomes[i];
            if (b != BIOME_OCEAN && b != BIOME_DEEP_OCEAN) return true;
        }
        return elev != null && elev[i] > 0.0f;
    }

    private int pickSlot(int n, int year, long streamKey, IntPredicate pred) {
        int count = 0;
        for (int i = 0; i < n; i++) {
            if (pred.test(i)) count++;
        }
        if (count == 0) return -1;
        int targetRank = DeterministicPRNG.nextInt(baseSeed, year, streamKey, count);
        int seen = 0;
        for (int i = 0; i < n; i++) {
            if (pred.test(i)) {
                if (seen == targetRank) return i;
                seen++;
            }
        }
        return -1;
    }

    private void fireDisaster(int targetSlot, WorldBuffer wb, AgentBuffer ab, List<Polity> nations,
                              int year, int month, int day,
                              String id, String msg, String type, String label,
                              double radiusDeg, double mag, double depth, int durationDays) {
        double lat = targetSlot >= 0 ? wb.getLatitude(targetSlot) : 0.0;
        double lng = targetSlot >= 0 ? wb.getLongitude(targetSlot) : 0.0;
        eventSystem.recordSpatialEvent(new ActiveEvent(id, msg, type, lat, lng, year, month, day, radiusDeg, mag, durationDays));
        EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(wb, ab, nations, type, label, mag, lat, lng, depth, 0.0, durationDays);
    }

    /**
     * Checks civilization demographic milestones.
     */
    public void checkAchievements(int year, int month, int day, long totalPopulation, Set<String> firedEvents) {
        String milestoneId = null;
        String milestoneMsg = null;
        double mag = 5.0;

        if (totalPopulation >= 1_000_000 && totalPopulation < 1_100_000 && !firedEvents.contains("MILESTONE_1M")) {
            milestoneId = "MILESTONE_1M";
            milestoneMsg = "🎉 DEMOGRAPHIC MILESTONE: World population surpasses 1 million inhabitants!";
            mag = 5.0;
        } else if (totalPopulation >= 10_000_000 && totalPopulation < 10_500_000 && !firedEvents.contains("MILESTONE_10M")) {
            milestoneId = "MILESTONE_10M";
            milestoneMsg = "🎉 DEMOGRAPHIC MILESTONE: World population reaches 10 million inhabitants!";
            mag = 6.0;
        } else if (totalPopulation >= 100_000_000 && totalPopulation < 105_000_000 && !firedEvents.contains("MILESTONE_100M")) {
            milestoneId = "MILESTONE_100M";
            milestoneMsg = "🎉 DEMOGRAPHIC MILESTONE: World population reaches 100 million inhabitants!";
            mag = 7.0;
        } else if (totalPopulation >= 1_000_000_000 && totalPopulation < 1_050_000_000 && !firedEvents.contains("MILESTONE_1B")) {
            milestoneId = "MILESTONE_1B";
            milestoneMsg = "🌍 PLANETARY DEMOGRAPHIC MILESTONE: Humanity surpasses 1 billion individuals!";
            mag = 8.5;
        }

        if (milestoneId != null) {
            firedEvents.add(milestoneId);
            eventSystem.recordSpatialEvent(new ActiveEvent(milestoneId, milestoneMsg, "ACHIEVEMENT", 0.0, 0.0, year, month, day, 0.0, mag, 30));
        }
    }
}
