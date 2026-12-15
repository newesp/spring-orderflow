package com.orderflow.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.security.AdminPrincipal;
import com.orderflow.security.JwtTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminOrderFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String demoToken;
    private String formalAdminToken;
    private UUID customerId;
    private UUID pendingOrderId;
    private UUID receivedOrderId;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("DELETE FROM public.integration_logs");
        jdbcTemplate.execute("DELETE FROM public.order_items");
        jdbcTemplate.execute("DELETE FROM public.orders");
        jdbcTemplate.execute("DELETE FROM public.products");
        jdbcTemplate.execute("DELETE FROM public.profiles");
        jdbcTemplate.execute("DELETE FROM auth.users");

        demoToken = jwtTokenService.issueToken(new AdminPrincipal(
                "demo-admin-session", "demo@example.com", "Demo Admin", "admin", true
        ));
        formalAdminToken = jwtTokenService.issueToken(new AdminPrincipal(
                UUID.randomUUID().toString(), "boss@orderflow.io", "Formal Admin", "admin", false
        ));

        customerId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO auth.users (id, email) VALUES (?, ?)", customerId, "alice@example.com");
        jdbcTemplate.update("INSERT INTO public.profiles (id, display_name, role) VALUES (?, ?, ?)",
                customerId, "Alice Chen", "customer");

        pendingOrderId = UUID.randomUUID();
        receivedOrderId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO public.orders (id, user_id, status, total) VALUES (?, ?, ?, ?)",
                pendingOrderId, customerId, "pending", 1200);
        jdbcTemplate.update("INSERT INTO public.orders (id, user_id, status, total) VALUES (?, ?, ?, ?)",
                receivedOrderId, customerId, "received", 800);
        jdbcTemplate.update("INSERT INTO public.order_items (order_id, product_name, unit_price, quantity) VALUES (?, ?, ?, ?)",
                pendingOrderId, "Coffee Dripper", 600, 2);
    }

    @Test
    void productCrudLogsUpdatesAndBlocksDemoAdminDelete() throws Exception {
        // 1. Create product (slug auto-generated)
        MvcResult createResult = mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + demoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ceramic Pour Over",
                                  "price": 1280,
                                  "image_url": "https://example.com/p.jpg",
                                  "featured": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.slug").value("ceramic-pour-over"))
                .andExpect(jsonPath("$.data.active").value(true))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String productId = created.path("data").path("id").asText();

        // 2. Update product -> writes product.updated integration log
        mockMvc.perform(put("/api/admin/products/{id}", productId)
                        .header("Authorization", "Bearer " + demoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ceramic Pour Over V2",
                                  "slug": "ceramic-pour-over",
                                  "price": 1480,
                                  "active": true,
                                  "featured": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.price").value(1480));

        // 3. Toggle status
        mockMvc.perform(patch("/api/admin/products/{id}/status", productId)
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        // 4. Demo admin delete must be blocked with 403
        mockMvc.perform(delete("/api/admin/products/{id}", productId)
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        // 5. Formal admin delete succeeds
        mockMvc.perform(delete("/api/admin/products/{id}", productId)
                        .header("Authorization", "Bearer " + formalAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 6. Verify product.updated logs recorded
        mockMvc.perform(get("/api/admin/integration-logs")
                        .param("event_type", "product.updated")
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));
    }

    @Test
    void orderStateMachineEnforcesDirectionalRulesAndLogsAuditEvents() throws Exception {
        // pending -> processing (valid)
        mockMvc.perform(patch("/api/admin/orders/{id}/status", pendingOrderId)
                        .header("Authorization", "Bearer " + demoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"processing\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("processing"));

        // processing -> received (illegal for admin -> 422)
        mockMvc.perform(patch("/api/admin/orders/{id}/status", pendingOrderId)
                        .header("Authorization", "Bearer " + demoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"received\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.success").value(false));

        // received -> completed (valid)
        mockMvc.perform(patch("/api/admin/orders/{id}/status", receivedOrderId)
                        .header("Authorization", "Bearer " + demoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"completed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("completed"));

        // completed -> cancelled (terminal rollback -> 422)
        mockMvc.perform(patch("/api/admin/orders/{id}/status", receivedOrderId)
                        .header("Authorization", "Bearer " + demoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"cancelled\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Integration logs should have 2 order.status_changed entries
        mockMvc.perform(get("/api/admin/integration-logs")
                        .param("event_type", "order.status_changed")
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));
    }

    @Test
    void dashboardAndCustomerLtvReturnAccurateAggregations() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_customers").value(1))
                .andExpect(jsonPath("$.data.total_orders").value(2))
                .andExpect(jsonPath("$.data.pending_orders").value(1))
                .andExpect(jsonPath("$.data.received_orders").value(1))
                .andExpect(jsonPath("$.data.total_revenue").value(800))
                .andExpect(jsonPath("$.data.formatted_total_revenue").value("NT$ 800"));

        mockMvc.perform(get("/api/admin/customers")
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].display_name").value("Alice Chen"))
                .andExpect(jsonPath("$.data.items[0].orders_count").value(2))
                .andExpect(jsonPath("$.data.items[0].total_spent").value(800));

        mockMvc.perform(get("/api/admin/customers/{id}", customerId)
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orders.length()").value(2))
                .andExpect(jsonPath("$.data.formatted_total_spent").value("NT$ 800"));
    }
}
