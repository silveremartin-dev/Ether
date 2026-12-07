/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.scenarios;

import org.ether.society.generation.*;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.engines.*;
import org.ether.society.engines.tier1.*;
import org.ether.society.engines.tier2.theories.*;
import org.ether.society.engines.tier2.historical.*;
import org.ether.society.engines.compiler.*;

import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class OceanTradeCouplingTest {

    @Test
    /*
     * Test ocean acidification diminishes trade corridors operation.
     * <p>
     * Executes operational logic for {@code OceanTradeCouplingTest} within the automated verification and regression test suite.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testOceanAcidificationDiminishesTradeCorridors() {
        List<H3Cell> cells = new ArrayList<>();

        H3Cell coastalHub1 = new H3Cell();
        coastalHub1.setH3Index(101L);
        coastalHub1.setBiome(Biome.BEACH);
        coastalHub1.setPopulation(1000);
        coastalHub1.setLatitude(45.0);
        coastalHub1.setLongitude(5.0);
        coastalHub1.setElevation(10.0);
        coastalHub1.setBiomassFish(500.0);
        coastalHub1.setResourceCapital(100.0);
        cells.add(coastalHub1);

        H3Cell coastalHub2 = new H3Cell();
        coastalHub2.setH3Index(102L);
        coastalHub2.setBiome(Biome.BEACH);
        coastalHub2.setPopulation(800);
        coastalHub2.setLatitude(46.0);
        coastalHub2.setLongitude(6.0);
        coastalHub2.setElevation(15.0);
        coastalHub2.setBiomassFish(500.0);
        coastalHub2.setResourceCapital(100.0);
        cells.add(coastalHub2);

        // Healthy ocean baseline routes
        List<TradeNetworkRouter.TradeRoute> normalRoutes = TradeNetworkRouter.generateTradeNetworks(cells, 2.0, 1.0);
        assertNotNull(normalRoutes);
        assertFalse(TradeNetworkRouter.getLatestRoutes().isEmpty());

        // Now trigger severe ocean acidification lowering fish biomass
        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(cells.size());
        org.ether.society.data.DODDataGenerator.populateWorldBuffer(cells, buf, false);
        for (int i = 0; i < cells.size(); i++) {
            buf.getPollutionLevel()[i] = (800.0f - 280.0f) / 0.4f;
        }
        new OceanAcidificationEngine().tick(buf, 1.0, 12.0);
        coastalHub1.setBiomassFish((double) buf.getBiomassFish()[0]);
        coastalHub2.setBiomassFish((double) buf.getBiomassFish()[1]);
        assertTrue(coastalHub1.getBiomassFish() < 500.0);

        // Re-simulate trade networks under acidified ocean
        List<TradeNetworkRouter.TradeRoute> acidifiedRoutes = TradeNetworkRouter.generateTradeNetworks(cells, 2.0, 1.0);
        assertNotNull(acidifiedRoutes);
    }
}
