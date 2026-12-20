/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.network;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.network.ClusterCoordinator.ClusterNodeRecord;
import org.ether.society.network.ClusterCoordinator.ClusterRole;
import org.ether.society.network.ClusterCoordinator.NodeStatus;
import org.ether.society.network.cluster.ClusterClockBarrier;
import org.ether.society.network.codec.ClusterWireCodec;
import org.ether.society.network.codec.WorldBufferWireCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Handles encrypted TCP socket handshakes, heartbeat exchanges, and remote {@link WorldBuffer}
 * chunk execution frames for both Master and Worker roles in {@link ClusterCoordinator}.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see ClusterCoordinator
 */
public final class ClusterNodeSessionHandler {

    private static final Logger logger = LoggerFactory.getLogger(ClusterNodeSessionHandler.class);

    private ClusterNodeSessionHandler() {
        // Stateless protocol handler
    }

    /**
     * Handles an incoming worker socket connection on the Master node.
     *
     * @param socket            accepted worker TCP socket
     * @param running           cluster active flag
     * @param securityManager   AES-256 frame cipher manager
     * @param nodeRegistry      concurrent node registry
     * @param workerSocketsOut  active worker output stream map
     * @param clockBarrier      lock-step tick synchronization barrier
     * @param worldBufferGetter supplier of the Master's current {@link WorldBuffer}
     * @param onTopologyChanged callback triggered upon worker registration or disconnection
     */
    public static void handleWorkerHandshake(Socket socket,
                                             AtomicBoolean running,
                                             EtherSecurityService securityManager,
                                             ConcurrentHashMap<String, ClusterNodeRecord> nodeRegistry,
                                             ConcurrentHashMap<String, DataOutputStream> workerSocketsOut,
                                             ClusterClockBarrier clockBarrier,
                                             Supplier<WorldBuffer> worldBufferGetter,
                                             Runnable onTopologyChanged) {
        String clientAddress = socket.getRemoteSocketAddress().toString();
        String registeredWorkerId = null;
        DataOutputStream outRef = null;

        try {
            DataInputStream in = new DataInputStream(socket.getInputStream());
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            outRef = out;

            String decryptedMsg = ClusterWireCodec.readEncryptedFrame(in, securityManager);
            if (!decryptedMsg.startsWith("REGISTER_WORKER:")) {
                ClusterWireCodec.writeEncryptedFrame(out, "REJECT:INVALID_PROTOCOL", securityManager);
                return;
            }

            String[] parts = decryptedMsg.split(":");
            if (parts.length < 2 || parts[1].isBlank() || "master-local".equalsIgnoreCase(parts[1].trim())) {
                ClusterWireCodec.writeEncryptedFrame(out, "REJECT:INVALID_WORKER_ID", securityManager);
                return;
            }
            String candidateId = parts[1].trim();
            if (workerSocketsOut.putIfAbsent(candidateId, out) != null) {
                ClusterWireCodec.writeEncryptedFrame(out, "REJECT:DUPLICATE_WORKER_ID", securityManager);
                return;
            }
            registeredWorkerId = candidateId;
            String capacity = parts.length > 2 ? parts[2] : "Worker Node CPU";

            ClusterNodeRecord record = new ClusterNodeRecord(
                    registeredWorkerId, socket.getInetAddress().getHostAddress(), socket.getPort(),
                    ClusterRole.WORKER, NodeStatus.CONNECTED, capacity);
            nodeRegistry.put(registeredWorkerId, record);
            logger.info("Worker node connected and registered: {}", record);

            onTopologyChanged.run();

            String ackMessage = String.format("ACK_REGISTER:%s:%d:%d",
                    registeredWorkerId, record.getAssignedChunkStart(), record.getAssignedChunkEnd());
            synchronized (out) {
                ClusterWireCodec.writeEncryptedFrame(out, ackMessage, securityManager);
            }

            while (running.get() && !socket.isClosed()) {
                String decrypted = ClusterWireCodec.readEncryptedFrame(in, securityManager);
                if (decrypted.startsWith("HEARTBEAT:")) {
                    record.touchHeartbeat();
                    record.setStatus(NodeStatus.ACTIVE);
                    synchronized (out) {
                        ClusterWireCodec.writeEncryptedFrame(out, "HEARTBEAT_ACK", securityManager);
                    }
                } else if (decrypted.startsWith("CHUNK_RESULT:")) {
                    String[] resParts = decrypted.split(":", 6);
                    if (resParts.length >= 6) {
                        // Bind CHUNK_RESULT strictly to the authenticated session's workerId (prevent spoofing)
                        String wId = registeredWorkerId;
                        long tickId = Long.parseLong(resParts[2]);
                        int resStart = Integer.parseInt(resParts[3]);
                        int resCount = Integer.parseInt(resParts[4]);
                        String base64Payload = resParts[5];
                        int assignedStart = record.getAssignedChunkStart();
                        int assignedEnd = record.getAssignedChunkEnd();
                        WorldBuffer worldBuffer = worldBufferGetter.get();
                        if (worldBuffer != null && resStart >= assignedStart && resCount > 0
                                && (long) resStart + resCount - 1L <= assignedEnd) {
                            byte[] rawPayload = java.util.Base64.getDecoder().decode(base64Payload);
                            if (rawPayload.length >= 21) {
                                java.nio.ByteBuffer hdr = java.nio.ByteBuffer.wrap(rawPayload).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                                int binStart = hdr.getInt(13);
                                int binCount = hdr.getInt(17);
                                if (binStart < assignedStart || binCount <= 0 || (long) binStart + binCount - 1L > assignedEnd) {
                                    logger.warn("Rejected CHUNK_RESULT from worker {}: inner binary bounds [{}..{}] outside assigned [{}..{}]",
                                            wId, binStart, (long) binStart + binCount - 1L, assignedStart, assignedEnd);
                                    clockBarrier.acknowledgeWorkerTick(wId, tickId);
                                    continue;
                                }
                            }
                            synchronized (worldBuffer) {
                                // Preserve master-owned global planetary scalars across worker chunk merge
                                double gCo2 = worldBuffer.getGlobalCo2Ppm();
                                double gSea = worldBuffer.getDynamicSeaLevelM();
                                double gRad = worldBuffer.getPlanetRadiusKm();
                                double gYear = worldBuffer.getCurrentYear();
                                double gDt = worldBuffer.getLastTickDtYears();
                                double gSoot = worldBuffer.getStratosphericSootOpticalDepth();
                                double gAero = worldBuffer.getStratosphericAerosolLoadingTg();
                                try {
                                    WorldBufferWireCodec.decryptAndDecodeChunk(base64Payload, worldBuffer, null);
                                } catch (Exception ex) {
                                    logger.error("Error decoding chunk result from worker {}: {}", wId, ex.getMessage());
                                } finally {
                                    worldBuffer.setGlobalCo2Ppm(gCo2);
                                    worldBuffer.setDynamicSeaLevelM(gSea);
                                    worldBuffer.setPlanetRadiusKm(gRad);
                                    worldBuffer.setCurrentYear(gYear);
                                    worldBuffer.setLastTickDtYears(gDt);
                                    worldBuffer.setStratosphericSootOpticalDepth(gSoot);
                                    worldBuffer.setStratosphericAerosolLoadingTg(gAero);
                                }
                            }
                        }
                        clockBarrier.acknowledgeWorkerTick(wId, tickId);
                    }
                }
            }
        } catch (Exception e) {
            logger.info("Worker node disconnected from {}: {}", clientAddress, e.getMessage());
        } finally {
            if (registeredWorkerId != null) {
                clockBarrier.acknowledgeWorkerTick(registeredWorkerId, clockBarrier.getCurrentTickId());
                if (outRef != null && workerSocketsOut.remove(registeredWorkerId, outRef)) {
                    ClusterNodeRecord rec = nodeRegistry.get(registeredWorkerId);
                    if (rec != null) {
                        rec.setStatus(NodeStatus.DISCONNECTED);
                    }
                }
            }
            onTopologyChanged.run();
            try {
                socket.close();
            } catch (IOException ignored) { org.slf4j.LoggerFactory.getLogger(ClusterNodeSessionHandler.class).debug("Non-fatal condition in ClusterNodeSessionHandler: {}", ignored.getMessage()); }
        }
    }

