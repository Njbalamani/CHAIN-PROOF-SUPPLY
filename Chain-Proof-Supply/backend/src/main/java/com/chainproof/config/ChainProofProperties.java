package com.chainproof.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "chainproof")
@Getter
@Setter
public class ChainProofProperties {

    private Jwt jwt = new Jwt();
    private Cors cors = new Cors();
    private RateLimit rateLimit = new RateLimit();
    private Bootstrap bootstrap = new Bootstrap();
    private Blockchain blockchain = new Blockchain();
    private Qr qr = new Qr();

    @Getter
    @Setter
    public static class Jwt {
        private String secret;
        private long accessTokenTtlMinutes = 120;
        private String issuer = "chainproof";
    }

    @Getter
    @Setter
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();
    }

    @Getter
    @Setter
    public static class RateLimit {
        private boolean enabled = true;
        private int publicVerifyPerMinute = 30;
        private int loginPerMinute = 10;
        private String backend = "memory";
    }

    @Getter
    @Setter
    public static class Bootstrap {
        private boolean enabled = true;
        private boolean demoEnabled = true;
        private String adminEmail = "admin@chainproof.io";
        private String adminPassword = "Admin@12345";
    }

    @Getter
    @Setter
    public static class Blockchain {
        private String mode = "simulated";
        private Fabric fabric = new Fabric();
    }

    @Getter
    @Setter
    public static class Fabric {
        private String mspId;
        private String channelName;
        private String chaincodeName;
        private String peerEndpoint;
        private String peerHostOverride;
        private String tlsCertPath;
        private String certPath;
        private String keyPath;
        private int evaluateTimeoutSeconds = 20;
        private int endorseTimeoutSeconds = 30;
    }

    @Getter
    @Setter
    public static class Qr {
        private String verifyBaseUrl = "http://localhost:5173/verify";
    }
}
