package com.chainproof.dto;

import com.chainproof.domain.User;
import com.chainproof.domain.enums.RoleName;
import com.chainproof.domain.enums.UserStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class UserDtos {

    private UserDtos() {
    }

    public record UserDto(
            Long id,
            String email,
            String fullName,
            String phone,
            UserStatus status,
            Long organizationId,
            String organizationName,
            List<String> roles,
            Instant lastLoginAt,
            Instant createdAt
    ) {
        public static UserDto from(User user) {
            return new UserDto(
                    user.getId(),
                    user.getEmail(),
                    user.getFullName(),
                    user.getPhone(),
                    user.getStatus(),
                    user.getOrganization() != null ? user.getOrganization().getId() : null,
                    user.getOrganization() != null ? user.getOrganization().getName() : null,
                    user.getRoles().stream().map(r -> r.getName().name()).sorted().toList(),
                    user.getLastLoginAt(),
                    user.getCreatedAt()
            );
        }
    }

    public record CreateUserRequest(
            @NotBlank @Email @Size(max = 200) String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank @Size(max = 200) String fullName,
            @Size(max = 50) String phone,
            Long organizationId,
            @NotEmpty List<RoleName> roles
    ) {
    }

    public record UpdateUserRequest(
            @NotBlank @Size(max = 200) String fullName,
            @Size(max = 50) String phone,
            UserStatus status,
            List<RoleName> roles
    ) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(min = 8, max = 100) String newPassword
    ) {
    }
}
