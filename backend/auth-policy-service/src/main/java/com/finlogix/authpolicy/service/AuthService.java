package com.finlogix.authpolicy.service;

import com.finlogix.authpolicy.dto.LoginRequest;
import com.finlogix.authpolicy.dto.LoginResponse;
import com.finlogix.authpolicy.dto.UserResponse;
import com.finlogix.common.security.ActorContext;

/**
 * Stateless authentication and current-actor profile operations.
 */
public interface AuthService {

    LoginResponse login(LoginRequest request);

    UserResponse getCurrentUser(ActorContext actorContext);
}
