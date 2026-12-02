package com.finlogix.stub;

import com.finlogix.beans.Customer;
import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.SalesOrder;
import com.finlogix.beans.SalesOrderItem;
import com.finlogix.beans.Vendor;
import com.finlogix.dao.AnalyticsDao;
import com.finlogix.dao.ApprovalRequestDao;
import com.finlogix.dao.CustomerDao;
import com.finlogix.dao.FinancialAlertDao;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.VendorDao;
import com.finlogix.dao.VendorReliabilityDao;
import com.finlogix.dto.CategoryValuationDto;
import com.finlogix.dto.CustomerCreditAuditDto;
import com.finlogix.dto.SkuTraceabilityDto;
import com.finlogix.dto.SkuTraceabilityDto.GoodsReceiptTraceEntry;
import com.finlogix.dto.SkuTraceabilityDto.PurchaseTraceEntry;
import com.finlogix.dto.SkuTraceabilityDto.SalesTraceEntry;
import com.finlogix.dto.SkuUnitEconomicsDto;
import com.finlogix.dto.VendorReliabilityDto;
import com.finlogix.dto.VendorSpendDto;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.ReliabilityStatus;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.util.MoneyUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory implementation of {@link AnalyticsDao} backed by module test stubs.
 */
public class InMemoryAnalyticsDao implements AnalyticsDao {

    private final ProductDao productDao;
    private final VendorDao vendorDao;
    private final InMemoryPurchaseOrderDao purchaseOrderDao;
    private final InMemoryGoodsReceiptDao goodsReceiptDao;
    private final VendorReliabilityDao vendorReliabilityDao;
    private final CustomerDao customerDao;
    private final InMemorySalesOrderDao salesOrderDao;
    private final ApprovalRequestDao approvalRequestDao;
    private final FinancialAlertDao financialAlertDao;

    public InMemoryAnalyticsDao(ProductDao productDao,
                                VendorDao vendorDao,
                                InMemoryPurchaseOrderDao purchaseOrderDao,
                                InMemoryGoodsReceiptDao goodsReceiptDao,
                                VendorReliabilityDao vendorReliabilityDao,
                                CustomerDao customerDao,
                                InMemorySalesOrderDao salesOrderDao,
                                ApprovalRequestDao approvalRequestDao,
                                FinancialAlertDao financialAlertDao) {
        this.productDao = productDao;
        this.vendorDao = vendorDao;
        this.purchaseOrderDao = purchaseOrderDao;
        this.goodsReceiptDao = goodsReceiptDao;
        this.vendorReliabilityDao = vendorReliabilityDao;
        this.customerDao = customerDao;
        this.salesOrderDao = salesOrderDao;
        this.approvalRequestDao = approvalRequestDao;
        this.financialAlertDao = financialAlertDao;
    }

    @Override
    public List<CategoryValuationDto> findCategoryValuations() {
        Map<String, List<Product>> byCategory = new LinkedHashMap<>();
        for (Product product : productDao.findAll(false, null)) {
            byCategory.computeIfAbsent(product.getSportCategory(), ignored -> new ArrayList<>()).add(product);
        }

        List<CategoryValuationDto> rows = new ArrayList<>();
        for (Map.Entry<String, List<Product>> entry : byCategory.entrySet()) {
            long productCount = entry.getValue().size();
            long totalUnits = 0L;
            BigDecimal landed = MoneyUtils.ZERO;
            BigDecimal catalog = MoneyUtils.ZERO;
            for (Product p : entry.getValue()) {
                totalUnits += p.getAvailableQty();
                BigDecimal qty = BigDecimal.valueOf(p.getAvailableQty());
                landed = landed.add(MoneyUtils.multiply(qty, MoneyUtils.orZero(p.getLandedCost())));
                catalog = catalog.add(MoneyUtils.multiply(qty, MoneyUtils.orZero(p.getSellingPrice())));
            }
            landed = MoneyUtils.scale(landed);
            catalog = MoneyUtils.scale(catalog);
            BigDecimal embeddedProfit = MoneyUtils.max(MoneyUtils.ZERO, MoneyUtils.scale(catalog.subtract(landed)));
            rows.add(new CategoryValuationDto(
                    entry.getKey(),
                    productCount,
                    totalUnits,
                    landed,
                    catalog,
                    embeddedProfit,
                    computeMarginPct(catalog, landed)
            ));
        }

        rows.sort(Comparator.comparing(CategoryValuationDto::getLandedValue, Comparator.reverseOrder())
                .thenComparing(CategoryValuationDto::getSportCategory));
        return rows;
    }

