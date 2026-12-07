package com.chainproof.service;

import com.chainproof.common.PageResponse;
import com.chainproof.common.exception.BusinessRuleException;
import com.chainproof.common.exception.ConflictException;
import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.common.exception.UnauthorizedActionException;
import com.chainproof.domain.Organization;
import com.chainproof.domain.OrganizationVerification;
import com.chainproof.domain.Role;
import com.chainproof.domain.User;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.OrgType;
import com.chainproof.domain.enums.RoleName;
import com.chainproof.domain.enums.UserStatus;
import com.chainproof.dto.OrgDtos;
import com.chainproof.dto.UserDtos;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.repository.OrganizationVerificationRepository;
import com.chainproof.repository.RoleRepository;
import com.chainproof.repository.UserRepository;
import com.chainproof.security.CurrentUserService;
import com.chainproof.security.UserPrincipal;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationVerificationRepository verificationRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public OrganizationService(OrganizationRepository organizationRepository,
                               OrganizationVerificationRepository verificationRepository,
                               UserRepository userRepository,
                               RoleRepository roleRepository,
                               PasswordEncoder passwordEncoder,
                               CurrentUserService currentUserService,
                               AuditService auditService) {
        this.organizationRepository = organizationRepository;
        this.verificationRepository = verificationRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @Transactional
    public OrgDtos.OrganizationDto create(OrgDtos.CreateOrganizationRequest request) {
        currentUserService.requireAnyRole("PLATFORM_ADMIN");
        if (organizationRepository.existsByNameIgnoreCase(request.name())) {
            throw new ConflictException("An organization with this name already exists");
        }
        Organization org = new Organization();
        apply(org, request);
        org.setStatus(OrgStatus.PENDING);
        org = organizationRepository.save(org);
        auditService.record("ORGANIZATION_CREATED", "Organization", org.getId(),
                "Organization created: " + org.getName());
        return OrgDtos.OrganizationDto.from(org);
    }

    @Transactional
    public OrgDtos.OrganizationDto update(Long id, OrgDtos.UpdateOrganizationRequest request) {
        Organization org = find(id);
        requireManage(org);
        if (!org.getName().equalsIgnoreCase(request.name())
                && organizationRepository.existsByNameIgnoreCase(request.name())) {
            throw new ConflictException("An organization with this name already exists");
        }
        org.setName(request.name().trim());
        org.setLegalName(request.legalName());
        org.setRegistrationNumber(request.registrationNumber());
        org.setTaxId(request.taxId());
        org.setEmail(request.email());
        org.setPhone(request.phone());
        org.setAddressLine(request.addressLine());
        org.setCity(request.city());
        org.setCountry(request.country());
        org.setWebsite(request.website());
        org.setContactPerson(request.contactPerson());
        org.setDescription(request.description());
        org = organizationRepository.save(org);
        auditService.record("ORGANIZATION_UPDATED", "Organization", org.getId(),
                "Organization updated: " + org.getName());
        return OrgDtos.OrganizationDto.from(org);
    }

    @Transactional(readOnly = true)
    public OrgDtos.OrganizationDto get(Long id) {
        return OrgDtos.OrganizationDto.from(find(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<OrgDtos.OrganizationDto> list(OrgStatus status, OrgType type,
                                                      String query, Pageable pageable) {
        String q = (query == null || query.isBlank()) ? "" : query.trim();
        return PageResponse.from(organizationRepository.search(status, type, q, pageable),
                OrgDtos.OrganizationDto::from);
    }

    @Transactional
    public OrgDtos.OrganizationDto suspend(Long id) {
        currentUserService.requireAnyRole("PLATFORM_ADMIN");
        Organization org = find(id);
        org.setStatus(OrgStatus.SUSPENDED);
        organizationRepository.save(org);
        auditService.record("ORGANIZATION_SUSPENDED", "Organization", org.getId(),
                "Organization suspended: " + org.getName());
        return OrgDtos.OrganizationDto.from(org);
    }

    @Transactional
    public OrgDtos.OrganizationDto reactivate(Long id) {
        currentUserService.requireAnyRole("PLATFORM_ADMIN");
        Organization org = find(id);
        org.setStatus(OrgStatus.VERIFIED);
        org.setVerifiedAt(Instant.now());
        org.setVerifiedBy(currentUserService.require().getEmail());
        organizationRepository.save(org);
        auditService.record("ORGANIZATION_REACTIVATED", "Organization", org.getId(),
                "Organization reactivated: " + org.getName());
        return OrgDtos.OrganizationDto.from(org);
    }

    @Transactional
    public OrgDtos.OrganizationVerificationDto submitVerification(
            Long organizationId, OrgDtos.SubmitVerificationRequest request) {
        Organization org = find(organizationId);
        requireManage(org);
        if (org.getStatus() == OrgStatus.VERIFIED) {
            throw new BusinessRuleException("Organization is already verified");
        }
        UserPrincipal principal = currentUserService.require();
        User requester = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        OrganizationVerification verification = new OrganizationVerification();
        verification.setOrganization(org);
        verification.setRequestedBy(requester);
        verification.setStatus(OrgStatus.PENDING);
        verification.setDocumentsReference(request.documentsReference());
        verification.setNotes(request.notes());
        verification.setSubmittedAt(Instant.now());
        verificationRepository.save(verification);
        if (org.getStatus() != OrgStatus.PENDING) {
            org.setStatus(OrgStatus.PENDING);
            organizationRepository.save(org);
        }
        auditService.record("VERIFICATION_SUBMITTED", "Organization", org.getId(),
                "Verification submitted for " + org.getName());
        return OrgDtos.OrganizationVerificationDto.from(verification);
    }

    @Transactional
    public OrgDtos.OrganizationVerificationDto decideVerification(
            Long verificationId, OrgDtos.VerificationDecisionRequest request) {
        currentUserService.requireAnyRole("PLATFORM_ADMIN");
        OrganizationVerification verification = verificationRepository.findById(verificationId)
                .orElseThrow(() -> ResourceNotFoundException.of("Verification", verificationId));
        Organization org = verification.getOrganization();
        UserPrincipal principal = currentUserService.require();
        User reviewer = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        verification.setReviewer(reviewer);
        verification.setDecidedAt(Instant.now());
        verification.setNotes(request.notes());
        if (Boolean.TRUE.equals(request.approved())) {
            verification.setStatus(OrgStatus.VERIFIED);
            org.setStatus(OrgStatus.VERIFIED);
            org.setVerifiedAt(Instant.now());
            org.setVerifiedBy(principal.getEmail());
        } else {
            verification.setStatus(OrgStatus.REJECTED);
            org.setStatus(OrgStatus.REJECTED);
        }
        verificationRepository.save(verification);
        organizationRepository.save(org);
        auditService.record("VERIFICATION_DECIDED", "Organization", org.getId(),
                "Verification " + verification.getStatus() + " for " + org.getName());
        return OrgDtos.OrganizationVerificationDto.from(verification);
    }

    @Transactional(readOnly = true)
    public List<OrgDtos.OrganizationVerificationDto> verifications(OrgStatus status) {
        return verificationRepository.findByStatusOrderBySubmittedAtDesc(
                        status == null ? OrgStatus.PENDING : status)
                .stream()
                .map(OrgDtos.OrganizationVerificationDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrgDtos.OrganizationVerificationDto> verificationsForOrganization(Long organizationId) {
        return verificationRepository.findByOrganizationIdOrderBySubmittedAtDesc(organizationId)
                .stream()
                .map(OrgDtos.OrganizationVerificationDto::from)
                .toList();
    }

    // ---- User management ----

    @Transactional
    public UserDtos.UserDto createUser(UserDtos.CreateUserRequest request) {
        UserPrincipal principal = currentUserService.require();
        boolean admin = principal.hasRole("PLATFORM_ADMIN");
        Long targetOrgId = request.organizationId() != null
                ? request.organizationId() : principal.getOrganizationId();
        if (!admin) {
            if (!principal.hasRole("ORG_ADMIN")) {
                throw new UnauthorizedActionException("Only administrators can create users");
            }
            if (targetOrgId == null || !targetOrgId.equals(principal.getOrganizationId())) {
                throw new UnauthorizedActionException("You can only create users in your own organization");
            }
            if (request.roles().contains(RoleName.PLATFORM_ADMIN)) {
                throw new UnauthorizedActionException("Only platform administrators can grant platform admin");
            }
        }
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ConflictException("A user with this email already exists");
        }
        Organization org = targetOrgId != null ? find(targetOrgId) : null;
        User user = new User();
        user.setEmail(request.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName());
        user.setPhone(request.phone());
        user.setStatus(UserStatus.ACTIVE);
        user.setOrganization(org);
        for (RoleName roleName : request.roles()) {
            user.getRoles().add(role(roleName));
        }
        user = userRepository.save(user);
        auditService.record("USER_CREATED", "User", user.getId(), "User created: " + user.getEmail());
        return UserDtos.UserDto.from(user);
    }

    @Transactional
    public UserDtos.UserDto updateUser(Long userId, UserDtos.UpdateUserRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));
        UserPrincipal principal = currentUserService.require();
        boolean admin = principal.hasRole("PLATFORM_ADMIN");
        if (!admin) {
            if (!principal.hasRole("ORG_ADMIN")
                    || user.getOrganization() == null
                    || !user.getOrganization().getId().equals(principal.getOrganizationId())) {
                throw new UnauthorizedActionException("You cannot modify this user");
            }
        }
        user.setFullName(request.fullName());
        user.setPhone(request.phone());
        if (request.status() != null) {
            if (!admin && request.status() != user.getStatus()) {
                throw new UnauthorizedActionException("Only platform administrators can change user status");
            }
            user.setStatus(request.status());
        }
        if (request.roles() != null && !request.roles().isEmpty()) {
            if (!admin && request.roles().contains(RoleName.PLATFORM_ADMIN)) {
                throw new UnauthorizedActionException("Only platform administrators can grant platform admin");
            }
            user.getRoles().clear();
            for (RoleName roleName : request.roles()) {
                user.getRoles().add(role(roleName));
            }
        }
        user = userRepository.save(user);
        auditService.record("USER_UPDATED", "User", user.getId(), "User updated: " + user.getEmail());
        return UserDtos.UserDto.from(user);
    }

    @Transactional
    public void resetPassword(Long userId, UserDtos.ResetPasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));
        UserPrincipal principal = currentUserService.require();
        boolean admin = principal.hasRole("PLATFORM_ADMIN");
        boolean sameOrg = user.getOrganization() != null
                && user.getOrganization().getId().equals(principal.getOrganizationId());
        if (!admin && !(principal.hasRole("ORG_ADMIN") && sameOrg)) {
            throw new UnauthorizedActionException("You cannot reset this user's password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        auditService.record("PASSWORD_RESET", "User", user.getId(),
                "Password reset for " + user.getEmail());
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDtos.UserDto> listUsers(String query, Pageable pageable) {
        UserPrincipal principal = currentUserService.require();
        String q = (query == null || query.isBlank()) ? "" : query.trim();
        var page = userRepository.search(q, pageable);
        if (principal.hasRole("PLATFORM_ADMIN")) {
            return PageResponse.from(page, UserDtos.UserDto::from);
        }
        Long orgId = principal.getOrganizationId();
        var filtered = page.getContent().stream()
                .filter(u -> u.getOrganization() != null
                        && u.getOrganization().getId().equals(orgId))
                .map(UserDtos.UserDto::from)
                .toList();
        return new PageResponse<>(filtered, page.getNumber(), page.getSize(),
                filtered.size(), page.getTotalPages(), page.isFirst(), page.isLast());
    }

    private void apply(Organization org, OrgDtos.CreateOrganizationRequest r) {
        org.setName(r.name().trim());
        org.setLegalName(r.legalName());
        org.setType(r.type());
        org.setRegistrationNumber(r.registrationNumber());
        org.setTaxId(r.taxId());
        org.setEmail(r.email());
        org.setPhone(r.phone());
        org.setAddressLine(r.addressLine());
        org.setCity(r.city());
        org.setCountry(r.country());
        org.setWebsite(r.website());
        org.setContactPerson(r.contactPerson());
        org.setDescription(r.description());
    }

    private Organization find(Long id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Organization", id));
    }

    private void requireManage(Organization org) {
        UserPrincipal principal = currentUserService.require();
        if (principal.hasRole("PLATFORM_ADMIN")) {
            return;
        }
        if (!principal.hasRole("ORG_ADMIN")
                || principal.getOrganizationId() == null
                || !principal.getOrganizationId().equals(org.getId())) {
            throw new UnauthorizedActionException("You cannot manage this organization");
        }
    }

    private Role role(RoleName name) {
        return roleRepository.findByName(name)
                .orElseGet(() -> roleRepository.save(new Role(name, name.name())));
    }
}
