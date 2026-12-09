package com.finlogix.inventory.controller;

import com.finlogix.common.dto.internal.InternalDeductStockRequest;
import com.finlogix.common.dto.internal.InternalProductBatchRequest;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.inventory.service.ProductService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal inter-service endpoints for {@code procurement-service},
 * {@code sales-service}, and {@code governance-service} protected by
 * {@code X-Internal-Service-Key}.
 */
@RestController
@RequestMapping("/internal/v1/products")
public class InternalInventoryController {

    private final ProductService productService;

    public InternalInventoryController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/shortfalls")
    public ResponseEntity<List<InternalProductSummaryDto>> getInternalShortfalls() {
        return ResponseEntity.ok(productService.getInternalShortfalls());
    }

    @GetMapping("/{productId}")
    public ResponseEntity<InternalProductSummaryDto> getInternalProduct(@PathVariable UUID productId) {
        return ResponseEntity.ok(productService.getInternalProduct(productId));
    }

    @PostMapping("/batch")
    public ResponseEntity<List<InternalProductSummaryDto>> getInternalProductsBatch(
            @Valid @RequestBody InternalProductBatchRequest request) {
        return ResponseEntity.ok(productService.getInternalProductsBatch(request));
    }

    @PostMapping("/receive-stock")
    public ResponseEntity<InternalStockMutationResponse> receiveStock(
            @Valid @RequestBody InternalReceiveStockRequest request) {
        return ResponseEntity.ok(productService.receiveStock(request));
    }

    @PostMapping("/deduct-stock")
    public ResponseEntity<InternalStockMutationResponse> deductStock(
            @Valid @RequestBody InternalDeductStockRequest request) {
        return ResponseEntity.ok(productService.deductStock(request));
    }

    @PatchMapping("/{productId}/selling-price")
    public ResponseEntity<InternalProductSummaryDto> updateSellingPrice(@PathVariable UUID productId,
            @Valid @RequestBody InternalUpdateSellingPriceRequest request) {
        return ResponseEntity.ok(productService.updateSellingPrice(productId, request));
    }
}
