package com.chainproof.controller;

import com.chainproof.common.PageResponse;
import com.chainproof.domain.enums.ProductStatus;
import com.chainproof.dto.ProductDtos;
import com.chainproof.service.ProductService;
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
@RequestMapping("/api/products")
@Tag(name = "Products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    public record RecallRequest(String reason) {
    }

    @GetMapping
    @Operation(summary = "List products with optional filters")
    public PageResponse<ProductDtos.ProductDto> list(
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) Long manufacturerId,
            @RequestParam(required = false) Long custodianId,
            @RequestParam(required = false, name = "q") String query,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return productService.listProducts(status, manufacturerId, custodianId, query, pageable);
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Get a product by public id")
    public ProductDtos.ProductDto get(@PathVariable String publicId) {
        return productService.getProduct(publicId);
    }

    @GetMapping("/{publicId}/detail")
    @Operation(summary = "Get a product with batches, serials, timeline and QR codes")
    public ProductDtos.ProductDetailDto detail(@PathVariable String publicId) {
        return productService.getProductDetail(publicId);
    }

    @PostMapping
    @Operation(summary = "Register a new product (creates genesis blockchain transaction)")
    public ResponseEntity<ProductDtos.ProductDto> create(
            @Valid @RequestBody ProductDtos.CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.createProduct(request));
    }

    @PutMapping("/{publicId}")
    @Operation(summary = "Update a product")
    public ProductDtos.ProductDto update(@PathVariable String publicId,
                                         @Valid @RequestBody ProductDtos.UpdateProductRequest request) {
        return productService.updateProduct(publicId, request);
    }

    @PostMapping("/{publicId}/recall")
    @Operation(summary = "Recall a product")
    public ProductDtos.ProductDto recall(@PathVariable String publicId,
                                         @RequestBody(required = false) RecallRequest request) {
        String reason = request != null && request.reason() != null && !request.reason().isBlank()
                ? request.reason() : "Product recalled";
        return productService.recall(publicId, reason);
    }

    @GetMapping("/{publicId}/batches")
    @Operation(summary = "List batches for a product")
    public List<ProductDtos.BatchDto> batches(@PathVariable String publicId) {
        return productService.listBatches(publicId);
    }

    @PostMapping("/{publicId}/batches")
    @Operation(summary = "Create a production batch")
    public ResponseEntity<ProductDtos.BatchDto> createBatch(
            @PathVariable String publicId,
            @Valid @RequestBody ProductDtos.CreateBatchRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.createBatch(publicId, request));
    }

    @GetMapping("/{publicId}/serials")
    @Operation(summary = "List serial numbers for a product")
    public List<ProductDtos.SerialDto> serials(@PathVariable String publicId) {
        return productService.listSerials(publicId);
    }

    @PostMapping("/{publicId}/serials")
    @Operation(summary = "Assign serial numbers to a product")
    public ResponseEntity<List<ProductDtos.SerialDto>> assignSerials(
            @PathVariable String publicId,
            @Valid @RequestBody ProductDtos.AssignSerialRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.assignSerials(publicId, request));
    }
}
