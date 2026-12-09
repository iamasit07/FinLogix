package com.finlogix.procurement.service;

import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.enums.PurchaseOrderStatus;
import com.finlogix.common.security.ActorContext;
import com.finlogix.procurement.dto.CancelPurchaseOrderRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderRequest;
import com.finlogix.procurement.dto.GoodsReceiptResponse;
import com.finlogix.procurement.dto.PurchaseOrderResponse;
import com.finlogix.procurement.dto.ReceivePurchaseOrderRequest;
import java.util.List;
import java.util.UUID;

/**
 * Purchase Order creation, cancellation, Goods Receipt (GRN), and internal
 * approval callback operations.
 */
public interface ProcurementService {

    PurchaseOrderResponse createPurchaseOrder(CreatePurchaseOrderRequest request, ActorContext actor);

    PurchaseOrderResponse cancelPurchaseOrder(UUID poId, CancelPurchaseOrderRequest request, ActorContext actor);

    GoodsReceiptResponse receivePurchaseOrder(UUID poId, ReceivePurchaseOrderRequest request, ActorContext actor);

    InternalOrderDecisionResponse applyApprovalDecision(UUID poId, InternalOrderDecisionRequest request);

    PurchaseOrderResponse getPurchaseOrderById(UUID poId);

    List<PurchaseOrderResponse> getPurchaseOrders(PurchaseOrderStatus statusFilter);

    GoodsReceiptResponse getGoodsReceiptById(UUID receiptId);

    GoodsReceiptResponse getGoodsReceiptByPoId(UUID poId);

    List<GoodsReceiptResponse> getAllGoodsReceipts();
}
