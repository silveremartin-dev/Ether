/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.database;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import javafx.scene.paint.Color;

import java.util.*;

/**
 * <p>
 * Represents an autonomous sovereign political entity (Tribe, Chiefdom, City-State, Empire)
 * that administers hexagonal territorial cells.
 * Tracks cliodynamic institutional indicators based on Peter Turchin's Secular Cycles (SDT)
 * and Fisher Monetary Exchange balances.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
@JsonIgnoreProperties(ignoreUnknown = true)
/**
 * Polity.
 * <p>
 * Component for the Ether planetary simulation platform.
 * Adheres to the zero-defect code excellence standards and 500-line limit.
 * </p>
 *
 * @author Ether Architectural Working Group
 * @see org.ether.society.core.engine.SimulationEngineModule
 */
public class Polity {
    /** Unique identifier for the polity entity. */
    private final String id;
    /** Name of the sovereign polity. */
    private String name;
    private int argbColor = 0xFF4488EE;
    @JsonIgnore
    private Color color;
    @JsonIgnore
    private H3Cell capital;
    @JsonIgnore
    private final Set<H3Cell> territory = new java.util.LinkedHashSet<>();
    /** Contiguous {@link org.ether.society.core.dod.WorldBuffer} slot indices for Data-Oriented polity kernels. */
    @JsonIgnore
    private int[] territoryBufferIndices = new int[0];
    /** {@link org.ether.society.core.dod.WorldBuffer} slot index of the polity capital (-1 if unset). */
    @JsonIgnore
    private int capitalBufferIndex = -1;

    // Cliodynamics & Institutional Indicators (Turchin Secular Cycles)
    private double asabiyyah = 0.8;             // Social cohesion & solidarity (0.0 to 1.0)
    private double eliteOverproduction = 1.0;   // Intra-elite competition & inequality pressure (Turchin EOI: 1.0 = equilibrium, [0.2, 4.5])
    private double stateCapacity = 0.50;        // Institutional extraction & governance efficiency (0.0 to 1.0)
    private double politicalInstability = 0.10; // Instability & civil rebellion risk index (0.0 to 1.0)
    private double treasuryBullion = 0.0;       // Sovereign precious metal bullion treasury (kg of Au/Ag specie)
    private double monetaryInflation = 0.0;     // Bullion-driven inflation / Dutch Disease index (0.0 to 1.0)

    // Ether v2 Orthogonal Institutional & Fiscal-Military State Variables
    private double fiscalCapacity = 0.15;             // Tilly / Besley-Persson administrative-tax capacity [0.0, 1.0]
    private double institutionalInclusiveness = 0.10; // North-Wallis-Weingast / Acemoglu open-access index [0.0, 1.0]
    private double sovereignDebtGJ = 0.0;             // Real accumulated sovereign debt in GJ useful-work equivalent
    private double militaryTechDensity = 2.0;         // Mean converter power-to-mass density [W/kg] of military logistics
    private double projectionLengthKm = 150.0;        // Effective coercive/fiscal projection length L_proj [km]
    private float[] polityCultureVector = new float[9]; // Emergent mean cultural/linguistic signature of this polity

