package com.chainproof.dto;

import java.time.Instant;
import java.util.List;

public final class SystemDtos {

    private SystemDtos() {
    }

    public record SystemInfoDto(
            String application,
            String version,
            String environment,
            String blockchainMode,
            boolean blockchainSimulated,
            String blockchainNetwork,
            String blockchainChannel,
            boolean fabricConfigured,
            boolean rateLimitEnabled,
            int publicVerifyLimitPerMinute,
            int loginLimitPerMinute,
            List<String> corsOrigins,
            Instant serverTime,
            String database,
            String javaVersion
    ) {
    }
}
