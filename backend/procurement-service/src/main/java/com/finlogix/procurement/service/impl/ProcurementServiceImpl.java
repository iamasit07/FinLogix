package com.finlogix.procurement.service.impl;

import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationItemDto;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.common.enums.GoodsReceiptIssueTag;
import com.finlogix.common.enums.PurchaseOrderStatus;
import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.CodeGenerator;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
import com.finlogix.procurement.client.AuthPolicyClient;
import com.finlogix.procurement.client.GovernanceClient;
import com.finlogix.procurement.client.InventoryClient;
import com.finlogix.procurement.dto.CancelPurchaseOrderRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderItemRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderRequest;
import com.finlogix.procurement.dto.GoodsReceiptResponse;
import com.finlogix.procurement.dto.PurchaseOrderResponse;
import com.finlogix.procurement.dto.ReceivePurchaseOrderItemRequest;
import com.finlogix.procurement.dto.ReceivePurchaseOrderRequest;
import com.finlogix.procurement.dto.VendorReliabilityDto;
import com.finlogix.procurement.entity.GoodsReceiptEntity;
import com.finlogix.procurement.entity.GoodsReceiptItemEntity;
import com.finlogix.procurement.entity.PurchaseOrderEntity;
import com.finlogix.procurement.entity.PurchaseOrderItemEntity;
import com.finlogix.procurement.entity.VendorEntity;
import com.finlogix.procurement.repository.GoodsReceiptRepository;
import com.finlogix.procurement.repository.PurchaseOrderRepository;
import com.finlogix.procurement.repository.VendorReliabilityRepository;
import com.finlogix.procurement.repository.VendorRepository;
import com.finlogix.procurement.service.ProcurementService;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Purchase Order and Goods Receipt (GRN) orchestration service enforcing
 * policy guardrails, precedence-ranked approval creation, Maker != Checker on
 * approval callbacks, usable-stock GRN math, and conditional vendor quality
 * alerts.
 */
