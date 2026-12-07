package com.chainproof.service;

import com.chainproof.blockchain.BlockchainService;
import com.chainproof.common.exception.BusinessRuleException;
import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.common.exception.UnauthorizedActionException;
import com.chainproof.domain.BlockchainTransaction;
import com.chainproof.domain.CustodyTransfer;
import com.chainproof.domain.Organization;
import com.chainproof.domain.Product;
import com.chainproof.domain.ProductBatch;
import com.chainproof.domain.SupplyChainEvent;
import com.chainproof.domain.User;
import com.chainproof.domain.enums.BlockchainTxType;
import com.chainproof.domain.enums.LifecycleStage;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.ProductStatus;
import com.chainproof.dto.SupplyChainDtos;
import com.chainproof.repository.CustodyTransferRepository;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.repository.ProductBatchRepository;
import com.chainproof.repository.ProductRepository;
import com.chainproof.repository.SupplyChainEventRepository;
import com.chainproof.repository.UserRepository;
import com.chainproof.security.CurrentUserService;
import com.chainproof.security.UserPrincipal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupplyChainService {

    private final SupplyChainEventRepository eventRepository;
    private final CustodyTransferRepository custodyTransferRepository;
    private final ProductRepository productRepository;
    private final ProductBatchRepository batchRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final BlockchainService blockchainService;
    private final AuthorizationService authorizationService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public SupplyChainService(SupplyChainEventRepository eventRepository,
                              CustodyTransferRepository custodyTransferRepository,
                              ProductRepository productRepository,
                              ProductBatchRepository batchRepository,
                              OrganizationRepository organizationRepository,
                              UserRepository userRepository,
                              BlockchainService blockchainService,
                              AuthorizationService authorizationService,
                              CurrentUserService currentUserService,
                              AuditService auditService) {
        this.eventRepository = eventRepository;
        this.custodyTransferRepository = custodyTransferRepository;
        this.productRepository = productRepository;
        this.batchRepository = batchRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.blockchainService = blockchainService;
        this.authorizationService = authorizationService;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @Transactional
    public SupplyChainDtos.SupplyChainEventDto recordEvent(String productPublicId,
                                                           SupplyChainDtos.RecordEventRequest request) {
        authorizationService.requireVerifiedOrganization();
        Product product = requireProduct(productPublicId);
        if (product.getStatus() == ProductStatus.RECALLED) {
            throw new BusinessRuleException("Cannot record events for a recalled product");
        }

        UserPrincipal principal = authorizationService.principal();
        boolean admin = authorizationService.isPlatformAdmin();
        Long actorOrgId = principal.getOrganizationId();
        Organization actorOrg = admin ? null : organizationRepository.findById(actorOrgId)
                .orElseThrow(() -> ResourceNotFoundException.of("Organization", actorOrgId));

        ProductBatch batch = null;
        if (request.batchId() != null) {
            batch = batchRepository.findById(request.batchId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Batch", request.batchId()));
            if (!batch.getProduct().getId().equals(product.getId())) {
                throw new BusinessRuleException("Batch does not belong to this product");
            }
        }

        List<SupplyChainEvent> existing =
                eventRepository.findByProductIdOrderBySequenceNumberAsc(product.getId());
        SupplyChainEvent last = existing.isEmpty() ? null : existing.get(existing.size() - 1);
        LifecycleStage lastStage = last == null ? null : last.getStage();

        validateTransition(lastStage, request.stage());

        // Authorization: the acting organization must be the current custodian, or the
        // manufacturer while the product has not yet left the manufacturer's custody.
        if (!admin) {
            boolean isCustodian = product.getCurrentCustodian() != null
                    && actorOrgId.equals(product.getCurrentCustodian().getId());
            boolean manufacturerHoldsCustody = product.getManufacturer() != null
                    && actorOrgId.equals(product.getManufacturer().getId())
                    && (product.getCurrentCustodian() == null
                        || product.getCurrentCustodian().getId().equals(product.getManufacturer().getId()));
            boolean earlyStage = request.stage().order() <= LifecycleStage.PACKAGING.order();
            if (!isCustodian && !(manufacturerHoldsCustody && earlyStage)) {
                throw new UnauthorizedActionException(
                        "Only the current custodian may record this supply chain event");
            }
        }

        Organization responsible;
        if (request.responsibleOrgId() != null) {
            responsible = organizationRepository.findById(request.responsibleOrgId())
                    .orElseThrow(() -> ResourceNotFoundException.of(
                            "Organization", request.responsibleOrgId()));
            if (!admin && !responsible.getId().equals(actorOrgId)) {
                throw new UnauthorizedActionException(
                        "You cannot attribute an event to another organization");
            }
        } else if (admin) {
            responsible = product.getCurrentCustodian() != null
                    ? product.getCurrentCustodian() : product.getManufacturer();
        } else {
            responsible = actorOrg;
        }

        int sequence = last == null ? 1 : last.getSequenceNumber() + 1;
        String previousLocation = request.previousLocation() != null
                ? request.previousLocation()
                : (last != null && last.getNewLocation() != null
                    ? last.getNewLocation() : product.getOriginLocation());
        String newLocation = request.newLocation() != null
                ? request.newLocation() : previousLocation;
        Instant timestamp = request.eventTimestamp() != null
                ? request.eventTimestamp() : Instant.now();

        SupplyChainEvent event = new SupplyChainEvent();
        event.setProduct(product);
        event.setBatch(batch);
        event.setStage(request.stage());
        event.setSequenceNumber(sequence);
        event.setPreviousLocation(previousLocation);
        event.setNewLocation(newLocation);
        event.setResponsibleOrg(responsible);
        event.setEventTimestamp(timestamp);
        event.setMetadata(request.metadata());
        event.setNotes(request.notes());
        event.setRecordedBy(currentUser());
        event = eventRepository.save(event);

        Map<String, Object> payload = new HashMap<>();
        payload.put("action", "SUPPLY_CHAIN_EVENT");
        payload.put("productId", product.getPublicId());
        payload.put("batchCode", batch != null ? batch.getBatchCode() : null);
        payload.put("stage", request.stage().name());
        payload.put("sequence", sequence);
        payload.put("previousLocation", previousLocation);
        payload.put("newLocation", newLocation);
        payload.put("responsibleOrgId", responsible != null ? responsible.getId() : null);
        payload.put("eventTimestamp", timestamp.toString());
        payload.put("metadata", request.metadata());
        BlockchainTransaction tx = blockchainService.record(
                BlockchainTxType.RECORD_SUPPLY_CHAIN_EVENT,
                product.getPublicId(),
                batch != null ? batch.getBatchCode() : null,
                payload);
        event.setBlockchainTransaction(tx);
        event = eventRepository.save(event);

        product.setCurrentStage(request.stage().name());
        product.setStatus(statusForStage(request.stage(), product.getStatus()));
        productRepository.save(product);

        auditService.record("SUPPLY_CHAIN_EVENT_RECORDED", "SupplyChainEvent", event.getId(),
                request.stage() + " recorded for product " + product.getPublicId());
        return SupplyChainDtos.SupplyChainEventDto.from(event);
    }

    @Transactional
    public SupplyChainDtos.CustodyTransferDto transferCustody(String productPublicId,
                                                              SupplyChainDtos.TransferCustodyRequest request) {
        authorizationService.requireVerifiedOrganization();
        Product product = requireProduct(productPublicId);
        if (product.getStatus() == ProductStatus.RECALLED) {
            throw new BusinessRuleException("Cannot transfer custody of a recalled product");
        }
        UserPrincipal principal = authorizationService.principal();
        boolean admin = authorizationService.isPlatformAdmin();
        Long actorOrgId = principal.getOrganizationId();

        Organization from = product.getCurrentCustodian() != null
                ? product.getCurrentCustodian() : product.getManufacturer();
        if (!admin && (from == null || !from.getId().equals(actorOrgId))) {
            throw new UnauthorizedActionException("Only the current custodian may transfer custody");
        }

        Organization to = organizationRepository.findById(request.toOrganizationId())
                .orElseThrow(() -> ResourceNotFoundException.of(
                        "Organization", request.toOrganizationId()));
        if (to.getStatus() != OrgStatus.VERIFIED) {
            throw new BusinessRuleException("The receiving organization must be verified");
        }
        if (from != null && from.getId().equals(to.getId())) {
            throw new BusinessRuleException("Cannot transfer custody to the same organization");
        }

        ProductBatch batch = null;
        if (request.batchId() != null) {
            batch = batchRepository.findById(request.batchId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Batch", request.batchId()));
            if (!batch.getProduct().getId().equals(product.getId())) {
                throw new BusinessRuleException("Batch does not belong to this product");
            }
        }

        CustodyTransfer transfer = new CustodyTransfer();
        transfer.setProduct(product);
        transfer.setBatch(batch);
        transfer.setFromOrganization(from);
        transfer.setToOrganization(to);
        transfer.setStatus("COMPLETED");
        transfer.setTransferredAt(Instant.now());
        transfer.setNotes(request.notes());
        transfer.setRecordedBy(currentUser());
        transfer = custodyTransferRepository.save(transfer);

        Map<String, Object> payload = new HashMap<>();
        payload.put("action", "CUSTODY_TRANSFER");
        payload.put("productId", product.getPublicId());
        payload.put("fromOrganizationId", from != null ? from.getId() : null);
        payload.put("toOrganizationId", to.getId());
        payload.put("transferredAt", transfer.getTransferredAt().toString());
        BlockchainTransaction tx = blockchainService.record(
                BlockchainTxType.TRANSFER_CUSTODY,
                product.getPublicId(),
                batch != null ? batch.getBatchCode() : null,
                payload);
        transfer.setBlockchainTransaction(tx);
        transfer = custodyTransferRepository.save(transfer);

        product.setCurrentCustodian(to);
        productRepository.save(product);

        auditService.record("CUSTODY_TRANSFERRED", "CustodyTransfer", transfer.getId(),
                "Custody transferred from " + (from != null ? from.getName() : "none")
                        + " to " + to.getName());
        return SupplyChainDtos.CustodyTransferDto.from(transfer);
    }

    @Transactional(readOnly = true)
    public List<SupplyChainDtos.SupplyChainEventDto> timeline(String productPublicId) {
        Product product = requireProduct(productPublicId);
        return eventRepository.findByProductIdOrderBySequenceNumberAsc(product.getId())
                .stream()
                .map(SupplyChainDtos.SupplyChainEventDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SupplyChainDtos.CustodyTransferDto> custodyTransfers(String productPublicId) {
        Product product = requireProduct(productPublicId);
        return custodyTransferRepository.findByProductIdOrderByTransferredAtDesc(product.getId())
                .stream()
                .map(SupplyChainDtos.CustodyTransferDto::from)
                .toList();
    }

    private void validateTransition(LifecycleStage lastStage, LifecycleStage next) {
        if (lastStage == null) {
            if (next != LifecycleStage.RAW_MATERIAL_PROCUREMENT) {
                throw new BusinessRuleException(
                        "The first supply chain event must be RAW_MATERIAL_PROCUREMENT");
            }
            return;
        }
        if (!lastStage.canTransitionTo(next)) {
            String allowed = lastStage.allowedNext().stream()
                    .map(Enum::name)
                    .collect(Collectors.joining(", "));
            throw new BusinessRuleException("Invalid lifecycle transition from " + lastStage
                    + " to " + next + ". Allowed next stage(s): " + allowed);
        }
    }

    private ProductStatus statusForStage(LifecycleStage stage, ProductStatus current) {
        return switch (stage) {
            case RAW_MATERIAL_PROCUREMENT, MANUFACTURING, QUALITY_INSPECTION, PACKAGING ->
                    ProductStatus.IN_PRODUCTION;
            case WAREHOUSE_ENTRY -> ProductStatus.IN_WAREHOUSE;
            case SHIPMENT_DISPATCH, DISTRIBUTOR_RECEIPT -> ProductStatus.IN_TRANSIT;
            case RETAILER_RECEIPT -> ProductStatus.DELIVERED;
            case FINAL_VERIFICATION -> ProductStatus.VERIFIED;
        };
    }

    private Product requireProduct(String publicId) {
        return productRepository.findByPublicId(publicId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", publicId));
    }

    private User currentUser() {
        return currentUserService.optional()
                .map(UserPrincipal::getId)
                .flatMap(userRepository::findById)
                .orElse(null);
    }
}
