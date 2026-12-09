package com.finlogix.authpolicy;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.authpolicy.dto.CreateUserRequest;
import com.finlogix.authpolicy.dto.UpdateShopPolicyRequest;
import com.finlogix.authpolicy.dto.UpdateUserRequest;
import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.authpolicy.entity.ShopPolicyEntity;
import com.finlogix.authpolicy.entity.UserEntity;
import com.finlogix.authpolicy.repository.RoleRepository;
import com.finlogix.authpolicy.repository.ShopPolicyRepository;
import com.finlogix.authpolicy.repository.UserRepository;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.util.PasswordHashUtils;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthPolicyPostgresIntegrationTest {

    private static final String INTERNAL_KEY = "finlogix-internal-dev-key-2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ShopPolicyRepository shopPolicyRepository;

    private UserEntity seededOwner;

    @BeforeEach
    void seedPostgresFixtures() {
        RoleEntity ownerRole = ensureRole(RoleCode.ROLE_SHOP_OWNER, "Shop Owner", (short) 1);
        ensureRole(RoleCode.ROLE_ACCOUNTANT, "Accountant", (short) 2);
        ensureRole(RoleCode.ROLE_STOREKEEPER, "Storekeeper", (short) 3);
        ensureRole(RoleCode.ROLE_PROCUREMENT_CLERK, "Procurement Clerk", (short) 3);
        ensureRole(RoleCode.ROLE_SALES_OFFICER, "Sales Officer", (short) 3);

        UserEntity owner = new UserEntity();
        owner.setFullName("Vikram Malhotra");
        owner.setEmail("vikram-" + UUID.randomUUID() + "@victorysports.in");
        owner.setPhone("9811045201");
        owner.setPasswordHash(PasswordHashUtils.hashSha256("Owner@123"));
        owner.setStatus(UserStatus.ACTIVE);
        owner.setRoles(new LinkedHashSet<>(Set.of(ownerRole)));
        seededOwner = userRepository.saveAndFlush(owner);

        if (shopPolicyRepository.findByIsSingletonTrue().isEmpty()) {
            ShopPolicyEntity policy = new ShopPolicyEntity();
            policy.setSingleton(true);
            policy.setShopName("Victory Sports Emporium");
            policy.setShopGstin("09AABCV4821M1Z5");
            policy.setShopAddress("Plot 14, Sports Complex Road, Meerut");
            policy.setCurrency("INR");
            policy.setPoApprovalLimit(new BigDecimal("50000.00"));
            policy.setMaxDiscountPct(new BigDecimal("5.00"));
            policy.setPriceSpikeAlertPct(new BigDecimal("10.00"));
            policy.setMinAcceptableMarginPct(new BigDecimal("15.00"));
            policy.setMaxVendorDefectPct(new BigDecimal("5.00"));
            policy.setMinVendorOntimePct(new BigDecimal("80.00"));
            policy.setUpdatedBy(seededOwner.getUserId());
            policy.setUpdatedAt(OffsetDateTime.now());
            shopPolicyRepository.saveAndFlush(policy);
        }
    }

    private RoleEntity ensureRole(RoleCode code, String displayName, short level) {
        return roleRepository.findByRoleCode(code).orElseGet(() -> {
            RoleEntity role = new RoleEntity();
            role.setRoleCode(code);
            role.setDisplayName(displayName);
            role.setAuthorityLevel(level);
            return roleRepository.saveAndFlush(role);
        });
    }

    @Test
    @DisplayName("Full PostgreSQL login -> staff CRUD -> role & status lifecycle -> internal summary flow")
    void endToEndStaffAndAuthLifecycleInPostgres() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + seededOwner.getEmail() + "\",\"password\":\"Owner@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.userId").value(seededOwner.getUserId().toString()))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String ownerToken = loginJson.get("accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(seededOwner.getEmail()));

        String staffEmail = "sunita-" + UUID.randomUUID() + "@victorysports.in";
        MvcResult createResult = mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateUserRequest("Sunita Rao", staffEmail,
                                "9811045202", "Acct@2026",
                                List.of(RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdBy").value(seededOwner.getUserId().toString()))
                .andExpect(jsonPath("$.roleCodes", hasSize(2)))
                .andExpect(jsonPath("$.authorityLevel").value(2))
                .andReturn();

        UUID staffId = UUID.fromString(
                objectMapper.readTree(createResult.getResponse().getContentAsString()).get("userId").asText());

        // Duplicate email returns 409 CONFLICT
        mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateUserRequest("Dup", staffEmail.toUpperCase(),
                                "9811045299", "Pass@123", List.of(RoleCode.ROLE_SALES_OFFICER)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_RESOURCE"));

        // Assign & revoke role, then list all with roles
        mockMvc.perform(post("/api/v1/users/" + staffId + "/roles/ROLE_SALES_OFFICER")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleCodes", hasSize(3)));

        mockMvc.perform(delete("/api/v1/users/" + staffId + "/roles/ROLE_STOREKEEPER")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleCodes", hasSize(2)));

        mockMvc.perform(get("/api/v1/roles").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].roleCode").value("ROLE_SHOP_OWNER"));

        mockMvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/v1/users/" + staffId).header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(staffEmail));

        // Login as newly created Accountant and verify PUT /api/v1/policy works with DB role validation
        MvcResult acctLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + staffEmail + "\",\"password\":\"Acct@2026\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String acctToken = objectMapper.readTree(acctLogin.getResponse().getContentAsString()).get("accessToken")
                .asText();

        mockMvc.perform(put("/api/v1/policy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + acctToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateShopPolicyRequest("Victory Sports Emporium",
                                "09AABCV4821M1Z5", "Meerut, UP", "INR", new BigDecimal("45000.00"),
                                new BigDecimal("4.00"), new BigDecimal("8.00"), new BigDecimal("15.00"),
                                new BigDecimal("5.00"), new BigDecimal("80.00")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedBy").value(staffId.toString()));

        // Internal summary lookup
        mockMvc.perform(get("/internal/v1/users/" + staffId)
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(staffEmail))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Suspend blocks login with 403, then reactivate succeeds, then REVOKED cannot reactivate (409)
        mockMvc.perform(patch("/api/v1/users/" + staffId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + staffEmail + "\",\"password\":\"Acct@2026\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        mockMvc.perform(put("/api/v1/users/" + staffId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserRequest("Sunita Rao", staffEmail,
                                "9811045202", null, UserStatus.REVOKED, List.of(RoleCode.ROLE_ACCOUNTANT)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));

        mockMvc.perform(patch("/api/v1/users/" + staffId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("INVALID_STATE_TRANSITION"));

        // Last active Shop Owner protection (422)
        mockMvc.perform(patch("/api/v1/users/" + seededOwner.getUserId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    @DisplayName("Persists exact 0.00 / 100.00 shop policy thresholds in PostgreSQL and serves /internal/v1/policy")
    void persistsZeroThresholdsInSingletonShopPolicy() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + seededOwner.getEmail() + "\",\"password\":\"Owner@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String ownerToken = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("accessToken")
                .asText();

        UpdateShopPolicyRequest zeroPolicy = new UpdateShopPolicyRequest("Victory Sports Emporium", "09AABCV4821M1Z5",
                null, "INR", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("100.00"),
                BigDecimal.ZERO, new BigDecimal("100.00"));

        mockMvc.perform(put("/api/v1/policy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zeroPolicy)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.poApprovalLimit").value(0.00))
                .andExpect(jsonPath("$.maxDiscountPct").value(0.00))
                .andExpect(jsonPath("$.priceSpikeAlertPct").value(0.00))
                .andExpect(jsonPath("$.minAcceptableMarginPct").value(100.00))
                .andExpect(jsonPath("$.updatedBy").value(seededOwner.getUserId().toString()));

        ShopPolicyEntity reloaded = shopPolicyRepository.findByIsSingletonTrue().orElseThrow();
        assertEquals(new BigDecimal("0.00"), reloaded.getPoApprovalLimit());
        assertEquals(new BigDecimal("0.00"), reloaded.getMaxDiscountPct());
        assertEquals(seededOwner.getUserId(), reloaded.getUpdatedBy());

        mockMvc.perform(get("/internal/v1/policy")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.poApprovalLimit").value(0.00))
                .andExpect(jsonPath("$.maxDiscountPct").value(0.00))
                .andExpect(jsonPath("$.minVendorOntimePct").value(100.00));
    }
}
