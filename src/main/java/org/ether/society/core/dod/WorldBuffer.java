package org.ether.society.core.dod;

import org.ether.society.database.components.BiomassState;
import org.ether.society.database.components.ClimateState;
import org.ether.society.database.components.DemographicState;
import org.ether.society.database.components.MineralState;
import org.ether.society.model.Biome;
import org.ether.society.core.math.SmoothMath;

/**
 * High-performance Data-Oriented Storage for world hexagonal grid.
 * Uses flat primitive arrays (AOSOA pattern) for GPU compatibility.
 */
public class WorldBuffer {
    /** Number of allocated hexagonal cells in this contiguous buffer. */
    private final int capacity;
    
    /** Uber H3 64-bit spatial index for each cell slot. */
    private final long[] h3Indexes;
    /** Precomputed Ring-1 topological neighbor slot indices {@code [capacity][6]} for \(O(1)\) stencil operations. */
    private final int[] neighborIndexes; // Flat stride-6 H3 Ring-1 neighbor indices (cell * 6 + dir)
    
    /** Mean surface elevation relative to Mean Sea Level (\(\text{m}\)). */
    private final float[] elevation;
    private final float[] temperature;
    private final float[] rainfall;
    private final byte[] biomes;
    private final float[] foodResource;
    private final float[] waterResource;
    private final float[] woodResource;
    private final float[] metalResource;
    private final float[] clayResource;
    private final float[] resourceCoal;
    private final float[] resourceOil;
    private final float[] resourceGas;
    private final float[] resourceUranium;
    private final float[] freshwaterAquifer;
    private final float[] soilDepth;
    private final float[] soilOrganicCarbon;
    private final float[] commercialFluxVolume;
    private final float[] humanPopulation;
    private final float[] biomassLivestock;
    private final float[] biomassFish;
    private final float[] biomassAgriculture;
    private final float[] biomassNatural;
    private final float[] energyWind;
    private final float[] energySolar;
    /** Thermal combustion energy from biomass and fossil fuels (\(\text{GJ/yr}\)). */
    private final float[] energyFire;
    /** Coerced human somatic labor work flux (\(\text{GJ/yr}\)). */
    private final float[] energySlaves;
    /** Endosomatic metabolic caloric energy consumed by the population (\(\text{GJ/yr}\)). */
    private final float[] energyFoodConsumed;
    
    /** Cohort life expectancy at birth \(e_0\) (\(\text{years}\)). */
    private final float[] lifespan;
    /** Total fertility rate (\(\text{births/woman}\)). */
    private final float[] fertility;
    /** Lorenz wealth and caloric distribution Gini coefficient \(\in [0, 1]\). */
    private final float[] giniIndex;
    /** Accumulated physical built capital stock \(K\) (\(\text{kg}\)). */
    private final float[] resourceCapital;
    
    /** Finite-volume thermodynamic migration and logistics pressure gradient. */
    private final float[] fluxPressure;
    /** Local commodity clearing price index. */
    private final float[] localPrice;
    /** Granary and silo preservation storage capacity (\(\text{GJ}\)). */
    private final float[] storage;
    /** Tainter administrative and institutional complexity index \(\in [0, 1]\). */
    private final float[] institutionalComplexity;
    /** Cumulative ecotoxicological and persistent industrial pollution level. */
    private final float[] pollutionLevel;
    /** Non-rival accumulated cultural/technical information density (\(\text{bits/individual}\); LIM-06). */
    private final float[] informationBits;
    /** Actual simulated fossil and nuclear thermal energy flux (\(\text{GJ/yr}\)). */
    private final float[] fossilEnergyFlux;
    /** Actual simulated annual metal smelting/extraction flux (\(\text{t/yr}\)). */
    private final float[] metalExtractionFlux;
    /** Baseline initial wild natural biomass snapshot (\(\text{t}\)), NaN until captured at \(t = t_0\). */
    private final float[] baselineBiomassNatural;
    /** Guards {@link #captureInitialBiomassNaturalIfUnset()} so it is O(1) after tick 0. */
    private boolean initialBiomassNaturalCaptured = false;

