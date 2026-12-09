package com.finlogix.sales.service.impl;

import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
import com.finlogix.sales.dto.CreateCustomerRequest;
import com.finlogix.sales.dto.CustomerResponse;
import com.finlogix.sales.dto.UpdateCustomerCreditLimitRequest;
import com.finlogix.sales.dto.UpdateCustomerRequest;
import com.finlogix.sales.entity.CustomerEntity;
import com.finlogix.sales.repository.CustomerRepository;
import com.finlogix.sales.service.CustomerService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Customer management service enforcing B2B GSTIN/credit limits and Walk-In
 * normalization.
 */
@Service
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerServiceImpl(CustomerRepository customerRepository) {
        this.customerRepository = Objects.requireNonNull(customerRepository, "customerRepository must not be null");
    }

    @Override
    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(request, "createCustomerRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");

        NormalizedCustomerFields fields = normalizeFields(
                request.customerType(),
                request.companyName(),
                request.contactPerson(),
                request.phone(),
                request.city(),
                request.gstin(),
                request.creditLimit());

        if (fields.customerType() == CustomerType.B2B && fields.creditLimit().compareTo(BigDecimal.ZERO) > 0) {
            actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
        } else {
            actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);
        }

        ensureUniqueIdentifiers(null, fields.gstin(), fields.phone());

        CustomerEntity entity = new CustomerEntity();
        applyNormalizedFields(entity, fields, CustomerStatus.ACTIVE);
        return CustomerResponse.from(customerRepository.saveAndFlush(entity));
    }

    @Override
    @Transactional
    public CustomerResponse updateCustomer(UUID customerId, UpdateCustomerRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(customerId, "customerId");
        ValidationUtils.requireNonNull(request, "updateCustomerRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");

        CustomerStatus nextStatus = ValidationUtils.requireNonNull(request.status(), "status");
        NormalizedCustomerFields fields = normalizeFields(
                request.customerType(),
                request.companyName(),
                request.contactPerson(),
                request.phone(),
                request.city(),
                request.gstin(),
                request.creditLimit());

        CustomerEntity existing = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));

        validateStatusTransition(existing.getStatus(), nextStatus);

        boolean creditLimitChanged = existing.getCreditLimit().compareTo(fields.creditLimit()) != 0;
        boolean deactivating = nextStatus == CustomerStatus.INACTIVE
                && existing.getStatus() != CustomerStatus.INACTIVE;
        if (creditLimitChanged || deactivating) {
            actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
        } else {
            actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);
        }

        ensureUniqueIdentifiers(customerId, fields.gstin(), fields.phone());

        applyNormalizedFields(existing, fields, nextStatus);
        return CustomerResponse.from(customerRepository.saveAndFlush(existing));
    }

    @Override
    @Transactional
    public CustomerResponse updateCreditLimit(UUID customerId, UpdateCustomerCreditLimitRequest request,
            ActorContext actor) {
        ValidationUtils.requireNonNull(customerId, "customerId");
        ValidationUtils.requireNonNull(request, "updateCustomerCreditLimitRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

        BigDecimal nextCreditLimit = MoneyUtils
                .scale(ValidationUtils.requireNonNegative(request.creditLimit(), "creditLimit"));

        CustomerEntity existing = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        if (existing.getCustomerType() == CustomerType.WALK_IN) {
            throw new BusinessRuleException("Walk-In customers cannot hold a B2B credit limit.");
        }
        existing.setCreditLimit(nextCreditLimit);
        return CustomerResponse.from(customerRepository.saveAndFlush(existing));
    }

    @Override
    @Transactional
    public CustomerResponse updateCustomerStatus(UUID customerId, CustomerStatus newStatus, ActorContext actor) {
        ValidationUtils.requireNonNull(customerId, "customerId");
        ValidationUtils.requireNonNull(newStatus, "newStatus");
        ValidationUtils.requireNonNull(actor, "actorContext");

        CustomerEntity existing = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));

        validateStatusTransition(existing.getStatus(), newStatus);

        if (newStatus == CustomerStatus.INACTIVE) {
            actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
        } else {
            actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);
        }

        existing.setStatus(newStatus);
        return CustomerResponse.from(customerRepository.saveAndFlush(existing));
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(UUID customerId) {
        ValidationUtils.requireNonNull(customerId, "customerId");
        return customerRepository.findById(customerId)
                .map(CustomerResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerResponse> getCustomers(boolean activeOnly, CustomerType customerType) {
        List<CustomerEntity> entities;
        if (activeOnly && customerType != null) {
            entities = customerRepository.findAllByStatusAndCustomerTypeOrderByCompanyNameAsc(CustomerStatus.ACTIVE,
                    customerType);
        } else if (activeOnly) {
            entities = customerRepository.findAllByStatusOrderByCompanyNameAsc(CustomerStatus.ACTIVE);
        } else if (customerType != null) {
            entities = customerRepository.findAllByCustomerTypeOrderByCompanyNameAsc(customerType);
        } else {
            entities = customerRepository.findAllByOrderByCompanyNameAsc();
        }
        return entities.stream().map(CustomerResponse::from).toList();
    }

    private void ensureUniqueIdentifiers(UUID currentCustomerId, String gstin, String phone) {
        if (gstin != null) {
            customerRepository.findByGstin(gstin)
                    .filter(existing -> !existing.getCustomerId().equals(currentCustomerId))
                    .ifPresent(ignored -> {
                        throw new DuplicateResourceException("A customer already exists with GSTIN: " + gstin);
                    });
        }
        if (phone != null) {
            customerRepository.findByPhone(phone)
                    .filter(existing -> !existing.getCustomerId().equals(currentCustomerId))
                    .ifPresent(ignored -> {
                        throw new DuplicateResourceException("A customer already exists with phone: " + phone);
                    });
        }
    }

    private static NormalizedCustomerFields normalizeFields(CustomerType customerType, String companyName,
            String contactPerson, String phone, String city, String gstin, BigDecimal creditLimit) {
        CustomerType type = ValidationUtils.requireNonNull(customerType, "customerType");
        String trimmedCompany = ValidationUtils.requireNonBlank(companyName, "companyName");
        String normalizedContact = normalizeOptionalText(contactPerson);
        String validatedPhone = phone == null ? null : ValidationUtils.requireValidIndianPhone(phone, "phone");
        String resolvedCity = city == null ? "Local" : ValidationUtils.requireNonBlank(city, "city");

        String normalizedGstin;
        BigDecimal normalizedCreditLimit;
        if (type == CustomerType.WALK_IN) {
            normalizedGstin = null;
            normalizedCreditLimit = MoneyUtils.ZERO;
        } else {
            normalizedGstin = ValidationUtils.requireValidGstin(gstin, "gstin");
            BigDecimal rawCredit = creditLimit == null ? MoneyUtils.ZERO : creditLimit;
            normalizedCreditLimit = MoneyUtils.scale(ValidationUtils.requireNonNegative(rawCredit, "creditLimit"));
        }

        return new NormalizedCustomerFields(type, trimmedCompany, normalizedContact, validatedPhone, resolvedCity,
                normalizedGstin, normalizedCreditLimit);
    }

    private static void applyNormalizedFields(CustomerEntity entity, NormalizedCustomerFields fields,
            CustomerStatus status) {
        entity.setCustomerType(fields.customerType());
        entity.setCompanyName(fields.companyName());
        entity.setContactPerson(fields.contactPerson());
        entity.setPhone(fields.phone());
        entity.setCity(fields.city());
        entity.setGstin(fields.gstin());
        entity.setCreditLimit(fields.creditLimit());
        entity.setStatus(status);
    }

    private static void validateStatusTransition(CustomerStatus currentStatus, CustomerStatus nextStatus) {
        if (currentStatus == CustomerStatus.INACTIVE && nextStatus == CustomerStatus.HOLD) {
            throw new InvalidStateTransitionException(
                    "Cannot transition INACTIVE customer directly to HOLD; reactivate to ACTIVE first.");
        }
    }

    private static String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record NormalizedCustomerFields(
            CustomerType customerType,
            String companyName,
            String contactPerson,
            String phone,
            String city,
            String gstin,
            BigDecimal creditLimit) {
    }
}
