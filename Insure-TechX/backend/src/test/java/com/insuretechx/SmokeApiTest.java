package com.insuretechx;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SmokeApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private JsonNode loginData(String username) throws Exception {
        MvcResult login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk()).andReturn();
        JsonNode data = data(login);
        assertThat(data.path("accessToken").asText()).isNotBlank();
        return data;
    }

    private String login(String username) throws Exception {
        return loginData(username).path("accessToken").asText();
    }

    private JsonNode data(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    @Test
    void loginAndCoreEndpointsWork() throws Exception {
        String token = login("admin");
        long customerUserId = loginData("customer").path("userId").asLong();

        MvcResult dash = mvc.perform(get("/api/analytics/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        JsonNode d = data(dash);
        assertThat(d.path("totalCustomers").asInt()).isGreaterThan(0);
        assertThat(d.path("productPerformance").isArray()).isTrue();

        mvc.perform(get("/api/products/catalog").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/api/policies").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/api/claims").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        mvc.perform(get("/api/policies").param("status", "NOT_A_STATUS")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/risk/assess").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/register/customer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"bad-register\",\"email\":\"invalid\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/customers/1/status").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"NOT_A_STATUS\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/claims/1/assign").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"officerId\":9}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/customers/1/assign").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agentUserId\":" + customerUserId + "}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/customers/1/verify").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/policies/1/reject").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/documents/1/review").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/products/1/active").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/payments/reconcile").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/notifications").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/auth/users/1/enabled").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void customerAccessIsScopedAndRoleRestricted() throws Exception {
        JsonNode login = loginData("customer");
        String token = login.path("accessToken").asText();
        long customerId = login.path("customerId").asLong();
        assertThat(customerId).isPositive();

        MvcResult dash = mvc.perform(get("/api/analytics/customer-dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        assertThat(data(dash).path("totalPolicies").isNumber()).isTrue();

        MvcResult mine = mvc.perform(get("/api/policies/mine").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        for (JsonNode policy : data(mine)) {
            assertThat(policy.path("riskCategory").isTextual()).isTrue();
        }
        mvc.perform(get("/api/claims/mine").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/api/analytics/customer/" + customerId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/analytics/customer/" + (customerId + 1)).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/products").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SMOKE-DENY\",\"name\":\"Denied\",\"type\":\"HEALTH\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/payments").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/info")).andExpect(status().isOk());
        mvc.perform(get("/actuator/metrics").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerDocumentsAreOwnerScoped() throws Exception {
        JsonNode login = loginData("customer");
        String token = login.path("accessToken").asText();
        long customerId = login.path("customerId").asLong();

        MockMultipartFile file = new MockMultipartFile(
                "file", "identity.txt", "text/plain", "demo identity".getBytes());

        MvcResult uploaded = mvc.perform(multipart("/api/documents/upload").file(file)
                        .param("ownerType", "CUSTOMER")
                        .param("ownerId", String.valueOf(customerId))
                        .param("category", "IDENTITY_PROOF")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        long documentId = data(uploaded).path("id").asLong();
        assertThat(documentId).isPositive();

        mvc.perform(get("/api/documents").param("ownerType", "CUSTOMER")
                        .param("ownerId", String.valueOf(customerId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/documents").param("ownerType", "CUSTOMER")
                        .param("ownerId", String.valueOf(customerId + 1))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/documents/" + documentId + "/download")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        MockMultipartFile unsupported = new MockMultipartFile(
                "file", "payload.exe", "application/octet-stream", "bad".getBytes());
        mvc.perform(multipart("/api/documents/upload").file(unsupported)
                        .param("ownerType", "CUSTOMER")
                        .param("ownerId", String.valueOf(customerId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        MockMultipartFile mismatched = new MockMultipartFile(
                "file", "claim.pdf", "text/plain", "not really a pdf".getBytes());
        mvc.perform(multipart("/api/documents/upload").file(mismatched)
                        .param("ownerType", "CUSTOMER")
                        .param("ownerId", String.valueOf(customerId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void claimLifecycleAndTimelineAccessAreEnforced() throws Exception {
        JsonNode customerLogin = loginData("customer");
        String customerToken = customerLogin.path("accessToken").asText();
        long customerId = customerLogin.path("customerId").asLong();

        JsonNode policies = data(mvc.perform(get("/api/policies/mine")
                .header("Authorization", "Bearer " + customerToken)).andExpect(status().isOk()).andReturn());
        JsonNode activePolicy = null;
        for (JsonNode policy : policies) {
            if ("ACTIVE".equals(policy.path("status").asText())) {
                activePolicy = policy;
                break;
            }
        }
        assertThat(activePolicy).as("demo customer should have an active policy").isNotNull();
        long policyId = activePolicy.path("id").asLong();

        String body = "{\"policyId\":" + policyId + ",\"claimCategory\":\"Health\","
                + "\"incidentDate\":\"" + java.time.LocalDate.now().minusDays(1) + "\","
                + "\"description\":\"Smoke test claim\",\"incidentLocation\":\"Test Lab\","
                + "\"amountClaimed\":5000}";
        JsonNode claim = data(mvc.perform(post("/api/claims").header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn());
        long claimId = claim.path("id").asLong();
        assertThat(claim.path("status").asText()).isEqualTo("SUBMITTED");
        assertThat(claim.path("riskCategory").isTextual()).isTrue();

        mvc.perform(get("/api/claims/" + claimId + "/timeline").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        String adminToken = login("admin");
        JsonNode claims = data(mvc.perform(get("/api/claims").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn()).path("content");
        Long foreignClaimId = null;
        for (JsonNode other : claims) {
            if (other.path("customerId").asLong() != customerId) {
                foreignClaimId = other.path("id").asLong();
                break;
            }
        }
        assertThat(foreignClaimId).as("seed data should include another customer's claim").isNotNull();
        mvc.perform(get("/api/claims/" + foreignClaimId + "/timeline")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        String claimsToken = login("claims");
        mvc.perform(patch("/api/claims/" + claimId + "/register").header("Authorization", "Bearer " + claimsToken))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/claims/" + claimId + "/investigate").header("Authorization", "Bearer " + claimsToken))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/claims/" + claimId + "/review").header("Authorization", "Bearer " + claimsToken))
                .andExpect(status().isOk());
        JsonNode approved = data(mvc.perform(patch("/api/claims/" + claimId + "/approve")
                        .header("Authorization", "Bearer " + claimsToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approvedAmount\":1000,\"reason\":\"Smoke approval\"}"))
                .andExpect(status().isOk()).andReturn());
        assertThat(approved.path("status").asText()).isEqualTo("APPROVED");

        String financeToken = login("finance");
        JsonNode settled = data(mvc.perform(patch("/api/claims/" + claimId + "/settle")
                        .header("Authorization", "Bearer " + financeToken))
                .andExpect(status().isOk()).andReturn());
        assertThat(settled.path("status").asText()).isEqualTo("SETTLED");

        JsonNode closed = data(mvc.perform(patch("/api/claims/" + claimId + "/close")
                        .header("Authorization", "Bearer " + claimsToken))
                .andExpect(status().isOk()).andReturn());
        assertThat(closed.path("status").asText()).isEqualTo("CLOSED");
    }

    @Test
    void premiumQuotesAreCustomerScoped() throws Exception {
        JsonNode login = loginData("customer");
        String token = login.path("accessToken").asText();
        long customerId = login.path("customerId").asLong();

        JsonNode catalog = data(mvc.perform(get("/api/products/catalog").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn());
        long productId = catalog.get(0).path("id").asLong();

        mvc.perform(post("/api/premium/quote").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId + ",\"customerId\":" + (customerId + 1) + "}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/premium/quote").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId + ",\"customerId\":" + customerId + "}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/premium/quotes/customer/" + (customerId + 1))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/premium/quotes/customer/" + customerId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void paymentValidationAndRefundLimitsAreEnforced() throws Exception {
        JsonNode customerLogin = loginData("customer");
        String customerToken = customerLogin.path("accessToken").asText();
        JsonNode policies = data(mvc.perform(get("/api/policies/mine")
                .header("Authorization", "Bearer " + customerToken)).andExpect(status().isOk()).andReturn());
        long policyId = policies.get(0).path("id").asLong();

        mvc.perform(post("/api/payments/premium").header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyId\":" + policyId + ",\"amount\":-5,\"method\":\"CARD\"}"))
                .andExpect(status().isBadRequest());

        JsonNode payment = data(mvc.perform(post("/api/payments/premium")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyId\":" + policyId + ",\"amount\":100,\"method\":\"CARD\"}"))
                .andExpect(status().isOk()).andReturn());
        long paymentId = payment.path("id").asLong();

        String financeToken = login("finance");
        mvc.perform(post("/api/payments/" + paymentId + "/refund")
                        .header("Authorization", "Bearer " + financeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":60,\"reason\":\"Smoke partial refund\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/payments/" + paymentId + "/refund")
                        .header("Authorization", "Bearer " + financeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":60,\"reason\":\"Exceeds remaining\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void notificationsCanOnlyBeMarkedReadByTheirOwner() throws Exception {
        JsonNode customerLogin = loginData("customer");
        String customerToken = customerLogin.path("accessToken").asText();
        JsonNode notifications = data(mvc.perform(get("/api/notifications")
                .header("Authorization", "Bearer " + customerToken)).andExpect(status().isOk()).andReturn());
        assertThat(notifications.size()).isGreaterThan(0);
        long notificationId = notifications.get(0).path("id").asLong();

        String claimsToken = login("claims");
        mvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header("Authorization", "Bearer " + claimsToken))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
    }

    @Test
    void productCodeAndVersionAreUnique() throws Exception {
        String token = login("admin");
        MvcResult catalog = mvc.perform(get("/api/products/catalog").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        JsonNode products = data(catalog);
        assertThat(products.isArray()).isTrue();
        assertThat(products.size()).isGreaterThan(0);
        String code = products.get(0).path("code").asText();

        mvc.perform(post("/api/products").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"name\":\"Duplicate\",\"type\":\"HEALTH\","
                                + "\"basePremium\":100,\"sumInsuredMin\":1000,\"sumInsuredMax\":10000,"
                                + "\"defaultTermMonths\":12}"))
                .andExpect(status().isConflict());
    }
}
