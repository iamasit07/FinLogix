package com.northstarcoders.finlogix.dao;

import com.northstarcoders.finlogix.model.Customer;
import com.northstarcoders.finlogix.model.enums.CustomerStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface CustomerDao {
    Customer create(Customer customer);
    Optional<Customer> getById(long customerId);
    Optional<Customer> findByGstin(String gstin);
    List<Customer> findByStatus(CustomerStatus status);
    void update(Customer customer);
    void updateCreditLimit(long customerId, BigDecimal newLimit);
    void updateStatus(long customerId, CustomerStatus newStatus);
}
