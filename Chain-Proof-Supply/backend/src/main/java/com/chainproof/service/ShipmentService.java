package com.chainproof.service;

import com.chainproof.common.PageResponse;
import com.chainproof.common.exception.BusinessRuleException;
import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.common.exception.UnauthorizedActionException;
import com.chainproof.domain.Organization;
import com.chainproof.domain.Product;
import com.chainproof.domain.ProductBatch;
import com.chainproof.domain.Shipment;
import com.chainproof.domain.ShipmentEvent;
import com.chainproof.domain.User;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.ShipmentStatus;
import com.chainproof.dto.ShipmentDtos;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.repository.ProductBatchRepository;
import com.chainproof.repository.ProductRepository;
import com.chainproof.repository.ShipmentEventRepository;
import com.chainproof.repository.ShipmentRepository;
import com.chainproof.repository.UserRepository;
import com.chainproof.security.CurrentUserService;
import com.chainproof.security.UserPrincipal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShipmentService {

    private static final Logger log = LoggerFactory.getLogger(ShipmentService.class);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final ShipmentRepository shipmentRepository;
    private final ShipmentEventRepository shipmentEventRepository;
    private final ProductRepository productRepository;
    private final ProductBatchRepository batchRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final SecureRandom random = new SecureRandom();

    public ShipmentService(ShipmentRepository shipmentRepository,
                           ShipmentEventRepository shipmentEventRepository,
                           ProductRepository productRepository,
                           ProductBatchRepository batchRepository,
                           OrganizationRepository organizationRepository,
                           UserRepository userRepository,
                           AuthorizationService authorizationService,
                           CurrentUserService currentUserService,
                           AuditService auditService) {
        this.shipmentRepository = shipmentRepository;
        this.shipmentEventRepository = shipmentEventRepository;
        this.productRepository = productRepository;
        this.batchRepository = batchRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.authorizationService = authorizationService;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @Transactional
    public ShipmentDtos.ShipmentDto create(ShipmentDtos.CreateShipmentRequest request) {
        authorizationService.requireVerifiedOrganization();
        UserPrincipal principal = authorizationService.principal();

        Organization origin = request.originOrgId() != null
                ? organizationRepository.findById(request.originOrgId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Organization", request.originOrgId()))
                : authorizationService.requireActorOrganization();
        if (!authorizationService.isPlatformAdmin()
                && !origin.getId().equals(principal.getOrganizationId())) {
            throw new UnauthorizedActionException("You can only dispatch from your own organization");
        }

        Organization destination = null;
        if (request.destinationOrgId() != null) {
            destination = organizationRepository.findById(request.destinationOrgId())
                    .orElseThrow(() -> ResourceNotFoundException.of(
                            "Organization", request.destinationOrgId()));
        }

        Product product = null;
        if (request.productPublicId() != null) {
            product = productRepository.findByPublicId(request.productPublicId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Product", request.productPublicId()));
        }
        ProductBatch batch = null;
        if (request.batchId() != null) {
            batch = batchRepository.findById(request.batchId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Batch", request.batchId()));
            if (product != null && !batch.getProduct().getId().equals(product.getId())) {
                throw new BusinessRuleException("Batch does not belong to the specified product");
            }
        }

        Shipment shipment = new Shipment();
        shipment.setTrackingNumber(request.trackingNumber() != null && !request.trackingNumber().isBlank()
                ? request.trackingNumber().trim().toUpperCase(Locale.ROOT)
                : generateTrackingNumber());
        shipment.setProduct(product);
        shipment.setBatch(batch);
        shipment.setOriginOrg(origin);
        shipment.setDestinationOrg(destination);
        shipment.setCarrierName(request.carrierName());
        shipment.setCarrierReference(request.carrierReference());
        shipment.setOriginLocation(request.originLocation());
        shipment.setDestinationLocation(request.destinationLocation());
        shipment.setStatus(ShipmentStatus.CREATED);
        shipment.setExpectedDeliveryDate(request.expectedDeliveryDate());
        shipment.setQuantity(request.quantity());
        shipment.setNotes(request.notes());
        shipment.setCreatedBy(currentUser());
        shipment = shipmentRepository.save(shipment);

        addEventInternal(shipment, "CREATED", request.originLocation(),
                "Shipment created", null, null);

        auditService.record("SHIPMENT_CREATED", "Shipment", shipment.getTrackingNumber(),
                "Shipment created " + shipment.getTrackingNumber());
        return ShipmentDtos.ShipmentDto.from(shipment);
    }

    @Transactional
    public ShipmentDtos.ShipmentDto updateStatus(String trackingNumber,
                                                 ShipmentDtos.UpdateShipmentStatusRequest request) {
        Shipment shipment = require(trackingNumber);
        requireShipmentAccess(shipment);
        ShipmentStatus next = request.status();
        validateTransition(shipment.getStatus(), next);

        if (next == ShipmentStatus.DISPATCHED && shipment.getDispatchDate() == null) {
            shipment.setDispatchDate(Instant.now());
        }
        if (next == ShipmentStatus.DELIVERED) {
            shipment.setActualDeliveryDate(Instant.now());
        }
        if (next == ShipmentStatus.DELAYED) {
            shipment.setDelayReason(request.delayReason());
        }
        shipment.setStatus(next);
        if (request.location() != null) {
            if (shipment.getOriginLocation() == null) {
                shipment.setOriginLocation(request.location());
            }
        }
        if (request.latitude() != null) {
            shipment.setLastLatitude(request.latitude());
        }
        if (request.longitude() != null) {
            shipment.setLastLongitude(request.longitude());
        }
        shipment = shipmentRepository.save(shipment);

        addEventInternal(shipment, next.name(),
                request.location() != null ? request.location() : shipment.getDestinationLocation(),
                request.description() != null ? request.description()
                        : "Shipment status changed to " + next,
                request.latitude(), request.longitude());

        auditService.record("SHIPMENT_STATUS_UPDATED", "Shipment", shipment.getTrackingNumber(),
                "Shipment status changed to " + next);
        return ShipmentDtos.ShipmentDto.from(shipment);
    }

    @Transactional
    public ShipmentDtos.ShipmentEventDto addEvent(String trackingNumber,
                                                  ShipmentDtos.AddShipmentEventRequest request) {
        Shipment shipment = require(trackingNumber);
        requireShipmentAccess(shipment);
        ShipmentEvent event = new ShipmentEvent();
        event.setShipment(shipment);
        event.setEventType(request.eventType());
        event.setLocation(request.location());
        event.setDescription(request.description());
        event.setLatitude(request.latitude());
        event.setLongitude(request.longitude());
        event.setEventTimestamp(request.eventTimestamp() != null
                ? request.eventTimestamp() : Instant.now());
        event.setRecordedBy(currentUser());
        event = shipmentEventRepository.save(event);
        auditService.record("SHIPMENT_EVENT_ADDED", "Shipment", shipment.getTrackingNumber(),
                "Shipment event: " + request.eventType());
        return ShipmentDtos.ShipmentEventDto.from(event);
    }

    @Transactional(readOnly = true)
    public ShipmentDtos.ShipmentDetailDto detail(String trackingNumber) {
        Shipment shipment = require(trackingNumber);
        List<ShipmentDtos.ShipmentEventDto> events = shipmentEventRepository
                .findByShipmentIdOrderByEventTimestampAsc(shipment.getId())
                .stream().map(ShipmentDtos.ShipmentEventDto::from).toList();
        return new ShipmentDtos.ShipmentDetailDto(
                ShipmentDtos.ShipmentDto.from(shipment), events);
    }

    @Transactional(readOnly = true)
    public PageResponse<ShipmentDtos.ShipmentDto> list(ShipmentStatus status, String query,
                                                       Pageable pageable) {
        String q = (query == null || query.isBlank()) ? "" : query.trim();
        return PageResponse.from(shipmentRepository.search(status, q, pageable),
                ShipmentDtos.ShipmentDto::from);
    }

    /**
     * Periodic delay detection: shipments past their expected delivery date that are
     * still in an active state are marked DELAYED and a shipment event is recorded.
     */
    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public void detectDelays() {
        Set<ShipmentStatus> active = EnumSet.of(
                ShipmentStatus.CREATED, ShipmentStatus.DISPATCHED,
                ShipmentStatus.IN_TRANSIT, ShipmentStatus.DELAYED);
        List<Shipment> overdue = shipmentRepository
                .findByExpectedDeliveryDateBeforeAndStatusIn(LocalDate.now(), active)
                .stream()
                .filter(s -> s.getStatus() != ShipmentStatus.DELAYED)
                .toList();
        for (Shipment shipment : overdue) {
            shipment.setStatus(ShipmentStatus.DELAYED);
            if (shipment.getDelayReason() == null) {
                shipment.setDelayReason("Expected delivery date passed without confirmation");
            }
            shipmentRepository.save(shipment);
            addEventInternal(shipment, "DELAYED", shipment.getDestinationLocation(),
                    "Automatic delay detection: expected delivery date has passed",
                    null, null);
            log.info("Shipment {} marked delayed", shipment.getTrackingNumber());
        }
    }

    private void addEventInternal(Shipment shipment, String type, String location,
                                  String description, Double latitude, Double longitude) {
        ShipmentEvent event = new ShipmentEvent();
        event.setShipment(shipment);
        event.setEventType(type);
        event.setLocation(location);
        event.setDescription(description);
        event.setLatitude(latitude);
        event.setLongitude(longitude);
        event.setEventTimestamp(Instant.now());
        event.setRecordedBy(currentUser());
        shipmentEventRepository.save(event);
    }

    private void validateTransition(ShipmentStatus current, ShipmentStatus next) {
        if (current == next) {
            return;
        }
        boolean allowed = switch (current) {
            case CREATED -> next == ShipmentStatus.DISPATCHED || next == ShipmentStatus.CANCELLED;
            case DISPATCHED -> next == ShipmentStatus.IN_TRANSIT
                    || next == ShipmentStatus.DELIVERED
                    || next == ShipmentStatus.DELAYED
                    || next == ShipmentStatus.CANCELLED;
            case IN_TRANSIT -> next == ShipmentStatus.DELIVERED
                    || next == ShipmentStatus.DELAYED
                    || next == ShipmentStatus.CANCELLED;
            case DELAYED -> next == ShipmentStatus.IN_TRANSIT
                    || next == ShipmentStatus.DELIVERED
                    || next == ShipmentStatus.CANCELLED;
            case DELIVERED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new BusinessRuleException(
                    "Invalid shipment status transition from " + current + " to " + next);
        }
    }

    private void requireShipmentAccess(Shipment shipment) {
        if (authorizationService.isPlatformAdmin()) {
            return;
        }
        Long orgId = authorizationService.principal().getOrganizationId();
        boolean allowed = orgId != null
                && ((shipment.getOriginOrg() != null && orgId.equals(shipment.getOriginOrg().getId()))
                || (shipment.getDestinationOrg() != null
                    && orgId.equals(shipment.getDestinationOrg().getId())));
        if (!allowed) {
            throw new UnauthorizedActionException("You cannot modify this shipment");
        }
    }

    private Shipment require(String trackingNumber) {
        return shipmentRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> ResourceNotFoundException.of("Shipment", trackingNumber));
    }

    private String generateTrackingNumber() {
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"));
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder("SHP").append(date).append("-");
            for (int i = 0; i < 6; i++) {
                sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (!shipmentRepository.existsByTrackingNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to allocate a unique tracking number");
    }

    private User currentUser() {
        return currentUserService.optional()
                .map(UserPrincipal::getId)
                .flatMap(userRepository::findById)
                .orElse(null);
    }
}
