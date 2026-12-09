package com.finlogix.sales.controller;

import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import com.finlogix.sales.dto.CreateCustomerRequest;
import com.finlogix.sales.dto.CustomerResponse;
import com.finlogix.sales.dto.UpdateCustomerCreditLimitRequest;
import com.finlogix.sales.dto.UpdateCustomerRequest;
import com.finlogix.sales.service.CustomerService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST controller for B2B and Walk-In customer management.
 */
@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<List<CustomerResponse>> listCustomers(
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @RequestParam(required = false) CustomerType type) {
        return ResponseEntity.ok(customerService.getCustomers(activeOnly, type));
    }

    @GetMapping("/{customerId}")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<CustomerResponse> getCustomer(@PathVariable UUID customerId) {
        return ResponseEntity.ok(customerService.getCustomerById(customerId));
    }

    @PostMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<CustomerResponse> createCustomer(@Valid @RequestBody CreateCustomerRequest request,
            ActorContext actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.createCustomer(request, actor));
    }

    @PutMapping("/{customerId}")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<CustomerResponse> updateCustomer(@PathVariable UUID customerId,
            @Valid @RequestBody UpdateCustomerRequest request, ActorContext actor) {
        return ResponseEntity.ok(customerService.updateCustomer(customerId, request, actor));
    }

    @PatchMapping("/{customerId}/credit-limit")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT})
    public ResponseEntity<CustomerResponse> updateCreditLimit(@PathVariable UUID customerId,
            @Valid @RequestBody UpdateCustomerCreditLimitRequest request, ActorContext actor) {
        return ResponseEntity.ok(customerService.updateCreditLimit(customerId, request, actor));
    }

    @PatchMapping("/{customerId}/status")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<CustomerResponse> updateCustomerStatus(@PathVariable UUID customerId,
            @RequestParam CustomerStatus status, ActorContext actor) {
        return ResponseEntity.ok(customerService.updateCustomerStatus(customerId, status, actor));
    }
}
