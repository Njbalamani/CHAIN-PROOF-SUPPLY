package com.chainproof.controller;

import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.dto.OrgDtos;
import com.chainproof.service.OrganizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organization-verifications")
@Tag(name = "Organization Verification")
public class VerificationController {

    private final OrganizationService organizationService;

    public VerificationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping
    @Operation(summary = "List organization verification requests by status")
    public List<OrgDtos.OrganizationVerificationDto> list(
            @RequestParam(required = false) OrgStatus status) {
        return organizationService.verifications(status);
    }

    @PostMapping("/{id}/decision")
    @Operation(summary = "Approve or reject an organization verification (platform administrator)")
    public OrgDtos.OrganizationVerificationDto decide(
            @PathVariable Long id,
            @Valid @RequestBody OrgDtos.VerificationDecisionRequest request) {
        return organizationService.decideVerification(id, request);
    }
}
