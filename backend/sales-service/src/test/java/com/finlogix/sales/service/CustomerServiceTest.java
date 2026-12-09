package com.finlogix.sales.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.sales.dto.CreateCustomerRequest;
import com.finlogix.sales.dto.CustomerResponse;
import com.finlogix.sales.dto.UpdateCustomerCreditLimitRequest;
import com.finlogix.sales.dto.UpdateCustomerRequest;
import com.finlogix.sales.entity.CustomerEntity;
import com.finlogix.sales.repository.CustomerRepository;
import com.finlogix.sales.service.impl.CustomerServiceImpl;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    private CustomerService customerService;

    private ActorContext ownerActor;
    private ActorContext accountantActor;
    private ActorContext salesActor;
    private ActorContext storekeeperActor;

    @BeforeEach
    void setUp() {
        customerService = new CustomerServiceImpl(customerRepository);
        ownerActor = new ActorContext(UUID.randomUUID(), "owner@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));
        accountantActor = new ActorContext(UUID.randomUUID(), "acct@victorysports.in",
                Set.of(RoleCode.ROLE_ACCOUNTANT));
        salesActor = new ActorContext(UUID.randomUUID(), "sales@victorysports.in",
                Set.of(RoleCode.ROLE_SALES_OFFICER));
        storekeeperActor = new ActorContext(UUID.randomUUID(), "store@victorysports.in",
                Set.of(RoleCode.ROLE_STOREKEEPER));
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsB2bAndWalkInCustomersWithNormalizationAndStatusUpdates() {
            when(customerRepository.findByGstin("07AABCD1234K1Z5")).thenReturn(Optional.empty());
            when(customerRepository.findByPhone("9811077701")).thenReturn(Optional.empty());
            when(customerRepository.saveAndFlush(any(CustomerEntity.class))).thenAnswer(inv -> {
                CustomerEntity e = inv.getArgument(0);
                if (e.getCustomerId() == null) {
                    e.setCustomerId(UUID.randomUUID());
                }
                if (e.getCreatedAt() == null) {
                    e.setCreatedAt(OffsetDateTime.now());
                }
                return e;
            });

            CustomerResponse b2b = customerService.createCustomer(
                    new CreateCustomerRequest(CustomerType.B2B, "Delhi Public School Sports", "Coach Sharma",
                            "9811077701", "New Delhi", "07AABCD1234K1Z5", new BigDecimal("150000.00")),
                    accountantActor);
            assertEquals(CustomerType.B2B, b2b.customerType());
            assertEquals(new BigDecimal("150000.00"), b2b.creditLimit());
            assertEquals("07AABCD1234K1Z5", b2b.gstin());

            // Walk-In automatically strips GSTIN -> null and forces creditLimit -> 0.00
            CustomerResponse walkIn = customerService.createCustomer(
                    new CreateCustomerRequest(CustomerType.WALK_IN, "Counter Buyer", null, null, null,
                            "07AABCD9999K1Z5", new BigDecimal("75000.00")),
                    salesActor);
            assertNull(walkIn.gstin());
            assertEquals(new BigDecimal("0.00"), walkIn.creditLimit());
            assertEquals("Local", walkIn.city());

            CustomerEntity existingB2b = toEntity(b2b);
            when(customerRepository.findById(b2b.customerId())).thenReturn(Optional.of(existingB2b));
            CustomerResponse raised = customerService.updateCreditLimit(b2b.customerId(),
                    new UpdateCustomerCreditLimitRequest(new BigDecimal("200000.555")), ownerActor);
            assertEquals(new BigDecimal("200000.56"), raised.creditLimit());

            CustomerResponse held = customerService.updateCustomerStatus(b2b.customerId(), CustomerStatus.HOLD,
                    salesActor);
            assertEquals(CustomerStatus.HOLD, held.status());

            CustomerResponse inactive = customerService.updateCustomerStatus(b2b.customerId(),
                    CustomerStatus.INACTIVE, ownerActor);
            assertEquals(CustomerStatus.INACTIVE, inactive.status());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsInvalidB2bValidationAndDuplicates() {
            assertThrows(ValidationException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "   ", null,
                            "9811077701", "Delhi", "07AABCD1234K1Z5", BigDecimal.ZERO), ownerActor));
            assertThrows(ValidationException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "Academy", null,
                            "9811077701", "Delhi", "INVALID-GST", BigDecimal.ZERO), ownerActor));
            assertThrows(ValidationException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "Academy", null,
                            "12345", "Delhi", "07AABCD1234K1Z5", BigDecimal.ZERO), ownerActor));
            assertThrows(ValidationException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "Academy", null,
                            "9811077701", "Delhi", "07AABCD1234K1Z5", new BigDecimal("-1.00")), ownerActor));

            CustomerEntity existing = new CustomerEntity();
            existing.setCustomerId(UUID.randomUUID());
            when(customerRepository.findByGstin("07AABCD1234K1Z5")).thenReturn(Optional.of(existing));
            assertThrows(DuplicateResourceException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "Club", null,
                            "9811077702", "Delhi", "07AABCD1234K1Z5", BigDecimal.ZERO), ownerActor));

            when(customerRepository.findByGstin("09AABCD1234K1Z5")).thenReturn(Optional.empty());
            when(customerRepository.findByPhone("9811077701")).thenReturn(Optional.of(existing));
            assertThrows(DuplicateResourceException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "Club", null,
                            "9811077701", "Delhi", "09AABCD1234K1Z5", BigDecimal.ZERO), ownerActor));
        }

        @Test
        void rejectsRbacViolationsWalkInCreditAndInvalidTransitions() {
            assertThrows(ForbiddenException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "Club", null,
                            "9811077710", "Meerut", "09AABCD5556K1Z5", new BigDecimal("50000.00")), salesActor));
            assertThrows(ForbiddenException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.WALK_IN, "Retail",
                            null, null, "Local", null, null), storekeeperActor));

            CustomerEntity b2b = new CustomerEntity();
            b2b.setCustomerId(UUID.randomUUID());
            b2b.setCustomerType(CustomerType.B2B);
            b2b.setCreditLimit(BigDecimal.ZERO);
            b2b.setStatus(CustomerStatus.ACTIVE);
            when(customerRepository.findById(b2b.getCustomerId())).thenReturn(Optional.of(b2b));

            assertThrows(ForbiddenException.class, () -> customerService.updateCreditLimit(b2b.getCustomerId(),
                    new UpdateCustomerCreditLimitRequest(new BigDecimal("1000.00")), salesActor));
            assertThrows(ForbiddenException.class, () -> customerService.updateCustomerStatus(b2b.getCustomerId(),
                    CustomerStatus.INACTIVE, salesActor));

            CustomerEntity walkIn = new CustomerEntity();
            walkIn.setCustomerId(UUID.randomUUID());
            walkIn.setCustomerType(CustomerType.WALK_IN);
            walkIn.setCreditLimit(BigDecimal.ZERO);
            walkIn.setStatus(CustomerStatus.ACTIVE);
            when(customerRepository.findById(walkIn.getCustomerId())).thenReturn(Optional.of(walkIn));
            assertThrows(BusinessRuleException.class, () -> customerService.updateCreditLimit(walkIn.getCustomerId(),
                    new UpdateCustomerCreditLimitRequest(BigDecimal.TEN), ownerActor));

            b2b.setStatus(CustomerStatus.INACTIVE);
            assertThrows(InvalidStateTransitionException.class,
                    () -> customerService.updateCustomerStatus(b2b.getCustomerId(), CustomerStatus.HOLD, ownerActor));

            UUID missing = UUID.randomUUID();
            when(customerRepository.findById(missing)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class, () -> customerService.getCustomerById(missing));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void allowsExactZeroB2bCreditLimitAndReactivationFromInactive() {
            when(customerRepository.findByGstin("09AABCD7777K1Z5")).thenReturn(Optional.empty());
            when(customerRepository.saveAndFlush(any(CustomerEntity.class))).thenAnswer(inv -> {
                CustomerEntity e = inv.getArgument(0);
                if (e.getCustomerId() == null) {
                    e.setCustomerId(UUID.randomUUID());
                }
                e.setCreatedAt(OffsetDateTime.now());
                return e;
            });

            CustomerResponse created = customerService.createCustomer(
                    new CreateCustomerRequest(CustomerType.B2B, "Cash Club", null, null, "Meerut",
                            "09AABCD7777K1Z5", BigDecimal.ZERO),
                    salesActor);
            assertEquals(new BigDecimal("0.00"), created.creditLimit());

            CustomerEntity entity = toEntity(created);
            entity.setStatus(CustomerStatus.INACTIVE);
            when(customerRepository.findById(created.customerId())).thenReturn(Optional.of(entity));
            when(customerRepository.findByGstin("09AABCD7777K1Z5")).thenReturn(Optional.of(entity));

            CustomerResponse reactivated = customerService.updateCustomer(created.customerId(),
                    new UpdateCustomerRequest(CustomerType.B2B, "Cash Club", null, null, "Meerut",
                            "09AABCD7777K1Z5", BigDecimal.ZERO, CustomerStatus.ACTIVE),
                    salesActor);
            assertEquals(CustomerStatus.ACTIVE, reactivated.status());
        }
    }

    private static CustomerEntity toEntity(CustomerResponse r) {
        CustomerEntity e = new CustomerEntity();
        e.setCustomerId(r.customerId());
        e.setCustomerType(r.customerType());
        e.setCompanyName(r.companyName());
        e.setContactPerson(r.contactPerson());
        e.setPhone(r.phone());
        e.setCity(r.city());
        e.setGstin(r.gstin());
        e.setCreditLimit(r.creditLimit());
        e.setStatus(r.status());
        e.setCreatedAt(r.createdAt());
        return e;
    }
}
