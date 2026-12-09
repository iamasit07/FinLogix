package com.finlogix.sales.service;

import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.enums.SalesOrderStatus;
import com.finlogix.common.security.ActorContext;
import com.finlogix.sales.dto.CreateSalesOrderRequest;
import com.finlogix.sales.dto.SalesOrderResponse;
import java.util.List;
import java.util.UUID;

/**
 * Sales billing, B2B credit exposure enforcement, and atomic stock deduction
 * contract.
 */
public interface SalesService {

    SalesOrderResponse createSalesOrder(CreateSalesOrderRequest request, ActorContext actor);

    SalesOrderResponse completeSalesOrder(UUID orderId, ActorContext actor);

    SalesOrderResponse cancelSalesOrder(UUID orderId, ActorContext actor);

    InternalOrderDecisionResponse applyApprovalDecision(UUID orderId, InternalOrderDecisionRequest request);

    SalesOrderResponse getSalesOrderById(UUID orderId);

    List<SalesOrderResponse> getSalesOrders(SalesOrderStatus statusFilter);
}
