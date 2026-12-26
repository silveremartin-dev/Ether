/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.Polity;
import org.ether.society.engines.tier1.AlbedoClimateEngine;
import org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine;
import org.ether.society.model.PhysicalShockType;

import java.util.Locale;

/**
 * <h1>EventCellularShockHelper</h1>
 * <p>
 * Internal DoD helper for computing cell-level physical shock attenuation directly on
 * {@link WorldBuffer}, global atmospheric forcing (soot/sulfate optical depth), and leader
 * archetype impacts.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.8
 */
public final class EventCellularShockHelper {

    private EventCellularShockHelper() {
        // Utility class
    }

    /**
     * Calculates default impact radius in kilometers from typology and magnitude.
     */
    public static double calculateDefaultRadiusKm(String type, String name, double mag) {
        String upperType = type != null ? type.toUpperCase(Locale.ROOT) : "";
        String lowerName = name != null ? name.toLowerCase(Locale.ROOT) : "";
        if (upperType.contains("PANDEMIC") || upperType.contains("PLAGUE") || upperType.contains("EPIDEMIC")) {
            if (lowerName.contains("cocoliztli") || lowerName.contains("variole") || lowerName.contains("smallpox") || lowerName.contains("virgin soil")) {
                return 2500.0;
            }
            // Local epicenter seeding radius; continental spread is driven endogenously by SpatialMetapopulationSEIREngine
            boolean isRespiratory = lowerName.contains("influenza") || lowerName.contains("flu")
                    || lowerName.contains("grippe") || lowerName.contains("sars") || lowerName.contains("covid");
            return isRespiratory ? 2200.0 : 1200.0;
        }
        if (upperType.contains("NUCLEAR_WINTER")) {
            return Math.max(400.0, mag * 200.0);
        }
        if (upperType.contains("NUCLEAR_STRIKE") || upperType.contains("NUCLEAR")) {
            // Single tactical/strategic nuclear strike affects city/metro radius (~40-150 km), not continental 1800 km
            return Math.max(40.0, mag * 15.0);
        }
        if (upperType.contains("VOLCANO") || upperType.contains("VOLCANIC")) {
            return Math.max(250.0, mag * 200.0);
        }
        if (upperType.contains("CLIMATE") || upperType.contains("ICE_AGE") || upperType.contains("DROUGHT")) {
            return Math.max(400.0, mag * 250.0);
        }
        if (upperType.contains("LOCUST") || upperType.contains("CROP_BLIGHT") || upperType.contains("BLIGHT")) {
            return Math.max(200.0, mag * 160.0);
        }
        if (upperType.contains("WILDLIFE")) {
            return Math.max(250.0, mag * 180.0);
        }
        if (upperType.contains("FISHERY")) {
            return Math.max(300.0, mag * 220.0);
        }
        if (upperType.contains("CYCLONE") || upperType.contains("HURRICANE") || upperType.contains("TYPHOON")) {
            return Math.max(200.0, mag * 150.0);
        }
        if (upperType.contains("URBAN_FIRE") || upperType.contains("INDUSTRIAL_ACCIDENT")) {
            // Metropolitan / facility-scale disaster (~15-45 km), never continental 800 km
            return Math.clamp(mag * 5.0, 15.0, 45.0);
        }
        if (upperType.contains("DAM_FAILURE")) {
            // Downstream river-basin flood corridor (~30-120 km)
            return Math.clamp(mag * 12.0, 30.0, 120.0);
        }
        if (upperType.contains("WILDFIRE")) {
            return Math.max(150.0, mag * 120.0);
        }
        if (upperType.contains("EARTHQUAKE") || upperType.contains("TSUNAMI")) {
            return Math.max(150.0, mag * 120.0);
        }
        if (upperType.contains("TECH_SINGULARITY") || upperType.contains("RENAISSANCE")) {
            return 3000.0;
        }
        return Math.max(50.0, mag * 100.0);
    }

