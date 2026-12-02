package com.finlogix.stub;

import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.Vendor;
import com.finlogix.beans.VendorProductQuote;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.ShopPolicyDao;
import com.finlogix.dao.VendorDao;
import com.finlogix.dao.VendorProductQuoteDao;
import com.finlogix.dao.VendorReliabilityDao;
import com.finlogix.dto.VendorComparisonOptionDto;
import com.finlogix.dto.VendorReliabilityDto;
import com.finlogix.enums.ReliabilityStatus;
import com.finlogix.util.MoneyUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory implementation mirroring the {@code v_vendor_reliability} PostgreSQL view
 * and the shortfall vendor comparison query.
 */
public class InMemoryVendorReliabilityDao implements VendorReliabilityDao {

    private final VendorDao vendorDao;
    private final ShopPolicyDao shopPolicyDao;
    private final InMemoryPurchaseOrderDao purchaseOrderDao;
    private final InMemoryGoodsReceiptDao goodsReceiptDao;
    private final VendorProductQuoteDao quoteDao;
    private final ProductDao productDao;

    public InMemoryVendorReliabilityDao(VendorDao vendorDao,
                                        ShopPolicyDao shopPolicyDao,
                                        InMemoryPurchaseOrderDao purchaseOrderDao,
                                        InMemoryGoodsReceiptDao goodsReceiptDao,
                                        VendorProductQuoteDao quoteDao,
                                        ProductDao productDao) {
        this.vendorDao = vendorDao;
        this.shopPolicyDao = shopPolicyDao;
        this.purchaseOrderDao = purchaseOrderDao;
        this.goodsReceiptDao = goodsReceiptDao;
        this.quoteDao = quoteDao;
        this.productDao = productDao;
    }

    @Override
    public Optional<VendorReliabilityDto> findByVendorId(UUID vendorId) {
        return vendorDao.findById(vendorId).map(this::computeScorecard);
    }

    @Override
    public List<VendorReliabilityDto> findAll() {
        return vendorDao.findAll(false).stream()
                .map(this::computeScorecard)
                .sorted(Comparator.comparing((VendorReliabilityDto v) -> v.getReliabilityStatus().name())
                        .thenComparing(VendorReliabilityDto::getOnTimeRatePct, Comparator.reverseOrder())
                        .thenComparing(VendorReliabilityDto::getLegalName))
                .toList();
    }

