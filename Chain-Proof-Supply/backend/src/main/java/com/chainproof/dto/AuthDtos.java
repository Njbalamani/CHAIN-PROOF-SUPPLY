package com.chainproof.dto;

import com.chainproof.domain.enums.OrgType;
import com.chainproof.domain.enums.UserStatus;
import com.chainproof.security.UserPrincipal;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterOrganizationRequest(
            @NotBlank @Size(max = 200) String organizationName,
            @NotNull OrgType organizationType,
            @Size(max = 100) String registrationNumber,
            @Size(max = 120) String country,
            @Size(max = 120) String city,
            @NotBlank @Email @Size(max = 200) String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank @Size(max = 200) String fullName,
            @Size(max = 50) String phone
    ) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {
    }

    public record AuthResponse(
            String token,
            String tokenType,
            long expiresIn,
            UserDtos.UserDto user
    ) {
        public static AuthResponse of(String token, long expiresIn, UserDtos.UserDto user) {
            return new AuthResponse(token, "Bearer", expiresIn, user);
        }
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100) String newPassword
    ) {
    }

    public record MeResponse(
            Long id,
            String email,
            String fullName,
            Long organizationId,
            String organizationName,
            OrgType organizationType,
            List<String> roles,
            UserStatus status,
            Instant lastLoginAt
    ) {
        public static MeResponse from(UserPrincipal principal, Instant lastLoginAt, UserStatus status) {
            return new MeResponse(
                    principal.getId(),
                    principal.getEmail(),
                    principal.getFullName(),
                    principal.getOrganizationId(),
                    principal.getOrganizationName(),
                    principal.getOrganizationType(),
                    principal.authoritiesList(),
                    status,
                    lastLoginAt
            );
        }
    }
}
