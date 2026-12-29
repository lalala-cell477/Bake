package com.project.app.dto.response.history;

/** data của lỗi ORDER_STATUS_CONFLICT (R-17). */
public record OrderConflictResponse(Long orderId, String currentStatus) {
}
