/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.ui.scenario;

import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.stage.Window;
import org.ether.society.database.H3Cell;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.model.EcologyPreset;
import org.ether.society.model.Scenario;
import org.ether.society.persistence.SaveMetadata;

import java.util.List;

/**
 * Shared editor host context bridging {@link org.ether.society.ui.ScenarioSetupPanel}
 * and all Tab 3 scenario section builders, preview renderers, and launchers.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
public interface ScenarioEditorContext {
    void notifyParamChange();
    void generatePreview();
    void drawPreview();
    boolean hasPreviewCells();
    void resetPreviewCells();
    void loadEarthHistoricalEvents();
    <T> void attachDefaultValueHandling(Control control, T defaultValue, Runnable resetAction);
    Window getWindow();
    Node getContainerNode();
    boolean validateScenarioSetup();
    Scenario getScenario();
    void applyScenarioToUI(Scenario scenario);
    PlanetPreset getActivePlanetPreset();
    EcologyPreset getActiveEcologyPreset();
    void onBundleLoaded(PlanetPreset planet, EcologyPreset ecology);
    void showIntegrityWarning(String message);
    int getH3Resolution();
    boolean isClippingActive();
    boolean isClippingEnabled();
    double getClippingMinLat();
    double getClippingMaxLat();
    double getClippingMinLng();
    double getClippingMaxLng();
    void applySpatialClippingBounds(double minLat, double maxLat, double minLon, double maxLon);
    boolean isGraphicSelectActive();
    void setGraphicSelectActive(boolean active);
    boolean isResumeFromSnapshotSelected();
    SaveMetadata getSelectedSnapshotMetadata();
    boolean isSimulationCurrentlyRunning();
    boolean isDirty();
    boolean promptSaveIfDirty(Window owner);
    void distributeInitialPopulation(List<H3Cell> cells);
    void onCellsGenerated(List<H3Cell> cells);
    void onPreviewCellsGenerated(List<H3Cell> cells);
    void markClean();
    void setPreviewStatusText(String text);
    void selectPreviewMode(int modeIndex);
    void updatePreviewModesCombo();
    List<H3Cell> getPreviewCells();
    boolean isUpdatingFromPreset();
    long getStartYear();
    double computeAutoCapitalFromYear(long year);
    void updatePreviewTitleText();
    void updateBottomLegend();
    String getScenarioDescription();
    int getCultureVectorDimensions();
    double getCulturalDiffusionRate();
    double getCulturalMutationRate();
    Image getCustomTensorImage(int index);
    boolean isTensorImportActive(int index);
    double getTensorParam1(int index);
    double getTensorParam2(int index);
    double getTensorParam3(int index);
    long getTensorSeed(int index);
    Color evaluateProceduralTensorColor(int tIdx, double lat, double lon, double elev, double p1, double p2, double p3, long seed);
    String getCulturalTensorTitle(int index);
    String getCulturalTensorPreviewName(int index);
    Image getCustomDensityImage();
    boolean isDensityImportActive();
    long getInitialHumanCount();
    String getDensityPattern();
    String getDemoSeed();
    String getCultSeed();
    Image getElevationImageForPreset(PlanetPreset preset);
    void applyPresetMapToCells(List<H3Cell> cells, PlanetPreset cfg);
    void refreshSnapshotList();
    void refreshSnapshotListForScenario(Scenario s);
    void updateStartButtonLabel();
}
