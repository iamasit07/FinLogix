package com.finlogix.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

import com.finlogix.common.dto.internal.InternalDeductStockRequest;
import com.finlogix.common.dto.internal.InternalProductBatchRequest;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationItemDto;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InsufficientStockException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.inventory.dto.AdjustStockRequest;
import com.finlogix.inventory.dto.CreateProductRequest;
import com.finlogix.inventory.dto.ProductResponse;
import com.finlogix.inventory.dto.UpdateProductRequest;
import com.finlogix.inventory.entity.ProductEntity;
import com.finlogix.inventory.repository.ProductRepository;
import com.finlogix.inventory.service.impl.ProductServiceImpl;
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
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    private ProductServiceImpl productService;
    private ActorContext ownerActor;
    private ActorContext accountantActor;
    private ActorContext storekeeperActor;
    private ActorContext salesOfficerActor;
    private ActorContext multiRoleSalesAndOwnerActor;

    @BeforeEach
    void setUp() {
        productService = new ProductServiceImpl(productRepository);
        ownerActor = new ActorContext(UUID.randomUUID(), "owner@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));
        accountantActor = new ActorContext(UUID.randomUUID(), "acct@victorysports.in", Set.of(RoleCode.ROLE_ACCOUNTANT));
        storekeeperActor = new ActorContext(UUID.randomUUID(), "store@victorysports.in",
                Set.of(RoleCode.ROLE_STOREKEEPER));
        salesOfficerActor = new ActorContext(UUID.randomUUID(), "sales@victorysports.in",
                Set.of(RoleCode.ROLE_SALES_OFFICER));
        multiRoleSalesAndOwnerActor = new ActorContext(UUID.randomUUID(), "hybrid@victorysports.in",
                Set.of(RoleCode.ROLE_SALES_OFFICER, RoleCode.ROLE_SHOP_OWNER));
    }

    @Test
    @DisplayName("Creates product with default UOM and rounds money HALF_UP")
    void createsProductAndComputesMargin() {
        when(productRepository.findBySkuCode("SPT-BAT-KW01")).thenReturn(Optional.empty());
        when(productRepository.saveAndFlush(any(ProductEntity.class))).thenAnswer(inv -> {
            ProductEntity entity = inv.getArgument(0);
            entity.setProductId(UUID.randomUUID());
            return entity;
        });

        ProductResponse created = productService.createProduct(new CreateProductRequest("  SPT-BAT-KW01 ",
                "Kashmir Willow Bat", "SG", "Cricket", "   ", null, 12, 15, 30,
                new BigDecimal("1450.125"), new BigDecimal("2450.00")), storekeeperActor);

        assertNotNull(created.productId());
        assertEquals("SPT-BAT-KW01", created.skuCode());
        assertEquals("PCS", created.unitOfMeasure());
        assertNull(created.sizeSpec());
        assertEquals(new BigDecimal("1450.13"), created.landedCost());
        assertTrue(created.lowStock());
    }

    @Test
    @DisplayName("Masks landedCost and unitMarginPct only for ROLE_SALES_OFFICER-only actors")
    void masksLandedCostOnlyForSalesOnlyActor() {
        ProductEntity bat = productEntity(UUID.randomUUID(), "SPT-BAT-KW01", 10, 30, true);
        when(productRepository.findById(bat.getProductId())).thenReturn(Optional.of(bat));
        when(productRepository.findAllByOrderBySkuCodeAsc()).thenReturn(List.of(bat));

        ProductResponse salesSingle = productService.getProductById(bat.getProductId(), salesOfficerActor);
        assertNull(salesSingle.landedCost());
        assertNull(salesSingle.unitMarginPct());
        assertEquals(new BigDecimal("2450.00"), salesSingle.sellingPrice());

        List<ProductResponse> salesList = productService.getProducts(false, null, salesOfficerActor);
        assertNull(salesList.get(0).landedCost());

        ProductResponse storeView = productService.getProductById(bat.getProductId(), storekeeperActor);
        assertEquals(new BigDecimal("1450.00"), storeView.landedCost());
        assertNotNull(storeView.unitMarginPct());

        ProductResponse multiRoleView = productService.getProductById(bat.getProductId(), multiRoleSalesAndOwnerActor);
        assertEquals(new BigDecimal("1450.00"), multiRoleView.landedCost());
    }

    @Test
    @DisplayName("Enforces RBAC on price updates, optimistic lock expectedVersion, and stock boundaries")
    void enforcesUpdateRbacOptimisticLockAndStockBoundaries() {
        UUID productId = UUID.randomUUID();
        ProductEntity bat = productEntity(productId, "SPT-BAT-KW01", 10, 10, true);
        bat.setVersion(2L);

        when(productRepository.findById(productId)).thenReturn(Optional.of(bat));

        // Storekeeper cannot change price
        assertThrows(ForbiddenException.class, () -> productService.updateProduct(productId,
                new UpdateProductRequest("SPT-BAT-KW01", "Bat", "SG", "Cricket", null, "PCS", 15, 10,
                        new BigDecimal("1500.00"), new BigDecimal("2450.00"), 2L),
                storekeeperActor));

        // Accountant can change price, but stale expectedVersion fails with OptimisticLockingFailureException
        assertThrows(ObjectOptimisticLockingFailureException.class, () -> productService.updateProduct(productId,
                new UpdateProductRequest("SPT-BAT-KW01", "Bat", "SG", "Cricket", null, "PCS", 15, 10,
                        new BigDecimal("1500.00"), new BigDecimal("2600.00"), 1L),
                accountantActor));

        when(productRepository.findByIdForUpdate(productId)).thenReturn(Optional.of(bat));
        assertThrows(InsufficientStockException.class,
                () -> productService.adjustStock(productId, new AdjustStockRequest(-11), storekeeperActor));

        when(productRepository.saveAndFlush(any(ProductEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        ProductResponse exactZero = productService.adjustStock(productId, new AdjustStockRequest(-10),
                storekeeperActor);
        assertEquals(0, exactZero.availableQty());
        assertTrue(exactZero.lowStock());

        bat.setActive(false);
        assertThrows(BusinessRuleException.class,
                () -> productService.adjustStock(productId, new AdjustStockRequest(1), ownerActor));
        assertThrows(InvalidStateTransitionException.class,
                () -> productService.deactivateProduct(productId, ownerActor));
    }

    @Test
    @DisplayName("Rejects duplicate SKU, unauthorized actors, and negative inputs")
    void rejectsDuplicatesUnauthorizedAndInvalidInputs() {
        assertThrows(ForbiddenException.class,
                () -> productService.createProduct(new CreateProductRequest("SKU-1", "Bat", "SG", "Cricket", null,
                        "PCS", 1, 1, 1, BigDecimal.TEN, BigDecimal.TEN), salesOfficerActor));
        assertThrows(ForbiddenException.class, () -> productService.getShortfalls(salesOfficerActor));
        assertThrows(ValidationException.class,
                () -> productService.createProduct(new CreateProductRequest(" ", "Bat", "SG", "Cricket", null,
                        "PCS", 1, 1, 1, BigDecimal.TEN, BigDecimal.TEN), ownerActor));
        assertThrows(ValidationException.class,
                () -> productService.createProduct(new CreateProductRequest("SKU-1", "Bat", "SG", "Cricket", null,
                        "PCS", 1, 1, 1, new BigDecimal("-0.01"), BigDecimal.TEN), ownerActor));

        when(productRepository.findBySkuCode("DUP-1"))
                .thenReturn(Optional.of(productEntity(UUID.randomUUID(), "DUP-1", 5, 10, true)));
        assertThrows(DuplicateResourceException.class,
                () -> productService.createProduct(new CreateProductRequest("DUP-1", "Bat", "SG", "Cricket", null,
                        "PCS", 1, 1, 1, BigDecimal.TEN, BigDecimal.TEN), ownerActor));
    }

    @Test
    @DisplayName("Handles internal receiveStock, deductStock aggregation, batch lookup, and reprice")
    void handlesInternalStockMutationsAndReprice() {
        UUID id1 = UUID.fromString("00000000-0000-4000-8000-000000000001");
        UUID id2 = UUID.fromString("00000000-0000-4000-8000-000000000002");
        ProductEntity p1 = productEntity(id1, "SKU-1", 10, 8, true);
        ProductEntity p2 = productEntity(id2, "SKU-2", 5, 10, true);

        when(productRepository.findAllByIdInForUpdate(anyCollection())).thenReturn(List.of(p1, p2));
        when(productRepository.saveAllAndFlush(anyCollection())).thenAnswer(inv -> inv.getArgument(0));

        // Duplicate id1 lines aggregate (3 + 2 = 5 -> available drops from 10 to 5 < reorder 8)
        InternalStockMutationResponse deducted = productService.deductStock(new InternalDeductStockRequest(
                UUID.randomUUID(), ownerActor.getActorId(),
                List.of(new InternalStockMutationItemDto(id2, 2), new InternalStockMutationItemDto(id1, 3),
                        new InternalStockMutationItemDto(id1, 2))));

        assertEquals(2, deducted.updatedProducts().size());
        assertEquals(5, deducted.updatedProducts().get(0).newAvailableQty());
        assertTrue(deducted.updatedProducts().get(0).belowReorderPoint());

        // Over-deduction fails cleanly
        assertThrows(InsufficientStockException.class,
                () -> productService.deductStock(new InternalDeductStockRequest(UUID.randomUUID(),
                        ownerActor.getActorId(), List.of(new InternalStockMutationItemDto(id1, 6)))));

        // Missing product in batch lock throws ResourceNotFoundException
        UUID missingId = UUID.randomUUID();
        assertThrows(ResourceNotFoundException.class,
                () -> productService.receiveStock(new InternalReceiveStockRequest(UUID.randomUUID(),
                        ownerActor.getActorId(), List.of(new InternalStockMutationItemDto(missingId, 5)))));

        // Batch & reprice
        when(productRepository.findAllByProductIdIn(anyCollection())).thenReturn(List.of(p1));
        List<InternalProductSummaryDto> batch = productService
                .getInternalProductsBatch(new InternalProductBatchRequest(List.of(id1)));
        assertEquals(1, batch.size());

        when(productRepository.findByIdForUpdate(id1)).thenReturn(Optional.of(p1));
        when(productRepository.saveAndFlush(any(ProductEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        InternalProductSummaryDto repriced = productService.updateSellingPrice(id1,
                new InternalUpdateSellingPriceRequest(new BigDecimal("2999.995"), accountantActor.getActorId()));
        assertEquals(new BigDecimal("3000.00"), repriced.sellingPrice());

        assertThrows(ValidationException.class, () -> productService.updateSellingPrice(id1,
                new InternalUpdateSellingPriceRequest(new BigDecimal("0.004"), accountantActor.getActorId())));
    }

    private static ProductEntity productEntity(UUID id, String sku, int qty, int reorderPoint, boolean active) {
        ProductEntity p = new ProductEntity();
        p.setProductId(id);
        p.setSkuCode(sku);
        p.setProductName("Kashmir Willow Bat");
        p.setBrand("SG");
        p.setSportCategory("Cricket");
        p.setUnitOfMeasure("PCS");
        p.setAvailableQty(qty);
        p.setSafetyBuffer(5);
        p.setReorderPoint(reorderPoint);
        p.setLandedCost(new BigDecimal("1450.00"));
        p.setSellingPrice(new BigDecimal("2450.00"));
        p.setVersion(0L);
        p.setActive(active);
        p.setUpdatedAt(OffsetDateTime.now());
        return p;
    }
}
