package com.project.app.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.Clock;
import java.time.OffsetDateTime;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private final boolean success;
    private final String errorCode;
    private final String message;
    private final T data;
    private final OffsetDateTime timestamp;

    public static <T> ApiResponse<T> ok(T data, Clock clock) {
        return ApiResponse.<T>builder()
                .success(true)
                .message("OK")
                .data(data)
                .timestamp(OffsetDateTime.now(clock))
                .build();
    }

    public static <T> ApiResponse<T> ok(T data, String message, Clock clock) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .timestamp(OffsetDateTime.now(clock))
                .build();
    }

    public static <T> ApiResponse<T> error(String errorCode, String message, T data, Clock clock) {
        return ApiResponse.<T>builder()
                .success(false)
                .errorCode(errorCode)
                .message(message)
                .data(data)
                .timestamp(OffsetDateTime.now(clock))
                .build();
    }
}
