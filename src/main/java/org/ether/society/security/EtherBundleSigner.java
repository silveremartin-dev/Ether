/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.security;

import org.ether.society.model.EtherScenarioBundle;
import org.ether.society.network.EtherSecurityAuditLogger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Cryptographic Provenance & Integrity Signer for Ether Scenario Bundles (.ether).
 * Computes SHA-256 digests and validates provenance signatures to prevent tampered payloads.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class EtherBundleSigner {
    private static final Logger logger = LoggerFactory.getLogger(EtherBundleSigner.class);
    /** Internal state: system salt (String). */
    private static final String SYSTEM_SALT = "ETHER_CLIODYNAMICS_V4_INTEGRITY_SALT";

    /**
     * Computes deterministic SHA-256 canonical hash covering the entire bundle payload
     * (version, planet preset, ecology preset, and full serialized scenario parameters).
     */
    public static String computeChecksum(EtherScenarioBundle bundle) {
        if (bundle == null) return "";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            com.fasterxml.jackson.databind.ObjectMapper canonicalMapper =
                    org.ether.society.persistence.EtherJsonHelper.getMapper().copy()
                            .configure(com.fasterxml.jackson.databind.MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
                            .configure(com.fasterxml.jackson.databind.SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
            java.util.Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("version", bundle.version() != null ? bundle.version() : "");
            payload.put("planetPreset", bundle.planetPreset());
            payload.put("ecologyPreset", bundle.ecologyPreset());
            payload.put("scenario", bundle.scenario());
            byte[] canonicalJson = canonicalMapper.writeValueAsBytes(payload);
            byte[] hash = digest.digest(canonicalJson);
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            logger.error("Failed to compute bundle checksum", e);
            return "";
        }
    }

    /**
     * Signs a bundle with an author tag and generates keyed HMAC-SHA256 signature metadata.
     */
    public static EtherScenarioBundle signBundle(EtherScenarioBundle bundle, String author) {
        if (bundle == null) return null;
        String resolvedAuthor = (author != null && !author.isBlank()) ? author : "Ether System";
        String checksum = computeChecksum(bundle);
        String signature = generateSignature(checksum, resolvedAuthor);
        long now = System.currentTimeMillis();

        EtherSecurityAuditLogger.logAuditEvent("BUNDLE_SIGNED", resolvedAuthor,
                "Signed bundle for scenario: " + (bundle.scenario() != null ? bundle.scenario().getName() : "Unknown"));

        return new EtherScenarioBundle(
                bundle.version(),
                bundle.planetPreset(),
                bundle.ecologyPreset(),
                bundle.scenario(),
                checksum,
                signature,
                resolvedAuthor,
                now
        );
    }

    /**
     * Verifies the cryptographic integrity and provenance signature of a bundle.
     * Rejects unsigned bundles by default.
     *
     * @param bundle The scenario bundle to verify
     * @return true iff bundle has a valid checksum and signature matching its full payload
     */
    public static boolean verifyBundle(EtherScenarioBundle bundle) {
        return verifyBundle(bundle, false);
    }

    /**
     * Verifies the cryptographic integrity and provenance signature of a bundle.
     *
     * @param bundle        The scenario bundle to verify
     * @param allowUnsigned Whether legacy unsigned bundles are explicitly permitted
     * @return true if bundle is cryptographically valid (or legacy unsigned when {@code allowUnsigned} is true)
     */
    public static boolean verifyBundle(EtherScenarioBundle bundle, boolean allowUnsigned) {
        if (bundle == null) return false;

        if (bundle.checksumSha256() == null || bundle.checksumSha256().isBlank()
                || bundle.signature() == null || bundle.signature().isBlank()) {
            if (allowUnsigned) {
                logger.info("ℹ️ Legacy unsigned bundle accepted by explicit opt-in (Scenario: {})",
                        bundle.scenario() != null ? bundle.scenario().getName() : "Unknown");
                return true;
            }
            String alert = "🛑 Unsigned Bundle Rejected: Missing checksum or signature for scenario: " +
                    (bundle.scenario() != null ? bundle.scenario().getName() : "Unknown");
            logger.warn(alert);
            EtherSecurityAuditLogger.logAuditEvent("UNSIGNED_BUNDLE_REJECTED", "EtherBundleSigner", alert);
            return false;
        }

        String expectedChecksum = computeChecksum(bundle);
        if (!MessageDigest.isEqual(
                expectedChecksum.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8),
                bundle.checksumSha256().toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8))) {
            String alert = "🛑 Integrity Mismatch: Bundle content altered for scenario: " +
                    (bundle.scenario() != null ? bundle.scenario().getName() : "Unknown");
            logger.warn(alert);
            EtherSecurityAuditLogger.logAuditEvent("INTEGRITY_VIOLATION", "EtherBundleSigner", alert);
            return false;
        }

        String resolvedAuthor = (bundle.author() != null && !bundle.author().isBlank()) ? bundle.author() : "Ether System";
        String expectedSignature = generateSignature(bundle.checksumSha256(), resolvedAuthor);
        if (!MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                bundle.signature().getBytes(StandardCharsets.UTF_8))) {
            String alert = "🛑 Signature Forgery: Invalid cryptographic signature on bundle.";
            logger.warn(alert);
            EtherSecurityAuditLogger.logAuditEvent("SIGNATURE_FORGERY", "EtherBundleSigner", alert);
            return false;
        }

        EtherSecurityAuditLogger.logAuditEvent("BUNDLE_VERIFIED", resolvedAuthor,
                "Verified authentic bundle: " + (bundle.scenario() != null ? bundle.scenario().getName() : "Unknown"));
        return true;
    }

    private static String generateSignature(String checksum, String author) {
        try {
            String secret = System.getenv("ETHER_BUNDLE_HMAC_KEY");
            if (secret == null || secret.isBlank()) {
                secret = SYSTEM_SALT;
            }
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String payload = checksum + "::" + (author != null && !author.isBlank() ? author : "Ether System");
            byte[] sigBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return "SIG_HMAC256_" + HexFormat.of().formatHex(sigBytes);
        } catch (Exception e) {
            return "SIG_INVALID";
        }
    }
}

