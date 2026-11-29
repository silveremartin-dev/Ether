/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.database;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import org.ether.society.database.components.BiomassState;
import org.ether.society.database.components.ClimateState;
import org.ether.society.database.components.DemographicState;
import org.ether.society.database.components.MineralState;
import org.ether.society.model.Biome;

/**
 * <h1>H3Cell</h1>
 * <p>
 * JPA Entity representing an H3 hexagonal cell.<br>
 * Stores terrain, climate, ecological, demographic, and socio-economic tensor data for a single hexagonal cell.
 * Ingests global planetary datasets (NOAA ETOPO, WorldClim, UNESCO WHYMAP, Natural Earth, Seshat, D-PLACE) into standardized H3 hexagonal rasters.
 * </p>
 * <p>
 * Analytical equations (movement friction, dynamic surface albedo, 7-cohort demographic age pyramid,
 * metabolic subsistence needs, 3D surface area, and DOD component transformations) are delegated to
 * {@link H3CellPhysicsAndStateHelper} and {@link H3CellStateSnapshotHelper}.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @since 1.0.0
 * @see H3CellSocioDemographicBase
 * @see H3CellPhysicsAndStateHelper
 */
@Entity
@JsonIgnoreProperties(ignoreUnknown = true)
@Table(name = "h3_cells_l8", indexes = {
        @Index(name = "idx_h3_index", columnList = "h3_index", unique = true),
        @Index(name = "idx_lat_lng", columnList = "latitude, longitude"),
        @Index(name = "idx_biome", columnList = "biome")
})
/**
 * H3Cell.
 * <p>
 * Component for the Ether planetary simulation platform.
 * Adheres to the zero-defect code excellence standards and 500-line limit.
 * </p>
 *
 * @author Ether Architectural Working Group
 * @see org.ether.society.core.engine.SimulationEngineModule
 */
