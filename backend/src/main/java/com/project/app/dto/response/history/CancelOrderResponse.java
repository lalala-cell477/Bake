package com.project.app.dto.response.history;

import java.time.OffsetDateTime;

/** API-04: Kết quả hủy đơn. stockRestored = false khi hủy đơn ngày trước (R-16). */
public record CancelOrderResponse(Long orderId, String status, OffsetDateTime cancelledAt, boolean stockRestored) {
}