    @Override
    public List<VendorComparisonOptionDto> findComparisonOptionsForProduct(UUID productId) {
        Optional<Product> productOpt = productDao.findById(productId);
        if (productOpt.isEmpty()) {
            return List.of();
        }
        Product product = productOpt.get();
        List<VendorProductQuote> quotes = quoteDao.findByProductId(productId);
        List<VendorComparisonOptionDto> options = new ArrayList<>();

        for (VendorProductQuote quote : quotes) {
            Optional<Vendor> vendorOpt = vendorDao.findById(quote.getVendorId());
            if (vendorOpt.isEmpty() || !vendorOpt.get().isActive()) {
                continue;
            }
            VendorReliabilityDto scorecard = computeScorecard(vendorOpt.get());
            BigDecimal defectFraction = MoneyUtils.divideIntermediate(scorecard.getDefectRatePct(), MoneyUtils.ONE_HUNDRED);
            BigDecimal divisor = BigDecimal.ONE.subtract(defectFraction);

            BigDecimal effectiveCost = divisor.compareTo(BigDecimal.ZERO) <= 0
                    ? null
                    : MoneyUtils.divide(quote.getQuotedUnitPrice(), divisor);
            boolean requiresOwnerApproval = scorecard.getReliabilityStatus() == ReliabilityStatus.HIGH_RISK
                    || effectiveCost == null;

            options.add(new VendorComparisonOptionDto(
                    product.getProductId(),
                    product.getSkuCode(),
                    product.getProductName(),
                    vendorOpt.get().getVendorId(),
                    vendorOpt.get().getLegalName(),
                    quote.getQuotedUnitPrice(),
                    quote.getLeadTimeDays(),
                    scorecard.getOnTimeRatePct(),
                    scorecard.getDefectRatePct(),
                    scorecard.getAvgLateDays(),
                    scorecard.getReliabilityStatus(),
                    effectiveCost,
                    false,
                    requiresOwnerApproval
            ));
        }

        options.sort(Comparator.comparing(
                        VendorComparisonOptionDto::getEffectiveUnitCost,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(VendorComparisonOptionDto::getOnTimeRatePct, Comparator.reverseOrder()));

        for (VendorComparisonOptionDto option : options) {
            if (option.getEffectiveUnitCost() != null) {
                option.setRecommended(true);
                break;
            }
        }
        return options;
    }

    private VendorReliabilityDto computeScorecard(Vendor vendor) {
        ShopPolicy policy = shopPolicyDao.findSingleton().orElseThrow();
        Map<UUID, PurchaseOrder> poById = new HashMap<>();
        for (PurchaseOrder po : purchaseOrderDao.findAll(null)) {
            if (po.getVendorId().equals(vendor.getVendorId())) {
                poById.put(po.getPoId(), po);
            }
        }

        long deliveredOrders = 0;
        long onTimeOrders = 0;
        long lateDaysSum = 0;
        long totalReceivedUnits = 0;
        long totalDamagedUnits = 0;
        BigDecimal totalDamageLoss = MoneyUtils.ZERO;

        for (GoodsReceipt gr : goodsReceiptDao.findAll()) {
            PurchaseOrder po = poById.get(gr.getPoId());
            if (po == null) {
                continue;
            }
            deliveredOrders++;
            if (gr.getDelayDays() <= 0) {
                onTimeOrders++;
            }
            lateDaysSum += Math.max(gr.getDelayDays(), 0);

            Map<UUID, PurchaseOrderItem> poItemsById = new HashMap<>();
            for (PurchaseOrderItem poItem : po.getItems()) {
                poItemsById.put(poItem.getPoItemId(), poItem);
            }
            for (GoodsReceiptItem grItem : gr.getItems()) {
                totalReceivedUnits += grItem.getReceivedQty();
                totalDamagedUnits += grItem.getDamagedQty();
                PurchaseOrderItem poItem = poItemsById.get(grItem.getPoItemId());
                if (poItem != null && grItem.getDamagedQty() > 0) {
                    BigDecimal loss = poItem.getUnitPrice().multiply(BigDecimal.valueOf(grItem.getDamagedQty()));
                    totalDamageLoss = MoneyUtils.scale(totalDamageLoss.add(loss));
                }
            }
        }

        BigDecimal avgLateDays = deliveredOrders == 0
                ? new BigDecimal("0.0")
                : BigDecimal.valueOf(lateDaysSum).divide(BigDecimal.valueOf(deliveredOrders), 1, RoundingMode.HALF_UP);

        BigDecimal onTimeRatePct = deliveredOrders == 0
                ? new BigDecimal("100.00")
                : MoneyUtils.divide(BigDecimal.valueOf(onTimeOrders).multiply(MoneyUtils.ONE_HUNDRED),
                        BigDecimal.valueOf(deliveredOrders));

        BigDecimal defectRatePct = totalReceivedUnits == 0
                ? MoneyUtils.ZERO
                : MoneyUtils.divide(BigDecimal.valueOf(totalDamagedUnits).multiply(MoneyUtils.ONE_HUNDRED),
                        BigDecimal.valueOf(totalReceivedUnits));

        ReliabilityStatus status;
        if (deliveredOrders == 0) {
            status = ReliabilityStatus.NEW_VENDOR;
        } else if (defectRatePct.compareTo(policy.getMaxVendorDefectPct()) > 0
                || onTimeRatePct.compareTo(policy.getMinVendorOntimePct()) < 0) {
            status = ReliabilityStatus.HIGH_RISK;
        } else {
            status = ReliabilityStatus.RELIABLE;
        }

        return new VendorReliabilityDto(
                vendor.getVendorId(),
                vendor.getLegalName(),
                deliveredOrders,
                avgLateDays,
                onTimeRatePct,
                defectRatePct,
                totalDamageLoss,
                status
        );
    }
}
