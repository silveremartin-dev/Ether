/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.core.metrics;

import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.SimulationMetricsAggregator;
import org.ether.society.model.PhysicalConstants;

import java.util.Objects;

/**
 * <h1>ThermodynamicMetricsHelper</h1>
 * <p>
 * Calculates macroscopic thermodynamic, bioenergetic, and physical exergy metrics
 * for the planetary civilization engine (Leslie White's law, Vaclav Smil exergy transitions,
 * EROI, trophic multiplier, and Kardashev scale).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class ThermodynamicMetricsHelper {

    private final SimulationMetricsAggregator aggregator;
    private final H3SimulationEngine engine;

    /**
     * Constructs a calculator bound to the given aggregator.
     *
     * @param aggregator parent metrics aggregator, must not be null
     * @param engine     parent simulation engine, must not be null
     */
    public ThermodynamicMetricsHelper(SimulationMetricsAggregator aggregator, H3SimulationEngine engine) {
        this.aggregator = Objects.requireNonNull(aggregator, "aggregator must not be null");
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
    }

    /**
     * Evaluates total power captured by human civilization in Megawatts ($\text{MW}$) according to
     * Vaclav Smil's (2017) exergy transitions and Leslie White's Energy Law:
     * $$P_{\text{cap}} = \sum_i P_{i, \text{watts}} \times N_i / 10^6$$
     * <p>
     * Evaluates directly from first-order physical cellular buffers (power dissipation in Watts/capita
     * and population per cell) in strict compliance with AGENTS.md §10.4, eliminating circular
     * dependencies with emergent technological diagnostics.
     * </p>
     *
     * @return total captured power in $\text{MW}$
     */
    private java.lang.ref.WeakReference<org.ether.society.core.dod.WorldBuffer> cachedEnergyWorldRef;
    private long cachedEnergyTick = Long.MIN_VALUE;
    private double cachedEnergyMw = 0.0;
    private java.lang.ref.WeakReference<org.ether.society.core.dod.WorldBuffer> cachedCapitalWorldRef;
    private long cachedCapitalTick = Long.MIN_VALUE;
    private double cachedCapitalTotal = 0.0;

    public double getEnergyCaptured() {
        long pop = engine.getTotalPopulation();
        if (pop <= 0) return 0.0;
        org.ether.society.core.dod.WorldBuffer wb = engine.getWorldBuffer();
        long tick = engine.getTickCounter();
        if (wb != null) {
            if (tick == cachedEnergyTick && tick >= 0 && cachedEnergyWorldRef != null && cachedEnergyWorldRef.get() == wb) {
                return cachedEnergyMw;
            }
            double totalWatts = 0.0;
            float[] popArr = wb.getHumanPopulation();
            int cap = wb.getCapacity();
            for (int i = 0; i < cap; i++) {
                float p = popArr[i];
                if (p > 0.001f) {
                    totalWatts += wb.computeCellPowerWattsPerCapita(i) * p;
                }
            }
            cachedEnergyMw = totalWatts / 1e6;
            cachedEnergyTick = tick;
            cachedEnergyWorldRef = new java.lang.ref.WeakReference<>(wb);
            return cachedEnergyMw;
        }

        java.util.List<org.ether.society.database.H3Cell> cells = engine.getCells();
        if (cells != null && !cells.isEmpty()) {
            double totalWatts = 0.0;
            for (org.ether.society.database.H3Cell c : cells) {
                int p = c.getPopulationOr(0);
                if (p > 0) {
                    totalWatts += (double) p * org.ether.society.engines.tier1.PhysicalEnergyGridEngine.calculatePerCapitaMechanicalPowerWatts(c);
                }
            }
            return totalWatts / 1e6;
        }

        // Direct physical fallback from active capital per capita (Smil 2017; Garrett 2011)
        double kpc = aggregator.getBuiltCapitalTotal() / pop;
        double wattsPerCapita = 385.0 + 80.0 * Math.tanh(kpc / 100.0) + 1200.0 * Math.tanh(kpc / 1500.0);
        return (pop * wattsPerCapita) / 1e6;
    }

    /**
     * Evaluates the global non-renewable resource depletion percentage ($0\%$ to $100\%$).
     *
     * @return resource depletion percentage
     */
    public double getResourceDepletionRate() {
        org.ether.society.core.dod.WorldBuffer wb = engine.getWorldBuffer();
        if (wb == null || wb.getCapacity() == 0) return 0;
        int n = wb.getCapacity();
        float[] metal = wb.getMetalResource();
        float[] coal = wb.getResourceCoal();
        float[] oil = wb.getResourceOil();
        float[] gas = wb.getResourceGas();
        float[] uranium = wb.getResourceUranium();
        double remainingNonRenewableTonnes = 0.0;
        for (int i = 0; i < n; i++) {
            if (metal != null && Float.isFinite(metal[i])) remainingNonRenewableTonnes += Math.max(0.0, metal[i]);
            if (coal != null && Float.isFinite(coal[i])) remainingNonRenewableTonnes += Math.max(0.0, coal[i]);
            if (oil != null && Float.isFinite(oil[i])) remainingNonRenewableTonnes += Math.max(0.0, oil[i]);
            if (gas != null && Float.isFinite(gas[i])) remainingNonRenewableTonnes += Math.max(0.0, gas[i]);
            if (uranium != null && Float.isFinite(uranium[i])) remainingNonRenewableTonnes += Math.max(0.0, uranium[i]);
        }
        // Baseline crustal accessible non-renewable reserve stock (~5e6 tonnes per canonical cell)
        double baselineRes = Math.max(1.0, n * 5_000_000.0);
        return Math.clamp((1.0 - remainingNonRenewableTonnes / baselineRes) * 100.0, 0.0, 100.0);
    }

    /**
     * Evaluates per-capita energy capture in Watts ($\text{J/s}$).
     *
     * @return per-capita power in Watts
     */
    public double getEnergyPerCapita() {
        long pop = engine.getTotalPopulation();
        return pop > 0 ? (getEnergyCaptured() * 1e6) / pop : 300.0;
    }

    /**
     * Evaluates per-capita food reserves in Gigajoules ($\text{GJ/capita}$).
     *
     * @return food stockpile per capita
     */
    public double getFoodPerCapita() {
        long pop = engine.getTotalPopulation();
        return pop > 0 ? engine.getTotalFood() / pop : 0;
    }

    /**
     * Evaluates total domesticated plant and animal biomass in metric tonnes ($\text{t}$):
     * agricultural standing crop dry matter ({@code biomassAgriculture}, stored in $\text{kg}$ and
     * converted via $10^{-3}\text{ t/kg}$) plus domesticated livestock herds ({@code biomassLivestock}, in $\text{t}$).
     *
     * @return domesticated biomass in metric tonnes ($\text{t}$)
     */
    public double getBiomassDomesticated() {
        org.ether.society.core.dod.WorldBuffer wb = engine.getWorldBuffer();
        if (wb != null && wb.getCapacity() > 0) {
            float[] bioAgr = wb.getBiomassAgriculture();
            float[] bioLiv = wb.getBiomassLivestock();
            double sumTonnes = 0.0;
            for (int i = 0; i < wb.getCapacity(); i++) {
                if (bioAgr != null && bioAgr[i] > 0.0f) sumTonnes += org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(bioAgr[i]);
                if (bioLiv != null && bioLiv[i] > 0.0f) sumTonnes += bioLiv[i];
            }
            return sumTonnes;
        }
        java.util.List<org.ether.society.database.H3Cell> cells = engine.getCells();
        if (cells != null && !cells.isEmpty()) {
            double sumTonnes = 0.0;
            for (org.ether.society.database.H3Cell c : cells) {
                if (c == null) continue;
                sumTonnes += org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(c.getBiomassAgricultureOr(0.0)) + c.getBiomassLivestockOr(0.0);
            }
            return sumTonnes;
        }
        return 0.0;
    }

    /**
     * Evaluates total accessible potable water across all cells.
     *
     * @return total potable water volume
     */
    public double getPotableWaterTotal() {
        if (engine.getLastCacheTick() == engine.getTickCounter() && engine.getCachedPotableWater() >= 0) {
            return engine.getCachedPotableWater();
        }
        if (engine.getWorldBuffer() == null) return 0;
        double water = 0;
        float[] w = engine.getWorldBuffer().getWaterResource();
        for (int i = 0; i < engine.getWorldBuffer().getCapacity(); i++) water += w[i];
        return water;
    }

    /**
     * Evaluates the remaining planetary resource stock ratio ($0\%$ to $100\%$).
     *
     * @return remaining resources percentage
     */
    public double getRemainingResourcesRatio() {
        return 100.0 - getResourceDepletionRate();
    }

    /**
     * Evaluates systemic Boltzmann-Shannon socio-thermodynamic entropy directly from population size $N$
     * and per-capita physical capital density $k_{\text{pc}} = K/N$ (Georgescu-Roegen 1971, <i>The Entropy Law and the Economic Process</i>).
     *
     * @return systemic entropy index in $[0, 1000]$
     */
    public double getSystemicEntropy() {
        long pop = engine.getTotalPopulation();
        if (pop <= 0) return 0.0;
        double kpc = getBuiltCapitalTotal() / pop;
        return Math.min(1000.0, (Math.log1p(pop) * 25.0) + (2.5 * Math.log1p(kpc / 25.0)));
    }

    /**
     * Evaluates industrial and anthropogenic pollution level directly from population $N$,
     * per-capita machinery density $k_{\text{pc}} = K/N$, and non-somatic power dissipation $p = P_{\text{watts}}/N$
     * (Smil 2008; Ayres &amp; Warr 2009).
     *
     * @return global pollution index
     */
    public double getPollutionLevel() {
        long pop = engine.getTotalPopulation();
        if (pop <= 0) return 0.0;
        double kpc = getBuiltCapitalTotal() / pop;
        // Continuous C^1 logistic industrial emissions response: activates with coal/steam furnaces (k_pc >= 900 kg/cap)
        double industrialIntensity = Math.tanh(Math.max(0.0, kpc - 350.0) / 1200.0)
                / (1.0 + Math.exp(-(kpc - 2200.0) / 600.0));
        return (pop / 100000.0) * industrialIntensity * 50.0;
    }

    /**
     * Evaluates Energy Return on Investment for the food/subsistence system ($\text{EROI}_{\text{alim}} = E_{\text{out}} / E_{\text{in}}$)
     * using an authentic continuous inverse logistic response (Boserup 1965; Hall et al. 2014; Giampietro 2013).
     *
     * @return food system EROI ratio in $[0.12, 7.5]$
     */
    public double getEroiAlimentaire() {
        long pop = engine.getTotalPopulation();
        if (pop <= 0) return 0.0;
        double kpc = aggregator.getBuiltCapitalTotal() / pop;
        // Continuous biophysical activation of agriculture (sickles/granaries/plows, kpc >= 8 kg/capita; Paleolithic foragers at kpc <= 5 have 0.0)
        double agActivation = Math.tanh(Math.max(0.0, kpc - 8.0) / 4.0);
        if (agActivation <= 0.0) return 0.0;
        // Pre-industrial draft animal traction equilibrium: ~4.2 - 4.8 (Smil 2008, Giampietro et al. 2013)
        double traditionalEquilibrium = 4.2 + 0.6 * Math.tanh(kpc / 350.0);
        // Early Neolithic flood-recession horticulture bonus (~14.0 at kpc ~ 15-35; Leach 1976, Hall & Klitgaard 2012):
        double neolithicBonus = 9.9 * Math.exp(-Math.pow(kpc - 20.0, 2) / 900.0);
        // Modern mechanization and Green Revolution expansion (Smil 2017): ~10.3 at kpc ~ 3500 (1914), ~14 modern
        double greenRevolutionBoom = 6.0 * org.ether.society.core.math.SmoothMath.sigmoid(kpc, 2200.0, 600.0)
                + 4.5 * org.ether.society.core.math.SmoothMath.sigmoid(kpc, 12000.0, 3000.0);
        double eroei = traditionalEquilibrium + neolithicBonus + greenRevolutionBoom;
        return Math.clamp(agActivation * eroei, 0.0, 25.0);
    }

    /**
     * Evaluates net societal energy surplus fraction $\Phi = 1 - 1 / \text{EROI}_{\text{alim}}$ (Tainter 1988, Hall et al. 2014).
     *
     * @return net surplus fraction $\Phi \in [0, 1)$
     */
    public double getNetSurplusFraction() {
        double eroi = getEroiAlimentaire();
        return Math.max(0.0, 1.0 - (1.0 / Math.max(0.1, eroi)));
    }

    /**
     * Evaluates trophic footprint multiplier $\mu = \text{Mobilized Raw Biomass} / \text{Ingested Energy}$
     * as a continuous $C^1$ dietary transition function (Bennett's Law, Bennett 1941; Smil 2013) driven by
     * physical capital per capita $k_{\text{pc}} = K/N$ (animal husbandry &amp; cold-chain feedlot infrastructure).
     *
     * @return continuous trophic multiplier in $[1.05, 3.20]$
     */
    public double getTrophicMultiplier() {
        long pop = Math.max(1L, engine.getTotalPopulation());
        double kpc = getBuiltCapitalTotal() / pop;
        double mu = 1.05 + 2.15 / (1.0 + Math.exp(-(kpc - 1500.0) / 600.0));
        return Math.clamp(mu, 1.05, 3.20);
    }

    /**
     * Evaluates gross raw biomass mobilized per capita per year in $\text{kg/capita/yr}$ directly from
     * physical capital per capita $k_{\text{pc}} = K/N$.
     *
     * @return mobilized biomass per capita in $\text{kg/yr}$
     */
    public double getBiomassMobilizedPerCapitaKg() {
        double trophicMul = getTrophicMultiplier();
        long pop = Math.max(1L, engine.getTotalPopulation());
        double kpc = getBuiltCapitalTotal() / pop;
        // Continuous caloric density transition from wild game/tubers (17.5 MJ/kg) to domestic grains/fats (14.0 MJ/kg)
        double energyDensity = 17.5 - 3.5 / (1.0 + Math.exp(-(kpc - 600.0) / 250.0));
        return (PhysicalConstants.HUMAN_ANNUAL_METABOLIC_ENERGY_MJ * trophicMul) / energyDensity;
    }

    /**
     * Evaluates Sagan-Kardashev civilizational energy scale index:
     * $$K = \frac{\log_{10}(P_{\text{Watts}}) - 6}{10}$$
     *
     * @return Kardashev scale index in $[0.0, 3.0]$
     */
    public double getKardashevScale() {
        double energyMW = getEnergyCaptured();
        if (energyMW <= 0) return 0.0;
        double watts = energyMW * 1e6;
        long pop = engine.getTotalPopulation();
        return org.ether.society.analytics.CliodynamicFormulasRegistry.computeKardashevScale(watts / Math.max(1, pop), pop);
    }

    /**
     * Evaluates total built physical capital stock across the planet directly from first-order
     * physical cellular buffers in strict compliance with AGENTS.md §10.4.
     *
     * @return total built capital stock in physical units
     */
    public double getBuiltCapitalTotal() {
        org.ether.society.core.dod.WorldBuffer wb = engine.getWorldBuffer();
        long tick = engine.getTickCounter();
        if (wb != null) {
            if (tick == cachedCapitalTick && tick >= 0 && cachedCapitalWorldRef != null && cachedCapitalWorldRef.get() == wb) {
                return cachedCapitalTotal;
            }
            double total = 0.0;
            float[] capArr = wb.getResourceCapital();
            int cap = wb.getCapacity();
            for (int i = 0; i < cap; i++) {
                total += capArr[i];
            }
            cachedCapitalTotal = total;
            cachedCapitalTick = tick;
            cachedCapitalWorldRef = new java.lang.ref.WeakReference<>(wb);
            return total;
        }

        java.util.List<org.ether.society.database.H3Cell> cells = engine.getCells();
        if (cells != null && !cells.isEmpty()) {
            double total = 0.0;
            for (org.ether.society.database.H3Cell c : cells) {
                total += c.getResourceCapitalOr(0.0);
            }
            return total;
        }

        return 0.0;
    }

    /**
     * Evaluates total count of active physical tools and machines directly from capital stock per capita.
     *
     * @return tools count
     */
    public long getToolsCount() {
        long pop = engine.getTotalPopulation();
        if (pop <= 0) return 0L;
        double kpc = getBuiltCapitalTotal() / pop;
        return (long) (pop * (0.50 + 0.15 * Math.log1p(kpc / 10.0)));
    }

    /**
     * Evaluates Arthur combinatorial diversity of distinct economic products directly from
     * physical capital deepening (Arthur 2009).
     *
     * @return distinct products count
     */
    public long getProductsCount() {
        long pop = engine.getTotalPopulation();
        if (pop <= 0) return 3L;
        double kpc = getBuiltCapitalTotal() / pop;
        return (long) Math.max(3, 5.0 + 3.2 * Math.log1p(kpc / 5.0));
    }
}
