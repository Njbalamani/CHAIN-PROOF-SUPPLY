package com.chainproof.blockchain;

import com.chainproof.config.ChainProofProperties;
import com.chainproof.domain.enums.BlockchainStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.grpc.Grpc;
import io.grpc.ManagedChannel;
import io.grpc.TlsChannelCredentials;
import jakarta.annotation.PreDestroy;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.hyperledger.fabric.client.Contract;
import org.hyperledger.fabric.client.Gateway;
import org.hyperledger.fabric.client.Proposal;
import org.hyperledger.fabric.client.Transaction;
import org.hyperledger.fabric.client.identity.Identities;
import org.hyperledger.fabric.client.identity.Identity;
import org.hyperledger.fabric.client.identity.Signer;
import org.hyperledger.fabric.client.identity.Signers;
import org.hyperledger.fabric.client.identity.X509Identity;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Real Hyperledger Fabric Gateway client. Active only when
 * {@code chainproof.blockchain.mode=fabric}. It connects using the configured
 * peer endpoint, TLS certificate and X.509 identity, and submits real endorsement
 * transactions to the configured channel and chaincode.
 *
 * <p>If the network or credentials are unavailable, a {@link LedgerException} is
 * thrown. A transaction is never fabricated in this mode.</p>
 */
@Component
@ConditionalOnProperty(name = "chainproof.blockchain.mode", havingValue = "fabric")
public class FabricLedgerAdapter implements LedgerAdapter {

    private static final org.slf4j.Logger log = LoggerFactory.getLogger(FabricLedgerAdapter.class);

    private final ChainProofProperties props;
    private final ObjectMapper objectMapper;

    private volatile Gateway gateway;
    private volatile ManagedChannel channel;
    private final Object initLock = new Object();

    public FabricLedgerAdapter(ChainProofProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
        log.info("Hyperledger Fabric mode active. Peer={} Channel={} Chaincode={}",
                fabric().getPeerEndpoint(), fabric().getChannelName(), fabric().getChaincodeName());
    }

    private ChainProofProperties.Fabric fabric() {
        return props.getBlockchain().getFabric();
    }

    @Override
    public LedgerCommit commit(LedgerRequest request) {
        try {
            Contract contract = contract();
            String function = functionFor(request.txType());
            Proposal proposal = contract.newProposal(function)
                    .addArguments(request.payloadJson())
                    .build();
            String txId = proposal.getTransactionId();
            Transaction transaction = proposal.endorse();
            transaction.submit();
            return new LedgerCommit(
                    txId,
                    BlockchainStatus.CONFIRMED,
                    false,
                    null,
                    LedgerHashing.sha256(txId + "|" + request.payloadHash()),
                    0L,
                    fabric().getPeerEndpoint(),
                    fabric().getChannelName(),
                    Instant.now(),
                    null
            );
        } catch (Exception ex) {
            throw new LedgerException(
                    "Hyperledger Fabric transaction failed: " + ex.getMessage(), ex);
        }
    }

    @Override
    public LedgerVerifyResult verifyProduct(String productPublicId) {
        try {
            byte[] result = contract().evaluateTransaction("VerifyProduct", productPublicId);
            JsonNode node = objectMapper.readTree(new String(result, StandardCharsets.UTF_8));
            return new LedgerVerifyResult(
                    node.path("productExists").asBoolean(false),
                    node.path("historyIntact").asBoolean(false),
                    node.path("transactionCount").asLong(0),
                    node.path("latestTransactionId").isNull()
                            ? null : node.path("latestTransactionId").asText(null),
                    false,
                    fabric().getPeerEndpoint(),
                    node.path("message").asText("Fabric ledger evaluated")
            );
        } catch (Exception ex) {
            throw new LedgerException(
                    "Hyperledger Fabric evaluation failed: " + ex.getMessage(), ex);
        }
    }

    private Contract contract() {
        Gateway current = gateway;
        if (current == null) {
            synchronized (initLock) {
                if (gateway == null) {
                    gateway = connect();
                }
                current = gateway;
            }
        }
        return current.getNetwork(fabric().getChannelName()).getContract(fabric().getChaincodeName());
    }

    private Gateway connect() {
        try {
            if (isBlank(fabric().getCertPath()) || isBlank(fabric().getKeyPath())) {
                throw new LedgerException("Fabric mode requires FABRIC_CERT_PATH and FABRIC_KEY_PATH");
            }
            X509Certificate certificate = Identities.readX509Certificate(
                    Files.newBufferedReader(Path.of(fabric().getCertPath())));
            Identity identity = new X509Identity(fabric().getMspId(), certificate);
            PrivateKey privateKey = Identities.readPrivateKey(
                    Files.newBufferedReader(Path.of(fabric().getKeyPath())));
            Signer signer = Signers.newPrivateKeySigner(privateKey);

            TlsChannelCredentials.Builder tls = TlsChannelCredentials.newBuilder();
            if (!isBlank(fabric().getTlsCertPath())) {
                tls.trustManager(new File(fabric().getTlsCertPath()));
            }
            ManagedChannel managedChannel = Grpc
                    .newChannelBuilder(fabric().getPeerEndpoint(), tls.build())
                    .overrideAuthority(fabric().getPeerHostOverride())
                    .build();
            this.channel = managedChannel;

            return Gateway.newInstance()
                    .identity(identity)
                    .signer(signer)
                    .connection(managedChannel)
                    .evaluateOptions(o -> o.withDeadlineAfter(
                            fabric().getEvaluateTimeoutSeconds(), TimeUnit.SECONDS))
                    .endorseOptions(o -> o.withDeadlineAfter(
                            fabric().getEndorseTimeoutSeconds(), TimeUnit.SECONDS))
                    .submitOptions(o -> o.withDeadlineAfter(
                            fabric().getEndorseTimeoutSeconds(), TimeUnit.SECONDS))
                    .commitStatusOptions(o -> o.withDeadlineAfter(60, TimeUnit.SECONDS))
                    .connect();
        } catch (LedgerException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new LedgerException("Unable to connect to Hyperledger Fabric: " + ex.getMessage(), ex);
        }
    }

    private String functionFor(com.chainproof.domain.enums.BlockchainTxType type) {
        return switch (type) {
            case REGISTER_PRODUCT -> "RegisterProduct";
            case RECORD_SUPPLY_CHAIN_EVENT -> "RecordSupplyChainEvent";
            case TRANSFER_CUSTODY -> "TransferCustody";
            case VERIFY_PRODUCT -> "VerifyProduct";
        };
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @Override
    public boolean simulated() {
        return false;
    }

    @Override
    public String mode() {
        return "fabric";
    }

    @Override
    public String network() {
        return fabric().getPeerEndpoint();
    }

    @Override
    public String channel() {
        return fabric().getChannelName();
    }

    @PreDestroy
    public void close() {
        try {
            if (gateway != null) {
                gateway.close();
            }
        } catch (Exception ignored) {
            // best effort
        }
        try {
            if (channel != null) {
                channel.shutdownNow();
            }
        } catch (Exception ignored) {
            // best effort
        }
    }
}
