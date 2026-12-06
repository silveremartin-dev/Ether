/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.ether.society.util.DeterministicPRNG;

import java.util.Comparator;
import java.util.List;

/**
 * <h1>NaturalDisasterHelper</h1>
 * <p>
 * Evaluates stochastic and triggered natural disasters (volcanism along tectonic faults,
 * droughts, famines, plagues, earthquakes, tsunamis, and regional ecological stress).
 * All evaluations use strictly stateless deterministic PRNG anchored to scenario seed, year, and tick.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class NaturalDisasterHelper {

    private final EventSystem eventSystem;
    private long baseSeed = 42L;

    private static final long NO_PRIOR_DISASTER_YEAR = -1_000_000_000L;
    private long lastPlagueYear = NO_PRIOR_DISASTER_YEAR;
    private long lastDroughtYear = NO_PRIOR_DISASTER_YEAR;
    private long lastVolcanoYear = NO_PRIOR_DISASTER_YEAR;

    /**
     * Constructs a disaster evaluator bound to the parent event system and PRNG.
     *
     * @param eventSystem parent event system
     * @param random      shared seeded PRNG (ignored in favor of DeterministicPRNG)
     */
    public NaturalDisasterHelper(EventSystem eventSystem, java.util.Random random) {
        this.eventSystem = eventSystem;
    }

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

    public void reset() {
        this.lastPlagueYear = NO_PRIOR_DISASTER_YEAR;
        this.lastDroughtYear = NO_PRIOR_DISASTER_YEAR;
        this.lastVolcanoYear = NO_PRIOR_DISASTER_YEAR;
    }

    public H3Cell findBestLandCell(List<H3Cell> cells, double targetLat, double targetLng) {
        return findBestPopulatedOrLandCellNear(cells, targetLat, targetLng);
    }

    /**
     * Finds the most physically plausible volcanic or tectonic fault cell near coordinates.
     */
    public H3Cell findBestVolcanicFaultCell(List<H3Cell> cells, double targetLat, double targetLng, boolean coastalPreference) {
        if (cells == null || cells.isEmpty()) return null;

        List<H3Cell> candidates = cells.stream()
                .filter(c -> c != null && (c.getBiome() != Biome.OCEAN && c.getBiome() != Biome.DEEP_OCEAN)
                        && c.getElevation() != null && c.getElevation() > 200.0)
                .toList();

        if (candidates.isEmpty()) return getRandomLandCell(cells, 0L);

        H3Cell best = null;
        double bestScore = -Double.MAX_VALUE;

        for (H3Cell c : candidates) {
            if (c.getLatitude() == null || c.getLongitude() == null) continue;

            double elevScore = Math.min(100.0, c.getElevation() / 35.0);
            double heatScore = Math.max(0.0, c.getTemperatureOr(15.0) * 1.5);

            boolean isMountainous = c.getBiome() == Biome.MOUNTAINS || c.getBiome() == Biome.SNOW;
            double mountainBonus = isMountainous ? 40.0 : 0.0;

            double coastalArcBonus = 0.0;
            if (coastalPreference) {
                boolean isNearSea = (c.getElevation() < 1200.0 && c.getElevation() > 50.0);
                if (isNearSea) coastalArcBonus = 25.0;
            }

            double dLat = c.getLatitude() - targetLat;
            double dLng = c.getLongitude() - targetLng;
            double distPenalty = Math.sqrt(dLat * dLat + dLng * dLng) * 0.15;
            double jitter = DeterministicPRNG.nextDouble(baseSeed, 0L, c.getH3Index(), 11L) * 15.0;

            double totalScore = (heatScore * 1.5) + elevScore + mountainBonus + coastalArcBonus - distPenalty + jitter;
            if (totalScore > bestScore) {
                bestScore = totalScore;
                best = c;
            }
        }
        return best != null ? best : getRandomLandCell(cells, 0L);
    }

    /**
     * Picks a random land cell deterministically.
     */
    public H3Cell getRandomLandCell(List<H3Cell> cells, long streamId) {
        if (cells == null || cells.isEmpty()) return null;
        List<H3Cell> land = cells.stream()
                .filter(c -> c != null && ((c.getBiome() != Biome.OCEAN && c.getBiome() != Biome.DEEP_OCEAN)
                        || (c.getElevation() != null && c.getElevation() > 0)))
                .toList();
        if (!land.isEmpty()) {
            int idx = DeterministicPRNG.nextInt(baseSeed, 0L, streamId, land.size());
            return land.get(idx);
        }
        int idx = DeterministicPRNG.nextInt(baseSeed, 0L, streamId, cells.size());
        return cells.get(idx);
    }



    /**
     * Picks a random populated cell or land cell deterministically.
     */
    public H3Cell getRandomPopulatedOrLandCell(List<H3Cell> cells, long streamId) {
        if (cells == null || cells.isEmpty()) return null;
        List<H3Cell> populated = cells.stream()
                .filter(c -> c != null && ((c.getBiome() != Biome.OCEAN && c.getBiome() != Biome.DEEP_OCEAN) || (c.getElevation() != null && c.getElevation() > 0))
                        && c.getPopulation() != null && c.getPopulation() > 0)
                .toList();
        if (!populated.isEmpty()) {
            int idx = DeterministicPRNG.nextInt(baseSeed, 0L, streamId, populated.size());
            return populated.get(idx);
        }
        return getRandomLandCell(cells, streamId);
    }



    /**
     * Finds the closest populated or land cell to target coordinates.
     */
    public H3Cell findBestPopulatedOrLandCellNear(List<H3Cell> cells, double targetLat, double targetLng) {
        if (cells == null || cells.isEmpty()) return null;

        H3Cell closestPopulated = null;
        double minPopDist = Double.MAX_VALUE;
        for (H3Cell c : cells) {
            if (c == null || c.getLatitude() == null || c.getLongitude() == null) continue;
            Biome b = c.getBiome();
            boolean isLand = (b != Biome.OCEAN && b != Biome.DEEP_OCEAN) || (c.getElevation() != null && c.getElevation() > 0);
            if (isLand && c.getPopulation() != null && c.getPopulation() > 0) {
                double dLat = c.getLatitude() - targetLat;
                double dLng = c.getLongitude() - targetLng;
                double dist = dLat * dLat + dLng * dLng;
                if (dist < minPopDist) {
                    minPopDist = dist;
                    closestPopulated = c;
                }
            }
        }
        if (closestPopulated != null) return closestPopulated;

        H3Cell closestLand = null;
        double minLandDist = Double.MAX_VALUE;
        for (H3Cell c : cells) {
            if (c == null || c.getLatitude() == null || c.getLongitude() == null) continue;
            Biome b = c.getBiome();
            boolean isLand = (b != Biome.OCEAN && b != Biome.DEEP_OCEAN) || (c.getElevation() != null && c.getElevation() > 0);
            if (isLand) {
                double dLat = c.getLatitude() - targetLat;
                double dLng = c.getLongitude() - targetLng;
                double dist = dLat * dLat + dLng * dLng;
                if (dist < minLandDist) {
                    minLandDist = dist;
                    closestLand = c;
                }
            }
        }
        return closestLand != null ? closestLand : getRandomLandCell(cells, 0L);
    }

    /**
     * Finds the most populated cell.
     */
    public H3Cell findMostPopulatedCell(List<H3Cell> cells) {
        if (cells == null || cells.isEmpty()) return null;
        return cells.stream()
                .filter(c -> c != null && c.getPopulation() != null && c.getPopulation() > 0)
                .max(Comparator.comparingInt(H3Cell::getPopulation))
                .orElseGet(() -> getRandomLandCell(cells, 0L));
    }

    /**
     * Finds agrarian river basin cell.
     */
    public H3Cell findBestAgrarianRiverBasinCell(List<H3Cell> cells, double targetLat, double targetLng) {
        if (cells == null || cells.isEmpty()) return null;

        List<H3Cell> candidates = cells.stream()
                .filter(c -> c != null && (c.getBiome() != Biome.OCEAN && c.getBiome() != Biome.DEEP_OCEAN)
                        && c.getElevation() != null && c.getElevation() < 500.0
                        && ((c.getWaterResource() != null && c.getWaterResource() > 0.2)
                            || (c.getFoodResource() != null && c.getFoodResource() > 10.0)))
                .toList();

        if (candidates.isEmpty()) return getRandomLandCell(cells, 0L);

        H3Cell best = null;
        double minDistanceSq = Double.MAX_VALUE;

        for (H3Cell c : candidates) {
            if (c.getLatitude() == null || c.getLongitude() == null) continue;
            double dLat = c.getLatitude() - targetLat;
            double dLng = c.getLongitude() - targetLng;
            double distSq = dLat * dLat + dLng * dLng;
            if (distSq < minDistanceSq) {
                minDistanceSq = distSq;
                best = c;
            }
        }
        return best != null ? best : getRandomLandCell(cells, 0L);
    }

    /**
     * Checks plague and epidemic emergence gated on physical observables (sedentary capital & population).
     */
    public void checkPlague(
            int year,
            int month,
            int day,
            long totalPopulation,
            List<H3Cell> cells,
            org.ether.society.core.dod.WorldBuffer worldBuffer,
            org.ether.society.core.dod.AgentBuffer agentBuffer,
            List<org.ether.society.database.Polity> nations) {
        if (year - lastPlagueYear < 50) return;

        double plagueRisk = Math.min(0.01, totalPopulation / 20_000_000.0);
        long stream = (long) year * 100L + month;
        double pVal = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream, 201L);

        if (totalPopulation > 50_000 && pVal < plagueRisk) {
            List<H3Cell> populated = cells != null ? cells.stream()
                    .filter(c -> c != null && c.getPopulation() != null && c.getPopulation() > 5.0)
                    .toList() : List.of();
            if (populated.isEmpty()) return;

            int popIdx = DeterministicPRNG.nextInt(baseSeed, (long) year, stream + 2L, populated.size());
            H3Cell target = populated.get(popIdx);
            double lat = target.getLatitude() != null ? target.getLatitude() : 0.0;
            double lng = target.getLongitude() != null ? target.getLongitude() : 0.0;
            double targetPop = target.getPopulation() != null ? target.getPopulation() : 1.0;
            double targetCap = target.getResourceCapital() != null ? target.getResourceCapital() : 0.0;
            double targetKpc = targetCap / Math.max(1.0, targetPop);
            boolean isLowDensityForagerRegime = targetKpc < 20.0 && totalPopulation < 200_000;

            double pMajor = DeterministicPRNG.nextDouble(baseSeed, (long) year, stream + 3L, 203L);
            String msg;
            double mag;
            if (isLowDensityForagerRegime) {
                msg = "🤒 ZOONOSE LOCALE : Foyer infectieux animal limité à un campement nomade.";
                mag = 4.5;
            } else if (pMajor < 0.25 && targetKpc >= 80.0 && totalPopulation >= 500_000) {
                msg = "☠️ PANDÉMIE MAJEURE : Une peste dévastatrice ravage les populations sédentaires!";
                mag = 8.5;
            } else {
                msg = "🤒 ÉPIDÉMIE RÉGIONALE : Foyer infectieux propagé le long des voies d'échange.";
                mag = 6.0;
            }

            eventSystem.recordSpatialEvent(new ActiveEvent("PLAGUE_" + year, msg, "PANDEMIC", lat, lng, year, month, day, 20.0, mag, 730));
            org.ether.society.core.EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(cells, worldBuffer, agentBuffer, nations, "PANDEMIC", msg, mag, lat, lng, 0.0, 0.0, 730);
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
            List<H3Cell> cells,
            org.ether.society.core.dod.WorldBuffer worldBuffer,
            org.ether.society.core.dod.AgentBuffer agentBuffer,
            List<org.ether.society.database.Polity> nations) {
        long stream = (long) year * 100L + month;

        // Drought
        if (year - lastDroughtYear > 20 && DeterministicPRNG.nextDouble(baseSeed, year, stream, 301L) < 0.005) {
            H3Cell target = pickCell(cells, worldBuffer, year, stream + 11L, (c, i) -> isLand(c) && (livePop(c, worldBuffer, i) > 0 || liveFood(c, worldBuffer, i) > 10.0));
            if (target == null) target = getRandomLandCell(cells, stream + 12L);
            fireDisaster(target, cells, worldBuffer, agentBuffer, nations, year, month, day, "DROUGHT_" + year, "☀️ DROUGHT: Prolonged water stress and aquifer depletion.", "DROUGHT", "Drought", 20.0, 5.5, 0.0, 180);
            lastDroughtYear = year;
        }
        // Volcanic eruption
        if (year - lastVolcanoYear > 100 && DeterministicPRNG.nextDouble(baseSeed, year, stream, 401L) < 0.001) {
            H3Cell vCell = findBestVolcanicFaultCell(cells, 0.0, 0.0, false);
            fireDisaster(vCell, cells, worldBuffer, agentBuffer, nations, year, month, day, "VOLCANO_" + year, "🌋 VOLCANIC ERUPTION: Massive ash ejection along a tectonic fault!", "VOLCANO", "Volcano", 25.0, 8.0, 10.0, 365);
            lastVolcanoYear = year;
        }
        // Earthquake
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 501L) < 0.002) {
            fireDisaster(getRandomLandCell(cells, stream + 51L), cells, worldBuffer, agentBuffer, nations, year, month, day, "EARTHQUAKE_" + year, "🌍 EARTHQUAKE: Local cataclysmic seismic tremor.", "EARTHQUAKE", "Earthquake", 20.0, 6.8, 10.0, 3);
        }
        // Flood
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 601L) < 0.003) {
            H3Cell target = pickCell(cells, worldBuffer, year, stream + 61L, (c, i) -> isLand(c) && c.getBiome() != Biome.DESERT && c.getBiome() != Biome.GLACIER
                    && ((c.getWaterResource() != null && c.getWaterResource() > 0.2) || livePop(c, worldBuffer, i) > 0 || (c.getElevation() != null && c.getElevation() >= 0 && c.getElevation() < 400)));
            if (target == null) target = getRandomLandCell(cells, stream + 62L);
            fireDisaster(target, cells, worldBuffer, agentBuffer, nations, year, month, day, "FLOOD_" + year, "🌊 MAJOR FLOOD: River basins overflow their banks.", "FLOOD", "Flood", 20.0, 5.2, 0.0, 30);
        }
        // Tsunami
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 701L) < 0.0015) {
            H3Cell tCell = pickCell(cells, worldBuffer, year, stream + 71L, (c, i) -> !isLand(c) || (c.getElevation() != null && c.getElevation() <= 50.0));
            if (tCell != null && tCell.getLatitude() != null && tCell.getLongitude() != null) {
                fireDisaster(tCell, cells, worldBuffer, agentBuffer, nations, year, month, day, "TSUNAMI_" + year, "🌊 TSUNAMI: Oceanic wave surging across coastal lowlands.", "TSUNAMI", "Tsunami", 25.0, 7.8, 0.0, 1);
            }
        }
        // Locust Swarm
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 801L) < 0.0025) {
            H3Cell lCell = pickCell(cells, worldBuffer, year, stream + 81L, (c, i) -> c.getLatitude() != null && Math.abs(c.getLatitude()) <= 42.0 && c.getTemperatureOr(15.0) >= 15.0
                    && (liveBioAgr(c, worldBuffer, i) > 0.1 || (c.getBiomassLivestock() != null && c.getBiomassLivestock() > 0.1))
                    && (c.getBiome() == Biome.DESERT || c.getBiome() == Biome.SAVANNAH || c.getBiome() == Biome.PLAINS));
            if (lCell != null) fireDisaster(lCell, cells, worldBuffer, agentBuffer, nations, year, month, day, "LOCUST_" + year, "🦗 LOCUST SWARM: Devastating swarm consuming crops and pastures.", "LOCUST_SWARM", "Locust Swarm", 20.0, 6.8, 0.0, 60);
        }
        // Crop Blight & Rot
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 821L) < 0.0025) {
            H3Cell bCell = pickCell(cells, worldBuffer, year, stream + 83L, (c, i) -> isLand(c) && c.getBiome() != Biome.DESERT && c.getBiome() != Biome.GLACIER && liveBioAgr(c, worldBuffer, i) > 0.1);
            if (bCell != null) fireDisaster(bCell, cells, worldBuffer, agentBuffer, nations, year, month, day, "BLIGHT_" + year, "🌾 CROP BLIGHT: Epiphytic fungal rot destroying standing harvests.", "CROP_BLIGHT", "Crop Blight", 20.0, 6.5, 0.0, 90);
        }
        // Wildlife Die-Off
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 841L) < 0.0020) {
            H3Cell wCell = pickCell(cells, worldBuffer, year, stream + 85L, (c, i) -> isLand(c) && c.getBiome() != Biome.DESERT && liveBioNat(c, worldBuffer, i) > 25.0);
            if (wCell != null) fireDisaster(wCell, cells, worldBuffer, agentBuffer, nations, year, month, day, "WILDLIFE_" + year, "🦌 WILDLIFE EPIZOOTIC: Acute mortality wave across wild terrestrial fauna.", "WILDLIFE_DIE_OFF", "Wildlife Die-Off", 25.0, 6.2, 0.0, 180);
        }
        // Fishery Collapse
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 861L) < 0.0020) {
            H3Cell mCell = pickCell(cells, worldBuffer, year, stream + 87L, (c, i) -> !isLand(c) || Boolean.TRUE.equals(c.getIsCoastal()) || (c.getBiomassFish() != null && c.getBiomassFish() > 10.0));
            if (mCell != null) fireDisaster(mCell, cells, worldBuffer, agentBuffer, nations, year, month, day, "FISHERY_" + year, "🐟 MARINE ANOXIA: Sudden collapse of fish stocks and coastal fisheries.", "FISHERY_COLLAPSE", "Fishery Collapse", 30.0, 6.5, 0.0, 365);
        }
        // Tropical Cyclone
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 881L) < 0.0030) {
            H3Cell cycCell = pickCell(cells, worldBuffer, year, stream + 89L, (c, i) -> c.getLatitude() != null && Math.abs(c.getLatitude()) >= 5.0 && Math.abs(c.getLatitude()) <= 35.0
                    && (Boolean.TRUE.equals(c.getIsCoastal()) || c.getBiome() == Biome.OCEAN) && c.getTemperatureOr(15.0) >= 22.0);
            if (cycCell != null) fireDisaster(cycCell, cells, worldBuffer, agentBuffer, nations, year, month, day, "CYCLONE_" + year, "🌀 TROPICAL CYCLONE: Destructive hurricane striking tropical coastlines.", "TROPICAL_CYCLONE", "Tropical Cyclone", 25.0, 7.5, 0.0, 7);
        }
        // Natural Wildfire
        if (DeterministicPRNG.nextDouble(baseSeed, year, stream, 901L) < 0.0025) {
            H3Cell wfCell = pickCell(cells, worldBuffer, year, stream + 91L, (c, i) -> (c.getBiome() == Biome.FOREST || c.getBiome() == Biome.JUNGLE || c.getBiome() == Biome.SAVANNAH || c.getBiome() == Biome.PLAINS)
                    && liveBioNat(c, worldBuffer, i) > 30.0);
            if (wfCell != null) fireDisaster(wfCell, cells, worldBuffer, agentBuffer, nations, year, month, day, "WILDFIRE_" + year, "🔥 MEGA-WILDFIRE: Uncontrolled forest fires consuming wild biomass.", "WILDFIRE", "Wildfire", 20.0, 6.5, 0.0, 30);
        }
    }

    private static boolean isLand(H3Cell c) { return c.getBiome() != Biome.OCEAN && c.getBiome() != Biome.DEEP_OCEAN; }
    private static double livePop(H3Cell c, org.ether.society.core.dod.WorldBuffer wb, int i) {
        return (wb != null && wb.getHumanPopulation() != null && i < wb.getCapacity()) ? wb.getHumanPopulation()[i] : (c.getPopulation() != null ? c.getPopulation() : 0.0);
    }
    private static double liveFood(H3Cell c, org.ether.society.core.dod.WorldBuffer wb, int i) {
        return (wb != null && wb.getFoodResource() != null && i < wb.getCapacity()) ? wb.getFoodResource()[i] : (c.getFoodResource() != null ? c.getFoodResource() : 0.0);
    }
    private static double liveBioAgr(H3Cell c, org.ether.society.core.dod.WorldBuffer wb, int i) {
        return (wb != null && wb.getBiomassAgriculture() != null && i < wb.getCapacity()) ? wb.getBiomassAgriculture()[i] : (c.getBiomassAgriculture() != null ? c.getBiomassAgriculture() : 0.0);
    }
    private static double liveBioNat(H3Cell c, org.ether.society.core.dod.WorldBuffer wb, int i) {
        return (wb != null && wb.getBiomassNatural() != null && i < wb.getCapacity()) ? wb.getBiomassNatural()[i] : (c.getBiomassNatural() != null ? c.getBiomassNatural() : 0.0);
    }

    private H3Cell pickCell(List<H3Cell> cells, org.ether.society.core.dod.WorldBuffer wb, int year, long streamKey, java.util.function.BiPredicate<H3Cell, Integer> pred) {
        if (cells == null || cells.isEmpty()) return null;
        int count = 0;
        for (int i = 0; i < cells.size(); i++) {
            H3Cell c = cells.get(i);
            if (c != null && pred.test(c, i)) count++;
        }
        if (count == 0) return null;
        int targetRank = DeterministicPRNG.nextInt(baseSeed, year, streamKey, count);
        int seen = 0;
        for (int i = 0; i < cells.size(); i++) {
            H3Cell c = cells.get(i);
            if (c != null && pred.test(c, i)) {
                if (seen == targetRank) return c;
                seen++;
            }
        }
        return null;
    }

    private void fireDisaster(H3Cell target, List<H3Cell> cells, org.ether.society.core.dod.WorldBuffer wb, org.ether.society.core.dod.AgentBuffer ab,
                              List<org.ether.society.database.Polity> nations, int year, int month, int day,
                              String id, String msg, String type, String label, double radiusDeg, double mag, double depth, int durationDays) {
        double lat = (target != null && target.getLatitude() != null) ? target.getLatitude() : 0.0;
        double lng = (target != null && target.getLongitude() != null) ? target.getLongitude() : 0.0;
        eventSystem.recordSpatialEvent(new ActiveEvent(id, msg, type, lat, lng, year, month, day, radiusDeg, mag, durationDays));
        org.ether.society.core.EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(cells, wb, ab, nations, type, label, mag, lat, lng, depth, 0.0, durationDays);
    }

    /**
     * Checks civilization achievements.
     */
    public void checkAchievements(int year, int month, int day, long totalPopulation, List<H3Cell> cells, java.util.Set<String> firedEvents) {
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
