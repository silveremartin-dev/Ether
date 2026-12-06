/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.ui.resource;

import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.stage.Window;
import org.ether.society.data.ImageMapLoader;
import org.ether.society.data.OnlineMapService;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.generation.ProceduralGenerator;
import org.ether.society.model.EcologyPreset;
import org.ether.society.ui.PresetControlBar;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Shared editor host context bridging {@link org.ether.society.ui.ResourceDistributionPanel}
 * and all Tab 2 resource/geology/biome/climate/preview/export builders.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
public interface ResourceEditorContext {
    void notifyParamChange();
    void updatePreviewCanvas();
    void updateSummary();
    void updateLegend();
    int getGeologyViewComboIndex(int layerIdx);
    int getViewModeIndex();
    void selectViewMode(int viewModeIndex);
    PlanetPreset getActivePlanetPreset();
    void setActivePlanetPreset(PlanetPreset preset);
    Window getWindow();
    Node getHostNode();
    boolean isUpdatingFromPreset();
    void setUpdatingFromPreset(boolean updating);
    long getEpochYear();
    OnlineMapService getOnlineMapService();
    String getMapSourceComboValue();
    void setMapStatus(String status);
    void applyPresetMapSource(String sourceKey);
    double getSeismicActivityValue();
    double getVolcanicActivityValue();
    boolean isRadioImportBiomeSelected();
    Image getCustomBiomeImage();
    boolean isRadioImportHydroSelected();
    Image getCustomHydroImage();
    ResourceGeologySectionBuilder getGeologySectionBuilder();
    ResourceBiomeSectionBuilder getBiomeSectionBuilder();
    ResourceHydroSectionBuilder getHydroSectionBuilder();
    ResourceClimateSectionBuilder getClimateSectionBuilder();
    ProceduralGenerator getProceduralGenerator();
    ImageMapLoader getMapLoader();
    ComboBox<PlanetPreset> getPlanetPresetCombo();
    Supplier<PlanetPreset> getPlanetPresetSupplier();
    Consumer<PlanetPreset> getPlanetPresetApplyCallback();
    Slider getCrustalMetalSlider();
    Slider getPreciousMetalSlider();
    Slider getMantleHeatSlider();
    Slider getSeismicActivitySlider();
    Slider getVolcanicActivitySlider();
    TextField getSeedField();
    Label getEcoCompatibilityLabel();
    Label getResourceFileLabel();
    PresetControlBar<EcologyPreset> getEcologyPresetBar();
    Image getCustomResourceImage();
    void setCustomResourceImage(Image img);
    void setResourceFileLabelText(String text);
    boolean validateResourceSetup();
    void prepopulateGeologyTensors(String planetKey, long epochYear);
    void prepopulateGeologyTensors(String planetKey);
    String getGeologySourceDisplayName(String planetKey);
    int getActiveCellCount();
}
