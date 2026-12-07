package com.chainproof;

import static org.assertj.core.api.Assertions.assertThat;

import com.chainproof.domain.enums.OrgType;
import com.chainproof.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthSecurityIntegrationTest extends IntegrationTestSupport {

    @Test
    void registrationLoginAndProfileWork() throws Exception {
        String email = uniqueEmail("auth");
        String orgName = "Auth Org " + UUID.randomUUID().toString().substring(0, 8);

        JsonNode registration = registerOrganization(orgName, OrgType.MANUFACTURER, email);
        assertThat(registration.get("token").asText()).isNotBlank();
        assertThat(registration.get("tokenType").asText()).isEqualTo("Bearer");
        assertThat(registration.get("user").get("organizationId").asLong()).isPositive();
        assertThat(registration.get("user").get("roles").toString()).contains("ORG_ADMIN");

        JsonNode login = login(email, "Password@123");
        assertThat(login.get("token").asText()).isNotBlank();

        String token = login.get("token").asText();
        JsonNode me = getJson("/api/auth/me", token, 200);
        assertThat(me.get("email").asText()).isEqualTo(email);
        assertThat(me.get("organizationType").asText()).isEqualTo("MANUFACTURER");
    }

    @Test
    void rejectsInvalidCredentials() throws Exception {
        postJson("/api/auth/login",
                Map.of("email", uniqueEmail("missing"), "password", "WrongPass@1"), null, 401);
    }

    @Test
    void rejectsUnauthenticatedRequests() throws Exception {
        getJson("/api/products", null, 401);
        getJson("/api/analytics/dashboard", null, 401);
        getJson("/api/blockchain/info", null, 401);
    }

    @Test
    void publicVerificationIsAnonymous() throws Exception {
        JsonNode response = getJson("/api/public/verify/UNKNOWN-CODE-123", null, 200);
        assertThat(response.get("result").asText()).isEqualTo("NOT_FOUND");
        assertThat(response.get("authentic").asBoolean()).isFalse();
        assertThat(response.hasNonNull("productName")).isFalse();
    }
}
