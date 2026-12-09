package com.finlogix.authpolicy.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.authpolicy.dto.CreateUserRequest;
import com.finlogix.authpolicy.dto.LoginRequest;
import com.finlogix.authpolicy.dto.LoginResponse;
import com.finlogix.authpolicy.dto.RoleResponse;
import com.finlogix.authpolicy.dto.ShopPolicyResponse;
import com.finlogix.authpolicy.dto.UpdateShopPolicyRequest;
import com.finlogix.authpolicy.dto.UpdateUserRequest;
import com.finlogix.authpolicy.dto.UpdateUserStatusRequest;
import com.finlogix.authpolicy.dto.UserResponse;
import com.finlogix.authpolicy.service.AuthService;
import com.finlogix.authpolicy.service.RoleService;
import com.finlogix.authpolicy.service.ShopPolicyService;
import com.finlogix.authpolicy.service.UserService;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalUserSummaryDto;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.UnauthorizedException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.common.web.FinLogixCommonConfig;
import com.finlogix.common.web.FinLogixWebMvcConfigurer;
import com.finlogix.common.web.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {AuthController.class, RoleController.class, UserController.class,
        ShopPolicyController.class, InternalAuthPolicyController.class})
@Import({FinLogixCommonConfig.class, FinLogixWebMvcConfigurer.class, GlobalExceptionHandler.class})
class AuthPolicyWebMvcTest {

    private static final String INTERNAL_KEY = "finlogix-internal-dev-key-2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private RoleService roleService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private ShopPolicyService shopPolicyService;

