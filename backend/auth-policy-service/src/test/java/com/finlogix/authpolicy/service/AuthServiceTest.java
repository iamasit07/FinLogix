package com.finlogix.authpolicy.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.finlogix.authpolicy.dto.LoginRequest;
import com.finlogix.authpolicy.dto.LoginResponse;
import com.finlogix.authpolicy.dto.UserResponse;
import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.authpolicy.entity.UserEntity;
import com.finlogix.authpolicy.repository.UserRepository;
import com.finlogix.authpolicy.service.impl.AuthServiceImpl;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.UnauthorizedException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.common.util.PasswordHashUtils;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private JwtTokenProvider jwtTokenProvider;
    private AuthServiceImpl authService;
    private UUID userId;
    private UserEntity activeOwner;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider("VictorySportsEmporiumFinLogixJwtSecretKey2026!", 3_600_000L);
        authService = new AuthServiceImpl(userRepository, jwtTokenProvider, 3_600_000L);
        userId = UUID.randomUUID();

        RoleEntity ownerRole = new RoleEntity(UUID.randomUUID(), RoleCode.ROLE_SHOP_OWNER, "Shop Owner", (short) 1);
        activeOwner = new UserEntity();
        activeOwner.setUserId(userId);
        activeOwner.setFullName("Vikram Malhotra");
        activeOwner.setEmail("vikram@victorysports.in");
        activeOwner.setPhone("9811045201");
        activeOwner.setPasswordHash(PasswordHashUtils.hashSha256("Owner@123"));
        activeOwner.setStatus(UserStatus.ACTIVE);
        activeOwner.setCreatedAt(OffsetDateTime.now());
        activeOwner.setRoles(Set.of(ownerRole));
    }

    @Test
    @DisplayName("Authenticates active user, normalizes email, and returns valid JWT + profile")
    void loginSuccessAndMeSuccess() {
        when(userRepository.findByEmailIgnoreCase("vikram@victorysports.in")).thenReturn(Optional.of(activeOwner));
        when(userRepository.findWithRolesByUserId(userId)).thenReturn(Optional.of(activeOwner));

        LoginResponse response = authService.login(new LoginRequest("  VIKRAM@VictorySports.in ", "Owner@123"));

        assertNotNull(response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(3_600_000L, response.expiresInMs());
        assertEquals(userId, response.user().userId());
        assertEquals(Set.of(RoleCode.ROLE_SHOP_OWNER),
                jwtTokenProvider.parseAndValidate(response.accessToken()).getRoles());

        ActorContext actor = jwtTokenProvider.parseAndValidate(response.accessToken());
        UserResponse me = authService.getCurrentUser(actor);
        assertEquals("vikram@victorysports.in", me.email());
        assertEquals(1, me.authorityLevel());
    }

    @Test
    @DisplayName("Rejects invalid credentials, invalid input, and suspended/revoked users")
    void loginRejectsBadCredentialsAndInactiveAccounts() {
        assertThrows(ValidationException.class, () -> authService.login(null));
        assertThrows(ValidationException.class, () -> authService.login(new LoginRequest("not-an-email", "Owner@123")));
        assertThrows(ValidationException.class,
                () -> authService.login(new LoginRequest("vikram@victorysports.in", "   ")));

        when(userRepository.findByEmailIgnoreCase("unknown@victorysports.in")).thenReturn(Optional.empty());
        assertThrows(UnauthorizedException.class,
                () -> authService.login(new LoginRequest("unknown@victorysports.in", "Owner@123")));

        when(userRepository.findByEmailIgnoreCase("vikram@victorysports.in")).thenReturn(Optional.of(activeOwner));
        assertThrows(UnauthorizedException.class,
                () -> authService.login(new LoginRequest("vikram@victorysports.in", "WrongPass")));

        activeOwner.setStatus(UserStatus.SUSPENDED);
        assertThrows(ForbiddenException.class,
                () -> authService.login(new LoginRequest("vikram@victorysports.in", "Owner@123")));

        activeOwner.setStatus(UserStatus.REVOKED);
        assertThrows(ForbiddenException.class,
                () -> authService.login(new LoginRequest("vikram@victorysports.in", "Owner@123")));
    }

    @Test
    @DisplayName("Rejects /auth/me when actor is missing or no longer ACTIVE")
    void meRejectsMissingOrInactiveActor() {
        ActorContext actor = new ActorContext(userId, "vikram@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));
        when(userRepository.findWithRolesByUserId(userId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> authService.getCurrentUser(actor));

        activeOwner.setStatus(UserStatus.REVOKED);
        when(userRepository.findWithRolesByUserId(userId)).thenReturn(Optional.of(activeOwner));
        assertThrows(ForbiddenException.class, () -> authService.getCurrentUser(actor));
    }
}
