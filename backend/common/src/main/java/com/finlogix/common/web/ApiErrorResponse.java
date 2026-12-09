package com.finlogix.common.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Standardized JSON error payload returned by {@link GlobalExceptionHandler}.
 */
public final class ApiErrorResponse {

    private final OffsetDateTime timestamp;
    private final int status;
    private final String errorCode;
    private final String message;
    private final String path;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final Map<String, String> fieldErrors;

    public ApiErrorResponse(OffsetDateTime timestamp, int status, String errorCode, String message, String path,
            Map<String, String> fieldErrors) {
        this.timestamp = timestamp;
        this.status = status;
        this.errorCode = errorCode;
        this.message = message;
        this.path = path;
        this.fieldErrors = fieldErrors == null || fieldErrors.isEmpty() ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    public static ApiErrorResponse of(int status, String errorCode, String message, String path) {
        return new ApiErrorResponse(OffsetDateTime.now(), status, errorCode, message, path, Collections.emptyMap());
    }

    public static ApiErrorResponse of(int status, String errorCode, String message, String path,
            Map<String, String> fieldErrors) {
        return new ApiErrorResponse(OffsetDateTime.now(), status, errorCode, message, path, fieldErrors);
    }

    public OffsetDateTime getTimestamp() {
        return timestamp;
    }

    public int getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getMessage() {
        return message;
    }

    public String getPath() {
        return path;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
