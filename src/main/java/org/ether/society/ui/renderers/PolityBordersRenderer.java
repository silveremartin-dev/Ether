/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.ui.renderers;

import javafx.scene.paint.Color;
import org.ether.society.database.H3Cell;

/**
 * Thematic Layer Renderer for political sovereignty, institutional maturity, Asabiyyah solidarity, and borders.
 * 
 * <p>Extracted from {@code H3MapCanvas} to decouple the core canvas rendering loop and camera
 * projection from thematic domain coloring, ensuring modularity, high maintainability, and clean SRP.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class PolityBordersRenderer {

    private static final Color NEUTRAL_CULTURE = Color.rgb(40, 45, 55);
    private static final Color NEUTRAL_ASABIYYAH = Color.rgb(40, 40, 50);
    private static final Color OCEAN_DARK = Color.rgb(15, 20, 40);
    private static final Color OCEAN_SLATE = Color.rgb(15, 25, 45);
    private static final Color[] ASABIYYAH_LUT = new Color[256];
    private static final Color[] MATURITY_LUT = new Color[256];
    private static final Color[] ELITE_LUT = new Color[256];
    private static final Color[] CONFLICT_LUT = new Color[256];
    static {
        for (int i = 0; i < 256; i++) {
            double t = i / 255.0;
            ASABIYYAH_LUT[i] = Color.color(1.0 - t, t, 0.2);
            MATURITY_LUT[i] = Color.color(0.4 + t * 0.5, 0.2, 0.6 + t * 0.4);
            ELITE_LUT[i] = Color.color(0.2 + t * 0.8, 0.2, 0.5 + t * 0.5);
            CONFLICT_LUT[i] = Color.color(t, 0.8 * (1.0 - t), 0.1);
        }
    }

    /** Constructs a PolityBordersRenderer. */
    public PolityBordersRenderer() {
    }

    /** Computes cultural identity tensor color. */
    public Color getCultureColor(H3Cell cell) {
        if (cell == null || cell.getOwner() == null) return NEUTRAL_CULTURE;
        return cell.getOwner().getColor();
    }

    /** Computes Ibn Khaldunian Asabiyyah collective cohesion color. */
    public Color getAsabiyyahColor(H3Cell cell) {
        if (cell == null || cell.getOwner() == null) return NEUTRAL_ASABIYYAH;
        double raw = cell.getOwner().getAsabiyyah();
        double asabiyyah = Double.isFinite(raw) ? Math.clamp(raw, 0.0, 1.0) : 0.5;
        return ASABIYYAH_LUT[(int) (asabiyyah * 255.0 + 0.5)];
    }

    /** Computes institutional maturity and bureaucratic depth color. */
    public Color getInstitutionalMaturityColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return OCEAN_DARK;
        double tech = org.ether.society.database.H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(cell);
        double mat = Math.clamp(tech / 10.0, 0.0, 1.0);
        return MATURITY_LUT[(int) (mat * 255.0 + 0.5)];
    }

    /** Computes administrative elite density color. */
    public Color getEliteDensityColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return OCEAN_SLATE;
        double gini = cell.getGiniIndexOr(0.2);
        double elite = Double.isFinite(gini) ? Math.clamp(gini * 1.8, 0.0, 1.0) : 0.36;
        return ELITE_LUT[(int) (elite * 255.0 + 0.5)];
    }

    /** Computes civil strife and geopolitical conflict risk color. */
    public Color getConflictColor(H3Cell cell) {
        if (cell == null || cell.getElevation() == null || cell.getElevation() <= 0) return OCEAN_SLATE;
        double gini = cell.getGiniIndexOr(0.3);
        double conflict = Double.isFinite(gini) ? Math.clamp(gini * 2.0, 0.0, 1.0) : 0.6;
        return CONFLICT_LUT[(int) (conflict * 255.0 + 0.5)];
    }
}
