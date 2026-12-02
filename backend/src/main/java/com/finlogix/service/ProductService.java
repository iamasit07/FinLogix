package com.finlogix.service;

import com.finlogix.dto.AdjustStockRequest;
import com.finlogix.dto.CreateProductRequest;
import com.finlogix.dto.ProductResponse;
import com.finlogix.dto.UpdateProductRequest;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for single-shop product catalog and stock operations.
 */
public interface ProductService {

    ProductResponse createProduct(CreateProductRequest request, UUID actingUserId);

    ProductResponse updateProduct(UUID productId, UpdateProductRequest request, UUID actingUserId);

    ProductResponse adjustStock(UUID productId, AdjustStockRequest request, UUID actingUserId);

    ProductResponse deactivateProduct(UUID productId, UUID actingUserId);

    ProductResponse reactivateProduct(UUID productId, UUID actingUserId);

    ProductResponse getProductById(UUID productId);

    ProductResponse getProductBySkuCode(String skuCode);

    List<ProductResponse> getProducts(boolean activeOnly, String sportCategory);

    List<ProductResponse> getLowStockProducts();
}
