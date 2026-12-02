package com.finlogix.dao;

import com.finlogix.beans.SalesOrder;
import com.finlogix.enums.SalesOrderStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code sales_orders} and {@code sales_order_items}.
 */
public interface SalesOrderDao {

    SalesOrder create(SalesOrder salesOrder);

    Optional<SalesOrder> findById(UUID orderId);

    Optional<SalesOrder> findByIdForUpdate(UUID orderId);

    Optional<SalesOrder> findByOrderNumber(String orderNumber);

    List<SalesOrder> findAll(SalesOrderStatus statusFilter);

    BigDecimal calculateOpenCustomerExposure(UUID customerId);

    SalesOrder updateStatus(UUID orderId, SalesOrderStatus status, UUID approvedBy);
}