    /** Allometric organism profile governing metabolic scaling across cells. */
    private org.ether.society.model.OrganismBiophysicalProfile organismProfile = org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS;

    /** Empirical baseline temperature snapshot per cell (^{\circ}\text{C}), NaN until captured on first encounter. */
    private final float[] baselineTemperature;
    private final float[] cellAreaKm2;
    private final float[] latitudes;
    private final float[] longitudes;
    private double planetRadiusKm = org.ether.society.model.PhysicalConstants.EARTH_RADIUS_KM;
    private double currentYear = 2000.0;
    private double lastTickDtYears = 1.0 / 12.0;
    private long simulationTick = 0L;
    private boolean demographicKernelManaged = false;
    private boolean hostileEnvironment = false;

    /**
     * Allocates a contiguous Structure-of-Arrays (SoA) world buffer for {@code capacity} hexagonal cells.
     *
     * @param capacity total number of H3 cells to allocate
     */
    public WorldBuffer(int capacity) {
        this.capacity = capacity;
        this.h3Indexes = new long[capacity];
        this.latitudes = new float[capacity];
        this.longitudes = new float[capacity];
        java.util.Arrays.fill(this.latitudes, Float.NaN);
        java.util.Arrays.fill(this.longitudes, Float.NaN);
        this.neighborIndexes = new int[capacity * 6];
        java.util.Arrays.fill(this.neighborIndexes, -1);
        this.elevation = new float[capacity];
        this.temperature = new float[capacity];
        this.rainfall = new float[capacity];
        this.biomes = new byte[capacity];
        
        this.foodResource = new float[capacity];
        this.waterResource = new float[capacity];
        this.woodResource = new float[capacity];
        this.metalResource = new float[capacity];
        this.clayResource = new float[capacity];
        this.resourceCoal = new float[capacity];
        this.resourceOil = new float[capacity];
        this.resourceGas = new float[capacity];
        this.resourceUranium = new float[capacity];
        this.freshwaterAquifer = new float[capacity];
        this.soilDepth = new float[capacity];
        this.soilOrganicCarbon = new float[capacity];
        this.commercialFluxVolume = new float[capacity];
        
        this.humanPopulation = new float[capacity];
        this.biomassLivestock = new float[capacity];
        this.biomassFish = new float[capacity];
        this.biomassAgriculture = new float[capacity];
        this.biomassNatural = new float[capacity];
        
        this.energyWind = new float[capacity];
        this.energySolar = new float[capacity];
        this.energyFire = new float[capacity];
        this.energySlaves = new float[capacity];
        this.energyFoodConsumed = new float[capacity];
        
        this.lifespan = new float[capacity];
        this.fertility = new float[capacity];
        this.giniIndex = new float[capacity];
        this.resourceCapital = new float[capacity];
        
        this.fluxPressure = new float[capacity];
        this.localPrice = new float[capacity];
        this.storage = new float[capacity];
        this.institutionalComplexity = new float[capacity];
        this.pollutionLevel = new float[capacity];
        this.informationBits = new float[capacity];
        this.fossilEnergyFlux = new float[capacity];
        this.metalExtractionFlux = new float[capacity];
        this.baselineBiomassNatural = new float[capacity];
        this.baselineTemperature = new float[capacity];
        this.cellAreaKm2 = new float[capacity];
        java.util.Arrays.fill(this.baselineTemperature, Float.NaN);
        java.util.Arrays.fill(this.baselineBiomassNatural, Float.NaN);
    }

    // Getters for arrays (to be used by kernels)
    
