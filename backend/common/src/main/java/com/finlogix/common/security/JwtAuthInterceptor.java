package com.finlogix.common.security;

import com.finlogix.common.exceptions.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Protects public {@code /api/v1/**} endpoints using stateless bearer JWT
 * verification and {@link RequireRoles} RBAC enforcement (without Spring
 * Security).
 */
public class JwtAuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String ROOT_HEALTH_PATH = "/api/v1/health";
    private static final Pattern SERVICE_HEALTH_PATTERN = Pattern.compile("^/api/v1/[^/]+/health$");

    private final JwtTokenProvider jwtTokenProvider;

    public JwtAuthInterceptor(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = extractNormalizedPath(request);
        if (isPublicEndpoint(path)) {
            return true;
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            throw new UnauthorizedException("Missing or invalid Authorization Bearer header.");
        }
        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throw new UnauthorizedException("Bearer authentication token must not be blank.");
        }

        ActorContext actorContext = jwtTokenProvider.parseAndValidate(token);
        request.setAttribute(ActorContext.REQUEST_ATTRIBUTE, actorContext);

        if (handler instanceof HandlerMethod handlerMethod) {
            RequireRoles requireRoles = handlerMethod.getMethodAnnotation(RequireRoles.class);
            if (requireRoles == null) {
                requireRoles = handlerMethod.getBeanType().getAnnotation(RequireRoles.class);
            }
            if (requireRoles != null) {
                actorContext.requireAnyRole(requireRoles.value());
            }
        }
        return true;
    }

    private String extractNormalizedPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private boolean isPublicEndpoint(String path) {
        return LOGIN_PATH.equals(path) || ROOT_HEALTH_PATH.equals(path)
                || SERVICE_HEALTH_PATTERN.matcher(path).matches();
    }
}
