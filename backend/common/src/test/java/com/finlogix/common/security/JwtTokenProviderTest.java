package com.finlogix.common.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.UnauthorizedException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private static final String SECRET = "VictorySportsEmporiumFinLogixJwtSecretKey2026!";
    private static final String OTHER_SECRET = "AnotherCompletelyDifferentSecretKeyForTamperTest2026!";

    @Nested
    @DisplayName("Positive Round-Trip & Role Claims")
    class Positive {
        @Test
        void generatesAndParsesValidTokenWithMultipleRoles() {
            JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000L);
            UUID actorId = UUID.randomUUID();
            String email = "owner@victorysports.in";

            String token = provider.generateToken(actorId, email,
                    List.of(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT));
            ActorContext context = provider.parseAndValidate(token);

            assertEquals(actorId, context.getActorId());
            assertEquals(email, context.getEmail());
            assertEquals(Set.of(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT), context.getRoles());
            assertTrue(context.hasRole(RoleCode.ROLE_SHOP_OWNER));
            assertTrue(context.hasRole(RoleCode.ROLE_SALES_OFFICER, RoleCode.ROLE_ACCOUNTANT));
        }
    }

    @Nested
    @DisplayName("Negative Cases: Expiration, Tampering & Malformed Claims")
    class Negative {
        @Test
        void rejectsExpiredToken() {
            SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
            String expiredToken = Jwts.builder()
                    .subject(UUID.randomUUID().toString())
                    .claim(JwtTokenProvider.CLAIM_EMAIL, "staff@victorysports.in")
                    .claim(JwtTokenProvider.CLAIM_ROLES, List.of("ROLE_STOREKEEPER"))
                    .issuedAt(new Date(System.currentTimeMillis() - 120_000L))
                    .expiration(new Date(System.currentTimeMillis() - 1_000L))
                    .signWith(key, Jwts.SIG.HS256)
                    .compact();

            JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000L);
            assertThrows(UnauthorizedException.class, () -> provider.parseAndValidate(expiredToken));
        }

        @Test
        void rejectsTamperedSignatureOrDifferentKey() {
            JwtTokenProvider issuer = new JwtTokenProvider(SECRET, 60_000L);
            JwtTokenProvider verifier = new JwtTokenProvider(OTHER_SECRET, 60_000L);

            String token = issuer.generateToken(UUID.randomUUID(), "clerk@victorysports.in",
                    List.of(RoleCode.ROLE_PROCUREMENT_CLERK));

            assertThrows(UnauthorizedException.class, () -> verifier.parseAndValidate(token));
            assertThrows(UnauthorizedException.class, () -> issuer.parseAndValidate(token + "tamper"));
        }

        @Test
        void rejectsBlankMalformedOrMissingRequiredClaims() {
            JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000L);
            SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

            assertThrows(UnauthorizedException.class, () -> provider.parseAndValidate(null));
            assertThrows(UnauthorizedException.class, () -> provider.parseAndValidate("   "));
            assertThrows(UnauthorizedException.class, () -> provider.parseAndValidate("not.a.jwt"));

            String missingSub = Jwts.builder()
                    .claim(JwtTokenProvider.CLAIM_EMAIL, "x@victorysports.in")
                    .expiration(new Date(System.currentTimeMillis() + 60_000L))
                    .signWith(key, Jwts.SIG.HS256)
                    .compact();
            assertThrows(UnauthorizedException.class, () -> provider.parseAndValidate(missingSub));

            String missingEmail = Jwts.builder()
                    .subject(UUID.randomUUID().toString())
                    .expiration(new Date(System.currentTimeMillis() + 60_000L))
                    .signWith(key, Jwts.SIG.HS256)
                    .compact();
            assertThrows(UnauthorizedException.class, () -> provider.parseAndValidate(missingEmail));

            String unknownRole = Jwts.builder()
                    .subject(UUID.randomUUID().toString())
                    .claim(JwtTokenProvider.CLAIM_EMAIL, "x@victorysports.in")
                    .claim(JwtTokenProvider.CLAIM_ROLES, List.of("ROLE_UNKNOWN"))
                    .expiration(new Date(System.currentTimeMillis() + 60_000L))
                    .signWith(key, Jwts.SIG.HS256)
                    .compact();
            assertThrows(UnauthorizedException.class, () -> provider.parseAndValidate(unknownRole));
        }

        @Test
        void rejectsWeakSecretOrNonPositiveExpiration() {
            assertThrows(IllegalArgumentException.class, () -> new JwtTokenProvider("too-short-secret", 60_000L));
            assertThrows(IllegalArgumentException.class, () -> new JwtTokenProvider(SECRET, 0L));
        }
    }

    @Nested
    @DisplayName("Edge Cases: Empty or Missing Roles")
    class Edge {
        @Test
        void parsesEmptyRolesSafelyAndBlocksRequireAnyRole() {
            JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000L);
            UUID actorId = UUID.randomUUID();

            String emptyRolesToken = provider.generateToken(actorId, "noroles@victorysports.in", List.of());
            ActorContext emptyContext = provider.parseAndValidate(emptyRolesToken);

            assertTrue(emptyContext.getRoles().isEmpty());
            assertFalse(emptyContext.hasRole(RoleCode.ROLE_SHOP_OWNER));
            assertThrows(ForbiddenException.class, () -> emptyContext.requireAnyRole(RoleCode.ROLE_SHOP_OWNER));
        }

        @Test
        void parsesJwtWithMissingRolesClaimSafely() {
            SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
            UUID actorId = UUID.randomUUID();
            String tokenWithoutRoles = Jwts.builder()
                    .subject(actorId.toString())
                    .claim(JwtTokenProvider.CLAIM_EMAIL, "missingroles@victorysports.in")
                    .issuedAt(new Date())
                    .expiration(new Date(System.currentTimeMillis() + 60_000L))
                    .signWith(key, Jwts.SIG.HS256)
                    .compact();

            JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000L);
            ActorContext context = provider.parseAndValidate(tokenWithoutRoles);

            assertEquals(actorId, context.getActorId());
            assertTrue(context.getRoles().isEmpty());
            assertThrows(ForbiddenException.class, () -> context.requireAnyRole(RoleCode.ROLE_SALES_OFFICER));
        }
    }
}
