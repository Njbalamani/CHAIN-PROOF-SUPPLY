package com.chainproof.service;

import com.chainproof.blockchain.BlockchainService;
import com.chainproof.common.PageResponse;
import com.chainproof.common.exception.BusinessRuleException;
import com.chainproof.common.exception.ConflictException;
import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.domain.Organization;
import com.chainproof.domain.Product;
import com.chainproof.domain.ProductBatch;
import com.chainproof.domain.ProductCategory;
import com.chainproof.domain.ProductSerialNumber;
import com.chainproof.domain.User;
import com.chainproof.domain.enums.BlockchainTxType;
import com.chainproof.domain.enums.ProductStatus;
import com.chainproof.dto.ProductDtos;
import com.chainproof.dto.SupplyChainDtos;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.repository.ProductBatchRepository;
import com.chainproof.repository.ProductCategoryRepository;
import com.chainproof.repository.ProductRepository;
import com.chainproof.repository.ProductSerialNumberRepository;
import com.chainproof.repository.QRIdentifierRepository;
import com.chainproof.repository.SupplyChainEventRepository;
import com.chainproof.repository.UserRepository;
import com.chainproof.security.CurrentUserService;
import com.chainproof.security.UserPrincipal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final ProductBatchRepository batchRepository;
    private final ProductSerialNumberRepository serialRepository;
    private final SupplyChainEventRepository eventRepository;
    private final QRIdentifierRepository qrRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final QrService qrService;
    private final BlockchainService blockchainService;
    private final FraudDetectionService fraudDetectionService;
    private final AuthorizationService authorizationService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final SecureRandom random = new SecureRandom();

    public ProductService(ProductRepository productRepository,
                          ProductCategoryRepository categoryRepository,
                          ProductBatchRepository batchRepository,
                          ProductSerialNumberRepository serialRepository,
                          SupplyChainEventRepository eventRepository,
                          QRIdentifierRepository qrRepository,
                          OrganizationRepository organizationRepository,
                          UserRepository userRepository,
                          QrService qrService,
                          BlockchainService blockchainService,
                          FraudDetectionService fraudDetectionService,
                          AuthorizationService authorizationService,
                          CurrentUserService currentUserService,
                          AuditService auditService) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.batchRepository = batchRepository;
        this.serialRepository = serialRepository;
        this.eventRepository = eventRepository;
        this.qrRepository = qrRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.qrService = qrService;
        this.blockchainService = blockchainService;
        this.fraudDetectionService = fraudDetectionService;
        this.authorizationService = authorizationService;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    // ---- Categories ----

    @Transactional
    public ProductDtos.CategoryDto createCategory(ProductDtos.CreateCategoryRequest request) {
        authorizationService.principal();
        currentUserService.requireAnyRole("PLATFORM_ADMIN", "ORG_ADMIN", "SUPPLY_CHAIN_OPERATOR");
        if (categoryRepository.existsByNameIgnoreCase(request.name())) {
            throw new ConflictException("A category with this name already exists");
        }
        ProductCategory category = new ProductCategory();
        category.setName(request.name().trim());
        category.setDescription(request.description());
        if (request.parentId() != null) {
            category.setParent(categoryRepository.findById(request.parentId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Category", request.parentId())));
        }
        category = categoryRepository.save(category);
        return ProductDtos.CategoryDto.from(category);
    }

    @Transactional(readOnly = true)
    public List<ProductDtos.CategoryDto> listCategories() {
        return categoryRepository.findAll().stream()
                .map(ProductDtos.CategoryDto::from)
                .toList();
    }

    // ---- Products ----

    @Transactional
    public ProductDtos.ProductDto createProduct(ProductDtos.CreateProductRequest request) {
        authorizationService.requireVerifiedOrganization();
        UserPrincipal principal = authorizationService.principal();

        Organization manufacturer;
        if (request.manufacturerId() != null) {
            manufacturer = organizationRepository.findById(request.manufacturerId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Organization", request.manufacturerId()));
            if (!principal.hasRole("PLATFORM_ADMIN") && !manufacturer.getId().equals(principal.getOrganizationId())) {
                throw new BusinessRuleException("You can only register products for your own organization");
            }
        } else {
            manufacturer = authorizationService.requireActorOrganization();
        }

        String sku = request.sku() != null && !request.sku().isBlank()
                ? request.sku().trim().toUpperCase(Locale.ROOT)
                : generateUniqueSku();
        if (productRepository.existsBySkuIgnoreCase(sku)) {
            throw new ConflictException("A product with this SKU already exists");
        }

        Product product = new Product();
        product.setPublicId(UUID.randomUUID().toString());
        product.setSku(sku);
        product.setName(request.name().trim());
        product.setDescription(request.description());
        if (request.categoryId() != null) {
            product.setCategory(categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Category", request.categoryId())));
        }
        product.setManufacturer(manufacturer);
        product.setCurrentCustodian(manufacturer);
        product.setStatus(ProductStatus.REGISTERED);
        product.setUnitOfMeasure(request.unitOfMeasure());
        product.setSpecifications(request.specifications());
        product.setOriginLocation(request.originLocation());
        product.setImageUrl(request.imageUrl());
        product.setExpirationApplicable(request.expirationApplicable());
        product.setDefaultShelfLifeDays(request.defaultShelfLifeDays());
        product.setRegisteredAt(Instant.now());
        product.setCreatedBy(currentUser());
        product = productRepository.save(product);

        Map<String, Object> payload = new HashMap<>();
        payload.put("action", "PRODUCT_REGISTERED");
        payload.put("productId", product.getPublicId());
        payload.put("sku", product.getSku());
        payload.put("name", product.getName());
        payload.put("manufacturerId", manufacturer.getId());
        payload.put("manufacturerName", manufacturer.getName());
        payload.put("registeredAt", product.getRegisteredAt().toString());
        blockchainService.record(BlockchainTxType.REGISTER_PRODUCT,
                product.getPublicId(), null, payload);

        // Automatically issue a product-level QR identifier.
        qrService.generate(product.getPublicId(), new ProductDtos.GenerateQrRequest(null, null));

        auditService.record("PRODUCT_REGISTERED", "Product", product.getPublicId(),
                "Product registered: " + product.getName() + " (" + product.getSku() + ")");
        return ProductDtos.ProductDto.from(product);
    }

    @Transactional
    public ProductDtos.ProductDto updateProduct(String publicId, ProductDtos.UpdateProductRequest request) {
        Product product = requireProduct(publicId);
        authorizationService.requireProductManage(product);
        product.setName(request.name().trim());
        product.setDescription(request.description());
        if (request.categoryId() != null) {
            product.setCategory(categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Category", request.categoryId())));
        }
        product.setUnitOfMeasure(request.unitOfMeasure());
        product.setSpecifications(request.specifications());
        product.setOriginLocation(request.originLocation());
        product.setImageUrl(request.imageUrl());
        product.setExpirationApplicable(request.expirationApplicable());
        product.setDefaultShelfLifeDays(request.defaultShelfLifeDays());
        product = productRepository.save(product);
        auditService.record("PRODUCT_UPDATED", "Product", product.getPublicId(),
                "Product updated: " + product.getName());
        return ProductDtos.ProductDto.from(product);
    }

    @Transactional(readOnly = true)
    public ProductDtos.ProductDto getProduct(String publicId) {
        return ProductDtos.ProductDto.from(requireProduct(publicId));
    }

    @Transactional(readOnly = true)
    public ProductDtos.ProductDetailDto getProductDetail(String publicId) {
        Product product = requireProduct(publicId);
        List<ProductDtos.BatchDto> batches = batchRepository
                .findByProductIdOrderByCreatedAtDesc(product.getId())
                .stream().map(ProductDtos.BatchDto::from).toList();
        List<ProductDtos.SerialDto> serials = serialRepository
                .findByProductIdOrderByAssignedAtAsc(product.getId())
                .stream().map(ProductDtos.SerialDto::from).toList();
        List<SupplyChainDtos.SupplyChainEventDto> timeline = eventRepository
                .findByProductIdOrderBySequenceNumberAsc(product.getId())
                .stream().map(SupplyChainDtos.SupplyChainEventDto::from).toList();
        List<ProductDtos.QrDto> qrCodes = qrRepository
                .findByProductIdOrderByCreatedAtDesc(product.getId())
                .stream().map(ProductDtos.QrDto::from).toList();
        return new ProductDtos.ProductDetailDto(
                ProductDtos.ProductDto.from(product), batches, serials, timeline, qrCodes);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductDtos.ProductDto> listProducts(ProductStatus status, Long manufacturerId,
                                                             Long custodianId, String query,
                                                             Pageable pageable) {
        String q = (query == null || query.isBlank()) ? "" : query.trim();
        return PageResponse.from(
                productRepository.search(status, manufacturerId, custodianId, q, pageable),
                ProductDtos.ProductDto::from);
    }

    @Transactional
    public ProductDtos.ProductDto recall(String publicId, String reason) {
        Product product = requireProduct(publicId);
        authorizationService.requireProductManage(product);
        product.setStatus(ProductStatus.RECALLED);
        product = productRepository.save(product);
        fraudDetectionService.scanProduct(product);
        auditService.record("PRODUCT_RECALLED", "Product", product.getPublicId(),
                "Product recalled: " + product.getName() + (reason != null ? " - " + reason : ""));
        return ProductDtos.ProductDto.from(product);
    }

    // ---- Batches ----

    @Transactional
    public ProductDtos.BatchDto createBatch(String productPublicId, ProductDtos.CreateBatchRequest request) {
        authorizationService.requireVerifiedOrganization();
        Product product = requireProduct(productPublicId);
        authorizationService.requireProductManage(product);

        if (request.expiryDate() != null && request.productionDate() != null
                && request.expiryDate().isBefore(request.productionDate())) {
            throw new BusinessRuleException("Expiry date cannot be before the production date");
        }

        String batchCode = request.batchCode() != null && !request.batchCode().isBlank()
                ? request.batchCode().trim().toUpperCase(Locale.ROOT)
                : generateUniqueBatchCode(product);
        if (batchRepository.existsByBatchCode(batchCode)) {
            throw new ConflictException("A batch with this code already exists");
        }

        ProductBatch batch = new ProductBatch();
        batch.setBatchCode(batchCode);
        batch.setProduct(product);
        batch.setManufacturer(product.getManufacturer());
        batch.setProductionDate(request.productionDate());
        batch.setExpiryDate(request.expiryDate());
        batch.setQuantity(request.quantity());
        batch.setRemainingQuantity(request.quantity());
        batch.setNotes(request.notes());
        batch.setCreatedBy(currentUser());
        batch = batchRepository.save(batch);

        auditService.record("BATCH_CREATED", "ProductBatch", batch.getBatchCode(),
                "Batch created for product " + product.getPublicId());
        return ProductDtos.BatchDto.from(batch);
    }

    @Transactional(readOnly = true)
    public List<ProductDtos.BatchDto> listBatches(String productPublicId) {
        Product product = requireProduct(productPublicId);
        return batchRepository.findByProductIdOrderByCreatedAtDesc(product.getId())
                .stream().map(ProductDtos.BatchDto::from).toList();
    }

    // ---- Serial numbers ----

    @Transactional
    public List<ProductDtos.SerialDto> assignSerials(String productPublicId,
                                                     ProductDtos.AssignSerialRequest request) {
        authorizationService.requireVerifiedOrganization();
        Product product = requireProduct(productPublicId);
        authorizationService.requireProductManage(product);

        ProductBatch batch = null;
        if (request.batchId() != null) {
            batch = batchRepository.findById(request.batchId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Batch", request.batchId()));
            if (!batch.getProduct().getId().equals(product.getId())) {
                throw new BusinessRuleException("Batch does not belong to this product");
            }
        }

        String prefix = request.prefix() != null && !request.prefix().isBlank()
                ? request.prefix().trim().toUpperCase(Locale.ROOT)
                : product.getSku();

        List<ProductDtos.SerialDto> result = new ArrayList<>();
        for (int i = 0; i < request.count(); i++) {
            ProductSerialNumber serial = new ProductSerialNumber();
            serial.setSerialNumber(generateUniqueSerial(prefix));
            serial.setProduct(product);
            serial.setBatch(batch);
            serial.setAssignedAt(Instant.now());
            serial = serialRepository.save(serial);
            result.add(ProductDtos.SerialDto.from(serial));
        }
        auditService.record("SERIALS_ASSIGNED", "Product", product.getPublicId(),
                request.count() + " serial numbers assigned");
        return result;
    }

    @Transactional(readOnly = true)
    public List<ProductDtos.SerialDto> listSerials(String productPublicId) {
        Product product = requireProduct(productPublicId);
        return serialRepository.findByProductIdOrderByAssignedAtAsc(product.getId())
                .stream().map(ProductDtos.SerialDto::from).toList();
    }

    // ---- Helpers ----

    public Product requireProduct(String publicId) {
        return productRepository.findByPublicId(publicId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", publicId));
    }

    private User currentUser() {
        return currentUserService.optional()
                .map(UserPrincipal::getId)
                .flatMap(userRepository::findById)
                .orElse(null);
    }

    private String generateUniqueSku() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String sku = "SKU-" + randomToken(8);
            if (!productRepository.existsBySkuIgnoreCase(sku)) {
                return sku;
            }
        }
        throw new IllegalStateException("Unable to allocate a unique SKU");
    }

    private String generateUniqueBatchCode(Product product) {
        String base = product.getSku();
        LocalDate now = LocalDate.now();
        for (int attempt = 0; attempt < 20; attempt++) {
            String code = base + "-B" + now.toString().replace("-", "")
                    + "-" + randomToken(4);
            if (!batchRepository.existsByBatchCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Unable to allocate a unique batch code");
    }

    private String generateUniqueSerial(String prefix) {
        for (int attempt = 0; attempt < 20; attempt++) {
            String serial = prefix + "-" + randomToken(10);
            if (!serialRepository.existsBySerialNumber(serial)) {
                return serial;
            }
        }
        throw new IllegalStateException("Unable to allocate a unique serial number");
    }

    private String randomToken(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

}
