/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.database;

import org.ether.society.model.HabitatType;

/**
 * Superclass encapsulating cryospheric surface dynamics, coastal engineering flags,
 * extraterrestrial pressurized habitat infrastructure, 7-cohort demographic age pyramids,
 * epidemiological SEIR compartments, and linguistic diffusion state for {@link H3Cell}.
 *
 * <p>All numeric and boolean fields are stored as unboxed primitives to eliminate heap
 * object-header overhead across planetary hexagonal meshes.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 * @see H3Cell
 */
public abstract class H3CellSocioDemographicBase {

    // --- Dynamic Climate, Cryosphere & Coastal Surface Physics ---
    private double dynamicAlbedo = 0.30;
    private double iceSheetThicknessMeters = 0.0;
    private double crustalDeflectionMeters = 0.0;
    private double seaLevelOffsetMeters = 0.0;
    private boolean isCoastal = false;
    private double coastalMarineResource = 0.0;
    private boolean isPolder = false;
    private boolean hasDam = false;
    private boolean hasFloatingInfrastructure = false;

    // --- Extraterrestrial Pressurized Habitats & Infrastructure ---
    private HabitatType habitatType = HabitatType.NONE;
    private int habitatTier = 0;
    private double habitatCapacity = 0.0;
    private double habitatIntegrity = 1.0;
    private double habitatEnergyKw = 0.0;
    private double habitatAgeYears = 0.0;

    // --- Detailed Demographic Age Pyramid (7 Fine-Grained Cohorts) ---
    protected boolean agePyramidDirty = true;
    protected int pop0to4 = 0;
    protected int pop5to14 = 0;
    protected int pop15to24 = 0;
    protected int pop25to49 = 0;
    protected int pop50to64 = 0;
    protected int pop65to79 = 0;
    protected int pop80Plus = 0;

    // --- Demographic Cohort Aggregations ---
    protected int popYouth = 0;
    protected int popAdult = 0;
    protected int popElderly = 0;

    // --- Epidemiological SEIR Model State ---
    private int epidemicInfected = 0;
    private int epidemicRecovered = 0;
    private String activePathogenName = null;

    // --- Linguistic & Cultural Diffusion ---
    private String languageGroup = "Proto-Human";
    private double linguisticDrift = 0.0;

    /**
     * Hook invoked when age-cohort subdivisions are lazily queried after a total population update.
     */
    protected abstract void ensureAgePyramidInitialized();

    /**
     * Gets the 7-segment demographic age pyramid cohorts as an array:
     * {@code [0..4, 5..14, 15..24, 25..49, 50..64, 65..79, 80+]}.
     *
     * @return 7-element array containing population counts for each age cohort
     */
    public int[] getAgePyramid() {
        if (agePyramidDirty) {
            ensureAgePyramidInitialized();
            agePyramidDirty = false;
        }
        return new int[] {
            pop0to4, pop5to14, pop15to24, pop25to49, pop50to64, pop65to79, pop80Plus
        };
    }

    /** @return youth population count (ages 0-14) */
    public Integer getPopYouth() {
        if (agePyramidDirty) {
            ensureAgePyramidInitialized();
            agePyramidDirty = false;
        }
        return popYouth;
    }

    /** @param popYouth youth population count (ages 0-14) */
    public void setPopYouth(Integer popYouth) {
        this.popYouth = popYouth != null ? popYouth : 0;
        this.agePyramidDirty = false;
    }

    /** @return adult population count (ages 15-64) */
    public Integer getPopAdult() {
        if (agePyramidDirty) {
            ensureAgePyramidInitialized();
            agePyramidDirty = false;
        }
        return popAdult;
    }

    /** @param popAdult adult population count (ages 15-64) */
    public void setPopAdult(Integer popAdult) {
        this.popAdult = popAdult != null ? popAdult : 0;
        this.agePyramidDirty = false;
    }

    /** @return elderly population count (ages 65+) */
    public Integer getPopElderly() {
        if (agePyramidDirty) {
            ensureAgePyramidInitialized();
            agePyramidDirty = false;
        }
        return popElderly;
    }

    /** @param popElderly elderly population count (ages 65+) */
    public void setPopElderly(Integer popElderly) {
        this.popElderly = popElderly != null ? popElderly : 0;
        this.agePyramidDirty = false;
    }

    /** @return dynamic surface albedo $\alpha \in [0.06, 0.85]$ */
    public Double getDynamicAlbedo() { return dynamicAlbedo; }
    /** @param dynamicAlbedo dynamic surface albedo */
    public void setDynamicAlbedo(Double dynamicAlbedo) { this.dynamicAlbedo = dynamicAlbedo != null ? dynamicAlbedo : 0.30; }

    /** @return cohort 0-4 headcount */
    public Integer getPop0to4() { return pop0to4; }
    /** @param val cohort 0-4 headcount */
    public void setPop0to4(Integer val) { this.pop0to4 = val != null ? val : 0; this.agePyramidDirty = false; }

