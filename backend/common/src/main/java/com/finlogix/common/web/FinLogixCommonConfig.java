package com.finlogix.common.web;

import com.finlogix.common.security.ActorContextArgumentResolver;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers shared stateless JWT and internal service-key security beans
 * without Spring Security.
 */
@Configuration
public class FinLogixCommonConfig {

    @Bean
    public JwtTokenProvider jwtTokenProvider(
            @Value("${finlogix.jwt.secret:VictorySportsEmporiumFinLogixJwtSecretKey2026!}") String secret,
            @Value("${finlogix.jwt.expiration-ms:86400000}") long expirationMs) {
        return new JwtTokenProvider(secret, expirationMs);
    }

    @Bean
    public JwtAuthInterceptor jwtAuthInterceptor(JwtTokenProvider jwtTokenProvider) {
        return new JwtAuthInterceptor(jwtTokenProvider);
    }

    @Bean
    public InternalServiceAuthInterceptor internalServiceAuthInterceptor(
            @Value("${finlogix.internal.service-key:finlogix-internal-dev-key-2026}") String expectedServiceKey) {
        return new InternalServiceAuthInterceptor(expectedServiceKey);
    }

    @Bean
    public ActorContextArgumentResolver actorContextArgumentResolver() {
        return new ActorContextArgumentResolver();
    }
}
