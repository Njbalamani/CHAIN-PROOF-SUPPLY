package com.chainproof.controller;

import com.chainproof.common.PageResponse;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.OrgType;
import com.chainproof.dto.OrgDtos;
import com.chainproof.service.OrganizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organizations")
@Tag(name = "Organizations")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping
    @Operation(summary = "List organizations with optional filters")
    public PageResponse<OrgDtos.OrganizationDto> list(
            @RequestParam(required = false) OrgStatus status,
            @RequestParam(required = false) OrgType type,
            @RequestParam(required = false, name = "q") String query,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return organizationService.list(status, type, query, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an organization by id")
    public OrgDtos.OrganizationDto get(@PathVariable Long id) {
        return organizationService.get(id);
    }

    @PostMapping
    @Operation(summary = "Create an organization (platform administrator)")
    public ResponseEntity<OrgDtos.OrganizationDto> create(
            @Valid @RequestBody OrgDtos.CreateOrganizationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(organizationService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an organization")
    public OrgDtos.OrganizationDto update(@PathVariable Long id,
                                          @Valid @RequestBody OrgDtos.UpdateOrganizationRequest request) {
        return organizationService.update(id, request);
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Suspend an organization (platform administrator)")
    public OrgDtos.OrganizationDto suspend(@PathVariable Long id) {
        return organizationService.suspend(id);
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Reactivate a verified organization (platform administrator)")
    public OrgDtos.OrganizationDto reactivate(@PathVariable Long id) {
        return organizationService.reactivate(id);
    }

    @PostMapping("/{id}/verifications")
    @Operation(summary = "Submit an organization for verification")
    public ResponseEntity<OrgDtos.OrganizationVerificationDto> submitVerification(
            @PathVariable Long id,
            @Valid @RequestBody OrgDtos.SubmitVerificationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(organizationService.submitVerification(id, request));
    }

    @GetMapping("/{id}/verifications")
    @Operation(summary = "List verification requests for an organization")
    public List<OrgDtos.OrganizationVerificationDto> verifications(@PathVariable Long id) {
        return organizationService.verificationsForOrganization(id);
    }
}
