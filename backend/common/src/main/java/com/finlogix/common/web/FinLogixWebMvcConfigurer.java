package com.finlogix.common.web;

import com.finlogix.common.security.ActorContextArgumentResolver;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtAuthInterceptor;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Shared Spring MVC wiring for JWT authentication, internal service-key
 * validation, {@code ActorContext} argument resolution, and local frontend
 * CORS access.
 */
@Configuration
public class FinLogixWebMvcConfigurer implements WebMvcConfigurer {

    private final JwtAuthInterceptor jwtAuthInterceptor;
    private final InternalServiceAuthInterceptor internalServiceAuthInterceptor;
    private final ActorContextArgumentResolver actorContextArgumentResolver;
    private final String[] allowedOriginPatterns;

    public FinLogixWebMvcConfigurer(JwtAuthInterceptor jwtAuthInterceptor,
            InternalServiceAuthInterceptor internalServiceAuthInterceptor,
            ActorContextArgumentResolver actorContextArgumentResolver,
            @Value("${finlogix.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}") String[] allowedOriginPatterns) {
        this.jwtAuthInterceptor = jwtAuthInterceptor;
        this.internalServiceAuthInterceptor = internalServiceAuthInterceptor;
        this.actorContextArgumentResolver = actorContextArgumentResolver;
        this.allowedOriginPatterns = Arrays.stream(allowedOriginPatterns)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtAuthInterceptor)
                .addPathPatterns("/api/v1/**")
                .excludePathPatterns("/api/v1/auth/login", "/api/v1/*/health", "/api/v1/health");

        registry.addInterceptor(internalServiceAuthInterceptor)
                .addPathPatterns("/internal/v1/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(actorContextArgumentResolver);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(allowedOriginPatterns)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Content-Disposition")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
