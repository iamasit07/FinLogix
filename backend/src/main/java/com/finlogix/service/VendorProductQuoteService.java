package com.finlogix.service;

import com.finlogix.dto.UpsertVendorQuoteRequest;
import com.finlogix.dto.VendorProductQuoteResponse;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for managing vendor-product quotations.
 */
public interface VendorProductQuoteService {

    VendorProductQuoteResponse createQuote(UpsertVendorQuoteRequest request, UUID actingUserId);

    VendorProductQuoteResponse upsertQuote(UpsertVendorQuoteRequest request, UUID actingUserId);

    VendorProductQuoteResponse getQuoteById(UUID quoteId);

    VendorProductQuoteResponse getQuote(UUID vendorId, UUID productId);

    List<VendorProductQuoteResponse> getQuotesByProduct(UUID productId);

    List<VendorProductQuoteResponse> getQuotesByVendor(UUID vendorId);
}