    /** @return cohort 5-14 headcount */
    public Integer getPop5to14() { return pop5to14; }
    /** @param val cohort 5-14 headcount */
    public void setPop5to14(Integer val) { this.pop5to14 = val != null ? val : 0; }

    /** @return cohort 15-24 headcount */
    public Integer getPop15to24() { return pop15to24; }
    /** @param val cohort 15-24 headcount */
    public void setPop15to24(Integer val) { this.pop15to24 = val != null ? val : 0; }

    /** @return cohort 25-49 headcount */
    public Integer getPop25to49() { return pop25to49; }
    /** @param val cohort 25-49 headcount */
    public void setPop25to49(Integer val) { this.pop25to49 = val != null ? val : 0; }

    /** @return cohort 50-64 headcount */
    public Integer getPop50to64() { return pop50to64; }
    /** @param val cohort 50-64 headcount */
    public void setPop50to64(Integer val) { this.pop50to64 = val != null ? val : 0; }

    /** @return cohort 65-79 headcount */
    public Integer getPop65to79() { return pop65to79; }
    /** @param val cohort 65-79 headcount */
    public void setPop65to79(Integer val) { this.pop65to79 = val != null ? val : 0; }

    /** @return cohort 80+ headcount */
    public Integer getPop80Plus() { return pop80Plus; }
    /** @param val cohort 80+ headcount */
    public void setPop80Plus(Integer val) { this.pop80Plus = val != null ? val : 0; }

    /** @return SEIR infected headcount */
    public Integer getEpidemicInfected() { return epidemicInfected; }
    /** @param val SEIR infected headcount */
    public void setEpidemicInfected(Integer val) { this.epidemicInfected = val != null ? val : 0; }

    /** @return SEIR recovered headcount */
    public Integer getEpidemicRecovered() { return epidemicRecovered; }
    /** @param val SEIR recovered headcount */
    public void setEpidemicRecovered(Integer val) { this.epidemicRecovered = val != null ? val : 0; }

    /** @return active pathogen name or {@code null} */
    public String getActivePathogenName() { return activePathogenName; }
    /** @param name active pathogen name */
    public void setActivePathogenName(String name) { this.activePathogenName = name; }

    /** @return linguistic macro-group name */
    public String getLanguageGroup() { return languageGroup; }
    /** @param lang linguistic macro-group name */
    public void setLanguageGroup(String lang) { this.languageGroup = lang; }

    /** @return cumulative linguistic drift index */
    public Double getLinguisticDrift() { return linguisticDrift; }
    /** @param drift cumulative linguistic drift index */
    public void setLinguisticDrift(Double drift) { this.linguisticDrift = drift != null ? drift : 0.0; }

    /** @return ice sheet thickness in meters */
    public Double getIceSheetThicknessMeters() { return iceSheetThicknessMeters; }
    /** @param iceSheetThicknessMeters ice sheet thickness in meters */
    public void setIceSheetThicknessMeters(Double iceSheetThicknessMeters) {
        this.iceSheetThicknessMeters = iceSheetThicknessMeters != null ? iceSheetThicknessMeters : 0.0;
    }

    /** @return crustal isostatic deflection in meters */
    public Double getCrustalDeflectionMeters() { return crustalDeflectionMeters; }
    /** @param crustalDeflectionMeters crustal isostatic deflection in meters */
    public void setCrustalDeflectionMeters(Double crustalDeflectionMeters) {
        this.crustalDeflectionMeters = crustalDeflectionMeters != null ? crustalDeflectionMeters : 0.0;
    }

    /** @return sea level offset in meters */
    public Double getSeaLevelOffsetMeters() { return seaLevelOffsetMeters; }
    /** @param seaLevelOffsetMeters sea level offset in meters */
    public void setSeaLevelOffsetMeters(Double seaLevelOffsetMeters) {
        this.seaLevelOffsetMeters = seaLevelOffsetMeters != null ? seaLevelOffsetMeters : 0.0;
    }

    /** @return {@code true} if cell is coastal */
    public Boolean getIsCoastal() { return isCoastal; }
    /** @param isCoastal whether cell is coastal */
    public void setIsCoastal(Boolean isCoastal) { this.isCoastal = Boolean.TRUE.equals(isCoastal); }

    /** @return coastal marine resource stock ($\text{GJ}$) */
    public Double getCoastalMarineResource() { return coastalMarineResource; }
    /** @param coastalMarineResource coastal marine resource stock */
    public void setCoastalMarineResource(Double coastalMarineResource) {
        this.coastalMarineResource = coastalMarineResource != null ? coastalMarineResource : 0.0;
    }

    /** @return {@code true} if reclaimed polder */
    public Boolean getIsPolder() { return isPolder; }
    /** @param isPolder whether cell is reclaimed polder */
    public void setIsPolder(Boolean isPolder) { this.isPolder = Boolean.TRUE.equals(isPolder); }

