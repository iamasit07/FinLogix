package com.finlogix.procurement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entrypoint for {@code procurement-service} (port 8023).
 */
@SpringBootApplication(scanBasePackages = {"com.finlogix.procurement", "com.finlogix.common"})
public class ProcurementApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProcurementApplication.class, args);
    }
}
