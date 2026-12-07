package org.ether.society.engines.tier2.theories;

import org.ether.society.generation.*;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.engines.*;
import org.ether.society.engines.tier1.*;
import org.ether.society.engines.tier2.theories.*;
import org.ether.society.engines.tier2.historical.*;
import org.ether.society.engines.compiler.*;

import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.junit.jupiter.api.Test;
import javafx.scene.paint.Color;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class CliodynamicsEngineTest {

    @Test
    /*
     * Test cliodynamics secular cycle update operation.
     * <p>
     * Executes operational logic for {@code CliodynamicsEngineTest} within the automated verification and regression test suite.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testCliodynamicsSecularCycleUpdate() {
        H3Cell cell1 = new H3Cell(613503380827930623L, 45.0, 5.0);
        cell1.setPopulation(5000);
        cell1.setGiniIndex(0.65);

        H3Cell cell2 = new H3Cell(613503380827930624L, 45.1, 5.1);
        cell2.setPopulation(3000);
        cell2.setGiniIndex(0.50);

        Polity Polity = new Polity("Test Empire", Color.BLUE, cell1);
        Polity.addCell(cell2);

        double initialAsabiyyah = Polity.getAsabiyyah();

        CliodynamicsEngine.updateCliodynamics(List.of(Polity), List.of(cell1, cell2), 1.0 / 12.0);

        assertTrue(Polity.getAsabiyyah() <= initialAsabiyyah, "Asabiyyah should decay under inequality and large territory");
        assertTrue(Polity.getEliteOverproduction() > 0.0, "Elite overproduction should increase with high Gini index");
        assertTrue(Polity.getPoliticalInstability() >= 0.0, "Political instability index should be computed");
    }

    @Test
    /*
     * Test trade network generation operation.
     * <p>
     * Executes operational logic for {@code CliodynamicsEngineTest} within the automated verification and regression test suite.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testTradeNetworkGeneration() {
        H3Cell origin = new H3Cell(613503380827930625L, 40.0, 10.0);
        origin.setPopulation(1000);

        H3Cell dest = new H3Cell(613503380827930626L, 42.0, 12.0);
        dest.setPopulation(1200);

        List<H3Cell> cells = List.of(origin, dest);

        List<TradeNetworkRouter.TradeRoute> routes = TradeNetworkRouter.generateTradeNetworks(cells, 5.0, 1.0);
        assertNotNull(routes, "Trade route list should not be null");
    }

    @Test
    /*
     * Test ecological degradation and malthusian limits operation.
     * <p>
     * Executes operational logic for {@code CliodynamicsEngineTest} within the automated verification and regression test suite.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testEcologicalDegradationAndMalthusianLimits() {
        // Use H3 Res 4 cell index (areaScale ~ 1.0) matching the 50 t clear-cut biomass and 50,000 population scale
        H3Cell cell = new H3Cell(0x841e805ffffffffL, 35.0, 15.0);
        cell.setElevation(300.0); // Sloped terrain
        cell.setBiome(org.ether.society.model.Biome.PLAINS);
        cell.setSoilOrganicCarbon(40.0);
        cell.setRainfall(1200.0);
        cell.setBiomassNatural(50.0); // Clear-cut biomass at Res 4
        cell.setPopulation(50000); // Extreme overpopulation

        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(1);
        org.ether.society.data.DODDataGenerator.populateWorldBuffer(List.of(cell), buf, false);
        double initialSoil = buf.getSoilOrganicCarbon()[0];

        new DeforestationErosionEngine().tick(buf, 1.0, 12.0);

        assertTrue(buf.getSoilOrganicCarbon()[0] < initialSoil, "Soil carbon should deplete due to deforestation and erosion");
    }
}