    @Override
    public List<SkuUnitEconomicsDto> findSkuUnitEconomics() {
        return productDao.findAll(false, null).stream()
                .sorted(Comparator.comparing(Product::getSkuCode))
                .map(p -> {
                    BigDecimal landedCost = MoneyUtils.orZero(p.getLandedCost());
                    BigDecimal sellingPrice = MoneyUtils.orZero(p.getSellingPrice());
                    BigDecimal qty = BigDecimal.valueOf(p.getAvailableQty());
                    return new SkuUnitEconomicsDto(
                            p.getProductId(),
                            p.getSkuCode(),
                            p.getProductName(),
                            p.getSportCategory(),
                            p.getAvailableQty(),
                            p.getReorderPoint(),
                            landedCost,
                            sellingPrice,
                            computeMarginPct(sellingPrice, landedCost),
                            MoneyUtils.multiply(qty, landedCost),
                            MoneyUtils.multiply(qty, sellingPrice),
                            p.isActive() && p.getAvailableQty() < p.getReorderPoint(),
                            p.isActive()
                    );
                })
                .toList();
    }

    @Override
    public BigDecimal calculateDiscountLeakage() {
        BigDecimal sum = BigDecimal.ZERO;
        for (SalesOrder order : salesOrderDao.findAll(null)) {
            if (order.getStatus() != SalesOrderStatus.CANCELLED
                    && order.getStatus() != SalesOrderStatus.REJECTED) {
                sum = sum.add(MoneyUtils.orZero(order.getDiscountAmount()));
            }
        }
        return MoneyUtils.scale(sum);
    }

    @Override
    public List<VendorSpendDto> findVendorSpendBreakdown() {
        List<Vendor> vendors = vendorDao.findAll(false);
        List<PurchaseOrder> allPos = purchaseOrderDao.findAll(null);

        List<VendorSpendDto> rawRows = new ArrayList<>();
        BigDecimal totalSpend = MoneyUtils.ZERO;

        for (Vendor vendor : vendors) {
            long poCount = 0L;
            BigDecimal spend = MoneyUtils.ZERO;
            for (PurchaseOrder po : allPos) {
                if (po.getVendorId().equals(vendor.getVendorId())
                        && po.getStatus() != PurchaseOrderStatus.CANCELLED
                        && po.getStatus() != PurchaseOrderStatus.REJECTED) {
                    poCount++;
                    spend = spend.add(MoneyUtils.orZero(po.getTotalAmount()));
                }
            }
            spend = MoneyUtils.scale(spend);
            totalSpend = totalSpend.add(spend);

            Optional<VendorReliabilityDto> scorecardOpt = vendorReliabilityDao.findByVendorId(vendor.getVendorId());
            long deliveredOrders = scorecardOpt.map(VendorReliabilityDto::getDeliveredOrders).orElse(0L);
            BigDecimal onTimePct = scorecardOpt.map(VendorReliabilityDto::getOnTimeRatePct)
                    .orElse(new BigDecimal("100.00"));
            BigDecimal defectPct = scorecardOpt.map(VendorReliabilityDto::getDefectRatePct)
                    .orElse(MoneyUtils.ZERO);
            BigDecimal damageLoss = scorecardOpt.map(VendorReliabilityDto::getTotalDamageLossInr)
                    .orElse(MoneyUtils.ZERO);
            ReliabilityStatus reliabilityStatus = scorecardOpt.map(VendorReliabilityDto::getReliabilityStatus)
                    .orElse(ReliabilityStatus.RELIABLE);

            rawRows.add(new VendorSpendDto(
                    vendor.getVendorId(),
                    vendor.getLegalName(),
                    vendor.isActive(),
                    poCount,
                    spend,
                    MoneyUtils.ZERO,
                    deliveredOrders,
                    onTimePct,
                    defectPct,
                    damageLoss,
                    reliabilityStatus
            ));
        }

        rawRows.sort(Comparator.comparing(VendorSpendDto::getCommittedSpend, Comparator.reverseOrder())
                .thenComparing(VendorSpendDto::getLegalName));

        if (MoneyUtils.isZero(totalSpend)) {
            return rawRows;
        }
        BigDecimal finalTotalSpend = totalSpend;
        List<VendorSpendDto> withShares = new ArrayList<>(rawRows.size());
        for (VendorSpendDto row : rawRows) {
            BigDecimal sharePct = MoneyUtils.divide(
                    row.getCommittedSpend().multiply(MoneyUtils.ONE_HUNDRED), finalTotalSpend);
            withShares.add(new VendorSpendDto(
                    row.getVendorId(),
                    row.getLegalName(),
                    row.isActive(),
                    row.getPoCount(),
                    row.getCommittedSpend(),
                    sharePct,
                    row.getDeliveredOrders(),
                    row.getOnTimeRatePct(),
                    row.getDefectRatePct(),
                    row.getTotalDamageLossInr(),
                    row.getReliabilityStatus()
            ));
        }
        return withShares;
    }