    /** @return number of allocated hexagonal cells */
    public int getCapacity() { return capacity; }
    /** @return 64-bit H3 spatial index array */
    public long[] getH3Indexes() { return h3Indexes; }
    /** @return flat stride-6 H3 neighbor index array ({@code neighbors[cell * 6 + dir]}, {@code -1} if absent) */
    public int[] getNeighborIndexes() { return neighborIndexes; }
    /** @return cached cell center latitudes in degrees (NaN until populated) */
    public float[] getLatitudes() { return latitudes; }
    /** @return cached cell center longitudes in degrees (NaN until populated) */
    public float[] getLongitudes() { return longitudes; }
    /** Resolves cached cell latitude in degrees, lazily caching via H3 if uninitialized. */
    public double getLatitude(int index) {
        if (index < 0 || index >= capacity) return 0.0;
        float lat = latitudes[index];
        if (!Float.isNaN(lat)) return lat;
        long h3 = h3Indexes[index];
        if (h3 == 0L) return 0.0;
        try {
            com.uber.h3core.util.LatLng ll = org.ether.society.h3.H3Service.getInstance().cellToLatLng(h3);
            latitudes[index] = (float) ll.lat;
            longitudes[index] = (float) ll.lng;
            return ll.lat;
        } catch (Exception ignored) { return 0.0; }
    }
    /** Resolves cached cell longitude in degrees, lazily caching via H3 if uninitialized. */
    public double getLongitude(int index) {
        if (index < 0 || index >= capacity) return 0.0;
        float lng = longitudes[index];
        if (!Float.isNaN(lng)) return lng;
        getLatitude(index);
        return Float.isNaN(longitudes[index]) ? 0.0 : longitudes[index];
    }
    /** @return neighbor cell slot at {@code (cell, dir)} or {@code -1} */
    public int getNeighborIndex(int cell, int dir) { return neighborIndexes[cell * 6 + dir]; }
    /** Sets neighbor cell slot at {@code (cell, dir)}. */
    public void setNeighborIndex(int cell, int dir, int neighbor) { neighborIndexes[cell * 6 + dir] = neighbor; }
    /** Sets up to 6 Ring-1 neighbors for {@code cell}, padding unused slots with {@code -1}. */
    public void setNeighbors(int cell, int... neighbors) {
        int base = cell * 6;
        for (int k = 0; k < 6; k++) neighborIndexes[base + k] = (neighbors != null && k < neighbors.length) ? neighbors[k] : -1;
    }
    /** @return topographic elevation buffer in meters above sea level (m) */
    public float[] getElevation() { return elevation; }
    /** @return thermodynamic mean annual surface temperature buffer in degrees Celsius (°C) */
    public float[] getTemperature() { return temperature; }
    /** @return annual precipitation rainfall buffer in millimeters per year (mm/yr) */
    public float[] getRainfall() { return rainfall; }
    /** @return discrete biome categorical classification ordinal identifiers */
    public byte[] getBiomes() { return biomes; }
    /** @return local available edible food stockpile in Gigajoules (GJ) */
    public float[] getFoodResource() { return foodResource; }
    /** @return local available potable freshwater flux buffer (10³ m³) */
    public float[] getWaterResource() { return waterResource; }
    /** @return local standing timber / combustible fuelwood biomass buffer in metric tonnes (t) */
    public float[] getWoodResource() { return woodResource; }
    /** @return accessible structural and industrial metal reserves buffer in metric tonnes (t) */
    public float[] getMetalResource() { return metalResource; }
    /** @return ceramic clay and earthen structural minerals buffer in metric tonnes (t) */
    public float[] getClayResource() { return clayResource; }
    /** @return total human / conscious living agent population count (individuals) */
    public float[] getHumanPopulation() { return humanPopulation; }
    /** @return domesticated livestock biomass stock in metric tonnes (t) */
    public float[] getBiomassLivestock() { return biomassLivestock; }
    /** @return marine and freshwater harvestable fish biomass stock in metric tonnes (t) */
    public float[] getBiomassFish() { return biomassFish; }
    /** @return cultivated crop standing agricultural biomass in kilograms of dry grain equivalent (kg) */
    public float[] getBiomassAgriculture() { return biomassAgriculture; }
    /** @return primary wild vegetative ecosystem biomass stock in metric tonnes (t) */
    public float[] getBiomassNatural() { return biomassNatural; }

    /** @return kinetic wind energy flux captured in gigajoules per year (\(\text{GJ/yr}\); \(1\text{ GJ/yr} \approx 31.688\text{ W}\)) */
    public float[] getEnergyWind() { return energyWind; }

