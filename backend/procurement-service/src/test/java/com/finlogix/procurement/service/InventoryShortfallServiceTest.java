package com.finlogix.procurement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.procurement.client.AuthPolicyClient;
import com.finlogix.procurement.client.InventoryClient;
import com.finlogix.procurement.dto.ShortfallItemDto;
import com.finlogix.procurement.dto.VendorComparisonOptionDto;
import com.finlogix.procurement.dto.VendorReliabilityDto;
import com.finlogix.procurement.entity.VendorEntity;
import com.finlogix.procurement.entity.VendorProductQuoteEntity;
import com.finlogix.procurement.repository.VendorProductQuoteRepository;
import com.finlogix.procurement.repository.VendorReliabilityRepository;
import com.finlogix.procurement.repository.VendorRepository;
import com.finlogix.procurement.service.impl.InventoryShortfallServiceImpl;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InventoryShortfallServiceTest {

    @Mock
    private InventoryClient inventoryClient;

    @Mock
    private AuthPolicyClient authPolicyClient;

    @Mock
    private VendorRepository vendorRepository;

    @Mock
    private VendorProductQuoteRepository quoteRepository;

    @Mock
    private VendorReliabilityRepository vendorReliabilityRepository;

    private InventoryShortfallServiceImpl shortfallService;
    private InternalPolicySnapshotDto defaultPolicy;

    @BeforeEach
    void setUp() {
        shortfallService = new InventoryShortfallServiceImpl(inventoryClient, authPolicyClient, vendorRepository,
                quoteRepository, vendorReliabilityRepository);
        defaultPolicy = new InternalPolicySnapshotDto(UUID.randomUUID(), "Victory Sports Emporium", "09AABCV4821M1Z5",
                "INR", new BigDecimal("50000.00"), new BigDecimal("5.00"), new BigDecimal("10.00"),
                new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"), UUID.randomUUID(),
                OffsetDateTime.now());
    }

    @Test
    @DisplayName("Ranks shortfalls by effectiveUnitCost ASC (nulls last) and onTimeRatePct DESC")
    void ranksShortfallsAndAppliesTieBreakerAndFlags() {
        UUID productId = UUID.randomUUID();
        InternalProductSummaryDto lowBat = new InternalProductSummaryDto(productId, "SPT-BAT-KW01",
                "Kashmir Willow Bat", "Cricket", "PCS", 12, 15, 30, new BigDecimal("1400.00"),
                new BigDecimal("2400.00"), 0L, true);

        VendorEntity reliableHighOnTime = vendor(UUID.randomUUID(), "Reliable Alpha", true);
        VendorEntity reliableLowerOnTime = vendor(UUID.randomUUID(), "Reliable Beta", true);
        VendorEntity risky = vendor(UUID.randomUUID(), "Risky Supplier", true);
        VendorEntity inactive = vendor(UUID.randomUUID(), "Inactive Supplier", false);

        VendorProductQuoteEntity qRisky = quote(risky.getVendorId(), productId, new BigDecimal("1000.00"), 2);
        VendorProductQuoteEntity qBeta = quote(reliableLowerOnTime.getVendorId(), productId,
                new BigDecimal("1100.00"), 3);
        VendorProductQuoteEntity qAlpha = quote(reliableHighOnTime.getVendorId(), productId,
                new BigDecimal("1100.00"), 3);
        VendorProductQuoteEntity qInactive = quote(inactive.getVendorId(), productId, new BigDecimal("500.00"), 1);

        VendorReliabilityDto cardAlpha = new VendorReliabilityDto(reliableHighOnTime.getVendorId(), "Reliable Alpha",
                5L, BigDecimal.ZERO, new BigDecimal("95.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                ReliabilityStatus.RELIABLE);
        VendorReliabilityDto cardBeta = new VendorReliabilityDto(reliableLowerOnTime.getVendorId(), "Reliable Beta",
                5L, new BigDecimal("0.5"), new BigDecimal("85.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                ReliabilityStatus.RELIABLE);
        VendorReliabilityDto cardRisky = new VendorReliabilityDto(risky.getVendorId(), "Risky Supplier",
                2L, new BigDecimal("3.0"), new BigDecimal("50.00"), new BigDecimal("20.00"),
                new BigDecimal("5000.00"), ReliabilityStatus.HIGH_RISK);

        when(inventoryClient.getShortfalls()).thenReturn(List.of(lowBat));
        when(authPolicyClient.getPolicy()).thenReturn(defaultPolicy);
        when(vendorReliabilityRepository.findAll()).thenReturn(List.of(cardAlpha, cardBeta, cardRisky));
        when(quoteRepository.findByProductIdOrderByQuotedUnitPriceAscLeadTimeDaysAsc(productId))
                .thenReturn(List.of(qInactive, qRisky, qBeta, qAlpha));
        when(vendorRepository.findAllById(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(reliableHighOnTime, reliableLowerOnTime, risky, inactive));

        List<ShortfallItemDto> shortfalls = shortfallService.getShortfallsWithVendorComparison();
        assertEquals(1, shortfalls.size());
        ShortfallItemDto shortfall = shortfalls.get(0);
        assertEquals(18, shortfall.deficitQty());
        assertEquals(3, shortfall.vendorOptions().size());

        // Tie-break: both 1100.00, Alpha (95%) beats Beta (85%)
        VendorComparisonOptionDto first = shortfall.vendorOptions().get(0);
        assertEquals(reliableHighOnTime.getVendorId(), first.vendorId());
        assertEquals(new BigDecimal("1100.00"), first.effectiveUnitCost());
        assertTrue(first.recommended());
        assertFalse(first.requiresOwnerApproval());

        VendorComparisonOptionDto second = shortfall.vendorOptions().get(1);
        assertEquals(reliableLowerOnTime.getVendorId(), second.vendorId());
        assertFalse(second.recommended());

        VendorComparisonOptionDto third = shortfall.vendorOptions().get(2);
        assertEquals(risky.getVendorId(), third.vendorId());
        assertEquals(new BigDecimal("1250.00"), third.effectiveUnitCost());
        assertTrue(third.requiresOwnerApproval());
        assertFalse(third.recommended());
    }

    @Test
    @DisplayName("Guards 100% defect divide-by-zero and places unrankable vendor last")
    void guardsHundredPercentDefectRateAndPlacesLast() {
        assertNull(InventoryShortfallServiceImpl.calculateEffectiveUnitCost(new BigDecimal("1000.00"),
                new BigDecimal("100.00")));
        assertEquals(new BigDecimal("1111.11"), InventoryShortfallServiceImpl
                .calculateEffectiveUnitCost(new BigDecimal("1000.00"), new BigDecimal("10.00")));

        UUID productId = UUID.randomUUID();
        InternalProductSummaryDto ball = new InternalProductSummaryDto(productId, "SPT-BALL-01", "Leather Ball",
                "Cricket", "PCS", 2, 5, 10, new BigDecimal("300.00"), new BigDecimal("500.00"), 0L, true);

        VendorEntity allBroken = vendor(UUID.randomUUID(), "100% Broken Vendor", true);
        VendorEntity good = vendor(UUID.randomUUID(), "Good Vendor", true);

        VendorReliabilityDto cardBroken = new VendorReliabilityDto(allBroken.getVendorId(), "100% Broken Vendor", 1L,
                BigDecimal.ZERO, new BigDecimal("100.00"), new BigDecimal("100.00"), new BigDecimal("3000.00"),
                ReliabilityStatus.HIGH_RISK);
        VendorReliabilityDto cardGood = new VendorReliabilityDto(good.getVendorId(), "Good Vendor", 1L,
                BigDecimal.ZERO, new BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                ReliabilityStatus.RELIABLE);

        when(inventoryClient.getProduct(productId)).thenReturn(ball);
        when(authPolicyClient.getPolicy()).thenReturn(defaultPolicy);
        when(vendorReliabilityRepository.findAll()).thenReturn(List.of(cardBroken, cardGood));
        when(quoteRepository.findByProductIdOrderByQuotedUnitPriceAscLeadTimeDaysAsc(productId))
                .thenReturn(List.of(quote(allBroken.getVendorId(), productId, new BigDecimal("200.00"), 1),
                        quote(good.getVendorId(), productId, new BigDecimal("350.00"), 2)));
        when(vendorRepository.findAllById(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(allBroken, good));

        List<VendorComparisonOptionDto> options = shortfallService.getVendorComparisonForProduct(productId);
        assertEquals(2, options.size());
        assertEquals(good.getVendorId(), options.get(0).vendorId());
        assertTrue(options.get(0).recommended());

        assertEquals(allBroken.getVendorId(), options.get(1).vendorId());
        assertNull(options.get(1).effectiveUnitCost());
        assertTrue(options.get(1).requiresOwnerApproval());
        assertFalse(options.get(1).recommended());
    }

    @Test
    @DisplayName("Rejects missing scorecard/product and invalid effective cost arguments")
    void rejectsMissingAndInvalidInputs() {
        UUID missingVendor = UUID.randomUUID();
        when(vendorReliabilityRepository.findByVendorId(missingVendor)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> shortfallService.getVendorReliabilityScorecard(missingVendor));

        UUID missingProduct = UUID.randomUUID();
        when(inventoryClient.getProduct(missingProduct)).thenThrow(new ResourceNotFoundException("Not found"));
        assertThrows(ResourceNotFoundException.class,
                () -> shortfallService.getVendorComparisonForProduct(missingProduct));

        assertThrows(ValidationException.class,
                () -> InventoryShortfallServiceImpl.calculateEffectiveUnitCost(BigDecimal.ZERO, BigDecimal.TEN));
        assertThrows(ValidationException.class,
                () -> InventoryShortfallServiceImpl.calculateEffectiveUnitCost(BigDecimal.TEN, new BigDecimal("-1")));
    }

    private static VendorEntity vendor(UUID id, String name, boolean active) {
        VendorEntity v = new VendorEntity();
        v.setVendorId(id);
        v.setLegalName(name);
        v.setActive(active);
        return v;
    }

    private static VendorProductQuoteEntity quote(UUID vendorId, UUID productId, BigDecimal price, int leadTime) {
        VendorProductQuoteEntity q = new VendorProductQuoteEntity();
        q.setQuoteId(UUID.randomUUID());
        q.setVendorId(vendorId);
        q.setProductId(productId);
        q.setQuotedUnitPrice(price);
        q.setLeadTimeDays(leadTime);
        return q;
    }
}
