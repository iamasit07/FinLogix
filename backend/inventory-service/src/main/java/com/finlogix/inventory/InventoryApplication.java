package com.finlogix.inventory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entrypoint for {@code inventory-service} (port 8022).
 */
@SpringBootApplication(scanBasePackages = {"com.finlogix.inventory", "com.finlogix.common"})
public class InventoryApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryApplication.class, args);
    }
}
