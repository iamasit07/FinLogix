package com.finlogix.inventory;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalDeductStockRequest;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationItemDto;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.InsufficientStockException;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.inventory.dto.CreateProductRequest;
import com.finlogix.inventory.dto.UpdateProductRequest;
import com.finlogix.inventory.entity.ProductEntity;
import com.finlogix.inventory.repository.ProductRepository;
import com.finlogix.inventory.service.ProductService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InventoryPostgresIntegrationTest {

    private static final String INTERNAL_KEY = "finlogix-internal-dev-key-2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductService productService;

    private final List<UUID> createdProductIds = new ArrayList<>();

    @AfterEach
    void cleanupCreatedProducts() {
        if (!createdProductIds.isEmpty()) {
            productRepository.deleteAllByIdInBatch(createdProductIds);
            createdProductIds.clear();
        }
    }

    private ProductEntity saveFixture(String skuPrefix, int availableQty, int reorderPoint, boolean active) {
        ProductEntity entity = new ProductEntity();
        entity.setSkuCode(skuPrefix + "-" + UUID.randomUUID().toString().substring(0, 8));
        entity.setProductName("Victory Sports Test SKU");
        entity.setBrand("SG");
        entity.setSportCategory("Cricket");
        entity.setSizeSpec("Full");
        entity.setUnitOfMeasure("PCS");
        entity.setAvailableQty(availableQty);
        entity.setSafetyBuffer(10);
        entity.setReorderPoint(reorderPoint);
        entity.setLandedCost(new BigDecimal("1000.00"));
        entity.setSellingPrice(new BigDecimal("1600.00"));
        entity.setActive(active);
        ProductEntity saved = productRepository.saveAndFlush(entity);
        createdProductIds.add(saved.getProductId());
        return saved;
    }

    @Test
    @DisplayName("Full PostgreSQL product lifecycle, Sales Officer masking, @Version conflict, and shortfall boundary")
    void fullProductLifecycleAndOptimisticLockInPostgres() throws Exception {
        String ownerToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "owner@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));
        String salesToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "sales@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));
        String storeToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "store@victorysports.in",
                List.of(RoleCode.ROLE_STOREKEEPER));

        String sku = "SPT-PG-" + UUID.randomUUID().toString().substring(0, 8);
        MvcResult createResult = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(sku, "Kashmir Willow Bat",
                                "SG", "Cricket", "SH", null, 30, 15, 30, new BigDecimal("1450.00"),
                                new BigDecimal("2450.00")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.lowStock").value(false))
                .andReturn();

        UUID productId = UUID.fromString(
                objectMapper.readTree(createResult.getResponse().getContentAsString()).get("productId").asText());
        createdProductIds.add(productId);

        // Duplicate SKU returns 409
        mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(sku, "Dup", "SG",
                                "Cricket", null, "PCS", 5, 5, 10, BigDecimal.TEN, BigDecimal.TEN))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_RESOURCE"));

        // Sales Officer sees masked landedCost
        mockMvc.perform(get("/api/v1/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.landedCost").value(nullValue()))
                .andExpect(jsonPath("$.unitMarginPct").value(nullValue()))
                .andExpect(jsonPath("$.sellingPrice").value(2450.00));

        // Exact reorder_point (30 == 30) is NOT in shortfalls; deduct 1 -> 29 triggers shortfall
        mockMvc.perform(get("/api/v1/products/shortfalls")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.productId == '" + productId + "')]").isEmpty());

        mockMvc.perform(patch("/api/v1/products/" + productId + "/stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":-1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQty").value(29))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.lowStock").value(true));

        mockMvc.perform(get("/api/v1/products/shortfalls")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.productId == '" + productId + "')]", hasSize(1)));

        // Stale expectedVersion=0 fails with 409 OPTIMISTIC_LOCK_CONFLICT; current version=1 succeeds and bumps to 2
        UpdateProductRequest staleUpdate = new UpdateProductRequest(sku, "Kashmir Willow Bat Pro", "SG", "Cricket",
                "SH", "PCS", 15, 30, new BigDecimal("1500.00"), new BigDecimal("2600.00"), 0L);
        mockMvc.perform(put("/api/v1/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staleUpdate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("OPTIMISTIC_LOCK_CONFLICT"));

        UpdateProductRequest validUpdate = new UpdateProductRequest(sku, "Kashmir Willow Bat Pro", "SG", "Cricket",
                "SH", "PCS", 15, 30, new BigDecimal("1500.00"), new BigDecimal("2600.00"), 1L);
        mockMvc.perform(put("/api/v1/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.sellingPrice").value(2600.00));

        // Exact zero drain allowed, over-drain returns 409 INSUFFICIENT_STOCK
        mockMvc.perform(patch("/api/v1/products/" + productId + "/stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":-29}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQty").value(0));

        mockMvc.perform(patch("/api/v1/products/" + productId + "/stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":-1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_STOCK"));

        // Internal endpoints mutate stock & price cleanly
        mockMvc.perform(post("/internal/v1/products/receive-stock")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalReceiveStockRequest(UUID.randomUUID(),
                                UUID.randomUUID(), List.of(new InternalStockMutationItemDto(productId, 35))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedProducts[0].newAvailableQty").value(35))
                .andExpect(jsonPath("$.updatedProducts[0].belowReorderPoint").value(false));

        mockMvc.perform(patch("/internal/v1/products/" + productId + "/selling-price")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InternalUpdateSellingPriceRequest(new BigDecimal("2750.00"), UUID.randomUUID()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sellingPrice").value(2750.00));
    }

    @Test
    @DisplayName("Deadlock-free PESSIMISTIC_WRITE ordering serializes concurrent stock deductions without negative stock")
    void concurrentDeductStockUsesPessimisticWriteWithoutDeadlockOrOverdraw() throws Exception {
        ProductEntity first = saveFixture("CONC-A", 10, 5, true);
        ProductEntity second = saveFixture("CONC-B", 10, 5, true);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        // Pass items in opposite orders to verify findAllByIdInForUpdate(ORDER BY productId ASC) prevents deadlocks
        Callable<Boolean> task1 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                InternalStockMutationResponse resp = productService.deductStock(new InternalDeductStockRequest(
                        UUID.randomUUID(), UUID.randomUUID(),
                        List.of(new InternalStockMutationItemDto(first.getProductId(), 6),
                                new InternalStockMutationItemDto(second.getProductId(), 6))));
                return resp.updatedProducts().size() == 2;
            } catch (InsufficientStockException ex) {
                return false;
            }
        };

        Callable<Boolean> task2 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                InternalStockMutationResponse resp = productService.deductStock(new InternalDeductStockRequest(
                        UUID.randomUUID(), UUID.randomUUID(),
                        List.of(new InternalStockMutationItemDto(second.getProductId(), 6),
                                new InternalStockMutationItemDto(first.getProductId(), 6))));
                return resp.updatedProducts().size() == 2;
            } catch (InsufficientStockException ex) {
                return false;
            }
        };

        try {
            Future<Boolean> f1 = pool.submit(task1);
            Future<Boolean> f2 = pool.submit(task2);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            boolean r1 = f1.get(15, TimeUnit.SECONDS);
            boolean r2 = f2.get(15, TimeUnit.SECONDS);

            // Exactly one deduction of 6 succeeds, leaving 4 units (>= 0); the other fails with InsufficientStockException
            assertTrue(r1 ^ r2, "Expected exactly one concurrent deduction to succeed and one to fail");

            ProductEntity reloadedFirst = productRepository.findById(first.getProductId()).orElseThrow();
            ProductEntity reloadedSecond = productRepository.findById(second.getProductId()).orElseThrow();
            assertEquals(4, reloadedFirst.getAvailableQty());
            assertEquals(4, reloadedSecond.getAvailableQty());
            assertEquals(1L, reloadedFirst.getVersion());
            assertEquals(1L, reloadedSecond.getVersion());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("JPA @Version rejects stale detached entity updates in PostgreSQL")
    void jpaVersionColumnRejectsStaleDetachedMerge() {
        ProductEntity created = saveFixture("VER-PG", 20, 10, true);
        assertEquals(0L, created.getVersion());

        ProductEntity staleCopy = productRepository.findById(created.getProductId()).orElseThrow();
        ProductEntity freshCopy = productRepository.findById(created.getProductId()).orElseThrow();

        freshCopy.setSellingPrice(new BigDecimal("1750.00"));
        ProductEntity savedFresh = productRepository.saveAndFlush(freshCopy);
        assertEquals(1L, savedFresh.getVersion());

        staleCopy.setSellingPrice(new BigDecimal("1800.00"));
        org.junit.jupiter.api.Assertions.assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> productRepository.saveAndFlush(staleCopy));
    }

    @Test
    @DisplayName("Excludes inactive low-stock products from shortfalls")
    void excludesInactiveProductsFromShortfalls() {
        ProductEntity inactiveLow = saveFixture("INACT-LOW", 2, 30, false);
        List<ProductEntity> shortfalls = productRepository.findShortfalls();
        assertFalse(shortfalls.stream().anyMatch(p -> p.getProductId().equals(inactiveLow.getProductId())));
    }
}
