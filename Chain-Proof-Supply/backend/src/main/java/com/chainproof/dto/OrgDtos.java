package com.chainproof.dto;

import com.chainproof.domain.Organization;
import com.chainproof.domain.OrganizationVerification;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.OrgType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class OrgDtos {

    private OrgDtos() {
    }

    public record CreateOrganizationRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 250) String legalName,
            @NotNull OrgType type,
            @Size(max = 100) String registrationNumber,
            @Size(max = 100) String taxId,
            @Email @Size(max = 200) String email,
            @Size(max = 50) String phone,
            @Size(max = 300) String addressLine,
            @Size(max = 120) String city,
            @Size(max = 120) String country,
            @Size(max = 250) String website,
            @Size(max = 200) String contactPerson,
            @Size(max = 1000) String description
    ) {
    }

    public record UpdateOrganizationRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 250) String legalName,
            @Size(max = 100) String registrationNumber,
            @Size(max = 100) String taxId,
            @Email @Size(max = 200) String email,
            @Size(max = 50) String phone,
            @Size(max = 300) String addressLine,
            @Size(max = 120) String city,
            @Size(max = 120) String country,
            @Size(max = 250) String website,
            @Size(max = 200) String contactPerson,
            @Size(max = 1000) String description
    ) {
    }

    public record OrganizationDto(
            Long id,
            String name,
            String legalName,
            OrgType type,
            OrgStatus status,
            String registrationNumber,
            String taxId,
            String email,
            String phone,
            String addressLine,
            String city,
            String country,
            String website,
            String contactPerson,
            String description,
            Instant verifiedAt,
            String verifiedBy,
            Instant createdAt
    ) {
        public static OrganizationDto from(Organization org) {
            return new OrganizationDto(
                    org.getId(),
                    org.getName(),
                    org.getLegalName(),
                    org.getType(),
                    org.getStatus(),
                    org.getRegistrationNumber(),
                    org.getTaxId(),
                    org.getEmail(),
                    org.getPhone(),
                    org.getAddressLine(),
                    org.getCity(),
                    org.getCountry(),
                    org.getWebsite(),
                    org.getContactPerson(),
                    org.getDescription(),
                    org.getVerifiedAt(),
                    org.getVerifiedBy(),
                    org.getCreatedAt()
            );
        }
    }

    public record SubmitVerificationRequest(
            @Size(max = 500) String documentsReference,
            @Size(max = 2000) String notes
    ) {
    }

    public record VerificationDecisionRequest(
            @NotNull Boolean approved,
            @Size(max = 2000) String notes
    ) {
    }

    public record OrganizationVerificationDto(
            Long id,
            Long organizationId,
            String organizationName,
            OrgStatus status,
            String documentsReference,
            String notes,
            String requestedBy,
            String reviewer,
            Instant submittedAt,
            Instant decidedAt
    ) {
        public static OrganizationVerificationDto from(OrganizationVerification v) {
            return new OrganizationVerificationDto(
                    v.getId(),
                    v.getOrganization().getId(),
                    v.getOrganization().getName(),
                    v.getStatus(),
                    v.getDocumentsReference(),
                    v.getNotes(),
                    v.getRequestedBy() != null ? v.getRequestedBy().getEmail() : null,
                    v.getReviewer() != null ? v.getReviewer().getEmail() : null,
                    v.getSubmittedAt(),
                    v.getDecidedAt()
            );
        }
    }
}
