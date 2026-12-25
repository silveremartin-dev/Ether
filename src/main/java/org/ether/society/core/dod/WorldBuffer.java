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
    /** Non-rival accumulated cultural/technical information density (\(\text{bits/individual}\); linear mirror). */
    private final float[] informationBits;
    /** Canonical $O(1)$ log-space non-rival information state \(L_i = \ln(1 + I_i / I_0) \in [0, 700]\) (\(\text{nats}\)). */
    private final float[] informationBitsLog;
    /** Actual simulated fossil and nuclear thermal energy flux (\(\text{GJ/yr}\)). */
    private final float[] fossilEnergyFlux;
    /** Actual simulated annual metal smelting/extraction flux (\(\text{t/yr}\)). */
    private final float[] metalExtractionFlux;
    /** Baseline initial wild natural biomass snapshot (\(\text{t}\)), NaN until captured at \(t = t_0\). */
    private final float[] baselineBiomassNatural;
    /** Guards {@link #captureInitialBiomassNaturalIfUnset()} so it is O(1) after tick 0. */
    private boolean initialBiomassNaturalCaptured = false;

    // --- Ether v2 Static Geophysical & Biogeographical Fields ---
    /** River discharge &amp; alluvial floodplain index (\(\text{m}^3/\text{s}\)). */
    private final float[] riverDischarge;
    /** Sub-grid Terrain Ruggedness Index (\(\text{m}\)). */
    private final float[] terrainRuggedness;
    /** Natural coastal harbor &amp; shallow-shelf shelter suitability in \([0, 1]\). */
    private final float[] coastalShelter;
    /** Natural soil fertility / CEC index in \([0, 1]\). */
    private final float[] soilFertility;
    /** Empirical wild domesticable flora biogeographical potential in \([0, 1]\). */
    private final float[] wildFloraPotential;
    /** Empirical wild domesticable large mammal biogeographical potential in \([0, 1]\). */
    private final float[] wildFaunaPotential;
    /** Climatological 10m zonal wind component \(u\) (\(\text{m/s}\)). */
    private final float[] prevailingWindU;
    /** Climatological 10m meridional wind component \(v\) (\(\text{m/s}\)). */
    private final float[] prevailingWindV;
    /** Surface coal outcrop accessibility ratio in \([0, 1]\). */
    private final float[] coalOutcropFraction;
    /** Cereal vs tuber seasonal appropriability index in \([0, 1]\) (Mayshar, Moav &amp; Pascali 2022). */
    private final float[] seasonalAppropriability;
    /** Interannual/centennial climate volatility \(\sigma_{\text{clim}}\) (Richerson, Boyd &amp; Bettinger 2001). */
    private final float[] climaticVolatility;

    // --- Ether v2 Reversible Time-Energy Allocation Simplex (\theta_0..\theta_4; \theta_5 = 1 - \sum) ---
    /** Active time/labor share in wild foraging, hunting &amp; fishing (\(\theta_0\)). */
    private final float[] thetaForage;
    /** Active time/labor share in mobile pastoralism &amp; herding (\(\theta_1\)). */
    private final float[] thetaPastoral;
    /** Active time/labor share in horticulture &amp; field cultivation (\(\theta_2\)). */
    private final float[] thetaAgri;
    /** Active time/labor share in forestry, mining &amp; primary energy extraction (\(\theta_3\)). */
    private final float[] thetaExtract;
    /** Active time/labor share in craft, construction, trade &amp; manufacturing (\(\theta_4\)). */
    private final float[] thetaCraft;

    // --- Ether v2 Two-Class Physical Capital, Human Capital & Direct Physical Fluxes ---
    /** Passive built structural capital \(K_{\text{struct}}\) (\(\text{kg}\): housing, granaries, roads, canals, ports). */
    private final float[] capitalStructural;
    /** Active exergy converter capital \(K_{\text{conv}}\) (\(\text{kg}\): mills, furnaces, steam engines, turbines, grids). */
    private final float[] capitalConverter;
    /** Intensive power-to-mass density \(\psi_{\text{conv}}\) of installed converters (\(\text{W/kg}\), Smil 2017). */
    private final float[] converterPowerDensity;
    /** Embodied adult human capital \(h_i\) (\(\text{yr}\) equivalent learning, Galor &amp; Weil 2000). */
    private final float[] humanCapital;
    /** Direct simulated useful mechanical/electrical/thermal work flux \(U_i\) (\(\text{GJ/yr}\), Ayres &amp; Warr 2009). */
    private final float[] usefulWorkFlux;
    /** Direct irreversible entropy production rate \(\dot{S}_{\text{irr},i}\) (\(\text{W/K}\), Kleidon 2016). */
    private final float[] entropyProductionRate;
    /** Dynamic net energy return on investment \(\text{EROI}_i\) (Hall 2014). */
    private final float[] netEroi;
    /** Direct real wage in subsistence baskets per worker per year (Allen welfare ratio). */
    private final float[] realWageBasket;
    /** Sovereign polity slot ID owning this cell ({@code -1} if stateless). */
    private final int[] polityId;
    /** Precomputed/dynamic anisotropic edge transport conductance \(G_{ij}\) ([capacity * 6]). */
    private final float[] edgeConductance;
    /** Saharan Charney vegetation-albedo convective precipitation anomaly (\(\text{mm/yr}\)) integrated by MEP. */
    private final float[] charneyRainAnomalyMmYr;

    /** Dynamic global atmospheric \(\text{CO}_2\) concentration (\(\text{ppm}\)). */
    private double globalCo2Ppm = 280.0;
    /** Active global greenhouse surface temperature anomaly (\(\Delta T_{\text{GHG}}\) in \(^\circ\text{C}\)). */
    private double globalGreenhouseDeltaTC = 0.0;
    private boolean greenhouseDeltaTPublished = false;
    /** Active global Milankovitch orbital temperature anomaly (\(\Delta T_{\text{orb}}\) in \(^\circ\text{C}\)). */
    private double globalOrbitalDeltaTC = 0.0;
    private boolean orbitalDeltaTPublished = false;
    /** Active North Atlantic AMOC cooling/warming anomaly (\(\Delta T_{\text{AMOC,N}}\) in \(^\circ\text{C}\)). */
    private double globalAmocNorthShiftC = 0.0;
    /** Active Southern Ocean AMOC bipolar seesaw anomaly (\(\Delta T_{\text{AMOC,S}}\) in \(^\circ\text{C}\)). */
    private double globalAmocSouthShiftC = 0.0;
    /** Paleoclimatic eustatic sea level relative to modern MSL (\(\text{m}\)). */
    private double paleoSeaLevelM = 0.0;
    /** Thermosteric sea level anomaly from radiative greenhouse forcing (\(\text{m}\)). */
    private double thermostericSeaLevelDeltaM = 0.0;
    /** Global background climatic volatility index from ice-core forcing. */
    private double globalClimaticVolatility = 0.12;
    /** Global African Humid Period / orbital monsoon forcing index in \([0, 1]\). */
    private double africanMonsoonIndex = 0.0;
    /** Guard ensuring static geophysics rasters are populated once per Earth buffer. */
    private boolean staticGeophysicsLoaded = false;

    /** Allometric organism profile governing metabolic scaling across cells. */
    private org.ether.society.model.OrganismBiophysicalProfile organismProfile = org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS;

    /** Empirical baseline temperature snapshot per cell (^{\circ}\text{C}), NaN until captured on first encounter. */
    private final float[] baselineTemperature;
    /** Empirical baseline annual rainfall snapshot per cell (\(\text{mm/yr}\)), NaN until captured at \(t = t_0\). */
    private final float[] baselineRainfall;
    private final float[] cellAreaKm2;
    private final float[] latitudes;
    private final float[] longitudes;
    private double planetRadiusKm = org.ether.society.model.PhysicalConstants.EARTH_RADIUS_KM;
    private double currentYear = 2000.0;
    private double lastTickDtYears = 1.0 / 12.0;
    private long simulationTick = 0L;
    private boolean hostileEnvironment = false;
    private double stratosphericSootOpticalDepth = 0.0;
    private double stratosphericSootOpticalDepthNorth = 0.0;
    private double stratosphericSootOpticalDepthSouth = 0.0;
    private double stratosphericAerosolLoadingTg = 0.0;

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
        this.informationBitsLog = new float[capacity];
        this.fossilEnergyFlux = new float[capacity];
        this.metalExtractionFlux = new float[capacity];
        this.baselineBiomassNatural = new float[capacity];
        this.baselineTemperature = new float[capacity];
        this.baselineRainfall = new float[capacity];
        this.cellAreaKm2 = new float[capacity];
        java.util.Arrays.fill(this.baselineTemperature, Float.NaN);
        java.util.Arrays.fill(this.baselineRainfall, Float.NaN);
        java.util.Arrays.fill(this.baselineBiomassNatural, Float.NaN);

        // Ether v2 static geophysics, allocation simplex, bi-class capital & direct flux buffers
        this.riverDischarge = new float[capacity];
        this.terrainRuggedness = new float[capacity];
        this.coastalShelter = new float[capacity];
        this.soilFertility = new float[capacity];
        java.util.Arrays.fill(this.soilFertility, 0.45f);
        this.wildFloraPotential = new float[capacity];
        java.util.Arrays.fill(this.wildFloraPotential, 0.15f);
        this.wildFaunaPotential = new float[capacity];
        this.prevailingWindU = new float[capacity];
        this.prevailingWindV = new float[capacity];
        this.coalOutcropFraction = new float[capacity];
        this.seasonalAppropriability = new float[capacity];
        java.util.Arrays.fill(this.seasonalAppropriability, 0.40f);
        this.climaticVolatility = new float[capacity];
        java.util.Arrays.fill(this.climaticVolatility, 0.12f);

        this.thetaForage = new float[capacity];
        this.thetaPastoral = new float[capacity];
        this.thetaAgri = new float[capacity];
        this.thetaExtract = new float[capacity];
        this.thetaCraft = new float[capacity];
        java.util.Arrays.fill(this.thetaForage, 0.88f);
        java.util.Arrays.fill(this.thetaPastoral, 0.02f);
        java.util.Arrays.fill(this.thetaAgri, 0.02f);
        java.util.Arrays.fill(this.thetaExtract, 0.04f);
        java.util.Arrays.fill(this.thetaCraft, 0.03f);

        this.capitalStructural = new float[capacity];
        this.capitalConverter = new float[capacity];
        this.converterPowerDensity = new float[capacity];
        java.util.Arrays.fill(this.converterPowerDensity, 2.0f); // Somatic baseline ~2 W/kg
        this.humanCapital = new float[capacity];
        this.usefulWorkFlux = new float[capacity];
        this.entropyProductionRate = new float[capacity];
        this.netEroi = new float[capacity];
        java.util.Arrays.fill(this.netEroi, 10.0f);
        this.realWageBasket = new float[capacity];
        java.util.Arrays.fill(this.realWageBasket, 1.0f);
        this.polityId = new int[capacity];
        java.util.Arrays.fill(this.polityId, -1);
        this.edgeConductance = new float[capacity * 6];
        java.util.Arrays.fill(this.edgeConductance, 1.0f);
        this.charneyRainAnomalyMmYr = new float[capacity];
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
    /** @return empirical cell baseline annual rainfall array (\(\text{mm/yr}\)), NaN until captured at \(t = t_0\) */
    public float[] getBaselineRainfall() { return baselineRainfall; }
    /** @return non-rival accumulated cultural/technical information density array (\(\text{bits/individual}\)) */
    public float[] getInformationBits() { return informationBits; }
    /** @return canonical $O(1)$ log-space non-rival information array \(L_i = \ln(1 + I_i / I_0)\) (\(\text{nats}\)) */
    public float[] getInformationBitsLog() { return informationBitsLog; }

    /**
     * Sets cell {@code i}'s non-rival information from linear SI bits and synchronizes {@code informationBitsLog[i]}.
     *
     * @param i    cell slot index
     * @param bits linear information stock [$\text{bits/individual}$]
     */
    public void setInformationBits(int i, float bits) {
        float safe = Math.max(0.0f, bits);
        informationBits[i] = safe;
        double basal = Math.max(1.0, getOrganismProfile().basalInformationBitsPerIndividual());
        informationBitsLog[i] = (float) org.ether.society.model.PhysicalUnitsHelper.informationBitsToLogNats(safe, basal);
    }

    /**
     * Sets cell {@code i}'s canonical log-space information \(L_i = \ln(1 + I_i / I_0)\) [$\text{nats}$]
     * and synchronizes the linear {@code informationBits[i]} mirror.
     *
     * @param i       cell slot index
     * @param logNats non-negative log-space information [$\text{nats}$]
     */
    public void setInformationBitsLog(int i, float logNats) {
        float safe = (float) Math.clamp(logNats, 0.0, 690.0);
        informationBitsLog[i] = safe;
        double basal = Math.max(1.0, getOrganismProfile().basalInformationBitsPerIndividual());
        informationBits[i] = (float) org.ether.society.model.PhysicalUnitsHelper.informationLogNatsToBits(safe, basal);
    }

    /**
     * Resolves canonical log-space information \(L_i = \ln(1 + I_i / I_0)\) in \(O(1)\) for cell {@code i},
     * seamlessly reconciling legacy linear writes to {@code informationBits[i]} if {@code informationBitsLog[i]} is unset.
     *
     * @param i cell slot index
     * @return non-negative log-space information in nats
     */
    public double resolveInformationLogNats(int i) {
        float l = informationBitsLog[i];
        if (l > 0.0f) {
            return l;
        }
        float lin = informationBits[i];
        if (lin > 0.0f) {
            double basal = Math.max(1.0, getOrganismProfile().basalInformationBitsPerIndividual());
            double conv = org.ether.society.model.PhysicalUnitsHelper.informationBitsToLogNats(lin, basal);
            informationBitsLog[i] = (float) conv;
            return conv;
        }
        return 0.0;
    }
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
            if (Float.isNaN(baselineRainfall[i])) {
                baselineRainfall[i] = Math.max(0.0f, rainfall[i]);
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
    public boolean isHostileEnvironment() { return hostileEnvironment; }
    public void setHostileEnvironment(boolean hostileEnvironment) { this.hostileEnvironment = hostileEnvironment; }

    // --- Ether v2 Accessors & Invariant Helpers ---
    public float[] getRiverDischarge() { return riverDischarge; }
    public float[] getTerrainRuggedness() { return terrainRuggedness; }
    public float[] getCoastalShelter() { return coastalShelter; }
    public float[] getSoilFertility() { return soilFertility; }
    public float[] getWildFloraPotential() { return wildFloraPotential; }
    public float[] getWildFaunaPotential() { return wildFaunaPotential; }
    public float[] getPrevailingWindU() { return prevailingWindU; }
    public float[] getPrevailingWindV() { return prevailingWindV; }
    public float[] getCoalOutcropFraction() { return coalOutcropFraction; }
    public float[] getSeasonalAppropriability() { return seasonalAppropriability; }
    public float[] getClimaticVolatility() { return climaticVolatility; }
    public float[] getThetaForage() { return thetaForage; }
    public float[] getThetaPastoral() { return thetaPastoral; }
    public float[] getThetaAgri() { return thetaAgri; }
    public float[] getThetaExtract() { return thetaExtract; }
    public float[] getThetaCraft() { return thetaCraft; }

    /** @param i cell slot index @return implicit coordination/defense/education labor share \(\theta_5 = 1 - \sum_{k=0}^4 \theta_k\) */
    public float getThetaCoord(int i) {
        float sum = thetaForage[i] + thetaPastoral[i] + thetaAgri[i] + thetaExtract[i] + thetaCraft[i];
        return Math.max(0.0f, 1.0f - sum);
    }

    /**
     * Projects the 6-activity allocation simplex for cell {@code i} onto \(\Delta^5\) (\(\theta_k \ge 0, \sum \theta_k = 1\)).
     */
    public void setAllocationSimplex(int i, double tForage, double tPastoral, double tAgri,
                                     double tExtract, double tCraft, double tCoord) {
        double f0 = Math.max(1.0e-5, tForage);
        double f1 = Math.max(1.0e-5, tPastoral);
        double f2 = Math.max(1.0e-5, tAgri);
        double f3 = Math.max(1.0e-5, tExtract);
        double f4 = Math.max(1.0e-5, tCraft);
        double f5 = Math.max(1.0e-5, tCoord);
        double inv = 1.0 / (f0 + f1 + f2 + f3 + f4 + f5);
        thetaForage[i] = (float) (f0 * inv);
        thetaPastoral[i] = (float) (f1 * inv);
        thetaAgri[i] = (float) (f2 * inv);
        thetaExtract[i] = (float) (f3 * inv);
        thetaCraft[i] = (float) (f4 * inv);
    }

    public float[] getCapitalStructural() { return capitalStructural; }
    public float[] getCapitalConverter() { return capitalConverter; }
    public float[] getConverterPowerDensity() { return converterPowerDensity; }
    public float[] getHumanCapital() { return humanCapital; }
    public float[] getUsefulWorkFlux() { return usefulWorkFlux; }
    public float[] getEntropyProductionRate() { return entropyProductionRate; }
    public float[] getNetEroi() { return netEroi; }
    public float[] getRealWageBasket() { return realWageBasket; }
    public int[] getPolityId() { return polityId; }
    public float[] getEdgeConductance() { return edgeConductance; }
    /** @return Charney vegetation-albedo convective precipitation anomaly in mm/yr (consumed by MaximumEntropyProductionEngine) */
    public float[] getCharneyRainAnomalyMmYr() { return charneyRainAnomalyMmYr; }

    /** @param i cell slot index @return total built physical capital \(K_{\text{struct}} + K_{\text{conv}}\) in kg */
    public float getTotalBuiltCapitalKg(int i) {
        return Math.max(0.0f, capitalStructural[i]) + Math.max(0.0f, capitalConverter[i]);
    }

    /** Synchronizes {@code resourceCapital[i]} with {@code capitalStructural[i] + capitalConverter[i]}. */
    public void syncTotalCapitalSlot(int i) {
        resourceCapital[i] = Math.max(0.0f, capitalStructural[i]) + Math.max(0.0f, capitalConverter[i]);
    }

    /**
     * Adjusts total physical capital mass on cell {@code i} while preserving bi-class consistency
     * between {@code capitalStructural}, {@code capitalConverter}, and {@code resourceCapital}.
     *
     * @param i       cell index
     * @param deltaKg signed capital mass change in kilograms
     */
    public void adjustCapitalMass(int i, double deltaKg) {
        if (i < 0 || i >= capacity || !Double.isFinite(deltaKg) || deltaKg == 0.0) return;
        double ks = Math.max(0.0, capitalStructural[i]);
        double kc = Math.max(0.0, capitalConverter[i]);
        double total = ks + kc;
        if (total <= 1.0e-6 && resourceCapital[i] > 0.0f) {
            ks = resourceCapital[i];
            total = ks;
        }
        if (total <= 1.0e-6) {
            if (deltaKg > 0.0) {
                capitalStructural[i] = (float) deltaKg;
                capitalConverter[i] = 0.0f;
            } else {
                capitalStructural[i] = 0.0f;
                capitalConverter[i] = 0.0f;
            }
        } else {
            double newTotal = Math.max(0.0, total + deltaKg);
            double ratio = newTotal / total;
            capitalStructural[i] = (float) (ks * ratio);
            capitalConverter[i] = (float) (kc * ratio);
        }
        syncTotalCapitalSlot(i);
    }

    /**
     * Initializes bi-class capital, converter power-to-mass density {@code psi_conv}, and non-rival
     * {@code informationBits} from legacy {@code resourceCapital} when starting a scenario at \(t_0\)
     * (purely from physical observables {@code k_pc} and {@code Pi_K}, zero calendar gating).
     */
    public void ensureBiClassCapitalInitialized() {
        org.ether.society.model.OrganismBiophysicalProfile organism = getOrganismProfile();
        double basalInfo = Math.max(1.0, organism.basalInformationBitsPerIndividual());
        for (int i = 0; i < capacity; i++) {
            float kTot = resourceCapital[i];
            if (kTot > 0.0f && capitalStructural[i] <= 0.0f && capitalConverter[i] <= 0.0f) {
                float pop = Math.max(1.0f, humanPopulation[i]);
                float kpc = kTot / pop;
                double piK = organism.computeExtendedPhenotypeRatio(kTot, pop);
                // Pre-industrial capital is ~95% structural, industrial shifts up to ~25% active converters
                float convShare = (float) (0.02 + 0.23 * Math.tanh(Math.max(0.0, kpc - 200.0) / 1800.0));
                capitalStructural[i] = kTot * (1.0f - convShare);
                capitalConverter[i] = kTot * convShare;
                // Initialize converter power-to-mass density psi_conv [W/kg] via continuous Wright-Smil
                // power-law saturation (Paleo ~2 W/kg -> Medieval ~10 W/kg -> 1800 Steam ~80 W/kg -> Modern ~600+ W/kg)
                double piKPos = Math.max(0.0, piK);
                double organicPsi = 10.0 * (piKPos / (piKPos + 4.0));
                double piKPow = Math.pow(piKPos, 2.2);
                double initPsi = 2.0 + organicPsi + 14_988.0 * (piKPow / (piKPow + Math.pow(280.0, 2.2)));
                converterPowerDensity[i] = (float) Math.clamp(initPsi, 1.5, 15_000.0);
                // Initialize non-rival informationBitsLog (and linear mirror) at T0 if unset
                if (informationBitsLog[i] <= 0.0f && informationBits[i] < basalInfo) {
                    double initInfo = basalInfo * (1.0 + 9.0 * Math.pow(Math.max(0.0, piK), 1.15));
                    double initLog = org.ether.society.model.PhysicalUnitsHelper.informationBitsToLogNats(initInfo, basalInfo);
                    informationBitsLog[i] = (float) Math.clamp(initLog, 0.0, 690.0);
                    informationBits[i] = (float) org.ether.society.model.PhysicalUnitsHelper.informationLogNatsToBits(informationBitsLog[i], basalInfo);
                } else if (informationBitsLog[i] <= 0.0f && informationBits[i] >= basalInfo) {
                    informationBitsLog[i] = (float) org.ether.society.model.PhysicalUnitsHelper.informationBitsToLogNats(informationBits[i], basalInfo);
                }
                // Initialize reversible activity simplex at T0 from empirical standing crops & physical capital
                // (zero calendar gating): prevents agrarian/industrial scenarios (especially annual-step Res 7
                // -3000 Egypt & -1500 Mesoamerica) from starting at 88% foraging / 2% farming and wiping out crops on Tick 1.
                if (thetaForage[i] > 0.85f && thetaAgri[i] < 0.03f) {
                    double bioAgriKg = Math.max(0.0, biomassAgriculture[i]);
                    double bioLiveT = Math.max(0.0, biomassLivestock[i]);
                    double agriSignal = 0.65 * Math.tanh(bioAgriKg / (pop * 120.0 + 1.0))
                            + 0.35 * org.ether.society.core.math.SmoothMath.sigmoid(kpc, 25.0, 12.0);
                    if (agriSignal > 0.08) {
                        double tForage = Math.max(0.01, 0.88 * (1.0 - agriSignal));
                        double tPast = 0.02 + 0.14 * Math.tanh((bioLiveT / pop) / 0.6);
                        double tCraft = 0.03 + 0.22 * Math.tanh(kpc / 1200.0)
                                + 0.12 * org.ether.society.core.math.SmoothMath.sigmoid(initPsi, 40.0, 15.0);
                        double tExtract = 0.04 + 0.06 * Math.tanh(kpc / 2500.0);
                        double tCoord = 0.01 + 0.08 * Math.tanh(kpc / 1500.0);
                        double tAgri = Math.max(0.02, 1.0 - tForage - tPast - tCraft - tExtract - tCoord);
                        double sum5 = tForage + tPast + tAgri + tExtract + tCraft;
                        double targetSum = Math.clamp(1.0 - tCoord, 0.85, 0.99);
                        double norm = (sum5 > 1.0e-6) ? (targetSum / sum5) : 1.0;
                        thetaForage[i] = (float) (tForage * norm);
                        thetaPastoral[i] = (float) (tPast * norm);
                        thetaAgri[i] = (float) (tAgri * norm);
                        thetaExtract[i] = (float) (tExtract * norm);
                        thetaCraft[i] = (float) (tCraft * norm);
                    }
                }
            }
        }
    }

    public double getGlobalCo2Ppm() { return globalCo2Ppm; }
    public void setGlobalCo2Ppm(double globalCo2Ppm) { this.globalCo2Ppm = Math.clamp(globalCo2Ppm, 150.0, 2000.0); }
    /** @return active global greenhouse surface temperature anomaly (\(\Delta T_{\text{GHG}}\) in \(^\circ\text{C}\)) */
    public double getGlobalGreenhouseDeltaTC() { return globalGreenhouseDeltaTC; }
    /** @return {@code true} once GreenhouseRadiativeEngine has published at least one value on this buffer */
    public boolean isGreenhouseDeltaTPublished() { return greenhouseDeltaTPublished; }
    /** @param deltaTC global greenhouse surface temperature anomaly in \(^\circ\text{C}\) */
    public void setGlobalGreenhouseDeltaTC(double deltaTC) {
        this.globalGreenhouseDeltaTC = Math.clamp(deltaTC, -15.0, 25.0);
        this.greenhouseDeltaTPublished = true;
    }
    /** @return active global Milankovitch orbital temperature anomaly (\(\Delta T_{\text{orb}}\) in \(^\circ\text{C}\)) */
    public double getGlobalOrbitalDeltaTC() { return globalOrbitalDeltaTC; }
    /** @return {@code true} once MilankovitchOrbitalEngine has published at least one value on this buffer */
    public boolean isOrbitalDeltaTPublished() { return orbitalDeltaTPublished; }
    /** @param deltaTC global orbital temperature anomaly in \(^\circ\text{C}\) */
    public void setGlobalOrbitalDeltaTC(double deltaTC) {
        this.globalOrbitalDeltaTC = Math.clamp(deltaTC, -15.0, 15.0);
        this.orbitalDeltaTPublished = true;
    }
    /** @return active North Atlantic AMOC temperature shift in \(^\circ\text{C}\) */
    public double getGlobalAmocNorthShiftC() { return globalAmocNorthShiftC; }
    /** @param shiftC North Atlantic AMOC temperature shift in \(^\circ\text{C}\) */
    public void setGlobalAmocNorthShiftC(double shiftC) { this.globalAmocNorthShiftC = Math.clamp(shiftC, -12.0, 6.0); }
    /** @return active Southern Ocean AMOC temperature shift in \(^\circ\text{C}\) */
    public double getGlobalAmocSouthShiftC() { return globalAmocSouthShiftC; }
    /** @param shiftC Southern Ocean AMOC temperature shift in \(^\circ\text{C}\) */
    public void setGlobalAmocSouthShiftC(double shiftC) { this.globalAmocSouthShiftC = Math.clamp(shiftC, -6.0, 6.0); }
    public double getDynamicSeaLevelM() { return Math.clamp(paleoSeaLevelM + thermostericSeaLevelDeltaM, -150.0, 80.0); }
    public void setDynamicSeaLevelM(double dynamicSeaLevelM) {
        this.paleoSeaLevelM = Math.clamp(dynamicSeaLevelM, -150.0, 80.0);
        this.thermostericSeaLevelDeltaM = 0.0;
    }
    /** Sets the paleoclimatic eustatic sea-level baseline (\(\text{m}\)) without overwriting thermosteric expansion. */
    public void setPaleoSeaLevelM(double paleoSeaLevelM) {
        this.paleoSeaLevelM = Math.clamp(paleoSeaLevelM, -150.0, 80.0);
    }
    /** Sets the thermosteric sea-level anomaly (\(\text{m}\)) without overwriting the paleoclimatic eustatic baseline. */
    public void setThermostericSeaLevelDeltaM(double thermostericSeaLevelDeltaM) {
        this.thermostericSeaLevelDeltaM = Math.clamp(thermostericSeaLevelDeltaM, -30.0, 80.0);
    }
    public double getGlobalClimaticVolatility() { return globalClimaticVolatility; }
    public void setGlobalClimaticVolatility(double globalClimaticVolatility) { this.globalClimaticVolatility = Math.max(0.01, globalClimaticVolatility); }
    public double getAfricanMonsoonIndex() { return africanMonsoonIndex; }
    public void setAfricanMonsoonIndex(double africanMonsoonIndex) { this.africanMonsoonIndex = Math.clamp(africanMonsoonIndex, 0.0, 1.0); }
    public double getStratosphericSootOpticalDepth() { return stratosphericSootOpticalDepth; }
    public void setStratosphericSootOpticalDepth(double tau) {
        double clamped = Math.clamp(tau, 0.0, 15.0);
        this.stratosphericSootOpticalDepth = clamped;
        this.stratosphericSootOpticalDepthNorth = clamped;
        this.stratosphericSootOpticalDepthSouth = clamped;
    }
    public double getStratosphericSootOpticalDepthNorth() { return stratosphericSootOpticalDepthNorth; }
    public double getStratosphericSootOpticalDepthSouth() { return stratosphericSootOpticalDepthSouth; }
    public void setHemisphericStratosphericOpticalDepth(double tauNorth, double tauSouth) {
        this.stratosphericSootOpticalDepthNorth = Math.clamp(tauNorth, 0.0, 15.0);
        this.stratosphericSootOpticalDepthSouth = Math.clamp(tauSouth, 0.0, 15.0);
        this.stratosphericSootOpticalDepth = 0.5 * (this.stratosphericSootOpticalDepthNorth + this.stratosphericSootOpticalDepthSouth);
    }
    public double getStratosphericAerosolLoadingTg() { return stratosphericAerosolLoadingTg; }
    public void setStratosphericAerosolLoadingTg(double tg) { this.stratosphericAerosolLoadingTg = Math.clamp(tg, 0.0, 200.0); }
    public boolean isStaticGeophysicsLoaded() { return staticGeophysicsLoaded; }
    public void setStaticGeophysicsLoaded(boolean loaded) { this.staticGeophysicsLoaded = loaded; }

    /** Cumulative cause-of-death telemetry ledger (natural, famine, epidemic, warfare, civil strife/coercion). */
    private final org.ether.society.core.metrics.MortalityCauseLedger mortalityLedger =
            new org.ether.society.core.metrics.MortalityCauseLedger();

    /** @return cumulative cause-of-death telemetry ledger for this world buffer */
    public org.ether.society.core.metrics.MortalityCauseLedger getMortalityLedger() {
        return mortalityLedger;
    }
}
