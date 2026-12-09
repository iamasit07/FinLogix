package com.finlogix.governance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zaxxer.hikari.HikariDataSource;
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
class GovernanceSkeletonTest {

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
    @Qualifier("procurementRestClient")
    private RestClient procurementRestClient;

    @Autowired
    @Qualifier("salesRestClient")
    private RestClient salesRestClient;

    @Test
    @DisplayName("Boots context with Hikari pool-size 5 and outbound RestClients")
    void contextLoadsWithExpectedPoolAndRestClients() {
        HikariDataSource hikari = (HikariDataSource) dataSource;
        assertEquals(5, hikari.getMaximumPoolSize());
        assertEquals("governance-test-hikari-pool", hikari.getPoolName());
        assertNotNull(authPolicyRestClient);
        assertNotNull(inventoryRestClient);
        assertNotNull(procurementRestClient);
        assertNotNull(salesRestClient);
    }

    @Test
    @DisplayName("Exposes public health endpoint and protects /api/v1 and /internal/v1 routes")
    void healthEndpointAndSecurityInterceptorsWork() throws Exception {
        mockMvc.perform(get("/api/v1/governance/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("governance-service"))
                .andExpect(jsonPath("$.port").value(8025))
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/v1/approvals"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(post("/internal/v1/approvals"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }
}
