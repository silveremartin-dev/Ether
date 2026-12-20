/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.network.codec;

import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * High-performance binary serializer and deserializer for cellular world snapshots.
 * Encodes spatial topology alongside conserved dynamic biophysical observables
 * (human population/biomass, built capital, climate, food/water/biomass reserves,
 * energy fluxes, demographic indicators, and fossil/soil reserves) in a compact
 * GZIP binary stream ({@code PROTOCOL_VERSION = 1}).
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class CellTopologyWireCodec {
    private static final Logger logger = LoggerFactory.getLogger(CellTopologyWireCodec.class);

    private static final int MAGIC_HEADER = 0x45544854; // "ETHT" (Ether Topology)
    private static final byte PROTOCOL_VERSION = 1;

    private static final byte[] PROTO_HUMAN_BYTES = "Proto-Human".getBytes(StandardCharsets.UTF_8);

    /**
     * Serializes cell topology and dynamic cellular state into a compact binary byte array.
     */
    public static byte[] encodeTopology(List<H3Cell> cells) {
        if (cells == null || cells.isEmpty()) {
            return new byte[0];
        }

        List<H3Cell> validCells = collectValidCells(cells);
        ByteArrayOutputStream baos = new ByteArrayOutputStream(validCells.size() * 200 + 64);
        DataOutputStream dos = new DataOutputStream(baos);

        try {
            writeTopologyTo(dos, validCells);
            dos.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            logger.error("Failed to encode cell topology binary", e);
            throw new RuntimeException("Topology serialization failed", e);
        }
    }

    private static List<H3Cell> collectValidCells(List<H3Cell> cells) {
        List<H3Cell> validCells = new ArrayList<>(cells.size());
        for (int i = 0, n = cells.size(); i < n; i++) {
            H3Cell c = cells.get(i);
            if (c != null) validCells.add(c);
        }
        return validCells;
    }

    private static void writeTopologyTo(DataOutputStream dos, List<H3Cell> validCells) throws IOException {
        dos.writeInt(MAGIC_HEADER);
        dos.writeByte(PROTOCOL_VERSION);
        dos.writeInt(validCells.size());

        for (int i = 0, n = validCells.size(); i < n; i++) {
            H3Cell cell = validCells.get(i);
            Long h3 = cell.getH3Index();
            dos.writeLong(h3 != null ? h3 : 0L);
            dos.writeDouble(cell.getLatitudeOr(0.0));
            dos.writeDouble(cell.getLongitudeOr(0.0));
            dos.writeFloat((float) cell.getElevationOr(0.0));

            Biome b = cell.getBiome();
            dos.writeByte((byte) (b != null ? b.ordinal() : Biome.PLAINS.ordinal()));

            dos.writeBoolean(Boolean.TRUE.equals(cell.getIsCoastal()));
            dos.writeBoolean(Boolean.TRUE.equals(cell.getIsPolder()));
            dos.writeBoolean(Boolean.TRUE.equals(cell.getHasFloatingInfrastructure()));

            dos.writeFloat((float) cell.getMovementFrictionOr(1.0));
            dos.writeFloat((float) cell.getDynamicAlbedoOr(0.30));
            dos.writeFloat((float) cell.getMantleHeatFlowOr(87.0));
            dos.writeFloat((float) cell.getSoilOrganicCarbonOr(0.0));
            dos.writeFloat((float) cell.getFreshwaterAquiferOr(0.0));
            dos.writeFloat((float) cell.getAccessibleAquiferOr(0.0));
            dos.writeFloat((float) cell.getResourceMetalOr(0.0));
            dos.writeFloat((float) cell.getResourcePreciousMetalOr(0.0));
            dos.writeFloat((float) cell.getResourceClayOr(0.0));
            dos.writeFloat((float) cell.getResourceWorkOr(0.0));
            dos.writeFloat((float) cell.getCoastalMarineResourceOr(0.0));

            String lang = cell.getLanguageGroup();
            byte[] langBytes = (lang == null || "Proto-Human".equals(lang))
                    ? PROTO_HUMAN_BYTES
                    : lang.getBytes(StandardCharsets.UTF_8);
            if (langBytes.length > 65535) {
                throw new IOException("Language group UTF-8 length exceeds 65535 bytes: " + langBytes.length);
            }
            dos.writeShort(langBytes.length);
            dos.write(langBytes);

            // Full dynamic biophysical observables for post-hoc telemetry extraction
            dos.writeInt(cell.getPopulationOr(0));
            dos.writeDouble(cell.getHumanPopulationOr(0.0));
            dos.writeFloat((float) cell.getBiomassAgricultureOr(0.0));
            dos.writeFloat((float) cell.getBiomassNaturalOr(0.0));
            dos.writeFloat((float) cell.getBiomassLivestockOr(0.0));
            dos.writeFloat((float) cell.getBiomassFishOr(0.0));
            dos.writeFloat((float) cell.getTemperatureOr(14.5));
            dos.writeFloat((float) cell.getRainfallOr(500.0));
            dos.writeFloat((float) cell.getFoodResourceOr(0.0));
            dos.writeFloat((float) cell.getWaterResourceOr(0.0));
            dos.writeFloat((float) cell.getWoodResourceOr(0.0));
            dos.writeFloat((float) cell.getResourceCapitalOr(0.0));
            dos.writeFloat((float) cell.getEnergyWindOr(0.0));
            dos.writeFloat((float) cell.getEnergySolarOr(0.0));
            dos.writeFloat((float) cell.getEnergyFireOr(0.0));
            dos.writeFloat((float) cell.getEnergySlavesOr(0.0));
            dos.writeFloat((float) cell.getEnergyFoodConsumedOr(0.0));
            dos.writeFloat((float) cell.getLifespanOr(35.0));
            dos.writeFloat((float) cell.getFertilityOr(4.5));
            dos.writeFloat((float) cell.getGiniIndexOr(0.20));
            dos.writeFloat((float) cell.getResourceCoalOr(0.0));
            dos.writeFloat((float) cell.getResourceOilOr(0.0));
            dos.writeFloat((float) cell.getResourceGasOr(0.0));
            dos.writeFloat((float) cell.getResourceUraniumOr(0.0));
            dos.writeFloat((float) cell.getSoilDepthOr(1.0));
            dos.writeFloat((float) cell.getTradeNetworkOr(0.0));
        }
    }

    /**
     * Saves compressed cell topology and dynamic snapshot state to a .bin.gz file via direct 64 KB streaming.
     */
    public static void saveToFile(Path targetFile, List<H3Cell> cells) throws IOException {
        if (targetFile.getParent() != null) {
            Files.createDirectories(targetFile.getParent());
        }
        List<H3Cell> validCells = (cells == null || cells.isEmpty()) ? List.of() : collectValidCells(cells);
        try (OutputStream fos = new BufferedOutputStream(Files.newOutputStream(targetFile), 65536);
             GZIPOutputStream gzos = new GZIPOutputStream(fos, 65536);
             DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(gzos, 65536))) {
            writeTopologyTo(dos, validCells);
            dos.flush();
            gzos.finish();
        }
        logger.info("Saved compressed world snapshot ({} cells) -> {}",
                validCells.size(), targetFile.getFileName());
    }

    /**
     * Decodes binary snapshot payload into an instantiated list of H3Cells.
     */
    public static List<H3Cell> decodeTopology(byte[] data) {
        if (data == null || data.length < 9) {
            throw new IllegalArgumentException("Corrupted topology data payload (too short)");
        }

        ByteArrayInputStream bais = new ByteArrayInputStream(data);
        DataInputStream dis = new DataInputStream(bais);

        try {
            int magic = dis.readInt();
            if (magic != MAGIC_HEADER) {
                throw new IllegalArgumentException("Invalid topology magic header: 0x" + Integer.toHexString(magic));
            }

            byte version = dis.readByte();
            if (version != PROTOCOL_VERSION) {
                throw new IllegalArgumentException("Unsupported topology protocol version: " + version + " (expected " + PROTOCOL_VERSION + ")");
            }
            int cellCount = dis.readInt();
            // Minimum fixed record size per cell is ~182 bytes (including 2-byte lang length)
            int maxPossibleCells = (data.length - 9) / 160;
            if (cellCount < 0 || cellCount > 10_000_000 || cellCount > maxPossibleCells) {
                throw new IllegalArgumentException("Invalid topology cellCount: " + cellCount
                        + " for payload of " + data.length + " bytes");
            }

            Biome[] biomeValues = Biome.values();
            List<H3Cell> cells = new ArrayList<>(cellCount);

            for (int i = 0; i < cellCount; i++) {
                long h3Index = dis.readLong();
                double lat = dis.readDouble();
                double lon = dis.readDouble();
                float elevation = dis.readFloat();

                byte biomeOrdinal = dis.readByte();
                Biome biome = (biomeOrdinal >= 0 && biomeOrdinal < biomeValues.length)
                        ? biomeValues[biomeOrdinal]
                        : Biome.PLAINS;

                boolean isCoastal = dis.readBoolean();
                boolean isPolder = dis.readBoolean();
                boolean hasFloatingInfra = dis.readBoolean();

                float friction = dis.readFloat();
                float albedo = dis.readFloat();
                float mantleHeat = dis.readFloat();
                float soc = dis.readFloat();
                float freshwater = dis.readFloat();
                float accessible = dis.readFloat();
                float metal = dis.readFloat();
                float preciousMetal = dis.readFloat();
                float clay = dis.readFloat();
                float work = dis.readFloat();
                float coastalMarine = dis.readFloat();

                int langLen = dis.readUnsignedShort();
                if (langLen > 4096) {
                    throw new IOException("Invalid language group length: " + langLen);
                }
                byte[] langBytes = new byte[langLen];
                dis.readFully(langBytes);
                String lang = new String(langBytes, StandardCharsets.UTF_8);

                H3Cell cell = new H3Cell(h3Index, lat, lon);
                cell.setElevation((double) elevation);
                cell.setBiome(biome);
                cell.setIsCoastal(isCoastal);
                cell.setIsPolder(isPolder);
                cell.setHasFloatingInfrastructure(hasFloatingInfra);
                cell.setMovementFriction((double) friction);
                cell.setDynamicAlbedo((double) albedo);
                cell.setMantleHeatFlow((double) mantleHeat);
                cell.setSoilOrganicCarbon((double) soc);
                cell.setFreshwaterAquifer((double) freshwater);
                cell.setAccessibleAquifer((double) accessible);
                cell.setResourceMetal((double) metal);
                cell.setResourcePreciousMetal((double) preciousMetal);
                cell.setResourceClay((double) clay);
                cell.setResourceWork((double) work);
                cell.setCoastalMarineResource((double) coastalMarine);
                cell.setLanguageGroup(lang);

                // Direct reading of dynamic biophysical observables
                cell.setPopulation(dis.readInt());
                cell.setHumanPopulation(dis.readDouble());
                cell.setBiomassAgriculture((double) dis.readFloat());
                cell.setBiomassNatural((double) dis.readFloat());
                cell.setBiomassLivestock((double) dis.readFloat());
                cell.setBiomassFish((double) dis.readFloat());
                cell.setTemperature((double) dis.readFloat());
                cell.setRainfall((double) dis.readFloat());
                cell.setFoodResource((double) dis.readFloat());
                cell.setWaterResource((double) dis.readFloat());
                cell.setWoodResource((double) dis.readFloat());
                cell.setResourceCapital((double) dis.readFloat());
                cell.setEnergyWind((double) dis.readFloat());
                cell.setEnergySolar((double) dis.readFloat());
                cell.setEnergyFire((double) dis.readFloat());
                cell.setEnergySlaves((double) dis.readFloat());
                cell.setEnergyFoodConsumed((double) dis.readFloat());
                cell.setLifespan((double) dis.readFloat());
                cell.setFertility((double) dis.readFloat());
                cell.setGiniIndex((double) dis.readFloat());
                cell.setResourceCoal((double) dis.readFloat());
                cell.setResourceOil((double) dis.readFloat());
                cell.setResourceGas((double) dis.readFloat());
                cell.setResourceUranium((double) dis.readFloat());
                cell.setSoilDepth((double) dis.readFloat());
                cell.setTradeNetwork((double) dis.readFloat());

                cells.add(cell);
            }

            return cells;
        } catch (IOException e) {
            logger.error("Failed to decode cell topology binary", e);
            throw new RuntimeException("Topology deserialization failed", e);
        }
    }

    /**
     * Loads compressed cell snapshot from a .bin.gz file.
     */
    public static List<H3Cell> loadFromFile(Path targetFile) throws IOException {
        if (!Files.exists(targetFile)) {
            throw new FileNotFoundException("Topology file not found: " + targetFile);
        }

        try (InputStream fis = Files.newInputStream(targetFile);
             GZIPInputStream gzis = new GZIPInputStream(fis);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            byte[] buffer = new byte[8192];
            int read;
            long totalRead = 0L;
            final long maxDecompressedBytes = 512L * 1024L * 1024L; // 512 MB cap against GZIP bombs
            while ((read = gzis.read(buffer)) != -1) {
                totalRead += read;
                if (totalRead > maxDecompressedBytes) {
                    throw new IOException("Topology snapshot exceeds maximum safe decompressed size (512 MB)");
                }
                baos.write(buffer, 0, read);
            }

            byte[] rawBytes = baos.toByteArray();
            List<H3Cell> cells = decodeTopology(rawBytes);
            logger.info("Loaded {} cells from world snapshot: {}", cells.size(), targetFile.getFileName());
            return cells;
        }
    }
}
