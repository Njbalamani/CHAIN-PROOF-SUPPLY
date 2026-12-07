package com.chainproof.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.chainproof.domain.Organization;
import com.chainproof.domain.Role;
import com.chainproof.domain.User;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.OrgType;
import com.chainproof.domain.enums.RoleName;
import com.chainproof.domain.enums.UserStatus;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.repository.RoleRepository;
import com.chainproof.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {

    protected static final String ADMIN_EMAIL = "admin.integration@chainproof.test";
    protected static final String ADMIN_PASSWORD = "Admin@12345";

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected RoleRepository roleRepository;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected OrganizationRepository organizationRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    @BeforeEach
    void ensurePlatformAdmin() {
        if (userRepository.findByEmailIgnoreCase(ADMIN_EMAIL).isPresent()) {
            return;
        }
        Organization platform = organizationRepository
                .findByNameIgnoreCase("Integration Platform")
                .orElseGet(() -> {
                    Organization org = new Organization();
                    org.setName("Integration Platform");
                    org.setType(OrgType.PLATFORM_ADMIN);
                    org.setStatus(OrgStatus.VERIFIED);
                    org.setVerifiedAt(Instant.now());
                    org.setVerifiedBy("test");
                    return organizationRepository.save(org);
                });
        User admin = new User();
        admin.setEmail(ADMIN_EMAIL);
        admin.setPasswordHash(passwordEncoder.encode(ADMIN_PASSWORD));
        admin.setFullName("Integration Admin");
        admin.setStatus(UserStatus.ACTIVE);
        admin.setOrganization(platform);
        admin.getRoles().add(role(RoleName.PLATFORM_ADMIN));
        admin.getRoles().add(role(RoleName.ORG_ADMIN));
        userRepository.save(admin);
    }

    protected Role role(RoleName name) {
        return roleRepository.findByName(name)
                .orElseGet(() -> roleRepository.save(new Role(name, name.name())));
    }

    protected String adminToken() throws Exception {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD).get("token").asText();
    }

    protected JsonNode login(String email, String password) throws Exception {
        return postJson("/api/auth/login",
                Map.of("email", email, "password", password), null, 200);
    }

    protected static String uniqueEmail(String prefix) {
        return prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@chainproof.test";
    }

    protected JsonNode registerOrganization(String name, OrgType type, String email) throws Exception {
        return postJson("/api/auth/register", Map.of(
                "organizationName", name,
                "organizationType", type.name(),
                "country", "Testland",
                "city", "Testville",
                "email", email,
                "password", "Password@123",
                "fullName", name + " Admin"
        ), null, 201);
    }

    protected long verifyOrganization(long organizationId, String ownerToken) throws Exception {
        JsonNode submitted = postJson(
                "/api/organizations/" + organizationId + "/verifications",
                Map.of("notes", "Integration verification"), ownerToken, 201);
        long verificationId = submitted.get("id").asLong();
        postJson("/api/organization-verifications/" + verificationId + "/decision",
                Map.of("approved", true), adminToken(), 200);
        return organizationId;
    }

    protected JsonNode postJson(String path, Object body, String token, int expectedStatus)
            throws Exception {
        return perform(post(path), body, token, expectedStatus);
    }

    protected JsonNode patchJson(String path, Object body, String token, int expectedStatus)
            throws Exception {
        return perform(patch(path), body, token, expectedStatus);
    }

    protected JsonNode getJson(String path, String token, int expectedStatus) throws Exception {
        return perform(get(path), null, token, expectedStatus);
    }

    private JsonNode perform(MockHttpServletRequestBuilder builder, Object body, String token,
                             int expectedStatus) throws Exception {
        builder.contentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.content(objectMapper.writeValueAsString(body));
        }
        MvcResult result = mockMvc.perform(builder).andReturn();
        String content = result.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertEquals(expectedStatus,
                result.getResponse().getStatus(),
                "Unexpected status. Body: " + content);
        if (content == null || content.isBlank()) {
            return null;
        }
        return objectMapper.readTree(content);
    }
}
