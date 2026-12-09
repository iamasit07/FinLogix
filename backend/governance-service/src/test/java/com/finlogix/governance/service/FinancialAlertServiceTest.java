package com.finlogix.governance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finlogix.common.dto.internal.InternalAlertResponse;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.governance.client.InventoryClient;
import com.finlogix.governance.dto.FinancialAlertResponse;
import com.finlogix.governance.dto.RepriceProductRequest;
import com.finlogix.governance.dto.RepriceProductResponse;
import com.finlogix.governance.dto.SupplyChainShockRequest;
import com.finlogix.governance.dto.SupplyChainShockResponse;
import com.finlogix.governance.entity.FinancialAlertEntity;
import com.finlogix.governance.repository.FinancialAlertRepository;
import com.finlogix.governance.service.impl.FinancialAlertServiceImpl;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FinancialAlertServiceTest {

    @Mock
    private FinancialAlertRepository financialAlertRepository;

    @Mock
    private InventoryClient inventoryClient;

    private FinancialAlertService alertService;

    private UUID ownerId;
    private UUID accountantId;
    private UUID productId;
    private ActorContext ownerActor;
    private ActorContext accountantActor;
    private ActorContext salesActor;
    private InternalProductSummaryDto batProduct;

    @BeforeEach
    void setUp() {
        alertService = new FinancialAlertServiceImpl(financialAlertRepository, inventoryClient);

        ownerId = UUID.randomUUID();
        accountantId = UUID.randomUUID();
        productId = UUID.randomUUID();
        ownerActor = new ActorContext(ownerId, "owner@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));
        accountantActor = new ActorContext(accountantId, "acct@victorysports.in", Set.of(RoleCode.ROLE_ACCOUNTANT));
        salesActor = new ActorContext(UUID.randomUUID(), "sales@victorysports.in",
                Set.of(RoleCode.ROLE_SALES_OFFICER));

        batProduct = new InternalProductSummaryDto(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", "Cricket", "PCS",
                12, 15, 30, new BigDecimal("1000.00"), new BigDecimal("2000.00"), 1L, true);

        lenient().when(financialAlertRepository.saveAndFlush(any(FinancialAlertEntity.class))).thenAnswer(inv -> {
            FinancialAlertEntity e = inv.getArgument(0);
            if (e.getAlertId() == null) {
                e.setAlertId(UUID.randomUUID());
            }
            if (e.getCreatedAt() == null) {
                e.setCreatedAt(OffsetDateTime.now());
            }
            return e;
        });
    }

    private static FinancialAlertEntity openAlert(AlertType type, UUID productId) {
        FinancialAlertEntity entity = new FinancialAlertEntity();
        entity.setAlertId(UUID.randomUUID());
        entity.setAlertType(type);
        entity.setProductId(productId);
        entity.setTitle("Alert: " + type);
        entity.setMessage("Threshold breached");
        entity.setOldValue(new BigDecimal("1000.00"));
        entity.setNewValue(new BigDecimal("1250.00"));
        entity.setStatus(AlertStatus.OPEN);
        entity.setCreatedAt(OffsetDateTime.now());
        return entity;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void resolvesAcknowledgesBulkRepricesAndSimulatesShock() {
            FinancialAlertEntity qualityAlert = openAlert(AlertType.VENDOR_QUALITY_ALERT, null);
            when(financialAlertRepository.findByIdForUpdate(qualityAlert.getAlertId()))
                    .thenReturn(Optional.of(qualityAlert));

            FinancialAlertResponse acked = alertService.acknowledgeAlert(qualityAlert.getAlertId(), accountantActor);
            assertEquals(AlertStatus.ACKNOWLEDGED, acked.status());
            assertEquals(accountantId, acked.resolvedBy());

            FinancialAlertEntity spike1 = openAlert(AlertType.PRICE_SPIKE_ALERT, productId);
            FinancialAlertEntity spike2 = openAlert(AlertType.PRICE_SPIKE_ALERT, productId);
            when(inventoryClient.updateSellingPrice(eq(productId),
                    eq(new InternalUpdateSellingPriceRequest(new BigDecimal("2499.56"), ownerId))))
                    .thenReturn(new InternalProductSummaryDto(productId, "SPT-BAT-KW01", "Kashmir Willow Bat",
                            "Cricket", "PCS", 12, 15, 30, new BigDecimal("1000.00"), new BigDecimal("2499.56"), 2L,
                            true));
            when(financialAlertRepository.findByProductIdAndAlertTypeAndStatus(productId, AlertType.PRICE_SPIKE_ALERT,
                    AlertStatus.OPEN)).thenReturn(List.of(spike1, spike2));

            RepriceProductResponse repriced = alertService.resolvePriceSpikeAndReprice(productId,
                    new RepriceProductRequest(new BigDecimal("2499.555")), ownerActor);
            assertEquals(new BigDecimal("2499.56"), repriced.newSellingPrice());
            assertEquals(2, repriced.resolvedAlertCount());
            assertEquals(AlertStatus.RESOLVED, spike1.getStatus());
            assertEquals(ownerId, spike2.getResolvedBy());

            // Shock simulator: cost 1000, +20% inflation = 1200, 20% defect -> 1200/0.8 = 1500.00
            // Margin ratio = (2000-1000)/2000 = 0.5 -> recommended = 1500/0.5 = 3000.00
            // Eroded margin % = ((2000 - 1500)/2000)*100 = 25.00%
            when(inventoryClient.getProduct(productId)).thenReturn(batProduct);
            SupplyChainShockResponse shock = alertService.simulateSupplyChainShock(new SupplyChainShockRequest(
                    productId, new BigDecimal("20.00"), new BigDecimal("20.00")), accountantActor);
            assertEquals(new BigDecimal("1200.00"), shock.inflatedCost());
            assertEquals(new BigDecimal("1500.00"), shock.effectiveUnitCost());
            assertEquals(new BigDecimal("25.00"), shock.erodedMarginPct());
            assertEquals(new BigDecimal("3000.00"), shock.recommendedSellingPrice());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsInvalidRepriceDoubleResolveShockDefectAndRbac() {
            FinancialAlertEntity alert = openAlert(AlertType.LOW_STOCK_ALERT, productId);
            assertThrows(ForbiddenException.class, () -> alertService.resolveAlert(alert.getAlertId(), salesActor));
            assertThrows(ValidationException.class, () -> alertService.resolvePriceSpikeAndReprice(productId,
                    new RepriceProductRequest(BigDecimal.ZERO), ownerActor));
            assertThrows(ValidationException.class, () -> alertService.resolvePriceSpikeAndReprice(productId,
                    new RepriceProductRequest(new BigDecimal("0.001")), ownerActor));
            assertThrows(ValidationException.class, () -> alertService.simulateSupplyChainShock(
                    new SupplyChainShockRequest(productId, BigDecimal.TEN, new BigDecimal("100.00")), ownerActor));

            UUID missingId = UUID.randomUUID();
            when(financialAlertRepository.findByIdForUpdate(missingId)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class, () -> alertService.resolveAlert(missingId, ownerActor));

            alert.setStatus(AlertStatus.RESOLVED);
            when(financialAlertRepository.findByIdForUpdate(alert.getAlertId())).thenReturn(Optional.of(alert));
            assertThrows(InvalidStateTransitionException.class,
                    () -> alertService.acknowledgeAlert(alert.getAlertId(), accountantActor));
            assertThrows(InvalidStateTransitionException.class,
                    () -> alertService.resolveAlert(alert.getAlertId(), ownerActor));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void suppressesDuplicateLowStockAlertsAndAppliesFallbackMarginFormula() {
            FinancialAlertEntity existingOpenLow = openAlert(AlertType.LOW_STOCK_ALERT, productId);
            when(financialAlertRepository.findFirstByProductIdAndAlertTypeAndStatusOrderByCreatedAtDesc(productId,
                    AlertType.LOW_STOCK_ALERT, AlertStatus.OPEN)).thenReturn(Optional.of(existingOpenLow));

            InternalAlertResponse deduped = alertService.createAlert(new InternalCreateAlertRequest(
                    AlertType.LOW_STOCK_ALERT, productId, null, UUID.randomUUID(), "Low Stock", "Below reorder point",
                    new BigDecimal("30.00"), new BigDecimal("12.00"), true));
            assertEquals(existingOpenLow.getAlertId(), deduped.alertId());
            verify(financialAlertRepository, never()).saveAndFlush(any());

            // Non-LOW_STOCK alerts still insert normally
            InternalAlertResponse spikeCreated = alertService.createAlert(new InternalCreateAlertRequest(
                    AlertType.PRICE_SPIKE_ALERT, productId, UUID.randomUUID(), UUID.randomUUID(), "Spike",
                    "Cost jumped", new BigDecimal("1000.00"), new BigDecimal("1200.00"), false));
            assertEquals(AlertType.PRICE_SPIKE_ALERT, spikeCreated.alertType());
            verify(financialAlertRepository).saveAndFlush(any(FinancialAlertEntity.class));

            // baseCost 1000 >= sellingPrice 1000 -> fallback 0.25 -> spikeCost 1200 / 0.75 = 1600.00
            assertEquals(new BigDecimal("1600.00"), FinancialAlertServiceImpl.calculateRecommendedReprice(
                    new BigDecimal("1000.00"), new BigDecimal("1000.00"), new BigDecimal("1200.00")));

            // sellingPrice 2000, baseCost 1000 -> spikeCost 900 -> 1800 < 2000 -> floored at 2000.00
            assertEquals(new BigDecimal("2000.00"), FinancialAlertServiceImpl.calculateRecommendedReprice(
                    new BigDecimal("2000.00"), new BigDecimal("1000.00"), new BigDecimal("900.00")));
        }
    }
}
