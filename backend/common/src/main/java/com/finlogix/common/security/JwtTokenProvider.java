package com.finlogix.common.security;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.UnauthorizedException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;

/**
 * Stateless HMAC-SHA256 JWT token issuer and validator powered by {@code jjwt}.
 */
public class JwtTokenProvider {

    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_ROLES = "roles";
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey secretKey;
    private final long expirationMs;

    public JwtTokenProvider(String secret, long expirationMs) {
        if (secret == null || secret.trim().isEmpty()) {
            throw new IllegalArgumentException("finlogix.jwt.secret must not be blank.");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException("finlogix.jwt.secret must be at least 32 bytes for HS256.");
        }
        if (expirationMs <= 0) {
            throw new IllegalArgumentException("finlogix.jwt.expiration-ms must be > 0.");
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = expirationMs;
    }

    /**
     * Generates a signed HS256 JWT containing {@code sub} (actor UUID),
     * {@code email}, and {@code roles}.
     */
    public String generateToken(UUID actorId, String email, Collection<RoleCode> roles) {
        if (actorId == null) {
            throw new IllegalArgumentException("actorId must not be null.");
        }
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("email must not be blank.");
        }
        List<String> roleNames = roles == null ? List.of()
                : roles.stream().filter(r -> r != null).map(RoleCode::name).distinct().toList();

        long nowMs = System.currentTimeMillis();
        Date issuedAt = new Date(nowMs);
        Date expiration = new Date(nowMs + expirationMs);

        return Jwts.builder()
                .subject(actorId.toString())
                .claim(CLAIM_EMAIL, email.trim())
                .claim(CLAIM_ROLES, roleNames)
                .issuedAt(issuedAt)
                .expiration(expiration)
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Validates signature, expiration, and claims on {@code token} and returns an
     * immutable {@link ActorContext}.
     */
    public ActorContext parseAndValidate(String token) {
        if (token == null || token.trim().isEmpty()) {
            throw new UnauthorizedException("Authentication token must not be blank.");
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token.trim())
                    .getPayload();

            String subject = claims.getSubject();
            if (subject == null || subject.trim().isEmpty()) {
                throw new UnauthorizedException("JWT subject (actorId) is missing.");
            }
            UUID actorId = UUID.fromString(subject.trim());

            String email = claims.get(CLAIM_EMAIL, String.class);
            if (email == null || email.trim().isEmpty()) {
                throw new UnauthorizedException("JWT email claim is missing.");
            }

            Set<RoleCode> roles = parseRoles(claims.get(CLAIM_ROLES));
            return new ActorContext(actorId, email.trim(), roles);
        } catch (UnauthorizedException e) {
            throw e;
        } catch (JwtException | IllegalArgumentException e) {
            throw new UnauthorizedException("Invalid or expired authentication token.", e);
        }
    }

    private Set<RoleCode> parseRoles(Object rawRoles) {
        if (rawRoles == null) {
            return Collections.emptySet();
        }
        if (!(rawRoles instanceof Collection<?> roleCollection)) {
            throw new UnauthorizedException("JWT roles claim has an invalid format.");
        }
        if (roleCollection.isEmpty()) {
            return Collections.emptySet();
        }
        EnumSet<RoleCode> parsed = EnumSet.noneOf(RoleCode.class);
        for (Object item : roleCollection) {
            if (item == null) {
                throw new UnauthorizedException("JWT roles claim contains a null entry.");
            }
            parsed.add(RoleCode.valueOf(item.toString()));
        }
        return Collections.unmodifiableSet(parsed);
    }
}
