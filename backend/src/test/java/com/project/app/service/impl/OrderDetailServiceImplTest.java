package com.project.app.service.impl;

import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.OrderDetailResponse;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Refund;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.RefundRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderDetailServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final LocalDate YESTERDAY = LocalDate.of(2026, 12, 14);

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderDetailRepository orderDetailRepository;

    @Mock
    private RefundRepository refundRepository;

    private OrderDetailServiceImpl service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-15T09:30:00Z"), ZONE);
        service = new OrderDetailServiceImpl(orderRepository, orderDetailRepository, refundRepository, fixedClock);
    }

    @Test
    void getOrderDetail_paidToday_returnsDetailsTaxesAndCanRefundTrue() {
        Order order = Order.builder()
                .orderId(1043L)
                .orderDate(TODAY)
                .orderNo(43)
                .diningType("TAKE_OUT")
                .status("PAID")
                .totalQuantity(6)
                .totalAmount(1470)
                .targetAmount8(1470)
                .taxAmount8(108)
                .targetAmount10(0)
                .taxAmount10(0)
                .paymentMethod("CASH")
                .receivedAmount(2000)
                .changeAmount(530)
                .orderedAt(LocalDateTime.of(2026, 12, 15, 18, 28))
                .paidAt(LocalDateTime.of(2026, 12, 15, 18, 30))
                .build();

        OrderDetail item1 = OrderDetail.builder()
                .lineNo(1)
                .productName("メロンパン")
                .unitPrice(200)
                .quantity(2)
                .subtotal(400)
                .taxRate(8)
                .note(null)
                .build();
        OrderDetail item2 = OrderDetail.builder()
                .lineNo(2)
                .productName("クロワッサン")
                .unitPrice(230)
                .quantity(3)
                .subtotal(690)
                .taxRate(8)
                .note("温めてください")
                .build();

        when(orderRepository.findById(1043L)).thenReturn(Optional.of(order));
        when(orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(1043L)).thenReturn(List.of(item1, item2));
        when(refundRepository.findByOrderOrderId(1043L)).thenReturn(Optional.empty());

        OrderDetailResponse response = service.getOrderDetail(1043L);

        assertThat(response.getOrderId()).isEqualTo(1043L);
        assertThat(response.getOrderNo()).isEqualTo("0043");
        assertThat(response.getStatus()).isEqualTo("PAID");
        assertThat(response.getReceivedAmount()).isEqualTo(2000);
        assertThat(response.getChangeAmount()).isEqualTo(530);
        assertThat(response.getTaxes()).hasSize(1);
        assertThat(response.getTaxes().get(0).getRate()).isEqualTo(8);
        assertThat(response.getTaxes().get(0).getTarget()).isEqualTo(1470);
        assertThat(response.getTaxes().get(0).getTax()).isEqualTo(108);
        assertThat(response.getItems()).hasSize(2);
        assertThat(response.getItems().get(1).getNote()).isEqualTo("温めてください");
        assertThat(response.isCanRefund()).isTrue();
        assertThat(response.isCanCancel()).isFalse();
        assertThat(response.isCanPay()).isFalse();
        assertThat(response.getRefund()).isNull();
    }

    @Test
    void getOrderDetail_paidYesterday_returnsCanRefundFalse() {
        Order order = Order.builder()
                .orderId(1001L)
                .orderDate(YESTERDAY)
                .orderNo(1)
                .diningType("EAT_IN")
                .status("PAID")
                .totalQuantity(2)
                .totalAmount(1000)
                .targetAmount8(0)
                .taxAmount8(0)
                .targetAmount10(1000)
                .taxAmount10(90)
                .paymentMethod("CARD")
                .receivedAmount(1000)
                .changeAmount(0)
                .orderedAt(LocalDateTime.of(2026, 12, 14, 15, 0))
                .paidAt(LocalDateTime.of(2026, 12, 14, 15, 2))
                .build();

        when(orderRepository.findById(1001L)).thenReturn(Optional.of(order));
        when(orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(1001L)).thenReturn(List.of());
        when(refundRepository.findByOrderOrderId(1001L)).thenReturn(Optional.empty());

        OrderDetailResponse response = service.getOrderDetail(1001L);

        assertThat(response.isCanRefund()).isFalse();
        assertThat(response.isCanCancel()).isFalse();
        assertThat(response.isCanPay()).isFalse();
    }

    @Test
    void getOrderDetail_unpaidYesterday_returnsCanPayFalseAndCanCancelTrue() {
        Order order = Order.builder()
                .orderId(1002L)
                .orderDate(YESTERDAY)
                .orderNo(2)
                .diningType("TAKE_OUT")
                .status("UNPAID")
                .totalQuantity(1)
                .totalAmount(210)
                .targetAmount8(210)
                .taxAmount8(15)
                .targetAmount10(0)
                .taxAmount10(0)
                .orderedAt(LocalDateTime.of(2026, 12, 14, 19, 0))
                .build();

        when(orderRepository.findById(1002L)).thenReturn(Optional.of(order));
        when(orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(1002L)).thenReturn(List.of());
        when(refundRepository.findByOrderOrderId(1002L)).thenReturn(Optional.empty());

        OrderDetailResponse response = service.getOrderDetail(1002L);

        assertThat(response.isCanPay()).isFalse();
        assertThat(response.isCanCancel()).isTrue();
        assertThat(response.isCanRefund()).isFalse();
    }

    @Test
    void getOrderDetail_refunded_returnsRefundInfoAndAllActionFlagsFalse() {
        Order order = Order.builder()
                .orderId(1040L)
                .orderDate(TODAY)
                .orderNo(40)
                .diningType("TAKE_OUT")
                .status("REFUNDED")
                .totalQuantity(3)
                .totalAmount(1640)
                .targetAmount8(1090)
                .taxAmount8(80)
                .targetAmount10(550)
                .taxAmount10(50)
                .paymentMethod("CASH")
                .receivedAmount(2000)
                .changeAmount(360)
                .orderedAt(LocalDateTime.of(2026, 12, 15, 17, 10))
                .paidAt(LocalDateTime.of(2026, 12, 15, 17, 12))
                .build();

        Refund refund = Refund.builder()
                .refundId(1L)
                .order(order)
                .refundAmount(1640)
                .refundMethod("CASH")
                .reason("OTHER")
                .reasonNote("商品破損")
                .refundedAt(LocalDateTime.of(2026, 12, 15, 17, 30))
                .build();

        when(orderRepository.findById(1040L)).thenReturn(Optional.of(order));
        when(orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(1040L)).thenReturn(List.of());
        when(refundRepository.findByOrderOrderId(1040L)).thenReturn(Optional.of(refund));

        OrderDetailResponse response = service.getOrderDetail(1040L);

        assertThat(response.getTaxes()).hasSize(2);
        assertThat(response.getRefund()).isNotNull();
        assertThat(response.getRefund().getReason()).isEqualTo("OTHER");
        assertThat(response.getRefund().getReasonNote()).isEqualTo("商品破損");
        assertThat(response.getRefund().getRefundAmount()).isEqualTo(1640);
        assertThat(response.isCanPay()).isFalse();
        assertThat(response.isCanCancel()).isFalse();
        assertThat(response.isCanRefund()).isFalse();
    }

    @Test
    void getOrderDetail_notFound_throwsResourceNotFoundException() {
        when(orderRepository.findById(9999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOrderDetail(9999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
