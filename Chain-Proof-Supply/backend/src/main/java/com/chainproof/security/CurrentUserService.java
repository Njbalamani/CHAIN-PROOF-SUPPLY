package com.chainproof.security;

import com.chainproof.common.exception.UnauthorizedActionException;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    public Optional<UserPrincipal> optional() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }

    public UserPrincipal require() {
        return optional().orElseThrow(() ->
                new UnauthorizedActionException("Authentication is required for this operation"));
    }

    public boolean isPlatformAdmin() {
        return optional().map(p -> p.hasRole("PLATFORM_ADMIN")).orElse(false);
    }

    public Long organizationId() {
        return require().getOrganizationId();
    }

    /**
     * Ensures the current user can act on behalf of the given organization.
     * Platform administrators bypass organization scoping.
     */
    public void requireOrganizationAccess(Long organizationId) {
        UserPrincipal principal = require();
        if (principal.hasRole("PLATFORM_ADMIN")) {
            return;
        }
        if (organizationId == null || !organizationId.equals(principal.getOrganizationId())) {
            throw new UnauthorizedActionException(
                    "You are not permitted to act on behalf of this organization");
        }
    }

    public void requireAnyRole(String... roles) {
        UserPrincipal principal = require();
        for (String role : roles) {
            if (principal.hasRole(role)) {
                return;
            }
        }
        throw new UnauthorizedActionException("Insufficient permissions for this operation");
    }
}
