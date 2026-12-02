package com.finlogix.service;

import com.finlogix.dto.CancelPurchaseOrderRequest;
import com.finlogix.dto.CreatePurchaseOrderRequest;
import com.finlogix.dto.GoodsReceiptResponse;
import com.finlogix.dto.PoDecisionRequest;
import com.finlogix.dto.PurchaseOrderResponse;
import com.finlogix.dto.ReceivePurchaseOrderRequest;
import com.finlogix.enums.PurchaseOrderStatus;
import java.util.List;
import java.util.UUID;

/**
 * Service contract for Purchase Order lifecycle, Maker-Checker PO decisions,
 * and Goods Receipt (GRN).
 */
public interface ProcurementService {

    PurchaseOrderResponse createPurchaseOrder(CreatePurchaseOrderRequest request, UUID actingUserId);

    PurchaseOrderResponse approvePurchaseOrder(UUID poId, PoDecisionRequest request, UUID actingUserId);

    PurchaseOrderResponse rejectPurchaseOrder(UUID poId, PoDecisionRequest request, UUID actingUserId);

    PurchaseOrderResponse cancelPurchaseOrder(UUID poId, CancelPurchaseOrderRequest request, UUID actingUserId);

    GoodsReceiptResponse receivePurchaseOrder(UUID poId, ReceivePurchaseOrderRequest request, UUID actingUserId);

    PurchaseOrderResponse getPurchaseOrderById(UUID poId);

    List<PurchaseOrderResponse> getPurchaseOrders(PurchaseOrderStatus statusFilter);
}
