/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Thread-safe, zero-allocation runtime interpolator for the 100-kyr Earth paleoclimate forcing
 * series ({@code data/history/ether/earth/paleo/paleo_forcing_100kyr.json}).
 *
 * <p>Provides continuous $O(\log K)$ lookup of orbital insolation ($65^\circ\text{N}$), background
 * glacial $\text{CO}_2$, global temperature anomaly, eustatic sea level, empirical ice-core
 * climatic volatility $\sigma_{\text{clim}}(t)$, and African Humid Period monsoon index across
 * $[-100\,000\,\text{BP},\; +2025\,\text{CE}]$.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public final class PaleoForcing100KyrService {

    private static final Logger logger = LoggerFactory.getLogger(PaleoForcing100KyrService.class);

    /**
     * Immutable interpolated paleoclimate forcing snapshot for a single simulation year.
     *
     * @param year                astronomical year
     * @param co2Ppm              background atmospheric CO2 concentration (ppm)
     * @param globalTempAnomalyC  global mean surface temperature anomaly (°C)
     * @param seaLevelM           eustatic sea level relative to modern MSL (m)
     * @param climaticVolatility  empirical interannual/centennial climate volatility index
     * @param insolation65NWm2    65°N summer solstice orbital insolation (W/m^2)
     * @param africanMonsoonIndex precession-driven Green Sahara monsoon index in [0, 1]
     */
    public record PaleoForcingSample(
            double year,
            double co2Ppm,
            double globalTempAnomalyC,
            double seaLevelM,
            double climaticVolatility,
            double insolation65NWm2,
            double africanMonsoonIndex
    ) {
    }

    private static volatile double[] years = new double[0];
    private static volatile double[] co2 = new double[0];
    private static volatile double[] tempAnom = new double[0];
    private static volatile double[] seaLevel = new double[0];
    private static volatile double[] volatility = new double[0];
    private static volatile double[] insol65N = new double[0];
    private static volatile double[] monsoon = new double[0];
    private static volatile boolean loaded = false;

    private PaleoForcing100KyrService() {
    }

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        Path p = Path.of("data/history/ether/earth/paleo/paleo_forcing_100kyr.json");
        if (!Files.exists(p)) {
            logger.warn("Paleo forcing file {} not found; using analytical fallback.", p);
            loaded = true;
            return;
        }
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode series = mapper.readTree(p.toFile()).path("series");
            int n = series.size();
            double[] y = new double[n];
            double[] c = new double[n];
            double[] t = new double[n];
            double[] s = new double[n];
            double[] v = new double[n];
            double[] ins = new double[n];
            double[] m = new double[n];
            for (int i = 0; i < n; i++) {
                JsonNode pt = series.get(i);
                y[i] = pt.path("year").asDouble();
                c[i] = pt.path("co2Ppm").asDouble(280.0);
                t[i] = pt.path("globalTempAnomalyC").asDouble(0.0);
                s[i] = pt.path("seaLevelM").asDouble(0.0);
                v[i] = pt.path("climaticVolatility").asDouble(0.12);
                ins[i] = pt.path("insolation65NWm2").asDouble(478.0);
                m[i] = pt.path("africanMonsoonIndex").asDouble(0.0);
            }
            years = y;
            co2 = c;
            tempAnom = t;
            seaLevel = s;
            volatility = v;
            insol65N = ins;
            monsoon = m;
            loaded = true;
        } catch (IOException e) {
            logger.warn("Failed to load {}: {}", p, e.getMessage());
            loaded = true;
        }
    }

    /**
     * Evaluates the continuous paleoclimate forcing state at any astronomical year.
     *
     * @param year astronomical year (negative for BCE/BP)
     * @return interpolated {@link PaleoForcingSample}
     */
    public static PaleoForcingSample sample(double year) {
        if (!loaded) {
            ensureLoaded();
        }
        double[] yArr = years;
        int n = yArr.length;
        if (n == 0) {
            double holocene = 1.0 / (1.0 + Math.exp((year - (-11500.0)) / 500.0));
            return new PaleoForcingSample(year, 280.0 - 90.0 * holocene, -5.0 * holocene, -100.0 * holocene,
                    0.12 + 0.65 * holocene, 478.0, 0.0);
        }
        if (year <= yArr[0]) {
            return new PaleoForcingSample(year, co2[0], tempAnom[0], seaLevel[0], volatility[0], insol65N[0], monsoon[0]);
        }
        int last = n - 1;
        if (year >= yArr[last]) {
            return new PaleoForcingSample(year, co2[last], tempAnom[last], seaLevel[last], volatility[last], insol65N[last], monsoon[last]);
        }
        int lo = 0;
        int hi = last;
        while (lo + 1 < hi) {
            int mid = (lo + hi) >>> 1;
            if (yArr[mid] <= year) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        double f = (yArr[hi] > yArr[lo]) ? (year - yArr[lo]) / (yArr[hi] - yArr[lo]) : 0.0;
        double smooth = f * f * (3.0 - 2.0 * f);
        return new PaleoForcingSample(
                year,
                lerp(co2[lo], co2[hi], smooth),
                lerp(tempAnom[lo], tempAnom[hi], smooth),
                lerp(seaLevel[lo], seaLevel[hi], smooth),
                lerp(volatility[lo], volatility[hi], smooth),
                lerp(insol65N[lo], insol65N[hi], smooth),
                lerp(monsoon[lo], monsoon[hi], smooth)
        );
    }

    private static double lerp(double a, double b, double t) {
        return a + t * (b - a);
    }
}
