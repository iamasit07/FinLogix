package com.finlogix.dao;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.dao.impl.JdbcApprovalRequestDao;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.dao.impl.JdbcUserDao;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.support.TestDbSupport;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApprovalRequestDaoTest extends TestDbSupport {

    private User createUser(String email, RoleCode code) {
        RoleDao roleDao = new JdbcRoleDao(transactionManager());
        UserDao userDao = new JdbcUserDao(transactionManager());
        Role role = roleDao.findByCode(code)
                .orElseGet(() -> roleDao.save(new Role(null, code, code.getDisplayName(),
                        code == RoleCode.ROLE_SHOP_OWNER ? 1 : 3)));
        User u = new User();
        u.setFullName(code.getDisplayName());
        u.setEmail(email);
        u.setPhone("9811088801");
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(UserStatus.ACTIVE);
        return userDao.create(u, List.of(role.getRoleId()));
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsLocksQueriesAndUpdatesDecision() {
            ApprovalRequestDao approvalDao = new JdbcApprovalRequestDao(transactionManager());
            User maker = createUser("maker-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_PROCUREMENT_CLERK);
            User checker = createUser("checker-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_SHOP_OWNER);
            UUID entityId = UUID.randomUUID();

            ApprovalRequest req = new ApprovalRequest();
            req.setEntityType(ApprovalEntityType.PURCHASE_ORDER);
            req.setEntityId(entityId);
            req.setDisplayRef("PO-2026-TEST01");
            req.setTriggerReason(ApprovalTriggerReason.PO_LIMIT_EXCEEDED);
            req.setThresholdText("> 50000.00 Limit");
            req.setAmountValue(new BigDecimal("60000.00"));
            req.setRequestedBy(maker.getUserId());
            req.setStatus(ApprovalStatus.PENDING);

            ApprovalRequest created = approvalDao.create(req);
            assertNotNull(created.getApprovalId());
            assertTrue(approvalDao.findByIdForUpdate(created.getApprovalId()).isPresent());
            assertTrue(approvalDao.findByStatus(ApprovalStatus.PENDING).stream()
                    .anyMatch(a -> a.getApprovalId().equals(created.getApprovalId())));
            assertEquals(1, approvalDao.findByEntity(ApprovalEntityType.PURCHASE_ORDER, entityId).size());
            assertEquals(1, approvalDao.findFiltered(
                    ApprovalStatus.PENDING, ApprovalEntityType.PURCHASE_ORDER, entityId).size());

            ApprovalRequest approved = approvalDao.updateDecision(
                    created.getApprovalId(), ApprovalStatus.APPROVED, checker.getUserId(),
                    "Approved by owner", OffsetDateTime.now());
            assertEquals(ApprovalStatus.APPROVED, approved.getStatus());
            assertEquals(checker.getUserId(), approved.getReviewedBy());
        }

        @Test
        void rejectsPendingRequestsOnEntityCancellation() {
            ApprovalRequestDao approvalDao = new JdbcApprovalRequestDao(transactionManager());
            User maker = createUser("maker-c-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_PROCUREMENT_CLERK);
            UUID entityId = UUID.randomUUID();

            ApprovalRequest req = new ApprovalRequest();
            req.setEntityType(ApprovalEntityType.PURCHASE_ORDER);
            req.setEntityId(entityId);
            req.setDisplayRef("PO-2026-CANCEL");
            req.setTriggerReason(ApprovalTriggerReason.RISKY_VENDOR);
            req.setAmountValue(new BigDecimal("25000.00"));
            req.setRequestedBy(maker.getUserId());
            req.setStatus(ApprovalStatus.PENDING);
            ApprovalRequest created = approvalDao.create(req);

            int updated = approvalDao.rejectPendingForEntity(
                    ApprovalEntityType.PURCHASE_ORDER, entityId, "PO Cancelled: Vendor unavailable");
            assertEquals(1, updated);
            ApprovalRequest reloaded = approvalDao.findById(created.getApprovalId()).orElseThrow();
            assertEquals(ApprovalStatus.REJECTED, reloaded.getStatus());
            assertEquals("PO Cancelled: Vendor unavailable", reloaded.getRemarks());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void enforcesDatabaseMakerCheckerConstraint() {
            ApprovalRequestDao approvalDao = new JdbcApprovalRequestDao(transactionManager());
            User maker = createUser("self-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_SHOP_OWNER);

            ApprovalRequest req = new ApprovalRequest();
            req.setEntityType(ApprovalEntityType.PURCHASE_ORDER);
            req.setEntityId(UUID.randomUUID());
            req.setDisplayRef("PO-2026-SELF");
            req.setTriggerReason(ApprovalTriggerReason.PO_LIMIT_EXCEEDED);
            req.setAmountValue(new BigDecimal("70000.00"));
            req.setRequestedBy(maker.getUserId());
            req.setReviewedBy(maker.getUserId());
            req.setStatus(ApprovalStatus.APPROVED);

            assertThrows(BusinessRuleException.class, () -> approvalDao.create(req));
        }

        @Test
        void rejectsMissingRequesterFk() {
            ApprovalRequestDao approvalDao = new JdbcApprovalRequestDao(transactionManager());
            ApprovalRequest req = new ApprovalRequest();
            req.setEntityType(ApprovalEntityType.PURCHASE_ORDER);
            req.setEntityId(UUID.randomUUID());
            req.setDisplayRef("PO-2026-FK");
            req.setTriggerReason(ApprovalTriggerReason.PRICE_SPIKE);
            req.setAmountValue(BigDecimal.TEN);
            req.setRequestedBy(UUID.randomUUID());
            req.setStatus(ApprovalStatus.PENDING);

            assertThrows(ValidationException.class, () -> approvalDao.create(req));
        }

        @Test
        void rejectsMissingApprovalUpdate() {
            ApprovalRequestDao approvalDao = new JdbcApprovalRequestDao(transactionManager());
            assertThrows(ResourceNotFoundException.class, () -> approvalDao.updateDecision(
                    UUID.randomUUID(), ApprovalStatus.REJECTED, null, "missing", OffsetDateTime.now()));
        }
    }
}
