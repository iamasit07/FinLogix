package com.finlogix.authpolicy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finlogix.common.security.JwtTokenProvider;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthPolicySkeletonTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("Boots context with Hikari pool-size 5 and common JWT plumbing")
    void contextLoadsWithExpectedPoolConfig() {
        assertNotNull(jwtTokenProvider);
        HikariDataSource hikari = (HikariDataSource) dataSource;
        assertEquals(5, hikari.getMaximumPoolSize());
        assertEquals("auth-policy-test-hikari-pool", hikari.getPoolName());
    }

    @Test
    @DisplayName("Exposes public health endpoint and protects /api/v1 and /internal/v1 routes")
    void healthEndpointAndSecurityInterceptorsWork() throws Exception {
        mockMvc.perform(get("/api/v1/auth-policy/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("auth-policy-service"))
                .andExpect(jsonPath("$.port").value(8021))
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(get("/internal/v1/policy"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }
}