public class H3Cell extends H3CellSocioDemographicBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** H3 hexagon index (primary geospatial identifier). */
    @Column(name = "h3_index", nullable = false, unique = true)
    private Long h3Index;

    /** Center latitude in degrees. */
    @Column(nullable = false)
    private Double latitude;

    /** Center longitude in degrees. */
    @Column(nullable = false)
    private Double longitude;

    /** Mean elevation in meters (from SRTM/ETOPO data). */
    @Column(nullable = false)
    private Double elevation;

    /** Current surface temperature in Celsius ($^\circ\text{C}$). */
    @Column(nullable = false)
    private Double temperature;

    /** Annual rainfall in millimeters ($\text{mm/yr}$). */
    @Column(nullable = false)
    private Double rainfall;

    /** Biome classification. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Biome biome;

    /** Human population density (headcount per hexagon). */
    @Column(nullable = false)
    private Integer population = 0;

    /** Food resource availability / caloric stockpile in Gigajoules ($\text{GJ}$). */
    @Column(nullable = false)
    private Double foodResource = 0.0;

    /** Water resource availability in thousand cubic meters ($10^3\,\text{m}^3$). */
    @Column(nullable = false)
    private Double waterResource = 0.0;

    /** Wood and combustible forestry biomass stockpile in metric tonnes ($\text{t}$). */
    @Column(nullable = false)
    private Double woodResource = 0.0;

    // --- Detailed Tracking (Human Headcount & Other Biomasses in metric tonnes [t]) ---
    /** Living human population count (individuals). */
    @Column(nullable = false) private Double humanPopulation = 0.0;
    @Column(nullable = false) private Double biomassLivestock = 0.0;
    @Column(nullable = false) private Double biomassFish = 0.0;
    @Column(nullable = false) private Double biomassAgriculture = 0.0;
    @Column(nullable = false) private Double biomassNatural = 0.0;

    // --- Detailed Tracking (Energy in Gigajoules [GJ]) ---
    @Column(nullable = false) private Double energyWind = 0.0;
    @Column(nullable = false) private Double energySolar = 0.0;
    @Column(nullable = false) private Double energyFire = 0.0;
    @Column(nullable = false) private Double energySlaves = 0.0;
    @Column(nullable = false) private Double energyFoodConsumed = 0.0;

    // --- Detailed Tracking (Resources) ---
    @Column(nullable = false) private Double resourceMetal = 0.0;
    @Column(nullable = false) private Double resourcePreciousMetal = 0.0;
    @Column(nullable = false) private Double resourceClay = 0.0;
    @Column(nullable = false) private Double resourceWork = 0.0;
    @Column(nullable = false) private Double resourceCapital = 0.0;
    @Column(nullable = false) private Double soilOrganicCarbon = 25.0;
    @Column(nullable = false) private Double soilSalinity = 0.0;
    @Column(nullable = false) private Double soilDepth = 1.0;
    @Column(nullable = false) private Double tradeNetwork = 0.0;
    @Column(nullable = false) private Double resourceCoal = 0.0;
    @Column(nullable = false) private Double resourceOil = 0.0;
    @Column(nullable = false) private Double resourceGas = 0.0;
    @Column(nullable = false) private Double resourceUranium = 0.0;
    @Column(nullable = false) private Double resourceRareEarths = 0.0;
    @Column(nullable = false) private Double mantleHeatFlow = 87.0;
    @Column(nullable = false) private Double freshwaterAquifer = 0.0;
    @Column(nullable = false) private Double accessibleAquifer = 0.0;
    @Column(nullable = false) private Double pollutionLevel = 0.0;

    // --- Socio-Economic Indices (Primary Biophysical & Demographic Observables Only) ---
    @Column(nullable = false) private Double lifespan = 40.0;
    @Column(nullable = false) private Double fertility = 6.0;
    @Column(nullable = false) private Double giniIndex = 0.0;
    /** Hominin species clade: 1 = Homo Sapiens, 2 = Homo Neanderthalensis, 3 = Denisovan / Archaic. */
    @Column(nullable = false) private Integer homininSpecies = 1;

    // --- Movement & Terrain Friction Matrix ---
    @Column(nullable = false) private Double movementFriction = 1.0;
    @Column(nullable = false) private Double chokePointScore = 0.0;
    @Column(nullable = false) private Double transitTollRevenue = 0.0;

    // --- Transient Analytics / Simulation State ---
    @Transient private double fluxPressure = 0.0;
    @Transient @JsonIgnore private Polity owner;
    @Transient private boolean boundaryCell = false;

    /** Default JPA constructor. */
    public H3Cell() {}

    /**
     * Constructs an H3Cell with default coordinates (0, 0).
     *
     * @param h3Index H3 64-bit hexagonal index
     */
    public H3Cell(Long h3Index) {
        this(h3Index, 0.0, 0.0);
    }

    /**
     * Constructs an H3Cell at the given index and geographic coordinates.
     *
     * @param h3Index   H3 64-bit hexagonal index
     * @param latitude  center latitude in degrees
     * @param longitude center longitude in degrees
     */
    public H3Cell(Long h3Index, Double latitude, Double longitude) {
        this.h3Index = h3Index;
        this.latitude = latitude;
        this.longitude = longitude;
        this.elevation = 0.0;
        this.temperature = 15.0;
        this.rainfall = 500.0;
        this.biome = Biome.PLAINS;
    }

    @Override
    protected void ensureAgePyramidInitialized() {
        if (population != null && population > 0) {
            updateAgePyramidFromObservables();
        }
    }

    // =========================================================================
    // ANALYTICAL & DOMAIN METHODS (DELEGATED TO H3CellPhysicsAndStateHelper)
    // =========================================================================

    /**
     * Calculates terrain movement friction (cost-distance factor) based on elevation, vegetation, snow, and capital.
     *
     * @return movement friction multiplier
     */
    public double calculateMovementFriction() {
        return H3CellPhysicsAndStateHelper.calculateMovementFriction(this);
    }

    /**
     * Calculates dynamic surface albedo based on snow cover, soil moisture, and natural vegetation density.
     *
     * @return updated dynamic albedo $\alpha \in [0.06, 0.85]$
     */
    public double calculateDynamicAlbedo() {
        return H3CellPhysicsAndStateHelper.calculateDynamicAlbedo(this);
    }

    /**
     * Updates the detailed 7-segment Lotka stable age pyramid from total population, lifespan $e_0$, and fertility.
     */
    public void updateAgePyramidFromObservables() {
        H3CellPhysicsAndStateHelper.updateAgePyramidFromObservables(this);
    }

    public void updateAgePyramidFromTotal() {
        updateAgePyramidFromObservables();
    }

    /**
     * Calculates the total annual metabolic subsistence energy required by the cell's population in $\text{GJ/year}$.
     *
     * @return annual caloric requirement in Gigajoules ($\text{GJ}$)
     */
    public double calculateAnnualMetabolicNeedGJ() {
        return H3CellPhysicsAndStateHelper.calculateAnnualMetabolicNeedGJ(this);
    }

    /**
     * Standard authalic average H3 hexagon area in $\text{km}^2$ according to resolution level ($0$ to $15$).
     *
     * @param resolution H3 resolution level
     * @return average area in $\text{km}^2$
     */
    public static double getAvgHexagonAreaKm2(int resolution) {
        return org.ether.society.model.SpatialSurfaceHelper.resolveCellAreaKm2(resolution);
    }

    /**
     * Calculates the effective 3D sloped surface area of the cell in $\text{km}^2$.
     *
     * @return effective 3D surface area in $\text{km}^2$
     */
    public double getEffectiveSurfaceAreaKm2() {
        return org.ether.society.model.SpatialSurfaceHelper.resolveEffectiveCellAreaKm2(this, 0.0);
    }

    /**
     * Returns the exact 2D spherical geodesic footprint area of this H3 cell in $\text{km}^2$.
     *
     * @return spherical geodesic cell area in $\text{km}^2$
     */
    public double getCellAreaKm2() {
        return org.ether.society.model.SpatialSurfaceHelper.resolveSphericalCellAreaKm2(
                h3Index != null ? h3Index : 0L, 0.0);
    }

    /**
     * Creates a deep snapshot copy of this cell.
     *
     * @return cloned {@link H3Cell} snapshot
     */
    public H3Cell snapshot() {
        return H3CellPhysicsAndStateHelper.snapshot(this);
    }

    // =========================================================================
    // DATA-ORIENTED DESIGN (DOD) COMPONENT ACCESSORS
    // =========================================================================

    /** @return immutable climate state snapshot */
    public ClimateState getClimateState() { return H3CellPhysicsAndStateHelper.extractClimateState(this); }
    /** @param state climate state component to apply */
    public void setClimateState(ClimateState state) { H3CellPhysicsAndStateHelper.applyClimateState(this, state); }

    /** @return immutable biomass state snapshot */
    public BiomassState getBiomassState() { return H3CellPhysicsAndStateHelper.extractBiomassState(this); }
    /** @param state biomass state component to apply */
    public void setBiomassState(BiomassState state) { H3CellPhysicsAndStateHelper.applyBiomassState(this, state); }

    /** @return immutable demographic state snapshot */
    public DemographicState getDemographicState() { return H3CellPhysicsAndStateHelper.extractDemographicState(this); }
    /** @param state demographic state component to apply */
    public void setDemographicState(DemographicState state) { H3CellPhysicsAndStateHelper.applyDemographicState(this, state); }

    /** @return immutable mineral state snapshot */
    public MineralState getMineralState() { return H3CellPhysicsAndStateHelper.extractMineralState(this); }
    /** @param state mineral state component to apply */
    public void setMineralState(MineralState state) { H3CellPhysicsAndStateHelper.applyMineralState(this, state); }

    // =========================================================================
    // STANDARD GETTERS & SETTERS
    // =========================================================================

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getH3Index() { return h3Index; }
    public void setH3Index(Long h3Index) { this.h3Index = h3Index; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Double getElevation() { return elevation; }
    public void setElevation(Double elevation) { this.elevation = elevation; }

    public Double getTemperature() { return temperature; }
    public void setTemperature(Double temperature) { this.temperature = temperature; }

    public Double getRainfall() { return rainfall; }
    public void setRainfall(Double rainfall) { this.rainfall = rainfall; }

    public Biome getBiome() { return biome; }
    public void setBiome(Biome biome) { this.biome = biome; }

    public Integer getPopulation() { return population; }
    public void setPopulation(Integer population) {
        int newPop = population != null ? population : 0;
        if (this.population == null || this.population != newPop) {
            this.popYouth = null;
            this.popAdult = null;
            this.popElderly = null;
            this.pop0to4 = null;
        }
        this.population = newPop;
        this.humanPopulation = (double) newPop;
    }

    public Double getFoodResource() { return foodResource; }
    public void setFoodResource(Double foodResource) { this.foodResource = foodResource; }

    public Double getWaterResource() { return waterResource; }
    public void setWaterResource(Double waterResource) { this.waterResource = waterResource; }

    public Double getWoodResource() { return woodResource; }
    public void setWoodResource(Double woodResource) { this.woodResource = woodResource; }

    public double getFluxPressure() { return fluxPressure; }
    public void setFluxPressure(double fluxPressure) { this.fluxPressure = fluxPressure; }

    @JsonIgnore public Polity getOwner() { return owner; }
    @JsonIgnore public void setOwner(Polity owner) { this.owner = owner; }

    public Double getHumanPopulation() {
        return humanPopulation != null ? humanPopulation : (population != null ? population.doubleValue() : 0.0);
    }
    public void setHumanPopulation(Double humanPopulation) {
        this.humanPopulation = humanPopulation != null ? humanPopulation : 0.0;
        this.population = (int) Math.round(this.humanPopulation);
    }

    public Double getBiomassLivestock() { return biomassLivestock; }
    public void setBiomassLivestock(Double val) { this.biomassLivestock = val; }
    public Double getBiomassFish() { return biomassFish; }
    public void setBiomassFish(Double val) { this.biomassFish = val; }
    public Double getBiomassAgriculture() { return biomassAgriculture; }
    public void setBiomassAgriculture(Double val) { this.biomassAgriculture = val; }
    public Double getBiomassNatural() { return biomassNatural; }
    public void setBiomassNatural(Double val) { this.biomassNatural = val; }
    public Double getEnergyWind() { return energyWind; }
    public void setEnergyWind(Double val) { this.energyWind = val; }
    public Double getEnergySolar() { return energySolar; }
    public void setEnergySolar(Double val) { this.energySolar = val; }
    public Double getEnergyFire() { return energyFire; }
    public void setEnergyFire(Double val) { this.energyFire = val; }
    public Double getEnergySlaves() { return energySlaves; }
    public void setEnergySlaves(Double val) { this.energySlaves = val; }
    public Double getEnergyFoodConsumed() { return energyFoodConsumed; }
    public void setEnergyFoodConsumed(Double val) { this.energyFoodConsumed = val; }
    public Double getResourceMetal() { return resourceMetal; }
    public void setResourceMetal(Double val) { this.resourceMetal = val; }
    public Double getResourcePreciousMetal() { return resourcePreciousMetal; }
    public void setResourcePreciousMetal(Double val) { this.resourcePreciousMetal = val; }
    public Double getSoilOrganicCarbon() { return soilOrganicCarbon; }
    public void setSoilOrganicCarbon(Double val) { this.soilOrganicCarbon = val; }
    public Double getSoilSalinity() { return soilSalinity != null ? soilSalinity : 0.0; }
    public void setSoilSalinity(Double val) { this.soilSalinity = val != null ? val : 0.0; }
    public Double getSoilDepth() { return soilDepth != null ? soilDepth : 1.0; }
    public void setSoilDepth(Double val) { this.soilDepth = val != null ? val : 1.0; }
    public Double getTradeNetwork() { return tradeNetwork != null ? tradeNetwork : 0.0; }
    public void setTradeNetwork(Double val) { this.tradeNetwork = val != null ? val : 0.0; }
    public Double getResourceCoal() { return resourceCoal != null ? resourceCoal : 0.0; }
    public void setResourceCoal(Double val) { this.resourceCoal = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getResourceOil() { return resourceOil != null ? resourceOil : 0.0; }
    public void setResourceOil(Double val) { this.resourceOil = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getResourceGas() { return resourceGas != null ? resourceGas : 0.0; }
    public void setResourceGas(Double val) { this.resourceGas = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getResourceUranium() { return resourceUranium != null ? resourceUranium : 0.0; }
    public void setResourceUranium(Double val) { this.resourceUranium = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getResourceRareEarths() { return resourceRareEarths != null ? resourceRareEarths : 0.0; }
    public void setResourceRareEarths(Double val) { this.resourceRareEarths = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getMantleHeatFlow() { return mantleHeatFlow; }
    public void setMantleHeatFlow(Double val) { this.mantleHeatFlow = val; }
    public Double getFreshwaterAquifer() { return freshwaterAquifer; }
    public void setFreshwaterAquifer(Double val) { this.freshwaterAquifer = val; }
    public Double getAccessibleAquifer() { return accessibleAquifer; }
    public void setAccessibleAquifer(Double accessibleAquifer) { this.accessibleAquifer = accessibleAquifer; }
    public Double getPollutionLevel() { return pollutionLevel; }
    public void setPollutionLevel(Double pollutionLevel) { this.pollutionLevel = pollutionLevel; }
    public Double getResourceClay() { return resourceClay; }
    public void setResourceClay(Double val) { this.resourceClay = val; }
    public Double getResourceWork() { return resourceWork; }
    public void setResourceWork(Double val) { this.resourceWork = val; }
    public Double getResourceCapital() { return resourceCapital; }
    public void setResourceCapital(Double val) { this.resourceCapital = val; }
    public Double getLifespan() { return lifespan; }
    public void setLifespan(Double val) { this.lifespan = val; }
    public Double getFertility() { return fertility; }
    public void setFertility(Double val) { this.fertility = val; }
    public Double getGiniIndex() { return giniIndex; }
    public void setGiniIndex(Double val) { this.giniIndex = val; }

    public Integer getHomininSpecies() { return homininSpecies != null ? homininSpecies : 1; }
    public void setHomininSpecies(Integer val) { this.homininSpecies = val != null ? val : 1; }

    public boolean isBoundaryCell() { return boundaryCell; }
    public void setBoundaryCell(boolean boundaryCell) { this.boundaryCell = boundaryCell; }

    public Double getMovementFriction() { return movementFriction; }
    public void setMovementFriction(Double movementFriction) { this.movementFriction = movementFriction; }

    public Double getChokePointScore() { return chokePointScore != null ? chokePointScore : 0.0; }
    public void setChokePointScore(Double chokePointScore) {
        this.chokePointScore = chokePointScore != null ? Math.clamp(chokePointScore, 0.0, 1.0) : 0.0;
    }

    public Double getTransitTollRevenue() { return transitTollRevenue != null ? transitTollRevenue : 0.0; }
    public void setTransitTollRevenue(Double transitTollRevenue) {
        this.transitTollRevenue = transitTollRevenue != null ? Math.max(0.0, transitTollRevenue) : 0.0;
    }

    // =========================================================================
    // PRIMITIVE-SAFE UNBOXING ACCESSORS (ZERO-OVERHEAD HOT-PATH GETTERS)
    // =========================================================================

    public double getElevationOr(double defaultValue) { return elevation != null ? elevation : defaultValue; }
    public double getTemperatureOr(double defaultValue) { return temperature != null ? temperature : defaultValue; }
    public double getRainfallOr(double defaultValue) { return rainfall != null ? rainfall : defaultValue; }
    public int getPopulationOr(int defaultValue) { return population != null ? population : defaultValue; }
    public double getPopulationOr(double defaultValue) { return population != null ? population.doubleValue() : defaultValue; }
    public double getFoodResourceOr(double defaultValue) { return foodResource != null ? foodResource : defaultValue; }
    public double getWaterResourceOr(double defaultValue) { return waterResource != null ? waterResource : defaultValue; }
    public double getLatitudeOr(double defaultValue) { return latitude != null ? latitude : defaultValue; }
    public double getLongitudeOr(double defaultValue) { return longitude != null ? longitude : defaultValue; }
    public double getWoodResourceOr(double defaultValue) { return woodResource != null ? woodResource : defaultValue; }
    public double getHumanPopulationOr(double defaultValue) { return humanPopulation != null ? humanPopulation : defaultValue; }
    public double getBiomassLivestockOr(double defaultValue) { return biomassLivestock != null ? biomassLivestock : defaultValue; }
    public double getBiomassFishOr(double defaultValue) { return biomassFish != null ? biomassFish : defaultValue; }
    public double getBiomassAgricultureOr(double defaultValue) { return biomassAgriculture != null ? biomassAgriculture : defaultValue; }
    public double getBiomassNaturalOr(double defaultValue) { return biomassNatural != null ? biomassNatural : defaultValue; }
    public double getEnergyWindOr(double defaultValue) { return energyWind != null ? energyWind : defaultValue; }
    public double getEnergySolarOr(double defaultValue) { return energySolar != null ? energySolar : defaultValue; }
    public double getEnergyFireOr(double defaultValue) { return energyFire != null ? energyFire : defaultValue; }
    public double getEnergySlavesOr(double defaultValue) { return energySlaves != null ? energySlaves : defaultValue; }
    public double getEnergyFoodConsumedOr(double defaultValue) { return energyFoodConsumed != null ? energyFoodConsumed : defaultValue; }
    public double getResourceMetalOr(double defaultValue) { return resourceMetal != null ? resourceMetal : defaultValue; }
    public double getResourcePreciousMetalOr(double defaultValue) { return resourcePreciousMetal != null ? resourcePreciousMetal : defaultValue; }
    public double getResourceClayOr(double defaultValue) { return resourceClay != null ? resourceClay : defaultValue; }
    public double getResourceWorkOr(double defaultValue) { return resourceWork != null ? resourceWork : defaultValue; }
    public double getResourceCapitalOr(double defaultValue) { return resourceCapital != null ? resourceCapital : defaultValue; }
    public double getSoilOrganicCarbonOr(double defaultValue) { return soilOrganicCarbon != null ? soilOrganicCarbon : defaultValue; }
    public double getSoilSalinityOr(double defaultValue) { return soilSalinity != null ? soilSalinity : defaultValue; }
    public double getSoilDepthOr(double defaultValue) { return soilDepth != null ? soilDepth : defaultValue; }
    public double getTradeNetworkOr(double defaultValue) { return tradeNetwork != null ? tradeNetwork : defaultValue; }
    public double getResourceCoalOr(double defaultValue) { return resourceCoal != null ? resourceCoal : defaultValue; }
    public double getResourceOilOr(double defaultValue) { return resourceOil != null ? resourceOil : defaultValue; }
    public double getResourceGasOr(double defaultValue) { return resourceGas != null ? resourceGas : defaultValue; }
    public double getResourceUraniumOr(double defaultValue) { return resourceUranium != null ? resourceUranium : defaultValue; }
    public double getResourceRareEarthsOr(double defaultValue) { return resourceRareEarths != null ? resourceRareEarths : defaultValue; }
    public double getMantleHeatFlowOr(double defaultValue) { return mantleHeatFlow != null ? mantleHeatFlow : defaultValue; }
    public double getFreshwaterAquiferOr(double defaultValue) { return freshwaterAquifer != null ? freshwaterAquifer : defaultValue; }
    public double getAccessibleAquiferOr(double defaultValue) { return accessibleAquifer != null ? accessibleAquifer : defaultValue; }
    public double getPollutionLevelOr(double defaultValue) { return pollutionLevel != null ? pollutionLevel : defaultValue; }
    public double getLifespanOr(double defaultValue) { return lifespan != null ? lifespan : defaultValue; }
    public double getFertilityOr(double defaultValue) { return fertility != null ? fertility : defaultValue; }
    public double getGiniIndexOr(double defaultValue) { return giniIndex != null ? giniIndex : defaultValue; }
    public double getMovementFrictionOr(double defaultValue) { return movementFriction != null ? movementFriction : defaultValue; }
    public double getChokePointScoreOr(double defaultValue) { return chokePointScore != null ? chokePointScore : defaultValue; }
    public double getTransitTollRevenueOr(double defaultValue) { return transitTollRevenue != null ? transitTollRevenue : defaultValue; }
    public int getHomininSpeciesOr(int defaultValue) { return homininSpecies != null ? homininSpecies : defaultValue; }
}
