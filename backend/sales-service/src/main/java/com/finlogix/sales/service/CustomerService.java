package com.finlogix.sales.service;

import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.common.security.ActorContext;
import com.finlogix.sales.dto.CreateCustomerRequest;
import com.finlogix.sales.dto.CustomerResponse;
import com.finlogix.sales.dto.UpdateCustomerCreditLimitRequest;
import com.finlogix.sales.dto.UpdateCustomerRequest;
import java.util.List;
import java.util.UUID;

/**
 * Customer management contract for {@code B2B} and {@code WALK_IN} buyers.
 */
public interface CustomerService {

    CustomerResponse createCustomer(CreateCustomerRequest request, ActorContext actor);

    CustomerResponse updateCustomer(UUID customerId, UpdateCustomerRequest request, ActorContext actor);

    CustomerResponse updateCreditLimit(UUID customerId, UpdateCustomerCreditLimitRequest request, ActorContext actor);

    CustomerResponse updateCustomerStatus(UUID customerId, CustomerStatus newStatus, ActorContext actor);

    CustomerResponse getCustomerById(UUID customerId);

    List<CustomerResponse> getCustomers(boolean activeOnly, CustomerType customerType);
}
