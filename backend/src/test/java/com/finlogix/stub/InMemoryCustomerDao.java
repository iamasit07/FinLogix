package com.finlogix.stub;

import com.finlogix.beans.Customer;
import com.finlogix.dao.CustomerDao;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link CustomerDao}.
 */
public class InMemoryCustomerDao implements CustomerDao {

    private final Map<UUID, Customer> customersById = new LinkedHashMap<>();

    public void clear() {
        customersById.clear();
    }

    @Override
    public Customer create(Customer customer) {
        assertUniqueGstin(customer.getGstin(), null);
        validateCheckConstraints(customer);
        UUID id = customer.getCustomerId() != null ? customer.getCustomerId() : UUID.randomUUID();
        OffsetDateTime createdAt = customer.getCreatedAt() != null ? customer.getCreatedAt() : OffsetDateTime.now();
        Customer stored = new Customer(
                id,
                customer.getCustomerType(),
                customer.getCompanyName(),
                customer.getContactPerson(),
                customer.getPhone(),
                customer.getCity(),
                customer.getGstin(),
                customer.getCreditLimit(),
                customer.getStatus(),
                createdAt
        );
        customersById.put(id, stored);
        return copy(stored);
    }

    @Override
    public Customer update(Customer customer) {
        Customer existing = customersById.get(customer.getCustomerId());
        if (existing == null) {
            throw new ResourceNotFoundException("Customer not found: " + customer.getCustomerId());
        }
        assertUniqueGstin(customer.getGstin(), customer.getCustomerId());
        validateCheckConstraints(customer);

        Customer updated = new Customer(
                existing.getCustomerId(),
                customer.getCustomerType(),
                customer.getCompanyName(),
                customer.getContactPerson(),
                customer.getPhone(),
                customer.getCity(),
                customer.getGstin(),
                customer.getCreditLimit(),
                customer.getStatus(),
                existing.getCreatedAt()
        );
        customersById.put(existing.getCustomerId(), updated);
        return copy(updated);
    }

    @Override
    public Optional<Customer> findById(UUID customerId) {
        Customer c = customersById.get(customerId);
        return c == null ? Optional.empty() : Optional.of(copy(c));
    }

    @Override
    public Optional<Customer> findByIdForUpdate(UUID customerId) {
        return findById(customerId);
    }

    @Override
    public Optional<Customer> findByGstin(String gstin) {
        if (gstin == null) {
            return Optional.empty();
        }
        return customersById.values().stream()
                .filter(c -> gstin.equals(c.getGstin()))
                .findFirst()
                .map(InMemoryCustomerDao::copy);
    }

    @Override
    public Optional<Customer> findByPhone(String phone) {
        if (phone == null) {
            return Optional.empty();
        }
        return customersById.values().stream()
                .filter(c -> phone.equals(c.getPhone()))
                .findFirst()
                .map(InMemoryCustomerDao::copy);
    }

    @Override
    public List<Customer> findAll(boolean activeOnly, CustomerType customerType) {
        return customersById.values().stream()
                .filter(c -> !activeOnly || c.getStatus() == CustomerStatus.ACTIVE)
                .filter(c -> customerType == null || c.getCustomerType() == customerType)
                .sorted(Comparator.comparing(Customer::getCompanyName))
                .map(InMemoryCustomerDao::copy)
                .toList();
    }

    @Override
    public boolean existsById(UUID customerId) {
        return customerId != null && customersById.containsKey(customerId);
    }

    private void assertUniqueGstin(String gstin, UUID excludeId) {
        if (gstin == null) {
            return;
        }
        boolean duplicate = customersById.values().stream()
                .anyMatch(c -> !c.getCustomerId().equals(excludeId) && gstin.equals(c.getGstin()));
        if (duplicate) {
            throw new DuplicateResourceException("Duplicate customer GSTIN: " + gstin);
        }
    }

    private static void validateCheckConstraints(Customer customer) {
        if (customer.getCreditLimit() == null || customer.getCreditLimit().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("credit_limit must be >= 0.");
        }
    }

    private static Customer copy(Customer c) {
        return new Customer(
                c.getCustomerId(),
                c.getCustomerType(),
                c.getCompanyName(),
                c.getContactPerson(),
                c.getPhone(),
                c.getCity(),
                c.getGstin(),
                c.getCreditLimit(),
                c.getStatus(),
                c.getCreatedAt()
        );
    }
}
