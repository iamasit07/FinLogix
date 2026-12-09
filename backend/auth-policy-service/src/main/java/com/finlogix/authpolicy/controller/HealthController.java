package com.finlogix.authpolicy.controller;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lightweight liveness probe for {@code auth-policy-service}.
 */
@RestController
public class HealthController {

    private final String applicationName;
    private final int serverPort;

    public HealthController(@Value("${spring.application.name:auth-policy-service}") String applicationName,
            @Value("${server.port:8021}") int serverPort) {
        this.applicationName = applicationName;
        this.serverPort = serverPort;
    }

    @GetMapping("/api/v1/auth-policy/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "service", applicationName,
                "port", serverPort,
                "status", "UP"));
    }
}
