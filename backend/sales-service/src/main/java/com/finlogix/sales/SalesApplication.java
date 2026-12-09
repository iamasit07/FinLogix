package com.finlogix.sales;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entrypoint for {@code sales-service} (port 8024).
 */
@SpringBootApplication(scanBasePackages = {"com.finlogix.sales", "com.finlogix.common"})
public class SalesApplication {

    public static void main(String[] args) {
        SpringApplication.run(SalesApplication.class, args);
    }
}
