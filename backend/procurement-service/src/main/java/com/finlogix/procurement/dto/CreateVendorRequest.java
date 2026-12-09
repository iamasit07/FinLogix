package com.finlogix.procurement.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for registering a supplier.
 */
public record CreateVendorRequest(
        @NotBlank String legalName,
        @NotBlank String gstin,
        String contactPerson,
        @NotBlank String phone,
        String email,
        String paymentTerms) {
}
