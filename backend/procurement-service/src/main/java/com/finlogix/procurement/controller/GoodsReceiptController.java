package com.finlogix.procurement.controller;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.RequireRoles;
import com.finlogix.procurement.dto.GoodsReceiptResponse;
import com.finlogix.procurement.service.ProcurementService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST controller for reading persisted Goods Receipt Notes (GRNs).
 */
@RestController
@RequestMapping("/api/v1/goods-receipts")
@RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
        RoleCode.ROLE_PROCUREMENT_CLERK})
public class GoodsReceiptController {

    private final ProcurementService procurementService;

    public GoodsReceiptController(ProcurementService procurementService) {
        this.procurementService = procurementService;
    }

    @GetMapping
    public ResponseEntity<List<GoodsReceiptResponse>> listGoodsReceipts() {
        return ResponseEntity.ok(procurementService.getAllGoodsReceipts());
    }

    @GetMapping("/{receiptId}")
    public ResponseEntity<GoodsReceiptResponse> getGoodsReceipt(@PathVariable UUID receiptId) {
        return ResponseEntity.ok(procurementService.getGoodsReceiptById(receiptId));
    }

    @GetMapping("/by-po/{poId}")
    public ResponseEntity<GoodsReceiptResponse> getGoodsReceiptByPo(@PathVariable UUID poId) {
        return ResponseEntity.ok(procurementService.getGoodsReceiptByPoId(poId));
    }
}
