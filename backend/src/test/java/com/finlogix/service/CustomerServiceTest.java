package com.finlogix.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.dto.CreateCustomerRequest;
import com.finlogix.dto.CustomerResponse;
import com.finlogix.dto.UpdateCustomerCreditLimitRequest;
import com.finlogix.dto.UpdateCustomerRequest;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.CustomerServiceImpl;
import com.finlogix.stub.InMemoryCustomerDao;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CustomerServiceTest {

    private CustomerService customerService;
    private UUID ownerId;
    private UUID accountantId;
    private UUID salesId;
    private UUID storekeeperId;

    @BeforeEach
    void setUp() {
        InMemoryRoleDao roleDao = new InMemoryRoleDao();
        InMemoryUserDao userDao = new InMemoryUserDao(roleDao);
        InMemoryCustomerDao customerDao = new InMemoryCustomerDao();
        customerService = new CustomerServiceImpl(customerDao, userDao, new NoOpTransactionManager());

        ownerId = createUser(userDao, roleDao, "owner@vse.in", "9811045201", RoleCode.ROLE_SHOP_OWNER);
        accountantId = createUser(userDao, roleDao, "acct@vse.in", "9811045202", RoleCode.ROLE_ACCOUNTANT);
        storekeeperId = createUser(userDao, roleDao, "store@vse.in", "9811045203", RoleCode.ROLE_STOREKEEPER);
        salesId = createUser(userDao, roleDao, "sales@vse.in", "9811045205", RoleCode.ROLE_SALES_OFFICER);
    }

    private UUID createUser(InMemoryUserDao userDao, InMemoryRoleDao roleDao, String email, String phone,
            RoleCode code) {
        Role role = roleDao.findByCode(code).orElseThrow();
        User u = new User();
        u.setFullName(code.getDisplayName());
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(UserStatus.ACTIVE);
        return userDao.create(u, List.of(role.getRoleId())).getUserId();
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsB2bAndWalkInCustomersAndUpdatesCreditAndStatus() {
            CustomerResponse b2b = customerService
                    .createCustomer(
                            new CreateCustomerRequest(CustomerType.B2B, "Delhi Public School Sports", "Coach Sharma",
                                    "9811077701", "New Delhi", "07AABCD1234K1Z5", new BigDecimal("150000.00")),
                            accountantId);

            assertEquals(CustomerType.B2B, b2b.getCustomerType());
            assertEquals(new BigDecimal("150000.00"), b2b.getCreditLimit());

            CustomerResponse walkIn = customerService.createCustomer(new CreateCustomerRequest(CustomerType.WALK_IN,
                    "Walk-In Retail", null, null, null, "07AABCD9999K1Z5", new BigDecimal("50000.00")), salesId);

            // Walk-in automatically normalizes gstin=null and creditLimit=0.00
            assertNull(walkIn.getGstin());
            assertEquals(new BigDecimal("0.00"), walkIn.getCreditLimit());
            assertEquals("Local", walkIn.getCity());

            CustomerResponse raisedLimit = customerService.updateCreditLimit(b2b.getCustomerId(),
                    new UpdateCustomerCreditLimitRequest(new BigDecimal("200000.555")), ownerId);
            assertEquals(new BigDecimal("200000.56"), raisedLimit.getCreditLimit());

            CustomerResponse held = customerService.updateCustomerStatus(b2b.getCustomerId(), CustomerStatus.HOLD,
                    salesId);
            assertEquals(CustomerStatus.HOLD, held.getStatus());

            CustomerResponse inactive = customerService.updateCustomerStatus(b2b.getCustomerId(),
                    CustomerStatus.INACTIVE, ownerId);
            assertEquals(CustomerStatus.INACTIVE, inactive.getStatus());
            assertEquals(1, customerService.getCustomers(true, null).size());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsInvalidB2bFieldsDuplicateGstinAndPhone() {
            assertThrows(ValidationException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "   ", null,
                            "9811077701", "Delhi", "07AABCD1234K1Z5", BigDecimal.ZERO), ownerId));
            assertThrows(ValidationException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "Academy", null,
                            "9811077701", "Delhi", "INVALID", BigDecimal.ZERO), ownerId));
            assertThrows(ValidationException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "Academy", null,
                            "12345", "Delhi", "07AABCD1234K1Z5", BigDecimal.ZERO), ownerId));
            assertThrows(ValidationException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "Academy", null,
                            "9811077701", "Delhi", "07AABCD1234K1Z5", new BigDecimal("-1.00")), ownerId));

            customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "C1", null, "9811077701",
                    "Delhi", "07AABCD1234K1Z5", new BigDecimal("1000.00")), ownerId);

            assertThrows(DuplicateResourceException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "C2", null,
                            "9811077702", "Delhi", "07AABCD1234K1Z5", BigDecimal.ZERO), ownerId));
            assertThrows(DuplicateResourceException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "C3", null,
                            "9811077701", "Delhi", "09AABCD1234K1Z5", BigDecimal.ZERO), ownerId));
        }

        @Test
        void rejectsUnauthorizedRbacWalkInCreditLimitAndInvalidStatusTransitions() {
            CustomerResponse b2b = customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B,
                    "Zero Credit B2B", null, "9811077710", "Meerut", "09AABCD5555K1Z5", BigDecimal.ZERO), salesId);
            CustomerResponse walkIn = customerService.createCustomer(
                    new CreateCustomerRequest(CustomerType.WALK_IN, "Walk-In", null, null, "Local", null, null),
                    salesId);

            // Sales Officer cannot set credit limit > 0 or deactivate customer
            assertThrows(BusinessRuleException.class,
                    () -> customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B, "High Credit",
                            null, "9811077711", "Meerut", "09AABCD5556K1Z5", new BigDecimal("50000.00")), salesId));
            assertThrows(BusinessRuleException.class, () -> customerService.updateCreditLimit(b2b.getCustomerId(),
                    new UpdateCustomerCreditLimitRequest(new BigDecimal("10000.00")), salesId));
            assertThrows(BusinessRuleException.class,
                    () -> customerService.updateCustomerStatus(b2b.getCustomerId(), CustomerStatus.INACTIVE, salesId));

            // Storekeeper cannot create customers
            assertThrows(BusinessRuleException.class,
                    () -> customerService.createCustomer(
                            new CreateCustomerRequest(CustomerType.WALK_IN, "Blocked", null, null, "Local", null, null),
                            storekeeperId));

            // Walk-In cannot hold credit limit
            assertThrows(BusinessRuleException.class, () -> customerService.updateCreditLimit(walkIn.getCustomerId(),
                    new UpdateCustomerCreditLimitRequest(BigDecimal.TEN), ownerId));

            // INACTIVE -> HOLD invalid
            customerService.updateCustomerStatus(b2b.getCustomerId(), CustomerStatus.INACTIVE, ownerId);
            assertThrows(InvalidStateTransitionException.class,
                    () -> customerService.updateCustomerStatus(b2b.getCustomerId(), CustomerStatus.HOLD, ownerId));
            assertThrows(ResourceNotFoundException.class, () -> customerService.getCustomerById(UUID.randomUUID()));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void allowsExactZeroCreditLimitOnB2bAndReactivationFromInactiveToActive() {
            CustomerResponse zeroB2b = customerService.createCustomer(new CreateCustomerRequest(CustomerType.B2B,
                    "Cash Only Club", null, null, "Meerut", "09AABCD7777K1Z5", BigDecimal.ZERO), salesId);
            assertEquals(new BigDecimal("0.00"), zeroB2b.getCreditLimit());

            customerService.updateCustomerStatus(zeroB2b.getCustomerId(), CustomerStatus.INACTIVE, accountantId);
            CustomerResponse reactivated = customerService
                    .updateCustomer(
                            zeroB2b.getCustomerId(), new UpdateCustomerRequest(CustomerType.B2B, "Cash Only Club", null,
                                    null, "Meerut", "09AABCD7777K1Z5", BigDecimal.ZERO, CustomerStatus.ACTIVE),
                            salesId);
            assertEquals(CustomerStatus.ACTIVE, reactivated.getStatus());
        }
    }
}
