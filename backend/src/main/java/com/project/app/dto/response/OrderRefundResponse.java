package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderRefundResponse {

    private Integer refundAmount;
    private String refundMethod;
    private String reason;
    private String reasonNote;
    private OffsetDateTime refundedAt;
}
