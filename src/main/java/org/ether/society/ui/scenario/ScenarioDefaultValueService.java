/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.ui.scenario;

import javafx.scene.control.Control;

/**
 * Utility managing default value annotations, tooltips, right-click reset context menus,
 * and change-highlighting styling across scenario setup UI controls.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class ScenarioDefaultValueService {

    private ScenarioDefaultValueService() {
        // Utility class
    }

    /**
     * Attaches default value handling to a JavaFX control:
     * <ol>
     *     <li>Appends {@code "[DEFAULT VALUE: X]"} to the tooltip.</li>
     *     <li>Adds a right-click Context Menu ("Reset to default value (X)").</li>
     * </ol>
     *
     * @param <T> value type
     * @param control target UI control
     * @param defaultValue default reference value
     * @param resetAction callback to reset control to default
     * @param onParamChange callback invoked when value changes
     */
    public static <T> void attachDefaultValueHandling(Control control, T defaultValue, Runnable resetAction, Runnable onParamChange) {
        org.ether.society.ui.util.UIControlsHelper.attachDefaultValueHandling(control, defaultValue, resetAction, onParamChange);
    }

    public static void highlightControlIfModified(Control control, boolean isModified) {
        org.ether.society.ui.util.UIControlsHelper.highlightControlIfModified(control, isModified);
    }

    /**
     * Resolves the canonical default parameter value for Type B optional cliodynamic engines.
     *
     * @param engineKey unique class or identifier of the engine
     * @param paramKey parameter identifier
     * @return canonical default floating-point value
     */
    public static double getTypeBParamDefault(String engineKey, String paramKey) {
        if ("MaritimeHighwayEngine".equals(engineKey)) {
            if ("capitalBoostRate".equals(paramKey)) return 0.05;
            if ("frictionMultiplier".equals(paramKey)) return 0.20;
        } else if ("HydrologicalEngineeringEngine".equals(engineKey)) {
            if ("tenochtitlanTech".equals(paramKey)) return 3.5;
            if ("tenochtitlanCapital".equals(paramKey)) return 150.0;
            if ("aralRainfallThreshold".equals(paramKey)) return 300.0;
            if ("damMinElevation".equals(paramKey)) return 300.0;
        } else if ("SoilSalinizationHydrologyEngine".equals(engineKey)) {
            if ("salinizationRate".equals(paramKey)) return 0.02;
        } else if ("LandReclamationEngine".equals(engineKey)) {
            if ("polderTechThreshold".equals(paramKey)) return 4.0;
            if ("polderCapitalThreshold".equals(paramKey)) return 100.0;
        }
        return 0.0;
    }
}
