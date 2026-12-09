package com.finlogix.inventory.service;

import com.finlogix.common.dto.internal.InternalDeductStockRequest;
import com.finlogix.common.dto.internal.InternalProductBatchRequest;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.common.security.ActorContext;
import com.finlogix.inventory.dto.AdjustStockRequest;
import com.finlogix.inventory.dto.CreateProductRequest;
import com.finlogix.inventory.dto.ProductResponse;
import com.finlogix.inventory.dto.UpdateProductRequest;
import java.util.List;
import java.util.UUID;

/**
 * Single-shop product catalog, stock ledger, and internal stock-mutation
 * operations.
 */
public interface ProductService {

    ProductResponse createProduct(CreateProductRequest request, ActorContext actor);

    ProductResponse updateProduct(UUID productId, UpdateProductRequest request, ActorContext actor);

    ProductResponse adjustStock(UUID productId, AdjustStockRequest request, ActorContext actor);

    ProductResponse deactivateProduct(UUID productId, ActorContext actor);

    ProductResponse reactivateProduct(UUID productId, ActorContext actor);

    ProductResponse getProductById(UUID productId, ActorContext actor);

    ProductResponse getProductBySkuCode(String skuCode, ActorContext actor);

    List<ProductResponse> getProducts(boolean activeOnly, String sportCategory, ActorContext actor);

    List<ProductResponse> getShortfalls(ActorContext actor);

    InternalProductSummaryDto getInternalProduct(UUID productId);

    List<InternalProductSummaryDto> getInternalProductsBatch(InternalProductBatchRequest request);

    List<InternalProductSummaryDto> getInternalShortfalls();

    InternalStockMutationResponse receiveStock(InternalReceiveStockRequest request);

    InternalStockMutationResponse deductStock(InternalDeductStockRequest request);

    InternalProductSummaryDto updateSellingPrice(UUID productId, InternalUpdateSellingPriceRequest request);
}
