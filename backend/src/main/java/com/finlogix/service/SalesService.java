package com.finlogix.service;

import com.finlogix.dto.CreateSalesOrderRequest;
import com.finlogix.dto.SalesOrderResponse;
import com.finlogix.enums.SalesOrderStatus;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for B2B and Walk-In Sales Orders and atomic stock deduction.
 */
public interface SalesService {

    SalesOrderResponse createSalesOrder(CreateSalesOrderRequest request, UUID actingUserId);

    SalesOrderResponse completeSalesOrder(UUID orderId, UUID actingUserId);

    SalesOrderResponse cancelSalesOrder(UUID orderId, UUID actingUserId);

    SalesOrderResponse getSalesOrderById(UUID orderId);

    List<SalesOrderResponse> getSalesOrders(SalesOrderStatus statusFilter);
}
