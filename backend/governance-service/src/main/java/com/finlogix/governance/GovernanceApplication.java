package com.finlogix.governance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entrypoint for {@code governance-service} (port 8025).
 */
@SpringBootApplication(scanBasePackages = {"com.finlogix.governance", "com.finlogix.common"})
public class GovernanceApplication {

    public static void main(String[] args) {
        SpringApplication.run(GovernanceApplication.class, args);
    }
}
