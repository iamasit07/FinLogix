package com.finlogix.authpolicy.service.impl;

import com.finlogix.authpolicy.dto.LoginRequest;
import com.finlogix.authpolicy.dto.LoginResponse;
import com.finlogix.authpolicy.dto.UserResponse;
import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.authpolicy.entity.UserEntity;
import com.finlogix.authpolicy.repository.UserRepository;
import com.finlogix.authpolicy.service.AuthService;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.UnauthorizedException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.common.util.PasswordHashUtils;
import com.finlogix.common.util.ValidationUtils;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authenticates staff credentials against PostgreSQL {@code users} and issues
 * stateless HS256 JWTs via {@link JwtTokenProvider}.
 */
@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final long jwtExpirationMs;

    public AuthServiceImpl(UserRepository userRepository, JwtTokenProvider jwtTokenProvider,
            @Value("${finlogix.jwt.expiration-ms:86400000}") long jwtExpirationMs) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.jwtTokenProvider = Objects.requireNonNull(jwtTokenProvider, "jwtTokenProvider must not be null");
        this.jwtExpirationMs = jwtExpirationMs;
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        ValidationUtils.requireNonNull(request, "loginRequest");
        String email = ValidationUtils.requireValidEmail(request.email(), "email").toLowerCase(Locale.ROOT);
        String rawPassword = ValidationUtils.requireNonBlank(request.password(), "password");

        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password."));

        if (!PasswordHashUtils.matches(rawPassword, user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password.");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("User account is " + user.getStatus() + " and cannot sign in.");
        }

        List<RoleCode> roleCodes = user.getRoles().stream().map(RoleEntity::getRoleCode).toList();
        String token = jwtTokenProvider.generateToken(user.getUserId(), user.getEmail(), roleCodes);
        return new LoginResponse(token, "Bearer", jwtExpirationMs, UserResponse.from(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(ActorContext actorContext) {
        ValidationUtils.requireNonNull(actorContext, "actorContext");
        UserEntity user = userRepository.findWithRolesByUserId(actorContext.getActorId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actorContext.getActorId()));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("User account is " + user.getStatus() + ".");
        }
        return UserResponse.from(user);
    }
}
