package com.finlogix.common.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.CreditLimitExceededException;
import com.finlogix.common.exceptions.DataAccessException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InsufficientStockException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.exceptions.UnauthorizedException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.JwtTokenProvider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(classes = GlobalExceptionHandlerTest.TestMvcConfig.class)
@AutoConfigureMockMvc
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String validToken() {
        return jwtTokenProvider.generateToken(UUID.randomUUID(), "owner@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));
    }

    @Test
    @DisplayName("Maps every FinLogix domain exception and optimistic lock exception to exact HTTP statuses")
    void mapsAllDomainAndConcurrencyExceptions() throws Exception {
        String bearer = "Bearer " + validToken();

        assertError("/api/v1/ex/unauthorized", bearer, 401, "UNAUTHORIZED");
        assertError("/api/v1/ex/forbidden", bearer, 403, "FORBIDDEN");
        assertError("/api/v1/ex/self-approval", bearer, 403, "SELF_APPROVAL_FORBIDDEN");
        assertError("/api/v1/ex/not-found", bearer, 404, "RESOURCE_NOT_FOUND");
        assertError("/api/v1/ex/duplicate", bearer, 409, "DUPLICATE_RESOURCE");
        assertError("/api/v1/ex/insufficient-stock", bearer, 409, "INSUFFICIENT_STOCK");
        assertError("/api/v1/ex/invalid-state", bearer, 409, "INVALID_STATE_TRANSITION");
        assertError("/api/v1/ex/optimistic-lock", bearer, 409, "OPTIMISTIC_LOCK_CONFLICT");
        assertError("/api/v1/ex/credit-limit", bearer, 422, "CREDIT_LIMIT_EXCEEDED");
        assertError("/api/v1/ex/business-rule", bearer, 422, "BUSINESS_RULE_VIOLATION");
        assertError("/api/v1/ex/validation", bearer, 400, "VALIDATION_ERROR");
    }

    @Test
    @DisplayName("Populates fieldErrors for Jakarta Bean Validation failures")
    void populatesFieldErrorsForMethodArgumentNotValid() throws Exception {
        String bearer = "Bearer " + validToken();

        mockMvc.perform(post("/api/v1/ex/validate-body")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"\",\"qty\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.sku").exists())
                .andExpect(jsonPath("$.fieldErrors.qty").exists());
    }

    @Test
    @DisplayName("Masks internal SQL/stack details on DataAccessException and unexpected 500 errors")
    void masksInternalDetailsOn500Errors() throws Exception {
        String bearer = "Bearer " + validToken();

        mockMvc.perform(get("/api/v1/ex/data-access")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.errorCode").value("DATA_ACCESS_ERROR"))
                .andExpect(jsonPath("$.message", not(containsString("SELECT * FROM"))));

        mockMvc.perform(get("/api/v1/ex/unexpected")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message", not(containsString("secret-stack-detail"))));
    }

    private void assertError(String path, String bearer, int expectedStatus, String expectedCode) throws Exception {
        mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.errorCode").value(expectedCode))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({FinLogixCommonConfig.class, FinLogixWebMvcConfigurer.class, GlobalExceptionHandler.class,
            ExceptionThrowingController.class})
    static class TestMvcConfig {
    }

    record SamplePayload(@NotBlank String sku, @Positive int qty) {
    }

    @RestController
    static class ExceptionThrowingController {

        @GetMapping("/api/v1/ex/unauthorized")
        void unauthorized() {
            throw new UnauthorizedException("Token rejected.");
        }

        @GetMapping("/api/v1/ex/forbidden")
        void forbidden() {
            throw new ForbiddenException("Role denied.");
        }

        @GetMapping("/api/v1/ex/self-approval")
        void selfApproval() {
            throw new SelfApprovalForbiddenException("Maker cannot review own request.");
        }

        @GetMapping("/api/v1/ex/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Product not found.");
        }

        @GetMapping("/api/v1/ex/duplicate")
        void duplicate() {
            throw new DuplicateResourceException("Duplicate SKU.");
        }

        @GetMapping("/api/v1/ex/insufficient-stock")
        void insufficientStock() {
            throw new InsufficientStockException("Available qty insufficient.");
        }

        @GetMapping("/api/v1/ex/invalid-state")
        void invalidState() {
            throw new InvalidStateTransitionException("Cannot transition from RECEIVED.");
        }

        @GetMapping("/api/v1/ex/optimistic-lock")
        void optimisticLock() {
            throw new ObjectOptimisticLockingFailureException("Product", UUID.randomUUID());
        }

        @GetMapping("/api/v1/ex/credit-limit")
        void creditLimit() {
            throw new CreditLimitExceededException("Credit limit exceeded.");
        }

        @GetMapping("/api/v1/ex/business-rule")
        void businessRule() {
            throw new BusinessRuleException("CHECK constraint violated.");
        }

        @GetMapping("/api/v1/ex/validation")
        void validation() {
            throw new ValidationException("Invalid GSTIN.");
        }

        @PostMapping("/api/v1/ex/validate-body")
        void validateBody(@Valid @RequestBody SamplePayload payload) {
        }

        @GetMapping("/api/v1/ex/data-access")
        void dataAccess() {
            throw new DataAccessException("SELECT * FROM users failed");
        }

        @GetMapping("/api/v1/ex/unexpected")
        void unexpected() {
            throw new IllegalStateException("secret-stack-detail");
        }
    }
}
