package com.chainproof.service;

import com.chainproof.common.PageResponse;
import com.chainproof.common.exception.BusinessRuleException;
import com.chainproof.common.exception.ConflictException;
import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.domain.Organization;
import com.chainproof.domain.PurchaseOrder;
import com.chainproof.domain.RawMaterial;
import com.chainproof.domain.Supplier;
import com.chainproof.domain.User;
import com.chainproof.domain.enums.PurchaseOrderStatus;
import com.chainproof.domain.enums.SupplierStatus;
import com.chainproof.dto.SupplierDtos;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.repository.PurchaseOrderRepository;
import com.chainproof.repository.RawMaterialRepository;
import com.chainproof.repository.SupplierRepository;
import com.chainproof.repository.UserRepository;
import com.chainproof.security.CurrentUserService;
import com.chainproof.security.UserPrincipal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupplierService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final SupplierRepository supplierRepository;
    private final RawMaterialRepository rawMaterialRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final SecureRandom random = new SecureRandom();

    public SupplierService(SupplierRepository supplierRepository,
                           RawMaterialRepository rawMaterialRepository,
                           PurchaseOrderRepository purchaseOrderRepository,
                           OrganizationRepository organizationRepository,
                           UserRepository userRepository,
                           AuthorizationService authorizationService,
                           CurrentUserService currentUserService,
                           AuditService auditService) {
        this.supplierRepository = supplierRepository;
        this.rawMaterialRepository = rawMaterialRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.authorizationService = authorizationService;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    // ---- Suppliers ----

    @Transactional
    public SupplierDtos.SupplierDto createSupplier(SupplierDtos.CreateSupplierRequest request) {
        authorizationService.requireVerifiedOrganization();
        if (supplierRepository.existsByNameIgnoreCase(request.name())) {
            throw new ConflictException("A supplier with this name already exists");
        }
        Supplier supplier = new Supplier();
        supplier.setName(request.name().trim());
        if (request.organizationId() != null) {
            Organization organization = organizationRepository.findById(request.organizationId())
                    .orElseThrow(() -> ResourceNotFoundException.of(
                            "Organization", request.organizationId()));
            supplier.setOrganization(organization);
        }
        supplier.setContactEmail(request.contactEmail());
        supplier.setContactPhone(request.contactPhone());
        supplier.setMaterialCategory(request.materialCategory());
        supplier.setAddress(request.address());
        supplier.setStatus(SupplierStatus.PENDING);
        supplier = supplierRepository.save(supplier);
        auditService.record("SUPPLIER_CREATED", "Supplier", supplier.getId(),
                "Supplier created: " + supplier.getName());
        return SupplierDtos.SupplierDto.from(supplier);
    }

    @Transactional
    public SupplierDtos.SupplierDto verifySupplier(Long supplierId) {
        authorizationService.principal();
        currentUserService.requireAnyRole("PLATFORM_ADMIN");
        Supplier supplier = requireSupplier(supplierId);
        supplier.setStatus(SupplierStatus.VERIFIED);
        supplier.setVerifiedAt(Instant.now());
        supplier = supplierRepository.save(supplier);
        auditService.record("SUPPLIER_VERIFIED", "Supplier", supplier.getId(),
                "Supplier verified: " + supplier.getName());
        return SupplierDtos.SupplierDto.from(supplier);
    }

    @Transactional(readOnly = true)
    public PageResponse<SupplierDtos.SupplierDto> listSuppliers(SupplierStatus status, String query,
                                                                Pageable pageable) {
        String q = (query == null || query.isBlank()) ? "" : query.trim();
        return PageResponse.from(supplierRepository.search(status, q, pageable),
                SupplierDtos.SupplierDto::from);
    }

    @Transactional(readOnly = true)
    public SupplierDtos.SupplierDto getSupplier(Long id) {
        return SupplierDtos.SupplierDto.from(requireSupplier(id));
    }

    @Transactional(readOnly = true)
    public SupplierDtos.SupplierPerformanceDto performance(Long supplierId) {
        Supplier supplier = requireSupplier(supplierId);
        List<PurchaseOrder> orders = purchaseOrderRepository
                .findBySupplierIdOrderByCreatedAtDesc(supplierId);
        long received = orders.stream()
                .filter(o -> o.getStatus() == PurchaseOrderStatus.RECEIVED).count();
        long onTime = orders.stream()
                .filter(o -> o.getStatus() == PurchaseOrderStatus.RECEIVED
                        && o.getExpectedDate() != null
                        && (o.getReceivedDate() == null || !o.getReceivedDate().isAfter(o.getExpectedDate())))
                .count();
        double rate = received == 0 ? 0 : Math.round((onTime * 10000.0 / received)) / 100.0;
        return new SupplierDtos.SupplierPerformanceDto(
                supplier.getId(), supplier.getName(), orders.size(), received, onTime, rate,
                supplier.getStatus().name());
    }

    // ---- Raw materials ----

    @Transactional
    public SupplierDtos.RawMaterialDto createRawMaterial(SupplierDtos.CreateRawMaterialRequest request) {
        authorizationService.requireVerifiedOrganization();
        String code = request.code() != null && !request.code().isBlank()
                ? request.code().trim().toUpperCase(Locale.ROOT)
                : generateMaterialCode();
        if (rawMaterialRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("A raw material with this code already exists");
        }
        RawMaterial material = new RawMaterial();
        material.setCode(code);
        material.setName(request.name().trim());
        material.setDescription(request.description());
        material.setOriginCountry(request.originCountry());
        material.setOriginRegion(request.originRegion());
        if (request.supplierId() != null) {
            material.setSupplier(requireSupplier(request.supplierId()));
        }
        material.setUnit(request.unit());
        material.setHazardClass(request.hazardClass());
        material.setSpecifications(request.specifications());
        material.setCreatedBy(currentUser());
        material = rawMaterialRepository.save(material);
        auditService.record("RAW_MATERIAL_CREATED", "RawMaterial", material.getCode(),
                "Raw material created: " + material.getName());
        return SupplierDtos.RawMaterialDto.from(material);
    }

    @Transactional(readOnly = true)
    public List<SupplierDtos.RawMaterialDto> listRawMaterials(Long supplierId) {
        List<RawMaterial> materials = supplierId != null
                ? rawMaterialRepository.findBySupplierId(supplierId)
                : rawMaterialRepository.findAll();
        return materials.stream().map(SupplierDtos.RawMaterialDto::from).toList();
    }

    // ---- Purchase orders ----

    @Transactional
    public SupplierDtos.PurchaseOrderDto createPurchaseOrder(SupplierDtos.CreatePurchaseOrderRequest request) {
        authorizationService.requireVerifiedOrganization();
        if (request.supplierId() == null) {
            throw new BusinessRuleException("A supplier is required");
        }
        Supplier supplier = requireSupplier(request.supplierId());
        UserPrincipal principal = authorizationService.principal();

        Organization buyer;
        if (request.buyerOrganizationId() != null) {
            buyer = organizationRepository.findById(request.buyerOrganizationId())
                    .orElseThrow(() -> ResourceNotFoundException.of(
                            "Organization", request.buyerOrganizationId()));
            if (!authorizationService.isPlatformAdmin()
                    && !buyer.getId().equals(principal.getOrganizationId())) {
                throw new BusinessRuleException("You can only create purchase orders for your organization");
            }
        } else {
            buyer = authorizationService.requireActorOrganization();
        }

        String poNumber = request.poNumber() != null && !request.poNumber().isBlank()
                ? request.poNumber().trim().toUpperCase(Locale.ROOT)
                : generatePoNumber();
        if (purchaseOrderRepository.existsByPoNumberIgnoreCase(poNumber)) {
            throw new ConflictException("A purchase order with this number already exists");
        }

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber(poNumber);
        po.setSupplier(supplier);
        po.setBuyerOrganization(buyer);
        po.setStatus(PurchaseOrderStatus.DRAFT);
        po.setOrderDate(request.orderDate() != null ? request.orderDate() : LocalDate.now());
        po.setExpectedDate(request.expectedDate());
        po.setTotalAmount(request.totalAmount());
        po.setCurrency(request.currency() != null ? request.currency() : "USD");
        if (request.materialId() != null) {
            po.setMaterial(rawMaterialRepository.findById(request.materialId())
                    .orElseThrow(() -> ResourceNotFoundException.of(
                            "Raw material", request.materialId())));
        }
        po.setQuantity(request.quantity());
        po.setNotes(request.notes());
        po.setCreatedBy(currentUser());
        po = purchaseOrderRepository.save(po);
        auditService.record("PURCHASE_ORDER_CREATED", "PurchaseOrder", po.getPoNumber(),
                "Purchase order created for " + supplier.getName());
        return SupplierDtos.PurchaseOrderDto.from(po);
    }

    @Transactional
    public SupplierDtos.PurchaseOrderDto updatePurchaseOrderStatus(
            String poNumber, SupplierDtos.UpdatePurchaseOrderStatusRequest request) {
        PurchaseOrder po = purchaseOrderRepository.findByPoNumberIgnoreCase(poNumber)
                .orElseThrow(() -> ResourceNotFoundException.of("Purchase order", poNumber));
        UserPrincipal principal = authorizationService.principal();
        boolean admin = authorizationService.isPlatformAdmin();
        boolean sameBuyer = po.getBuyerOrganization() != null && po.getBuyerOrganization().getId()
                .equals(principal.getOrganizationId());
        if (!admin && !sameBuyer) {
            throw new com.chainproof.common.exception.UnauthorizedActionException(
                    "You cannot modify this purchase order");
        }
        validatePoTransition(po.getStatus(), request.status());
        po.setStatus(request.status());
        if (request.status() == PurchaseOrderStatus.RECEIVED) {
            po.setReceivedDate(request.receivedDate() != null
                    ? request.receivedDate() : LocalDate.now());
        }
        po = purchaseOrderRepository.save(po);
        auditService.record("PURCHASE_ORDER_STATUS_UPDATED", "PurchaseOrder", po.getPoNumber(),
                "Purchase order status changed to " + po.getStatus());
        return SupplierDtos.PurchaseOrderDto.from(po);
    }

    @Transactional(readOnly = true)
    public List<SupplierDtos.PurchaseOrderDto> listPurchaseOrders() {
        UserPrincipal principal = authorizationService.principal();
        List<PurchaseOrder> orders = authorizationService.isPlatformAdmin()
                ? purchaseOrderRepository.findAll()
                : purchaseOrderRepository.findByBuyerOrganizationIdOrderByCreatedAtDesc(
                        principal.getOrganizationId());
        return orders.stream().map(SupplierDtos.PurchaseOrderDto::from).toList();
    }

    private void validatePoTransition(PurchaseOrderStatus current, PurchaseOrderStatus next) {
        if (current == next) {
            return;
        }
        boolean allowed = switch (current) {
            case DRAFT -> next == PurchaseOrderStatus.ISSUED
                    || next == PurchaseOrderStatus.CANCELLED;
            case ISSUED -> next == PurchaseOrderStatus.ACKNOWLEDGED
                    || next == PurchaseOrderStatus.RECEIVED
                    || next == PurchaseOrderStatus.CANCELLED;
            case ACKNOWLEDGED -> next == PurchaseOrderStatus.PARTIALLY_RECEIVED
                    || next == PurchaseOrderStatus.RECEIVED
                    || next == PurchaseOrderStatus.CANCELLED;
            case PARTIALLY_RECEIVED -> next == PurchaseOrderStatus.RECEIVED
                    || next == PurchaseOrderStatus.CANCELLED;
            case RECEIVED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new BusinessRuleException(
                    "Invalid purchase order transition from " + current + " to " + next);
        }
    }

    private Supplier requireSupplier(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Supplier", id));
    }

    private String generateMaterialCode() {
        return "RM-" + randomToken(8);
    }

    private String generatePoNumber() {
        return "PO-" + LocalDate.now().toString().replace("-", "") + "-" + randomToken(4);
    }

    private String randomToken(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    private User currentUser() {
        return currentUserService.optional()
                .map(UserPrincipal::getId)
                .flatMap(userRepository::findById)
                .orElse(null);
    }
}
