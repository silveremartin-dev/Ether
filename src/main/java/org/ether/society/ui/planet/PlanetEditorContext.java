/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.ui.planet;

import javafx.scene.image.Image;
import javafx.stage.Window;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.generation.ProceduralGenerator;

/**
 * Shared editor host context bridging {@link org.ether.society.ui.PlanetGeneratorPanel}
 * and its modular section builders (astro, topography, climate, preview).
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
public interface PlanetEditorContext {
    void notifyParamChange();
    void updatePreview();
    boolean isUpdatingFromPreset();
    double getAtmosphericPressure();
    double getCo2Ppm();
    double getAlbedo();
    void calculateStellarIrradiance();
    void selectViewMode(int modeIndex);
    void applyMapSourcePreset(String sourceKey);
    void exportProceduralHeightmap();
    void exportProceduralClimateMap(String type);
    void fetchOnlineClimateData();
    double getRadiusKm();
    Window getWindow();
    PlanetPreset buildPresetFromUI();
    ProceduralGenerator getGenerator();
    Image getCustomElevationImage();
    boolean isElevationImportActive();
    Image getCustomClimateImage();
    boolean isTempImportActive();
    Image getCustomRainfallImage();
    boolean isPrecipImportActive();
    Image getCustomSeasonalityImage();
    boolean isSeasonImportActive();
    long getTempSeed(long baseSeed);
    long getPrecipSeed(long baseSeed);
    long getSeasonSeed(long baseSeed);
    void setBusyCursor(boolean busy);
}
