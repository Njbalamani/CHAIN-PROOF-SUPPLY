package com.chainproof.service;

import com.chainproof.blockchain.BlockchainService;
import com.chainproof.blockchain.LedgerVerifyResult;
import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.common.exception.UnauthorizedActionException;
import com.chainproof.config.ChainProofProperties;
import com.chainproof.domain.Organization;
import com.chainproof.domain.Product;
import com.chainproof.domain.ProductBatch;
import com.chainproof.domain.ProductSerialNumber;
import com.chainproof.domain.QRIdentifier;
import com.chainproof.domain.SupplyChainEvent;
import com.chainproof.domain.User;
import com.chainproof.domain.VerificationRequest;
import com.chainproof.domain.enums.VerificationResult;
import com.chainproof.dto.ProductDtos;
import com.chainproof.dto.VerificationDtos;
import com.chainproof.repository.ProductBatchRepository;
import com.chainproof.repository.ProductRepository;
import com.chainproof.repository.ProductSerialNumberRepository;
import com.chainproof.repository.QRIdentifierRepository;
import com.chainproof.repository.SupplyChainEventRepository;
import com.chainproof.repository.UserRepository;
import com.chainproof.repository.VerificationRequestRepository;
import com.chainproof.security.CurrentUserService;
import com.chainproof.security.UserPrincipal;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QrService {

    private final QRIdentifierRepository qrRepository;
    private final ProductRepository productRepository;
    private final ProductBatchRepository batchRepository;
    private final ProductSerialNumberRepository serialRepository;
    private final SupplyChainEventRepository eventRepository;
    private final VerificationRequestRepository verificationRepository;
    private final UserRepository userRepository;
    private final FraudDetectionService fraudDetectionService;
    private final BlockchainService blockchainService;
    private final CurrentUserService currentUserService;
    private final ChainProofProperties props;
    private final AuditService auditService;
    private final SecureRandom random = new SecureRandom();

    public QrService(QRIdentifierRepository qrRepository,
                     ProductRepository productRepository,
                     ProductBatchRepository batchRepository,
                     ProductSerialNumberRepository serialRepository,
                     SupplyChainEventRepository eventRepository,
                     VerificationRequestRepository verificationRepository,
                     UserRepository userRepository,
                     FraudDetectionService fraudDetectionService,
                     BlockchainService blockchainService,
                     CurrentUserService currentUserService,
                     ChainProofProperties props,
                     AuditService auditService) {
        this.qrRepository = qrRepository;
        this.productRepository = productRepository;
        this.batchRepository = batchRepository;
        this.serialRepository = serialRepository;
        this.eventRepository = eventRepository;
        this.verificationRepository = verificationRepository;
        this.userRepository = userRepository;
        this.fraudDetectionService = fraudDetectionService;
        this.blockchainService = blockchainService;
        this.currentUserService = currentUserService;
        this.props = props;
        this.auditService = auditService;
    }

    @Transactional
    public ProductDtos.QrDto generate(String productPublicId, ProductDtos.GenerateQrRequest request) {
        Product product = productRepository.findByPublicId(productPublicId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productPublicId));
        requireManage(product);

        ProductBatch batch = null;
        if (request != null && request.batchId() != null) {
            batch = batchRepository.findById(request.batchId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Batch", request.batchId()));
            if (!batch.getProduct().getId().equals(product.getId())) {
                throw new UnauthorizedActionException("Batch does not belong to this product");
            }
        }
        ProductSerialNumber serial = null;
        if (request != null && request.serialId() != null) {
            serial = serialRepository.findById(request.serialId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Serial", request.serialId()));
            if (!serial.getProduct().getId().equals(product.getId())) {
                throw new UnauthorizedActionException("Serial does not belong to this product");
            }
        }

        String code = nextCode(product);
        String verificationUrl = buildVerificationUrl(code);
        String image = renderQr(verificationUrl);

        QRIdentifier qr = new QRIdentifier();
        qr.setCode(code);
        qr.setProduct(product);
        qr.setBatch(batch);
        qr.setSerial(serial);
        qr.setVerificationUrl(verificationUrl);
        qr.setImageDataUri(image);
        qr.setActive(true);
        currentUserService.optional().map(UserPrincipal::getId)
                .flatMap(userRepository::findById).ifPresent(qr::setCreatedBy);
        qr = qrRepository.save(qr);

        auditService.record("QR_GENERATED", "QRIdentifier", qr.getCode(),
                "QR code generated for product " + product.getPublicId());
        return ProductDtos.QrDto.from(qr);
    }

    @Transactional(readOnly = true)
    public List<ProductDtos.QrDto> listForProduct(String productPublicId) {
        Product product = productRepository.findByPublicId(productPublicId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productPublicId));
        return qrRepository.findByProductIdOrderByCreatedAtDesc(product.getId())
                .stream().map(ProductDtos.QrDto::from).toList();
    }

    /**
     * Public verification. Must not expose confidential supplier/customer information.
     */
    @Transactional
    public VerificationDtos.PublicVerificationResponse verifyPublic(String code, String ipAddress,
                                                                    String userAgent) {
        QRIdentifier qr = qrRepository.findByCode(code).orElse(null);
        if (qr == null) {
            recordVerification(code, null, VerificationResult.NOT_FOUND, 0,
                    "QR code is not recognised", ipAddress, userAgent);
            return new VerificationDtos.PublicVerificationResponse(
                    code,
                    VerificationResult.NOT_FOUND.name(),
                    false,
                    false,
                    "This QR code is not recognised by ChainProof.",
                    null, null, null, null, null, null, null, null, null,
                    List.of(),
                    new VerificationDtos.PublicBlockchainInfo(0, blockchainService.simulated(),
                            null, blockchainService.network(), false),
                    0, List.of("QR code not found"), Instant.now()
            );
        }

        Product product = qr.getProduct();
        FraudDetectionService.RiskAssessment assessment = fraudDetectionService.scanProduct(product);
        LedgerVerifyResult ledger = blockchainService.verifyProduct(product.getPublicId());

        List<String> alerts = new ArrayList<>(assessment.reasons());
        boolean historyIntact = ledger.historyIntact();
        if (!qr.isActive()) {
            alerts.add("This QR identifier has been deactivated");
        }
        if (!ledger.productExistsOnLedger()) {
            alerts.add("Product is not recorded on the blockchain ledger");
        }

        boolean suspicious = !qr.isActive()
                || !ledger.productExistsOnLedger()
                || !historyIntact
                || assessment.score() >= 50;
        VerificationResult result = suspicious
                ? VerificationResult.SUSPICIOUS : VerificationResult.AUTHENTIC;
        String message = switch (result) {
            case AUTHENTIC -> "Product verified as authentic. The recorded supply chain history is intact.";
            case SUSPICIOUS -> "Verification is suspicious. Review the alerts before trusting this product.";
            case NOT_FOUND -> "Product could not be verified.";
        };

        recordVerification(code, product, result, assessment.score(),
                String.join("; ", alerts), ipAddress, userAgent);

        List<SupplyChainEvent> events =
                eventRepository.findByProductIdOrderBySequenceNumberAsc(product.getId());
        List<VerificationDtos.PublicTimelineItem> timeline = events.stream()
                .map(e -> new VerificationDtos.PublicTimelineItem(
                        e.getStage().name(),
                        e.getNewLocation() != null ? e.getNewLocation() : e.getPreviousLocation(),
                        e.getEventTimestamp()))
                .toList();

        ProductBatch batch = qr.getBatch();
        if (batch == null) {
            List<ProductBatch> batches =
                    batchRepository.findByProductIdOrderByCreatedAtDesc(product.getId());
            batch = batches.isEmpty() ? null : batches.get(0);
        }

        Organization manufacturer = product.getManufacturer();

        return new VerificationDtos.PublicVerificationResponse(
                code,
                result.name(),
                result == VerificationResult.AUTHENTIC,
                result == VerificationResult.SUSPICIOUS,
                message,
                product.getName(),
                product.getCategory() != null ? product.getCategory().getName() : null,
                manufacturer != null ? manufacturer.getName() : null,
                product.getSku(),
                product.getStatus().name(),
                product.getCurrentStage(),
                batch != null && batch.getProductionDate() != null
                        ? batch.getProductionDate().toString() : null,
                batch != null && batch.getExpiryDate() != null
                        ? batch.getExpiryDate().toString() : null,
                product.getRegisteredAt(),
                timeline,
                new VerificationDtos.PublicBlockchainInfo(
                        ledger.transactionCount(),
                        ledger.simulated(),
                        ledger.latestTransactionId(),
                        ledger.network(),
                        historyIntact),
                assessment.score(),
                alerts.stream().distinct().toList(),
                Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public Page<VerificationDtos.VerificationActivityDto> verificationActivity(Pageable pageable) {
        return verificationRepository.findAllByOrderByVerifiedAtDesc(pageable)
                .map(VerificationDtos.VerificationActivityDto::from);
    }

    @Transactional(readOnly = true)
    public VerificationDtos.VerificationStatsDto verificationStats() {
        Instant dayAgo = Instant.now().minusSeconds(86_400);
        return new VerificationDtos.VerificationStatsDto(
                verificationRepository.count(),
                verificationRepository.countByResult(VerificationResult.AUTHENTIC),
                verificationRepository.countByResult(VerificationResult.SUSPICIOUS),
                verificationRepository.countByResult(VerificationResult.NOT_FOUND),
                verificationRepository.countByVerifiedAtAfter(dayAgo)
        );
    }

    private void recordVerification(String code, Product product, VerificationResult result,
                                    int riskScore, String reasons, String ipAddress, String userAgent) {
        VerificationRequest request = new VerificationRequest();
        request.setQrCode(code);
        request.setProduct(product);
        request.setResult(result);
        request.setRiskScore(riskScore);
        request.setReasons(reasons);
        request.setIpAddress(ipAddress);
        request.setUserAgent(userAgent != null && userAgent.length() > 400
                ? userAgent.substring(0, 400) : userAgent);
        request.setVerifiedAt(Instant.now());
        verificationRepository.save(request);
    }

    private String nextCode(Product product) {
        for (int attempt = 0; attempt < 10; attempt++) {
            String suffix = Long.toString(Math.abs(random.nextLong()), 36)
                    .toUpperCase(Locale.ROOT);
            suffix = (suffix + "XXXXXX").substring(0, 6);
            String code = "CP" + product.getPublicId().substring(0, 8).toUpperCase(Locale.ROOT)
                    + "-" + suffix;
            if (!qrRepository.existsByCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Unable to allocate a unique QR code");
    }

    private String buildVerificationUrl(String code) {
        String base = props.getQr().getVerifyBaseUrl();
        if (base == null || base.isBlank()) {
            base = "http://localhost:5173/verify";
        }
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/" + code;
    }

    private String renderQr(String content) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.MARGIN, 1);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, 320, 320, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return "data:image/png;base64,"
                    + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to generate QR image", ex);
        }
    }

    private void requireManage(Product product) {
        UserPrincipal principal = currentUserService.require();
        if (principal.hasRole("PLATFORM_ADMIN")) {
            return;
        }
        Long orgId = principal.getOrganizationId();
        boolean owner = orgId != null
                && ((product.getManufacturer() != null && orgId.equals(product.getManufacturer().getId()))
                || (product.getCurrentCustodian() != null
                    && orgId.equals(product.getCurrentCustodian().getId())));
        if (!owner) {
            throw new UnauthorizedActionException("You are not permitted to manage this product");
        }
    }
}
