package com.chainproof;

import static org.assertj.core.api.Assertions.assertThat;

import com.chainproof.domain.enums.OrgType;
import com.chainproof.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LogisticsIntegrationTest extends IntegrationTestSupport {

    @Test
    void managesShipmentsSuppliersAndPurchaseOrders() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        JsonNode maker = registerOrganization("Logistics Maker " + suffix,
                OrgType.MANUFACTURER, uniqueEmail("logistics-maker"));
        String makerToken = maker.get("token").asText();
        long makerOrgId = maker.get("user").get("organizationId").asLong();
        verifyOrganization(makerOrgId, makerToken);

        JsonNode warehouse = registerOrganization("Logistics WH " + suffix,
                OrgType.WAREHOUSE, uniqueEmail("logistics-wh"));
        String warehouseToken = warehouse.get("token").asText();
        long warehouseOrgId = warehouse.get("user").get("organizationId").asLong();
        verifyOrganization(warehouseOrgId, warehouseToken);

        JsonNode product = postJson("/api/products", Map.of(
                "name", "Logistics Product " + suffix,
                "unitOfMeasure", "unit",
                "manufacturerId", makerOrgId), makerToken, 201);
        String publicId = product.get("publicId").asText();

        Map<String, Object> shipmentRequest = new HashMap<>();
        shipmentRequest.put("productPublicId", publicId);
        shipmentRequest.put("originOrgId", makerOrgId);
        shipmentRequest.put("destinationOrgId", warehouseOrgId);
        shipmentRequest.put("carrierName", "TestCarrier");
        shipmentRequest.put("originLocation", "Origin");
        shipmentRequest.put("destinationLocation", "Destination");
        shipmentRequest.put("quantity", 5);
        JsonNode shipment = postJson("/api/shipments", shipmentRequest, makerToken, 201);
        String tracking = shipment.get("trackingNumber").asText();
        assertThat(shipment.get("status").asText()).isEqualTo("CREATED");

        JsonNode dispatched = patchJson("/api/shipments/" + tracking + "/status",
                Map.of("status", "DISPATCHED", "location", "Origin"), makerToken, 200);
        assertThat(dispatched.get("status").asText()).isEqualTo("DISPATCHED");

        JsonNode inTransit = patchJson("/api/shipments/" + tracking + "/status",
                Map.of("status", "IN_TRANSIT", "location", "Route",
                        "latitude", 12.9, "longitude", 77.6), makerToken, 200);
        assertThat(inTransit.get("status").asText()).isEqualTo("IN_TRANSIT");

        postJson("/api/shipments/" + tracking + "/events",
                Map.of("eventType", "CHECKPOINT", "location", "Checkpoint"), makerToken, 201);

        JsonNode delivered = patchJson("/api/shipments/" + tracking + "/status",
                Map.of("status", "DELIVERED", "location", "Destination"), makerToken, 200);
        assertThat(delivered.get("status").asText()).isEqualTo("DELIVERED");

        JsonNode detail = getJson("/api/shipments/" + tracking, makerToken, 200);
        assertThat(detail.get("events")).hasSizeGreaterThanOrEqualTo(4);

        JsonNode supplier = postJson("/api/suppliers", Map.of(
                "name", "Logistics Supplier " + suffix,
                "contactEmail", "supplier." + suffix + "@chainproof.test"), makerToken, 201);
        long supplierId = supplier.get("id").asLong();
        JsonNode verified = postJson("/api/suppliers/" + supplierId + "/verify",
                null, adminToken(), 200);
        assertThat(verified.get("status").asText()).isEqualTo("VERIFIED");

        JsonNode material = postJson("/api/raw-materials", Map.of(
                "name", "Logistics Material " + suffix,
                "supplierId", supplierId,
                "unit", "kg"), makerToken, 201);

        Map<String, Object> poRequest = new HashMap<>();
        poRequest.put("supplierId", supplierId);
        poRequest.put("materialId", material.get("id").asLong());
        poRequest.put("buyerOrganizationId", makerOrgId);
        poRequest.put("totalAmount", 100.50);
        poRequest.put("quantity", 2);
        JsonNode po = postJson("/api/purchase-orders", poRequest, makerToken, 201);
        String poNumber = po.get("poNumber").asText();
        assertThat(po.get("status").asText()).isEqualTo("DRAFT");

        JsonNode issued = patchJson("/api/purchase-orders/" + poNumber + "/status",
                Map.of("status", "ISSUED"), makerToken, 200);
        assertThat(issued.get("status").asText()).isEqualTo("ISSUED");

        JsonNode acknowledged = patchJson("/api/purchase-orders/" + poNumber + "/status",
                Map.of("status", "ACKNOWLEDGED"), makerToken, 200);
        assertThat(acknowledged.get("status").asText()).isEqualTo("ACKNOWLEDGED");

        JsonNode received = patchJson("/api/purchase-orders/" + poNumber + "/status",
                Map.of("status", "RECEIVED", "receivedDate", "2026-01-02"), makerToken, 200);
        assertThat(received.get("status").asText()).isEqualTo("RECEIVED");

        JsonNode performance = getJson("/api/suppliers/" + supplierId + "/performance",
                makerToken, 200);
        assertThat(performance.get("receivedOrders").asLong()).isEqualTo(1);
    }
}
