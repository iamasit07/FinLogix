package com.finlogix.governance.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Typed HTTP collaborator calling {@code procurement-service} internal decision
 * callback endpoint.
 */
@Component
public class ProcurementClient {

    private static final String SERVICE_NAME = "procurement-service";

    private final RestClient restClient;
    private final RestClientErrorHandler errorHandler;

    public ProcurementClient(@Qualifier("procurementRestClient") RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = Objects.requireNonNull(restClient, "procurementRestClient must not be null");
        this.errorHandler = new RestClientErrorHandler(
                Objects.requireNonNull(objectMapper, "objectMapper must not be null"));
    }

    public InternalOrderDecisionResponse applyDecision(UUID poId, InternalOrderDecisionRequest request) {
        return errorHandler.execute(SERVICE_NAME, () -> restClient.post()
                .uri("/internal/v1/purchase-orders/{poId}/decision", poId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                .body(InternalOrderDecisionResponse.class));
    }
}
