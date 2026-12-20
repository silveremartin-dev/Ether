/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.model;

import org.ether.society.core.time.SimulationDate;
import java.io.Serializable;
import java.util.Locale;

/**
 * <h1>ClimateEvent</h1>
 * <p>
 * Core operational data model representing a scheduled biophysical cataclysm,
 * climatic shock, sociological intervention, or technological milestone in the simulation calendar.
 * </p>
 * <p>
 * Fully supports active duration modeling:
 * <ul>
 *   <li><b>Permanent events</b> ({@code durationDays <= 0}, e.g. technological breakthroughs, institutional reforms):
 *       induces irreversible structural state changes in physical capital \(K\), energy grid capacity, or state capacity.</li>
 *   <li><b>Transient cataclysms</b> ({@code durationDays > 0}, e.g. volcanic eruptions, earthquakes, pandemics):
 *       active over physical time with atmospheric residence e-folding half-lives or SEIR epidemic curves.</li>
 * </ul>
 * </p>
 * 
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class ClimateEvent implements Serializable, org.ether.society.events.SimulationTemporalEvent {
    private static final long serialVersionUID = 2L;

    /** Internal state: canonical ontological category (NATURAL, ANTHROPIC, CHRONICLE_MILESTONE). */
    private EventCategory category;
    /** Internal state: canonical type identifier (VOLCANO, EARTHQUAKE, PANDEMIC, TECH_SINGULARITY, etc.). */
    private String type;
    /** Internal state: descriptive name or historical title. */
    private String name;
    /** Internal state: target activation calendar year CE/BCE. */
    private int year;
    /** Internal state: target activation calendar month (1-12). Defaults to 1 (January). */
    private int month = 1;
    /** Internal state: target activation calendar day (1-31). Defaults to 1. */
    private int day = 1;
    /** Internal state: geographic epicenter latitude [-90.0, +90.0]. */
    private double latitude;
    /** Internal state: geographic epicenter longitude [-180.0, +180.0]. */
    private double longitude;
    /** Internal state: hypocentral depth in km (for seismic and volcanic phenomena). */
    private double depth;
    /** Internal state: normalized magnitude or intensity scale [0.0, 10.0]. */
    private double magnitude;
    /** Internal state: active duration in simulation days (<= 0 indicates permanent milestone). */
    private int durationDays;
    /** Internal state: true when explicitly injected by the user (God Mode or custom scenario), bypassing historical filter toggles. */
    private boolean userInjected = false;

    /**
     * Default constructor defaulting to a standard volcanic eruption.
     */
    public ClimateEvent() {
        this("VOLCANO", "Volcanic Eruption", 0, 1, 1, 0.0, 0.0, 10.0, 5.0, getDefaultDurationDaysForType("VOLCANO"));
    }

    /**
     * Constructs a scheduled event with automatic type-based default duration on January 1st.
     *
     * @param type event typology
     * @param name descriptive name
     * @param year chronological year
     * @param latitude epicenter latitude
     * @param longitude epicenter longitude
     * @param depth hypocentral depth in km
     * @param magnitude intensity or magnitude
     */
    public ClimateEvent(String type, String name, int year, double latitude, double longitude, double depth, double magnitude) {
        this(type, name, year, 1, 1, latitude, longitude, depth, magnitude, getDefaultDurationDaysForType(type));
    }

    /**
     * Constructs a scheduled event with explicit duration on January 1st.
     *
     * @param type event typology
     * @param name descriptive name
     * @param year chronological year
     * @param latitude epicenter latitude
     * @param longitude epicenter longitude
     * @param depth hypocentral depth in km
     * @param magnitude intensity or magnitude
     * @param durationDays active duration in simulation days (<= 0 for permanent)
     */
    public ClimateEvent(String type, String name, int year, double latitude, double longitude, double depth, double magnitude, int durationDays) {
        this(type, name, year, 1, 1, latitude, longitude, depth, magnitude, durationDays);
    }

    /**
     * Constructs a scheduled event with exact temporal resolution (year, month, day) and explicit duration.
     *
     * @param type event typology
     * @param name descriptive name
     * @param year chronological year
     * @param month chronological month (1-12)
     * @param day chronological day (1-31)
     * @param latitude epicenter latitude
     * @param longitude epicenter longitude
     * @param depth hypocentral depth in km
     * @param magnitude intensity or magnitude
     * @param durationDays active duration in simulation days (<= 0 for permanent)
     */
    public ClimateEvent(String type, String name, int year, int month, int day, double latitude, double longitude, double depth, double magnitude, int durationDays) {
        this(inferCategoryFromType(type), type, name, year, month, day, latitude, longitude, depth, magnitude, durationDays);
    }

    /**
     * Constructs a scheduled event with explicit ontological category, temporal coordinates, and duration.
     *
     * @param category event category (NATURAL, ANTHROPIC, CHRONICLE_MILESTONE)
     * @param type event typology
     * @param name descriptive name
     * @param year chronological year
     * @param month chronological month (1-12)
     * @param day chronological day (1-31)
     * @param latitude epicenter latitude
     * @param longitude epicenter longitude
     * @param depth hypocentral depth in km
     * @param magnitude intensity or magnitude
     * @param durationDays active duration in simulation days (<= 0 for permanent)
     */
    public ClimateEvent(EventCategory category, String type, String name, int year, int month, int day, double latitude, double longitude, double depth, double magnitude, int durationDays) {
        this.category = (category != null) ? category : inferCategoryFromType(type);
        this.type = type != null ? type : "GENERIC";
        this.name = name != null ? name : "Event";
        this.year = year;
        this.month = Math.max(1, Math.min(12, month));
        this.day = Math.max(1, Math.min(31, day));
        this.latitude = latitude;
        this.longitude = longitude;
        this.depth = depth;
        this.magnitude = (magnitude > 0.0 && magnitude <= 1.0) ? (magnitude * 10.0) : magnitude;
        this.durationDays = durationDays;
    }

    public ClimateEvent(EventCategory category, String type, String name, int year, double latitude, double longitude, double depth, double magnitude) {
        this(category, type, name, year, 1, 1, latitude, longitude, depth, magnitude, getDefaultDurationDaysForType(type));
    }

    public ClimateEvent(EventCategory category, String type, String name, int year, double latitude, double longitude, double depth, double magnitude, int durationDays) {
        this(category, type, name, year, 1, 1, latitude, longitude, depth, magnitude, durationDays);
    }

    public static EventCategory inferCategoryFromType(String type) {
        if (type == null) return EventCategory.NATURAL;
        String upper = type.toUpperCase(Locale.ROOT);
        if (upper.contains("MILESTONE") || upper.contains("HIST") || upper.contains("TECH_SINGULARITY") || upper.contains("RENAISSANCE")) {
            return EventCategory.CHRONICLE_MILESTONE;
        }
        if (upper.contains("WILDFIRE") || upper.contains("BUSHFIRE") || upper.contains("FOREST_FIRE")) {
            return EventCategory.NATURAL;
        }
        if (upper.contains("NUCLEAR") || upper.contains("WAR") || upper.contains("CRASH") || upper.contains("CYBER")
                || upper.contains("ACCIDENT") || upper.contains("URBAN_FIRE") || (upper.contains("FIRE") && !upper.contains("WILD"))
                || upper.contains("DAM") || upper.contains("LEADER") || upper.contains("GEOENGINEERING")) {
            return EventCategory.ANTHROPIC;
        }
        return EventCategory.NATURAL;
    }

    /**
     * Evaluates default physical active duration in days from event typology.
     *
     * @param type event type
     * @return duration in days (-1 for permanent milestones)
     */
    public static int getDefaultDurationDaysForType(String type) {
        if (type == null) return 30;
        String upper = type.toUpperCase(Locale.ROOT);

        // Permanent technological, civilizational, and institutional milestones (Ratchet effect)
        if (upper.contains("TECH_SINGULARITY") || upper.contains("FUSION") || upper.contains("RENAISSANCE")
                || upper.contains("MILESTONE") || upper.contains("HISTORICAL") || upper.contains("GOLDEN_AGE")) {
            return -1;
        }

        return switch (upper) {
            case "VOLCANO", "DISASTER_VOLCANO" -> 365; // Active volcanic eruptive year with stratospheric SO2 injection
            case "EARTHQUAKE", "DISASTER_EARTHQUAKE" -> 3; // Mechanical seismic shock and main aftershocks
            case "TSUNAMI", "DISASTER_TSUNAMI" -> 1; // Instantaneous coastal ocean wave submersion
            case "FLOOD", "DISASTER_FLOOD" -> 30; // Seasonal alluvial riverine cresting
            case "DROUGHT", "DISASTER_DROUGHT" -> 180; // Extended 6-month seasonal drought
            case "FAMINE", "DISASTER_FAMINE" -> 180; // Crop deficit season
            case "LOCUST_SWARM", "DISASTER_LOCUST_SWARM" -> 60; // Desert locust generation swarm
            case "CROP_BLIGHT", "DISASTER_CROP_BLIGHT" -> 90; // Crop pathogen and harvest rot season
            case "WILDLIFE_DIE_OFF", "DISASTER_WILDLIFE_DIE_OFF" -> 180; // Epizootic and game collapse
            case "FISHERY_COLLAPSE", "DISASTER_FISHERY_COLLAPSE" -> 365; // Marine upwelling breakdown
            case "TROPICAL_CYCLONE", "DISASTER_TROPICAL_CYCLONE", "CYCLONE", "HURRICANE", "TYPHOON" -> 7; // Tropical cyclone landfall
            case "WILDFIRE", "DISASTER_WILDFIRE", "FOREST_FIRE", "BUSHFIRE" -> 30; // Natural forest conflagration
            case "HEATWAVE", "DISASTER_HEATWAVE" -> 30; // Severe monthly heat dome
            case "PANDEMIC", "DISASTER_PANDEMIC", "EPIDEMIC", "PLAGUE" -> 730; // 2-year SEIR transmission curve
            case "METEOR", "DISASTER_METEOR" -> 7; // Prompt atmospheric shockwave and cratering
            case "ICE_AGE", "DISASTER_ICE_AGE", "NUCLEAR_WINTER", "DISASTER_NUCLEAR_WINTER" -> 3650; // Decadal decrescendo
            case "NUCLEAR_STRIKE", "DISASTER_NUCLEAR_STRIKE" -> 0; // Prompt nuclear blast (winter handled via soot)
            case "SOLAR_EMP", "DISASTER_SOLAR_EMP" -> 30; // Geomagnetic grid disruption
            case "CYBER_ATTACK", "DISASTER_CYBER_ATTACK" -> 14; // Telecommunication outage
            case "ECONOMIC_CRASH", "DISASTER_ECONOMIC_CRASH" -> 365; // Financial liquidity freeze
            case "BIODIVERSITY_COLLAPSE", "DISASTER_BIODIVERSITY_COLLAPSE" -> 3650; // Ecological extinction horizon
            case "GEOENGINEERING", "DISASTER_GEOENGINEERING" -> 730; // Stratospheric aerosol deployment
            case "ALIEN_CONTACT", "DISASTER_ALIEN_CONTACT" -> -1; // Permanent civilizational paradigm shift
            case "DOME_BREACH", "LAVA_TUBE_COLLAPSE" -> 1; // Prompt habitat structural failure
            case "ECLSS_FAILURE" -> 30; // Life support system degradation
            case "AEROSTAT_PUNCTURE" -> 14; // Buoyancy loss
            case "LEADER_MILITARY_CONQUEROR", "LEADER_TOTALITARIAN_PURGER" -> 7300; // 20-year reign
            case "LEADER_INFRASTRUCTURE_BUILDER", "LEADER_HYDRAULIC_AGRARIAN_INNOVATOR" -> 10950; // 30-year infrastructure lifecycle
            case "LEADER_INSTITUTIONAL_REFORMER", "LEADER_MORAL_RELIGIOUS_SAGE" -> 14600; // 40-year generational reform
            default -> 30;
        };
    }

    /**
     * Checks if this event represents an irreversible permanent physical or institutional milestone.
     *
     * @return {@code true} if duration is permanent (<= 0)
     */
    public boolean isPermanent() {
        return durationDays <= 0;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public int getMonth() {
        return month;
    }

    public void setMonth(int month) {
        this.month = Math.max(1, Math.min(12, month));
    }

    public int getDay() {
        return day;
    }

    public void setDay(int day) {
        this.day = Math.max(1, Math.min(31, day));
    }

    @Override
    public SimulationDate getStartDate() {
        return SimulationDate.of(this.year, this.month, this.day);
    }

    @Override
    public SimulationDate getEndDate() {
        return getStartDate().plusDays(Math.max(1, this.durationDays));
    }

    /**
     * Converts a calendar date into an absolute continuous Julian simulation day index
     * matching {@link SimulationDate} (365.25 days/year, 30.4375 days/month).
     *
     * @param year calendar year (negative for BCE)
     * @param month calendar month (1-12)
     * @param day calendar day of month (1-30)
     * @return absolute simulation day index
     */
    public static long toAbsoluteDays(int year, int month, int day) {
        return SimulationDate.of(year, month, day).toAbsoluteDays();
    }

    /**
     * Returns the absolute simulation start day index.
     *
     * @return absolute start day
     */
    @Override
    public long getAbsoluteStartDays() {
        return getStartDate().toAbsoluteDays();
    }

    /**
     * Returns the absolute simulation expiration day index.
     *
     * @return absolute end day
     */
    @Override
    public long getAbsoluteEndDays() {
        return getEndDate().toAbsoluteDays();
    }

    /**
     * Checks if this event is due based on continuous linear date comparison.
     * Guaranteed to trigger even with coarse discrete time steps (e.g. 7-day or 30-day ticks).
     *
     * @param currentYear simulation year
     * @param currentMonth simulation month (0-11 or 1-12)
     * @param currentDay simulation day of month (1-30/31)
     * @return {@code true} if current date reaches or passes the event start date
     */
    @Override
    public boolean isDue(int currentYear, int currentMonth, int currentDay) {
        int normSimMonth = (currentMonth < 12) ? (currentMonth + 1) : currentMonth;
        SimulationDate current = SimulationDate.of(currentYear, normSimMonth, currentDay);
        return current.isAtOrAfter(getStartDate());
    }

    /**
     * Checks if this event is still actively ongoing at the given simulation date.
     *
     * @param currentYear simulation year
     * @param currentMonth simulation month (0-11 or 1-12)
     * @param currentDay simulation day of month (1-30/31)
     * @return {@code true} if within active start and end date window
     */
    @Override
    public boolean isActive(int currentYear, int currentMonth, int currentDay) {
        int normSimMonth = (currentMonth < 12) ? (currentMonth + 1) : currentMonth;
        SimulationDate current = SimulationDate.of(currentYear, normSimMonth, currentDay);
        return current.isAtOrAfter(getStartDate()) && current.isBefore(getEndDate());
    }

    /**
     * Checks if this event has fully expired and should cease affecting the simulation.
     *
     * @param currentYear simulation year
     * @param currentMonth simulation month (0-11 or 1-12)
     * @param currentDay simulation day of month (1-30)
     * @return {@code true} if simulation date has reached or passed expiration date
     */
    @Override
    public boolean isExpired(int currentYear, int currentMonth, int currentDay) {
        int normSimMonth = (currentMonth < 12) ? (currentMonth + 1) : currentMonth;
        SimulationDate current = SimulationDate.of(currentYear, normSimMonth, currentDay);
        return current.isAtOrAfter(getEndDate());
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public double getDepth() {
        return depth;
    }

    public void setDepth(double depth) {
        this.depth = depth;
    }

    public double getMagnitude() {
        return magnitude;
    }

    public void setMagnitude(double magnitude) {
        this.magnitude = (magnitude > 0.0 && magnitude <= 1.0) ? (magnitude * 10.0) : magnitude;
    }

    public EventCategory getCategory() {
        if (category == null) {
            category = inferCategoryFromType(type);
        }
        return category;
    }

    public void setCategory(EventCategory category) {
        this.category = category != null ? category : inferCategoryFromType(type);
    }

    public int getDurationDays() {
        return durationDays;
    }

    public void setDurationDays(int durationDays) {
        this.durationDays = durationDays;
    }

    @Override
    public String getId() {
        return (type != null ? type : "EVENT") + "_" + year + "_" + month + "_" + day + "_" + (name != null ? name.hashCode() : 0);
    }

    @Override
    public String getTitle() {
        return name != null ? name : type;
    }

    @Override
    public double getTemporalIntensity(int currentYear, int currentMonth, int currentDay) {
        if (!isActive(currentYear, currentMonth, currentDay)) {
            return 0.0;
        }
        if (durationDays <= 0) {
            return 1.0;
        }
        int normSimMonth = (currentMonth < 12) ? (currentMonth + 1) : currentMonth;
        long elapsedDays = toAbsoluteDays(currentYear, normSimMonth, currentDay) - getAbsoluteStartDays();
        double progress = Math.clamp((double) elapsedDays / (double) durationDays, 0.0, 1.0);

        String upperType = type != null ? type.toUpperCase(Locale.ROOT) : "";
        if (upperType.contains("PANDEMIC") || upperType.contains("PLAGUE")) {
            // Realistic epidemiological bell curve: sin^2(pi * progress)
            return Math.sin(Math.PI * progress);
        } else if (upperType.contains("VOLCANO") || upperType.contains("NUCLEAR")) {
            // Stratospheric exponential decay: max at inception, then exponential decay
            return Math.exp(-2.5 * progress);
        } else {
            // Smooth C1 Hermite envelope
            return 1.0 - (progress * progress * (3.0 - 2.0 * progress));
        }
    }

    /** @return {@code true} if explicitly injected by the user (e.g., God Mode) */
    public boolean isUserInjected() {
        return userInjected;
    }

    /** @param userInjected {@code true} to mark as user/God-Mode injected */
    public void setUserInjected(boolean userInjected) {
        this.userInjected = userInjected;
    }

    /** @return canonical deduplication key used by {@code H3BufferAndEventCoordinator} */
    public String computeScenarioEventKey() {
        return name + "_" + year + "_" + month + "_" + day + "_" + type;
    }

    @Override
    public String toString() {
        String durStr = isPermanent() ? "Permanent (∞)" : durationDays + " d";
        return String.format(Locale.ROOT, "%s (%d) [%.2f°, %.2f° Mag: %.1f, Dur: %s]", name, year, latitude, longitude, magnitude, durStr);
    }
}
