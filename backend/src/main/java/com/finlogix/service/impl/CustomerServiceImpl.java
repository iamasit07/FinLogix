package com.finlogix.service.impl;

import com.finlogix.beans.Customer;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.CustomerDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dto.CreateCustomerRequest;
import com.finlogix.dto.CustomerResponse;
import com.finlogix.dto.UpdateCustomerCreditLimitRequest;
import com.finlogix.dto.UpdateCustomerRequest;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.service.CustomerService;
import com.finlogix.util.MoneyUtils;
import com.finlogix.util.ValidationUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Constructor-injected B2B and Walk-In customer management service.
 */
public class CustomerServiceImpl implements CustomerService {

    private final CustomerDao customerDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public CustomerServiceImpl(CustomerDao customerDao,
                               UserDao userDao,
                               TransactionManager transactionManager) {
        this.customerDao = Objects.requireNonNull(customerDao, "customerDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public CustomerResponse createCustomer(CreateCustomerRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(request, "createCustomerRequest");

        CustomerType customerType = ValidationUtils.requireNonNull(request.getCustomerType(), "customerType");
        String companyName = ValidationUtils.requireNonBlank(request.getCompanyName(), "companyName");
        String contactPerson = normalizeOptionalText(request.getContactPerson());
        String phone = request.getPhone() == null
                ? null
                : ValidationUtils.requireValidIndianPhone(request.getPhone(), "phone");
        String city = request.getCity() == null
                ? "Local"
                : ValidationUtils.requireNonBlank(request.getCity(), "city");

        String normalizedGstin;
        BigDecimal normalizedCreditLimit;
        if (customerType == CustomerType.WALK_IN) {
            normalizedGstin = null;
            normalizedCreditLimit = MoneyUtils.ZERO;
        } else {
            normalizedGstin = ValidationUtils.requireValidGstin(request.getGstin(), "gstin");
            BigDecimal rawCredit = request.getCreditLimit() == null ? MoneyUtils.ZERO : request.getCreditLimit();
            normalizedCreditLimit = MoneyUtils.scale(
                    ValidationUtils.requireNonNegative(rawCredit, "creditLimit"));
        }

        return transactionManager.executeInTransaction(() -> {
            if (customerType == CustomerType.B2B && normalizedCreditLimit.compareTo(BigDecimal.ZERO) > 0) {
                AuthorizationSupport.requireActiveActorWithAnyRole(
                        userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
            } else {
                AuthorizationSupport.requireActiveActorWithAnyRole(
                        userDao, actingUserId,
                        RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);
            }

            if (normalizedGstin != null && customerDao.findByGstin(normalizedGstin).isPresent()) {
                throw new DuplicateResourceException("A customer already exists with GSTIN: " + normalizedGstin);
            }
            if (phone != null && customerDao.findByPhone(phone).isPresent()) {
                throw new DuplicateResourceException("A customer already exists with phone: " + phone);
            }

            Customer customer = new Customer();
            customer.setCustomerType(customerType);
            customer.setCompanyName(companyName);
            customer.setContactPerson(contactPerson);
            customer.setPhone(phone);
            customer.setCity(city);
            customer.setGstin(normalizedGstin);
            customer.setCreditLimit(normalizedCreditLimit);
            customer.setStatus(CustomerStatus.ACTIVE);

            return CustomerResponse.from(customerDao.create(customer));
        });
    }

    @Override
    public CustomerResponse updateCustomer(UUID customerId, UpdateCustomerRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(customerId, "customerId");
        ValidationUtils.requireNonNull(request, "updateCustomerRequest");

        CustomerType customerType = ValidationUtils.requireNonNull(request.getCustomerType(), "customerType");
        String companyName = ValidationUtils.requireNonBlank(request.getCompanyName(), "companyName");
        String contactPerson = normalizeOptionalText(request.getContactPerson());
        String phone = request.getPhone() == null
                ? null
                : ValidationUtils.requireValidIndianPhone(request.getPhone(), "phone");
        String city = request.getCity() == null
                ? "Local"
                : ValidationUtils.requireNonBlank(request.getCity(), "city");
        CustomerStatus nextStatus = ValidationUtils.requireNonNull(request.getStatus(), "status");

        String normalizedGstin;
        BigDecimal normalizedCreditLimit;
        if (customerType == CustomerType.WALK_IN) {
            normalizedGstin = null;
            normalizedCreditLimit = MoneyUtils.ZERO;
        } else {
            normalizedGstin = ValidationUtils.requireValidGstin(request.getGstin(), "gstin");
            BigDecimal rawCredit = request.getCreditLimit() == null ? MoneyUtils.ZERO : request.getCreditLimit();
            normalizedCreditLimit = MoneyUtils.scale(
                    ValidationUtils.requireNonNegative(rawCredit, "creditLimit"));
        }

        return transactionManager.executeInTransaction(() -> {
            Customer existing = customerDao.findById(customerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));

            validateStatusTransition(existing.getStatus(), nextStatus);

            boolean creditLimitChanged = existing.getCreditLimit().compareTo(normalizedCreditLimit) != 0;
            boolean deactivating = nextStatus == CustomerStatus.INACTIVE && existing.getStatus() != CustomerStatus.INACTIVE;
            if (creditLimitChanged || deactivating) {
                AuthorizationSupport.requireActiveActorWithAnyRole(
                        userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
            } else {
                AuthorizationSupport.requireActiveActorWithAnyRole(
                        userDao, actingUserId,
                        RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);
            }

            if (normalizedGstin != null) {
                Optional<Customer> dupGstin = customerDao.findByGstin(normalizedGstin);
                if (dupGstin.isPresent() && !dupGstin.get().getCustomerId().equals(customerId)) {
                    throw new DuplicateResourceException("A customer already exists with GSTIN: " + normalizedGstin);
                }
            }
            if (phone != null) {
                Optional<Customer> dupPhone = customerDao.findByPhone(phone);
                if (dupPhone.isPresent() && !dupPhone.get().getCustomerId().equals(customerId)) {
                    throw new DuplicateResourceException("A customer already exists with phone: " + phone);
                }
            }

            existing.setCustomerType(customerType);
            existing.setCompanyName(companyName);
            existing.setContactPerson(contactPerson);
            existing.setPhone(phone);
            existing.setCity(city);
            existing.setGstin(normalizedGstin);
            existing.setCreditLimit(normalizedCreditLimit);
            existing.setStatus(nextStatus);

            return CustomerResponse.from(customerDao.update(existing));
        });
    }

    @Override
    public CustomerResponse updateCreditLimit(UUID customerId,
                                              UpdateCustomerCreditLimitRequest request,
                                              UUID actingUserId) {
        ValidationUtils.requireNonNull(customerId, "customerId");
        ValidationUtils.requireNonNull(request, "updateCustomerCreditLimitRequest");
        BigDecimal nextCreditLimit = MoneyUtils.scale(
                ValidationUtils.requireNonNegative(request.getCreditLimit(), "creditLimit"));

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

            Customer existing = customerDao.findById(customerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
            if (existing.getCustomerType() == CustomerType.WALK_IN) {
                throw new BusinessRuleException("Walk-In customers cannot hold a B2B credit limit.");
            }
            existing.setCreditLimit(nextCreditLimit);
            return CustomerResponse.from(customerDao.update(existing));
        });
    }

    @Override
    public CustomerResponse updateCustomerStatus(UUID customerId, CustomerStatus newStatus, UUID actingUserId) {
        ValidationUtils.requireNonNull(customerId, "customerId");
        ValidationUtils.requireNonNull(newStatus, "newStatus");

        return transactionManager.executeInTransaction(() -> {
            Customer existing = customerDao.findById(customerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));

            validateStatusTransition(existing.getStatus(), newStatus);

            if (newStatus == CustomerStatus.INACTIVE) {
                AuthorizationSupport.requireActiveActorWithAnyRole(
                        userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
            } else {
                AuthorizationSupport.requireActiveActorWithAnyRole(
                        userDao, actingUserId,
                        RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);
            }

            existing.setStatus(newStatus);
            return CustomerResponse.from(customerDao.update(existing));
        });
    }

    @Override
    public CustomerResponse getCustomerById(UUID customerId) {
        ValidationUtils.requireNonNull(customerId, "customerId");
        return customerDao.findById(customerId)
                .map(CustomerResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
    }

    @Override
    public List<CustomerResponse> getCustomers(boolean activeOnly, CustomerType customerType) {
        return customerDao.findAll(activeOnly, customerType).stream()
                .map(CustomerResponse::from)
                .toList();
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
}
