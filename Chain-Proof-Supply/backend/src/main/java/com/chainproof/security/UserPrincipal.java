package com.chainproof.security;

import com.chainproof.domain.User;
import com.chainproof.domain.enums.OrgType;
import com.chainproof.domain.enums.UserStatus;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String email;
    private final String password;
    private final String fullName;
    private final Long organizationId;
    private final String organizationName;
    private final OrgType organizationType;
    private final Set<String> roleNames;
    private final boolean enabled;

    public UserPrincipal(User user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.password = user.getPasswordHash();
        this.fullName = user.getFullName();
        this.organizationId = user.getOrganization() != null ? user.getOrganization().getId() : null;
        this.organizationName = user.getOrganization() != null ? user.getOrganization().getName() : null;
        this.organizationType = user.getOrganization() != null ? user.getOrganization().getType() : null;
        this.roleNames = user.getRoles().stream()
                .map(r -> r.getName().name())
                .collect(Collectors.toSet());
        this.enabled = user.getStatus() == UserStatus.ACTIVE;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public Long getOrganizationId() {
        return organizationId;
    }

    public String getOrganizationName() {
        return organizationName;
    }

    public OrgType getOrganizationType() {
        return organizationType;
    }

    public Set<String> getRoleNames() {
        return roleNames;
    }

    public boolean hasRole(String role) {
        return roleNames.contains(role);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roleNames.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    public List<String> authoritiesList() {
        return roleNames.stream().sorted().toList();
    }
}
