package com.finlogix.procurement.service.impl;

import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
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
import com.finlogix.procurement.service.InventoryShortfallService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Shortfall comparison and vendor reliability scorecard service combining
 * {@link InventoryClient}, {@link AuthPolicyClient},
 * {@code vendor_product_quotes}, and {@code v_vendor_reliability}.
 */
@Service
public class InventoryShortfallServiceImpl implements InventoryShortfallService {

    private static final BigDecimal DEFAULT_ONTIME_PCT = new BigDecimal("100.00");
    private static final BigDecimal DEFAULT_ZERO_ONE_SCALE = new BigDecimal("0.0");

    private final InventoryClient inventoryClient;
    private final AuthPolicyClient authPolicyClient;
    private final VendorRepository vendorRepository;
    private final VendorProductQuoteRepository quoteRepository;
    private final VendorReliabilityRepository vendorReliabilityRepository;

    public InventoryShortfallServiceImpl(InventoryClient inventoryClient, AuthPolicyClient authPolicyClient,
            VendorRepository vendorRepository, VendorProductQuoteRepository quoteRepository,
            VendorReliabilityRepository vendorReliabilityRepository) {
        this.inventoryClient = Objects.requireNonNull(inventoryClient, "inventoryClient must not be null");
        this.authPolicyClient = Objects.requireNonNull(authPolicyClient, "authPolicyClient must not be null");
        this.vendorRepository = Objects.requireNonNull(vendorRepository, "vendorRepository must not be null");
        this.quoteRepository = Objects.requireNonNull(quoteRepository, "quoteRepository must not be null");
        this.vendorReliabilityRepository = Objects.requireNonNull(vendorReliabilityRepository,
                "vendorReliabilityRepository must not be null");
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShortfallItemDto> getShortfallsWithVendorComparison() {
        List<InternalProductSummaryDto> shortfalls = inventoryClient.getShortfalls();
        if (shortfalls.isEmpty()) {
            return List.of();
        }
        InternalPolicySnapshotDto policy = authPolicyClient.getPolicy();
        Map<UUID, VendorReliabilityDto> scorecardsByVendor = loadScorecardsByVendor();

        return shortfalls.stream()
                .map(product -> new ShortfallItemDto(
                        product.productId(),
                        product.skuCode(),
                        product.productName(),
                        product.sportCategory(),
                        product.availableQty(),
                        product.safetyBuffer(),
                        product.reorderPoint(),
                        Math.max(0, product.reorderPoint() - product.availableQty()),
                        product.landedCost(),
                        buildRankedOptions(product, policy, scorecardsByVendor)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendorComparisonOptionDto> getVendorComparisonForProduct(UUID productId) {
        ValidationUtils.requireNonNull(productId, "productId");
        InternalProductSummaryDto product = inventoryClient.getProduct(productId);
        InternalPolicySnapshotDto policy = authPolicyClient.getPolicy();
        Map<UUID, VendorReliabilityDto> scorecardsByVendor = loadScorecardsByVendor();
        return buildRankedOptions(product, policy, scorecardsByVendor);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendorReliabilityDto> getAllVendorReliabilityScorecards() {
        return vendorReliabilityRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public VendorReliabilityDto getVendorReliabilityScorecard(UUID vendorId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        return vendorReliabilityRepository.findByVendorId(vendorId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor scorecard not found: " + vendorId));
    }

    /**
     * Computes quality-adjusted effective unit cost:
     * {@code quotedUnitPrice / (1 - defectRatePct / 100)} using scale 6
     * intermediate division rounded to scale 2 ({@code HALF_UP}). Returns
     * {@code null} when {@code defectRatePct >= 100%}.
     */
    public static BigDecimal calculateEffectiveUnitCost(BigDecimal quotedUnitPrice, BigDecimal defectRatePct) {
        ValidationUtils.requirePositive(quotedUnitPrice, "quotedUnitPrice");
        ValidationUtils.requireNonNegative(defectRatePct, "defectRatePct");
        BigDecimal defectFraction = MoneyUtils.divideIntermediate(defectRatePct, MoneyUtils.ONE_HUNDRED);
        BigDecimal divisor = BigDecimal.ONE.subtract(defectFraction);
        if (divisor.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return MoneyUtils.divide(quotedUnitPrice, divisor);
    }

    private Map<UUID, VendorReliabilityDto> loadScorecardsByVendor() {
        return vendorReliabilityRepository.findAll().stream()
                .collect(Collectors.toMap(VendorReliabilityDto::vendorId, Function.identity(), (a, b) -> a));
    }

    private List<VendorComparisonOptionDto> buildRankedOptions(InternalProductSummaryDto product,
            InternalPolicySnapshotDto policy, Map<UUID, VendorReliabilityDto> scorecardsByVendor) {
        List<VendorProductQuoteEntity> quotes = quoteRepository
                .findByProductIdOrderByQuotedUnitPriceAscLeadTimeDaysAsc(product.productId());
        if (quotes.isEmpty()) {
            return List.of();
        }

        Set<UUID> vendorIds = quotes.stream().map(VendorProductQuoteEntity::getVendorId).collect(Collectors.toSet());
        Map<UUID, VendorEntity> activeVendorsById = vendorRepository.findAllById(vendorIds).stream()
                .filter(VendorEntity::isActive)
                .collect(Collectors.toMap(VendorEntity::getVendorId, Function.identity()));

        List<VendorComparisonOptionDto> unsorted = new ArrayList<>();
        for (VendorProductQuoteEntity quote : quotes) {
            VendorEntity vendor = activeVendorsById.get(quote.getVendorId());
            if (vendor == null) {
                continue;
            }
            VendorReliabilityDto scorecard = scorecardsByVendor.get(vendor.getVendorId());
            BigDecimal onTimeRatePct = scorecard != null && scorecard.onTimeRatePct() != null
                    ? MoneyUtils.scale(scorecard.onTimeRatePct())
                    : DEFAULT_ONTIME_PCT;
            BigDecimal defectRatePct = scorecard != null && scorecard.defectRatePct() != null
                    ? MoneyUtils.scale(scorecard.defectRatePct())
                    : MoneyUtils.ZERO;
            BigDecimal avgLateDays = scorecard != null && scorecard.avgLateDays() != null
                    ? scorecard.avgLateDays()
                    : DEFAULT_ZERO_ONE_SCALE;
            ReliabilityStatus status = resolveReliabilityStatus(scorecard, policy, onTimeRatePct, defectRatePct);
            BigDecimal effectiveCost = calculateEffectiveUnitCost(quote.getQuotedUnitPrice(), defectRatePct);
            boolean requiresOwnerApproval = status == ReliabilityStatus.HIGH_RISK || effectiveCost == null;

            unsorted.add(new VendorComparisonOptionDto(
                    product.productId(),
                    product.skuCode(),
                    product.productName(),
                    vendor.getVendorId(),
                    vendor.getLegalName(),
                    MoneyUtils.scale(quote.getQuotedUnitPrice()),
                    quote.getLeadTimeDays(),
                    onTimeRatePct,
                    defectRatePct,
                    avgLateDays,
                    status,
                    effectiveCost,
                    false,
                    requiresOwnerApproval));
        }

        unsorted.sort(Comparator
                .comparing(VendorComparisonOptionDto::effectiveUnitCost,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(VendorComparisonOptionDto::onTimeRatePct,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(VendorComparisonOptionDto::leadTimeDays)
                .thenComparing(VendorComparisonOptionDto::legalName));

        List<VendorComparisonOptionDto> ranked = new ArrayList<>(unsorted.size());
        boolean markedRecommended = false;
        for (VendorComparisonOptionDto option : unsorted) {
            boolean recommended = false;
            if (!markedRecommended && option.effectiveUnitCost() != null) {
                recommended = true;
                markedRecommended = true;
            }
            ranked.add(new VendorComparisonOptionDto(
                    option.productId(),
                    option.skuCode(),
                    option.productName(),
                    option.vendorId(),
                    option.legalName(),
                    option.quotedUnitPrice(),
                    option.leadTimeDays(),
                    option.onTimeRatePct(),
                    option.defectRatePct(),
                    option.avgLateDays(),
                    option.reliabilityStatus(),
                    option.effectiveUnitCost(),
                    recommended,
                    option.requiresOwnerApproval()));
        }
        return ranked;
    }

    private static ReliabilityStatus resolveReliabilityStatus(VendorReliabilityDto scorecard,
            InternalPolicySnapshotDto policy, BigDecimal onTimeRatePct, BigDecimal defectRatePct) {
        if (scorecard == null || scorecard.deliveredOrders() <= 0) {
            return ReliabilityStatus.NEW_VENDOR;
        }
        if (scorecard.reliabilityStatus() == ReliabilityStatus.HIGH_RISK
                || defectRatePct.compareTo(policy.maxVendorDefectPct()) > 0
                || onTimeRatePct.compareTo(policy.minVendorOntimePct()) < 0) {
            return ReliabilityStatus.HIGH_RISK;
        }
        return ReliabilityStatus.RELIABLE;
    }
}