    /** @return {@code true} if hydraulic dam is present */
    public Boolean getHasDam() { return hasDam; }
    /** @param hasDam whether hydraulic dam is present */
    public void setHasDam(Boolean hasDam) { this.hasDam = Boolean.TRUE.equals(hasDam); }

    /** @return {@code true} if floating infrastructure is present */
    public Boolean getHasFloatingInfrastructure() { return hasFloatingInfrastructure; }
    /** @param hasFloatingInfrastructure whether floating infrastructure is present */
    public void setHasFloatingInfrastructure(Boolean hasFloatingInfrastructure) {
        this.hasFloatingInfrastructure = Boolean.TRUE.equals(hasFloatingInfrastructure);
    }

    /** @return pressurized habitat type */
    public HabitatType getHabitatType() { return habitatType != null ? habitatType : HabitatType.NONE; }
    /** @param habitatType pressurized habitat type */
    public void setHabitatType(HabitatType habitatType) {
        this.habitatType = habitatType != null ? habitatType : HabitatType.NONE;
    }

    /** @return habitat engineering tier */
    public Integer getHabitatTier() { return habitatTier; }
    /** @param habitatTier habitat engineering tier */
    public void setHabitatTier(Integer habitatTier) { this.habitatTier = habitatTier != null ? habitatTier : 0; }

    /** @return habitat population capacity */
    public Double getHabitatCapacity() { return habitatCapacity; }
    /** @param habitatCapacity habitat population capacity */
    public void setHabitatCapacity(Double habitatCapacity) {
        this.habitatCapacity = habitatCapacity != null ? Math.max(0.0, habitatCapacity) : 0.0;
    }

    /** @return habitat structural integrity $\in [0.0, 1.0]$ */
    public Double getHabitatIntegrity() { return habitatIntegrity; }
    /** @param habitatIntegrity habitat structural integrity */
    public void setHabitatIntegrity(Double habitatIntegrity) {
        this.habitatIntegrity = habitatIntegrity != null ? Math.clamp(habitatIntegrity, 0.0, 1.0) : 1.0;
    }

    /** @return habitat power consumption in $\text{kW}$ */
    public Double getHabitatEnergyKw() { return habitatEnergyKw; }
    /** @param habitatEnergyKw habitat power consumption in $\text{kW}$ */
    public void setHabitatEnergyKw(Double habitatEnergyKw) {
        this.habitatEnergyKw = habitatEnergyKw != null ? Math.max(0.0, habitatEnergyKw) : 0.0;
    }

    /** @return habitat age in Julian years */
    public Double getHabitatAgeYears() { return habitatAgeYears; }
    /** @param habitatAgeYears habitat age in Julian years */
    public void setHabitatAgeYears(Double habitatAgeYears) {
        this.habitatAgeYears = habitatAgeYears != null ? Math.max(0.0, habitatAgeYears) : 0.0;
    }

    // --- Zero-Overhead Unboxed Accessors ---
    public double getDynamicAlbedoOr(double defaultValue) { return dynamicAlbedo; }
    public double getIceSheetThicknessMetersOr(double defaultValue) { return iceSheetThicknessMeters; }
    public double getCrustalDeflectionMetersOr(double defaultValue) { return crustalDeflectionMeters; }
    public double getSeaLevelOffsetMetersOr(double defaultValue) { return seaLevelOffsetMeters; }
    public double getCoastalMarineResourceOr(double defaultValue) { return coastalMarineResource; }
    public double getHabitatCapacityOr(double defaultValue) { return habitatCapacity; }
    public double getHabitatIntegrityOr(double defaultValue) { return habitatIntegrity; }
    public double getHabitatEnergyKwOr(double defaultValue) { return habitatEnergyKw; }
    public double getHabitatAgeYearsOr(double defaultValue) { return habitatAgeYears; }
    public double getLinguisticDriftOr(double defaultValue) { return linguisticDrift; }
    public int getHabitatTierOr(int defaultValue) { return habitatTier; }
    public int getPop0to4Or(int defaultValue) { return pop0to4; }
    public int getPop5to14Or(int defaultValue) { return pop5to14; }
    public int getPop15to24Or(int defaultValue) { return pop15to24; }
    public int getPop25to49Or(int defaultValue) { return pop25to49; }
    public int getPop50to64Or(int defaultValue) { return pop50to64; }
    public int getPop65to79Or(int defaultValue) { return pop65to79; }
    public int getPop80PlusOr(int defaultValue) { return pop80Plus; }
    public int getPopYouthOr(int defaultValue) { return popYouth; }
    public int getPopAdultOr(int defaultValue) { return popAdult; }
    public int getPopElderlyOr(int defaultValue) { return popElderly; }
    public int getEpidemicInfectedOr(int defaultValue) { return epidemicInfected; }
    public int getEpidemicRecoveredOr(int defaultValue) { return epidemicRecovered; }
}
