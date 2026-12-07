package com.chainproof.controller;

import com.chainproof.common.PageResponse;
import com.chainproof.dto.ProductDtos;
import com.chainproof.dto.VerificationDtos;
import com.chainproof.service.QrService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "QR Verification")
public class QrController {

    private final QrService qrService;

    public QrController(QrService qrService) {
        this.qrService = qrService;
    }

    @GetMapping("/products/{publicId}/qr")
    @Operation(summary = "List QR codes for a product")
    public List<ProductDtos.QrDto> list(@PathVariable String publicId) {
        return qrService.listForProduct(publicId);
    }

    @PostMapping("/products/{publicId}/qr")
    @Operation(summary = "Generate a QR code for a product, batch or serial")
    public ResponseEntity<ProductDtos.QrDto> generate(
            @PathVariable String publicId,
            @RequestBody(required = false) ProductDtos.GenerateQrRequest request) {
        ProductDtos.GenerateQrRequest effective = request != null
                ? request : new ProductDtos.GenerateQrRequest(null, null);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(qrService.generate(publicId, effective));
    }

    @GetMapping("/public/verify/{code}")
    @Operation(summary = "Publicly verify a product by QR code (no authentication required)")
    public VerificationDtos.PublicVerificationResponse verify(
            @PathVariable String code,
            HttpServletRequest request) {
        return qrService.verifyPublic(code, clientIp(request), request.getHeader(HttpHeaders.USER_AGENT));
    }

    @GetMapping("/verifications/activity")
    @Operation(summary = "List recent public verification activity")
    public PageResponse<VerificationDtos.VerificationActivityDto> activity(
            @PageableDefault(size = 20, sort = "verifiedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.from(qrService.verificationActivity(pageable));
    }

    @GetMapping("/verifications/stats")
    @Operation(summary = "Get public verification statistics")
    public VerificationDtos.VerificationStatsDto stats() {
        return qrService.verificationStats();
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
