package com.chainproof.config;

import com.chainproof.domain.Organization;
import com.chainproof.domain.OrganizationVerification;
import com.chainproof.domain.Product;
import com.chainproof.domain.ProductBatch;
import com.chainproof.domain.ProductCategory;
import com.chainproof.domain.PurchaseOrder;
import com.chainproof.domain.RawMaterial;
import com.chainproof.domain.Role;
import com.chainproof.domain.Supplier;
import com.chainproof.domain.User;
import com.chainproof.domain.enums.LifecycleStage;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.OrgType;
import com.chainproof.domain.enums.PurchaseOrderStatus;
import com.chainproof.domain.enums.RoleName;
import com.chainproof.domain.enums.SupplierStatus;
import com.chainproof.domain.enums.UserStatus;
import com.chainproof.dto.ProductDtos;
import com.chainproof.dto.ShipmentDtos;
import com.chainproof.dto.SupplyChainDtos;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.repository.OrganizationVerificationRepository;
import com.chainproof.repository.ProductBatchRepository;
import com.chainproof.repository.ProductCategoryRepository;
import com.chainproof.repository.ProductRepository;
import com.chainproof.repository.PurchaseOrderRepository;
import com.chainproof.repository.RawMaterialRepository;
import com.chainproof.repository.RoleRepository;
import com.chainproof.repository.SupplierRepository;
import com.chainproof.repository.UserRepository;
import com.chainproof.security.UserPrincipal;
import com.chainproof.service.FraudDetectionService;
import com.chainproof.service.ProductService;
import com.chainproof.service.QrService;
import com.chainproof.service.ShipmentService;
import com.chainproof.service.SupplyChainService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BootstrapDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapDataInitializer.class);
    private static final String DEMO_PASSWORD = "Demo@12345";

    private final ChainProofProperties props;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationVerificationRepository verificationRepository;
    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final ProductBatchRepository batchRepository;
    private final SupplierRepository supplierRepository;
    private final RawMaterialRepository rawMaterialRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PasswordEncoder passwordEncoder;
    private final ProductService productService;
    private final SupplyChainService supplyChainService;
    private final ShipmentService shipmentService;
    private final QrService qrService;
    private final FraudDetectionService fraudDetectionService;

    public BootstrapDataInitializer(ChainProofProperties props,
                                    RoleRepository roleRepository,
                                    UserRepository userRepository,
                                    OrganizationRepository organizationRepository,
                                    OrganizationVerificationRepository verificationRepository,
                                    ProductRepository productRepository,
                                    ProductCategoryRepository categoryRepository,
                                    ProductBatchRepository batchRepository,
                                    SupplierRepository supplierRepository,
                                    RawMaterialRepository rawMaterialRepository,
                                    PurchaseOrderRepository purchaseOrderRepository,
                                    PasswordEncoder passwordEncoder,
                                    ProductService productService,
                                    SupplyChainService supplyChainService,
                                    ShipmentService shipmentService,
                                    QrService qrService,
                                    FraudDetectionService fraudDetectionService) {
        this.props = props;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.verificationRepository = verificationRepository;
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.batchRepository = batchRepository;
        this.supplierRepository = supplierRepository;
        this.rawMaterialRepository = rawMaterialRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.passwordEncoder = passwordEncoder;
        this.productService = productService;
        this.supplyChainService = supplyChainService;
        this.shipmentService = shipmentService;
        this.qrService = qrService;
        this.fraudDetectionService = fraudDetectionService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!props.getBootstrap().isEnabled()) {
            return;
        }
        seedRoles();
        User admin = seedAdmin();
        if (props.getBootstrap().isDemoEnabled() && productRepository.count() == 0) {
            try {
                seedDemoData(admin);
            } catch (Exception ex) {
                log.error("Demo data seeding failed", ex);
            }
        }
    }

    private void seedRoles() {
        for (RoleName name : RoleName.values()) {
            if (roleRepository.findByName(name).isEmpty()) {
                roleRepository.save(new Role(name, name.name()));
            }
        }
    }

    private User seedAdmin() {
        return userRepository.findByEmailIgnoreCase(props.getBootstrap().getAdminEmail())
                .orElseGet(() -> {
                    Organization org = organizationRepository
                            .findByNameIgnoreCase("ChainProof Platform")
                            .orElseGet(() -> {
                                Organization platform = new Organization();
                                platform.setName("ChainProof Platform");
                                platform.setLegalName("ChainProof Platform Operations");
                                platform.setType(OrgType.PLATFORM_ADMIN);
                                platform.setStatus(OrgStatus.VERIFIED);
                                platform.setVerifiedAt(Instant.now());
                                platform.setVerifiedBy("system");
                                platform.setCountry("Global");
                                return organizationRepository.save(platform);
                            });
                    User admin = new User();
                    admin.setEmail(props.getBootstrap().getAdminEmail().toLowerCase());
                    admin.setPasswordHash(passwordEncoder.encode(props.getBootstrap().getAdminPassword()));
                    admin.setFullName("Platform Administrator");
                    admin.setStatus(UserStatus.ACTIVE);
                    admin.setOrganization(org);
                    admin.getRoles().add(role(RoleName.PLATFORM_ADMIN));
                    admin.getRoles().add(role(RoleName.ORG_ADMIN));
                    User saved = userRepository.save(admin);
                    log.info("Seeded platform administrator {}", saved.getEmail());
                    return saved;
                });
    }

    private void seedDemoData(User admin) {
        Organization manufacturer = org("Aurora Nutraceuticals Ltd", OrgType.MANUFACTURER,
                "Pune", "India", "compliance@aurora-nutra.example");
        Organization supplierOrg = org("GlobalRaw Materials Inc", OrgType.RAW_MATERIAL_SUPPLIER,
                "Singapore", "Singapore", "quality@globalraw.example");
        Organization warehouseOrg = org("Central Fulfillment Warehouse", OrgType.WAREHOUSE,
                "Mumbai", "India", "ops@centralwh.example");
        Organization distributorOrg = org("Northwind Distribution Co", OrgType.DISTRIBUTOR,
                "Rotterdam", "Netherlands", "logistics@northwind.example");
        Organization retailerOrg = org("FreshMart Retail Group", OrgType.RETAILER,
                "Berlin", "Germany", "supply@freshmart.example");
        org("SwiftLine Logistics", OrgType.LOGISTICS_PROVIDER,
                "Dubai", "UAE", "ops@swiftline.example");
        Organization pendingOrg = org("Nova Ingredients (pending)", OrgType.RAW_MATERIAL_SUPPLIER,
                "Lyon", "France", "verify@nova-ingredients.example");
        pendingOrg.setStatus(OrgStatus.PENDING);
        organizationRepository.save(pendingOrg);

        verification(manufacturer, admin, OrgStatus.VERIFIED);
        verification(supplierOrg, admin, OrgStatus.VERIFIED);
        verification(warehouseOrg, admin, OrgStatus.VERIFIED);
        verification(distributorOrg, admin, OrgStatus.VERIFIED);
        verification(retailerOrg, admin, OrgStatus.VERIFIED);
        verification(pendingOrg, admin, OrgStatus.PENDING);

        User maker = demoUser("maker@chainproof.io", "Maya Rao", manufacturer);
        User warehouse = demoUser("warehouse@chainproof.io", "Wei Chen", warehouseOrg);
        User distributor = demoUser("distributor@chainproof.io", "Daan Visser", distributorOrg);
        User retailer = demoUser("retailer@chainproof.io", "Elena Fischer", retailerOrg);
        demoUser("supplier@chainproof.io", "Raj Patel", supplierOrg);

        ProductCategory category = new ProductCategory();
        category.setName("Nutraceuticals");
        category.setDescription("Health supplements and nutraceutical products");
        ProductCategory nutraceuticals = categoryRepository.save(category);
        ProductCategory foods = new ProductCategory();
        foods.setName("Packaged Foods");
        foods.setDescription("Packaged food and beverage products");
        categoryRepository.save(foods);

        Supplier supplier = new Supplier();
        supplier.setName("GlobalRaw Materials Inc");
        supplier.setOrganization(supplierOrg);
        supplier.setStatus(SupplierStatus.VERIFIED);
        supplier.setVerifiedAt(Instant.now());
        supplier.setContactEmail("quality@globalraw.example");
        supplier.setMaterialCategory("Botanical extracts");
        supplier.setRating(new BigDecimal("4.50"));
        supplier = supplierRepository.save(supplier);

        RawMaterial material = new RawMaterial();
        material.setCode("RM-TURMERIC");
        material.setName("Organic Turmeric Extract");
        material.setSupplier(supplier);
        material.setOriginCountry("India");
        material.setOriginRegion("Erode, Tamil Nadu");
        material.setUnit("kg");
        material.setDescription("Food-grade organic turmeric extract, 95% curcuminoids");
        material = rawMaterialRepository.save(material);

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber("PO-DEMO-0001");
        po.setSupplier(supplier);
        po.setBuyerOrganization(manufacturer);
        po.setMaterial(material);
        po.setStatus(PurchaseOrderStatus.RECEIVED);
        po.setOrderDate(LocalDate.now().minusDays(40));
        po.setExpectedDate(LocalDate.now().minusDays(30));
        po.setReceivedDate(LocalDate.now().minusDays(31));
        po.setQuantity(new BigDecimal("250"));
        po.setTotalAmount(new BigDecimal("18500.00"));
        po.setCurrency("USD");
        purchaseOrderRepository.save(po);

        // Fully traced product 1
        ProductDtos.ProductDto product = runAs(maker, () -> productService.createProduct(
                new ProductDtos.CreateProductRequest(
                        "Organic Turmeric Capsules",
                        "500mg organic turmeric capsules, 120 count bottle",
                        nutraceuticals.getId(),
                        null,
                        "bottle",
                        "{\"servingSize\":\"2 capsules\",\"curcuminoids\":\"95%\"}",
                        "Pune, India",
                        null,
                        true,
                        730,
                        manufacturer.getId())));
        String pid = product.publicId();

        ProductDtos.BatchDto batch = runAs(maker, () -> productService.createBatch(pid,
                new ProductDtos.CreateBatchRequest(
                        null,
                        LocalDate.now().minusDays(20),
                        LocalDate.now().plusDays(700),
                        5000,
                        "Primary production batch")));
        Long batchId = batch.id();
        runAs(maker, () -> productService.assignSerials(pid,
                new ProductDtos.AssignSerialRequest(10, null, batchId)));

        runAs(maker, () -> {
            supplyChainService.recordEvent(pid, event(LifecycleStage.RAW_MATERIAL_PROCUREMENT,
                    batchId, "GlobalRaw supplier", "Pune plant", "{\"poNumber\":\"PO-DEMO-0001\"}"));
            supplyChainService.recordEvent(pid, event(LifecycleStage.MANUFACTURING,
                    batchId, "Pune plant", "Pune plant", "{\"line\":\"L1\"}"));
            supplyChainService.recordEvent(pid, event(LifecycleStage.QUALITY_INSPECTION,
                    batchId, "Pune plant", "Pune QA lab", "{\"result\":\"PASS\"}"));
            supplyChainService.recordEvent(pid, event(LifecycleStage.PACKAGING,
                    batchId, "Pune QA lab", "Pune packing", "{\"units\":5000}"));
            supplyChainService.transferCustody(pid, new SupplyChainDtos.TransferCustodyRequest(
                    warehouseOrg.getId(), batchId, "Manufacturer to warehouse"));
        });

        runAs(warehouse, () -> {
            supplyChainService.recordEvent(pid, event(LifecycleStage.WAREHOUSE_ENTRY,
                    batchId, "Central Fulfillment WH", "Central Fulfillment WH",
                    "{\"dock\":\"D3\"}"));
            supplyChainService.recordEvent(pid, event(LifecycleStage.SHIPMENT_DISPATCH,
                    batchId, "Central Fulfillment WH", "In transit",
                    "{\"carrier\":\"SwiftLine Logistics\"}"));
            supplyChainService.transferCustody(pid, new SupplyChainDtos.TransferCustodyRequest(
                    distributorOrg.getId(), batchId, "Warehouse to distributor"));
        });

        ShipmentDtos.ShipmentDto shipment = runAs(warehouse, () -> shipmentService.create(
                new ShipmentDtos.CreateShipmentRequest(
                        pid, batchId, warehouseOrg.getId(), distributorOrg.getId(),
                        "SwiftLine Logistics", "SL-2026-001",
                        "Mumbai, India", "Rotterdam, Netherlands",
                        LocalDate.now().plusDays(5), 5000,
                        "Consolidated export shipment", null)));
        String tracking = shipment.trackingNumber();
        runAs(warehouse, () -> {
            shipmentService.updateStatus(tracking, new ShipmentDtos.UpdateShipmentStatusRequest(
                    com.chainproof.domain.enums.ShipmentStatus.DISPATCHED,
                    "Mumbai, India", "Shipment departed warehouse", 19.0760, 72.8777, null));
            shipmentService.updateStatus(tracking, new ShipmentDtos.UpdateShipmentStatusRequest(
                    com.chainproof.domain.enums.ShipmentStatus.IN_TRANSIT,
                    "Arabian Sea", "In transit", 15.0, 60.0, null));
        });

        runAs(distributor, () -> {
            supplyChainService.recordEvent(pid, event(LifecycleStage.DISTRIBUTOR_RECEIPT,
                    batchId, "Rotterdam port", "Rotterdam DC",
                    "{\"receivedBy\":\"Northwind\"}"));
            supplyChainService.transferCustody(pid, new SupplyChainDtos.TransferCustodyRequest(
                    retailerOrg.getId(), batchId, "Distributor to retailer"));
        });

        runAs(retailer, () -> {
            supplyChainService.recordEvent(pid, event(LifecycleStage.RETAILER_RECEIPT,
                    batchId, "Rotterdam DC", "Berlin store",
                    "{\"receivedBy\":\"FreshMart\"}"));
            supplyChainService.recordEvent(pid, event(LifecycleStage.FINAL_VERIFICATION,
                    batchId, "Berlin store", "Berlin store",
                    "{\"verified\":true}"));
        });

        runAs(warehouse, () -> shipmentService.updateStatus(tracking,
                new ShipmentDtos.UpdateShipmentStatusRequest(
                        com.chainproof.domain.enums.ShipmentStatus.DELIVERED,
                        "Rotterdam, Netherlands", "Shipment delivered", null, null, null)));

        // Product 2 - registered with early lifecycle only
        ProductDtos.ProductDto product2 = runAs(maker, () -> productService.createProduct(
                new ProductDtos.CreateProductRequest(
                        "Cold-Pressed Coconut Oil",
                        "Virgin cold-pressed coconut oil, 500ml",
                        foods.getId(), null, "bottle",
                        "{\"volume\":\"500ml\",\"process\":\"cold-pressed\"}",
                        "Kochi, India", null, true, 365, manufacturer.getId())));
        ProductDtos.BatchDto batch2 = runAs(maker, () -> productService.createBatch(
                product2.publicId(), new ProductDtos.CreateBatchRequest(
                        null, LocalDate.now().minusDays(5), LocalDate.now().plusDays(360),
                        1200, "Pilot batch")));
        runAs(maker, () -> {
            supplyChainService.recordEvent(product2.publicId(), event(
                    LifecycleStage.RAW_MATERIAL_PROCUREMENT, batch2.id(),
                    "Kochi farms", "Kochi plant", "{}"));
            supplyChainService.recordEvent(product2.publicId(), event(
                    LifecycleStage.MANUFACTURING, batch2.id(),
                    "Kochi plant", "Kochi plant", "{}"));
        });

        // Exercise public verification (creates verification activity)
        List<ProductDtos.QrDto> qrs = runAs(maker, () -> qrService.listForProduct(pid));
        if (!qrs.isEmpty()) {
            qrService.verifyPublic(qrs.get(0).code(), "127.0.0.1", "ChainProof Bootstrap");
        }

        fraudDetectionService.scanAll();
        log.info("Demo supply chain data seeded: product {} with full lifecycle", pid);
    }

    private SupplyChainDtos.RecordEventRequest event(LifecycleStage stage, Long batchId,
                                                     String previousLocation, String newLocation,
                                                     String metadata) {
        return new SupplyChainDtos.RecordEventRequest(
                stage, batchId, previousLocation, newLocation, null, metadata,
                "Seeded demo event", null);
    }

    private Organization org(String name, OrgType type, String city, String country, String email) {
        return organizationRepository.findByNameIgnoreCase(name).orElseGet(() -> {
            Organization org = new Organization();
            org.setName(name);
            org.setType(type);
            org.setStatus(OrgStatus.VERIFIED);
            org.setCity(city);
            org.setCountry(country);
            org.setEmail(email);
            org.setVerifiedAt(Instant.now());
            org.setVerifiedBy("system");
            return organizationRepository.save(org);
        });
    }

    private void verification(Organization org, User reviewer, OrgStatus status) {
        OrganizationVerification verification = new OrganizationVerification();
        verification.setOrganization(org);
        verification.setReviewer(reviewer);
        verification.setStatus(status);
        verification.setNotes("Seeded " + status + " verification");
        verification.setSubmittedAt(Instant.now());
        if (status != OrgStatus.PENDING) {
            verification.setDecidedAt(Instant.now());
        }
        verificationRepository.save(verification);
    }

    private User demoUser(String email, String name, Organization org) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(DEMO_PASSWORD));
            user.setFullName(name);
            user.setStatus(UserStatus.ACTIVE);
            user.setOrganization(org);
            Set<Role> roles = user.getRoles();
            roles.add(role(RoleName.ORG_ADMIN));
            roles.add(role(RoleName.SUPPLY_CHAIN_OPERATOR));
            return userRepository.save(user);
        });
    }

    private Role role(RoleName name) {
        return roleRepository.findByName(name)
                .orElseGet(() -> roleRepository.save(new Role(name, name.name())));
    }

    private <T> T runAs(User user, java.util.function.Supplier<T> action) {
        UserPrincipal principal = new UserPrincipal(user);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
        try {
            return action.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void runAs(User user, Runnable action) {
        runAs(user, () -> {
            action.run();
            return null;
        });
    }
}