    /**
     * Applies atmospheric stratospheric aerosol or soot optical depth to global climate engines.
     */
    public static void applyAtmosphericGlobalForcing(String type, double mag, int durationDays) {
        applyAtmosphericGlobalForcing(PhysicalShockType.fromString(type), mag, durationDays, 0.0, 0.0);
    }

    /**
     * Applies epicenter-anchored atmospheric stratospheric aerosol/soot or AMOC forcing to climate engines.
     */
    public static void applyAtmosphericGlobalForcing(String type, double mag, int durationDays, double epicenterLat, double epicenterLon) {
        applyAtmosphericGlobalForcing(PhysicalShockType.fromString(type), mag, durationDays, epicenterLat, epicenterLon);
    }

    /**
     * Returns {@code true} when a physical shock injects planetary/hemispheric stratospheric aerosols,
     * soot, or multi-year AMOC/radiative cooling that affects windowed regional domains even when its epicenter
     * lies outside the regional bounding box.
     *
     * @param shockType canonical physical shock type
     * @param mag       event magnitude
     * @return {@code true} if the event has planetary atmospheric reach (assumes multi-year duration)
     */
    public static boolean hasGlobalAtmosphericReach(PhysicalShockType shockType, double mag) {
        return hasGlobalAtmosphericReach(shockType, mag, 3650);
    }

    /**
     * Returns {@code true} when a physical shock has stratospheric or planetary-circulation reach
     * (VEI-6+ stratospheric eruptions with catalog severity {@code >= 8.0} and multi-month forcing {@code >= 180 d},
     * multi-year climate regime shifts {@code >= 5 yr}, asteroid/nuclear winters, geoengineering),
     * excluding regional VEI-3/4/5 eruptions (e.g. Vesuvius 79 CE, Nevado del Ruiz 1985) and short
     * tropospheric weather snaps (e.g. 90-day 1709 European winter).
     *
     * @param shockType    canonical physical shock type
     * @param mag          event magnitude (1-10 catalog severity scale)
     * @param durationDays event duration in days
     * @return {@code true} if the event has planetary or hemispheric atmospheric reach
     */
    public static boolean hasGlobalAtmosphericReach(PhysicalShockType shockType, double mag, int durationDays) {
        if (shockType == null) return false;
        return switch (shockType) {
            case NUCLEAR_WINTER, METEOR, GEOENGINEERING, ICE_AGE -> true;
            case VOLCANO -> mag >= 8.0 && durationDays >= 180;
            case CLIMATE_ANOMALY -> mag >= 7.0 && durationDays >= 1825;
            default -> false;
        };
    }

    /**
     * Applies atmospheric aerosol injection, volcanic sulfur loading, and nuclear winter optical depth forcing
     * (equatorial default when epicenter is unspecified).
     */
    public static void applyAtmosphericGlobalForcing(PhysicalShockType shockType, double mag, int durationDays) {
        applyAtmosphericGlobalForcing(shockType, mag, durationDays, 0.0, 0.0);
    }

