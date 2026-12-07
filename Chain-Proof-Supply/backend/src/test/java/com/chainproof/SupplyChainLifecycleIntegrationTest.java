package com.chainproof;

import static org.assertj.core.api.Assertions.assertThat;

import com.chainproof.domain.enums.LifecycleStage;
import com.chainproof.domain.enums.OrgType;
import com.chainproof.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SupplyChainLifecycleIntegrationTest extends IntegrationTestSupport {

    @Test
    void runsFullTraceabilityFlowAndVerifiesPublicly() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        JsonNode maker = registerOrganization("Maker " + suffix, OrgType.MANUFACTURER,
                uniqueEmail("maker"));
        String makerToken = maker.get("token").asText();
        long makerOrgId = maker.get("user").get("organizationId").asLong();
        verifyOrganization(makerOrgId, makerToken);

        JsonNode warehouse = registerOrganization("Warehouse " + suffix, OrgType.WAREHOUSE,
                uniqueEmail("warehouse"));
        String warehouseToken = warehouse.get("token").asText();
        long warehouseOrgId = warehouse.get("user").get("organizationId").asLong();
        verifyOrganization(warehouseOrgId, warehouseToken);

        String adminToken = adminToken();
        JsonNode category = postJson("/api/categories",
                Map.of("name", "Nutraceuticals " + suffix,
                        "description", "Integration test category"), adminToken, 201);
        long categoryId = category.get("id").asLong();

        Map<String, Object> productRequest = new HashMap<>();
        productRequest.put("name", "Turmeric Capsules " + suffix);
        productRequest.put("description", "Integration test product");
        productRequest.put("categoryId", categoryId);
        productRequest.put("unitOfMeasure", "bottle");
        productRequest.put("originLocation", "Pune, India");
        productRequest.put("expirationApplicable", true);
        productRequest.put("defaultShelfLifeDays", 730);
        productRequest.put("manufacturerId", makerOrgId);
        JsonNode product = postJson("/api/products", productRequest, makerToken, 201);
        String publicId = product.get("publicId").asText();
        assertThat(publicId).isNotBlank();

        JsonNode batch = postJson("/api/products/" + publicId + "/batches",
                Map.of("productionDate", "2026-01-01",
                        "expiryDate", "2028-01-01",
                        "quantity", 1000,
                        "notes", "Integration batch"), makerToken, 201);
        long batchId = batch.get("id").asLong();

        recordEvent(publicId, makerToken, LifecycleStage.RAW_MATERIAL_PROCUREMENT, batchId,
                "Supplier", "Pune plant");
        recordEvent(publicId, makerToken, LifecycleStage.MANUFACTURING, batchId,
                "Pune plant", "Pune plant");
        recordEvent(publicId, makerToken, LifecycleStage.QUALITY_INSPECTION, batchId,
                "Pune plant", "Pune QA lab");
        recordEvent(publicId, makerToken, LifecycleStage.PACKAGING, batchId,
                "Pune QA lab", "Pune packing");

        postJson("/api/products/" + publicId + "/custody-transfers",
                Map.of("toOrganizationId", warehouseOrgId,
                        "batchId", batchId,
                        "notes", "Transfer to warehouse"), makerToken, 201);

        recordEvent(publicId, warehouseToken, LifecycleStage.WAREHOUSE_ENTRY, batchId,
                "Pune packing", "Central Fulfillment WH");

        JsonNode timeline = getJson("/api/products/" + publicId + "/events", makerToken, 200);
        assertThat(timeline).hasSize(5);

        JsonNode qr = postJson("/api/products/" + publicId + "/qr", Map.of(), makerToken, 201);
        String code = qr.get("code").asText();
        assertThat(qr.get("imageDataUri").asText()).startsWith("data:image/png;base64,");

        JsonNode verification = getJson("/api/public/verify/" + code, null, 200);
        assertThat(verification.get("result").asText())
                .withFailMessage("Unexpected verification: %s", verification)
                .isEqualTo("AUTHENTIC");
        assertThat(verification.get("authentic").asBoolean()).isTrue();
        assertThat(verification.get("suspicious").asBoolean()).isFalse();
        assertThat(verification.get("history")).hasSize(5);
        assertThat(verification.get("blockchain").get("historyVerified").asBoolean()).isTrue();
        assertThat(verification.get("blockchain").get("transactionCount").asLong())
                .isGreaterThanOrEqualTo(5);
        assertThat(verification.hasNonNull("supplierContact")).isFalse();
        assertThat(verification.hasNonNull("contactEmail")).isFalse();

        JsonNode detail = getJson("/api/products/" + publicId + "/detail", makerToken, 200);
        assertThat(detail.get("product").get("currentCustodianId").asLong())
                .isEqualTo(warehouseOrgId);
        assertThat(detail.get("batches")).hasSize(1);
        assertThat(detail.get("qrCodes")).isNotEmpty();

        JsonNode integrity = getJson("/api/blockchain/integrity", adminToken, 200);
        assertThat(integrity.get("intact").asBoolean()).isTrue();
        assertThat(integrity.get("checkedTransactions").asLong()).isGreaterThanOrEqualTo(6);

        JsonNode dashboard = getJson("/api/analytics/dashboard", makerToken, 200);
        assertThat(dashboard.get("totalProducts").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(dashboard.get("blockchainTransactions").asLong()).isGreaterThanOrEqualTo(6);

        JsonNode riskSummary = getJson("/api/fraud/risk-summary", adminToken, 200);
        assertThat(riskSummary.get("openAlerts").asLong()).isGreaterThanOrEqualTo(0);
    }

    private void recordEvent(String publicId, String token, LifecycleStage stage, long batchId,
                             String previousLocation, String newLocation) throws Exception {
        postJson("/api/products/" + publicId + "/events",
                Map.of("stage", stage.name(),
                        "batchId", batchId,
                        "previousLocation", previousLocation,
                        "newLocation", newLocation,
                        "metadata", "{\"source\":\"integration-test\"}",
                        "notes", "Integration test event"), token, 201);
    }
}
