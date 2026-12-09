package com.finlogix.sales.dto;

import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.sales.entity.CustomerEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a B2B or Walk-In customer.
 */
public record CustomerResponse(
        UUID customerId,
        CustomerType customerType,
        String companyName,
        String contactPerson,
        String phone,
        String city,
        String gstin,
        BigDecimal creditLimit,
        CustomerStatus status,
        OffsetDateTime createdAt) {

    public static CustomerResponse from(CustomerEntity entity) {
        return new CustomerResponse(
                entity.getCustomerId(),
                entity.getCustomerType(),
                entity.getCompanyName(),
                entity.getContactPerson(),
                entity.getPhone(),
                entity.getCity(),
                entity.getGstin(),
                entity.getCreditLimit(),
                entity.getStatus(),
                entity.getCreatedAt());
    }
}
