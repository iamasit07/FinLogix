package com.finlogix.procurement.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalProductBatchRequest;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Typed HTTP collaborator calling {@code inventory-service} internal endpoints
 * ({@code /internal/v1/products/**}).
 */
@Component
public class InventoryClient {

    private static final String SERVICE_NAME = "inventory-service";
    private static final ParameterizedTypeReference<List<InternalProductSummaryDto>> PRODUCT_LIST_TYPE = new ParameterizedTypeReference<>() {
    };

    private final RestClient restClient;
    private final RestClientErrorHandler errorHandler;

    public InventoryClient(@Qualifier("inventoryRestClient") RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = Objects.requireNonNull(restClient, "inventoryRestClient must not be null");
        this.errorHandler = new RestClientErrorHandler(
                Objects.requireNonNull(objectMapper, "objectMapper must not be null"));
    }

    public InternalProductSummaryDto getProduct(UUID productId) {
        return errorHandler.execute(SERVICE_NAME, () -> restClient.get()
                .uri("/internal/v1/products/{productId}", productId)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                .body(InternalProductSummaryDto.class));
    }

    public List<InternalProductSummaryDto> getProductsBatch(List<UUID> productIds) {
        InternalProductBatchRequest payload = new InternalProductBatchRequest(productIds);
        List<InternalProductSummaryDto> result = errorHandler.execute(SERVICE_NAME, () -> restClient.post()
                .uri("/internal/v1/products/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                .body(PRODUCT_LIST_TYPE));
        return result == null ? List.of() : result;
    }

    public List<InternalProductSummaryDto> getShortfalls() {
        List<InternalProductSummaryDto> result = errorHandler.execute(SERVICE_NAME, () -> restClient.get()
                .uri("/internal/v1/products/shortfalls")
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                .body(PRODUCT_LIST_TYPE));
        return result == null ? List.of() : result;
    }

    public InternalStockMutationResponse receiveStock(InternalReceiveStockRequest request) {
        return errorHandler.execute(SERVICE_NAME, () -> restClient.post()
                .uri("/internal/v1/products/receive-stock")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                .body(InternalStockMutationResponse.class));
    }
}