    /**
     * Applies epicenter-anchored stratospheric aerosol/soot forcing (Brewer-Dobson tropical mixing vs.
     * extra-tropical Ferrel/ITCZ hemispheric confinement) and North Atlantic AMOC bipolar seesaw forcing.
     *
     * @param shockType    canonical physical shock type
     * @param mag          event magnitude
     * @param durationDays event duration in days
     * @param epicenterLat event epicenter latitude in degrees
     * @param epicenterLon event epicenter longitude in degrees
     */
    public static void applyAtmosphericGlobalForcing(
            PhysicalShockType shockType, double mag, int durationDays, double epicenterLat, double epicenterLon) {
        if (shockType == null) return;
        switch (shockType) {
            case VOLCANO -> {
                if (mag >= 8.0 && durationDays >= 180) {
                    AlbedoClimateEngine.addHemisphericStratosphericOpticalDepth(0.05 * mag, epicenterLat);
                }
            }
            case CLIMATE_ANOMALY, ICE_AGE -> {
                if (shockType == PhysicalShockType.ICE_AGE || (mag >= 7.0 && durationDays >= 1825)) {
                    boolean isNorthAtlanticAmoc = epicenterLat >= 40.0 && epicenterLon >= -65.0 && epicenterLon <= 10.0;
                    if (isNorthAtlanticAmoc) {
                        AlbedoClimateEngine.addAmocEventForcing(-0.45 * mag, 0.12 * mag);
                        AlbedoClimateEngine.addHemisphericStratosphericOpticalDepth(0.02 * mag, epicenterLat);
                    } else {
                        AlbedoClimateEngine.addHemisphericStratosphericOpticalDepth(0.03 * mag, epicenterLat);
                    }
                }
            }
            case NUCLEAR_WINTER -> AlbedoClimateEngine.addHemisphericStratosphericOpticalDepth(0.20 * mag, epicenterLat);
            case NUCLEAR_STRIKE -> {
                // Single-city nuclear strike does not inject global thermonuclear winter stratospheric soot
            }
            case METEOR -> AlbedoClimateEngine.addHemisphericStratosphericOpticalDepth(0.35 * mag, epicenterLat);
            case GEOENGINEERING -> AlbedoClimateEngine.setGlobalSaiAerosolLoadingTg(
                    AlbedoClimateEngine.getGlobalSaiAerosolLoadingTg() + 1.5 * mag);
            default -> {}
        }
    }

    /**
     * Scales Law-3 bi-class physical capital ({@code capitalStructural} and {@code capitalConverter})
     * and synchronizes {@code resourceCapital} so capital destruction persists across {@code ThermodynamicCapitalKernel} ticks.
     */
    private static void scaleCellCapital(WorldBuffer wb, int i, double factor) {
        double safeFactor = Math.max(0.0, factor);
        float[] kStruct = wb.getCapitalStructural();
        float[] kConv = wb.getCapitalConverter();
        float[] cap = wb.getResourceCapital();
        if (kStruct != null && kConv != null) {
            if (kStruct[i] <= 0.0f && kConv[i] <= 0.0f && cap != null && cap[i] > 0.0f) {
                kStruct[i] = cap[i];
            }
            kStruct[i] = (float) Math.max(0.0, kStruct[i] * safeFactor);
            kConv[i] = (float) Math.max(0.0, kConv[i] * safeFactor);
            wb.syncTotalCapitalSlot(i);
        } else if (cap != null) {
            cap[i] = (float) Math.max(0.0, cap[i] * safeFactor);
        }
    }

    /**
     * Adds structural physical capital and synchronizes {@code resourceCapital}.
     */
    private static void addCellStructuralCapital(WorldBuffer wb, int i, double deltaKg) {
        float[] kStruct = wb.getCapitalStructural();
        float[] kConv = wb.getCapitalConverter();
        float[] cap = wb.getResourceCapital();
        if (kStruct != null) {
            if (kStruct[i] <= 0.0f && (kConv == null || kConv[i] <= 0.0f) && cap != null && cap[i] > 0.0f) {
                kStruct[i] = cap[i];
            }
            kStruct[i] = (float) Math.max(0.0, kStruct[i] + deltaKg);
            wb.syncTotalCapitalSlot(i);
        } else if (cap != null) {
            cap[i] = (float) Math.max(0.0, cap[i] + deltaKg);
        }
    }