@Service
public class ProcurementServiceImpl implements ProcurementService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final GoodsReceiptRepository goodsReceiptRepository;
    private final VendorRepository vendorRepository;
    private final VendorReliabilityRepository vendorReliabilityRepository;
    private final AuthPolicyClient authPolicyClient;
    private final InventoryClient inventoryClient;
    private final GovernanceClient governanceClient;

    public ProcurementServiceImpl(PurchaseOrderRepository purchaseOrderRepository,
            GoodsReceiptRepository goodsReceiptRepository, VendorRepository vendorRepository,
            VendorReliabilityRepository vendorReliabilityRepository, AuthPolicyClient authPolicyClient,
            InventoryClient inventoryClient, GovernanceClient governanceClient) {
        this.purchaseOrderRepository = Objects.requireNonNull(purchaseOrderRepository,
                "purchaseOrderRepository must not be null");
        this.goodsReceiptRepository = Objects.requireNonNull(goodsReceiptRepository,
                "goodsReceiptRepository must not be null");
        this.vendorRepository = Objects.requireNonNull(vendorRepository, "vendorRepository must not be null");
        this.vendorReliabilityRepository = Objects.requireNonNull(vendorReliabilityRepository,
                "vendorReliabilityRepository must not be null");
        this.authPolicyClient = Objects.requireNonNull(authPolicyClient, "authPolicyClient must not be null");
        this.inventoryClient = Objects.requireNonNull(inventoryClient, "inventoryClient must not be null");
        this.governanceClient = Objects.requireNonNull(governanceClient, "governanceClient must not be null");
    }

    @Override
    @Transactional
    public PurchaseOrderResponse createPurchaseOrder(CreatePurchaseOrderRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(request, "createPurchaseOrderRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK);

        UUID vendorId = ValidationUtils.requireNonNull(request.vendorId(), "vendorId");
        ValidationUtils.requireNonNull(request.expectedDeliveryDate(), "expectedDeliveryDate");
        if (request.items() == null || request.items().isEmpty()) {
            throw new ValidationException("Purchase order must contain at least one item.");
        }
        String poNumber = CodeGenerator.resolveOrGeneratePurchaseOrderNumber(request.poNumber());

        VendorEntity vendor = vendorRepository.findById(vendorId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));
        if (!vendor.isActive()) {
            throw new BusinessRuleException("Cannot raise purchase order for inactive vendor: " + vendorId);
        }
        if (purchaseOrderRepository.findByPoNumber(poNumber).isPresent()) {
            throw new DuplicateResourceException("A purchase order already exists with poNumber: " + poNumber);
        }

        Set<UUID> requestedProductIds = new LinkedHashSet<>();
        for (CreatePurchaseOrderItemRequest line : request.items()) {
            ValidationUtils.requireNonNull(line, "purchaseOrderItem");
            requestedProductIds.add(ValidationUtils.requireNonNull(line.productId(), "productId"));
            ValidationUtils.requirePositive(line.orderedQty(), "orderedQty");
            ValidationUtils.requirePositive(line.unitPrice(), "unitPrice");
        }

        Map<UUID, InternalProductSummaryDto> productsById = inventoryClient
                .getProductsBatch(new ArrayList<>(requestedProductIds)).stream()
                .collect(Collectors.toMap(InternalProductSummaryDto::productId, Function.identity(), (a, b) -> a));

        for (UUID productId : requestedProductIds) {
            InternalProductSummaryDto product = productsById.get(productId);
            if (product == null) {
                throw new ResourceNotFoundException("Product not found: " + productId);
            }
            if (!product.active()) {
                throw new BusinessRuleException("Cannot order inactive product: " + product.skuCode());
            }
        }

        InternalPolicySnapshotDto policy = authPolicyClient.getPolicy();
        VendorReliabilityDto scorecard = vendorReliabilityRepository.findByVendorId(vendorId).orElse(null);

        PurchaseOrderEntity po = new PurchaseOrderEntity();
        po.setPoNumber(poNumber);
        po.setVendorId(vendorId);
        po.setCreatedBy(actor.getActorId());
        po.setApprovedBy(null);
        po.setExpectedDeliveryDate(request.expectedDeliveryDate());

        List<SpikedLine> spikedLines = new ArrayList<>();
        BigDecimal totalAmount = MoneyUtils.ZERO;

        for (CreatePurchaseOrderItemRequest lineReq : request.items()) {
            InternalProductSummaryDto product = productsById.get(lineReq.productId());
            int orderedQty = lineReq.orderedQty();
            BigDecimal unitPrice = MoneyUtils.scale(lineReq.unitPrice());
            BigDecimal baselinePrice = lineReq.baselinePrice() == null
                    ? MoneyUtils.scale(product.landedCost())
                    : MoneyUtils.scale(ValidationUtils.requireNonNegative(lineReq.baselinePrice(), "baselinePrice"));

            BigDecimal lineTotal = MoneyUtils.multiply(unitPrice, BigDecimal.valueOf(orderedQty));
            totalAmount = totalAmount.add(lineTotal);

            if (baselinePrice.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal spikePct = MoneyUtils.divideIntermediate(
                        unitPrice.subtract(baselinePrice).multiply(MoneyUtils.ONE_HUNDRED), baselinePrice);
                if (spikePct.compareTo(policy.priceSpikeAlertPct()) > 0) {
                    spikedLines.add(new SpikedLine(product, baselinePrice, unitPrice, spikePct));
                }
            }

            PurchaseOrderItemEntity item = new PurchaseOrderItemEntity();
            item.setProductId(product.productId());
            item.setOrderedQty(orderedQty);
            item.setUnitPrice(unitPrice);
            item.setBaselinePrice(baselinePrice);
            po.addItem(item);
        }
        totalAmount = MoneyUtils.scale(totalAmount);

        boolean riskyVendor = isVendorHighRisk(scorecard, policy);
        boolean priceSpike = !spikedLines.isEmpty();
        boolean limitExceeded = totalAmount.compareTo(policy.poApprovalLimit()) > 0;
        boolean requiresApproval = riskyVendor || priceSpike || limitExceeded;

        po.setTotalAmount(totalAmount);
        po.setStatus(requiresApproval ? PurchaseOrderStatus.PENDING_APPROVAL : PurchaseOrderStatus.APPROVED);
        po.setRiskyVendorOrder(riskyVendor);

        PurchaseOrderEntity savedPo = purchaseOrderRepository.saveAndFlush(po);

        if (requiresApproval) {
            ApprovalTriggerReason primaryReason = resolvePrimaryReason(riskyVendor, priceSpike);
            String thresholdText = buildCombinedThresholdText(riskyVendor, scorecard, priceSpike, policy,
                    limitExceeded);

            governanceClient.createApproval(new InternalCreateApprovalRequest(
                    ApprovalEntityType.PURCHASE_ORDER,
                    savedPo.getPoId(),
                    savedPo.getPoNumber(),
                    primaryReason,
                    thresholdText,
                    totalAmount,
                    actor.getActorId()));
        }

        for (SpikedLine spike : spikedLines) {
            governanceClient.createAlert(new InternalCreateAlertRequest(
                    AlertType.PRICE_SPIKE_ALERT,
                    spike.product().productId(),
                    vendorId,
                    savedPo.getPoId(),
                    "Price Spike on " + spike.product().skuCode() + " (" + savedPo.getPoNumber() + ")",
                    String.format("Quoted price %s exceeds baseline %s by %s%% (limit %s%%).",
                            spike.unitPrice(), spike.baselinePrice(), MoneyUtils.scale(spike.spikePct()),
                            policy.priceSpikeAlertPct()),
                    spike.baselinePrice(),
                    spike.unitPrice(),
                    false));
        }

        return PurchaseOrderResponse.from(savedPo);
    }

    @Override
    @Transactional
    public PurchaseOrderResponse cancelPurchaseOrder(UUID poId, CancelPurchaseOrderRequest request,
            ActorContext actor) {
        ValidationUtils.requireNonNull(poId, "poId");
        ValidationUtils.requireNonNull(request, "cancelPurchaseOrderRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_PROCUREMENT_CLERK);

        String cancelReason = ValidationUtils.requireNonBlank(request.cancelReason(), "cancelReason");

        PurchaseOrderEntity po = purchaseOrderRepository.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder not found: " + poId));

        if (po.getStatus() != PurchaseOrderStatus.PENDING_APPROVAL
                && po.getStatus() != PurchaseOrderStatus.APPROVED) {
            throw new InvalidStateTransitionException(
                    "PurchaseOrder " + po.getPoNumber() + " cannot be cancelled from status " + po.getStatus());
        }

        boolean wasPendingApproval = po.getStatus() == PurchaseOrderStatus.PENDING_APPROVAL;
        po.setStatus(PurchaseOrderStatus.CANCELLED);
        po.setCancelReason(cancelReason);
        PurchaseOrderEntity cancelled = purchaseOrderRepository.saveAndFlush(po);

        if (wasPendingApproval) {
            governanceClient.cancelApprovalsByEntity(new InternalCancelApprovalsRequest(
                    ApprovalEntityType.PURCHASE_ORDER,
                    poId,
                    "PO Cancelled: " + cancelReason));
        }

        return PurchaseOrderResponse.from(cancelled);
    }

    @Override
    @Transactional
    public GoodsReceiptResponse receivePurchaseOrder(UUID poId, ReceivePurchaseOrderRequest request,
            ActorContext actor) {
        ValidationUtils.requireNonNull(poId, "poId");
        ValidationUtils.requireNonNull(request, "receivePurchaseOrderRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER);

        String receiptRef = ValidationUtils.requireNonBlank(request.receiptRefNumber(), "receiptRefNumber");
        String documentUrl = ValidationUtils.requireNonBlank(request.documentUrl(), "documentUrl");
        ValidationUtils.requireNonNull(request.actualReceivedDate(), "actualReceivedDate");
        if (request.items() == null || request.items().isEmpty()) {
            throw new ValidationException("Goods receipt must contain at least one item.");
        }

        PurchaseOrderEntity po = purchaseOrderRepository.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder not found: " + poId));

        if (po.getStatus() != PurchaseOrderStatus.APPROVED) {
            throw new InvalidStateTransitionException(
                    "Goods receipt allowed only for APPROVED POs; current status: " + po.getStatus());
        }
        if (goodsReceiptRepository.existsByPoId(poId)) {
            throw new InvalidStateTransitionException("Goods receipt already exists for PO: " + po.getPoNumber());
        }

        Map<UUID, PurchaseOrderItemEntity> poItemsById = po.getItems().stream()
                .collect(Collectors.toMap(PurchaseOrderItemEntity::getPoItemId, Function.identity()));

        Set<UUID> seenPoItems = new HashSet<>();
        Map<UUID, Integer> usableQtyByProduct = new TreeMap<>();
        int totalDamaged = 0;

        int delayDays = Math.max(0,
                (int) ChronoUnit.DAYS.between(po.getExpectedDeliveryDate(), request.actualReceivedDate()));

        GoodsReceiptEntity receipt = new GoodsReceiptEntity();
        receipt.setPoId(poId);
        receipt.setReceivedBy(actor.getActorId());
        receipt.setReceiptRefNumber(receiptRef);
        receipt.setDocumentUrl(documentUrl);
        receipt.setActualReceivedDate(request.actualReceivedDate());
        receipt.setDelayDays(delayDays);
        receipt.setRemarks(normalizeOptionalText(request.remarks()));

        for (ReceivePurchaseOrderItemRequest lineReq : request.items()) {
            ValidationUtils.requireNonNull(lineReq, "goodsReceiptItem");
            UUID poItemId = ValidationUtils.requireNonNull(lineReq.poItemId(), "poItemId");
            if (!seenPoItems.add(poItemId)) {
                throw new ValidationException("Duplicate poItemId in goods receipt: " + poItemId);
            }
            PurchaseOrderItemEntity poItem = poItemsById.get(poItemId);
            if (poItem == null) {
                throw new ValidationException(
                        "poItemId " + poItemId + " does not belong to PO " + po.getPoNumber());
            }

            int receivedQty = ValidationUtils.requireNonNegative(lineReq.receivedQty(), "receivedQty");
            int damagedQty = ValidationUtils.requireNonNegative(lineReq.damagedQty(), "damagedQty");
            if (damagedQty > receivedQty) {
                throw new ValidationException(
                        "damagedQty (" + damagedQty + ") cannot exceed receivedQty (" + receivedQty + ").");
            }

            int usableQty = receivedQty - damagedQty;
            totalDamaged += damagedQty;
            if (usableQty > 0) {
                usableQtyByProduct.merge(poItem.getProductId(), usableQty, Integer::sum);
            }

            GoodsReceiptItemEntity grItem = new GoodsReceiptItemEntity();
            grItem.setPoItemId(poItemId);
            grItem.setReceivedQty(receivedQty);
            grItem.setDamagedQty(damagedQty);
            grItem.setIssueTag(lineReq.issueTag() != null ? lineReq.issueTag() : GoodsReceiptIssueTag.NONE);
            receipt.addItem(grItem);
        }

        GoodsReceiptEntity savedReceipt = goodsReceiptRepository.saveAndFlush(receipt);
        po.setStatus(PurchaseOrderStatus.RECEIVED);
        purchaseOrderRepository.saveAndFlush(po);

        if (!usableQtyByProduct.isEmpty()) {
            List<InternalStockMutationItemDto> stockMutations = usableQtyByProduct.entrySet().stream()
                    .map(entry -> new InternalStockMutationItemDto(entry.getKey(), entry.getValue()))
                    .toList();
            inventoryClient.receiveStock(new InternalReceiveStockRequest(poId, actor.getActorId(), stockMutations));
        }

        VendorReliabilityDto updatedScorecard = vendorReliabilityRepository.findByVendorId(po.getVendorId())
                .orElse(null);
        boolean highRiskDelay = delayDays > 0 && updatedScorecard != null
                && updatedScorecard.reliabilityStatus() == ReliabilityStatus.HIGH_RISK;

        if (totalDamaged > 0 || highRiskDelay) {
            governanceClient.createAlert(new InternalCreateAlertRequest(
                    AlertType.VENDOR_QUALITY_ALERT,
                    null,
                    po.getVendorId(),
                    savedReceipt.getReceiptId(),
                    "Vendor Quality/Delivery Issue on " + po.getPoNumber(),
                    String.format("GRN %s recorded %d damaged unit(s) and %d delay day(s).",
                            savedReceipt.getReceiptRefNumber(), totalDamaged, delayDays),
                    null,
                    null,
                    false));
        }

        return GoodsReceiptResponse.from(savedReceipt);
    }

    @Override
    @Transactional
    public InternalOrderDecisionResponse applyApprovalDecision(UUID poId, InternalOrderDecisionRequest request) {
        ValidationUtils.requireNonNull(poId, "poId");
        ValidationUtils.requireNonNull(request, "orderDecisionRequest");
        ApprovalStatus decision = ValidationUtils.requireNonNull(request.decision(), "decision");
        UUID reviewerUserId = ValidationUtils.requireNonNull(request.reviewerUserId(), "reviewerUserId");

        if (decision != ApprovalStatus.APPROVED && decision != ApprovalStatus.REJECTED) {
            throw new ValidationException("Purchase Order decision must be APPROVED or REJECTED.");
        }

        PurchaseOrderEntity po = purchaseOrderRepository.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder not found: " + poId));
        if (po.getStatus() != PurchaseOrderStatus.PENDING_APPROVAL) {
            throw new InvalidStateTransitionException(
                    "PurchaseOrder " + po.getPoNumber() + " cannot be decided from status " + po.getStatus());
        }
        if (po.getCreatedBy().equals(reviewerUserId)) {
            throw new SelfApprovalForbiddenException(
                    "Maker != Checker violation: creator cannot approve or reject their own PurchaseOrder.");
        }

        if (decision == ApprovalStatus.APPROVED) {
            po.setStatus(PurchaseOrderStatus.APPROVED);
            po.setApprovedBy(reviewerUserId);
        } else {
            po.setStatus(PurchaseOrderStatus.REJECTED);
        }

        PurchaseOrderEntity saved = purchaseOrderRepository.saveAndFlush(po);
        return new InternalOrderDecisionResponse(
                ApprovalEntityType.PURCHASE_ORDER,
                saved.getPoId(),
                saved.getPoNumber(),
                saved.getStatus().name(),
                saved.getApprovedBy());
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseOrderResponse getPurchaseOrderById(UUID poId) {
        ValidationUtils.requireNonNull(poId, "poId");
        return purchaseOrderRepository.findWithItemsByPoId(poId)
                .map(PurchaseOrderResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder not found: " + poId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseOrderResponse> getPurchaseOrders(PurchaseOrderStatus statusFilter) {
        List<PurchaseOrderEntity> orders = statusFilter == null
                ? purchaseOrderRepository.findAllByOrderByCreatedAtDesc()
                : purchaseOrderRepository.findAllByStatusOrderByCreatedAtDesc(statusFilter);
        return orders.stream().map(PurchaseOrderResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public GoodsReceiptResponse getGoodsReceiptById(UUID receiptId) {
        ValidationUtils.requireNonNull(receiptId, "receiptId");
        return goodsReceiptRepository.findWithItemsByReceiptId(receiptId)
                .map(GoodsReceiptResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceipt not found: " + receiptId));
    }

    @Override
    @Transactional(readOnly = true)
    public GoodsReceiptResponse getGoodsReceiptByPoId(UUID poId) {
        ValidationUtils.requireNonNull(poId, "poId");
        return goodsReceiptRepository.findWithItemsByPoId(poId)
                .map(GoodsReceiptResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceipt not found for PO: " + poId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<GoodsReceiptResponse> getAllGoodsReceipts() {
        return goodsReceiptRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(GoodsReceiptResponse::from)
                .toList();
    }

    private static boolean isVendorHighRisk(VendorReliabilityDto scorecard, InternalPolicySnapshotDto policy) {
        if (scorecard == null || scorecard.deliveredOrders() <= 0) {
            return false;
        }
        if (scorecard.reliabilityStatus() == ReliabilityStatus.HIGH_RISK) {
            return true;
        }
        return scorecard.defectRatePct().compareTo(policy.maxVendorDefectPct()) > 0
                || scorecard.onTimeRatePct().compareTo(policy.minVendorOntimePct()) < 0;
    }

    private static ApprovalTriggerReason resolvePrimaryReason(boolean riskyVendor, boolean priceSpike) {
        if (riskyVendor) {
            return ApprovalTriggerReason.RISKY_VENDOR;
        }
        if (priceSpike) {
            return ApprovalTriggerReason.PRICE_SPIKE;
        }
        return ApprovalTriggerReason.PO_LIMIT_EXCEEDED;
    }

    private static String buildCombinedThresholdText(boolean riskyVendor, VendorReliabilityDto scorecard,
            boolean priceSpike, InternalPolicySnapshotDto policy, boolean limitExceeded) {
        List<String> parts = new ArrayList<>();
        if (riskyVendor && scorecard != null) {
            parts.add(String.format("HIGH_RISK Vendor (%s%% Defect, %s%% On-Time)", scorecard.defectRatePct(),
                    scorecard.onTimeRatePct()));
        }
        if (priceSpike) {
            parts.add(String.format("> %s%% Price Spike", policy.priceSpikeAlertPct()));
        }
        if (limitExceeded) {
            parts.add(String.format("> %s Limit", policy.poApprovalLimit()));
        }
        return String.join(" & ", parts);
    }

    private static String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record SpikedLine(InternalProductSummaryDto product, BigDecimal baselinePrice, BigDecimal unitPrice,
            BigDecimal spikePct) {
    }
}
