package com.finlogix.service.impl;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.beans.FinancialAlert;
import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.Vendor;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.ApprovalRequestDao;
import com.finlogix.dao.FinancialAlertDao;
import com.finlogix.dao.GoodsReceiptDao;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.PurchaseOrderDao;
import com.finlogix.dao.ShopPolicyDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dao.VendorDao;
import com.finlogix.dao.VendorReliabilityDao;
import com.finlogix.dto.CancelPurchaseOrderRequest;
import com.finlogix.dto.CreatePurchaseOrderItemRequest;
import com.finlogix.dto.CreatePurchaseOrderRequest;
import com.finlogix.dto.GoodsReceiptResponse;
import com.finlogix.dto.PoDecisionRequest;
import com.finlogix.dto.PurchaseOrderResponse;
import com.finlogix.dto.ReceivePurchaseOrderItemRequest;
import com.finlogix.dto.ReceivePurchaseOrderRequest;
import com.finlogix.dto.VendorReliabilityDto;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;
import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.ReliabilityStatus;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.SelfApprovalForbiddenException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.ProcurementService;
import com.finlogix.util.CodeGenerator;
import com.finlogix.util.MoneyUtils;
import com.finlogix.util.ValidationUtils;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Constructor-injected procurement and Goods Receipt (GRN) service enforcing
 * policy guardrails, precedence-ranked approval generation, Maker != Checker,
 * deadlock-free product locking, and usable-stock GRN math.
 */
public class ProcurementServiceImpl implements ProcurementService {

    private final PurchaseOrderDao purchaseOrderDao;
    private final GoodsReceiptDao goodsReceiptDao;
    private final VendorDao vendorDao;
    private final ProductDao productDao;
    private final ShopPolicyDao shopPolicyDao;
    private final VendorReliabilityDao vendorReliabilityDao;
    private final ApprovalRequestDao approvalRequestDao;
    private final FinancialAlertDao financialAlertDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public ProcurementServiceImpl(PurchaseOrderDao purchaseOrderDao,
                                  GoodsReceiptDao goodsReceiptDao,
                                  VendorDao vendorDao,
                                  ProductDao productDao,
                                  ShopPolicyDao shopPolicyDao,
                                  VendorReliabilityDao vendorReliabilityDao,
                                  ApprovalRequestDao approvalRequestDao,
                                  FinancialAlertDao financialAlertDao,
                                  UserDao userDao,
                                  TransactionManager transactionManager) {
        this.purchaseOrderDao = Objects.requireNonNull(purchaseOrderDao, "purchaseOrderDao must not be null");
        this.goodsReceiptDao = Objects.requireNonNull(goodsReceiptDao, "goodsReceiptDao must not be null");
        this.vendorDao = Objects.requireNonNull(vendorDao, "vendorDao must not be null");
        this.productDao = Objects.requireNonNull(productDao, "productDao must not be null");
        this.shopPolicyDao = Objects.requireNonNull(shopPolicyDao, "shopPolicyDao must not be null");
        this.vendorReliabilityDao = Objects.requireNonNull(vendorReliabilityDao, "vendorReliabilityDao must not be null");
        this.approvalRequestDao = Objects.requireNonNull(approvalRequestDao, "approvalRequestDao must not be null");
        this.financialAlertDao = Objects.requireNonNull(financialAlertDao, "financialAlertDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public PurchaseOrderResponse createPurchaseOrder(CreatePurchaseOrderRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(request, "createPurchaseOrderRequest");
        UUID vendorId = ValidationUtils.requireNonNull(request.getVendorId(), "vendorId");
        ValidationUtils.requireNonNull(request.getExpectedDeliveryDate(), "expectedDeliveryDate");
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ValidationException("Purchase order must contain at least one item.");
        }
        String poNumber = CodeGenerator.resolveOrGeneratePurchaseOrderNumber(request.getPoNumber());

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK);

