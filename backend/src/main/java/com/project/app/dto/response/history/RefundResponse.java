package com.project.app.dto.response.history;

import lombok.Builder;
import lombok.Value;

import java.time.OffsetDateTime;

@Value
@Builder
public class RefundResponse {
    Long orderId;
    String status;
    Integer refundAmount;
    String refundMethod;
    OffsetDateTime refundedAt;
}
