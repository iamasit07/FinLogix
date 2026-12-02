package com.finlogix.service;

import com.finlogix.dto.CreateVendorRequest;
import com.finlogix.dto.UpdateVendorRequest;
import com.finlogix.dto.VendorResponse;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for supplier master data and lifecycle operations.
 */
public interface VendorService {

    VendorResponse createVendor(CreateVendorRequest request, UUID actingUserId);

    VendorResponse updateVendor(UUID vendorId, UpdateVendorRequest request, UUID actingUserId);

    VendorResponse deactivateVendor(UUID vendorId, UUID actingUserId);

    VendorResponse reactivateVendor(UUID vendorId, UUID actingUserId);

    VendorResponse getVendorById(UUID vendorId);

    VendorResponse getVendorByGstin(String gstin);

    List<VendorResponse> getVendors(boolean activeOnly);
}
