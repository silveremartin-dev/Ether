package org.ether.society.core.dod;

import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.PhysicalConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Thermodynamic Cultural Simulation Kernel (Langevin Stochastic Differential Equation Bridge).
 * <p>
 * Models stochastic cultural drift, spatial memetic diffusion across H3 hexagonal neighbors,
 * and restoration forcing toward biophysical geocultural tensors (Isogloss, Kinship, Rituals, Sovereignty)
 * derived strictly from conserved physical observables ({@code AGENTS.md} §10.1, §10.2).
 * </p>
 * <p>
 * Mathematically synchronized with {@code native/ether-core-native/src/culture.rs}.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class CultureKernel {

    private float diffusionRate = 0.08f;
    private float mutationRate = 0.015f;
    private float forcingRate = 0.0f; // Ether v2: zero static terrain-anchor glue; cultural boundaries emerge along G_ij barriers!
    private long baseSeed = 42L;

    private float[][] cachedHexCultureSum;
    private int[] cachedHexAgentCount;
    private float[][] cachedHexCultureMean;
    private float[][] cachedSpatialAnchors;
    private boolean[] cachedAnchorPopulated;
    private int[] cachedValidNbCount;
    private float[][] cachedNbMeanSum;
    private int[] activeHexes;
    private int activeHexCount = 0;

    /** Resets default kernel rates and seed. */
    public void resetState() {
        this.diffusionRate = 0.08f;
        this.mutationRate = 0.015f;
        this.forcingRate = 0.0f;
        this.baseSeed = 42L;
    }

    /** @param seed deterministic scenario seed */
    public void setBaseSeed(long seed) { this.baseSeed = seed; }
    /** @return deterministic scenario seed */
    public long getBaseSeed() { return baseSeed; }

    /** @return memetic spatial diffusion rate */
    public float getDiffusionRate() { return diffusionRate; }
    /** @param rate memetic spatial diffusion rate */
    public void setDiffusionRate(float rate) { this.diffusionRate = Math.max(0.0f, rate); }

    /** @return Langevin stochastic mutation rate */
    public float getMutationRate() { return mutationRate; }
    /** @param rate Langevin stochastic mutation rate */
    public void setMutationRate(float rate) { this.mutationRate = Math.max(0.0f, rate); }

    /** @return regional tensor forcing rate */
    public float getForcingRate() { return forcingRate; }
    /** @param rate regional tensor forcing rate */
    public void setForcingRate(float rate) { this.forcingRate = Math.max(0.0f, rate); }

    /**
     * Executes one thermodynamic cultural evolution step (Langevin SDE integration)
     * using the canonical {@link org.ether.society.core.SimulationTimeStep}.
     *
     * @param world    contiguous world state buffer
     * @param agents   contiguous agent/cohort state buffer
     * @param timeStep canonical time step representation
     */
    public void tick(WorldBuffer world, AgentBuffer agents, org.ether.society.core.SimulationTimeStep timeStep) {
        float dtYears = timeStep != null ? timeStep.dtYearsF() : (1.0f / 12.0f);
        tickWithDtYears(world, agents, dtYears);
    }

    /**
     * Executes one thermodynamic cultural evolution step (Langevin SDE integration).
     *
     * @param world  contiguous world state buffer
     * @param agents contiguous agent/cohort state buffer
     * @param dt     time step duration in days or seconds (if &gt; 1000)
     */
    public void tick(WorldBuffer world, AgentBuffer agents, float dt) {
        float dtNormalized = dt > 1000.0f
                ? (float) (dt / PhysicalConstants.SECONDS_PER_JULIAN_YEAR)
                : (float) (dt > 20.0f ? dt / PhysicalConstants.DAYS_PER_JULIAN_YEAR : dt);
        tickWithDtYears(world, agents, dtNormalized);
    }

    private void tickWithDtYears(WorldBuffer world, AgentBuffer agents, float dtYears) {
        float dtNormalized = Math.max(0.0001f, dtYears);
        long tickIndex = world != null ? world.getSimulationTick() : 0L;
        langevinDrift(agents, dtNormalized, tickIndex);
        diffuseAndForce(world, agents, dtNormalized);
    }

    private void langevinDrift(AgentBuffer agents, float dt, long tickIndex) {
        float[][] culture = agents.getCulture();
        int[] hexIds = agents.getHexIds();
        int dims = culture != null ? culture.length : 0;
        if (mutationRate <= 0.0f || dims == 0) return;
        float noiseCoeff = (float) (mutationRate * Math.sqrt(dt));

        int activeLimit = agents.getActiveSlotLimit();
        if (activeLimit >= 512 && dims > 1) {
            java.util.stream.IntStream.range(0, dims).parallel().forEach(d -> {
                float[] cultRow = culture[d];
                for (int i = 0; i < activeLimit; i++) {
                    if (hexIds[i] == -1) continue;
                    double gaussianNoise = Math.clamp(
                            org.ether.society.util.DeterministicPRNG.nextGaussian(baseSeed, tickIndex, ((long) i << 5) | d),
                            -3.0, 3.0);
                    cultRow[i] = Math.clamp(cultRow[i] + (float) (gaussianNoise * noiseCoeff), 0.0f, 1.0f);
                }
            });
        } else {
            for (int d = 0; d < dims; d++) {
                float[] cultRow = culture[d];
                for (int i = 0; i < activeLimit; i++) {
                    if (hexIds[i] == -1) continue;
                    double gaussianNoise = Math.clamp(
                            org.ether.society.util.DeterministicPRNG.nextGaussian(baseSeed, tickIndex, ((long) i << 5) | d),
                            -3.0, 3.0);
                    cultRow[i] = Math.clamp(cultRow[i] + (float) (gaussianNoise * noiseCoeff), 0.0f, 1.0f);
                }
            }
        }
    }

    private void diffuseAndForce(WorldBuffer world, AgentBuffer agents, float dt) {
        float[][] culture = agents.getCulture();
        int[] hexIds = agents.getHexIds();
        int worldCapacity = world != null ? world.getCapacity() : 0;
        if (worldCapacity == 0) return;

        int[] neighbors = world.getNeighborIndexes();
        int dims = culture != null ? culture.length : 0;
        if (dims == 0) return;

        if (cachedHexAgentCount == null || cachedHexAgentCount.length < worldCapacity || cachedHexCultureSum.length < dims) {
            cachedHexCultureSum = new float[dims][worldCapacity];
            cachedHexAgentCount = new int[worldCapacity];
            cachedHexCultureMean = new float[dims][worldCapacity];
            cachedSpatialAnchors = new float[dims][worldCapacity];
            cachedAnchorPopulated = new boolean[worldCapacity];
            cachedValidNbCount = new int[worldCapacity];
            cachedNbMeanSum = new float[dims][worldCapacity];
            activeHexes = new int[worldCapacity];
        }
        activeHexCount = 0;
        java.util.Arrays.fill(cachedAnchorPopulated, 0, worldCapacity, false);

        int agentCapacity = agents.getActiveSlotLimit();
        for (int i = 0; i < agentCapacity; i++) {
            int h = hexIds[i];
            if (h >= 0 && h < worldCapacity) {
                if (cachedHexAgentCount[h] == 0) {
                    activeHexes[activeHexCount++] = h;
                }
                cachedHexAgentCount[h]++;
                for (int d = 0; d < dims; d++) {
                    cachedHexCultureSum[d][h] += culture[d][i];
                }
            }
        }

        // Precompute cell means & spatial tensor anchors once per active cell and its empty neighbors
        for (int k = 0; k < activeHexCount; k++) {
            int h = activeHexes[k];
            int count = cachedHexAgentCount[h];
            if (count > 0) {
                float invCount = 1.0f / count;
                for (int d = 0; d < dims; d++) {
                    cachedHexCultureMean[d][h] = cachedHexCultureSum[d][h] * invCount;
                }
            }
            if (!cachedAnchorPopulated[h]) {
                computeSpatialTensorAnchors(world, h, dims, cachedSpatialAnchors, false);
                cachedAnchorPopulated[h] = true;
            }
            int nbBase = h * 6;
            if (neighbors != null && nbBase + 6 <= neighbors.length) {
                for (int j = 0; j < 6; j++) {
                    int nHex = neighbors[nbBase + j];
                    if (nHex >= 0 && nHex < worldCapacity && cachedHexAgentCount[nHex] == 0 && !cachedAnchorPopulated[nHex]) {
                        computeSpatialTensorAnchors(world, nHex, dims, cachedSpatialAnchors, true);
                        cachedAnchorPopulated[nHex] = true;
                    }
                }
            }
        }

        float diffCoeff = Math.min(0.14f, (diffusionRate / 6.0f) * dt);
        float forceCoeff = Math.min(0.80f, forcingRate * dt);
        float[] edgeCond = world.getEdgeConductance();
        final int[] validNbCount = cachedValidNbCount;
        final float[][] nbMeanSum = cachedNbMeanSum;
        for (int k = 0; k < activeHexCount; k++) {
            int h = activeHexes[k];
            for (int d = 0; d < dims; d++) nbMeanSum[d][h] = 0.0f;
            float wSum = 0.0f;
            int nbBase = h * 6;
            if (neighbors != null && nbBase + 6 <= neighbors.length) {
                for (int j = 0; j < 6; j++) {
                    int nHex = neighbors[nbBase + j];
                    // Strictly diffuse only between populated cells (eliminates hidden terrain-anchor glue from uninhabited neighbors)
                    if (nHex >= 0 && nHex < worldCapacity && cachedHexAgentCount[nHex] > 0) {
                        // Weight cultural diffusion by anisotropic transport conductance G_ij (mountains/deserts/oceans segment cultures!)
                        float g = (edgeCond != null && nbBase + j < edgeCond.length)
                                ? Math.clamp(edgeCond[nbBase + j], 0.0f, 3.0f) : 1.0f;
                        if (g > 0.01f) {
                            wSum += g;
                            for (int d = 0; d < dims; d++) {
                                nbMeanSum[d][h] += cachedHexCultureMean[d][nHex] * g;
                            }
                        }
                    }
                }
            }
            validNbCount[h] = Math.round(wSum * 1000.0f);
        }

        java.util.function.IntConsumer diffuseDim = d -> {
            float[] cultRow = culture[d];
            float[] nbSumRow = nbMeanSum[d];
            float[] anchorRow = cachedSpatialAnchors[d];
            for (int i = 0; i < agentCapacity; i++) {
                int myHex = hexIds[i];
                if (myHex < 0 || myHex >= worldCapacity) continue;
                float myVal = cultRow[i];
                float wTotal = validNbCount[myHex] * 0.001f;
                // CFL stability bound: ensure total neighbor weight * diffCoeff <= 0.85 so diffusion never overshoots
                float effDiff = wTotal > 1e-4f ? Math.min(diffCoeff, 0.85f / wTotal) : 0.0f;
                float delta = (wTotal > 1e-4f ? (nbSumRow[myHex] - wTotal * myVal) * effDiff : 0.0f)
                        + (forceCoeff > 0.0f ? (anchorRow[myHex] - myVal) * forceCoeff : 0.0f);
                cultRow[i] = Math.clamp(myVal + delta, 0.0f, 1.0f);
            }
        };
        if (agentCapacity >= 512 && dims > 1) {
            java.util.stream.IntStream.range(0, dims).parallel().forEach(diffuseDim);
        } else {
            for (int d = 0; d < dims; d++) diffuseDim.accept(d);
        }

        for (int k = 0; k < activeHexCount; k++) {
            int h = activeHexes[k];
            cachedHexAgentCount[h] = 0;
            for (int d = 0; d < dims; d++) {
                cachedHexCultureSum[d][h] = 0.0f;
            }
        }
    }

    /**
     * Computes all smooth ($C^\infty$) geographic spatial tensor anchor dimensions for a cell in one pass,
     * reading each {@link WorldBuffer} observable once instead of 9x per cell.
     */
    private void computeSpatialTensorAnchors(WorldBuffer world, int hexIdx, int dims, float[][] outAnchors, boolean copyToMean) {
        if (world == null || hexIdx < 0 || hexIdx >= world.getCapacity()) {
            return;
        }

        float[] elevArr = world.getElevation();
        float[] instArr = world.getInstitutionalComplexity();
        float[] popArr = world.getHumanPopulation();
        float[] capArr = world.getResourceCapital();
        float[] lifeArr = world.getLifespan();
        float[] bioNatArr = world.getBiomassNatural();
        float[] bioAgrArr = world.getBiomassAgriculture();

        float elevation = elevArr != null && hexIdx < elevArr.length ? elevArr[hexIdx] : 0.0f;
        float instComp = instArr != null && hexIdx < instArr.length ? instArr[hexIdx] : 0.0f;
        float humanPop = popArr != null && hexIdx < popArr.length ? popArr[hexIdx] : 0.0f;
        float capital = capArr != null && hexIdx < capArr.length ? capArr[hexIdx] : 0.0f;
        float capPerCap = humanPop > 0.001f ? (capital / humanPop) : 0.0f;
        float lifespan = lifeArr != null && hexIdx < lifeArr.length ? lifeArr[hexIdx] : 35.0f;
        float natBiomass = (bioNatArr != null && hexIdx < bioNatArr.length ? bioNatArr[hexIdx] : 0.0f)
                + (float) org.ether.society.model.PhysicalUnitsHelper.kgToMetricTonnes(
                        bioAgrArr != null && hexIdx < bioAgrArr.length ? bioAgrArr[hexIdx] : 0.0);
        float areaScale = (float) Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, hexIdx));
        float safeInst = Math.max(0.0f, instComp);

        if (dims > 0) outAnchors[0][hexIdx] = Math.clamp(0.5f + (float) Math.tanh(elevation / 3500.0) * 0.35f, 0.0f, 1.0f);
        if (dims > 1) outAnchors[1][hexIdx] = Math.clamp(0.20f + 0.60f * (1.0f - SmoothMath.sigmoidF(capPerCap, 120.0f, 45.0f)), 0.0f, 1.0f);
        if (dims > 2) outAnchors[2][hexIdx] = Math.clamp(0.50f + 0.30f * SmoothMath.sigmoidF(elevation, 1000.0f, 333.333f), 0.0f, 1.0f);
        if (dims > 3) outAnchors[3][hexIdx] = Math.clamp(0.15f + 0.70f * (instComp / (15.0f + safeInst)), 0.0f, 1.0f);
        if (dims > 4) outAnchors[4][hexIdx] = Math.clamp(0.10f + 0.80f * (float) Math.tanh(capPerCap / 250.0), 0.0f, 1.0f);
        if (dims > 5) {
            float lowlandAccess = 1.0f - SmoothMath.sigmoidF(elevation, 600.0f, 250.0f);
            float popDensityScale = (float) Math.tanh(humanPop / (5000.0f * areaScale));
            outAnchors[5][hexIdx] = Math.clamp(0.25f + 0.40f * lowlandAccess + 0.25f * popDensityScale, 0.0f, 1.0f);
        }
        if (dims > 6) outAnchors[6][hexIdx] = Math.clamp(0.10f + 0.80f * (instComp / (25.0f + safeInst)), 0.0f, 1.0f);
        if (dims > 7) {
            float malthusianLoad = humanPop / (100.0f * areaScale + Math.max(0.0f, natBiomass));
            outAnchors[7][hexIdx] = Math.clamp(0.15f + 0.75f * (malthusianLoad / (0.6f + malthusianLoad)), 0.0f, 1.0f);
        }
        if (dims > 8) outAnchors[8][hexIdx] = Math.clamp(0.20f + 0.65f * SmoothMath.sigmoidF(lifespan, 45.0f, 8.333f), 0.0f, 1.0f);
        for (int d = 9; d < dims; d++) {
            outAnchors[d][hexIdx] = 0.5f;
        }
        if (copyToMean) {
            for (int d = 0; d < dims; d++) {
                cachedHexCultureMean[d][hexIdx] = outAnchors[d][hexIdx];
            }
        }
    }

    /**
     * Computes Euclidean linguistic/cultural intelligibility distance between two cohorts.
     */
    public static float calculateCulturalDistance(float[] c1, float[] c2) {
        if (c1 == null || c2 == null) return 0.0f;
        float sumSq = 0.0f;
        for (int d = 0; d < Math.min(c1.length, c2.length); d++) {
            float diff = c1[d] - c2[d];
            sumSq += diff * diff;
        }
        return (float) Math.sqrt(sumSq);
    }
}
