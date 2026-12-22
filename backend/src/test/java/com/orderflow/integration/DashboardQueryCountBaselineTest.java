package com.orderflow.integration;

import com.orderflow.security.AdminPrincipal;
import com.orderflow.security.JwtTokenService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardQueryCountBaselineTest {

    private static final Logger log = LoggerFactory.getLogger(DashboardQueryCountBaselineTest.class);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private String demoToken;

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

        UUID productId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO public.products (id, name, slug, description, price, featured, active, is_digital) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                productId, "職人手沖濾杯咖啡禮盒", "artisan-pour-over-coffee-set", "測試商品", 1000, true, true, false
        );

        UUID customerId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO auth.users (id, email) VALUES (?, ?)", customerId, "alice@example.com");
        jdbcTemplate.update("INSERT INTO public.profiles (id, display_name, role) VALUES (?, ?, ?)",
                customerId, "陳志明", "customer");

        String[] statuses = {"pending", "processing", "received", "completed", "cancelled"};
        for (int i = 0; i < 10; i++) {
            UUID orderId = UUID.randomUUID();
            String status = statuses[i % statuses.length];
            jdbcTemplate.update(
                    "INSERT INTO public.orders (id, user_id, status, total) VALUES (?, ?, ?, ?)",
                    orderId, customerId, status, 1000
            );
            jdbcTemplate.update(
                    "INSERT INTO public.order_items (order_id, product_id, product_name, unit_price, quantity) VALUES (?, ?, ?, ?, ?)",
                    orderId, productId, "職人手沖濾杯咖啡禮盒", 1000, 1
            );
        }
    }

    @Test
    void dashboardBaselinePreparedStatementCountIsMeasured() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.total_products").value(1))
                .andExpect(jsonPath("$.data.total_customers").value(1))
                .andExpect(jsonPath("$.data.total_orders").value(10))
                .andExpect(jsonPath("$.data.total_revenue").value(6000))
                .andExpect(jsonPath("$.data.recent_orders.length()").value(6));

        long preparedStatements = statistics.getPrepareStatementCount();
        long queryExecutions = statistics.getQueryExecutionCount();

        log.info("[STAGE-1] GET /api/admin/dashboard preparedStatements={}, queryExecutions={}",
                preparedStatements, queryExecutions);

        // Stage 1 (down from 12 baseline):
        // 1 product stats + 1 profile count + 1 order stats + 1 recent order IDs (DB LIMIT) + 1 recent orders w/ items + 1 customer batch = 6 SQL statements
        assertThat(preparedStatements).isEqualTo(6L);
    }
}
