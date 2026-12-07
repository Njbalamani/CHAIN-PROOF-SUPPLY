package com.chainproof.blockchain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Deterministic hashing used by the simulated development ledger to make the
 * transaction chain tamper-evident. The same formula is used when verifying
 * integrity, so any mutation of a stored transaction or its linkage is detected.
 */
public final class LedgerHashing {

    public static final String GENESIS_HASH = "GENESIS";

    private LedgerHashing() {
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    /**
     * Chain hash binds a transaction to its predecessor, payload, id and block number.
     * This is intentionally timestamp-free so integrity can be re-computed from stored fields.
     */
    public static String chainHash(String previousHash, String payloadHash, String txId, long blockNumber) {
        String prev = previousHash == null || previousHash.isBlank() ? GENESIS_HASH : previousHash;
        return sha256(prev + "|" + payloadHash + "|" + txId + "|" + blockNumber);
    }
}
