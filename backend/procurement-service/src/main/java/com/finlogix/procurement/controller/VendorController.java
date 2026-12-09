package com.finlogix.procurement.controller;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import com.finlogix.procurement.dto.CreateVendorRequest;
import com.finlogix.procurement.dto.ShortfallItemDto;
import com.finlogix.procurement.dto.UpdateVendorRequest;
import com.finlogix.procurement.dto.UpsertVendorQuoteRequest;
import com.finlogix.procurement.dto.VendorProductQuoteResponse;
import com.finlogix.procurement.dto.VendorReliabilityDto;
import com.finlogix.procurement.dto.VendorResponse;
import com.finlogix.procurement.service.InventoryShortfallService;
import com.finlogix.procurement.service.VendorProductQuoteService;
import com.finlogix.procurement.service.VendorService;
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
 * Public REST controller for supplier management, reliability scorecards, and
 * vendor-product quotations.
 */
@RestController
@RequestMapping("/api/v1/vendors")
public class VendorController {

    private final VendorService vendorService;
    private final VendorProductQuoteService quoteService;
    private final InventoryShortfallService shortfallService;

    public VendorController(VendorService vendorService, VendorProductQuoteService quoteService,
            InventoryShortfallService shortfallService) {
        this.vendorService = vendorService;
        this.quoteService = quoteService;
        this.shortfallService = shortfallService;
    }

    @GetMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<List<VendorResponse>> listVendors(
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return ResponseEntity.ok(vendorService.getVendors(activeOnly));
    }

    @GetMapping("/reliability")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<List<VendorReliabilityDto>> listReliabilityScorecards() {
        return ResponseEntity.ok(shortfallService.getAllVendorReliabilityScorecards());
    }

    @GetMapping("/shortfall-comparison")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<List<ShortfallItemDto>> getShortfallComparison() {
        return ResponseEntity.ok(shortfallService.getShortfallsWithVendorComparison());
    }

    @GetMapping("/{vendorId}")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<VendorResponse> getVendor(@PathVariable UUID vendorId) {
        return ResponseEntity.ok(vendorService.getVendorById(vendorId));
    }

    @GetMapping("/{vendorId}/reliability")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<VendorReliabilityDto> getVendorReliability(@PathVariable UUID vendorId) {
        return ResponseEntity.ok(shortfallService.getVendorReliabilityScorecard(vendorId));
    }

    @PostMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<VendorResponse> createVendor(@Valid @RequestBody CreateVendorRequest request,
            ActorContext actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vendorService.createVendor(request, actor));
    }

    @PutMapping("/{vendorId}")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<VendorResponse> updateVendor(@PathVariable UUID vendorId,
            @Valid @RequestBody UpdateVendorRequest request, ActorContext actor) {
        return ResponseEntity.ok(vendorService.updateVendor(vendorId, request, actor));
    }

    @PatchMapping("/{vendorId}/deactivate")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER})
    public ResponseEntity<VendorResponse> deactivateVendor(@PathVariable UUID vendorId, ActorContext actor) {
        return ResponseEntity.ok(vendorService.deactivateVendor(vendorId, actor));
    }

    @PatchMapping("/{vendorId}/reactivate")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER})
    public ResponseEntity<VendorResponse> reactivateVendor(@PathVariable UUID vendorId, ActorContext actor) {
        return ResponseEntity.ok(vendorService.reactivateVendor(vendorId, actor));
    }

    @GetMapping("/{vendorId}/quotes")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<List<VendorProductQuoteResponse>> listVendorQuotes(@PathVariable UUID vendorId) {
        return ResponseEntity.ok(quoteService.getQuotesByVendor(vendorId));
    }

    @PutMapping("/{vendorId}/quotes")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<VendorProductQuoteResponse> upsertQuote(@PathVariable UUID vendorId,
            @Valid @RequestBody UpsertVendorQuoteRequest request, ActorContext actor) {
        return ResponseEntity.ok(quoteService.upsertQuote(vendorId, request, actor));
    }
}
