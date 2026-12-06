/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.ui;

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
import org.ether.society.persistence.ScenarioRepository;
import org.ether.society.ui.scenario.ScenarioEditorContext;
import org.ether.society.ui.scenario.ScenarioPresetRepository;
import org.ether.society.ui.scenario.ScenarioSimulationLauncher;
import org.ether.society.ui.scenario.ScenarioThermodynamicAutocalc;

import java.util.List;
import java.util.function.Consumer;

/**
 * Factory constructing the unified {@link ScenarioEditorContext} for all autonomous section builders
 * and subsystem controllers within {@link ScenarioSetupPanel}.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
final class ScenarioHostContextFactory {

    private ScenarioHostContextFactory() {
        // Utility factory class
    }

    static ScenarioEditorContext createContext(ScenarioSetupPanel panel) {
        return new ScenarioEditorContext() {
            @Override public void notifyParamChange() { panel.notifyParamChange(); }
            @Override public void generatePreview() { panel.generatePreview(); }
            @Override public void drawPreview() { panel.drawPreview(); }
            @Override public boolean hasPreviewCells() { return panel.currentPreviewCells != null && !panel.currentPreviewCells.isEmpty(); }
            @Override public void resetPreviewCells() { panel.currentPreviewCells = null; }
            @Override public void loadEarthHistoricalEvents() { panel.loadEarthHistoricalEvents(); }
            @Override public <T> void attachDefaultValueHandling(Control control, T defaultValue, Runnable resetAction) {
                panel.attachDefaultValueHandling(control, defaultValue, resetAction);
            }
            @Override public Window getWindow() { return panel.getScene() != null ? panel.getScene().getWindow() : null; }
            @Override public Node getContainerNode() { return panel; }
            @Override public boolean validateScenarioSetup() { return panel.validateScenarioSetup(); }
            @Override public Scenario getScenario() { return panel.getScenario(); }
            @Override public void applyScenarioToUI(Scenario scenario) { panel.applyScenarioToUI(scenario); }
            @Override public PlanetPreset getActivePlanetPreset() {
                return panel.activePlanetPreset != null ? panel.activePlanetPreset
                        : (panel.planetPresetCombo != null ? panel.planetPresetCombo.getValue() : null);
            }
            @Override public EcologyPreset getActiveEcologyPreset() { return panel.ecologyPresetCombo != null ? panel.ecologyPresetCombo.getValue() : null; }
            @Override public void onBundleLoaded(PlanetPreset planet, EcologyPreset ecology) {
                if (planet != null) {
                    panel.activePlanetPreset = planet;
                    if (panel.planetPresetCombo != null) {
                        if (!panel.planetPresetCombo.getItems().contains(planet)) panel.planetPresetCombo.getItems().add(planet);
                        panel.planetPresetCombo.setValue(planet);
                    }
                }
                if (ecology != null && panel.ecologyPresetCombo != null) {
                    if (!panel.ecologyPresetCombo.getItems().contains(ecology)) panel.ecologyPresetCombo.getItems().add(ecology);
                    panel.ecologyPresetCombo.setValue(ecology);
                }
                if (panel.onScenarioLoadedCallback != null) {
                    panel.onScenarioLoadedCallback.accept(panel.activePlanetPreset, ecology != null ? ecology : EcologyPreset.EARTH_STANDARD);
                }
            }
            @Override public void showIntegrityWarning(String message) {
                if (panel.validationErrorLabel != null && panel.validationErrorBanner != null) {
                    panel.validationErrorLabel.setText(message);
                    panel.validationErrorBanner.setVisible(true);
                    panel.validationErrorBanner.setManaged(true);
                }
            }
            @Override public int getH3Resolution() {
                return panel.h3ResolutionCombo != null && panel.h3ResolutionCombo.getValue() != null ? panel.h3ResolutionCombo.getValue() : 3;
            }
            @Override public boolean isClippingActive() { return panel.spatialBoundsBuilder.isClippingEnabled(); }
            @Override public boolean isClippingEnabled() { return panel.spatialBoundsBuilder.isClippingEnabled(); }
            @Override public double getClippingMinLat() { return panel.spatialBoundsBuilder.getMinLat(); }
            @Override public double getClippingMaxLat() { return panel.spatialBoundsBuilder.getMaxLat(); }
            @Override public double getClippingMinLng() { return panel.spatialBoundsBuilder.getMinLng(); }
            @Override public double getClippingMaxLng() { return panel.spatialBoundsBuilder.getMaxLng(); }
            @Override public void applySpatialClippingBounds(double minLat, double maxLat, double minLon, double maxLon) {
                panel.spatialBoundsBuilder.applySpatialClippingBounds(minLat, maxLat, minLon, maxLon);
            }
            @Override public boolean isGraphicSelectActive() { return panel.spatialBoundsBuilder.isGraphicSelectActive(); }
            @Override public void setGraphicSelectActive(boolean active) { panel.spatialBoundsBuilder.setGraphicSelectActive(active); }
            @Override public boolean isResumeFromSnapshotSelected() { return panel.isResumeFromSnapshotSelected(); }
            @Override public SaveMetadata getSelectedSnapshotMetadata() { return panel.getSelectedSnapshotMetadata(); }
            @Override public boolean isSimulationCurrentlyRunning() {
                return panel.isSimulationRunningSupplier != null && Boolean.TRUE.equals(panel.isSimulationRunningSupplier.get());
            }
            @Override public boolean isDirty() { return panel.isDirty(); }
            @Override public boolean promptSaveIfDirty(Window owner) { return panel.promptSaveIfDirty(owner); }
            @Override public void distributeInitialPopulation(List<H3Cell> cells) { panel.distributeInitialPopulation(cells); }
            @Override public void onCellsGenerated(List<H3Cell> cells) { panel.currentPreviewCells = cells; }
            @Override public void onPreviewCellsGenerated(List<H3Cell> cells) { panel.currentPreviewCells = cells; }
            @Override public void markClean() { if (panel.scenarioPresetBar != null) panel.scenarioPresetBar.markClean(); }
            @Override public void setPreviewStatusText(String text) {
                if (panel.previewStatusLabel != null) panel.previewStatusLabel.setText(text);
            }
            @Override public void selectPreviewMode(int modeIndex) {
                if (panel.previewModeCombo != null && panel.previewModeCombo.getSelectionModel().getSelectedIndex() != modeIndex) {
                    panel.previewModeCombo.getSelectionModel().select(modeIndex);
                }
            }
            @Override public void updatePreviewModesCombo() { panel.updatePreviewModesCombo(); }
            @Override public List<H3Cell> getPreviewCells() { return panel.getCells(); }
            @Override public boolean isUpdatingFromPreset() { return panel.isUpdatingFromPreset; }
            @Override public long getStartYear() {
                return panel.startYearSpinner != null && panel.startYearSpinner.getValue() != null ? panel.startYearSpinner.getValue().longValue() : -8000L;
            }
            @Override public double computeAutoCapitalFromYear(long year) { return ScenarioThermodynamicAutocalc.computeAutoCapitalFromYear(year); }
            @Override public void updatePreviewTitleText() { panel.updatePreviewTitleText(); }
            @Override public void updateBottomLegend() { panel.updateBottomLegend(); }
            @Override public String getScenarioDescription() {
                return panel.scenarioDescriptionArea != null ? panel.scenarioDescriptionArea.getText() : "Ether Scenario";
            }
            @Override public int getCultureVectorDimensions() {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getCultureVectorDimensions() : 9;
            }
            @Override public double getCulturalDiffusionRate() {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getCulturalDiffusionRate() : 0.05;
            }
            @Override public double getCulturalMutationRate() {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getCulturalMutationRate() : 0.02;
            }
            @Override public Image getCustomTensorImage(int index) {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getCustomTensorImage(index) : null;
            }
            @Override public boolean isTensorImportActive(int index) {
                return panel.culturalSectionBuilder != null && panel.culturalSectionBuilder.isTensorImportActive(index);
            }
            @Override public double getTensorParam1(int index) {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getTensorParam1(index) : 1.0;
            }
            @Override public double getTensorParam2(int index) {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getTensorParam2(index) : 1.0;
            }
            @Override public double getTensorParam3(int index) {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getTensorParam3(index) : 1.0;
            }
            @Override public long getTensorSeed(int index) {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getTensorSeed(index) : (11235L + index * 11111L);
            }
            @Override public Color evaluateProceduralTensorColor(int tIdx, double lat, double lon, double elev, double p1, double p2, double p3, long seed) {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.evaluateProceduralTensorColor(tIdx, lat, lon, elev, p1, p2, p3, seed) : Color.GRAY;
            }
            @Override public String getCulturalTensorTitle(int index) {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getCulturalTensorTitle(index) : "";
            }
            @Override public String getCulturalTensorPreviewName(int index) {
                return panel.culturalSectionBuilder != null ? panel.culturalSectionBuilder.getCulturalTensorPreviewName(index) : "";
            }
            @Override public Image getCustomDensityImage() {
                return panel.demographicSectionBuilder != null ? panel.demographicSectionBuilder.getCustomDensityImage() : null;
            }
            @Override public boolean isDensityImportActive() {
                return panel.demographicSectionBuilder != null && panel.demographicSectionBuilder.isDensityImportActive();
            }
            @Override public long getInitialHumanCount() {
                return panel.demographicSectionBuilder != null ? panel.demographicSectionBuilder.getInitialHumanCount() : 1_000_000L;
            }
            @Override public String getDensityPattern() {
                return panel.demographicSectionBuilder != null ? panel.demographicSectionBuilder.getDensityPattern() : "UNBIASED_NATURAL";
            }
            @Override public String getDemoSeed() { return panel.demoSeedField != null ? panel.demoSeedField.getText() : ""; }
            @Override public String getCultSeed() { return panel.cultSeedField != null ? panel.cultSeedField.getText() : ""; }
            @Override public Image getElevationImageForPreset(PlanetPreset preset) { return panel.getElevationImageForPreset(preset); }
            @Override public void applyPresetMapToCells(List<H3Cell> cells, PlanetPreset cfg) {
                panel.simulationLauncher.applyPresetMapToCells(cells, cfg, panel.getScenario());
            }
            @Override public void refreshSnapshotList() { panel.refreshSnapshotList(); }
            @Override public void refreshSnapshotListForScenario(Scenario s) { panel.refreshSnapshotListForScenario(s); }
            @Override public void updateStartButtonLabel() { panel.updateStartButtonLabel(); }
        };
    }

    static ScenarioSimulationLauncher createSimulationLauncher(ScenarioSetupPanel panel,
                                                              ScenarioRepository scenarioRepo,
                                                              Consumer<Scenario> onStartSimulation) {
        return new ScenarioSimulationLauncher(
                panel.editorContext,
                scenarioRepo,
                scenario -> { if (onStartSimulation != null) onStartSimulation.accept(scenario); });
    }

    static ScenarioPresetRepository createPresetManager(ScenarioSetupPanel panel, ScenarioRepository scenarioRepo) {
        return new ScenarioPresetRepository(panel.editorContext, scenarioRepo);
    }
}
