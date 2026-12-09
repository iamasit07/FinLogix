package com.finlogix.procurement.service;

import com.finlogix.common.security.ActorContext;
import com.finlogix.procurement.dto.UpsertVendorQuoteRequest;
import com.finlogix.procurement.dto.VendorProductQuoteResponse;
import java.util.List;
import java.util.UUID;

/**
 * Vendor-product quotation management operations.
 */
public interface VendorProductQuoteService {

    VendorProductQuoteResponse createQuote(UpsertVendorQuoteRequest request, ActorContext actor);

    VendorProductQuoteResponse upsertQuote(UUID vendorId, UpsertVendorQuoteRequest request, ActorContext actor);

    VendorProductQuoteResponse upsertQuote(UpsertVendorQuoteRequest request, ActorContext actor);

    VendorProductQuoteResponse getQuoteById(UUID quoteId);

    VendorProductQuoteResponse getQuote(UUID vendorId, UUID productId);

    List<VendorProductQuoteResponse> getQuotesByProduct(UUID productId);

    List<VendorProductQuoteResponse> getQuotesByVendor(UUID vendorId);
}
