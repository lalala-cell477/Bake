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
public class OrderHistoryItemResponse {

    private Long orderId;
    private String orderNo;
    private OffsetDateTime orderedAt;
    private String diningType;
    private Integer totalQuantity;
    private Integer totalAmount;
    private Integer refundAmount;
    private String paymentMethod;
    private String status;
}
