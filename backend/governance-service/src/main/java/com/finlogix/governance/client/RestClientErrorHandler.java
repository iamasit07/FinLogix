package com.finlogix.governance.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.CreditLimitExceededException;
import com.finlogix.common.exceptions.DataAccessException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.FinLogixException;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InsufficientStockException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.exceptions.UnauthorizedException;
import com.finlogix.common.exceptions.ValidationException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClientException;

/**
 * Shared downstream HTTP execution and error translation helper for internal
 * {@code RestClient} collaborators in {@code governance-service}.
 */
final class RestClientErrorHandler {

    private final ObjectMapper objectMapper;

    RestClientErrorHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    <T> T execute(String serviceName, Supplier<T> call) {
        try {
            return call.get();
        } catch (FinLogixException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new DataAccessException("Failed to communicate with " + serviceName + ".", ex);
        }
    }

    void handleError(String serviceName, HttpRequest request, ClientHttpResponse response) throws IOException {
        HttpStatusCode statusCode = response.getStatusCode();
        int status = statusCode.value();
        String rawBody = StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8);

        String errorCode = null;
        String message = null;
        if (rawBody != null && !rawBody.isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(rawBody);
                if (root.hasNonNull("errorCode")) {
                    errorCode = root.get("errorCode").asText();
                }
                if (root.hasNonNull("message")) {
                    message = root.get("message").asText();
                }
            } catch (IOException ignored) {
                message = rawBody.trim();
            }
        }
        if (message == null || message.isBlank()) {
            message = serviceName + " returned HTTP " + status;
        }
        throw mapException(serviceName, status, errorCode, message);
    }

    private static FinLogixException mapException(String serviceName, int status, String errorCode, String message) {
        if (errorCode != null) {
            switch (errorCode) {
                case "UNAUTHORIZED" -> {
                    return new UnauthorizedException(message);
                }
                case "SELF_APPROVAL_FORBIDDEN" -> {
                    return new SelfApprovalForbiddenException(message);
                }
                case "FORBIDDEN" -> {
                    return new ForbiddenException(message);
                }
                case "RESOURCE_NOT_FOUND", "ENDPOINT_NOT_FOUND" -> {
                    return new ResourceNotFoundException(message);
                }
                case "DUPLICATE_RESOURCE" -> {
                    return new DuplicateResourceException(message);
                }
                case "INSUFFICIENT_STOCK" -> {
                    return new InsufficientStockException(message);
                }
                case "INVALID_STATE_TRANSITION", "OPTIMISTIC_LOCK_CONFLICT" -> {
                    return new InvalidStateTransitionException(message);
                }
                case "CREDIT_LIMIT_EXCEEDED" -> {
                    return new CreditLimitExceededException(message);
                }
                case "BUSINESS_RULE_VIOLATION" -> {
                    return new BusinessRuleException(message);
                }
                case "VALIDATION_ERROR" -> {
                    return new ValidationException(message);
                }
                default -> {
                    // Fall through to HTTP status mapping below
                }
            }
        }

        return switch (status) {
            case 400 -> new ValidationException(message);
            case 401 -> new UnauthorizedException(message);
            case 403 -> new ForbiddenException(message);
            case 404 -> new ResourceNotFoundException(message);
            case 409 -> new InvalidStateTransitionException(message);
            case 422 -> new BusinessRuleException(message);
            default -> new DataAccessException(serviceName + " error (" + status + "): " + message);
        };
    }
}
