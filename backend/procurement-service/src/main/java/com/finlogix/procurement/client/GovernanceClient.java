package com.finlogix.procurement.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalAlertResponse;
import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Typed HTTP collaborator calling {@code governance-service} internal endpoints
 * ({@code /internal/v1/**}).
 */
@Component
public class GovernanceClient {

    private static final String SERVICE_NAME = "governance-service";

    private final RestClient restClient;
    private final RestClientErrorHandler errorHandler;

    public GovernanceClient(@Qualifier("governanceRestClient") RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = Objects.requireNonNull(restClient, "governanceRestClient must not be null");
        this.errorHandler = new RestClientErrorHandler(
                Objects.requireNonNull(objectMapper, "objectMapper must not be null"));
    }

    public InternalApprovalResponse createApproval(InternalCreateApprovalRequest request) {
        return errorHandler.execute(SERVICE_NAME, () -> restClient.post()
                .uri("/internal/v1/approvals")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                .body(InternalApprovalResponse.class));
    }

    public void cancelApprovalsByEntity(InternalCancelApprovalsRequest request) {
        errorHandler.execute(SERVICE_NAME, () -> {
            restClient.post()
                    .uri("/internal/v1/approvals/cancel-by-entity")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError,
                            (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                    .toBodilessEntity();
            return null;
        });
    }

    public InternalAlertResponse createAlert(InternalCreateAlertRequest request) {
        return errorHandler.execute(SERVICE_NAME, () -> restClient.post()
                .uri("/internal/v1/alerts")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                .body(InternalAlertResponse.class));
    }
}
