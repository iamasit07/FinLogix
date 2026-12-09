package com.finlogix.common.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.web.FinLogixCommonConfig;
import com.finlogix.common.web.FinLogixWebMvcConfigurer;
import com.finlogix.common.web.GlobalExceptionHandler;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(classes = JwtAuthInterceptorTest.TestMvcConfig.class)
@AutoConfigureMockMvc
class JwtAuthInterceptorTest {

    private static final String DEFAULT_SECRET = "VictorySportsEmporiumFinLogixJwtSecretKey2026!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("Injects ActorContext on valid JWT without @RequireRoles")
    void injectsActorContextForAuthenticatedRequest() throws Exception {
        UUID actorId = UUID.randomUUID();
        String token = jwtTokenProvider.generateToken(actorId, "sales@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));

        mockMvc.perform(get("/api/v1/test/whoami")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actorId").value(actorId.toString()))
                .andExpect(jsonPath("$.email").value("sales@victorysports.in"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_SALES_OFFICER"));
    }

    @Test
    @DisplayName("Allows matching @RequireRoles and returns 403 FORBIDDEN on role mismatch")
    void enforcesMethodAndClassRequireRoles() throws Exception {
        String ownerToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "owner@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));
        String salesToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "sales@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));

        mockMvc.perform(get("/api/v1/test/owner-only")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));

        mockMvc.perform(get("/api/v1/test/owner-only")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        mockMvc.perform(get("/api/v1/test/class-guarded/default")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        mockMvc.perform(get("/api/v1/test/class-guarded/sales-override")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.override").value(true));
    }

    @Test
    @DisplayName("Returns 401 UNAUTHORIZED when Authorization header is missing, malformed, invalid, or expired")
    void rejectsMissingOrInvalidTokens() throws Exception {
        mockMvc.perform(get("/api/v1/test/whoami"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/v1/test/whoami")
                        .header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/v1/test/whoami")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer "))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        SecretKey key = Keys.hmacShaKeyFor(DEFAULT_SECRET.getBytes(StandardCharsets.UTF_8));
        String expired = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim(JwtTokenProvider.CLAIM_EMAIL, "expired@victorysports.in")
                .claim(JwtTokenProvider.CLAIM_ROLES, List.of("ROLE_SHOP_OWNER"))
                .expiration(new Date(System.currentTimeMillis() - 5_000L))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get("/api/v1/test/whoami")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Bypasses JWT for login, service health, and CORS preflight requests")
    void bypassesPublicEndpointsAndOptionsPreflight() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.route").value("login"));

        mockMvc.perform(get("/api/v1/inventory/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(options("/api/v1/test/whoami")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5500")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5500"));
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({FinLogixCommonConfig.class, FinLogixWebMvcConfigurer.class, GlobalExceptionHandler.class,
            PublicAndProtectedController.class, ClassGuardedController.class})
    static class TestMvcConfig {
    }

    @RestController
    static class PublicAndProtectedController {

        @PostMapping("/api/v1/auth/login")
        Map<String, Object> login() {
            return Map.of("route", "login");
        }

        @GetMapping("/api/v1/inventory/health")
        Map<String, Object> health() {
            return Map.of("status", "UP");
        }

        @GetMapping("/api/v1/test/whoami")
        Map<String, Object> whoami(ActorContext actor) {
            return Map.of(
                    "actorId", actor.getActorId().toString(),
                    "email", actor.getEmail(),
                    "roles", actor.getRoles().stream().map(RoleCode::name).toList());
        }

        @GetMapping("/api/v1/test/owner-only")
        @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT})
        Map<String, Object> ownerOnly(ActorContext actor) {
            return Map.of("ok", true, "actorId", actor.getActorId().toString());
        }
    }

    @RestController
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER})
    static class ClassGuardedController {

        @GetMapping("/api/v1/test/class-guarded/default")
        Map<String, Object> defaultEndpoint() {
            return Map.of("default", true);
        }

        @GetMapping("/api/v1/test/class-guarded/sales-override")
        @RequireRoles({RoleCode.ROLE_SALES_OFFICER})
        Map<String, Object> salesOverride() {
            return Map.of("override", true);
        }
    }
}
