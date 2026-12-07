package com.chainproof.service;

import com.chainproof.common.exception.BusinessRuleException;
import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.common.exception.UnauthorizedActionException;
import com.chainproof.domain.Organization;
import com.chainproof.domain.Product;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.security.CurrentUserService;
import com.chainproof.security.UserPrincipal;
import org.springframework.stereotype.Service;

@Service
public class AuthorizationService {

    private final CurrentUserService currentUserService;
    private final OrganizationRepository organizationRepository;

    public AuthorizationService(CurrentUserService currentUserService,
                                OrganizationRepository organizationRepository) {
        this.currentUserService = currentUserService;
        this.organizationRepository = organizationRepository;
    }

    public UserPrincipal principal() {
        return currentUserService.require();
    }

    public boolean isPlatformAdmin() {
        return principal().hasRole("PLATFORM_ADMIN");
    }

    /**
     * Supply chain write operations require the acting organization to be verified.
     * Platform administrators are exempt.
     */
    public void requireVerifiedOrganization() {
        UserPrincipal principal = principal();
        if (principal.hasRole("PLATFORM_ADMIN")) {
            return;
        }
        Long orgId = principal.getOrganizationId();
        if (orgId == null) {
            throw new UnauthorizedActionException("A user must belong to an organization");
        }
        Organization org = organizationRepository.findById(orgId)
                .orElseThrow(() -> ResourceNotFoundException.of("Organization", orgId));
        if (org.getStatus() != OrgStatus.VERIFIED) {
            throw new BusinessRuleException(
                    "Your organization must be verified before performing supply chain operations");
        }
    }

    public Organization requireActorOrganization() {
        Long orgId = principal().getOrganizationId();
        if (orgId == null) {
            throw new UnauthorizedActionException("A user must belong to an organization");
        }
        return organizationRepository.findById(orgId)
                .orElseThrow(() -> ResourceNotFoundException.of("Organization", orgId));
    }

    public boolean canManageProduct(Product product) {
        UserPrincipal principal = principal();
        if (principal.hasRole("PLATFORM_ADMIN")) {
            return true;
        }
        Long orgId = principal.getOrganizationId();
        if (orgId == null) {
            return false;
        }
        return (product.getManufacturer() != null && orgId.equals(product.getManufacturer().getId()))
                || (product.getCurrentCustodian() != null
                    && orgId.equals(product.getCurrentCustodian().getId()));
    }

    public void requireProductManage(Product product) {
        if (!canManageProduct(product)) {
            throw new UnauthorizedActionException("You are not permitted to manage this product");
        }
    }
}
