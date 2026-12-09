package com.finlogix.procurement.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for updating supplier master details.
 */
public record UpdateVendorRequest(
        @NotBlank String legalName,
        @NotBlank String gstin,
        String contactPerson,
        @NotBlank String phone,
        String email,
        String paymentTerms) {
}
