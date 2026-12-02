package com.finlogix.dao;

import com.finlogix.beans.Customer;
import com.finlogix.enums.CustomerType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code customers} (B2B and Walk-In).
 */
public interface CustomerDao {

    Customer create(Customer customer);

    Customer update(Customer customer);

    Optional<Customer> findById(UUID customerId);

    Optional<Customer> findByIdForUpdate(UUID customerId);

    Optional<Customer> findByGstin(String gstin);

    Optional<Customer> findByPhone(String phone);

    List<Customer> findAll(boolean activeOnly, CustomerType customerType);

    boolean existsById(UUID customerId);
}
