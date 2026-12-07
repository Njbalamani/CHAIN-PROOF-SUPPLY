package com.chainproof.service;

import com.chainproof.common.exception.BusinessRuleException;
import com.chainproof.common.exception.ConflictException;
import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.domain.Organization;
import com.chainproof.domain.OrganizationVerification;
import com.chainproof.domain.Role;
import com.chainproof.domain.User;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.OrgType;
import com.chainproof.domain.enums.RoleName;
import com.chainproof.domain.enums.UserStatus;
import com.chainproof.dto.AuthDtos;
import com.chainproof.dto.UserDtos;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.repository.OrganizationVerificationRepository;
import com.chainproof.repository.RoleRepository;
import com.chainproof.repository.UserRepository;
import com.chainproof.security.CurrentUserService;
import com.chainproof.security.JwtService;
import com.chainproof.security.UserPrincipal;
import java.time.Instant;
import java.util.Set;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationVerificationRepository verificationRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public AuthService(UserRepository userRepository,
                       OrganizationRepository organizationRepository,
                       OrganizationVerificationRepository verificationRepository,
                       RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       CurrentUserService currentUserService,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.verificationRepository = verificationRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthDtos.AuthResponse registerOrganization(AuthDtos.RegisterOrganizationRequest request) {
        if (request.organizationType() == OrgType.PLATFORM_ADMIN) {
            throw new BusinessRuleException("Platform administrator organizations cannot self-register");
        }
        if (organizationRepository.existsByNameIgnoreCase(request.organizationName())) {
            throw new ConflictException("An organization with this name already exists");
        }
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ConflictException("A user with this email already exists");
        }

        Organization organization = new Organization();
        organization.setName(request.organizationName().trim());
        organization.setType(request.organizationType());
        organization.setStatus(OrgStatus.PENDING);
        organization.setRegistrationNumber(request.registrationNumber());
        organization.setCountry(request.country());
        organization.setCity(request.city());
        organization.setEmail(request.email());
        organization.setStatus(OrgStatus.PENDING);
        organization = organizationRepository.save(organization);

        User user = new User();
        user.setEmail(request.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName());
        user.setPhone(request.phone());
        user.setStatus(UserStatus.ACTIVE);
        user.setOrganization(organization);
        user.getRoles().add(role(RoleName.ORG_ADMIN));
        user = userRepository.save(user);

        OrganizationVerification verification = new OrganizationVerification();
        verification.setOrganization(organization);
        verification.setRequestedBy(user);
        verification.setStatus(OrgStatus.PENDING);
        verification.setNotes("Self-registration submitted for review");
        verificationRepository.save(verification);

        auditService.record("ORGANIZATION_REGISTERED", "Organization", organization.getId(),
                "Organization '" + organization.getName() + "' self-registered");

        String token = jwtService.generateToken(new UserPrincipal(user));
        return AuthDtos.AuthResponse.of(token, jwtService.accessTokenTtlSeconds(),
                UserDtos.UserDto.from(user));
    }

    @Transactional
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
                request.email(), request.password()));
        User user = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessRuleException("This account is not active");
        }
        user.setLastLoginAt(Instant.now());
        user = userRepository.save(user);
        UserPrincipal principal = new UserPrincipal(user);
        String token = jwtService.generateToken(principal);
        auditService.record("LOGIN", "User", user.getId(), "User logged in: " + user.getEmail());
        return AuthDtos.AuthResponse.of(token, jwtService.accessTokenTtlSeconds(),
                UserDtos.UserDto.from(user));
    }

    @Transactional(readOnly = true)
    public AuthDtos.MeResponse me() {
        UserPrincipal principal = currentUserService.require();
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return AuthDtos.MeResponse.from(principal, user.getLastLoginAt(), user.getStatus());
    }

    @Transactional
    public void changePassword(AuthDtos.ChangePasswordRequest request) {
        UserPrincipal principal = currentUserService.require();
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        auditService.record("PASSWORD_CHANGED", "User", user.getId(), "Password changed");
    }

    private Role role(RoleName name) {
        return roleRepository.findByName(name)
                .orElseGet(() -> roleRepository.save(new Role(name, name.name())));
    }
}
