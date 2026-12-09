package com.finlogix.procurement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.procurement.dto.CreateVendorRequest;
import com.finlogix.procurement.dto.UpdateVendorRequest;
import com.finlogix.procurement.dto.VendorReliabilityDto;
import com.finlogix.procurement.dto.VendorResponse;
import com.finlogix.procurement.entity.VendorEntity;
import com.finlogix.procurement.repository.VendorReliabilityRepository;
import com.finlogix.procurement.repository.VendorRepository;
import com.finlogix.procurement.service.impl.VendorServiceImpl;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VendorServiceTest {

    @Mock
    private VendorRepository vendorRepository;

    @Mock
    private VendorReliabilityRepository vendorReliabilityRepository;

    private VendorServiceImpl vendorService;
    private ActorContext ownerActor;
    private ActorContext procActor;
    private ActorContext salesActor;

    @BeforeEach
    void setUp() {
        vendorService = new VendorServiceImpl(vendorRepository, vendorReliabilityRepository);
        ownerActor = new ActorContext(UUID.randomUUID(), "owner@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));
        procActor = new ActorContext(UUID.randomUUID(), "proc@victorysports.in",
                Set.of(RoleCode.ROLE_PROCUREMENT_CLERK));
        salesActor = new ActorContext(UUID.randomUUID(), "sales@victorysports.in", Set.of(RoleCode.ROLE_SALES_OFFICER));
    }

    @Test
    @DisplayName("Creates, updates, enriches scorecards, and toggles vendor activation")
    void createsUpdatesAndTogglesVendor() {
        UUID vendorId = UUID.randomUUID();
        when(vendorRepository.findByGstin("09AABCM1234F1Z5")).thenReturn(Optional.empty());
        when(vendorRepository.findByPhone("9811011101")).thenReturn(Optional.empty());
        when(vendorRepository.saveAndFlush(any(VendorEntity.class))).thenAnswer(inv -> {
            VendorEntity v = inv.getArgument(0);
            if (v.getVendorId() == null) {
                v.setVendorId(vendorId);
                v.setCreatedAt(OffsetDateTime.now());
            }
            return v;
        });
        VendorReliabilityDto card = new VendorReliabilityDto(vendorId, "Meerut Willow Works", 0L, BigDecimal.ZERO,
                new BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO, ReliabilityStatus.NEW_VENDOR);
        when(vendorReliabilityRepository.findByVendorId(vendorId)).thenReturn(Optional.of(card));

        VendorResponse created = vendorService.createVendor(new CreateVendorRequest("  Meerut Willow Works ",
                "09AABCM1234F1Z5", "   ", "9811011101", "ORDERS@MEERUTWILLOW.IN", null), procActor);

        assertEquals(vendorId, created.vendorId());
        assertEquals("Net 15 Days", created.paymentTerms());
        assertNull(created.contactPerson());
        assertEquals("orders@meerutwillow.in", created.email());
        assertTrue(created.active());
        assertEquals(ReliabilityStatus.NEW_VENDOR, created.reliability().reliabilityStatus());

        VendorEntity stored = new VendorEntity();
        stored.setVendorId(vendorId);
        stored.setLegalName("Meerut Willow Works");
        stored.setGstin("09AABCM1234F1Z5");
        stored.setPhone("9811011101");
        stored.setPaymentTerms("Net 15 Days");
        stored.setActive(true);
        stored.setCreatedAt(created.createdAt());

        when(vendorRepository.findById(vendorId)).thenReturn(Optional.of(stored));
        when(vendorRepository.findByGstin("09AABCM1234F1Z5")).thenReturn(Optional.of(stored));
        when(vendorRepository.findByPhone("9811011101")).thenReturn(Optional.of(stored));

        VendorResponse updated = vendorService.updateVendor(vendorId, new UpdateVendorRequest(
                "Meerut Willow Works Pvt Ltd", "09AABCM1234F1Z5", "Ramesh", "9811011101", null, "Net 30 Days"),
                procActor);
        assertEquals("Net 30 Days", updated.paymentTerms());
        assertEquals("Ramesh", updated.contactPerson());

        VendorResponse deactivated = vendorService.deactivateVendor(vendorId, ownerActor);
        assertFalse(deactivated.active());
        assertThrows(InvalidStateTransitionException.class, () -> vendorService.deactivateVendor(vendorId, ownerActor));

        VendorResponse reactivated = vendorService.reactivateVendor(vendorId, ownerActor);
        assertTrue(reactivated.active());
    }

    @Test
    @DisplayName("Rejects invalid GSTIN/phone/email, duplicate GSTIN/phone, and unauthorized roles")
    void rejectsInvalidFormatsDuplicatesAndUnauthorizedRoles() {
        assertThrows(ForbiddenException.class, () -> vendorService.createVendor(
                new CreateVendorRequest("V1", "09AABCM1234F1Z5", null, "9811011101", null, null), salesActor));
        assertThrows(ValidationException.class, () -> vendorService.createVendor(
                new CreateVendorRequest("V1", "BAD-GSTIN", null, "9811011101", null, null), procActor));
        assertThrows(ValidationException.class, () -> vendorService.createVendor(
                new CreateVendorRequest("V1", "09AABCM1234F1Z5", null, "1234567890", null, null), procActor));
        assertThrows(ValidationException.class, () -> vendorService.createVendor(
                new CreateVendorRequest("V1", "09AABCM1234F1Z5", null, "9811011101", "bad-email", null), procActor));

        VendorEntity existing = new VendorEntity();
        existing.setVendorId(UUID.randomUUID());
        when(vendorRepository.findByGstin("09AABCM1234F1Z5")).thenReturn(Optional.of(existing));
        assertThrows(DuplicateResourceException.class, () -> vendorService.createVendor(
                new CreateVendorRequest("V2", "09AABCM1234F1Z5", null, "9811011102", null, null), ownerActor));

        when(vendorRepository.findByGstin("27AABCM1234F1Z5")).thenReturn(Optional.empty());
        when(vendorRepository.findByPhone("9811011101")).thenReturn(Optional.of(existing));
        assertThrows(DuplicateResourceException.class, () -> vendorService.createVendor(
                new CreateVendorRequest("V3", "27AABCM1234F1Z5", null, "9811011101", null, null), ownerActor));

        UUID vendorId = UUID.randomUUID();
        assertThrows(ForbiddenException.class, () -> vendorService.deactivateVendor(vendorId, procActor));
        when(vendorRepository.findById(vendorId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> vendorService.getVendorById(vendorId));

        when(vendorRepository.findAllByActiveTrueOrderByLegalNameAsc()).thenReturn(List.of());
        assertTrue(vendorService.getVendors(true).isEmpty());
    }
}