    /**
     * Constructs a new sovereign Polity with initial capital.
     *
     * @param name Name of the polity
     * @param color Map visualization color
     * @param capital Capital hexagonal cell
     */
    public Polity(String name, Color color, H3Cell capital) {
        long capIdx = (capital != null && capital.getH3Index() != null) ? capital.getH3Index() : 0L;
        this.id = UUID.nameUUIDFromBytes(((name != null ? name : "Polity") + "|" + capIdx)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        this.name = name;
        this.color = color;
        if (color != null) {
            int a = (int) Math.round(color.getOpacity() * 255.0);
            int r = (int) Math.round(color.getRed() * 255.0);
            int g = (int) Math.round(color.getGreen() * 255.0);
            int b = (int) Math.round(color.getBlue() * 255.0);
            this.argbColor = (a << 24) | (r << 16) | (g << 8) | b;
        }
        this.capital = capital;
        if (capital != null) {
            addCell(capital);
        }
    }

    /**
     * Constructs a new sovereign Polity with initial capital using 32-bit ARGB integer.
     * Suitable for pure headless execution without JavaFX.
     *
     * @param name Name of the polity
     * @param argbColor 32-bit ARGB color
     * @param capital Capital hexagonal cell
     */
    public Polity(String name, int argbColor, H3Cell capital) {
        long capIdx = (capital != null && capital.getH3Index() != null) ? capital.getH3Index() : 0L;
        this.id = UUID.nameUUIDFromBytes(((name != null ? name : "Polity") + "|" + capIdx)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        this.name = name;
        this.argbColor = argbColor;
        this.capital = capital;
        if (capital != null) {
            addCell(capital);
        }
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    @JsonIgnore
    public Color getColor() {
        if (color == null) {
            int a = (argbColor >>> 24);
            int r = (argbColor >> 16) & 0xFF;
            int g = (argbColor >> 8) & 0xFF;
            int b = argbColor & 0xFF;
            color = Color.rgb(r, g, b, a / 255.0);
        }
        return color;
    }

    @JsonIgnore
    public void setColor(Color color) {
        this.color = color;
        if (color != null) {
            int a = (int) Math.round(color.getOpacity() * 255.0);
            int r = (int) Math.round(color.getRed() * 255.0);
            int g = (int) Math.round(color.getGreen() * 255.0);
            int b = (int) Math.round(color.getBlue() * 255.0);
            this.argbColor = (a << 24) | (r << 16) | (g << 8) | b;
        }
    }

    public int getArgbColor() {
        return argbColor;
    }

    public void setArgbColor(int argbColor) {
        this.argbColor = argbColor;
        this.color = null;
    }

    public String getHexColor() {
        return String.format("#%06X", (0xFFFFFF & argbColor));
    }

    public void setHexColor(String hex) {
        if (hex != null && !hex.isBlank()) {
            try {
                String clean = hex.startsWith("#") ? hex.substring(1) : hex;
                int rgb = Integer.parseInt(clean, 16);
                setArgbColor(0xFF000000 | rgb);
            } catch (Exception ignored) { org.slf4j.LoggerFactory.getLogger(Polity.class).debug("Non-fatal condition in Polity: {}", ignored.getMessage()); }
        }
    }

    @JsonIgnore
    public H3Cell getCapital() {
        return capital;
    }

    @JsonIgnore
    public void setCapital(H3Cell capital) {
        this.capital = capital;
        this.bufferIndicesDirty = true;
        if (capital != null) {
            addCell(capital);
        }
    }

    public void addCell(H3Cell cell) {
        if (cell != null && territory.add(cell)) {
            cell.setOwner(this);
            this.bufferIndicesDirty = true;
        }
    }

    public void removeCell(H3Cell cell) {
        if (territory.remove(cell)) {
            if (cell.getOwner() == this) {
                cell.setOwner(null);
            }
            this.bufferIndicesDirty = true;
        }
    }

    @JsonIgnore
    public Set<H3Cell> getTerritory() {
        return Collections.unmodifiableSet(territory);
    }

    @JsonIgnore
    public long getTotalPopulation() {
        return territory.stream().mapToLong(c -> c.getPopulation() != null ? c.getPopulation() : 0).sum();
    }

    /**
     * Returns total population read directly from the live {@link org.ether.society.core.dod.WorldBuffer}
     * via synchronized {@code territoryBufferIndices}, falling back to {@link #getTotalPopulation()}
     * when buffer indices are unavailable.
     *
     * @param buffer live world buffer (nullable)
     * @return total polity population [persons]
     */
    @JsonIgnore
    public long getTotalPopulation(org.ether.society.core.dod.WorldBuffer buffer) {
        if (buffer != null && territoryBufferIndices.length > 0) {
            float[] popArr = buffer.getHumanPopulation();
            if (popArr != null) {
                int cap = buffer.getCapacity();
                double sum = 0.0;
                for (int slot : territoryBufferIndices) {
                    if (slot >= 0 && slot < cap) {
                        float p = popArr[slot];
                        if (p > 0.0f) sum += p;
                    }
                }
                return Math.round(sum);
            }
        }
        return getTotalPopulation();
    }

    // Cliodynamics Getters & Setters

    public double getAsabiyyah() {
        return asabiyyah;
    }

    public void setAsabiyyah(double asabiyyah) {
        this.asabiyyah = Math.clamp(asabiyyah, 0.0, 1.0);
    }

    public double getEliteOverproduction() {
        return eliteOverproduction;
    }

    public void setEliteOverproduction(double eliteOverproduction) {
        this.eliteOverproduction = Math.clamp(eliteOverproduction, 0.2, 4.5);
    }

    public double getStateCapacity() {
        return stateCapacity;
    }

    public void setStateCapacity(double stateCapacity) {
        this.stateCapacity = Math.clamp(stateCapacity, 0.0, 1.0);
    }

    public double getPoliticalInstability() {
        return politicalInstability;
    }

    public void setPoliticalInstability(double politicalInstability) {
        this.politicalInstability = Math.clamp(politicalInstability, 0.0, 1.0);
    }

    public double getTreasuryBullion() {
        return treasuryBullion;
    }

    public void setTreasuryBullion(double treasuryBullion) {
        this.treasuryBullion = Math.max(0.0, treasuryBullion);
    }

    public double getMonetaryInflation() {
        return monetaryInflation;
    }

    public void setMonetaryInflation(double monetaryInflation) {
        this.monetaryInflation = Math.clamp(monetaryInflation, 0.0, 1.0);
    }

    /**
     * Updates Peter Turchin's Secular Cycle indices (Asabiyyah, Elite Overproduction, Political Instability)
     * and Fisher Monetary Exchange balance (M*V = P*Y) based on territorial size, Gini coefficient,
     * population density, and sovereign bullion reserves.
     */
    public void updateCliodynamicsCycle() {
        updateCliodynamicsCycle(1.0 / 12.0);
    }

    /**
     * Updates Peter Turchin's Secular Cycle differential state transitions over explicit time step {@code dtYears}.
     *
     * @param dtYears simulation time step in years
     */
    public void updateCliodynamicsCycle(double dtYears) {
        if (territory.isEmpty() || dtYears <= 0.0) return;

        double avgGini = territory.stream().mapToDouble(c -> c.getGiniIndex() != null ? c.getGiniIndex() : 0.35).average().orElse(0.35);
        long totalPop = getTotalPopulation();
        double totalRealCapital = territory.stream()
                .mapToDouble(c -> c.getResourceCapital() != null ? c.getResourceCapital() : 0.0)
                .sum();
        double totalFoodOutput = territory.stream()
                .mapToDouble(c -> c.getFoodResource() != null ? c.getFoodResource() : 0.0)
                .sum();

        double totalAreaKm2 = territory.stream()
                .mapToDouble(c -> c != null && c.getCellAreaKm2() > 0.0
                        ? c.getCellAreaKm2()
                        : org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2)
                .sum();
        applyCliodynamicsEquations(avgGini, totalPop, totalRealCapital, totalFoodOutput, totalAreaKm2, dtYears);
    }

    /**
     * Returns the synchronized {@link org.ether.society.core.dod.WorldBuffer} slot indices belonging to this polity.
     *
     * @return array of buffer indices
     */
    @JsonIgnore
    public int[] getTerritoryBufferIndices() {
        return territoryBufferIndices;
    }

    /**
     * Returns the {@link org.ether.society.core.dod.WorldBuffer} slot index of the polity capital.
     *
     * @return capital buffer slot index, or {@code -1} if unresolved
     */
    @JsonIgnore
    public int getCapitalBufferIndex() {
        return capitalBufferIndex;
    }

    @JsonIgnore
    private transient boolean bufferIndicesDirty = true;

    @JsonIgnore
    private transient Map<Long, Integer> cachedH3ToSlotRef;

    /**
     * Synchronizes {@code territoryBufferIndices} and {@code capitalBufferIndex} against a
     * precomputed H3-index-to-slot map for Data-Oriented {@link org.ether.society.core.dod.WorldBuffer} passes.
     *
     * @param h3ToSlot map from 64-bit H3 index to contiguous {@code WorldBuffer} slot
     */
    public void syncBufferIndices(Map<Long, Integer> h3ToSlot) {
        if (!bufferIndicesDirty && h3ToSlot == cachedH3ToSlotRef) {
            return;
        }
        this.cachedH3ToSlotRef = h3ToSlot;
        this.bufferIndicesDirty = false;
        if (h3ToSlot == null || h3ToSlot.isEmpty() || territory.isEmpty()) {
            // Preserve DoD-authoritative territoryBufferIndices / capitalBufferIndex for endogenously nucleated Law 6 polities
            if (territory.isEmpty() && this.territoryBufferIndices != null && this.territoryBufferIndices.length > 0) {
                return;
            }
            this.territoryBufferIndices = new int[0];
            this.capitalBufferIndex = -1;
            return;
        }
        int[] buf = new int[territory.size()];
        int count = 0;
        for (H3Cell c : territory) {
            if (c != null && c.getH3Index() != null) {
                Integer slot = h3ToSlot.get(c.getH3Index());
                if (slot != null) {
                    buf[count++] = slot;
                }
            }
        }
        Arrays.sort(buf, 0, count);
        this.territoryBufferIndices = (count == buf.length) ? buf : Arrays.copyOf(buf, count);
        this.capitalBufferIndex = (capital != null && capital.getH3Index() != null)
                ? h3ToSlot.getOrDefault(capital.getH3Index(), -1)
                : -1;
    }

    /**
     * Authoritatively updates {@code territoryBufferIndices} and {@code capitalBufferIndex}
     * from the contiguous {@link org.ether.society.core.dod.WorldBuffer#getPolityId()} array
     * after Law 6 nucleation, expansion, conquest, or secession.
     *
     * @param slots       sorted contiguous {@code WorldBuffer} slots owned by this polity
     * @param capitalSlot resolved capital slot index (or {@code -1} if stateless)
     */
    public void setTerritoryBufferIndicesFromWorld(int[] slots, int capitalSlot) {
        this.territoryBufferIndices = (slots != null) ? slots : new int[0];
        this.capitalBufferIndex = capitalSlot;
        this.bufferIndicesDirty = false;
    }

    /**
     * Executes one Data-Oriented Turchin-Fisher cliodynamic cycle reading directly from {@link org.ether.society.core.dod.WorldBuffer}.
     *
     * @param buffer  contiguous world state buffer
     * @param dtYears simulation time step in Julian years
     */
    public void updateCliodynamicsCycle(org.ether.society.core.dod.WorldBuffer buffer, double dtYears) {
        if (buffer == null || territoryBufferIndices.length == 0 || dtYears <= 0.0) return;
        float[] popArr = buffer.getHumanPopulation();
        float[] giniArr = buffer.getGiniIndex();
        float[] capArr = buffer.getResourceCapital();
        float[] foodArr = buffer.getFoodResource();
        int cap = buffer.getCapacity();

        double totalPop = 0.0;
        double giniSum = 0.0;
        double totalRealCapital = 0.0;
        double totalFoodOutput = 0.0;
        double totalAreaKm2 = 0.0;
        int valid = 0;
        for (int slot : territoryBufferIndices) {
            if (slot < 0 || slot >= cap) continue;
            valid++;
            totalAreaKm2 += buffer.getCellAreaKm2(slot);
            if (popArr != null) totalPop += Math.max(0.0, popArr[slot]);
            if (giniArr != null) giniSum += giniArr[slot] > 0.0f ? giniArr[slot] : 0.35;
            if (capArr != null) totalRealCapital += Math.max(0.0, capArr[slot]);
            if (foodArr != null) totalFoodOutput += Math.max(0.0, foodArr[slot]);
        }
        if (valid == 0) return;
        double avgGini = giniSum / valid;
        applyCliodynamicsEquations(avgGini, totalPop, totalRealCapital, totalFoodOutput, totalAreaKm2, dtYears);
    }

    /**
     * Applies Fisher bullion inflation, Ibn Khaldun / Turchin Asabiyyah relaxation, elite overproduction,
     * state capacity, and Political Instability Index (PSI) updates over physical territory area [km^2].
     */
    private void applyCliodynamicsEquations(
            double avgGini,
            double totalPop,
            double totalRealCapital,
            double totalFoodOutput,
            double totalAreaKm2,
            double dtYears) {
        double bullionToRealOutputRatio = treasuryBullion / Math.max(10.0, totalRealCapital + totalFoodOutput * 0.5);
        this.monetaryInflation = Math.clamp(Math.max(0.0, bullionToRealOutputRatio - 0.35) * 0.50, 0.0, 1.0);
        double fiscalMonetizationBonus = Math.min(0.15, Math.log1p(treasuryBullion) * 0.02) * (1.0 - monetaryInflation);

        double sizeDrag = 0.09 * Math.log10(1.0 + totalAreaKm2 / 400_000.0);
        double inequalityDrag = 0.65 * org.ether.society.core.math.SmoothMath.softplus(avgGini - 0.30, 10.0);
        double targetAsabiyyah = Math.clamp(0.74 - sizeDrag - inequalityDrag - 0.25 * monetaryInflation, 0.15, 0.85);
        double asabiyyahAlpha = 1.0 - Math.exp(-dtYears / 35.0);
        this.asabiyyah = Math.clamp(this.asabiyyah + (targetAsabiyyah - this.asabiyyah) * asabiyyahAlpha, 0.15, 1.0);

        double scalePressure = 0.45 * Math.tanh(totalPop / 8_000_000.0);
        double targetEliteOverproduction = Math.clamp(
                0.72 + 2.4 * org.ether.society.core.math.SmoothMath.softplus(avgGini - 0.22, 10.0)
                        + scalePressure + monetaryInflation * 0.80,
                0.2, 4.0);
        double eliteAlpha = 1.0 - Math.exp(-0.20 * dtYears);
        this.eliteOverproduction = Math.clamp(this.eliteOverproduction + (targetEliteOverproduction - this.eliteOverproduction) * eliteAlpha, 0.2, 4.0);

        double normalizedElitePressure = Math.clamp((eliteOverproduction - 0.2) / 3.8, 0.0, 1.0);
        this.stateCapacity = Math.clamp((0.45 * asabiyyah) + (0.55 * (1.0 - normalizedElitePressure)) + fiscalMonetizationBonus - (monetaryInflation * 0.20), 0.1, 1.0);

        double excessElite = org.ether.society.core.math.SmoothMath.softplus(eliteOverproduction - 0.40, 8.0);
        this.politicalInstability = Math.clamp((1.0 - asabiyyah) * excessElite * (0.68 + avgGini + monetaryInflation * 0.50), 0.0, 1.0);
    }

    public double getFiscalCapacity() { return fiscalCapacity; }
    public void setFiscalCapacity(double fiscalCapacity) { this.fiscalCapacity = Math.clamp(fiscalCapacity, 0.0, 1.0); }

    public double getInstitutionalInclusiveness() { return institutionalInclusiveness; }
    public void setInstitutionalInclusiveness(double institutionalInclusiveness) {
        this.institutionalInclusiveness = Math.clamp(institutionalInclusiveness, 0.0, 1.0);
    }

    public double getSovereignDebtGJ() { return sovereignDebtGJ; }
    public void setSovereignDebtGJ(double sovereignDebtGJ) { this.sovereignDebtGJ = Math.max(0.0, sovereignDebtGJ); }

    public double getMilitaryTechDensity() { return militaryTechDensity; }
    public void setMilitaryTechDensity(double militaryTechDensity) { this.militaryTechDensity = Math.max(1.0, militaryTechDensity); }

    public double getProjectionLengthKm() { return projectionLengthKm; }
    public void setProjectionLengthKm(double projectionLengthKm) { this.projectionLengthKm = Math.max(25.0, projectionLengthKm); }

    public float[] getPolityCultureVector() { return polityCultureVector; }
    public void setPolityCultureVector(float[] polityCultureVector) {
        if (polityCultureVector != null) this.polityCultureVector = polityCultureVector;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Polity polity = (Polity) o;
        return Objects.equals(id, polity.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Polity{" +
                "name='" + name + '\'' +
                ", cells=" + territory.size() +
                ", pop=" + getTotalPopulation() +
                ", asabiyyah=" + String.format(Locale.US, "%.2f", asabiyyah) +
                ", instability=" + String.format(Locale.US, "%.2f", politicalInstability) +
                '}';
    }
}
