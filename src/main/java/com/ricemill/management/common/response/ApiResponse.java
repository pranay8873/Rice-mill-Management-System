package com.ricemill.management.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Standard response envelope used by every REST endpoint so that clients always receive the
 * same top-level shape: {@code timestamp}, {@code status}, {@code message}, {@code data} and
 * {@code errors}.
 *
 * @param <T> type of the payload returned in {@code data}
 */
@Getter
@JsonInclude(JsonInclude.Include.ALWAYS)
public class ApiResponse<T> {

    private final LocalDateTime timestamp;
    private final int status;
    private final String message;
    private final T data;
    private final Map<String, String> errors;

    private ApiResponse(int status, String message, T data, Map<String, String> errors) {
        this.timestamp = LocalDateTime.now();
        this.status = status;
        this.message = message;
        this.data = data;
        this.errors = errors;
    }

    public static <T> ApiResponse<T> success(HttpStatus status, String message, T data) {
        return new ApiResponse<>(status.value(), message, data, null);
    }

    public static <T> ApiResponse<T> failure(HttpStatus status, String message,
                                             Map<String, String> errors) {
        return new ApiResponse<>(status.value(), message, null, errors);
    }
}
