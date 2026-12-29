package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDetailResponse {

    private Long orderId;
    private String orderNo;
    private LocalDate orderDate;
    private String status;
    private String diningType;
    private OffsetDateTime orderedAt;
    private OffsetDateTime paidAt;
    private OffsetDateTime cancelledAt;
    private String paymentMethod;
    private Integer receivedAmount;
    private Integer changeAmount;
    private Integer totalQuantity;
    private Integer totalAmount;
    private List<OrderTaxSummaryResponse> taxes;
    private List<OrderDetailItemResponse> items;
    private OrderRefundResponse refund;
    private boolean canRefund;
    private boolean canCancel;
    private boolean canPay;
}
