package com.finlogix.common.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finlogix.common.web.FinLogixCommonConfig;
import com.finlogix.common.web.FinLogixWebMvcConfigurer;
import com.finlogix.common.web.GlobalExceptionHandler;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(classes = InternalServiceAuthInterceptorTest.TestMvcConfig.class,
        properties = "finlogix.internal.service-key=test-internal-key-2026")
@AutoConfigureMockMvc
class InternalServiceAuthInterceptorTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Allows /internal/v1/** requests carrying valid X-Internal-Service-Key")
    void allowsValidInternalServiceKey() throws Exception {
        mockMvc.perform(get("/internal/v1/ping")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, "test-internal-key-2026"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.internal").value(true));
    }

    @Test
    @DisplayName("Rejects /internal/v1/** requests with missing, blank, or mismatched key with 401")
    void rejectsMissingOrInvalidInternalServiceKey() throws Exception {
        mockMvc.perform(get("/internal/v1/ping"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/internal/v1/ping"));

        mockMvc.perform(get("/internal/v1/ping")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, "   "))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(get("/internal/v1/ping")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, "wrong-key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({FinLogixCommonConfig.class, FinLogixWebMvcConfigurer.class, GlobalExceptionHandler.class,
            InternalPingController.class})
    static class TestMvcConfig {
    }

    @RestController
    static class InternalPingController {

        @GetMapping("/internal/v1/ping")
        Map<String, Object> ping() {
            return Map.of("internal", true);
        }
    }
}
