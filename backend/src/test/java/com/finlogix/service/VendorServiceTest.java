package com.finlogix.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.dto.CreateVendorRequest;
import com.finlogix.dto.UpdateVendorRequest;
import com.finlogix.dto.VendorResponse;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.VendorServiceImpl;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.InMemoryVendorDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class VendorServiceTest {

    private VendorService vendorService;
    private UUID ownerId;
    private UUID procurementId;
    private UUID salesId;

    @BeforeEach
    void setUp() {
        InMemoryRoleDao roleDao = new InMemoryRoleDao();
        InMemoryUserDao userDao = new InMemoryUserDao(roleDao);
        InMemoryVendorDao vendorDao = new InMemoryVendorDao();
        vendorService = new VendorServiceImpl(vendorDao, userDao, new NoOpTransactionManager());

        ownerId = createUser(userDao, roleDao, "owner@vse.in", "9811045201", RoleCode.ROLE_SHOP_OWNER);
        procurementId = createUser(userDao, roleDao, "proc@vse.in", "9811045204", RoleCode.ROLE_PROCUREMENT_CLERK);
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
        void createsUpdatesAndDeactivatesVendor() {
            VendorResponse created = vendorService.createVendor(new CreateVendorRequest("Meerut Willow Works",
                    "09AABCM1234F1Z5", "Ramesh", "9811011101", "ORDERS@MEERUTWILLOW.IN", null), procurementId);

            assertEquals("Net 15 Days", created.getPaymentTerms());
            assertEquals("orders@meerutwillow.in", created.getEmail());
            assertTrue(created.isActive());

            VendorResponse updated = vendorService.updateVendor(created.getVendorId(),
                    new UpdateVendorRequest("Meerut Willow Works Pvt Ltd", "09AABCM1234F1Z5", "Ramesh Kumar",
                            "9811011101", "orders@meerutwillow.in", "Net 30 Days"),
                    procurementId);
            assertEquals("Net 30 Days", updated.getPaymentTerms());

            VendorResponse deactivated = vendorService.deactivateVendor(created.getVendorId(), ownerId);
            assertFalse(deactivated.isActive());
            assertTrue(vendorService.getVendors(true).isEmpty());
            assertEquals(1, vendorService.getVendors(false).size());

            VendorResponse reactivated = vendorService.reactivateVendor(created.getVendorId(), ownerId);
            assertTrue(reactivated.isActive());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsInvalidFormatsAndDuplicateGstinOrPhone() {
            assertThrows(ValidationException.class,
                    () -> vendorService.createVendor(
                            new CreateVendorRequest("Bad GSTIN", "INVALID", null, "9811011101", null, "Net 15 Days"),
                            ownerId));
            assertThrows(ValidationException.class, () -> vendorService.createVendor(
                    new CreateVendorRequest("Bad Phone", "09AABCM1234F1Z5", null, "1234567890", null, "Net 15 Days"),
                    ownerId));
            assertThrows(ValidationException.class,
                    () -> vendorService.createVendor(new CreateVendorRequest("Bad Email", "09AABCM1234F1Z5", null,
                            "9811011101", "not-an-email", "Net 15 Days"), ownerId));

            vendorService.createVendor(
                    new CreateVendorRequest("V1", "09AABCM1234F1Z5", null, "9811011101", null, "Net 15 Days"), ownerId);

            assertThrows(DuplicateResourceException.class,
                    () -> vendorService.createVendor(
                            new CreateVendorRequest("V2", "09AABCM1234F1Z5", null, "9811011102", null, "Net 15 Days"),
                            ownerId));
            assertThrows(DuplicateResourceException.class,
                    () -> vendorService.createVendor(
                            new CreateVendorRequest("V3", "27AABCM1234F1Z5", null, "9811011101", null, "Net 15 Days"),
                            ownerId));
        }

        @Test
        void rejectsUnauthorizedRbacAndInvalidDeactivation() {
            VendorResponse v = vendorService.createVendor(
                    new CreateVendorRequest("V1", "09AABCM1234F1Z5", null, "9811011101", null, "Net 15 Days"), ownerId);

            assertThrows(BusinessRuleException.class,
                    () -> vendorService.createVendor(
                            new CreateVendorRequest("V2", "27AABCM1234F1Z5", null, "9811011102", null, "Net 15 Days"),
                            salesId));

            // Procurement Clerk cannot deactivate vendor (L1 only)
            assertThrows(BusinessRuleException.class,
                    () -> vendorService.deactivateVendor(v.getVendorId(), procurementId));

            vendorService.deactivateVendor(v.getVendorId(), ownerId);
            assertThrows(InvalidStateTransitionException.class,
                    () -> vendorService.deactivateVendor(v.getVendorId(), ownerId));
            assertThrows(ResourceNotFoundException.class, () -> vendorService.getVendorById(UUID.randomUUID()));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void acceptsNullEmailAndBlankOptionalContactPersonNormalizedToNull() {
            VendorResponse created = vendorService.createVendor(
                    new CreateVendorRequest("Minimal Vendor", "09AABCM9999F1Z5", "   ", "9811011999", null, "Advance"),
                    ownerId);
            assertNull(created.getContactPerson());
            assertNull(created.getEmail());
            assertEquals(created.getVendorId(), vendorService.getVendorByGstin("09AABCM9999F1Z5").getVendorId());
        }
    }
}
