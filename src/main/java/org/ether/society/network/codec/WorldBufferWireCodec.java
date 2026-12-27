/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.network.codec;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.network.EtherSecurityService;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Base64;

/**
 * High-speed binary wire serializer for Structure-of-Arrays (SoA) {@link WorldBuffer} chunks.
 * <p>
 * Packs conserved biophysical primitive contiguous arrays directly into binary {@link ByteBuffer}s
 * for zero-copy network transmission across distributed cluster nodes with AES-256 GCM encryption.
 * Strictly adheres to {@code AGENTS.md} §10.1 (zero state-level {@code technologyLevel} wire payload).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class WorldBufferWireCodec {

    private static final int MAGIC_HEADER = 0x45544852; // "ETHR"
    private static final byte PROTOCOL_VERSION = 3;
    private static final int V2_FLOAT_ARRAYS = 26;
    private static final int V3_EXTRA_FLOAT_ARRAYS = 13;
    private static final int V3_GLOBAL_DOUBLES = 7;

    /**
     * Decoded wire chunk container with tick and spatial index slice metadata.
     */
    public static class ChunkPayload {
        private final long tickId;
        private final int chunkStart;
        private final int chunkCount;
        private final byte[] binaryData;

        /**
         * Constructs a decoded wire chunk payload.
         *
         * @param tickId     simulation tick identifier
         * @param chunkStart starting cell index in the global buffer
         * @param chunkCount number of contiguous cells encoded
         * @param binaryData raw encoded byte slice
         */
        public ChunkPayload(long tickId, int chunkStart, int chunkCount, byte[] binaryData) {
            this.tickId = tickId;
            this.chunkStart = chunkStart;
            this.chunkCount = chunkCount;
            this.binaryData = binaryData;
        }

        /** @return simulation tick identifier */
        public long getTickId() { return tickId; }
        /** @return starting cell index */
        public int getChunkStart() { return chunkStart; }
        /** @return encoded cell count */
        public int getChunkCount() { return chunkCount; }
        /** @return raw binary payload */
        public byte[] getBinaryData() { return binaryData; }
    }

    /**
     * Serializes a slice of {@link WorldBuffer} {@code [start .. start + count - 1]} into a compact binary byte array.
     *
     * @param buffer source world buffer
     * @param start  starting cell index
     * @param count  number of cells to encode
     * @param tickId current simulation tick identifier
     * @return little-endian binary payload
     */
    public static byte[] encodeChunk(WorldBuffer buffer, int start, int count, long tickId) {
        if (buffer == null || start < 0 || count <= 0 || start >= buffer.getCapacity()) return new byte[0];

        int validCount = Math.min(count, buffer.getCapacity() - start);
        if (validCount <= 0) return new byte[0];

        // Header: Magic(4) + Version(1) + Tick(8) + Start(4) + Count(4) = 21 bytes
        // V3 payload: V2(26 floats + 1 byte + 1 long) + V3_EXTRA(13 floats + 1 int polityId) per cell + 7 global doubles
        int headerSize = 21;
        long bytesPerCell = (long) (V2_FLOAT_ARRAYS + V3_EXTRA_FLOAT_ARRAYS) * Float.BYTES + Byte.BYTES + Long.BYTES + Integer.BYTES;
        long globalTrailer = (long) V3_GLOBAL_DOUBLES * Double.BYTES;
        long totalSize = headerSize + (long) validCount * bytesPerCell + globalTrailer;
        if (totalSize > Integer.MAX_VALUE - 16) {
            throw new IllegalArgumentException("WorldBuffer chunk too large to encode: " + totalSize + " bytes");
        }
        ByteBuffer byteBuffer = ByteBuffer.allocate((int) totalSize).order(ByteOrder.LITTLE_ENDIAN);

        byteBuffer.putInt(MAGIC_HEADER);
        byteBuffer.put(PROTOCOL_VERSION);
        byteBuffer.putLong(tickId);
        byteBuffer.putInt(start);
        byteBuffer.putInt(validCount);

        long[] h3 = buffer.getH3Indexes();
        for (int i = 0; i < validCount; i++) {
            byteBuffer.putLong(h3 != null && (start + i) < h3.length ? h3[start + i] : 0L);
        }

        byte[] biomes = buffer.getBiomes();
        for (int i = 0; i < validCount; i++) {
            byteBuffer.put(biomes != null && (start + i) < biomes.length ? biomes[start + i] : 0);
        }

        serializeFloatSlice(byteBuffer, buffer.getElevation(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getTemperature(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getRainfall(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getFoodResource(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getWaterResource(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getWoodResource(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getMetalResource(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getClayResource(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getHumanPopulation(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getBiomassLivestock(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getBiomassFish(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getBiomassAgriculture(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getBiomassNatural(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getEnergyWind(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getEnergySolar(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getEnergyFire(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getEnergySlaves(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getEnergyFoodConsumed(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getLifespan(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getFertility(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getGiniIndex(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getResourceCapital(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getFluxPressure(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getLocalPrice(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getStorage(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getInstitutionalComplexity(), start, validCount);

        // V3 Law-3 bi-class capital, informationLog, soils, fossils, area & polityId
        serializeFloatSlice(byteBuffer, buffer.getCapitalStructural(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getCapitalConverter(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getInformationBitsLog(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getPollutionLevel(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getResourceCoal(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getResourceOil(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getResourceGas(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getResourceUranium(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getFreshwaterAquifer(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getSoilDepth(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getSoilOrganicCarbon(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getSoilFertility(), start, validCount);
        serializeFloatSlice(byteBuffer, buffer.getCellAreaKm2Array(), start, validCount);

        int[] polityIds = buffer.getPolityId();
        for (int i = 0; i < validCount; i++) {
            byteBuffer.putInt(polityIds != null && (start + i) < polityIds.length ? polityIds[start + i] : -1);
        }

        // V3 global planetary scalars
        byteBuffer.putDouble(buffer.getGlobalCo2Ppm());
        byteBuffer.putDouble(buffer.getDynamicSeaLevelM());
        byteBuffer.putDouble(buffer.getPlanetRadiusKm());
        byteBuffer.putDouble(buffer.getCurrentYear());
        byteBuffer.putDouble(buffer.getLastTickDtYears());
        byteBuffer.putDouble(buffer.getStratosphericSootOpticalDepth());
        byteBuffer.putDouble(buffer.getStratosphericAerosolLoadingTg());

        return byteBuffer.array();
    }

    /**
     * Decodes a binary payload and writes values directly into the target {@link WorldBuffer},
     * including global planetary scalars.
     *
     * @param data         raw binary wire payload
     * @param targetBuffer destination world buffer
     * @return decoded chunk metadata
     */
    public static ChunkPayload decodeChunkInto(byte[] data, WorldBuffer targetBuffer) {
        return decodeChunkInto(data, targetBuffer, true);
    }

    /**
     * Decodes a binary payload and writes cell slices directly into the target {@link WorldBuffer}.
     *
     * @param data                 raw binary wire payload
     * @param targetBuffer         destination world buffer
     * @param restoreGlobalScalars {@code true} to overwrite global planetary scalars from the payload,
     *                             {@code false} when merging a worker cell slice into a master buffer
     * @return decoded chunk metadata
     */
    public static ChunkPayload decodeChunkInto(byte[] data, WorldBuffer targetBuffer, boolean restoreGlobalScalars) {
        if (data == null || data.length < 21) {
            throw new IllegalArgumentException("Corrupted wire data payload");
        }

        ByteBuffer byteBuffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int magic = byteBuffer.getInt();
        if (magic != MAGIC_HEADER) {
            throw new IllegalArgumentException("Invalid magic header: " + Integer.toHexString(magic));
        }

        byte version = byteBuffer.get();
        if (version != PROTOCOL_VERSION) {
            throw new IllegalArgumentException("Unsupported WorldBufferWireCodec protocol version: " + version);
        }
        long tickId = byteBuffer.getLong();
        int start = byteBuffer.getInt();
        int count = byteBuffer.getInt();
        if (start < 0 || count < 0 || (long) start + (long) count > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid chunk bounds: start=" + start + ", count=" + count);
        }
        long expectedCellBytes = (long) (V2_FLOAT_ARRAYS + V3_EXTRA_FLOAT_ARRAYS) * Float.BYTES
                + Byte.BYTES + Long.BYTES + Integer.BYTES;
        long expectedTotal = 21L + (long) count * expectedCellBytes
                + (long) V3_GLOBAL_DOUBLES * Double.BYTES;
        if (data.length < expectedTotal) {
            throw new IllegalArgumentException("Truncated WorldBufferWireCodec v" + version
                    + " payload: got " + data.length + " bytes, expected >= " + expectedTotal);
        }

        if (targetBuffer != null && targetBuffer.getCapacity() > 0) {
            int maxCap = targetBuffer.getCapacity();

            long[] h3 = targetBuffer.getH3Indexes();
            for (int i = 0; i < count; i++) {
                long val = byteBuffer.getLong();
                if (h3 != null && start + i < maxCap && start + i < h3.length) h3[start + i] = val;
            }

            byte[] biomes = targetBuffer.getBiomes();
            for (int i = 0; i < count; i++) {
                byte val = byteBuffer.get();
                if (biomes != null && start + i < maxCap && start + i < biomes.length) biomes[start + i] = val;
            }

            deserializeFloatSlice(byteBuffer, targetBuffer.getElevation(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getTemperature(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getRainfall(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getFoodResource(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getWaterResource(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getWoodResource(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getMetalResource(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getClayResource(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getHumanPopulation(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getBiomassLivestock(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getBiomassFish(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getBiomassAgriculture(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getBiomassNatural(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getEnergyWind(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getEnergySolar(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getEnergyFire(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getEnergySlaves(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getEnergyFoodConsumed(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getLifespan(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getFertility(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getGiniIndex(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getResourceCapital(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getFluxPressure(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getLocalPrice(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getStorage(), start, count);
            deserializeFloatSlice(byteBuffer, targetBuffer.getInstitutionalComplexity(), start, count);

            if (version == PROTOCOL_VERSION) {
                deserializeFloatSlice(byteBuffer, targetBuffer.getCapitalStructural(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getCapitalConverter(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getInformationBitsLog(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getPollutionLevel(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getResourceCoal(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getResourceOil(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getResourceGas(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getResourceUranium(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getFreshwaterAquifer(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getSoilDepth(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getSoilOrganicCarbon(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getSoilFertility(), start, count);
                deserializeFloatSlice(byteBuffer, targetBuffer.getCellAreaKm2Array(), start, count);

                int[] polityIds = targetBuffer.getPolityId();
                for (int i = 0; i < count; i++) {
                    int val = byteBuffer.getInt();
                    if (polityIds != null && start + i < maxCap && start + i < polityIds.length) polityIds[start + i] = val;
                }

                double gCo2 = byteBuffer.getDouble();
                double gSea = byteBuffer.getDouble();
                double gRad = byteBuffer.getDouble();
                double gYear = byteBuffer.getDouble();
                double gDt = byteBuffer.getDouble();
                double gSoot = byteBuffer.getDouble();
                double gAero = byteBuffer.getDouble();
                if (restoreGlobalScalars) {
                    targetBuffer.setGlobalCo2Ppm(gCo2);
                    targetBuffer.setDynamicSeaLevelM(gSea);
                    targetBuffer.setPlanetRadiusKm(gRad);
                    targetBuffer.setCurrentYear(gYear);
                    targetBuffer.setLastTickDtYears(gDt);
                    targetBuffer.setStratosphericSootOpticalDepth(gSoot);
                    targetBuffer.setStratosphericAerosolLoadingTg(gAero);
                }

                int limit = Math.min(maxCap, start + count);
                for (int i = start; i < limit; i++) {
                    targetBuffer.syncTotalCapitalSlot(i);
                }
            }
        }

        return new ChunkPayload(tickId, start, count, data);
    }

    /**
     * Checks whether raw uncompressed wire bytes start with the canonical {@code ETHR} magic header.
     *
     * @param data raw uncompressed bytes
     * @return {@code true} if the payload carries the {@link #MAGIC_HEADER} signature
     */
    public static boolean hasMagicHeader(byte[] data) {
        if (data == null || data.length < 21) {
            return false;
        }
        return ByteBuffer.wrap(data, 0, 4).order(ByteOrder.LITTLE_ENDIAN).getInt() == MAGIC_HEADER;
    }

    /**
     * Allocates a new {@link WorldBuffer} sized to fit the encoded chunk and decodes the payload into it.
     *
     * @param data raw uncompressed {@code ETHR} wire payload
     * @return newly allocated and populated {@link WorldBuffer}
     */
    public static WorldBuffer decodeNewBuffer(byte[] data) {
        if (!hasMagicHeader(data)) {
            throw new IllegalArgumentException("Payload does not carry valid ETHR WorldBufferWireCodec header");
        }
        ByteBuffer hdr = ByteBuffer.wrap(data, 0, 21).order(ByteOrder.LITTLE_ENDIAN);
        hdr.getInt(); // magic
        hdr.get();    // version
        hdr.getLong(); // tickId
        int start = hdr.getInt();
        int count = hdr.getInt();
        if (start < 0 || count <= 0 || (long) start + (long) count > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid WorldBuffer chunk bounds: start=" + start + ", count=" + count);
        }
        WorldBuffer wb = new WorldBuffer(start + count);
        decodeChunkInto(data, wb, true);
        return wb;
    }

    /**
     * Encodes and encrypts a chunk into a Base64 string.
     */
    public static String encodeAndEncryptChunk(WorldBuffer buffer, int start, int count, long tickId, EtherSecurityService security) throws Exception {
        byte[] raw = encodeChunk(buffer, start, count, tickId);
        String rawBase64 = Base64.getEncoder().encodeToString(raw);
        return security != null ? security.encrypt(rawBase64) : rawBase64;
    }

    /**
     * Decrypts and decodes a Base64 chunk string into the target buffer.
     */
    public static ChunkPayload decryptAndDecodeChunk(String payload, WorldBuffer targetBuffer, EtherSecurityService security) throws Exception {
        String decrypted = (security != null) ? security.decrypt(payload) : payload;
        byte[] rawBytes = Base64.getDecoder().decode(decrypted);
        return decodeChunkInto(rawBytes, targetBuffer);
    }

    private static void serializeFloatSlice(ByteBuffer buf, float[] arr, int start, int count) {
        for (int i = 0; i < count; i++) {
            buf.putFloat(arr != null && (start + i) < arr.length ? arr[start + i] : 0.0f);
        }
    }

    private static void deserializeFloatSlice(ByteBuffer buf, float[] arr, int start, int count) {
        for (int i = 0; i < count; i++) {
            float val = buf.getFloat();
            if (arr != null && (start + i) < arr.length) arr[start + i] = val;
        }
    }
}