    /**
     * Applies localized cellular shock directly to slot {@code i} of {@link WorldBuffer} and returns lost population headcount.
     */
    public static int applyCellularShock(
            WorldBuffer wb,
            int i,
            String upperType,
            String lowerName,
            double mag,
            double attenuation,
            int prevPop,
            SpatialMetapopulationSEIREngine seirEngine,
            Polity owner) {

        int lostPop = 0;
        PhysicalShockType shockType = PhysicalShockType.fromString(upperType);
        float[] temp = wb.getTemperature();
        float[] food = wb.getFoodResource();
        float[] cap = wb.getResourceCapital();
        float[] aq = wb.getFreshwaterAquifer();
        float[] bioAgr = wb.getBiomassAgriculture();
        float[] bioNat = wb.getBiomassNatural();
        float[] bioFish = wb.getBiomassFish();
        float[] wood = wb.getWoodResource();
        float[] pol = wb.getPollutionLevel();
        float[] elev = wb.getElevation();
        float[] rain = wb.getRainfall();

        switch (shockType) {
            case VOLCANO -> {
                double s = (mag / 10.0) * attenuation;
                if (temp != null) temp[i] = (float) Math.max(-50.0, temp[i] - 0.85 * s);
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * Math.exp(-0.45 * s));
                scaleCellCapital(wb, i, Math.exp(-0.08 * s));
                if (prevPop > 0 && attenuation > 0.7) {
                    lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.05 * s)));
                }
            }
            case EARTHQUAKE -> {
                double s = (mag / 10.0) * attenuation;
                scaleCellCapital(wb, i, Math.exp(-0.25 * s));
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.08 * s)));
            }
            case TSUNAMI -> {
                boolean isCoastalOrLow = EventPhysicalImpactExecutor.isWaterSlot(wb, i)
                        || EventPhysicalImpactExecutor.isCoastalSlot(wb, i)
                        || (elev != null && elev[i] <= 25.0f);
                if (isCoastalOrLow) {
                    double s = (mag / 10.0) * attenuation;
                    scaleCellCapital(wb, i, Math.exp(-0.40 * s));
                    if (food != null) food[i] = (float) Math.max(0.0, food[i] * Math.exp(-0.60 * s));
                    if (prevPop > 0) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.15 * s)));
                }
            }
            case FLOOD -> {
                double s = (mag / 10.0) * attenuation;
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.45 * s));
                scaleCellCapital(wb, i, Math.exp(-0.10 * s));
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.03 * s)));
            }
            case DROUGHT, HEATWAVE, FAMINE -> {
                double s = (mag / 10.0) * attenuation;
                if (aq != null) aq[i] = (float) Math.max(0.0, aq[i] * (1.0 - 0.50 * s));
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.65 * s));
                if (shockType == PhysicalShockType.HEATWAVE && temp != null) {
                    temp[i] = (float) (temp[i] + 1.2 * mag * attenuation);
                }
                if (prevPop > 0 && shockType == PhysicalShockType.FAMINE) {
                    lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.06 * s)));
                }
            }
            case LOCUST_SWARM -> {
                double s = (mag / 10.0) * attenuation;
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.75 * s));
                if (bioAgr != null) bioAgr[i] = (float) Math.max(0.0, bioAgr[i] * (1.0 - 0.80 * s));
                if (prevPop > 0 && attenuation > 0.6) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.02 * s)));
            }
            case CROP_BLIGHT -> {
                double s = (mag / 10.0) * attenuation;
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.70 * s));
                if (bioAgr != null) bioAgr[i] = (float) Math.max(0.0, bioAgr[i] * (1.0 - 0.85 * s));
                if (prevPop > 0 && attenuation > 0.65) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.025 * s)));
            }
            case WILDLIFE_DIE_OFF -> {
                double s = (mag / 10.0) * attenuation;
                if (bioNat != null) bioNat[i] = (float) Math.max(0.0, bioNat[i] * (1.0 - 0.65 * s));
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.35 * s));
                if (prevPop > 0 && attenuation > 0.75) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.012 * s)));
            }
            case FISHERY_COLLAPSE -> {
                if (EventPhysicalImpactExecutor.isWaterSlot(wb, i) || EventPhysicalImpactExecutor.isCoastalSlot(wb, i)) {
                    double s = (mag / 10.0) * attenuation;
                    if (bioFish != null) bioFish[i] = (float) Math.max(0.0, bioFish[i] * (1.0 - 0.75 * s));
                    if (food != null) food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.40 * s));
                    if (prevPop > 0 && attenuation > 0.8) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.010 * s)));
                }
            }
            case TROPICAL_CYCLONE -> {
                double s = (mag / 10.0) * attenuation;
                scaleCellCapital(wb, i, Math.exp(-0.35 * s));
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.50 * s));
                if (prevPop > 0 && attenuation > 0.7) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.04 * s)));
            }
            case WILDFIRE -> {
                double s = (mag / 10.0) * attenuation;
                if (bioNat != null) bioNat[i] = (float) Math.max(0.0, bioNat[i] * (1.0 - 0.70 * s));
                if (wood != null) wood[i] = (float) Math.max(0.0, wood[i] * (1.0 - 0.80 * s));
                scaleCellCapital(wb, i, Math.exp(-0.15 * s));
                if (prevPop > 0 && attenuation > 0.8) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.015 * s)));
            }
            case PANDEMIC -> {
                var profile = SpatialMetapopulationSEIREngine.PathogenProfile.resolve(lowerName);
                double virulence = profile.acuteVirulence();

                if (prevPop > 0) {
                    // Initial epicenter shock (first-wave index cases); continental spread, pathogen-specific immunity waning,
                    // and debilitating morbidity/caregiver burden proceed via SpatialMetapopulationSEIREngine
                    lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.25 * virulence * (mag / 10.0) * attenuation)));
                    int activeInfectedSeed = (int) Math.round(prevPop * Math.min(0.15, Math.max(0.01, 0.30 * virulence) * attenuation));
                    if (seirEngine != null && activeInfectedSeed > 0) {
                        seirEngine.seedInfection(i, (float) Math.min(prevPop - lostPop, activeInfectedSeed), profile, mag);
                    }
                }
                scaleCellCapital(wb, i, Math.exp(-0.04 * attenuation * Math.min(1.0, virulence * 3.0)));
            }
            case WAR -> {
                double s = (mag / 10.0) * attenuation;
                scaleCellCapital(wb, i, Math.exp(-0.25 * s));
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.08 * s)));
            }
            case NUCLEAR_STRIKE, NUCLEAR_WINTER -> {
                double blast = (mag / 10.0) * attenuation;
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * Math.min(0.98, 0.90 * blast));
                scaleCellCapital(wb, i, Math.exp(-1.5 * blast));
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * Math.exp(-1.8 * blast));
                if (pol != null) pol[i] = (float) (pol[i] + 12000.0 * blast);
                if (temp != null) temp[i] = (float) Math.max(-50.0, temp[i] - 1.5 * blast);
            }
            case METEOR -> {
                double blast = (mag / 10.0) * attenuation;
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * Math.min(0.99, 0.95 * blast));
                scaleCellCapital(wb, i, Math.exp(-2.0 * blast));
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * Math.exp(-2.2 * blast));
                if (elev != null) elev[i] = (float) Math.max(-500.0, elev[i] - 150.0 * blast);
            }
            case SOLAR_EMP, SOLAR_STORM, CYBER_ATTACK, ECONOMIC_CRASH -> {
                double s = (mag / 10.0) * attenuation;
                scaleCellCapital(wb, i, Math.max(0.0, 1.0 - 0.40 * s));
            }
            case CLIMATE_ANOMALY, ICE_AGE -> {
                double s = (mag / 10.0) * attenuation;
                if (temp != null) temp[i] = (float) Math.max(-50.0, temp[i] - 1.8 * s);
                if (rain != null) rain[i] = (float) Math.max(20.0, rain[i] * (1.0 - 0.25 * s));
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.45 * s));
                if (bioAgr != null) bioAgr[i] = (float) Math.max(0.0, bioAgr[i] * (1.0 - 0.35 * s));
            }
            case BIODIVERSITY_COLLAPSE -> {
                double s = (mag / 10.0) * attenuation;
                if (bioNat != null) bioNat[i] = (float) Math.max(0.0, bioNat[i] * (1.0 - 0.55 * s));
                if (bioFish != null) bioFish[i] = (float) Math.max(0.0, bioFish[i] * (1.0 - 0.65 * s));
                if (aq != null) aq[i] = (float) Math.max(0.0, aq[i] * (1.0 - 0.50 * s));
                if (food != null) food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.25 * s));
            }
            case INDUSTRIAL_ACCIDENT, DAM_FAILURE, URBAN_FIRE -> {
                double s = (mag / 10.0) * attenuation;
                scaleCellCapital(wb, i, Math.exp(-0.85 * s));
                if (shockType == PhysicalShockType.DAM_FAILURE && food != null) {
                    food[i] = (float) Math.max(0.0, food[i] * (1.0 - 0.70 * s));
                }
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * (1.0 - Math.exp(-0.15 * s)));
            }
            case TECH_SINGULARITY, RENAISSANCE_BOOM -> {}
            case GEOENGINEERING -> {
                double s = (mag / 10.0) * attenuation;
                if (temp != null) temp[i] = (float) (temp[i] - 1.5 * s);
                if (rain != null) rain[i] = (float) Math.max(50.0, rain[i] * (1.0 - 0.15 * s));
            }
            case ALIEN_CONTACT -> {
                double s = (mag / 10.0) * attenuation;
                double baseCap = (cap != null && cap[i] > 0.0f) ? cap[i] : 1000.0;
                addCellStructuralCapital(wb, i, baseCap * 1.2 * s);
                if (pol != null) pol[i] = 0.0f;
            }
            case DOME_BREACH -> {
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * Math.min(0.99, 0.90 * (mag / 10.0) * attenuation));
            }
            case ECLSS_FAILURE -> {
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * Math.min(0.99, 0.65 * (mag / 10.0) * attenuation));
            }
            case AEROSTAT_PUNCTURE -> {
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * Math.min(0.99, 0.95 * (mag / 10.0) * attenuation));
            }
            case LAVA_TUBE_COLLAPSE -> {
                if (prevPop > 0) lostPop = (int) Math.round(prevPop * Math.min(0.99, 0.85 * (mag / 10.0) * attenuation));
            }
            default -> {
                if (upperType != null && upperType.startsWith("LEADER_")) {
                    applyLeaderArchetypeForcing(wb, i, owner, upperType, mag, attenuation);
                }
            }
        }
        return lostPop;
    }

    /**
     * Applies leadership archetype forcing directly on {@link WorldBuffer} slot {@code i} and owning {@link Polity}.
     */
    public static void applyLeaderArchetypeForcing(WorldBuffer wb, int i, Polity owner, String type, double mag, double attenuation) {
        if (owner == null) return;
        double effect = (mag / 10.0) * attenuation;
        switch (type) {
            case "LEADER_MILITARY_CONQUEROR" -> owner.setAsabiyyah(Math.min(1.0, owner.getAsabiyyah() + 0.15 * effect));
            case "LEADER_INFRASTRUCTURE_BUILDER" -> {
                addCellStructuralCapital(wb, i, 1500.0 * effect);
                if (wb.getFluxPressure() != null) {
                    float fric = wb.getFluxPressure()[i];
                    wb.getFluxPressure()[i] = (float) Math.max(0.2, (fric > 0.0f ? fric : 1.0) * (1.0 - 0.25 * effect));
                }
            }
            case "LEADER_INSTITUTIONAL_REFORMER" -> owner.setStateCapacity(Math.min(1.0, owner.getStateCapacity() + 0.20 * effect));
            case "LEADER_HYDRAULIC_AGRARIAN_INNOVATOR" -> {
                if (wb.getFoodResource() != null) {
                    wb.getFoodResource()[i] = (float) (wb.getFoodResource()[i] * (1.0 + 0.30 * effect));
                }
            }
            case "LEADER_MORAL_RELIGIOUS_SAGE" -> owner.setAsabiyyah(Math.min(1.0, owner.getAsabiyyah() + 0.12 * effect));
            case "LEADER_TOTALITARIAN_PURGER" -> {
                owner.setStateCapacity(Math.min(1.0, owner.getStateCapacity() + 0.15 * effect));
                owner.setAsabiyyah(Math.max(0.0, owner.getAsabiyyah() - 0.10 * effect));
            }
            default -> {}
        }
    }
}