    @Override
    public List<CustomerCreditAuditDto> findCustomerCreditAudits() {
        List<Customer> b2bCustomers = customerDao.findAll(false, CustomerType.B2B);
        List<SalesOrder> allOrders = salesOrderDao.findAll(null);

        List<CustomerCreditAuditDto> rows = new ArrayList<>();
        for (Customer customer : b2bCustomers) {
            BigDecimal creditLimit = MoneyUtils.orZero(customer.getCreditLimit());
            BigDecimal openExposure = BigDecimal.ZERO;
            BigDecimal cumulativeDiscount = BigDecimal.ZERO;
            long openOrderCount = 0L;

            for (SalesOrder order : allOrders) {
                if (!order.getCustomerId().equals(customer.getCustomerId())) {
                    continue;
                }
                if (order.getStatus() != SalesOrderStatus.CANCELLED
                        && order.getStatus() != SalesOrderStatus.REJECTED) {
                    cumulativeDiscount = cumulativeDiscount.add(MoneyUtils.orZero(order.getDiscountAmount()));
                }
                if (order.getStatus() != SalesOrderStatus.COMPLETED
                        && order.getStatus() != SalesOrderStatus.CANCELLED
                        && order.getStatus() != SalesOrderStatus.REJECTED) {
                    openOrderCount++;
                    openExposure = openExposure.add(MoneyUtils.orZero(order.getNetPayable()));
                }
            }
            openExposure = MoneyUtils.scale(openExposure);
            BigDecimal remainingHeadroom = MoneyUtils.scale(creditLimit.subtract(openExposure));
            BigDecimal utilizationPct = MoneyUtils.isPositive(creditLimit)
                    ? MoneyUtils.divide(openExposure.multiply(MoneyUtils.ONE_HUNDRED), creditLimit)
                    : MoneyUtils.ZERO;

            rows.add(new CustomerCreditAuditDto(
                    customer.getCustomerId(),
                    customer.getCompanyName(),
                    customer.getCustomerType(),
                    customer.getStatus(),
                    creditLimit,
                    openExposure,
                    remainingHeadroom,
                    utilizationPct,
                    MoneyUtils.scale(cumulativeDiscount),
                    openOrderCount
            ));
        }

        rows.sort(Comparator.comparing(CustomerCreditAuditDto::getOpenExposure, Comparator.reverseOrder())
                .thenComparing(CustomerCreditAuditDto::getCompanyName));
        return rows;
    }

    @Override
    public long countActiveProducts() {
        return productDao.findAll(true, null).size();
    }

    @Override
    public long countLowStockProducts() {
        return productDao.findShortfalls().size();
    }

    @Override
    public long countOpenAlerts() {
        return financialAlertDao.findByStatus(AlertStatus.OPEN).size();
    }

    @Override
    public long countPendingApprovals() {
        return approvalRequestDao.findByStatus(ApprovalStatus.PENDING).size();
    }

