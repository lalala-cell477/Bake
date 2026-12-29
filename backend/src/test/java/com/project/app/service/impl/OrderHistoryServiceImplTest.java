package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.dto.response.OrderHistoryListResponse;
import com.project.app.entity.Order;
import com.project.app.entity.Refund;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.RefundRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderHistoryServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-15T11:30:00Z"),
            ZONE
    );

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RefundRepository refundRepository;

    private OrderHistoryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new OrderHistoryServiceImpl(orderRepository, refundRepository, FIXED_CLOCK);
    }

    @Test
    @DisplayName("デフォルト日付はサーバー当日(Clock)、デフォルトsize=10、orderNoは4桁ゼロ埋め＆返金額を付与する")
    void getOrderHistory_defaultsToTodayAndFormatsItems() {
        Order unpaidOrder = Order.builder()
                .orderId(1048L)
                .orderDate(TODAY)
                .orderNo(48)
                .diningType("EAT_IN")
                .status("UNPAID")
                .totalQuantity(3)
                .totalAmount(690)
                .paymentMethod(null)
                .orderedAt(LocalDateTime.of(2026, 12, 15, 18, 41))
                .build();

        Order refundedOrder = Order.builder()
                .orderId(1042L)
                .orderDate(TODAY)
                .orderNo(42)
                .diningType("TAKE_OUT")
                .status("REFUNDED")
                .totalQuantity(4)
                .totalAmount(1640)
                .paymentMethod("CASH")
                .orderedAt(LocalDateTime.of(2026, 12, 15, 18, 10))
                .build();

        Refund refund = Refund.builder()
                .refundId(10L)
                .order(refundedOrder)
                .refundAmount(1640)
                .refundMethod("CASH")
                .reason("CUSTOMER")
                .build();

        Page<Order> page = new PageImpl<>(
                List.of(unpaidOrder, refundedOrder),
                PageRequest.of(0, 10),
                2
        );

        when(orderRepository.searchOrderHistory(TODAY, null, null, null, null, PageRequest.of(0, 10)))
                .thenReturn(page);
        when(refundRepository.findAllByOrderOrderIdIn(List.of(1042L)))
                .thenReturn(List.of(refund));
        when(orderRepository.countByOrderDateAndStatus(TODAY, "UNPAID"))
                .thenReturn(2L);

        OrderHistoryListResponse result = service.getOrderHistory(null, null, null, null, null, null, null);

        assertThat(result.getUnpaidCount()).isEqualTo(2L);
        assertThat(result.getPage().getPage()).isEqualTo(1);
        assertThat(result.getPage().getSize()).isEqualTo(10);
        assertThat(result.getPage().getTotalItems()).isEqualTo(2L);
        assertThat(result.getItems()).hasSize(2);
        assertThat(result.getItems().get(0).getOrderNo()).isEqualTo("0048");
        assertThat(result.getItems().get(0).getRefundAmount()).isNull();
        assertThat(result.getItems().get(1).getOrderNo()).isEqualTo("0042");
        assertThat(result.getItems().get(1).getRefundAmount()).isEqualTo(1640);
    }

    @Test
    @DisplayName("orderNo='0042' や '42' を先頭ゼロ除去して整数42で検索する")
    void getOrderHistory_parsesOrderNoWithoutLeadingZeros() {
        Page<Order> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);
        when(orderRepository.searchOrderHistory(TODAY, null, null, null, 42, PageRequest.of(0, 10)))
                .thenReturn(emptyPage);
        when(orderRepository.countByOrderDateAndStatus(TODAY, "UNPAID")).thenReturn(0L);

        service.getOrderHistory(null, null, null, null, "0042", 1, 10);

        verify(orderRepository).searchOrderHistory(TODAY, null, null, null, 42, PageRequest.of(0, 10));
    }

    @Test
    @DisplayName("status・diningType・paymentMethod の複合フィルタを正規化してリポジトリへ渡す")
    void getOrderHistory_passesCombinedFilters() {
        Page<Order> emptyPage = new PageImpl<>(List.of(), PageRequest.of(1, 10), 0);
        when(orderRepository.searchOrderHistory(
                LocalDate.of(2026, 12, 14), "PAID", "TAKE_OUT", "CASH", null, PageRequest.of(1, 10)))
                .thenReturn(emptyPage);
        when(orderRepository.countByOrderDateAndStatus(TODAY, "UNPAID")).thenReturn(1L);

        OrderHistoryListResponse result = service.getOrderHistory(
                "2026-12-14", "paid", "take_out", "cash", null, 2, 10
        );

        assertThat(result.getPage().getPage()).isEqualTo(2);
        verify(orderRepository).searchOrderHistory(
                LocalDate.of(2026, 12, 14), "PAID", "TAKE_OUT", "CASH", null, PageRequest.of(1, 10)
        );
    }

    @Test
    @DisplayName("未来の日付を指定した場合は VALIDATION_ERROR をスローする")
    void getOrderHistory_futureDateThrowsValidationError() {
        assertThatThrownBy(() -> service.getOrderHistory("2026-12-16", null, null, null, null, 1, 10))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    @DisplayName("page < 1 または orderNo が数値以外の場合は VALIDATION_ERROR をスローする")
    void getOrderHistory_invalidParamsThrowValidationError() {
        assertThatThrownBy(() -> service.getOrderHistory(null, null, null, null, "abc", 1, 10))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        assertThatThrownBy(() -> service.getOrderHistory(null, null, null, null, null, 0, 10))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }
}
