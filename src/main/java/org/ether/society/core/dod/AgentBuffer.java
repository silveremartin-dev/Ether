package org.ether.society.core.dod;

/**
 * High-performance Data-Oriented Storage for demographic nodes (cohorts).
 * Uses SOA (Structure of Arrays) pattern for GPU compatibility.
 */
public class AgentBuffer {
    /** Internal state: capacity (int). */
    private final int capacity;
    /** Active slot high-water mark (exclusive upper bound of occupied cohorts, 0 = unknown/full capacity). */
    private int activeHighWaterMark = -1;
    private boolean fullNativeStateDirty = true;
    
    // Position & Identification
    private final int[] hexIds; // Index into WorldBuffer
    /** Internal state: h3indexes (long[]). */
    private final long[] h3Indexes;
    
    // Core Demography (4-stage Leslie age structure + generational-memory perceived IMR)
    private final float[] mass;          // Population density
    private final float[] energy;        // Internal energy stock
    private final float[] sigmaCost;     // Entropy/Structure cost
    private final float[] perceivedImr;  // Generational-memory perceived infant mortality rate (Becker/Caldwell)
    private final float[] age;           // Mean age of the cohort (years, derived from 4 Leslie stages)
    private final float[] births;        // Number of births since last cycle
    private final float[] deaths;        // Number of deaths since last cycle
    private final int[] generationCount;
    private final float[] ageStage0_14;  // Fraction of cohort mass in juvenile stage [0, 14] yr
    private final float[] ageStage15_44; // Fraction of cohort mass in reproductive stage [15, 44] yr
    private final float[] ageStage45_64; // Fraction of cohort mass in mature adult stage [45, 64] yr
    private final float[] ageStage65Plus;// Fraction of cohort mass in senescent stage [65+] yr
    
    // Genetic Tensor (4 dimensions)
    private final float[][] genetics;
    
    // Cultural Tensor (configurable dimensions)
    private final float[][] culture;

    /**
     * Agent buffer.
     *
     * @param capacity the capacity parameter (int)
     */
    public AgentBuffer(int capacity) {
        this(capacity, 9);
    }

    /**
     * Agent buffer with customizable cultural tensor dimensions.
     *
     * @param capacity the capacity parameter (int)
     * @param cultureDimensions the number of cultural tensor dimensions (clamped between 4 and 32)
     */
    public AgentBuffer(int capacity, int cultureDimensions) {
        this.capacity = capacity;
        this.hexIds = new int[capacity];
        this.h3Indexes = new long[capacity];
        
        this.mass = new float[capacity];
        this.energy = new float[capacity];
        this.sigmaCost = new float[capacity];
        this.perceivedImr = new float[capacity];
        this.age = new float[capacity];
        this.births = new float[capacity];
        this.deaths = new float[capacity];
        this.generationCount = new int[capacity];
        this.ageStage0_14 = new float[capacity];
        this.ageStage15_44 = new float[capacity];
        this.ageStage45_64 = new float[capacity];
        this.ageStage65Plus = new float[capacity];
        
        this.genetics = new float[4][capacity];
        int cDims = Math.max(4, Math.min(32, cultureDimensions));
        this.culture = new float[cDims][capacity];
        
        // Initialize with -1 to indicate empty slot
        for (int i = 0; i < capacity; i++) {
            hexIds[i] = -1;
        }
    }

    /**
     * Get capacity.
     *
     * @return the resulting computation or state reference
     */
    public int getCapacity() { return capacity; }

    /**
     * Returns the effective active upper bound for iterating over occupied cohort slots.
     * Falls back to {@link #capacity} when no high-water mark has been recorded (e.g. direct array initialization in tests).
     *
     * @return exclusive upper bound in {@code [0, capacity]}
     */
    public int getActiveSlotLimit() {
        return activeHighWaterMark >= 0 ? Math.min(capacity, activeHighWaterMark) : capacity;
    }

    /**
     * Explicitly sets the active cohort high-water mark after bulk initialization.
     *
     * @param highWaterMark exclusive upper bound of occupied cohort slots
     */
    public void setActiveHighWaterMark(int highWaterMark) {
        this.activeHighWaterMark = Math.clamp(highWaterMark, 0, capacity);
    }

    /** @return true if non-mass cohort fields (culture, genetics, age stages) were modified in Java since last native sync */
    public boolean isFullNativeStateDirty() { return fullNativeStateDirty; }

    /** Marks full cohort state dirty so the next native sync uploads all cohort arrays. */
    public void markFullNativeStateDirty() { this.fullNativeStateDirty = true; }

    /** Clears the full cohort state dirty flag after native sync. */
    public void clearFullNativeStateDirty() { this.fullNativeStateDirty = false; }

    /**
     * Advances the active high-water mark when a cohort slot at {@code slotIndex} is newly populated.
     *
     * @param slotIndex newly occupied cohort slot index
     */
    public void recordActiveSlot(int slotIndex) {
        if (slotIndex >= 0 && slotIndex + 1 > activeHighWaterMark) {
            activeHighWaterMark = Math.min(capacity, slotIndex + 1);
        }
    }
    /**
     * Get hex ids.
     *
     * @return the resulting computation or state reference
     */
    public int[] getHexIds() { return hexIds; }
    /**
     * Get h3indexes.
     *
     * @return the resulting computation or state reference
     */
    public long[] getH3Indexes() { return h3Indexes; }
    
    /**
     * Get mass.
     *
     * @return the resulting computation or state reference
     */
    public float[] getMass() { return mass; }
    /**
     * Get energy.
     *
     * @return the resulting computation or state reference
     */
    public float[] getEnergy() { return energy; }
    /**
     * Get sigma cost.
     *
     * @return the resulting computation or state reference
     */
    public float[] getSigmaCost() { return sigmaCost; }
    /** @return generational-memory perceived infant mortality rate per cohort */
    public float[] getPerceivedImr() { return perceivedImr; }
    /** @return juvenile [0, 14] yr mass fraction per cohort */
    public float[] getAgeStage0_14() { return ageStage0_14; }
    /** @return reproductive [15, 44] yr mass fraction per cohort */
    public float[] getAgeStage15_44() { return ageStage15_44; }
    /** @return mature adult [45, 64] yr mass fraction per cohort */
    public float[] getAgeStage45_64() { return ageStage45_64; }
    /** @return senescent [65+] yr mass fraction per cohort */
    public float[] getAgeStage65Plus() { return ageStage65Plus; }

    /**
     * Get age.
     *
     * @return the resulting computation or state reference
     */
    public float[] getAge() { return age; }
    /**
     * Get births.
     *
     * @return the resulting computation or state reference
     */
    public float[] getBirths() { return births; }
    /**
     * Get deaths.
     *
     * @return the resulting computation or state reference
     */
    public float[] getDeaths() { return deaths; }
    /**
     * Get generation count.
     *
     * @return the resulting computation or state reference
     */
    public int[] getGenerationCount() { return generationCount; }
    
    /**
     * Get genetics.
     *
     * @return the resulting computation or state reference
     */
    public float[][] getGenetics() { return genetics; }
    /**
     * Get culture.
     *
     * @return the resulting computation or state reference
     */
    public float[][] getCulture() { return culture; }
}
