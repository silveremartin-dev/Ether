/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.database;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.ether.society.database.components.BiomassState;
import org.ether.society.database.components.ClimateState;
import org.ether.society.database.components.DemographicState;
import org.ether.society.database.components.MineralState;
import org.ether.society.model.Biome;

/**
 * Projection view object representing a single H3 hexagonal planetary cell.
 *
 * <p>Stores terrain, climate, ecological, demographic, and socio-economic tensor data as
 * unboxed primitives (zero boxed numeric fields) for UI rendering, persistence, and JDBC export.
 * Analytical equations and snapshot cloning are delegated to {@link H3CellPhysicsAndStateHelper}.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 * @see H3CellSocioDemographicBase
 * @see H3CellPhysicsAndStateHelper
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class H3Cell extends H3CellSocioDemographicBase implements Cloneable {

    private Long id;
    private Long h3Index;
    private double latitude = 0.0;
    private double longitude = 0.0;
    private double elevation = 0.0;
    private double temperature = 15.0;
    private double rainfall = 500.0;
    private Biome biome = Biome.PLAINS;

    private int population = 0;
    private double foodResource = 0.0;
    private double waterResource = 0.0;
    private double woodResource = 0.0;

    // --- Detailed Tracking (Human Headcount & Other Biomasses in metric tonnes [t]) ---
    private double humanPopulation = 0.0;
    private double biomassLivestock = 0.0;
    private double biomassFish = 0.0;
    private double biomassAgriculture = 0.0;
    private double biomassNatural = 0.0;

    // --- Detailed Tracking (Energy in Gigajoules [GJ]) ---
    private double energyWind = 0.0;
    private double energySolar = 0.0;
    private double energyFire = 0.0;
    private double energySlaves = 0.0;
    private double energyFoodConsumed = 0.0;

    // --- Detailed Tracking (Resources) ---
    private double resourceMetal = 0.0;
    private double resourcePreciousMetal = 0.0;
    private double resourceClay = 0.0;
    private double resourceWork = 0.0;
    private double resourceCapital = 0.0;
    private double soilOrganicCarbon = 25.0;
    private double soilSalinity = 0.0;
    private double soilDepth = 1.0;
    /** WorldClim Bio4 normalized thermal seasonality index in \([0.0, 1.0]\) (-1.0 if unset). */
    private double seasonality = -1.0;
    private double tradeNetwork = 0.0;
    private double resourceCoal = 0.0;
    private double resourceOil = 0.0;
    private double resourceGas = 0.0;
    private double resourceUranium = 0.0;
    private double resourceRareEarths = 0.0;
    private double mantleHeatFlow = 87.0;
    private double freshwaterAquifer = 0.0;
    private double accessibleAquifer = 0.0;
    private double pollutionLevel = 0.0;

    // --- Socio-Economic Indices (Primary Biophysical & Demographic Observables Only) ---
    private double lifespan = 40.0;
    private double fertility = 6.0;
    private double giniIndex = 0.0;
    /** Hominin species clade: 1 = Homo Sapiens, 2 = Homo Neanderthalensis, 3 = Denisovan / Archaic. */
    private int homininSpecies = 1;

    // --- Movement & Terrain Friction Matrix ---
    private double movementFriction = 1.0;
    private double chokePointScore = 0.0;
    private double transitTollRevenue = 0.0;

    // --- Transient Analytics / Simulation State ---
    private double fluxPressure = 0.0;
    @JsonIgnore private Polity owner;
    private boolean boundaryCell = false;

    /** Default no-arg constructor for Jackson deserialization. */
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
        this.latitude = latitude != null ? latitude : 0.0;
        this.longitude = longitude != null ? longitude : 0.0;
        this.elevation = 0.0;
        this.temperature = 15.0;
        this.rainfall = 500.0;
        this.biome = Biome.PLAINS;
    }

    @Override
    protected void ensureAgePyramidInitialized() {
        if (population > 0) {
            updateAgePyramidFromObservables();
        }
    }

    // =========================================================================
    // ANALYTICAL & DOMAIN METHODS (DELEGATED TO H3CellPhysicsAndStateHelper)
    // =========================================================================

    public double calculateMovementFriction() {
        return H3CellPhysicsAndStateHelper.calculateMovementFriction(this);
    }

    public double calculateDynamicAlbedo() {
        return H3CellPhysicsAndStateHelper.calculateDynamicAlbedo(this);
    }

    public void updateAgePyramidFromObservables() {
        H3CellPhysicsAndStateHelper.updateAgePyramidFromObservables(this);
        this.agePyramidDirty = false;
    }

    public void updateAgePyramidFromTotal() {
        updateAgePyramidFromObservables();
    }

    public double calculateAnnualMetabolicNeedGJ() {
        return H3CellPhysicsAndStateHelper.calculateAnnualMetabolicNeedGJ(this);
    }

    public static double getAvgHexagonAreaKm2(int resolution) {
        return org.ether.society.model.SpatialSurfaceHelper.resolveCellAreaKm2(resolution);
    }

    public double getEffectiveSurfaceAreaKm2() {
        return org.ether.society.model.SpatialSurfaceHelper.resolveEffectiveCellAreaKm2(this, 0.0);
    }

    public double getCellAreaKm2() {
        return org.ether.society.model.SpatialSurfaceHelper.resolveSphericalCellAreaKm2(
                h3Index != null ? h3Index : 0L, 0.0);
    }

    public H3Cell snapshot() {
        return H3CellStateSnapshotHelper.snapshot(this);
    }

    H3Cell copySnapshot() {
        try {
            return (H3Cell) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError("H3Cell implements Cloneable", e);
        }
    }

    // =========================================================================
    // DATA-ORIENTED DESIGN (DOD) COMPONENT ACCESSORS
    // =========================================================================

    public ClimateState getClimateState() { return H3CellStateSnapshotHelper.extractClimateState(this); }
    public void setClimateState(ClimateState state) { H3CellStateSnapshotHelper.applyClimateState(this, state); }

    public BiomassState getBiomassState() { return H3CellStateSnapshotHelper.extractBiomassState(this); }
    public void setBiomassState(BiomassState state) { H3CellStateSnapshotHelper.applyBiomassState(this, state); }

    public DemographicState getDemographicState() { return H3CellStateSnapshotHelper.extractDemographicState(this); }
    public void setDemographicState(DemographicState state) { H3CellStateSnapshotHelper.applyDemographicState(this, state); }

    public MineralState getMineralState() { return H3CellStateSnapshotHelper.extractMineralState(this); }
    public void setMineralState(MineralState state) { H3CellStateSnapshotHelper.applyMineralState(this, state); }

    // =========================================================================
    // STANDARD GETTERS & SETTERS
    // =========================================================================

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getH3Index() { return h3Index; }
    public void setH3Index(Long h3Index) { this.h3Index = h3Index; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude != null ? latitude : 0.0; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude != null ? longitude : 0.0; }

    public Double getElevation() { return elevation; }
    public void setElevation(Double elevation) { this.elevation = elevation != null ? elevation : 0.0; }

    public Double getTemperature() { return temperature; }
    public void setTemperature(Double temperature) { this.temperature = temperature != null ? temperature : 0.0; }

    public Double getRainfall() { return rainfall; }
    public void setRainfall(Double rainfall) { this.rainfall = rainfall != null ? rainfall : 0.0; }

    public Biome getBiome() { return biome; }
    public void setBiome(Biome biome) { this.biome = biome; }

    public Integer getPopulation() { return population; }
    public void setPopulation(Integer population) {
        int newPop = population != null ? population : 0;
        if (this.population != newPop) {
            this.agePyramidDirty = true;
        }
        this.population = newPop;
        this.humanPopulation = newPop;
    }

    public Double getFoodResource() { return foodResource; }
    public void setFoodResource(Double foodResource) { this.foodResource = foodResource != null ? foodResource : 0.0; }

    public Double getWaterResource() { return waterResource; }
    public void setWaterResource(Double waterResource) { this.waterResource = waterResource != null ? waterResource : 0.0; }

    public Double getWoodResource() { return woodResource; }
    public void setWoodResource(Double woodResource) { this.woodResource = woodResource != null ? woodResource : 0.0; }

    public double getFluxPressure() { return fluxPressure; }
    public void setFluxPressure(double fluxPressure) { this.fluxPressure = fluxPressure; }

    @JsonIgnore public Polity getOwner() { return owner; }
    @JsonIgnore public void setOwner(Polity owner) { this.owner = owner; }

    public Double getHumanPopulation() { return humanPopulation; }
    public void setHumanPopulation(Double humanPopulation) {
        double next = humanPopulation != null ? humanPopulation : 0.0;
        int nextInt = (int) Math.clamp(Math.round(next), 0L, Integer.MAX_VALUE);
        if (this.population != nextInt) {
            this.agePyramidDirty = true;
        }
        this.humanPopulation = next;
        this.population = nextInt;
    }

    public Double getBiomassLivestock() { return biomassLivestock; }
    public void setBiomassLivestock(Double val) { this.biomassLivestock = val != null ? val : 0.0; }
    public Double getBiomassFish() { return biomassFish; }
    public void setBiomassFish(Double val) { this.biomassFish = val != null ? val : 0.0; }
    public Double getBiomassAgriculture() { return biomassAgriculture; }
    public void setBiomassAgriculture(Double val) { this.biomassAgriculture = val != null ? val : 0.0; }
    public Double getBiomassNatural() { return biomassNatural; }
    public void setBiomassNatural(Double val) { this.biomassNatural = val != null ? val : 0.0; }
    public Double getEnergyWind() { return energyWind; }
    public void setEnergyWind(Double val) { this.energyWind = val != null ? val : 0.0; }
    public Double getEnergySolar() { return energySolar; }
    public void setEnergySolar(Double val) { this.energySolar = val != null ? val : 0.0; }
    public Double getEnergyFire() { return energyFire; }
    public void setEnergyFire(Double val) { this.energyFire = val != null ? val : 0.0; }
    public Double getEnergySlaves() { return energySlaves; }
    public void setEnergySlaves(Double val) { this.energySlaves = val != null ? val : 0.0; }
    public Double getEnergyFoodConsumed() { return energyFoodConsumed; }
    public void setEnergyFoodConsumed(Double val) { this.energyFoodConsumed = val != null ? val : 0.0; }
    public Double getResourceMetal() { return resourceMetal; }
    public void setResourceMetal(Double val) { this.resourceMetal = val != null ? val : 0.0; }
    public Double getResourcePreciousMetal() { return resourcePreciousMetal; }
    public void setResourcePreciousMetal(Double val) { this.resourcePreciousMetal = val != null ? val : 0.0; }
    public Double getSoilOrganicCarbon() { return soilOrganicCarbon; }
    public void setSoilOrganicCarbon(Double val) { this.soilOrganicCarbon = val != null ? val : 0.0; }
    public Double getSoilSalinity() { return soilSalinity; }
    public void setSoilSalinity(Double val) { this.soilSalinity = val != null ? val : 0.0; }
    public Double getSoilDepth() { return soilDepth; }
    public void setSoilDepth(Double val) { this.soilDepth = val != null ? val : 1.0; }
    public Double getSeasonality() { return seasonality; }
    public void setSeasonality(Double val) { this.seasonality = val != null ? val : -1.0; }
    public double getSeasonalityOr(double defaultValue) { return seasonality >= 0.0 ? seasonality : defaultValue; }
    public Double getTradeNetwork() { return tradeNetwork; }
    public void setTradeNetwork(Double val) { this.tradeNetwork = val != null ? val : 0.0; }
    public Double getResourceCoal() { return resourceCoal; }
    public void setResourceCoal(Double val) { this.resourceCoal = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getResourceOil() { return resourceOil; }
    public void setResourceOil(Double val) { this.resourceOil = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getResourceGas() { return resourceGas; }
    public void setResourceGas(Double val) { this.resourceGas = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getResourceUranium() { return resourceUranium; }
    public void setResourceUranium(Double val) { this.resourceUranium = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getResourceRareEarths() { return resourceRareEarths; }
    public void setResourceRareEarths(Double val) { this.resourceRareEarths = val != null ? Math.max(0.0, val) : 0.0; }
    public Double getMantleHeatFlow() { return mantleHeatFlow; }
    public void setMantleHeatFlow(Double val) { this.mantleHeatFlow = val != null ? val : 87.0; }
    public Double getFreshwaterAquifer() { return freshwaterAquifer; }
    public void setFreshwaterAquifer(Double val) { this.freshwaterAquifer = val != null ? val : 0.0; }
    public Double getAccessibleAquifer() { return accessibleAquifer; }
    public void setAccessibleAquifer(Double accessibleAquifer) { this.accessibleAquifer = accessibleAquifer != null ? accessibleAquifer : 0.0; }
    public Double getPollutionLevel() { return pollutionLevel; }
    public void setPollutionLevel(Double pollutionLevel) { this.pollutionLevel = pollutionLevel != null ? pollutionLevel : 0.0; }
    public Double getResourceClay() { return resourceClay; }
    public void setResourceClay(Double val) { this.resourceClay = val != null ? val : 0.0; }
    public Double getResourceWork() { return resourceWork; }
    public void setResourceWork(Double val) { this.resourceWork = val != null ? val : 0.0; }
    public Double getResourceCapital() { return resourceCapital; }
    public void setResourceCapital(Double val) { this.resourceCapital = val != null ? val : 0.0; }
    public Double getLifespan() { return lifespan; }
    public void setLifespan(Double val) { this.lifespan = val != null ? val : 40.0; }
    public Double getFertility() { return fertility; }
    public void setFertility(Double val) { this.fertility = val != null ? val : 6.0; }
    public Double getGiniIndex() { return giniIndex; }
    public void setGiniIndex(Double val) { this.giniIndex = val != null ? val : 0.0; }

    public Integer getHomininSpecies() { return homininSpecies; }
    public void setHomininSpecies(Integer val) { this.homininSpecies = val != null ? val : 1; }

    public boolean isBoundaryCell() { return boundaryCell; }
    public void setBoundaryCell(boolean boundaryCell) { this.boundaryCell = boundaryCell; }

    public Double getMovementFriction() { return movementFriction; }
    public void setMovementFriction(Double movementFriction) { this.movementFriction = movementFriction != null ? movementFriction : 1.0; }

    public Double getChokePointScore() { return chokePointScore; }
    public void setChokePointScore(Double chokePointScore) {
        this.chokePointScore = chokePointScore != null ? Math.clamp(chokePointScore, 0.0, 1.0) : 0.0;
    }

    public Double getTransitTollRevenue() { return transitTollRevenue; }
    public void setTransitTollRevenue(Double transitTollRevenue) {
        this.transitTollRevenue = transitTollRevenue != null ? Math.max(0.0, transitTollRevenue) : 0.0;
    }

    // =========================================================================
    // ZERO-OVERHEAD UNBOXED ACCESSORS
    // =========================================================================

    public double getElevationOr(double defaultValue) { return elevation; }
    public double getTemperatureOr(double defaultValue) { return temperature; }
    public double getRainfallOr(double defaultValue) { return rainfall; }
    public int getPopulationOr(int defaultValue) { return population; }
    public double getPopulationOr(double defaultValue) { return population; }
    public double getFoodResourceOr(double defaultValue) { return foodResource; }
    public double getWaterResourceOr(double defaultValue) { return waterResource; }
    public double getLatitudeOr(double defaultValue) { return latitude; }
    public double getLongitudeOr(double defaultValue) { return longitude; }
    public double getWoodResourceOr(double defaultValue) { return woodResource; }
    public double getHumanPopulationOr(double defaultValue) { return humanPopulation; }
    public double getBiomassLivestockOr(double defaultValue) { return biomassLivestock; }
    public double getBiomassFishOr(double defaultValue) { return biomassFish; }
    public double getBiomassAgricultureOr(double defaultValue) { return biomassAgriculture; }
    public double getBiomassNaturalOr(double defaultValue) { return biomassNatural; }
    public double getEnergyWindOr(double defaultValue) { return energyWind; }
    public double getEnergySolarOr(double defaultValue) { return energySolar; }
    public double getEnergyFireOr(double defaultValue) { return energyFire; }
    public double getEnergySlavesOr(double defaultValue) { return energySlaves; }
    public double getEnergyFoodConsumedOr(double defaultValue) { return energyFoodConsumed; }
    public double getResourceMetalOr(double defaultValue) { return resourceMetal; }
    public double getResourcePreciousMetalOr(double defaultValue) { return resourcePreciousMetal; }
    public double getResourceClayOr(double defaultValue) { return resourceClay; }
    public double getResourceWorkOr(double defaultValue) { return resourceWork; }
    public double getResourceCapitalOr(double defaultValue) { return resourceCapital; }
    public double getSoilOrganicCarbonOr(double defaultValue) { return soilOrganicCarbon; }
    public double getSoilSalinityOr(double defaultValue) { return soilSalinity; }
    public double getSoilDepthOr(double defaultValue) { return soilDepth; }
    public double getTradeNetworkOr(double defaultValue) { return tradeNetwork; }
    public double getResourceCoalOr(double defaultValue) { return resourceCoal; }
    public double getResourceOilOr(double defaultValue) { return resourceOil; }
    public double getResourceGasOr(double defaultValue) { return resourceGas; }
    public double getResourceUraniumOr(double defaultValue) { return resourceUranium; }
    public double getResourceRareEarthsOr(double defaultValue) { return resourceRareEarths; }
    public double getMantleHeatFlowOr(double defaultValue) { return mantleHeatFlow; }
    public double getFreshwaterAquiferOr(double defaultValue) { return freshwaterAquifer; }
    public double getAccessibleAquiferOr(double defaultValue) { return accessibleAquifer; }
    public double getPollutionLevelOr(double defaultValue) { return pollutionLevel; }
    public double getLifespanOr(double defaultValue) { return lifespan; }
    public double getFertilityOr(double defaultValue) { return fertility; }
    public double getGiniIndexOr(double defaultValue) { return giniIndex; }
    public double getMovementFrictionOr(double defaultValue) { return movementFriction; }
    public double getChokePointScoreOr(double defaultValue) { return chokePointScore; }
    public double getTransitTollRevenueOr(double defaultValue) { return transitTollRevenue; }
    public int getHomininSpeciesOr(int defaultValue) { return homininSpecies; }
}
