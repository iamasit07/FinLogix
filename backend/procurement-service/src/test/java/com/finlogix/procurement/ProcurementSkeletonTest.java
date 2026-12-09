package com.finlogix.procurement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zaxxer.hikari.HikariDataSource;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProcurementSkeletonTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    @Qualifier("authPolicyRestClient")
    private RestClient authPolicyRestClient;

    @Autowired
    @Qualifier("inventoryRestClient")
    private RestClient inventoryRestClient;

    @Autowired
    @Qualifier("governanceRestClient")
    private RestClient governanceRestClient;

    @Test
    @DisplayName("Boots context with Hikari pool-size 5 and outbound RestClients")
    void contextLoadsWithExpectedPoolAndRestClients() {
        HikariDataSource hikari = (HikariDataSource) dataSource;
        assertEquals(5, hikari.getMaximumPoolSize());
        assertEquals("procurement-test-hikari-pool", hikari.getPoolName());
        assertNotNull(authPolicyRestClient);
        assertNotNull(inventoryRestClient);
        assertNotNull(governanceRestClient);
    }

    @Test
    @DisplayName("Exposes public health endpoint and protects /api/v1 and /internal/v1 routes")
    void healthEndpointAndSecurityInterceptorsWork() throws Exception {
        mockMvc.perform(get("/api/v1/procurement/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("procurement-service"))
                .andExpect(jsonPath("$.port").value(8023))
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/v1/purchase-orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(post("/internal/v1/purchase-orders/" + UUID.randomUUID() + "/decision"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }
}
