package com.chainproof.domain.enums;

public enum BlockchainStatus {
    /** Transaction was recorded on the explicitly-labelled simulated development ledger. */
    SIMULATED,
    /** Transaction was endorsed and committed by a real Hyperledger Fabric network. */
    CONFIRMED,
    PENDING,
    FAILED
}
