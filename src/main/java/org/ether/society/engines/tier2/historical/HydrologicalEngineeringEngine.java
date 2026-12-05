/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.historical;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Anthropogenic Hydrological Landscape Engineering Engine.
 * 
 * Simulates major human-driven and climate-driven water engineering and landscape transformations:
 * 1. Tenochtitlan / Lake Texcoco Urban Reclamation: Draining and infilling shallow inland lakes
 *    to construct urban metropolises and agricultural chinampas (Tech >= 3.5, Capital >= 150.0).
 * 2. Aral Sea Endorheic Desiccation: Inland lake shrinkage resulting from intensive upstream agricultural
 *    water diversion and high net evaporation rates (Tech >= 3.0, low rainfall).
 * 3. Mountain Water Reservoirs & Hydroelectric Dams: Construction of high-elevation water retention dams
 *    and reservoirs in rugged terrain (Elevation >= 300m, Tech >= 4.5, Capital >= 250.0), stabilizing
 *    regional water security and generating hydroelectric energy.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class HydrologicalEngineeringEngine extends AbstractSimulationEngine {
    public HydrologicalEngineeringEngine() {
        super("HydrologicalEngineeringEngine", "HydrologicalEngineeringEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }

    public static final double DEFAULT_TENOCHTITLAN_CAPITAL_THRESHOLD = 150.0;
    public static final double DEFAULT_ARAL_SEA_RAINFALL_THRESHOLD_MM = 300.0;
    public static final double DEFAULT_DAM_CAPITAL_THRESHOLD = 250.0;
    public static final double DEFAULT_DAM_MIN_ELEVATION_METERS = 300.0;

    @Override
    public void tick(org.ether.society.core.dod.WorldBuffer buf, double dtYears, double dtMonthly) {
        if (buf == null) return;
        int n = buf.getCapacity();
        byte[] biomes = buf.getBiomes();
        float[] capArr = buf.getResourceCapital();
        float[] elevArr = buf.getElevation();
        float[] rainArr = buf.getRainfall();
        float[] tempArr = buf.getTemperature();
        float[] popArr = buf.getHumanPopulation();
        float[] foodArr = buf.getFoodResource();
        float[] socArr = buf.getSoilOrganicCarbon();
        float[] waterArr = buf.getWaterResource();
        float[] solarArr = buf.getEnergySolar();

        byte lakeOrd = (byte) Biome.LAKE.ordinal();
        byte plainsOrd = (byte) Biome.PLAINS.ordinal();
        byte desertOrd = (byte) Biome.DESERT.ordinal();
        double dtSafeYears = Math.max(0.0001, dtYears);
        double dtSafeMonths = Math.max(0.001, dtMonthly);

        for (int i = 0; i < n; i++) {
            float capital = capArr[i];
            float elevation = elevArr[i];
            float rainfall = rainArr[i];
            float tempC = tempArr[i];
            float pop = popArr[i];
            byte biome = biomes[i];
            double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buf, i));
            double popEq = pop / areaScale;
            double capEq = capital / areaScale;
            double waterEq = waterArr[i] / areaScale;

            if (biome == lakeOrd && popEq >= 1500.0 && capEq >= DEFAULT_TENOCHTITLAN_CAPITAL_THRESHOLD && waterEq >= 50.0) {
                biomes[i] = plainsOrd;
                waterArr[i] = (float) Math.max(10.0 * areaScale, waterArr[i] - 50.0 * areaScale);
                // Reclaimed lacustrine chinampa silt enriches soil organic carbon (Lavoisier-compliant: NPP boost via EnvironmentalKernel, no ex-nihilo food)
                socArr[i] = Math.min(150.0f, Math.max(100.0f, socArr[i] + (float) (15.0 * dtSafeYears)));
            }

            // 2. Endorheic basin desiccation via Budyko (1974) aridity index Phi = PET / P (replacing hardcoded rainfall/temp cliffs)
            if (biome == lakeOrd) {
                double pet = org.ether.society.core.dod.EnvironmentalKernel.calculatePriestleyTaylorPET(tempC);
                double aridityIndex = pet / Math.max(10.0, rainfall);
                double aralDiversionGate = org.ether.society.core.math.SmoothMath.sigmoid(aridityIndex, 2.0, 0.4)
                        * org.ether.society.core.math.SmoothMath.sigmoid(capEq, 100.0, 35.0);
                if (aralDiversionGate > 1e-4) {
                    waterArr[i] = (float) Math.max(10.0 * areaScale, waterArr[i] - 20.0 * aralDiversionGate * areaScale * dtSafeMonths);
                    if (waterArr[i] <= 50.0 * areaScale) {
                        biomes[i] = desertOrd;
                    }
                }
            }

            // 3. Hydroelectric reservoir & gravitational head storage (Weisbach 1845; smooth C^infty elevation/moisture/capital gates)
            if (biome != lakeOrd) {
                double headGate = org.ether.society.core.math.SmoothMath.sigmoid(elevation, DEFAULT_DAM_MIN_ELEVATION_METERS, 80.0);
                double flowGate = org.ether.society.core.math.SmoothMath.sigmoid(rainfall, 200.0, 60.0);
                double damCapGate = org.ether.society.core.math.SmoothMath.sigmoid(capEq, DEFAULT_DAM_CAPITAL_THRESHOLD, 150.0);
                double damActivation = headGate * flowGate * damCapGate;
                if (damActivation > 1e-4) {
                    waterArr[i] = (float) Math.min(2500.0 * areaScale, waterArr[i] + (rainfall * 0.25 * damActivation * areaScale * dtSafeYears));
                    solarArr[i] = (float) Math.min(2000.0 * areaScale, solarArr[i] + (100.0 * damActivation * areaScale * dtSafeYears));
                }
            }
        }
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
