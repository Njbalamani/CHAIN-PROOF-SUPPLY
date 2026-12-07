package com.chainproof.service;

import com.chainproof.blockchain.BlockchainService;
import com.chainproof.config.ChainProofProperties;
import com.chainproof.dto.BlockchainDtos;
import com.chainproof.dto.SystemDtos;
import java.sql.Connection;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

@Service
public class SystemService {

    private final ChainProofProperties props;
    private final BlockchainService blockchainService;
    private final Environment environment;
    private final DataSource dataSource;
    private final String version;

    public SystemService(ChainProofProperties props,
                         BlockchainService blockchainService,
                         Environment environment,
                         DataSource dataSource,
                         @Value("${info.app.version:1.0.0}") String version) {
        this.props = props;
        this.blockchainService = blockchainService;
        this.environment = environment;
        this.dataSource = dataSource;
        this.version = version;
    }

    public SystemDtos.SystemInfoDto info() {
        String[] profiles = environment.getActiveProfiles();
        String env = profiles.length == 0 ? "default" : String.join(",", profiles);
        boolean fabricMode = "fabric".equalsIgnoreCase(props.getBlockchain().getMode());
        var fabric = props.getBlockchain().getFabric();
        boolean fabricConfigured = fabricMode
                && fabric.getCertPath() != null && !fabric.getCertPath().isBlank()
                && fabric.getKeyPath() != null && !fabric.getKeyPath().isBlank();
        return new SystemDtos.SystemInfoDto(
                "ChainProof",
                version,
                env,
                blockchainService.mode(),
                blockchainService.simulated(),
                blockchainService.network(),
                fabric.getChannelName(),
                fabricConfigured,
                props.getRateLimit().isEnabled(),
                props.getRateLimit().getPublicVerifyPerMinute(),
                props.getRateLimit().getLoginPerMinute(),
                List.copyOf(props.getCors().getAllowedOrigins()),
                Instant.now(),
                databaseProduct(),
                System.getProperty("java.version"));
    }

    public BlockchainDtos.ChainIntegrityDto integrity() {
        return blockchainService.verifyChainIntegrity();
    }

    private String databaseProduct() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData().getDatabaseProductName()
                    + " " + connection.getMetaData().getDatabaseProductVersion();
        } catch (Exception ex) {
            return "unavailable";
        }
    }
}
