package com.finlogix.procurement.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Typed HTTP collaborator calling {@code auth-policy-service} internal
 * endpoints ({@code /internal/v1/**}).
 */
@Component
public class AuthPolicyClient {

    private static final String SERVICE_NAME = "auth-policy-service";

    private final RestClient restClient;
    private final RestClientErrorHandler errorHandler;

    public AuthPolicyClient(@Qualifier("authPolicyRestClient") RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = Objects.requireNonNull(restClient, "authPolicyRestClient must not be null");
        this.errorHandler = new RestClientErrorHandler(
                Objects.requireNonNull(objectMapper, "objectMapper must not be null"));
    }

    public InternalPolicySnapshotDto getPolicy() {
        return errorHandler.execute(SERVICE_NAME, () -> restClient.get()
                .uri("/internal/v1/policy")
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        (req, resp) -> errorHandler.handleError(SERVICE_NAME, req, resp))
                .body(InternalPolicySnapshotDto.class));
    }
}