    /** @return incident solar irradiance energy flux captured in gigajoules per year (\(\text{GJ/yr}\)) */
    public float[] getEnergySolar() { return energySolar; }

    /** @return combustible thermal fire / furnace exergy captured in gigajoules per year (\(\text{GJ/yr}\)) */
    public float[] getEnergyFire() { return energyFire; }

    /** @return forced somatic captive labor energy flux in gigajoules per year (\(\text{GJ/yr}\)) */
    public float[] getEnergySlaves() { return energySlaves; }

    /** @return metabolic food energy ingested by human population in gigajoules per year (\(\text{GJ/yr}\)) */
    public float[] getEnergyFoodConsumed() { return energyFoodConsumed; }

    /** @return demographic cohort life expectancy at birth in years (yr) */
    public float[] getLifespan() { return lifespan; }

    /** @return demographic total fertility rate (children per female) */
    public float[] getFertility() { return fertility; }

    /** @return Lorenz curve economic Gini inequality coefficient [0.0..1.0] */
    public float[] getGiniIndex() { return giniIndex; }

    /** @return gross physical built structural capital stock in physical units (K) */
    public float[] getResourceCapital() { return resourceCapital; }

    /** @return spatial logistic transport flux pressure gradient */
    public float[] getFluxPressure() { return fluxPressure; }

    /** @return marginal commodity clearing price index */
    public float[] getLocalPrice() { return localPrice; }

    /** @return non-perishable stored grain and staple food reserve in metric tons */
    public float[] getStorage() { return storage; }

    /** @return Tainter administrative bureaucracy and institutional complexity index */
    public float[] getInstitutionalComplexity() { return institutionalComplexity; }

    /** @return cumulative ecotoxicological and persistent industrial pollution level buffer */
    public float[] getPollutionLevel() { return pollutionLevel; }

    /**
     * Retrieves the allometric biophysical organism profile governing somatic energetics.
     *
     * @return active organism biophysical profile
     */
    public org.ether.society.model.OrganismBiophysicalProfile getOrganismProfile() { return organismProfile; }

    /**
     * Updates the allometric biophysical organism profile.
     *
     * @param p organism biophysical profile (defaults to Homo Sapiens if non-null)
     */
    public void setOrganismProfile(org.ether.society.model.OrganismBiophysicalProfile p) { if (p != null) this.organismProfile = p; }

    /**
     * Calculates total somatic and exosomatic mechanical and thermal power flux per individual in Watts,
     * calibrated to Vaclav Smil (2017) <i>Energy and Civilization: A History</i>:
     * $$P_{\text{watts/cap}} = B_{\text{basal}} + P_{\text{somatic}} + P_{\text{hearth}} + P_{\text{draft}}(k_{\text{pc}}) + P_{\text{mill}}(k_{\text{pc}}) + P_{\text{steam}}(k_{\text{pc}}) + P_{\text{grid}}(k_{\text{pc}})$$
     *
     * @param index cell buffer index
     * @return total continuous power dissipated per capita in Watts (\(\text{W}\))
     */
    public float computeCellPowerWattsPerCapita(int index) {
        return WorldBufferComponentAdapter.computeCellPowerWattsPerCapita(this, index);
    }

    /**
     * Computes the strictly <i>a posteriori</i> Garrett-Lotka emergent exergy-capital diagnostic index
     * for a cell buffer index:
     * $$T_{\text{emergent}} = 0.50 + 1.45 \log_{10}(\mathcal{M}) + 0.58 \log_{10}\!\left(1 + \frac{k_{\text{active}}}{k_0}\right)$$
     *
     * @param index primitive cell buffer index
     * @return dimensionless emergent technology diagnostic in \([0.0, 10.0]\)
     */
    public float computeEmergentTechnologyDiagnostic(int index) {
        return WorldBufferComponentAdapter.computeEmergentTechnologyDiagnostic(this, index);
    }

    /**
     * Computes the strictly <i>a posteriori</i> Garrett-Lotka emergent exergy-capital diagnostic index
     * for a nullable boxed cell buffer index.
     *
     * @param index boxed cell buffer index
     * @return dimensionless emergent technology diagnostic in \([0.0, 10.0]\) (0.0f if null)
     */
    public float computeEmergentTechnologyDiagnostic(Integer index) {
        return index != null ? computeEmergentTechnologyDiagnostic(index.intValue()) : 0.0f;
    }

