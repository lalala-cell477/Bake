package com.project.app.dto.response.history;

import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;

/** API-03: Kết quả thanh toán. */
@Getter
@Builder
public class PaymentResponse {

    private final Long orderId;
    private final String orderNo;
    private final String status;
    private final String paymentMethod;
    private final Integer receivedAmount;
    private final Integer changeAmount;
    private final OffsetDateTime paidAt;
}