            Vendor vendor = vendorDao.findById(vendorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));
            if (!vendor.isActive()) {
                throw new BusinessRuleException("Cannot raise purchase order for inactive vendor: " + vendorId);
            }

            ShopPolicy policy = shopPolicyDao.findSingleton()
                    .orElseThrow(() -> new ResourceNotFoundException("Singleton shop policy is not initialized."));
            VendorReliabilityDto scorecard = vendorReliabilityDao.findByVendorId(vendorId).orElse(null);

            List<PurchaseOrderItem> poItems = new ArrayList<>();
            List<SpikedLine> spikedLines = new ArrayList<>();
            BigDecimal totalAmount = MoneyUtils.ZERO;

            for (CreatePurchaseOrderItemRequest lineReq : request.getItems()) {
                ValidationUtils.requireNonNull(lineReq, "purchaseOrderItem");
                UUID productId = ValidationUtils.requireNonNull(lineReq.getProductId(), "productId");
                int orderedQty = ValidationUtils.requirePositive(lineReq.getOrderedQty(), "orderedQty");
                BigDecimal unitPrice = MoneyUtils.scale(
                        ValidationUtils.requirePositive(lineReq.getUnitPrice(), "unitPrice"));

                Product product = productDao.findById(productId)
                        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
                if (!product.isActive()) {
                    throw new BusinessRuleException("Cannot order inactive product: " + product.getSkuCode());
                }

                BigDecimal baselinePrice = lineReq.getBaselinePrice() == null
                        ? MoneyUtils.scale(product.getLandedCost())
                        : MoneyUtils.scale(ValidationUtils.requireNonNegative(lineReq.getBaselinePrice(), "baselinePrice"));

                BigDecimal lineTotal = MoneyUtils.multiply(unitPrice, BigDecimal.valueOf(orderedQty));
                totalAmount = totalAmount.add(lineTotal);

                if (baselinePrice.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal spikePct = MoneyUtils.divideIntermediate(
                            unitPrice.subtract(baselinePrice).multiply(MoneyUtils.ONE_HUNDRED),
                            baselinePrice);
                    if (spikePct.compareTo(policy.getPriceSpikeAlertPct()) > 0) {
                        spikedLines.add(new SpikedLine(product, baselinePrice, unitPrice, spikePct));
                    }
                }

                PurchaseOrderItem item = new PurchaseOrderItem();
                item.setProductId(productId);
                item.setOrderedQty(orderedQty);
                item.setUnitPrice(unitPrice);
                item.setBaselinePrice(baselinePrice);
                poItems.add(item);
            }
            totalAmount = MoneyUtils.scale(totalAmount);

            boolean riskyVendor = scorecard != null && scorecard.getReliabilityStatus() == ReliabilityStatus.HIGH_RISK;
            boolean priceSpike = !spikedLines.isEmpty();
            boolean limitExceeded = totalAmount.compareTo(policy.getPoApprovalLimit()) > 0;
            boolean requiresApproval = riskyVendor || priceSpike || limitExceeded;

            PurchaseOrder po = new PurchaseOrder();
            po.setPoNumber(poNumber);
            po.setVendorId(vendorId);
            po.setCreatedBy(actingUserId);
            po.setApprovedBy(null);
            po.setStatus(requiresApproval ? PurchaseOrderStatus.PENDING_APPROVAL : PurchaseOrderStatus.APPROVED);
            po.setTotalAmount(totalAmount);
            po.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
            po.setRiskyVendorOrder(riskyVendor);
            po.setItems(poItems);

            PurchaseOrder createdPo = purchaseOrderDao.create(po);

            if (requiresApproval) {
                ApprovalTriggerReason primaryReason = resolvePrimaryReason(riskyVendor, priceSpike);
                String thresholdText = buildCombinedThresholdText(
                        riskyVendor, scorecard, priceSpike, policy, limitExceeded);

                ApprovalRequest approval = new ApprovalRequest();
                approval.setEntityType(ApprovalEntityType.PURCHASE_ORDER);
                approval.setEntityId(createdPo.getPoId());
                approval.setDisplayRef(createdPo.getPoNumber());
                approval.setTriggerReason(primaryReason);
                approval.setThresholdText(thresholdText);
                approval.setAmountValue(totalAmount);
                approval.setRequestedBy(actingUserId);
                approval.setStatus(ApprovalStatus.PENDING);
                approvalRequestDao.create(approval);
            }

            for (SpikedLine spike : spikedLines) {
                FinancialAlert alert = new FinancialAlert();
                alert.setAlertType(AlertType.PRICE_SPIKE_ALERT);
                alert.setProductId(spike.product().getProductId());
                alert.setVendorId(vendorId);
                alert.setReferenceId(createdPo.getPoId());
                alert.setTitle("Price Spike on " + spike.product().getSkuCode() + " (" + createdPo.getPoNumber() + ")");
                alert.setMessage(String.format("Quoted price %s exceeds baseline %s by %s%% (limit %s%%).",
                        spike.unitPrice(), spike.baselinePrice(),
                        MoneyUtils.scale(spike.spikePct()), policy.getPriceSpikeAlertPct()));
                alert.setOldValue(spike.baselinePrice());
                alert.setNewValue(spike.unitPrice());
                alert.setStatus(AlertStatus.OPEN);
                financialAlertDao.create(alert);
            }

            return PurchaseOrderResponse.from(createdPo);
        });
    }

    @Override
    public PurchaseOrderResponse approvePurchaseOrder(UUID poId, PoDecisionRequest request, UUID actingUserId) {
        return decidePurchaseOrder(poId, true, request, actingUserId);
    }

    @Override
    public PurchaseOrderResponse rejectPurchaseOrder(UUID poId, PoDecisionRequest request, UUID actingUserId) {
        return decidePurchaseOrder(poId, false, request, actingUserId);
    }

    private PurchaseOrderResponse decidePurchaseOrder(UUID poId,
                                                        boolean approve,
                                                        PoDecisionRequest request,
                                                        UUID actingUserId) {
        ValidationUtils.requireNonNull(poId, "poId");
        String remarks = request != null && request.getRemarks() != null ? request.getRemarks().trim() : null;

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

            PurchaseOrder po = purchaseOrderDao.findByIdForUpdate(poId)
                    .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder not found: " + poId));
            if (po.getStatus() != PurchaseOrderStatus.PENDING_APPROVAL) {
                throw new InvalidStateTransitionException(
                        "PurchaseOrder " + po.getPoNumber() + " cannot be decided from status " + po.getStatus());
            }
            if (po.getCreatedBy().equals(actingUserId)) {
                throw new SelfApprovalForbiddenException(
                        "Maker != Checker violation: creator cannot approve or reject their own PurchaseOrder.");
            }

            PurchaseOrderStatus nextPoStatus = approve ? PurchaseOrderStatus.APPROVED : PurchaseOrderStatus.REJECTED;
            UUID approvedBy = approve ? actingUserId : null;
            PurchaseOrder updated = purchaseOrderDao.updateStatus(poId, nextPoStatus, approvedBy, po.getCancelReason());

            ApprovalStatus nextApprovalStatus = approve ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED;
            OffsetDateTime now = OffsetDateTime.now();
            for (ApprovalRequest req : approvalRequestDao.findByEntity(ApprovalEntityType.PURCHASE_ORDER, poId)) {
                if (req.getStatus() == ApprovalStatus.PENDING) {
                    approvalRequestDao.updateDecision(req.getApprovalId(), nextApprovalStatus, actingUserId, remarks, now);
                }
            }

            return PurchaseOrderResponse.from(updated);
        });
    }

    @Override
    public PurchaseOrderResponse cancelPurchaseOrder(UUID poId,
                                                     CancelPurchaseOrderRequest request,
                                                     UUID actingUserId) {
        ValidationUtils.requireNonNull(poId, "poId");
        ValidationUtils.requireNonNull(request, "cancelPurchaseOrderRequest");
        String cancelReason = ValidationUtils.requireNonBlank(request.getCancelReason(), "cancelReason");

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId,
                    RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_PROCUREMENT_CLERK);

            PurchaseOrder po = purchaseOrderDao.findByIdForUpdate(poId)
                    .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder not found: " + poId));
            if (po.getStatus() != PurchaseOrderStatus.PENDING_APPROVAL
                    && po.getStatus() != PurchaseOrderStatus.APPROVED) {
                throw new InvalidStateTransitionException(
                        "PurchaseOrder " + po.getPoNumber() + " cannot be cancelled from status " + po.getStatus());
            }

            PurchaseOrder cancelled = purchaseOrderDao.updateStatus(
                    poId, PurchaseOrderStatus.CANCELLED, po.getApprovedBy(), cancelReason);

            approvalRequestDao.rejectPendingForEntity(
                    ApprovalEntityType.PURCHASE_ORDER, poId, "PO Cancelled: " + cancelReason);

            return PurchaseOrderResponse.from(cancelled);
        });
    }

    @Override
    public GoodsReceiptResponse receivePurchaseOrder(UUID poId,
                                                     ReceivePurchaseOrderRequest request,
                                                     UUID actingUserId) {
        ValidationUtils.requireNonNull(poId, "poId");
        ValidationUtils.requireNonNull(request, "receivePurchaseOrderRequest");
        String receiptRef = ValidationUtils.requireNonBlank(request.getReceiptRefNumber(), "receiptRefNumber");
        String documentUrl = ValidationUtils.requireNonBlank(request.getDocumentUrl(), "documentUrl");
        ValidationUtils.requireNonNull(request.getActualReceivedDate(), "actualReceivedDate");
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ValidationException("Goods receipt must contain at least one item.");
        }

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER);

            PurchaseOrder po = purchaseOrderDao.findByIdForUpdate(poId)
                    .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder not found: " + poId));
            if (po.getStatus() != PurchaseOrderStatus.APPROVED) {
                throw new InvalidStateTransitionException(
                        "Goods receipt allowed only for APPROVED POs; current status: " + po.getStatus());
            }
            if (goodsReceiptDao.existsByPoId(poId)) {
                throw new DuplicateResourceException("Goods receipt already exists for PO: " + po.getPoNumber());
            }

            Map<UUID, PurchaseOrderItem> poItemsById = po.getItems().stream()
                    .collect(Collectors.toMap(PurchaseOrderItem::getPoItemId, Function.identity()));

            Set<UUID> seenPoItems = new HashSet<>();
            Map<UUID, Integer> usableQtyByProduct = new TreeMap<>();
            List<GoodsReceiptItem> grnItems = new ArrayList<>();
            int totalDamaged = 0;

            for (ReceivePurchaseOrderItemRequest lineReq : request.getItems()) {
                ValidationUtils.requireNonNull(lineReq, "goodsReceiptItem");
                UUID poItemId = ValidationUtils.requireNonNull(lineReq.getPoItemId(), "poItemId");
                if (!seenPoItems.add(poItemId)) {
                    throw new ValidationException("Duplicate poItemId in goods receipt: " + poItemId);
                }
                PurchaseOrderItem poItem = poItemsById.get(poItemId);
                if (poItem == null) {
                    throw new ValidationException("poItemId " + poItemId + " does not belong to PO " + po.getPoNumber());
                }

                int receivedQty = ValidationUtils.requireNonNegative(lineReq.getReceivedQty(), "receivedQty");
                int damagedQty = ValidationUtils.requireNonNegative(lineReq.getDamagedQty(), "damagedQty");
                if (damagedQty > receivedQty) {
                    throw new ValidationException("damagedQty (" + damagedQty
                            + ") cannot exceed receivedQty (" + receivedQty + ").");
                }

                int usableQty = receivedQty - damagedQty;
                totalDamaged += damagedQty;
                usableQtyByProduct.merge(poItem.getProductId(), usableQty, Integer::sum);

                GoodsReceiptIssueTag issueTag = lineReq.getIssueTag() != null
                        ? lineReq.getIssueTag()
                        : GoodsReceiptIssueTag.NONE;

                GoodsReceiptItem item = new GoodsReceiptItem();
                item.setPoItemId(poItemId);
                item.setReceivedQty(receivedQty);
                item.setDamagedQty(damagedQty);
                item.setIssueTag(issueTag);
                grnItems.add(item);
            }

            int delayDays = Math.max(0, (int) ChronoUnit.DAYS.between(
                    po.getExpectedDeliveryDate(), request.getActualReceivedDate()));

            // Lock products in ascending UUID order before incrementing usable stock
            for (Map.Entry<UUID, Integer> entry : usableQtyByProduct.entrySet()) {
                UUID productId = entry.getKey();
                int usableQty = entry.getValue();
                productDao.findByIdForUpdate(productId)
                        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
                if (usableQty > 0) {
                    productDao.adjustStock(productId, usableQty);
                }
            }

            GoodsReceipt receipt = new GoodsReceipt();
            receipt.setPoId(poId);
            receipt.setReceivedBy(actingUserId);
            receipt.setReceiptRefNumber(receiptRef);
            receipt.setDocumentUrl(documentUrl);
            receipt.setActualReceivedDate(request.getActualReceivedDate());
            receipt.setDelayDays(delayDays);
            receipt.setRemarks(request.getRemarks() != null ? request.getRemarks().trim() : null);
            receipt.setItems(grnItems);

            GoodsReceipt createdReceipt = goodsReceiptDao.create(receipt);
            purchaseOrderDao.updateStatus(poId, PurchaseOrderStatus.RECEIVED, po.getApprovedBy(), po.getCancelReason());

            VendorReliabilityDto updatedScorecard = vendorReliabilityDao.findByVendorId(po.getVendorId()).orElse(null);
            boolean highRiskDelay = delayDays > 0
                    && updatedScorecard != null
                    && updatedScorecard.getReliabilityStatus() == ReliabilityStatus.HIGH_RISK;

            if (totalDamaged > 0 || highRiskDelay) {
                FinancialAlert alert = new FinancialAlert();
                alert.setAlertType(AlertType.VENDOR_QUALITY_ALERT);
                alert.setVendorId(po.getVendorId());
                alert.setReferenceId(createdReceipt.getReceiptId());
                alert.setTitle("Vendor Quality/Delivery Issue on " + po.getPoNumber());
                alert.setMessage(String.format("GRN %s recorded %d damaged unit(s) and %d delay day(s).",
                        createdReceipt.getReceiptRefNumber(), totalDamaged, delayDays));
                alert.setStatus(AlertStatus.OPEN);
                financialAlertDao.create(alert);
            }

            return GoodsReceiptResponse.from(createdReceipt);
        });
    }

    @Override
    public PurchaseOrderResponse getPurchaseOrderById(UUID poId) {
        ValidationUtils.requireNonNull(poId, "poId");
        return purchaseOrderDao.findById(poId)
                .map(PurchaseOrderResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder not found: " + poId));
    }

    @Override
    public List<PurchaseOrderResponse> getPurchaseOrders(PurchaseOrderStatus statusFilter) {
        return purchaseOrderDao.findAll(statusFilter).stream()
                .map(PurchaseOrderResponse::from)
                .toList();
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

    private static String buildCombinedThresholdText(boolean riskyVendor,
                                                     VendorReliabilityDto scorecard,
                                                     boolean priceSpike,
                                                     ShopPolicy policy,
                                                     boolean limitExceeded) {
        List<String> parts = new ArrayList<>();
        if (riskyVendor && scorecard != null) {
            parts.add(String.format("HIGH_RISK Vendor (%s%% Defect, %s%% On-Time)",
                    scorecard.getDefectRatePct(), scorecard.getOnTimeRatePct()));
        }
        if (priceSpike) {
            parts.add(String.format("> %s%% Price Spike", policy.getPriceSpikeAlertPct()));
        }
        if (limitExceeded) {
            parts.add(String.format("> %s Limit", policy.getPoApprovalLimit()));
        }
        return String.join(" & ", parts);
    }

    private record SpikedLine(Product product, BigDecimal baselinePrice, BigDecimal unitPrice, BigDecimal spikePct) {
    }
}
