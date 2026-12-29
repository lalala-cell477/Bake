package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.request.history.RefundRequest;
import com.project.app.dto.response.history.OrderConflictResponse;
import com.project.app.dto.response.history.RefundResponse;
import com.project.app.entity.Category;
import com.project.app.entity.DailyStock;
import com.project.app.entity.DailyStockId;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Product;
import com.project.app.entity.Refund;
import com.project.app.entity.StockIn;
import com.project.app.repository.DailyStockRepository;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.RefundRepository;
import com.project.app.repository.StockInRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderRefundServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-29T09:50:00Z"),
            ZoneOffset.ofHours(9)
    );

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderDetailRepository orderDetailRepository;
    @Mock
    private RefundRepository refundRepository;
    @Mock
    private DailyStockRepository dailyStockRepository;
    @Mock
    private StockInRepository stockInRepository;

    private OrderRefundServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new OrderRefundServiceImpl(
                orderRepository,
                orderDetailRepository,
                refundRepository,
                dailyStockRepository,
                stockInRepository,
                FIXED_CLOCK
        );
    }

    @Test
    void refund_paidOrderToday_restoresOnlyBreadStockAndRecordsStockIn() {
        Order order = Order.builder()
                .orderId(1043L)
                .orderDate(TODAY)
                .status("PAID")
                .totalAmount(1470)
                .paymentMethod("CARD")
                .build();

        Category breadCat = Category.builder().categoryId(1).productType("BREAD").build();
        Category drinkCat = Category.builder().categoryId(5).productType("DRINK").build();

        Product bread1 = Product.builder().productId(11).category(breadCat).productName("メロンパン").build();
        Product drink1 = Product.builder().productId(51).category(drinkCat).productName("コーヒー").build();

        OrderDetail line1 = OrderDetail.builder().product(bread1).quantity(2).build();
        OrderDetail line2 = OrderDetail.builder().product(bread1).quantity(1).build();
        OrderDetail line3 = OrderDetail.builder().product(drink1).quantity(2).build();

        DailyStock existingBreadStock = DailyStock.builder()
                .id(new DailyStockId(TODAY, 11))
                .product(bread1)
                .quantity(5)
                .build();

        when(orderRepository.findByIdForUpdate(1043L)).thenReturn(Optional.of(order));
        when(orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(1043L))
                .thenReturn(List.of(line1, line2, line3));
        when(dailyStockRepository.findAllForUpdateByDateAndProductIds(eq(TODAY), any()))
                .thenReturn(List.of(existingBreadStock));

        RefundRequest request = new RefundRequest("OTHER", "  商品破損  ", true);
        RefundResponse response = service.refund(1043L, request);

        assertThat(response.getOrderId()).isEqualTo(1043L);
        assertThat(response.getStatus()).isEqualTo("REFUNDED");
        assertThat(response.getRefundAmount()).isEqualTo(1470);
        assertThat(response.getRefundMethod()).isEqualTo("CARD");
        assertThat(order.getStatus()).isEqualTo("REFUNDED");
        assertThat(existingBreadStock.getQuantity()).isEqualTo(8);

        ArgumentCaptor<Refund> refundCaptor = ArgumentCaptor.forClass(Refund.class);
        verify(refundRepository).save(refundCaptor.capture());
        assertThat(refundCaptor.getValue().getReason()).isEqualTo("OTHER");
        assertThat(refundCaptor.getValue().getReasonNote()).isEqualTo("商品破損");
        assertThat(refundCaptor.getValue().getRefundMethod()).isEqualTo("CARD");

        ArgumentCaptor<StockIn> stockInCaptor = ArgumentCaptor.forClass(StockIn.class);
        verify(stockInRepository).save(stockInCaptor.capture());
        assertThat(stockInCaptor.getValue().getProduct().getProductId()).isEqualTo(11);
        assertThat(stockInCaptor.getValue().getQuantity()).isEqualTo(3);
        assertThat(stockInCaptor.getValue().getStockInType()).isEqualTo("REFUND_RESTORE");
        assertThat(stockInCaptor.getValue().getOrder()).isSameAs(order);
    }

    @Test
    void refund_alreadyRefundedOrUnpaid_throwsOrderStatusConflict() {
        Order refundedOrder = Order.builder()
                .orderId(1044L)
                .orderDate(TODAY)
                .status("REFUNDED")
                .totalAmount(500)
                .paymentMethod("CASH")
                .build();

        when(orderRepository.findByIdForUpdate(1044L)).thenReturn(Optional.of(refundedOrder));

        RefundRequest request = new RefundRequest("CUSTOMER", null, true);

        assertThatThrownBy(() -> service.refund(1044L, request))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATUS_CONFLICT);
                    assertThat(be.getData()).isInstanceOf(OrderConflictResponse.class);
                    OrderConflictResponse data = (OrderConflictResponse) be.getData();
                    assertThat(data.orderId()).isEqualTo(1044L);
                    assertThat(data.currentStatus()).isEqualTo("REFUNDED");
                });

        verify(refundRepository, never()).save(any());
        verify(stockInRepository, never()).save(any());
    }

    @Test
    void refund_previousDayOrder_throwsRefundNotAllowed() {
        Order yesterdayOrder = Order.builder()
                .orderId(1045L)
                .orderDate(TODAY.minusDays(1))
                .status("PAID")
                .totalAmount(800)
                .paymentMethod("CASH")
                .build();

        when(orderRepository.findByIdForUpdate(1045L)).thenReturn(Optional.of(yesterdayOrder));

        RefundRequest request = new RefundRequest("WRONG_ORDER", null, true);

        assertThatThrownBy(() -> service.refund(1045L, request))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.REFUND_NOT_ALLOWED);
                });

        verify(refundRepository, never()).save(any());
    }

    @Test
    void refund_otherReasonWithoutNoteOrUnconfirmedAtCounter_throwsValidationError() {
        RefundRequest missingNote = new RefundRequest("OTHER", "   ", true);
        assertThatThrownBy(() -> service.refund(1046L, missingNote))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));

        RefundRequest notConfirmed = new RefundRequest("CUSTOMER", null, false);
        assertThatThrownBy(() -> service.refund(1046L, notConfirmed))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));

        verify(orderRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void refund_orderNotFound_throwsResourceNotFound() {
        when(orderRepository.findByIdForUpdate(9999L)).thenReturn(Optional.empty());

        RefundRequest request = new RefundRequest("CUSTOMER", null, true);

        assertThatThrownBy(() -> service.refund(9999L, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
