package com.finlogix.procurement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.procurement.client.InventoryClient;
import com.finlogix.procurement.dto.UpsertVendorQuoteRequest;
import com.finlogix.procurement.dto.VendorProductQuoteResponse;
import com.finlogix.procurement.entity.VendorEntity;
import com.finlogix.procurement.entity.VendorProductQuoteEntity;
import com.finlogix.procurement.repository.VendorProductQuoteRepository;
import com.finlogix.procurement.repository.VendorRepository;
import com.finlogix.procurement.service.impl.VendorProductQuoteServiceImpl;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VendorProductQuoteServiceTest {

    @Mock
    private VendorProductQuoteRepository quoteRepository;

    @Mock
    private VendorRepository vendorRepository;

    @Mock
    private InventoryClient inventoryClient;

    private VendorProductQuoteServiceImpl quoteService;
    private ActorContext procActor;
    private ActorContext salesActor;
    private UUID vendorId;
    private UUID productId;
    private VendorEntity activeVendor;
    private InternalProductSummaryDto activeProduct;

    @BeforeEach
    void setUp() {
        quoteService = new VendorProductQuoteServiceImpl(quoteRepository, vendorRepository, inventoryClient);
        procActor = new ActorContext(UUID.randomUUID(), "proc@victorysports.in",
                Set.of(RoleCode.ROLE_PROCUREMENT_CLERK));
        salesActor = new ActorContext(UUID.randomUUID(), "sales@victorysports.in", Set.of(RoleCode.ROLE_SALES_OFFICER));
        vendorId = UUID.randomUUID();
        productId = UUID.randomUUID();

        activeVendor = new VendorEntity();
        activeVendor.setVendorId(vendorId);
        activeVendor.setActive(true);

        activeProduct = new InternalProductSummaryDto(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", "Cricket", "PCS",
                10, 15, 30, new BigDecimal("1400.00"), new BigDecimal("2400.00"), 0L, true);
    }

    @Test
    @DisplayName("Upserts quote with HALF_UP price rounding and queries by product/vendor")
    void upsertsAndQueriesQuotes() {
        UUID quoteId = UUID.randomUUID();
        VendorProductQuoteEntity saved = new VendorProductQuoteEntity();
        saved.setQuoteId(quoteId);
        saved.setVendorId(vendorId);
        saved.setProductId(productId);
        saved.setQuotedUnitPrice(new BigDecimal("1350.56"));
        saved.setLeadTimeDays(4);
        saved.setUpdatedAt(OffsetDateTime.now());

        when(vendorRepository.findById(vendorId)).thenReturn(Optional.of(activeVendor));
        when(inventoryClient.getProduct(productId)).thenReturn(activeProduct);
        when(quoteRepository.upsertQuote(vendorId, productId, new BigDecimal("1350.56"), 4)).thenReturn(saved);
        when(quoteRepository.findByVendorIdAndProductId(vendorId, productId)).thenReturn(Optional.of(saved));
        when(quoteRepository.findByProductIdOrderByQuotedUnitPriceAscLeadTimeDaysAsc(productId))
                .thenReturn(List.of(saved));
        when(quoteRepository.findByVendorIdOrderByUpdatedAtDesc(vendorId)).thenReturn(List.of(saved));

        VendorProductQuoteResponse response = quoteService.upsertQuote(vendorId,
                new UpsertVendorQuoteRequest(null, productId, new BigDecimal("1350.555"), 4), procActor);

        assertEquals(quoteId, response.quoteId());
        assertEquals(new BigDecimal("1350.56"), response.quotedUnitPrice());
        assertEquals(1, quoteService.getQuotesByProduct(productId).size());
        assertEquals(1, quoteService.getQuotesByVendor(vendorId).size());
        assertEquals(quoteId, quoteService.getQuote(vendorId, productId).quoteId());
    }

    @Test
    @DisplayName("Rejects inactive vendor/product, duplicate create, path mismatch, invalid price, and unauthorized role")
    void rejectsInvalidQuoteMutations() {
        assertThrows(ForbiddenException.class, () -> quoteService.upsertQuote(vendorId,
                new UpsertVendorQuoteRequest(vendorId, productId, BigDecimal.TEN, 2), salesActor));
        assertThrows(ValidationException.class, () -> quoteService.upsertQuote(vendorId,
                new UpsertVendorQuoteRequest(UUID.randomUUID(), productId, BigDecimal.TEN, 2), procActor));
        assertThrows(ValidationException.class, () -> quoteService.upsertQuote(vendorId,
                new UpsertVendorQuoteRequest(vendorId, productId, BigDecimal.ZERO, 2), procActor));
        assertThrows(ValidationException.class, () -> quoteService.upsertQuote(vendorId,
                new UpsertVendorQuoteRequest(vendorId, productId, BigDecimal.TEN, -1), procActor));

        activeVendor.setActive(false);
        when(vendorRepository.findById(vendorId)).thenReturn(Optional.of(activeVendor));
        assertThrows(BusinessRuleException.class, () -> quoteService.upsertQuote(vendorId,
                new UpsertVendorQuoteRequest(vendorId, productId, BigDecimal.TEN, 2), procActor));

        activeVendor.setActive(true);
        InternalProductSummaryDto inactiveProduct = new InternalProductSummaryDto(productId, "SPT-OLD", "Old Bat",
                "Cricket", "PCS", 0, 5, 10, new BigDecimal("100.00"), new BigDecimal("200.00"), 0L, false);
        when(inventoryClient.getProduct(productId)).thenReturn(inactiveProduct);
        assertThrows(BusinessRuleException.class, () -> quoteService.upsertQuote(vendorId,
                new UpsertVendorQuoteRequest(vendorId, productId, BigDecimal.TEN, 2), procActor));

        when(inventoryClient.getProduct(productId)).thenReturn(activeProduct);
        when(quoteRepository.findByVendorIdAndProductId(vendorId, productId))
                .thenReturn(Optional.of(new VendorProductQuoteEntity()));
        assertThrows(DuplicateResourceException.class, () -> quoteService.createQuote(
                new UpsertVendorQuoteRequest(vendorId, productId, new BigDecimal("1300.00"), 3), procActor));

        UUID missingId = UUID.randomUUID();
        when(quoteRepository.findById(missingId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> quoteService.getQuoteById(missingId));
    }
}
