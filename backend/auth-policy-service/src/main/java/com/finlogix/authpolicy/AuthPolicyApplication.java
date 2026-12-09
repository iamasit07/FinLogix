package com.finlogix.authpolicy;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entrypoint for {@code auth-policy-service} (port 8021).
 */
@SpringBootApplication(scanBasePackages = {"com.finlogix.authpolicy", "com.finlogix.common"})
public class AuthPolicyApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthPolicyApplication.class, args);
    }
}
