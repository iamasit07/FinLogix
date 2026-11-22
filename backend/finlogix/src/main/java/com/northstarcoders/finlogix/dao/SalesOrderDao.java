package com.northstarcoders.finlogix.dao;

import com.northstarcoders.finlogix.model.SalesOrder;
import com.northstarcoders.finlogix.model.SalesOrderItem;
import com.northstarcoders.finlogix.model.enums.SalesOrderStatus;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface SalesOrderDao {
    SalesOrder create(Connection conn, SalesOrder order, List<SalesOrderItem> items);
    Optional<SalesOrder> findByIdWithItems(long orderId);
    Optional<SalesOrder> findByOrderNumber(String orderNumber);
    List<SalesOrder> findByCustomerId(long customerId);
    List<SalesOrder> findByStatus(SalesOrderStatus status);
    void updateStatus(Connection conn, long orderId, SalesOrderStatus status, Long approvedByUserId);
}
