package com.finlogix.analytics;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entrypoint for {@code analytics-service} (port 8026).
 */
@SpringBootApplication(scanBasePackages = {"com.finlogix.analytics", "com.finlogix.common"})
public class AnalyticsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnalyticsApplication.class, args);
    }
}
