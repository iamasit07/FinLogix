package com.finlogix.service;

import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.Vendor;
import com.finlogix.beans.VendorProductQuote;
import com.finlogix.dto.ShortfallItemDto;
import com.finlogix.dto.VendorComparisonOptionDto;
import com.finlogix.dto.VendorReliabilityDto;
import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.ReliabilityStatus;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.InventoryShortfallServiceImpl;
import com.finlogix.stub.InMemoryGoodsReceiptDao;
import com.finlogix.stub.InMemoryProductDao;
import com.finlogix.stub.InMemoryPurchaseOrderDao;
import com.finlogix.stub.InMemoryShopPolicyDao;
import com.finlogix.stub.InMemoryVendorDao;
import com.finlogix.stub.InMemoryVendorProductQuoteDao;
import com.finlogix.stub.InMemoryVendorReliabilityDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryShortfallServiceTest {

    private InMemoryProductDao productDao;
    private InMemoryVendorDao vendorDao;
    private InMemoryPurchaseOrderDao poDao;
    private InMemoryGoodsReceiptDao grDao;
    private InMemoryVendorProductQuoteDao quoteDao;
    private InventoryShortfallService shortfallService;
    private UUID dummyUserId;

    @BeforeEach
    void setUp() {
        productDao = new InMemoryProductDao();
        vendorDao = new InMemoryVendorDao();
        poDao = new InMemoryPurchaseOrderDao();
        grDao = new InMemoryGoodsReceiptDao();
        quoteDao = new InMemoryVendorProductQuoteDao(vendorDao, productDao);
        InMemoryShopPolicyDao policyDao = new InMemoryShopPolicyDao();
        dummyUserId = UUID.randomUUID();

        policyDao.save(new ShopPolicy(
                UUID.randomUUID(), true, "Victory Sports Emporium", "09AABCV4821M1Z5", "Meerut", "INR",
                new BigDecimal("50000.00"), new BigDecimal("5.00"), new BigDecimal("10.00"),
                new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"),
                dummyUserId, OffsetDateTime.now()
        ));

        InMemoryVendorReliabilityDao reliabilityDao = new InMemoryVendorReliabilityDao(
                vendorDao, policyDao, poDao, grDao, quoteDao, productDao);
        shortfallService = new InventoryShortfallServiceImpl(productDao, reliabilityDao);
    }

    private void recordReceipt(Vendor vendor, Product product, int received, int damaged, int delayDays) {
        PurchaseOrderItem poItem = new PurchaseOrderItem();
        poItem.setProductId(product.getProductId());
        poItem.setOrderedQty(received);
        poItem.setUnitPrice(new BigDecimal("1000.00"));
        poItem.setBaselinePrice(new BigDecimal("1000.00"));

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber("PO-" + UUID.randomUUID().toString().substring(0, 8));
        po.setVendorId(vendor.getVendorId());
        po.setCreatedBy(dummyUserId);
        po.setStatus(PurchaseOrderStatus.RECEIVED);
        po.setTotalAmount(new BigDecimal("1000.00").multiply(BigDecimal.valueOf(received)));
        po.setExpectedDeliveryDate(LocalDate.now().minusDays(delayDays));
        po.setItems(List.of(poItem));
        PurchaseOrder createdPo = poDao.create(po);

        GoodsReceiptItem grItem = new GoodsReceiptItem();
        grItem.setPoItemId(createdPo.getItems().get(0).getPoItemId());
        grItem.setReceivedQty(received);
        grItem.setDamagedQty(damaged);
        grItem.setIssueTag(damaged > 0 ? GoodsReceiptIssueTag.DEFECTIVE : GoodsReceiptIssueTag.NONE);

        GoodsReceipt gr = new GoodsReceipt();
        gr.setPoId(createdPo.getPoId());
        gr.setReceivedBy(dummyUserId);
        gr.setReceiptRefNumber("GRN-" + UUID.randomUUID().toString().substring(0, 6));
        gr.setDocumentUrl("https://docs.vse.in/grn.pdf");
        gr.setActualReceivedDate(LocalDate.now());
        gr.setDelayDays(delayDays);
        gr.setItems(List.of(grItem));
        grDao.create(gr);
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void ranksShortfallVendorOptionsByEffectiveUnitCostAndOnTimeTieBreak() {
            Product lowBat = productDao.create(new Product(
                    null, "SPT-BAT-01", "Kashmir Willow Bat", "SG", "Cricket", null, "PCS",
                    12, 15, 30, new BigDecimal("1400.00"), new BigDecimal("2400.00"), 0L, true, null));
            // Exact reorder_point (30 == 30) should NOT appear in shortfalls
            productDao.create(new Product(
                    null, "SPT-BAT-02", "Full Stock Bat", "SG", "Cricket", null, "PCS",
                    30, 15, 30, new BigDecimal("1400.00"), new BigDecimal("2400.00"), 0L, true, null));

            Vendor reliable = vendorDao.create(new Vendor(
                    null, "Reliable Corp", "09AABCR1111K1Z5", null, "9811010001", null, "Net 15 Days", true, null));
            Vendor risky = vendorDao.create(new Vendor(
                    null, "Risky Corp", "09AABCR2222K1Z5", null, "9811010002", null, "Net 15 Days", true, null));
            Vendor newVendor = vendorDao.create(new Vendor(
                    null, "New Corp", "09AABCR3333K1Z5", null, "9811010003", null, "Net 15 Days", true, null));

            recordReceipt(reliable, lowBat, 100, 0, 0);
            recordReceipt(risky, lowBat, 100, 20, 2); // 20% defect, 0% on-time -> HIGH_RISK

            // Risky quotes 1000 -> effective 1250.00; Reliable quotes 1100 -> effective 1100.00 (100% on-time);
            // NewVendor quotes 1100 -> effective 1100.00 (100% on-time, NEW_VENDOR)
            quoteDao.upsert(new VendorProductQuote(null, risky.getVendorId(), lowBat.getProductId(),
                    new BigDecimal("1000.00"), 2, null));
            quoteDao.upsert(new VendorProductQuote(null, reliable.getVendorId(), lowBat.getProductId(),
                    new BigDecimal("1100.00"), 3, null));
            quoteDao.upsert(new VendorProductQuote(null, newVendor.getVendorId(), lowBat.getProductId(),
                    new BigDecimal("1100.00"), 4, null));

            List<ShortfallItemDto> shortfalls = shortfallService.getShortfallsWithVendorComparison();
            assertEquals(1, shortfalls.size());
            ShortfallItemDto item = shortfalls.get(0);
            assertEquals(18, item.getDeficitQty());
            assertEquals(3, item.getVendorOptions().size());

            VendorComparisonOptionDto first = item.getVendorOptions().get(0);
            assertTrue(first.isRecommended());
            assertFalse(first.isRequiresOwnerApproval());
            assertEquals(new BigDecimal("1100.00"), first.getEffectiveUnitCost());

            VendorComparisonOptionDto last = item.getVendorOptions().get(2);
            assertEquals(risky.getVendorId(), last.getVendorId());
            assertEquals(new BigDecimal("1250.00"), last.getEffectiveUnitCost());
            assertTrue(last.isRequiresOwnerApproval());
            assertFalse(last.isRecommended());

            VendorReliabilityDto newCard = shortfallService.getVendorReliabilityScorecard(newVendor.getVendorId());
            assertEquals(ReliabilityStatus.NEW_VENDOR, newCard.getReliabilityStatus());
            assertEquals(3, shortfallService.getAllVendorReliabilityScorecards().size());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsMissingProductOrVendorLookupsAndInvalidMathInputs() {
            assertThrows(ResourceNotFoundException.class,
                    () -> shortfallService.getVendorComparisonForProduct(UUID.randomUUID()));
            assertThrows(ResourceNotFoundException.class,
                    () -> shortfallService.getVendorReliabilityScorecard(UUID.randomUUID()));
            assertThrows(ValidationException.class,
                    () -> InventoryShortfallServiceImpl.calculateEffectiveUnitCost(BigDecimal.ZERO, BigDecimal.TEN));
            assertThrows(ValidationException.class,
                    () -> InventoryShortfallServiceImpl.calculateEffectiveUnitCost(BigDecimal.TEN, new BigDecimal("-1")));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void guardsAgainstHundredPercentDefectRateAndPlacesUnrankableVendorLast() {
            assertNull(InventoryShortfallServiceImpl.calculateEffectiveUnitCost(
                    new BigDecimal("1000.00"), new BigDecimal("100.00")));
            assertEquals(new BigDecimal("1111.11"), InventoryShortfallServiceImpl.calculateEffectiveUnitCost(
                    new BigDecimal("1000.00"), new BigDecimal("10.00")));

            Product lowBall = productDao.create(new Product(
                    null, "SPT-BALL-01", "Leather Ball", "SG", "Cricket", null, "PCS",
                    2, 5, 10, new BigDecimal("300.00"), new BigDecimal("500.00"), 0L, true, null));

            Vendor allBroken = vendorDao.create(new Vendor(
                    null, "100% Broken Vendor", "09AABCB1111K1Z5", null, "9811010010", null, "Net 15 Days", true, null));
            Vendor reliable = vendorDao.create(new Vendor(
                    null, "Good Vendor", "09AABCG1111K1Z5", null, "9811010011", null, "Net 15 Days", true, null));

            recordReceipt(allBroken, lowBall, 10, 10, 0); // 100% defect!
            recordReceipt(reliable, lowBall, 10, 0, 0);

            quoteDao.upsert(new VendorProductQuote(null, allBroken.getVendorId(), lowBall.getProductId(),
                    new BigDecimal("200.00"), 1, null));
            quoteDao.upsert(new VendorProductQuote(null, reliable.getVendorId(), lowBall.getProductId(),
                    new BigDecimal("350.00"), 2, null));

            List<VendorComparisonOptionDto> options =
                    shortfallService.getVendorComparisonForProduct(lowBall.getProductId());
            assertEquals(2, options.size());
            assertEquals(reliable.getVendorId(), options.get(0).getVendorId());
            assertTrue(options.get(0).isRecommended());

            assertEquals(allBroken.getVendorId(), options.get(1).getVendorId());
            assertNull(options.get(1).getEffectiveUnitCost());
            assertTrue(options.get(1).isRequiresOwnerApproval());
            assertFalse(options.get(1).isRecommended());
        }
    }
}
