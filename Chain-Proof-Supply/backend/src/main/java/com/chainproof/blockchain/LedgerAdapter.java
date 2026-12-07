package com.chainproof.blockchain;

/**
 * Abstraction over the underlying ledger. Two implementations exist:
 * <ul>
 *   <li>{@link SimulatedLedgerAdapter} - an explicitly-labelled, hash-chained
 *   development ledger persisted in the application database.</li>
 *   <li>{@link FabricLedgerAdapter} - a real Hyperledger Fabric Gateway client.</li>
 * </ul>
 * The application never fabricates a Fabric transaction: if Fabric mode is active
 * and the network is unavailable, a {@link LedgerException} is raised.
 */
public interface LedgerAdapter {

    LedgerCommit commit(LedgerRequest request);

    LedgerVerifyResult verifyProduct(String productPublicId);

    boolean simulated();

    String mode();

    String network();

    String channel();
}
