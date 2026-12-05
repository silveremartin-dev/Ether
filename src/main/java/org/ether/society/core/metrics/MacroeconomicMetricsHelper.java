/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.core.metrics;

import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.SimulationMetricsAggregator;
import org.ether.society.database.H3Cell;

import java.util.Objects;

/**
 * <h1>MacroeconomicMetricsHelper</h1>
 * <p>
 * Calculates long-run economic history and macro-cliodynamic indices
 * (Ricardian land rent, currency debasement, real wages, sovereign debt burdens,
 * trade volumes, metal smelting per capita, and shipping freight costs).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class MacroeconomicMetricsHelper {

    private final SimulationMetricsAggregator aggregator;
    private final H3SimulationEngine engine;

    /**
     * Constructs a calculator bound to the given aggregator.
     *
     * @param aggregator parent metrics aggregator, must not be null
     * @param engine     parent simulation engine, must not be null
     */
    public MacroeconomicMetricsHelper(SimulationMetricsAggregator aggregator, H3SimulationEngine engine) {
        this.aggregator = Objects.requireNonNull(aggregator, "aggregator must not be null");
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
    }

    /**
     * Evaluates the Garrett-Lotka Exergy-Capital Index $\Phi_{\text{exergy}}(p, k_{\text{pc}})$ directly
     * from physical cellular power dissipation $p = P_{\text{watts}}/N$ and built capital $k_{\text{pc}} = K/N$.
     */
    private double computePhysicalExergyCapitalIndex() {
        long pop = Math.max(1L, engine.getTotalPopulation());
        double kpc = aggregator.getBuiltCapitalTotal() / pop;
        double powerW = aggregator.getEnergyPerCapita();
        return org.ether.society.analytics.CliodynamicFormulasRegistry.computeEmergentTechnologyLevel(powerW, kpc);
    }

    /**
     * Evaluates Ricardian land rent index (Ricardo 1817; Von Thünen 1826) driven by demographic density
     * and physical infrastructure capital per capita $k_{\text{pc}} = K/N$.
     *
     * @return land rent index
     */
    public double getLandRentIndex() {
        long pop = engine.getTotalPopulation();
        long populatedCells = engine.getPopulatedCellCount();
        double cellAreaKm2 = (engine.getCurrentScenario() != null && engine.getCurrentScenario().getCellSizeKm2() > 0)
                ? engine.getCurrentScenario().getCellSizeKm2()
                : org.ether.society.model.SpatialSurfaceHelper.resolveMeanCellAreaKm2(engine.getWorldBuffer());
        double densityPerKm2 = populatedCells > 0 ? (double) pop / (populatedCells * Math.max(1.0, cellAreaKm2)) : 0.0;
        double kpc = pop > 0 ? aggregator.getBuiltCapitalTotal() / pop : 0.0;
        return Math.min(100.0, densityPerKm2 * 1.2 + 2.5 * Math.log1p(kpc / 20.0));
    }

    /**
     * Evaluates silver coinage purity (%) gated strictly by real physical metallurgy and urban surplus
     * (zero Deep-Time leaks; Butcher &amp; Ponting 2014; Cat B #1 &amp; #4).
     *
     * @return coinage silver purity in $[0.0, 99.0]$ %
     */
    public double getCurrencyDebasement() {
        double metalSmeltKgCap = getMetalSmeltingPerCapitaKg();
        double urbanPct = aggregator.getUrbanizationRate();
        if (metalSmeltKgCap < 0.02 && urbanPct < 0.5) {
            return 0.0;
        }
        double stability = aggregator.getAsabiyyahSocialCohesionScore() * 100.0;
        double mintingGate = org.ether.society.core.math.SmoothMath.sigmoid(metalSmeltKgCap, 0.15, 0.08);
        double stress = Math.clamp(1.0 - (stability / 100.0), 0.0, 1.0);
        double bullionPurity = 96.0 * (1.0 - 0.72 * Math.pow(stress, 1.20));
        double fossilShare = aggregator.getFossilSharePrimaryEnergyPct();
        // Fiduciary paper/electronic currency transition follows real industrial fossil-energy share (> 55%)
        double fiduciaryShare = 0.90 * org.ether.society.core.math.SmoothMath.sigmoid(fossilShare, 62.0, 10.0);
        double effectivePurity = bullionPurity * (1.0 - fiduciaryShare) + 5.0 * fiduciaryShare;
        return Math.clamp(mintingGate * effectivePurity, 0.0, 98.5);
    }

    /**
     * Evaluates Robert C. Allen (2001) Real Unskilled Worker Purchasing Power directly from physical
     * useful work per capita, food surplus, and Gini distribution (decoupled from 1D \(\Phi_{\text{exergy}}\); Cat B #1).
     *
     * @return real unskilled wage index in $[50.0, 1000.0]$
     */
    public double getRealUnskilledWageIndex() {
        long pop = Math.max(1L, engine.getTotalPopulation());
        org.ether.society.core.dod.WorldBuffer wb = engine.getWorldBuffer();
        org.ether.society.model.OrganismBiophysicalProfile organism = wb != null
                ? wb.getOrganismProfile() : org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS;
        double powerW = aggregator.getEnergyPerCapita();
        double piP = organism.computeMetabolicRatio(powerW);
        double piK = organism.computeExtendedPhenotypeRatio(aggregator.getBuiltCapitalTotal(), pop);
        double usefulWorkEff = 0.08 + 0.34 * Math.tanh(piK / 35.0);
        double usefulPowerRatio = Math.max(0.0, piP - 1.0) * usefulWorkEff;
        double gini = Math.clamp(engine.getCurrentGini(), 0.05, 0.85);
        double laborShare = 1.0 - 0.55 * gini;
        double wage = 75.0 + 185.0 * Math.pow(usefulPowerRatio, 0.95) * laborShare;
        return Math.clamp(wage, 50.0, 1000.0);
    }

    /**
     * Evaluates Reinhart &amp; Rogoff (2009) Sovereign Debt Burden (% of GWP), gated strictly by real
     * urban/metallurgical state observables (eliminates Deep-Time leaks in {@code green_sahara}; Cat B #4).
     *
     * @return sovereign debt burden in $[0.0, 250.0]$ %
     */
    public double getSovereignDebtBurdenPct() {
        double urbanPct = aggregator.getUrbanizationRate();
        double metalSmelt = getMetalSmeltingPerCapitaKg();
        if (urbanPct < 0.5 && metalSmelt < 0.05) {
            return 0.0;
        }
        double trade = getGlobalTradeVolumeIndex();
        double literacy = aggregator.getLiteracyRate();
        double stability = aggregator.getHappinessIndex();
        return org.ether.society.analytics.CliodynamicFormulasRegistry.computeSovereignDebtBurden(
                trade, literacy, stability, computePhysicalExergyCapitalIndex());
    }

    /**
     * Evaluates Global Trade Volume Index ($100 = 1913\text{ Level}$) directly from real physical
     * {@link org.ether.society.core.dod.WorldBuffer#getCommercialFluxVolume()} and active oceanic trade corridors
     * (decoupled from scalar \(\Phi_{\text{exergy}}\); Cat B #1).
     *
     * @return global trade volume index
     */
    public double getGlobalTradeVolumeIndex() {
        org.ether.society.core.dod.WorldBuffer wb = engine.getWorldBuffer();
        double activeOceanicCorridors = org.ether.society.engines.tier2.theories.TradeNetworkRouter.getLatestMaritimeOceanicVolume();
        if (wb != null && wb.getCommercialFluxVolume() != null && wb.getCapacity() > 0) {
            float[] flux = wb.getCommercialFluxVolume();
            double totalFlux = 0.0;
            for (int i = 0; i < wb.getCapacity(); i++) {
                totalFlux += Math.max(0.0, flux[i]);
            }
            if (totalFlux > 1.0e-3 || activeOceanicCorridors > 0.0) {
                double combined = totalFlux + activeOceanicCorridors * 0.25;
                return Math.clamp(0.18 * Math.pow(combined, 0.65), 0.0, 3500.0);
            }
        }
        return org.ether.society.analytics.CliodynamicFormulasRegistry.computeGlobalTradeVolume(
                computePhysicalExergyCapitalIndex());
    }

    /**
     * Evaluates domestic inland fluvial and canal freight transport volume index, combining
     * physical inland waterway capacity with active continental/fluvial corridors from
     * {@link org.ether.society.engines.tier2.theories.TradeNetworkRouter}.
     *
     * @return inland fluvial freight index
     */
    public double getInlandFluvialFreightVolume() {
        double baseFluvialVolume = org.ether.society.analytics.CliodynamicFormulasRegistry.computeInlandFluvialFreightVolume(
                computePhysicalExergyCapitalIndex());
        double activeFluvialCorridors = org.ether.society.engines.tier2.theories.TradeNetworkRouter.getLatestInlandFluvialVolume();
        if (activeFluvialCorridors > 0.0) {
            return Math.clamp(baseFluvialVolume + 0.10 * Math.log1p(activeFluvialCorridors), 0.0, 5000.0);
        }
        return baseFluvialVolume;
    }

    /**
     * Evaluates Per-Capita Metal Smelting Output ($\text{kg/capita/yr}$) directly from real simulated
     * {@link org.ether.society.core.dod.WorldBuffer#getMetalExtractionFlux()} (decoupled from \(\Phi_{\text{exergy}}\); Cat B #1).
     *
     * @return metal smelting output in $\text{kg/capita/yr}$
     */
    public double getMetalSmeltingPerCapitaKg() {
        org.ether.society.core.dod.WorldBuffer wb = engine.getWorldBuffer();
        long pop = engine.getTotalPopulation();
        if (wb != null && wb.getMetalExtractionFlux() != null && pop > 0) {
            float[] flux = wb.getMetalExtractionFlux();
            double totalTonnesYr = 0.0;
            for (int i = 0; i < wb.getCapacity(); i++) {
                totalTonnesYr += Math.max(0.0, flux[i]);
            }
            if (totalTonnesYr > 1.0e-6) {
                double kgPerCap = org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(totalTonnesYr) / pop;
                return Math.clamp(kgPerCap, 0.0, 350.0);
            }
        }
        return org.ether.society.analytics.CliodynamicFormulasRegistry.computeMetalSmeltingPerCapita(
                computePhysicalExergyCapitalIndex());
    }

    /**
     * Evaluates Harley (1988) / Mohammed &amp; Williamson (2004) Real Maritime Shipping Freight Cost Index ($100 = 1913\text{ Level}$).
     *
     * @return real maritime freight cost index
     */
    public double getShippingFreightCostIndex() {
        return org.ether.society.analytics.CliodynamicFormulasRegistry.computeShippingFreightCostIndex(
                computePhysicalExergyCapitalIndex());
    }
}
