package com.lnct.pharmacy.controller;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lnct.pharmacy.repository.AdminRepository;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

/** End-to-end tests: real Spring context, security and an in-memory H2 database. */
@SpringBootTest
@AutoConfigureMockMvc
class PharmacyApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AdminRepository admins;

    private final RequestPostProcessor admin = request -> {
        MockHttpServletRequest authenticated = user("admin").roles("ADMIN").postProcessRequest(request);
        return csrf().postProcessRequest(authenticated);
    };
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
        mvc.perform(get("/api/medicines")).andExpect(status().isUnauthorized()).andExpect(header().doesNotExist("WWW-Authenticate"));
        mvc.perform(get("/api/alerts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(content().string(containsString("Email address")));
        mvc.perform(get("/register")).andExpect(status().isOk());
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void localBrandImagesAreAvailableBeforeAndAfterLogin() throws Exception {
        String[] assets = {
            "/images/medsync-logo.png",
            "/images/medsync-logo-horizontal.png",
            "/images/medsync-mark.png",
            "/images/favicon.png"
        };
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/medsync-logo.png")));
        mvc.perform(get("/register")).andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/medsync-logo.png")));
        for (String asset : assets) {
            MvcResult image = mvc.perform(get(asset)).andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.IMAGE_PNG)).andReturn();
            org.junit.jupiter.api.Assertions.assertTrue(image.getResponse().getContentAsByteArray().length > 8);
        }

        String email = "branding-" + UUID.randomUUID() + "@example.com";
        register("Branding Store", email, "BrandingPass123!");
        MockHttpSession session = login(email, "BrandingPass123!");
        for (String asset : assets) {
            mvc.perform(get(asset).session(session)).andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.IMAGE_PNG));
        }
    }

    @Test
    void separateStoresLoginLogoutAndRemainIsolated() throws Exception {
        String suffix=UUID.randomUUID().toString().substring(0,8);
        String email1="one-"+suffix+"@example.com", email2="two-"+suffix+"@example.com";
        String password="SecretPass123!";
        register("Store One "+suffix,email1,password);
        register("Store Two "+suffix,email2,password);
        long firstStoreId=admins.findByEmailIgnoreCase(email1).orElseThrow().getStore().getId();
        long secondStoreId=admins.findByEmailIgnoreCase(email2).orElseThrow().getStore().getId();

        MockHttpSession first=login(email1,password);
        mvc.perform(get("/api/store/current").session(first)).andExpect(status().isOk())
                .andExpect(jsonPath("$.shopName").value("Store One "+suffix));
        mvc.perform(get("/").session(first)).andExpect(status().isOk()).andExpect(header().string("Cache-Control", containsString("no-store")));
        String created=mvc.perform(post("/api/medicines").session(first).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Private-"+suffix+"\",\"price\":10.00,\"reorderLevel\":1,\"batchNumber\":\"P-"+suffix+"\",\"quantity\":5,\"expiryDate\":\""+today.plusDays(30)+"\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long privateMedicine=json.readTree(created).get("id").asLong();
        mvc.perform(get("/api/reports/dashboard").session(first)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMedicines").value(1));
        mvc.perform(post("/api/sales").session(first).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"medicineId\":"+privateMedicine+",\"quantity\":1},{\"medicineId\":999999,\"quantity\":1}]}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/medicines/"+privateMedicine).session(first)).andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(5));
        String firstSale=mvc.perform(post("/api/sales").session(first).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(sale(privateMedicine,1)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String firstBill=json.readTree(firstSale).get("billNumber").asText();
        org.junit.jupiter.api.Assertions.assertEquals("BILL-"+firstStoreId+"-000001",firstBill);
        String nextFirstSale=mvc.perform(post("/api/sales").session(first).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(sale(privateMedicine,1)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertEquals("BILL-"+firstStoreId+"-000002",
                json.readTree(nextFirstSale).get("billNumber").asText());

        MvcResult logout=mvc.perform(post("/logout").session(first).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?logout")).andReturn();
        org.junit.jupiter.api.Assertions.assertNotNull(logout.getResponse().getCookie("JSESSIONID"));
        mvc.perform(get("/").session(first)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/api/medicines").session(first)).andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("WWW-Authenticate"));

        MockHttpSession second=login(email2,password);
        mvc.perform(get("/api/store/current").session(second)).andExpect(status().isOk())
                .andExpect(jsonPath("$.shopName").value("Store Two "+suffix));
        mvc.perform(get("/api/reports/dashboard").session(second)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMedicines").value(0));
        String secondMedicine=mvc.perform(post("/api/medicines").session(second).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Private-2-"+suffix+"\",\"price\":10.00,\"reorderLevel\":1,\"batchNumber\":\"P2-"+suffix+"\",\"quantity\":5,\"expiryDate\":\""+today.plusDays(30)+"\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long secondMedicineId=json.readTree(secondMedicine).get("id").asLong();
        String secondSale=mvc.perform(post("/api/sales").session(second).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(sale(secondMedicineId,1)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String secondBill=json.readTree(secondSale).get("billNumber").asText();
        org.junit.jupiter.api.Assertions.assertEquals("BILL-"+secondStoreId+"-000001",secondBill);
        org.junit.jupiter.api.Assertions.assertNotEquals(firstBill,secondBill,
                "Store ID in the bill number should make bills globally unique");
        mvc.perform(get("/api/medicines/"+privateMedicine).session(second))
                .andExpect(status().isNotFound());
    }

    @Test
    void auditLogReturnsStoreScopedDtosAndEmptyLists() throws Exception {
        String suffix=UUID.randomUUID().toString().substring(0,8);
        String firstEmail="audit-one-"+suffix+"@example.com";
        String secondEmail="audit-two-"+suffix+"@example.com";
        String password="SecretPass123!";
        register("Audit Store One "+suffix,firstEmail,password);
        register("Audit Store Two "+suffix,secondEmail,password);

        MockHttpSession first=login(firstEmail,password);
        mvc.perform(get("/api/audit-log").session(first)).andExpect(status().isOk()).andExpect(content().json("[]"));
        String medicineName="AuditPrivate-"+suffix;
        String created=mvc.perform(post("/api/medicines").session(first).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\""+medicineName+"\",\"price\":10.00,\"reorderLevel\":1,\"batchNumber\":\"AUD-"+suffix+"\",\"quantity\":5,\"expiryDate\":\""+today.plusDays(60)+"\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long medicineId=json.readTree(created).get("id").asLong();
        mvc.perform(post("/api/sales").session(first).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(sale(medicineId,1)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/audit-log").session(first)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].action", containsInAnyOrder("MEDICINE_ADDED", "STOCK_ADDED", "SALE", "STOCK_ADJUSTED")))
                .andExpect(jsonPath("$[0].createdAt", notNullValue()))
                .andExpect(jsonPath("$[0].performedBy", is(firstEmail)))
                .andExpect(jsonPath("$[0].store").doesNotExist());

        MockHttpSession second=login(secondEmail,password);
        mvc.perform(get("/api/audit-log").session(second)).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void alertsAreCalculatedForOnlyTheSignedInStore() throws Exception {
        String suffix=UUID.randomUUID().toString().substring(0,8);
        String firstEmail="alerts-one-"+suffix+"@example.com";
        String secondEmail="alerts-two-"+suffix+"@example.com";
        String password="SecretPass123!";
        register("Alerts Store One "+suffix,firstEmail,password);
        register("Alerts Store Two "+suffix,secondEmail,password);

        MockHttpSession first=login(firstEmail,password);
        mvc.perform(get("/alerts").session(first)).andExpect(status().isOk());
        mvc.perform(post("/api/medicines").session(first).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"LowAlert-"+suffix+"\",\"price\":10.00,\"reorderLevel\":5,\"batchNumber\":\"LOW-"+suffix+"\",\"quantity\":3,\"expiryDate\":\""+today.plusDays(10)+"\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/medicines").session(first).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"ExpiredAlert-"+suffix+"\",\"price\":10.00,\"reorderLevel\":1,\"batchNumber\":\"OLD-"+suffix+"\",\"quantity\":2,\"expiryDate\":\""+today.minusDays(2)+"\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/alerts").session(first)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lowStockCount").value(1))
                .andExpect(jsonPath("$.outOfStockCount").value(1))
                .andExpect(jsonPath("$.expiringSoonCount").value(1))
                .andExpect(jsonPath("$.expiredCount").value(1))
                .andExpect(jsonPath("$.alerts", hasSize(4)))
                .andExpect(jsonPath("$.alerts[0].priority").value("CRITICAL"));

        MockHttpSession second=login(secondEmail,password);
        mvc.perform(get("/api/alerts").session(second)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lowStockCount").value(0))
                .andExpect(jsonPath("$.outOfStockCount").value(0))
                .andExpect(jsonPath("$.expiringSoonCount").value(0))
                .andExpect(jsonPath("$.expiredCount").value(0))
                .andExpect(jsonPath("$.alerts", hasSize(0)));
        mvc.perform(post("/api/medicines").session(second).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"OwnAlert-"+suffix+"\",\"price\":10.00,\"reorderLevel\":1}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/alerts").session(second)).andExpect(status().isOk())
                .andExpect(jsonPath("$.outOfStockCount").value(1))
                .andExpect(jsonPath("$.alerts[0].medicineName").value("OwnAlert-"+suffix));
    }

    private void register(String shop, String email, String password) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shopName\":\""+shop+"\",\"email\":\""+email+"\",\"password\":\""+password+"\"}"))
                .andExpect(status().isCreated());
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result=mvc.perform(post("/login").with(csrf()).param("username",email).param("password",password))
                .andExpect(status().is3xxRedirection()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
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
