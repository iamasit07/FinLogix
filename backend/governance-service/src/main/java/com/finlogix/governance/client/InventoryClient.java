package com.finlogix.governance.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Typed HTTP collaborator calling {@code inventory-service} internal product
 * lookup and repricing endpoints.
 */
@Component
public class InventoryClient {

    private static final String SERVICE_NAME = "inventory-service";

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

    public InternalProductSummaryDto updateSellingPrice(UUID productId, InternalUpdateSellingPriceRequest request) {
        return errorHandler.execute(SERVICE_NAME, () -> restClient.patch()
                .uri("/internal/v1/products/{productId}/selling-price", productId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                .body(InternalProductSummaryDto.class));
    }
}
