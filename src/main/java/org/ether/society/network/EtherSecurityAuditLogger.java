/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.network;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Security Audit Logger for Ether Network Mode.
 * Tracks all network authentication attempts, encrypted payload decryptions, and security audit violations.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class EtherSecurityAuditLogger {
    private static final Logger logger = LoggerFactory.getLogger(EtherSecurityAuditLogger.class);
    private static final File auditLogFile = new File("logs", "ether_network_security_audit.log");

    /**
     * Log audit event.
     *
     * @param eventType the event type parameter (String)
     * @param clientIp the client ip parameter (String)
     * @param details the details parameter (String)
     */
    public static synchronized void logAuditEvent(String eventType, String clientIp, String details) {
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        String safeType = eventType != null ? eventType.replaceAll("[\\r\\n]", " ") : "UNKNOWN";
        String safeClient = clientIp != null ? clientIp.replaceAll("[\\r\\n]", " ") : "UNKNOWN";
        String safeDetails = details != null ? details.replaceAll("[\\r\\n]", " ") : "";
        String logEntry = String.format("[%s] AUDIT [%s] Client: %s | Details: %s", timestamp, safeType, safeClient, safeDetails);

        logger.info(logEntry);

        File parent = auditLogFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (FileWriter writer = new FileWriter(auditLogFile, java.nio.charset.StandardCharsets.UTF_8, true)) {
            writer.write(logEntry + "\n");
        } catch (IOException e) {
            logger.error("Failed to write security audit log: {}", e.getMessage());
        }
    }
}

