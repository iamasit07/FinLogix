package com.finlogix.inventory.controller;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import com.finlogix.inventory.dto.AdjustStockRequest;
import com.finlogix.inventory.dto.CreateProductRequest;
import com.finlogix.inventory.dto.ProductResponse;
import com.finlogix.inventory.dto.UpdateProductRequest;
import com.finlogix.inventory.service.ProductService;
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
 * Public REST controller for single-shop Victory Sports Emporium product
 * catalog and stock ledger operations.
 */
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<List<ProductResponse>> listProducts(
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestParam(required = false) String sportCategory,
            ActorContext actor) {
        return ResponseEntity.ok(productService.getProducts(activeOnly, sportCategory, actor));
    }

    @GetMapping("/shortfalls")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<List<ProductResponse>> getShortfalls(ActorContext actor) {
        return ResponseEntity.ok(productService.getShortfalls(actor));
    }

    @GetMapping("/{productId}")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<ProductResponse> getProduct(@PathVariable UUID productId, ActorContext actor) {
        return ResponseEntity.ok(productService.getProductById(productId, actor));
    }

    @GetMapping("/sku/{skuCode}")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<ProductResponse> getProductBySku(@PathVariable String skuCode, ActorContext actor) {
        return ResponseEntity.ok(productService.getProductBySkuCode(skuCode, actor));
    }

    @PostMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER})
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request,
            ActorContext actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(request, actor));
    }

    @PutMapping("/{productId}")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER})
    public ResponseEntity<ProductResponse> updateProduct(@PathVariable UUID productId,
            @Valid @RequestBody UpdateProductRequest request, ActorContext actor) {
        return ResponseEntity.ok(productService.updateProduct(productId, request, actor));
    }

    @PatchMapping("/{productId}/stock")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER})
    public ResponseEntity<ProductResponse> adjustStock(@PathVariable UUID productId,
            @Valid @RequestBody AdjustStockRequest request, ActorContext actor) {
        return ResponseEntity.ok(productService.adjustStock(productId, request, actor));
    }

    @PatchMapping("/{productId}/deactivate")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER})
    public ResponseEntity<ProductResponse> deactivateProduct(@PathVariable UUID productId, ActorContext actor) {
        return ResponseEntity.ok(productService.deactivateProduct(productId, actor));
    }

    @PatchMapping("/{productId}/reactivate")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER})
    public ResponseEntity<ProductResponse> reactivateProduct(@PathVariable UUID productId, ActorContext actor) {
        return ResponseEntity.ok(productService.reactivateProduct(productId, actor));
    }
}
