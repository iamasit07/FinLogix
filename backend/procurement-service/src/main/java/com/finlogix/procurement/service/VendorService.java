package com.finlogix.procurement.service;

import com.finlogix.common.security.ActorContext;
import com.finlogix.procurement.dto.CreateVendorRequest;
import com.finlogix.procurement.dto.UpdateVendorRequest;
import com.finlogix.procurement.dto.VendorResponse;
import java.util.List;
import java.util.UUID;

/**
 * Single-shop supplier management operations.
 */
public interface VendorService {

    VendorResponse createVendor(CreateVendorRequest request, ActorContext actor);

    VendorResponse updateVendor(UUID vendorId, UpdateVendorRequest request, ActorContext actor);

    VendorResponse deactivateVendor(UUID vendorId, ActorContext actor);

    VendorResponse reactivateVendor(UUID vendorId, ActorContext actor);

    VendorResponse getVendorById(UUID vendorId);

    VendorResponse getVendorByGstin(String gstin);

    List<VendorResponse> getVendors(boolean activeOnly);
}
