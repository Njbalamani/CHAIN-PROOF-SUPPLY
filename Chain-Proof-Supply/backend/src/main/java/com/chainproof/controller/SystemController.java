package com.chainproof.controller;

import com.chainproof.dto.BlockchainDtos;
import com.chainproof.dto.SystemDtos;
import com.chainproof.service.SystemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/system")
@Tag(name = "System")
public class SystemController {

    private final SystemService systemService;

    public SystemController(SystemService systemService) {
        this.systemService = systemService;
    }

    @GetMapping("/info")
    @Operation(summary = "Get runtime system information")
    public SystemDtos.SystemInfoDto info() {
        return systemService.info();
    }

    @GetMapping("/integrity")
    @PreAuthorize("hasAnyRole('PLATFORM_ADMIN','AUDITOR')")
    @Operation(summary = "Verify blockchain ledger integrity")
    public BlockchainDtos.ChainIntegrityDto integrity() {
        return systemService.integrity();
    }
}