    @Test
    @DisplayName("Allows login without JWT, rejects bad credentials with 401 and suspended users with 403")
    void loginPublicAndMeProtected() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UserResponse userDto = new UserResponse(ownerId, "Vikram Malhotra", "vikram@victorysports.in", "9811045201",
                UserStatus.ACTIVE, null, OffsetDateTime.now(), List.of(RoleCode.ROLE_SHOP_OWNER), List.of("Shop Owner"),
                1);
        LoginResponse loginResponse = new LoginResponse("jwt-token-value", "Bearer", 86_400_000L, userDto);
        when(authService.login(any(LoginRequest.class))).thenReturn(loginResponse);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"vikram@victorysports.in\",\"password\":\"Owner@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-token-value"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("vikram@victorysports.in"))
                .andExpect(content().string(not(containsString("passwordHash"))));

        when(authService.login(any(LoginRequest.class))).thenThrow(new UnauthorizedException("Invalid credentials."));
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"vikram@victorysports.in\",\"password\":\"bad\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        when(authService.login(any(LoginRequest.class))).thenThrow(new ForbiddenException("Account SUSPENDED."));
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"vikram@victorysports.in\",\"password\":\"Owner@123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        String token = jwtTokenProvider.generateToken(ownerId, "vikram@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));
        when(authService.getCurrentUser(any(ActorContext.class))).thenReturn(userDto);

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(ownerId.toString()));

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Enforces ROLE_SHOP_OWNER on roles and users endpoints and derives ActorContext from JWT")
    void enforcesOwnerRbacOnUsersAndRoles() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID staffId = UUID.randomUUID();
        String ownerToken = jwtTokenProvider.generateToken(ownerId, "vikram@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));
        String accountantToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "sunita@victorysports.in",
                List.of(RoleCode.ROLE_ACCOUNTANT));

        UserResponse created = new UserResponse(staffId, "Priya Sharma", "priya@victorysports.in", "9811045205",
                UserStatus.ACTIVE, ownerId, OffsetDateTime.now(), List.of(RoleCode.ROLE_SALES_OFFICER),
                List.of("Sales Officer"), 3);

        when(roleService.getAllRoles()).thenReturn(
                List.of(new RoleResponse(UUID.randomUUID(), RoleCode.ROLE_SHOP_OWNER, "Shop Owner", (short) 1)));
        when(userService.getAllUsers()).thenReturn(List.of(created));
        when(userService.getUserById(staffId)).thenReturn(created);
        when(userService.createUser(any(CreateUserRequest.class), any(ActorContext.class))).thenReturn(created);
        when(userService.updateUser(eq(staffId), any(UpdateUserRequest.class), any(ActorContext.class)))
                .thenReturn(created);
        when(userService.updateUserStatus(eq(staffId), eq(UserStatus.SUSPENDED), any(ActorContext.class)))
                .thenReturn(created);
        when(userService.assignRole(eq(staffId), eq(RoleCode.ROLE_STOREKEEPER), any(ActorContext.class)))
                .thenReturn(created);
        when(userService.revokeRole(eq(staffId), eq(RoleCode.ROLE_STOREKEEPER), any(ActorContext.class)))
                .thenReturn(created);

        mockMvc.perform(get("/api/v1/roles").header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/roles").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roleCode").value("ROLE_SHOP_OWNER"));

        mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateUserRequest("Priya Sharma",
                                "priya@victorysports.in", "9811045205", "Sales@123",
                                List.of(RoleCode.ROLE_SALES_OFFICER)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdBy").value(ownerId.toString()));

        verify(userService).createUser(any(CreateUserRequest.class),
                eq(new ActorContext(ownerId, "vikram@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER))));

        mockMvc.perform(get("/api/v1/users/" + staffId).header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(staffId.toString()));

        mockMvc.perform(put("/api/v1/users/" + staffId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserRequest("Priya Sharma",
                                "priya@victorysports.in", "9811045205", null, UserStatus.ACTIVE,
                                List.of(RoleCode.ROLE_SALES_OFFICER)))))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/users/" + staffId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserStatusRequest(UserStatus.SUSPENDED))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/users/" + staffId + "/roles/ROLE_STOREKEEPER")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/users/" + staffId + "/roles/ROLE_STOREKEEPER")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Allows any staff to read policy, restricts PUT policy to Owner/Accountant, and guards /internal/v1/**")
    void policyRbacAndInternalKeyProtection() throws Exception {
        UUID policyId = UUID.randomUUID();
        UUID acctId = UUID.randomUUID();
        ShopPolicyResponse policyResp = new ShopPolicyResponse(policyId, "Victory Sports Emporium", "09AABCV4821M1Z5",
                "Meerut", "INR", new BigDecimal("50000.00"), new BigDecimal("0.00"), new BigDecimal("10.00"),
                new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"), acctId, OffsetDateTime.now());
        when(shopPolicyService.getPolicy()).thenReturn(policyResp);
        when(shopPolicyService.updatePolicy(any(UpdateShopPolicyRequest.class), any(ActorContext.class)))
                .thenReturn(policyResp);

        String salesToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "sales@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));
        String accountantToken = jwtTokenProvider.generateToken(acctId, "sunita@victorysports.in",
                List.of(RoleCode.ROLE_ACCOUNTANT));

        mockMvc.perform(get("/api/v1/policy").header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shopName").value("Victory Sports Emporium"));

        String policyJson = objectMapper.writeValueAsString(new UpdateShopPolicyRequest("Victory Sports Emporium",
                "09AABCV4821M1Z5", "Meerut", "INR", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("15.00"), BigDecimal.ZERO, new BigDecimal("80.00")));

        mockMvc.perform(put("/api/v1/policy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(policyJson))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/policy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(policyJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxDiscountPct").value(0.00));

        InternalPolicySnapshotDto snapshot = new InternalPolicySnapshotDto(policyId, "Victory Sports Emporium",
                "09AABCV4821M1Z5", "INR", new BigDecimal("50000.00"), new BigDecimal("0.00"), new BigDecimal("10.00"),
                new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"), acctId, OffsetDateTime.now());
        when(shopPolicyService.getInternalPolicySnapshot()).thenReturn(snapshot);
        when(userService.getInternalUserSummary(acctId)).thenReturn(new InternalUserSummaryDto(acctId, "Sunita Rao",
                "sunita@victorysports.in", UserStatus.ACTIVE, Set.of(RoleCode.ROLE_ACCOUNTANT)));

        mockMvc.perform(get("/internal/v1/policy"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/internal/v1/policy")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, "wrong-key"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/internal/v1/policy")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policyId").value(policyId.toString()));

        mockMvc.perform(get("/internal/v1/users/" + acctId)
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_ACCOUNTANT"));
    }
}
