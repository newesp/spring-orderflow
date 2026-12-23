package com.orderflow.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.security.AdminPrincipal;
import com.orderflow.security.JwtTokenService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.flyway.baseline-version=0",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "app.redis.enabled=true",
        "app.redis.dashboard-cache-ttl-seconds=60",
        "app.redis.rate-limit.login-max-requests=3",
        "app.redis.rate-limit.login-window-seconds=60",
        "app.admin.demo.enabled=true",
        "app.admin.demo.email=demo@example.com",
        "app.admin.demo.password=demo-password-123"
})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class RedisPostgresTestcontainersIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"))
            .withDatabaseName("orderflow")
            .withUsername("orderflow")
            .withPassword("orderflow")
            .withInitScript("postgres-test-init.sql");

    @Container
    static final GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void registerDynamicProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.url", () -> "redis://" + redis.getHost() + ":" + redis.getMappedPort(6379));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private String demoToken;
    private UUID pendingOrderId;

    @BeforeEach
    void setUp() {
        stringRedisTemplate.getConnectionFactory().getConnection().serverCommands().flushDb();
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
                productId, "職人手沖濾杯咖啡禮盒", "artisan-coffee-set", "desc", 1680, true, true, false
        );

        UUID customerId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO auth.users (id, email) VALUES (?, ?)", customerId, "alice@example.com");
        jdbcTemplate.update("INSERT INTO public.profiles (id, display_name, role) VALUES (?, ?, ?)",
                customerId, "陳志明", "customer");

        pendingOrderId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO public.orders (id, user_id, status, total) VALUES (?, ?, ?, ?)",
                pendingOrderId, customerId, "pending", 1680
        );
        jdbcTemplate.update(
                "INSERT INTO public.order_items (order_id, product_id, product_name, unit_price, quantity) VALUES (?, ?, ?, ?, ?)",
                pendingOrderId, productId, "職人手沖濾杯咖啡禮盒", 1680, 1
        );
    }

    @Test
    void dashboardUsesRedisCacheAndEvictsAfterOrderStatusCommit() throws Exception {
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);

        // 1. Cache miss -> 6 SQL statements
        stats.clear();
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pending_orders").value(1))
                .andExpect(jsonPath("$.data.processing_orders").value(0))
                .andExpect(jsonPath("$.data.total_revenue").value(0));
        assertThat(stats.getPrepareStatementCount()).isEqualTo(6L);

        // 2. Cache hit -> 0 SQL statements
        stats.clear();
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pending_orders").value(1))
                .andExpect(jsonPath("$.data.total_revenue").value(0));
        assertThat(stats.getPrepareStatementCount()).isEqualTo(0L);

        // 3. Order transition -> afterCommit evicts dashboard cache
        mockMvc.perform(patch("/api/admin/orders/{id}/status", pendingOrderId)
                        .header("Authorization", "Bearer " + demoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"processing\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("processing"));

        // 4. Reloads fresh metrics from PostgreSQL
        stats.clear();
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pending_orders").value(0))
                .andExpect(jsonPath("$.data.processing_orders").value(1))
                .andExpect(jsonPath("$.data.total_revenue").value(1680));
        assertThat(stats.getPrepareStatementCount()).isEqualTo(6L);
    }

    @Test
    void logoutPersistsJtiBlacklistInRedisAndRevokesJwt() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/admin/login")
                        .header("X-Forwarded-For", "198.51.100.10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "demo@example.com",
                                  "password": "demo-password-123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode body = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = body.path("data").path("access_token").asText();
        String jti = jwtTokenService.parseTokenDetails(token).orElseThrow().jti();

        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        Long ttl = stringRedisTemplate.getExpire("orderflow:auth:blacklist:" + jti);
        assertThat(ttl).isNotNull().isPositive();

        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginLuaSlidingWindowRateLimiterEnforcesLimitInRealRedis() throws Exception {
        String ip = "198.51.100.77";
        String payload = """
                {
                  "email": "demo@example.com",
                  "password": "wrong-password"
                }
                """;

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/admin/login")
                            .header("X-Forwarded-For", ip)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/admin/login")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.success").value(false));
    }
}
