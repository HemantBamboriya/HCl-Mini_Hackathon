package com.lnct.pharmacy.controller;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** End-to-end tests: real Spring context, security and an in-memory H2 database. */
@SpringBootTest
@AutoConfigureMockMvc
class PharmacyApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private final RequestPostProcessor admin = httpBasic("admin", "admin123");
    private final RequestPostProcessor cashier = httpBasic("cashier", "cashier123");
    private final LocalDate today = LocalDate.now();

    /** Creates a unique medicine (so tests do not depend on each other) and returns its id. */
    private long newMedicine(String batchNo, int qty, LocalDate expiry, int reorder) throws Exception {
        String body = """
            {"name":"Test-%s","price":10.00,"reorderLevel":%d,"batchNumber":"%s","quantity":%d,"expiryDate":"%s"}
            """.formatted(UUID.randomUUID().toString().substring(0, 8), reorder, batchNo, qty, expiry);
        String res = mvc.perform(post("/api/medicines").with(admin).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("id").asLong();
    }

    private String sale(long medId, int qty) {
        return """
            {"customerName":"Test","items":[{"medicineId":%d,"quantity":%d}]}
            """.formatted(medId, qty);
    }

    @Test
    void apiRequiresLogin() throws Exception {
        mvc.perform(get("/api/medicines")).andExpect(status().isUnauthorized());
    }

    @Test
    void addMedicineAndListIt() throws Exception {
        long id = newMedicine("L1", 100, today.plusDays(300), 10);
        mvc.perform(get("/api/medicines/" + id).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(100))
                .andExpect(jsonPath("$.expiryStatus").value("SAFE"))
                .andExpect(jsonPath("$.lowStock").value(false));
    }

    @Test
    void validationErrorsReturn400() throws Exception {
        mvc.perform(post("/api/medicines").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"price\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("name")));
    }

    @Test
    void saleReducesStockAndProducesBill() throws Exception {
        long id = newMedicine("S1", 50, today.plusDays(200), 5);
        mvc.perform(post("/api/sales").with(admin).contentType(MediaType.APPLICATION_JSON).content(sale(id, 8)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.billNumber", startsWith("BILL-")))
                .andExpect(jsonPath("$.totalAmount").value(80.0))
                .andExpect(jsonPath("$.soldBy").value("admin"));
        mvc.perform(get("/api/medicines/" + id).with(admin)).andExpect(jsonPath("$.stock").value(42));
    }

    @Test
    void saleSplitsAcrossBatchesEarliestExpiryFirst() throws Exception {
        long id = newMedicine("LATE", 100, today.plusDays(300), 5);
        mvc.perform(post("/api/medicines/" + id + "/batches").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"batchNumber\":\"EARLY\",\"quantity\":20,\"expiryDate\":\"" + today.plusDays(15) + "\"}"))
                .andExpect(status().isCreated());

        String res = mvc.perform(post("/api/sales").with(admin).contentType(MediaType.APPLICATION_JSON).content(sale(id, 30)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode items = json.readTree(res).get("items");
        org.junit.jupiter.api.Assertions.assertEquals(2, items.size());
        org.junit.jupiter.api.Assertions.assertEquals("EARLY", items.get(0).get("batchNumber").asText());
        org.junit.jupiter.api.Assertions.assertEquals(20, items.get(0).get("quantity").asInt());
        org.junit.jupiter.api.Assertions.assertEquals("LATE", items.get(1).get("batchNumber").asText());
        org.junit.jupiter.api.Assertions.assertEquals(10, items.get(1).get("quantity").asInt());
    }

    @Test
    void expiredMedicineCannotBeSold() throws Exception {
        long id = newMedicine("OLD1", 40, today.minusDays(3), 5);
        mvc.perform(post("/api/sales").with(admin).contentType(MediaType.APPLICATION_JSON).content(sale(id, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("OLD1")))
                .andExpect(jsonPath("$.message", containsString("expired")));
        // stock untouched and the batch is listed as expired
        mvc.perform(get("/api/medicines/expired").with(admin))
                .andExpect(jsonPath("$[?(@.batchNumber=='OLD1')]", hasSize(1)));
    }

    @Test
    void failedSaleRollsBackEarlierLines() throws Exception {
        long good = newMedicine("OK1", 30, today.plusDays(100), 5);
        long bad = newMedicine("OLD2", 30, today.minusDays(1), 5);
        String body = "{\"items\":[{\"medicineId\":" + good + ",\"quantity\":10},{\"medicineId\":" + bad + ",\"quantity\":1}]}";
        mvc.perform(post("/api/sales").with(admin).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/medicines/" + good).with(admin)).andExpect(jsonPath("$.stock").value(30));
    }

    @Test
    void insufficientStockIsRejected() throws Exception {
        long id = newMedicine("I1", 5, today.plusDays(100), 1);
        mvc.perform(post("/api/sales").with(admin).contentType(MediaType.APPLICATION_JSON).content(sale(id, 6)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Insufficient")));
    }

    @Test
    void lowStockAndExpiringEndpointsReportTheRightBatches() throws Exception {
        long low = newMedicine("LOW1", 3, today.plusDays(10), 10);
        mvc.perform(get("/api/medicines/low-stock").with(admin))
                .andExpect(jsonPath("$[?(@.id==" + low + ")]", hasSize(1)));
        mvc.perform(get("/api/medicines/expiring?days=30").with(admin))
                .andExpect(jsonPath("$[?(@.batchNumber=='LOW1')].status", contains("CRITICAL")));
        mvc.perform(get("/api/medicines/expiring?days=5").with(admin))
                .andExpect(jsonPath("$[?(@.batchNumber=='LOW1')]", hasSize(0)));
    }

    @Test
    void dailyReportIncludesTodaysSale() throws Exception {
        long id = newMedicine("R1", 20, today.plusDays(100), 1);
        mvc.perform(post("/api/sales").with(admin).contentType(MediaType.APPLICATION_JSON).content(sale(id, 2)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/reports/daily-sales?date=" + today).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBills", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.topMedicines[?(@.quantity>=2)]", not(empty())));
    }

    @Test
    void cashierCanSellButCannotEditStockOrReadAuditLog() throws Exception {
        long id = newMedicine("C1", 20, today.plusDays(100), 1);
        mvc.perform(post("/api/sales").with(cashier).contentType(MediaType.APPLICATION_JSON).content(sale(id, 1)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.soldBy").value("cashier"));
        mvc.perform(post("/api/medicines").with(cashier).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\",\"price\":1}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/audit-log").with(cashier)).andExpect(status().isForbidden());
        mvc.perform(get("/api/audit-log").with(admin)).andExpect(status().isOk());
    }

    @Test
    void unknownMedicineReturns404() throws Exception {
        mvc.perform(get("/api/medicines/999999").with(admin)).andExpect(status().isNotFound());
    }

    @Test
    void duplicateBatchNumberIsRejected() throws Exception {
        long id = newMedicine("D1", 10, today.plusDays(100), 1);
        mvc.perform(post("/api/medicines/" + id + "/batches").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"batchNumber\":\"D1\",\"quantity\":5,\"expiryDate\":\"" + today.plusDays(50) + "\"}"))
                .andExpect(status().isBadRequest());
    }
}
