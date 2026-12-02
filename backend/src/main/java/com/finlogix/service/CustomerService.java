package com.finlogix.service;

import com.finlogix.dto.CreateCustomerRequest;
import com.finlogix.dto.CustomerResponse;
import com.finlogix.dto.UpdateCustomerCreditLimitRequest;
import com.finlogix.dto.UpdateCustomerRequest;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for managing B2B and Walk-In customers.
 */
public interface CustomerService {

    CustomerResponse createCustomer(CreateCustomerRequest request, UUID actingUserId);

    CustomerResponse updateCustomer(UUID customerId, UpdateCustomerRequest request, UUID actingUserId);

    CustomerResponse updateCreditLimit(UUID customerId, UpdateCustomerCreditLimitRequest request, UUID actingUserId);

    CustomerResponse updateCustomerStatus(UUID customerId, CustomerStatus newStatus, UUID actingUserId);

    CustomerResponse getCustomerById(UUID customerId);

    List<CustomerResponse> getCustomers(boolean activeOnly, CustomerType customerType);
}
