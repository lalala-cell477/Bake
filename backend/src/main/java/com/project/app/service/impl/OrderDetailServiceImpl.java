package com.project.app.service.impl;

import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.OrderDetailItemResponse;
import com.project.app.dto.response.OrderDetailResponse;
import com.project.app.dto.response.OrderRefundResponse;
import com.project.app.dto.response.OrderTaxSummaryResponse;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Refund;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.RefundRepository;
import com.project.app.service.OrderDetailService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderDetailServiceImpl implements OrderDetailService {

    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final RefundRepository refundRepository;
    private final Clock clock;

    @Override
    public OrderDetailResponse getOrderDetail(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("注文が見つかりません。"));

        List<OrderDetail> details = orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(orderId);
        ZoneId zoneId = clock.getZone();
        LocalDate today = LocalDate.now(clock);

        OrderRefundResponse refundResponse = refundRepository.findByOrderOrderId(orderId)
                .map(refund -> toRefundResponse(refund, zoneId))
                .orElse(null);

        boolean isToday = today.equals(order.getOrderDate());
        boolean isUnpaid = "UNPAID".equals(order.getStatus());
        boolean isPaid = "PAID".equals(order.getStatus());

        return OrderDetailResponse.builder()
                .orderId(order.getOrderId())
                .orderNo(String.format("%04d", order.getOrderNo()))
                .orderDate(order.getOrderDate())
                .status(order.getStatus())
                .diningType(order.getDiningType())
                .orderedAt(toOffsetDateTime(order.getOrderedAt(), zoneId))
                .paidAt(toOffsetDateTime(order.getPaidAt(), zoneId))
                .cancelledAt(toOffsetDateTime(order.getCancelledAt(), zoneId))
                .paymentMethod(order.getPaymentMethod())
                .receivedAmount(order.getReceivedAmount())
                .changeAmount(order.getChangeAmount())
                .totalQuantity(order.getTotalQuantity())
                .totalAmount(order.getTotalAmount())
                .taxes(buildTaxes(order))
                .items(details.stream().map(this::toItemResponse).toList())
                .refund(refundResponse)
                .canPay(isUnpaid && isToday)
                .canCancel(isUnpaid)
                .canRefund(isPaid && isToday)
                .build();
    }

    private List<OrderTaxSummaryResponse> buildTaxes(Order order) {
        List<OrderTaxSummaryResponse> taxes = new ArrayList<>();
        if (order.getTargetAmount8() != null && order.getTargetAmount8() > 0) {
            taxes.add(OrderTaxSummaryResponse.builder()
                    .rate(8)
                    .target(order.getTargetAmount8())
                    .tax(order.getTaxAmount8())
                    .build());
        }
        if (order.getTargetAmount10() != null && order.getTargetAmount10() > 0) {
            taxes.add(OrderTaxSummaryResponse.builder()
                    .rate(10)
                    .target(order.getTargetAmount10())
                    .tax(order.getTaxAmount10())
                    .build());
        }
        return taxes;
    }

    private OrderDetailItemResponse toItemResponse(OrderDetail detail) {
        return OrderDetailItemResponse.builder()
                .productName(detail.getProductName())
                .unitPrice(detail.getUnitPrice())
                .quantity(detail.getQuantity())
                .taxRate(detail.getTaxRate())
                .amount(detail.getSubtotal())
                .note(detail.getNote())
                .build();
    }

    private OrderRefundResponse toRefundResponse(Refund refund, ZoneId zoneId) {
        return OrderRefundResponse.builder()
                .refundAmount(refund.getRefundAmount())
                .refundMethod(refund.getRefundMethod())
                .reason(refund.getReason())
                .reasonNote(refund.getReasonNote())
                .refundedAt(toOffsetDateTime(refund.getRefundedAt(), zoneId))
                .build();
    }

    private OffsetDateTime toOffsetDateTime(LocalDateTime dateTime, ZoneId zoneId) {
        if (dateTime == null) {
            return null;
        }
        return dateTime.atZone(zoneId).toOffsetDateTime();
    }
}
