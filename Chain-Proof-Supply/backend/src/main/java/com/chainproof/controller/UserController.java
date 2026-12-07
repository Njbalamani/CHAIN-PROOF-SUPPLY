package com.chainproof.controller;

import com.chainproof.common.PageResponse;
import com.chainproof.dto.UserDtos;
import com.chainproof.service.OrganizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@RequestMapping("/api/users")
@Tag(name = "Users")
public class UserController {

    private final OrganizationService organizationService;

    public UserController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping
    @Operation(summary = "List users (platform admins see all; others see their organization)")
    public PageResponse<UserDtos.UserDto> list(
            @RequestParam(required = false, name = "q") String query,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return organizationService.listUsers(query, pageable);
    }

    @PostMapping
    @Operation(summary = "Create a user")
    public ResponseEntity<UserDtos.UserDto> create(
            @Valid @RequestBody UserDtos.CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(organizationService.createUser(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a user")
    public UserDtos.UserDto update(@PathVariable Long id,
                                   @Valid @RequestBody UserDtos.UpdateUserRequest request) {
        return organizationService.updateUser(id, request);
    }

    @PostMapping("/{id}/reset-password")
    @Operation(summary = "Reset a user's password")
    public ResponseEntity<Void> resetPassword(@PathVariable Long id,
                                              @Valid @RequestBody UserDtos.ResetPasswordRequest request) {
        organizationService.resetPassword(id, request);
        return ResponseEntity.noContent().build();
    }
}