    // Index Partitioning for DOD Performance (Land vs. Ocean)
    private int[] landIndices;
    private int[] oceanIndices;

    /**
     * Retrieves the cached array of cell indices classified as terrestrial land (non-oceanic biomes).
     * Lazily populates partition cache on first invocation.
     *
     * @return array of land cell buffer indices
     */
    public int[] getLandIndices() {
        int[] cached = this.landIndices;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            if (this.landIndices == null) {
                Biome[] biomeValues = Biome.values();
                int landCount = 0;
                for (int i = 0; i < capacity; i++) {
                    int ord = biomes[i] & 0xFF;
                    Biome b = (ord < biomeValues.length) ? biomeValues[ord] : Biome.PLAINS;
                    if (b != Biome.OCEAN && b != Biome.DEEP_OCEAN) {
                        landCount++;
                    }
                }
                int[] land = new int[landCount];
                int[] ocean = new int[capacity - landCount];
                int lIdx = 0, oIdx = 0;
                for (int i = 0; i < capacity; i++) {
                    int ord = biomes[i] & 0xFF;
                    Biome b = (ord < biomeValues.length) ? biomeValues[ord] : Biome.PLAINS;
                    if (b != Biome.OCEAN && b != Biome.DEEP_OCEAN) {
                        land[lIdx++] = i;
                    } else {
                        ocean[oIdx++] = i;
                    }
                }
                this.oceanIndices = ocean;
                this.landIndices = land;
            }
            return this.landIndices;
        }
    }

    /**
     * Retrieves the cached array of cell indices classified as marine waters ({@link Biome#OCEAN} and {@link Biome#DEEP_OCEAN}).
     *
     * @return array of marine cell buffer indices
     */
    public int[] getOceanIndices() {
        int[] cached = this.oceanIndices;
        if (cached != null) {
            return cached;
        }
        getLandIndices();
        return this.oceanIndices;
    }

    /**
     * Invalidates the cached land and ocean partition indices, triggering lazy recalculation
     * upon next query if cell biome classifications are modified dynamically.
     */
    public void invalidatePartitionIndices() {
        this.landIndices = null;
        this.oceanIndices = null;
    }
    // =========================================================================
    // COMPONENT ADAPTERS (DATA-ORIENTED DESIGN)
    // =========================================================================

    /**
     * Extracts an immutable {@link ClimateState} component for a cell index.
     *
     * @param index cell buffer index
     * @return climate state component
     */
    public ClimateState getClimateState(int index) {
        return WorldBufferComponentAdapter.getClimateState(this, index);
    }

    /**
     * Updates buffer climate variables from an immutable {@link ClimateState} component.
     *
     * @param index cell buffer index
     * @param state climate state component
     */
    public void setClimateState(int index, ClimateState state) { WorldBufferComponentAdapter.setClimateState(this, index, state); }
    /** @param index cell buffer index @return immutable biomass state component */
    public BiomassState getBiomassState(int index) { return WorldBufferComponentAdapter.getBiomassState(this, index); }
    /** @param index cell buffer index @param state biomass state component */
    public void setBiomassState(int index, BiomassState state) { WorldBufferComponentAdapter.setBiomassState(this, index, state); }
    /** @param index cell buffer index @return immutable demographic state component */
    public DemographicState getDemographicState(int index) { return WorldBufferComponentAdapter.getDemographicState(this, index); }
    /** @param index cell buffer index @param state demographic state component */
    public void setDemographicState(int index, DemographicState state) { WorldBufferComponentAdapter.setDemographicState(this, index, state); }
    /** @param index cell buffer index @return immutable mineral state component */
    public MineralState getMineralState(int index) { return WorldBufferComponentAdapter.getMineralState(this, index); }
    /** @param index cell buffer index @param state mineral state component */
    public void setMineralState(int index, MineralState state) { WorldBufferComponentAdapter.setMineralState(this, index, state); }

    /** @return extractable coal reserve array */
    public float[] getResourceCoal() { return resourceCoal; }
    /** @return extractable petroleum reserve array */
    public float[] getResourceOil() { return resourceOil; }
    /** @return extractable natural gas reserve array */
    public float[] getResourceGas() { return resourceGas; }
    /** @return extractable uranium reserve array */
    public float[] getResourceUranium() { return resourceUranium; }
    /** @return freshwater aquifer storage array */
    public float[] getFreshwaterAquifer() { return freshwaterAquifer; }
    /** @return topsoil depth array */
    public float[] getSoilDepth() { return soilDepth; }
    /** @return soil organic carbon array */
    public float[] getSoilOrganicCarbon() { return soilOrganicCarbon; }
    /** @return commercial logistics flux volume array */
    public float[] getCommercialFluxVolume() { return commercialFluxVolume; }
    /** @return empirical cell baseline temperature array (NaN until initialized) */
    public float[] getBaselineTemperature() { return baselineTemperature; }
    /** @return non-rival accumulated cultural/technical information density array (\(\text{bits/individual}\)) */
    public float[] getInformationBits() { return informationBits; }
    /** @return actual simulated fossil and nuclear thermal energy flux array (\(\text{GJ/yr}\)) */
    public float[] getFossilEnergyFlux() { return fossilEnergyFlux; }
    /** @return actual simulated annual metal smelting/extraction flux array (\(\text{t/yr}\)) */
    public float[] getMetalExtractionFlux() { return metalExtractionFlux; }
    /** @return initial wild natural biomass baseline snapshot array (\(\text{t}\)), NaN until captured */
    public float[] getBaselineBiomassNatural() { return baselineBiomassNatural; }

    /**
     * Captures the initial wild natural biomass snapshot for any cell whose baseline is still {@code NaN}.
     * Enables physical deforestation and anthropized land-fraction telemetry without scalar proxies.
     */
    public void captureInitialBiomassNaturalIfUnset() {
        if (initialBiomassNaturalCaptured) {
            return;
        }
        for (int i = 0; i < capacity; i++) {
            if (Float.isNaN(baselineBiomassNatural[i])) {
                baselineBiomassNatural[i] = Math.max(0.0f, biomassNatural[i]);
            }
        }
        initialBiomassNaturalCaptured = true;
    }
    /** @return precomputed cell surface area array in square kilometers */
    public float[] getCellAreaKm2Array() { return cellAreaKm2; }
    /** @param index cell slot index @return authoritative cell surface area in square kilometers */
    public double getCellAreaKm2(int index) { return org.ether.society.model.SpatialSurfaceHelper.resolveCellAreaKm2(this, index); }
    /** @param index cell slot index @return living human population density in individuals per square kilometer */
    public double getPopulationDensityPerKm2(int index) { return org.ether.society.model.SpatialSurfaceHelper.resolvePopulationDensityPerKm2(this, index); }
    /** @return planetary mean radius in kilometers */
    public double getPlanetRadiusKm() { return planetRadiusKm; }
    /** @param planetRadiusKm planetary mean radius in kilometers */
    public void setPlanetRadiusKm(double planetRadiusKm) { if (planetRadiusKm > 0.0) this.planetRadiusKm = planetRadiusKm; }
    public double getCurrentYear() { return currentYear; }
    public void setCurrentYear(double currentYear) { this.currentYear = currentYear; }
    public double getLastTickDtYears() { return lastTickDtYears; }
    public void setLastTickDtYears(double dtYears) { if (dtYears > 0.0) this.lastTickDtYears = dtYears; }
    public long getSimulationTick() { return simulationTick; }
    public void setSimulationTick(long simulationTick) { this.simulationTick = simulationTick; }
    public boolean isDemographicKernelManaged() { return demographicKernelManaged; }
    public void setDemographicKernelManaged(boolean managed) { this.demographicKernelManaged = managed; }
    public boolean isHostileEnvironment() { return hostileEnvironment; }
    public void setHostileEnvironment(boolean hostileEnvironment) { this.hostileEnvironment = hostileEnvironment; }
}