    /**
     * Runs the Worker-side connection, registration, heartbeat, and chunk execution loop.
     *
     * @param manager owning {@link ClusterCoordinator} instance
     * @param running cluster active flag
     */
    public static void runWorkerConnectionLoop(ClusterCoordinator manager, AtomicBoolean running) {
        int retries = 0;
        while (running.get()) {
            Thread hbThread = null;
            try (Socket socket = new Socket(manager.getMasterHost(), manager.getPort())) {
                manager.setWorkerClientSocket(socket);
                logger.info("Connected to Master Cluster at {}:{}", manager.getMasterHost(), manager.getPort());

                DataOutputStream out = new DataOutputStream(socket.getOutputStream());
                DataInputStream in = new DataInputStream(socket.getInputStream());
                EtherSecurityService sec = manager.getSecurityManager();

                String workerId = (manager.getCustomWorkerId() != null && !manager.getCustomWorkerId().isBlank())
                        ? manager.getCustomWorkerId()
                        : String.format(Locale.ROOT, "worker-%06x",
                                (socket.getLocalAddress().hashCode() ^ socket.getLocalPort()) & 0xFFFFFF);
                String capacity = (manager.getCustomWorkerCapacity() != null && !manager.getCustomWorkerCapacity().isBlank())
                        ? manager.getCustomWorkerCapacity()
                        : "Compute Core Worker";

                ClusterWireCodec.writeEncryptedFrame(out, "REGISTER_WORKER:" + workerId + ":" + capacity, sec);
                String decryptedResp = ClusterWireCodec.readEncryptedFrame(in, sec);
                logger.info("Cluster Master Response: {}", decryptedResp);
                if (decryptedResp == null || !decryptedResp.startsWith("ACK_REGISTER:")) {
                    throw new IOException("Master rejected worker registration: " + decryptedResp);
                }

                final int hbSec = manager.getHeartbeatIntervalSec();
                hbThread = new Thread(() -> {
                    while (running.get() && !socket.isClosed()) {
                        try {
                            Thread.sleep(hbSec * 1000L);
                            synchronized (out) {
                                ClusterWireCodec.writeEncryptedFrame(out, "HEARTBEAT:" + workerId, sec);
                            }
                        } catch (Exception ignored) {
                            break;
                        }
                    }
                }, "Worker-Heartbeat-Sender");
                hbThread.setDaemon(true);
                hbThread.start();

                while (running.get() && !socket.isClosed()) {
                    String decrypted = ClusterWireCodec.readEncryptedFrame(in, sec);
                    if ("HEARTBEAT_ACK".equals(decrypted)) {
                        continue;
                    } else if (decrypted.startsWith("EXECUTE_CHUNK:")) {
                        String[] cmdParts = decrypted.split(":", 6);
                        if (cmdParts.length < 6) {
                            logger.warn("Ignoring malformed EXECUTE_CHUNK frame");
                            continue;
                        }
                        long tickId = Long.parseLong(cmdParts[1]);
                        int start = Integer.parseInt(cmdParts[2]);
                        int count = Integer.parseInt(cmdParts[3]);
                        if (start < 0 || count <= 0 || (long) start + count > 10_000_000L) {
                            throw new IllegalArgumentException("Invalid EXECUTE_CHUNK bounds: start=" + start + ", count=" + count);
                        }
                        String payload = cmdParts[5];

                        WorldBuffer wb = manager.getCurrentWorldBuffer();
                        int requiredCap = start + count;
                        if (wb == null || wb.getCapacity() < requiredCap) {
                            wb = new WorldBuffer(Math.max(1000, requiredCap));
                            manager.setWorldBuffer(wb);
                        }
                        if (!payload.isEmpty()) {
                            WorldBufferWireCodec.decryptAndDecodeChunk(payload, wb, null);
                        }
                        Consumer<WorldBuffer> delegate = manager.getWorkerComputeDelegate();
                        if (delegate != null) {
                            delegate.accept(wb);
                        }
                        String resultBase64 = WorldBufferWireCodec.encodeAndEncryptChunk(wb, start, count, tickId, null);
                        String resMsg = String.format(Locale.ROOT, "CHUNK_RESULT:%s:%d:%d:%d:%s",
                                workerId, tickId, start, count, resultBase64);
                        synchronized (out) {
                            ClusterWireCodec.writeEncryptedFrame(out, resMsg, sec);
                        }
                    }
                }
                break;
            } catch (Exception e) {
                retries++;
                logger.warn("Worker connection attempt {} failed to {}:{}: {}",
                        retries, manager.getMasterHost(), manager.getPort(), e.getMessage());
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException ignored) { org.slf4j.LoggerFactory.getLogger(ClusterNodeSessionHandler.class).debug("Non-fatal condition in ClusterNodeSessionHandler: {}", ignored.getMessage()); }
            } finally {
                if (hbThread != null) hbThread.interrupt();
            }
        }
    }
}

