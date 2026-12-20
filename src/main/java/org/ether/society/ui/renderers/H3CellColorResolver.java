/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.ui.renderers;

import javafx.scene.paint.Color;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.H3Cell;
import org.ether.society.h3.H3Service;
import org.ether.society.model.Biome;
import org.ether.society.ui.DisplayMode;
import org.ether.society.model.HabitatType;
import org.ether.society.model.PhysicalConstants;
import org.ether.society.ui.ScientificColorMap;

import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * High-performance color shader and analytical metric resolver for hexagonal planetary cells.
 *
 * <p>Extracted from {@code H3MapCanvas} to fulfill the Single Responsibility Principle (SRP)
 * by isolating thematic visual rendering, scientific false-color gradients, terrain hillshading,
 * solar terminator computation, and multi-layer optical blending into a dedicated, reusable shader module.</p>
 *
 * <p>Mathematical Foundations:
 * <ul>
 *   <li><b>Solar Terminator:</b> Approximates cosine insolation \(\cos(\theta_z) = \sin(\phi)\sin(\delta) + \cos(\phi)\cos(\delta)\cos(h)\)</li>
 *   <li><b>Hillshading (Lambertian):</b> \(\cos(\psi) = \frac{\nabla z \cdot L}{\|\nabla z\| \|L\|}\)</li>
 *   <li><b>Carrying Capacity:</b> \(K_{\text{cell}} = K_0 \cdot \beta_{\text{biome}} \cdot (1 + \alpha W) \cdot f(T)\)</li>
 * </ul>
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class H3CellColorResolver {

    private ScientificColorMap scientificColorMap = ScientificColorMap.TERRAIN;
    private final ThematicShaderRenderer thematicShaderRenderer;

    private WorldBuffer worldBuffer;
    private Map<Long, Integer> h3ToBufferIndexMap = Collections.emptyMap();
    private Map<Long, H3Cell> cellMap = Collections.emptyMap();
    private H3Service h3Service;

    private Set<DisplayMode> activeDisplayModes = Collections.emptySet();
    private boolean showHillshading = true;
    private boolean showSolarTerminator = false;

    /**
     * Constructs an H3CellColorResolver with default colormap configurations.
     */
    public H3CellColorResolver() {
        this(ScientificColorMap.TERRAIN);
    }

    /**
     * Constructs an H3CellColorResolver with a specified scientific colormap.
     *
     * @param colorMap initial scientific palette
     */
    public H3CellColorResolver(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TERRAIN;
        this.thematicShaderRenderer = new ThematicShaderRenderer(this.scientificColorMap);
    }

    // --- State setters ---

    public void setScientificColorMap(ScientificColorMap colorMap) {
        this.scientificColorMap = colorMap != null ? colorMap : ScientificColorMap.TERRAIN;
        if (this.thematicShaderRenderer != null) {
            this.thematicShaderRenderer.setScientificColorMap(this.scientificColorMap);
        }
    }

    public ScientificColorMap getScientificColorMap() {
        return scientificColorMap;
    }

    public void setWorldBuffer(WorldBuffer buffer) {
        this.worldBuffer = buffer;
        this.hillshadeCache.clear();
    }

    public void invalidateHillshadeCache() {
        this.hillshadeCache.clear();
    }

    public void setH3ToBufferIndexMap(Map<Long, Integer> map) {
        this.h3ToBufferIndexMap = map != null ? map : Collections.emptyMap();
    }

    private final Map<Long, Double> hillshadeCache = new java.util.HashMap<>();

    public void setCellMap(Map<Long, H3Cell> map) {
        this.cellMap = map != null ? map : Collections.emptyMap();
        this.hillshadeCache.clear();
    }

    public void setH3Service(H3Service h3Service) {
        this.h3Service = h3Service;
    }

    public void setActiveDisplayModes(Set<DisplayMode> modes) {
        this.activeDisplayModes = modes != null ? modes : Collections.emptySet();
    }

    public void setShowHillshading(boolean show) {
        this.showHillshading = show;
    }

    public void setShowSolarTerminator(boolean show) {
        this.showSolarTerminator = show;
    }

    // --- High-level color resolution ---

    /**
     * Resolves the primary or blended composite color for a cell based on active display modes and buffer state.
     *
     * @param cell the cell to query
     * @return JavaFX color representation
     */
    public Color getBufferOrCellColor(H3Cell cell) {
        if (cell == null) return Color.BLACK;
        Integer idx = (worldBuffer != null && !h3ToBufferIndexMap.isEmpty()) ? h3ToBufferIndexMap.get(cell.getH3Index()) : null;
        Biome cellBiome;
        boolean isWater;
        if (idx != null && idx >= 0 && idx < worldBuffer.getCapacity()) {
            int index = idx;
            cellBiome = Biome.fromOrdinal(worldBuffer.getBiomes()[index] & 0xFF);
            isWater = (cellBiome == Biome.OCEAN || cellBiome == Biome.DEEP_OCEAN || worldBuffer.getElevation()[index] <= 0);
        } else {
            cellBiome = cell.getBiome() != null ? cell.getBiome() : Biome.PLAINS;
            isWater = (cell.getBiome() == Biome.OCEAN || cell.getBiome() == Biome.DEEP_OCEAN || (cell.getElevation() != null && cell.getElevation() <= 0));
        }

        if (activeDisplayModes == null || activeDisplayModes.isEmpty()) {
            return getBiomeColor(cellBiome);
        }

        // If BIOME is one of the active layers, use it as the geographic base layer
        if (activeDisplayModes.contains(DisplayMode.BIOME)) {
            Color baseColor = thematicShaderRenderer.getBiomeColor(cellBiome);
            if (isWater) {
                // For water cells, if water-specific modes are active (like OCEAN_PH), blend them
                for (DisplayMode mode : activeDisplayModes) {
                    if (mode == DisplayMode.OCEAN_PH || mode == DisplayMode.WATER) {
                        Color wCol = getSingleModeColor(mode, cell, idx, cellBiome, isWater);
                        baseColor = CartographicOpticsHelper.blendColors(baseColor, wCol, 0.65);
                    }
                }
                return baseColor;
            }

            // On land: overlay each non-BIOME active layer on top of the terrain
            for (DisplayMode mode : activeDisplayModes) {
                if (mode == DisplayMode.BIOME) continue;

                if (mode == DisplayMode.POPULATION) {
                    int pop = 0;
                    if (idx != null && idx >= 0 && idx < worldBuffer.getCapacity()) {
                        pop = (int) worldBuffer.getHumanPopulation()[idx];
                    } else if (cell.getPopulation() != null) {
                        pop = cell.getPopulation();
                    }
                    if (pop > 0) {
                        double norm = Math.clamp(Math.log1p(pop) / Math.log1p(500), 0.0, 1.0);
                        Color popColor = thematicShaderRenderer.getPopulationColor(pop, false);
                        double alpha = 0.40 + 0.55 * norm;
                        baseColor = CartographicOpticsHelper.blendColors(baseColor, popColor, alpha);
                    }
                } else if (mode == DisplayMode.EPIDEMIC) {
                    int infected = cell.getEpidemicInfected() != null ? cell.getEpidemicInfected() : 0;
                    if (infected > 0) {
                        Color epiColor = thematicShaderRenderer.getEpidemicColor(cell);
                        baseColor = CartographicOpticsHelper.blendColors(baseColor, epiColor, 0.70);
                    }
                } else if (mode == DisplayMode.POLITICAL) {
                    if (cell.getOwner() != null) {
                        Color polColor = cell.getOwner().getColor();
                        baseColor = CartographicOpticsHelper.blendColors(baseColor, polColor, 0.60);
                    }
                } else {
                    Color overlayCol = getSingleModeColor(mode, cell, idx, cellBiome, isWater);
                    baseColor = CartographicOpticsHelper.blendColors(baseColor, overlayCol, 0.55);
                }
            }
            return baseColor;
        }

        // If BIOME is not active:
        if (activeDisplayModes.size() == 1) {
            DisplayMode single = activeDisplayModes.iterator().next();
            return getSingleModeColor(single, cell, idx, cellBiome, isWater);
        }

        // Multiple non-BIOME layers: start with the first and blend subsequent ones
        Iterator<DisplayMode> it = activeDisplayModes.iterator();
        DisplayMode first = it.next();
        Color composite = getSingleModeColor(first, cell, idx, cellBiome, isWater);
        while (it.hasNext()) {
            DisplayMode next = it.next();
            Color nextCol = getSingleModeColor(next, cell, idx, cellBiome, isWater);
            composite = CartographicOpticsHelper.blendColors(composite, nextCol, 0.50);
        }
        return composite;
    }

    private static final Color WATER_FALLBACK_COLOR = Color.rgb(10, 20, 50);

    /**
     * Resolves single-layer color mode with DOD buffer awareness.
     */
    public Color getSingleModeColor(DisplayMode mode, H3Cell cell, Integer bufferIndex, Biome cellBiome, boolean isWater) {
        if (bufferIndex != null && worldBuffer != null && bufferIndex >= 0 && bufferIndex < worldBuffer.getCapacity()) {
            int index = bufferIndex;
            return switch (mode) {
                case BIOME -> thematicShaderRenderer.getBiomeColor(cellBiome);
                case POPULATION -> thematicShaderRenderer.getPopulationColor((int) worldBuffer.getHumanPopulation()[index], isWater);
                case FOOD -> isWater ? WATER_FALLBACK_COLOR : thematicShaderRenderer.getFoodColor(worldBuffer.getFoodResource()[index]);
                case TEMPERATURE -> thematicShaderRenderer.getTemperatureColor(worldBuffer.getTemperature()[index]);
                case PRECIPITATION -> thematicShaderRenderer.getPrecipitationColor(worldBuffer.getRainfall()[index]);
                case TECHNOLOGY -> isWater ? WATER_FALLBACK_COLOR : thematicShaderRenderer.getTechColor((double) worldBuffer.computeEmergentTechnologyDiagnostic(index));
                case WATER -> thematicShaderRenderer.getWaterColor((double) worldBuffer.getWaterResource()[index]);
                case WOOD -> isWater ? WATER_FALLBACK_COLOR : thematicShaderRenderer.getWoodColor((double) worldBuffer.getWoodResource()[index]);
                case INEQUALITY -> isWater ? WATER_FALLBACK_COLOR : thematicShaderRenderer.getGiniColor((double) worldBuffer.getGiniIndex()[index]);
                case FLUX -> isWater ? WATER_FALLBACK_COLOR : thematicShaderRenderer.getPriceColor(worldBuffer.getLocalPrice()[index]);
                default -> getCellColorForMode(mode, cell, isWater);
            };
        }
        return getCellColorForMode(mode, cell, isWater);
    }

    /**
     * Resolves single-layer color mode for standalone cell objects.
     */
    public Color getCellColorForMode(DisplayMode mode, H3Cell cell, boolean isWater) {
        if (cell == null) return Color.BLACK;
        return switch (mode) {
            case MALTHUSIAN_PRESSURE -> thematicShaderRenderer.getMalthusianPressureColor(cell);
            case MINERAL_RESOURCES -> thematicShaderRenderer.getMineralResourcesColor(cell);
            case MINING_EXPLOITATION -> thematicShaderRenderer.getMiningExploitationColor(cell);
            case BIOME -> thematicShaderRenderer.getBiomeColor(cell.getBiome());
            case POPULATION -> thematicShaderRenderer.getPopulationColor(cell.getPopulation() != null ? cell.getPopulation() : 0, isWater);
            case FOOD -> thematicShaderRenderer.getFoodColor(cell.getFoodResource() != null ? cell.getFoodResource() : 0.0);
            case TEMPERATURE -> thematicShaderRenderer.getTemperatureColor(cell.getTemperature() != null ? cell.getTemperature() : 15.0);
            case PRECIPITATION -> thematicShaderRenderer.getPrecipitationColor(cell.getRainfall() != null ? cell.getRainfall() : 0.0);
            case TECHNOLOGY -> thematicShaderRenderer.getTechColor(org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(cell));
            case WATER -> thematicShaderRenderer.getWaterColor(cell.getWaterResource());
            case WOOD -> thematicShaderRenderer.getWoodColor(cell.getWoodResource());
            case INEQUALITY -> thematicShaderRenderer.getGiniColor(cell.getGiniIndex());
            case CAPACITY -> thematicShaderRenderer.getCapacityColor(cell);
            case MIGRATION -> thematicShaderRenderer.getMigrationColor(cell);
            case FLUX -> thematicShaderRenderer.getFluxPressureColor(cell);
            case CULTURE -> thematicShaderRenderer.getCultureColor(cell);
            case POLITICAL -> thematicShaderRenderer.getPoliticalColor(cell);
            case ASABIYYAH -> thematicShaderRenderer.getAsabiyyahColor(cell);
            case AGE_PYRAMID -> thematicShaderRenderer.getAgePyramidColor(cell);
            case ALBEDO -> thematicShaderRenderer.getAlbedoColor(cell);
            case EPIDEMIC -> thematicShaderRenderer.getEpidemicColor(cell);
            case FRICTION -> thematicShaderRenderer.getFrictionColor(cell);
            case ENERGY_CAPACITY -> thematicShaderRenderer.getEnergyCapacityColor(cell);
            case ENTROPY_POLLUTION -> thematicShaderRenderer.getEntropyPollutionColor(cell);
            case SOIL_QUALITY -> thematicShaderRenderer.getSoilQualityColor(cell);
            case BIODIVERSITY -> thematicShaderRenderer.getBiodiversityColor(cell);
            case HEALTH_LIFE_EXPECTANCY -> thematicShaderRenderer.getHealthLifeExpectancyColor(cell);
            case EDUCATION_LEVEL -> thematicShaderRenderer.getEducationLevelColor(cell);
            case HAPPINESS -> thematicShaderRenderer.getHappinessColor(cell);
            case CONFLICT -> thematicShaderRenderer.getConflictColor(cell);
            case INSTITUTIONAL_MATURITY -> thematicShaderRenderer.getInstitutionalMaturityColor(cell);
            case GDP_WEALTH -> thematicShaderRenderer.getGdpWealthColor(cell);
            case ELITE_DENSITY -> thematicShaderRenderer.getEliteDensityColor(cell);
            case COLLECTIVE_MEMORY -> thematicShaderRenderer.getCollectiveMemoryColor(cell);
            case COLLAPSE_RISK -> thematicShaderRenderer.getCollapseRiskColor(cell);
            case OCEAN_PH -> thematicShaderRenderer.getOceanPhColor(cell);
            case PERMAFROST -> thematicShaderRenderer.getPermafrostColor(cell);
            case HABITAT_INFRASTRUCTURE -> thematicShaderRenderer.getHabitatInfrastructureColor(cell);
            default -> thematicShaderRenderer.getBiomeColor(cell.getBiome());
        };
    }

    public double computeHillshadeFactor(H3Cell cell) {
        if (cell == null || !showHillshading) return 1.0;
        Long key = cell.getH3Index();
        if (key == null) return 1.0;
        Double cached = hillshadeCache.get(key);
        if (cached != null) return cached;
        double computed = CartographicOpticsHelper.computeHillshadeFactor(cell, true, h3Service, cellMap);
        hillshadeCache.put(key, computed);
        return computed;
    }

    public double computeSolarTerminatorFactor(H3Cell cell) {
        return CartographicOpticsHelper.computeSolarTerminatorFactor(cell, showSolarTerminator);
    }

    public Color getBiomeColor(Biome biome) { return thematicShaderRenderer.getBiomeColor(biome); }

    // --- Thematic and statistical queries ---

    public boolean hasThematicOverlay(H3Cell cell, DisplayMode primaryMode) {
        if (cell == null || activeDisplayModes == null) return false;
        if (!activeDisplayModes.contains(DisplayMode.BIOME) || activeDisplayModes.size() <= 1) {
            return false;
        }
        for (DisplayMode mode : activeDisplayModes) {
            if (mode == DisplayMode.BIOME) continue;
            double v = getCellDisplayValue(cell, mode, primaryMode);
            if (v > 0.05) return true;
        }
        return false;
    }

    public double getCellDisplayValue(H3Cell cell, DisplayMode mode, DisplayMode primaryMode) {
        if (mode == null) mode = primaryMode;
        if (worldBuffer != null && cell != null && !h3ToBufferIndexMap.isEmpty()) {
            Integer idx = h3ToBufferIndexMap.get(cell.getH3Index());
            if (idx != null && idx >= 0 && idx < worldBuffer.getCapacity()) {
                int index = idx;
                Double liveVal = switch (mode) {
                    case POPULATION -> (double) worldBuffer.getHumanPopulation()[index];
                    case FOOD -> (double) worldBuffer.getFoodResource()[index];
                    case TEMPERATURE -> (double) worldBuffer.getTemperature()[index];
                    case PRECIPITATION -> (double) worldBuffer.getRainfall()[index];
                    case TECHNOLOGY -> (double) worldBuffer.computeEmergentTechnologyDiagnostic(index);
                    case WATER -> (double) worldBuffer.getWaterResource()[index];
                    case WOOD -> (double) worldBuffer.getWoodResource()[index];
                    case INEQUALITY -> (double) worldBuffer.getGiniIndex()[index];
                    case FLUX -> (double) worldBuffer.getFluxPressure()[index];
                    case MINERAL_RESOURCES -> (double) worldBuffer.getMetalResource()[index];
                    case MINING_EXPLOITATION -> (double) worldBuffer.getResourceCapital()[index];
                    case ENERGY_CAPACITY -> (double) (worldBuffer.getEnergySolar()[index] + worldBuffer.getEnergyWind()[index] + worldBuffer.getEnergyFire()[index]);
                    case COLLECTIVE_MEMORY -> worldBuffer.getInformationBitsLog() != null ? (double) worldBuffer.getInformationBitsLog()[index] : null;
                    case SOIL_QUALITY -> worldBuffer.getSoilOrganicCarbon() != null ? (double) worldBuffer.getSoilOrganicCarbon()[index] : null;
                    case BIODIVERSITY -> worldBuffer.getBiomassNatural() != null ? (double) worldBuffer.getBiomassNatural()[index] : null;
                    case FRICTION -> worldBuffer.getFluxPressure() != null ? (double) worldBuffer.getFluxPressure()[index] : null;
                    default -> null;
                };
                if (liveVal != null) return liveVal;
            }
        }
        if (cell == null) return 0.0;
        return switch (mode) {
            case POPULATION -> cell.getPopulation() != null ? cell.getPopulation().doubleValue() : 0.0;
            case FOOD -> cell.getFoodResource() != null ? cell.getFoodResource() : 0.0;
            case TEMPERATURE -> cell.getTemperature() != null ? cell.getTemperature() : 15.0;
            case PRECIPITATION -> cell.getRainfall() != null ? cell.getRainfall() : 800.0;
            case TECHNOLOGY -> org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(cell);
            case MALTHUSIAN_PRESSURE -> cell.getPopulation() != null && thematicShaderRenderer.computeCarryingCapacity(cell) > 0 ? (double) cell.getPopulation() / thematicShaderRenderer.computeCarryingCapacity(cell) : 0.0;
            case MINERAL_RESOURCES -> (cell.getResourceMetal() != null ? cell.getResourceMetal() : 0.0) + (cell.getResourcePreciousMetal() != null ? cell.getResourcePreciousMetal() * 3.0 : 0.0);
            case MINING_EXPLOITATION -> Math.min(cell.getResourceCapital() != null ? cell.getResourceCapital() : 0.0, (cell.getResourceMetal() != null ? cell.getResourceMetal() : 0.0) + 10.0);
            case WATER -> cell.getWaterResource() != null ? cell.getWaterResource() : 0.0;
            case WOOD -> cell.getWoodResource() != null ? cell.getWoodResource() : 0.0;
            case INEQUALITY -> cell.getGiniIndex() != null ? cell.getGiniIndex() : 0.3;
            case FLUX -> cell.getFluxPressure();
            case ALBEDO -> cell.getDynamicAlbedo() != null ? cell.getDynamicAlbedo() : 0.30;
            case FRICTION -> cell.getMovementFriction() != null ? cell.getMovementFriction() : 1.0;
            case EPIDEMIC -> cell.getEpidemicInfected() != null ? cell.getEpidemicInfected().doubleValue() : 0.0;
            case AGE_PYRAMID -> (cell.getPop65to79() != null && cell.getPop80Plus() != null) ? (double)(cell.getPop65to79() + cell.getPop80Plus()) : 0.0;
            case ASABIYYAH -> cell.getOwner() != null ? cell.getOwner().getAsabiyyah() : 0.0;
            case HABITAT_INFRASTRUCTURE -> cell.getHabitatType() != HabitatType.NONE ? (cell.getHabitatIntegrity() != null ? cell.getHabitatIntegrity() * 100.0 : 100.0) : 0.0;
            default -> cell.getElevation() != null ? cell.getElevation() : 0.0;
        };
    }
}