    @Override
    public Optional<SkuTraceabilityDto> findSkuTraceability(UUID productId) {
        Optional<Product> productOpt = productDao.findById(productId);
        if (productOpt.isEmpty()) {
            return Optional.empty();
        }
        Product product = productOpt.get();

        Map<UUID, Vendor> vendorsById = new LinkedHashMap<>();
        for (Vendor v : vendorDao.findAll(false)) {
            vendorsById.put(v.getVendorId(), v);
        }
        Map<UUID, Customer> customersById = new LinkedHashMap<>();
        for (Customer c : customerDao.findAll(false, null)) {
            customersById.put(c.getCustomerId(), c);
        }

        List<PurchaseTraceEntry> poHistory = new ArrayList<>();
        Map<UUID, PurchaseOrder> poById = new LinkedHashMap<>();
        Map<UUID, PurchaseOrderItem> poItemById = new LinkedHashMap<>();
        for (PurchaseOrder po : purchaseOrderDao.findAll(null)) {
            poById.put(po.getPoId(), po);
            for (PurchaseOrderItem item : po.getItems()) {
                poItemById.put(item.getPoItemId(), item);
                if (item.getProductId().equals(productId)) {
                    Vendor vendor = vendorsById.get(po.getVendorId());
                    poHistory.add(new PurchaseTraceEntry(
                            po.getPoId(),
                            po.getPoNumber(),
                            po.getStatus(),
                            po.getVendorId(),
                            vendor != null ? vendor.getLegalName() : "Unknown Vendor",
                            item.getOrderedQty(),
                            MoneyUtils.orZero(item.getUnitPrice()),
                            item.getBaselinePrice(),
                            MoneyUtils.orZero(item.getLineTotal()),
                            po.getCreatedAt()
                    ));
                }
            }
        }
        poHistory.sort(Comparator.comparing(PurchaseTraceEntry::getCreatedAt, Comparator.reverseOrder())
                .thenComparing(PurchaseTraceEntry::getPoNumber, Comparator.reverseOrder()));

        List<GoodsReceiptTraceEntry> grnHistory = new ArrayList<>();
        for (GoodsReceipt grn : goodsReceiptDao.findAll()) {
            PurchaseOrder po = poById.get(grn.getPoId());
            if (po == null) {
                continue;
            }
            Vendor vendor = vendorsById.get(po.getVendorId());
            for (GoodsReceiptItem item : grn.getItems()) {
                PurchaseOrderItem poItem = poItemById.get(item.getPoItemId());
                if (poItem != null && poItem.getProductId().equals(productId)) {
                    grnHistory.add(new GoodsReceiptTraceEntry(
                            grn.getReceiptId(),
                            grn.getReceiptRefNumber(),
                            po.getPoId(),
                            po.getPoNumber(),
                            vendor != null ? vendor.getLegalName() : "Unknown Vendor",
                            grn.getActualReceivedDate(),
                            grn.getDelayDays(),
                            item.getReceivedQty(),
                            item.getDamagedQty(),
                            item.getUsableQty(),
                            item.getIssueTag(),
                            grn.getCreatedAt()
                    ));
                }
            }
        }
        grnHistory.sort(Comparator.comparing(GoodsReceiptTraceEntry::getCreatedAt, Comparator.reverseOrder())
                .thenComparing(GoodsReceiptTraceEntry::getReceiptRefNumber, Comparator.reverseOrder()));

        List<SalesTraceEntry> salesHistory = new ArrayList<>();
        for (SalesOrder order : salesOrderDao.findAll(null)) {
            Customer customer = customersById.get(order.getCustomerId());
            for (SalesOrderItem item : order.getItems()) {
                if (item.getProductId().equals(productId)) {
                    salesHistory.add(new SalesTraceEntry(
                            order.getOrderId(),
                            order.getOrderNumber(),
                            order.getStatus(),
                            order.getCustomerId(),
                            customer != null ? customer.getCompanyName() : "Unknown Customer",
                            item.getQuantity(),
                            MoneyUtils.orZero(item.getUnitSellingPrice()),
                            MoneyUtils.orZero(item.getUnitCostSnapshot()),
                            MoneyUtils.orZero(item.getLineTotal()),
                            order.getCreatedAt()
                    ));
                }
            }
        }
        salesHistory.sort(Comparator.comparing(SalesTraceEntry::getCreatedAt, Comparator.reverseOrder())
                .thenComparing(SalesTraceEntry::getOrderNumber, Comparator.reverseOrder()));

        BigDecimal landedCost = MoneyUtils.orZero(product.getLandedCost());
        BigDecimal sellingPrice = MoneyUtils.orZero(product.getSellingPrice());
        BigDecimal lockedCapital = MoneyUtils.multiply(BigDecimal.valueOf(product.getAvailableQty()), landedCost);

        return Optional.of(new SkuTraceabilityDto(
                product.getProductId(),
                product.getSkuCode(),
                product.getProductName(),
                product.getBrand(),
                product.getSportCategory(),
                product.getSizeSpec(),
                product.getUnitOfMeasure(),
                product.getAvailableQty(),
                product.getSafetyBuffer(),
                product.getReorderPoint(),
                landedCost,
                sellingPrice,
                computeMarginPct(sellingPrice, landedCost),
                lockedCapital,
                product.isActive() && product.getAvailableQty() < product.getReorderPoint(),
                product.isActive(),
                poHistory,
                grnHistory,
                salesHistory
        ));
    }

    private static BigDecimal computeMarginPct(BigDecimal topValue, BigDecimal costValue) {
        if (!MoneyUtils.isPositive(topValue)) {
            return MoneyUtils.ZERO;
        }
        return MoneyUtils.divide(topValue.subtract(costValue).multiply(MoneyUtils.ONE_HUNDRED), topValue);
    }
}
