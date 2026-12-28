package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.dto.request.history.PaymentRequest;
import com.project.app.dto.response.history.CancelOrderResponse;
import com.project.app.dto.response.history.OrderConflictResponse;
import com.project.app.dto.response.history.PaymentResponse;
import com.project.app.entity.DailyStock;
import com.project.app.entity.DailyStockId;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Product;
import com.project.app.repository.DailyStockRepository;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.service.OrderSequenceService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final Long ORDER_ID = 1042L;

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderDetailRepository orderDetailRepository;
    @Mock
    private DailyStockRepository dailyStockRepository;
    @Mock
    private OrderSequenceService orderSequenceService;

    private PaymentServiceImpl paymentService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(18, 32, 5).atZone(ZONE).toInstant(), ZONE);
        paymentService = new PaymentServiceImpl(orderRepository, orderDetailRepository, dailyStockRepository,
                orderSequenceService, clock);
        lenient().when(orderSequenceService.formatOrderNo(42)).thenReturn("0042");
    }

    @ParameterizedTest
    @CsvSource({"2000, 530", "1470, 0"})
    void pay_shouldCompleteCashPaymentWithChange(int received, int change) {
        Order order = givenOrder("UNPAID", TODAY);

        PaymentResponse result = paymentService.pay(ORDER_ID, request("CASH", received));

        assertThat(result.getOrderNo()).isEqualTo("0042");
        assertThat(result.getChangeAmount()).isEqualTo(change);
        assertThat(result.getPaidAt()).isEqualTo(TODAY.atTime(18, 32, 5).atZone(ZONE).toOffsetDateTime());
        assertThat(order.getStatus()).isEqualTo("PAID");
        assertThat(order.getPaymentMethod()).isEqualTo("CASH");
        assertThat(order.getReceivedAmount()).isEqualTo(received);
        assertThat(order.getChangeAmount()).isEqualTo(change);
        assertThat(order.getPaidAt()).isEqualTo(TODAY.atTime(18, 32, 5));
        verifyNoInteractions(dailyStockRepository);
    }

    @Test
    void pay_shouldIgnoreReceivedAmountForCard() {
        Order order = givenOrder("UNPAID", TODAY);

        paymentService.pay(ORDER_ID, request("CARD", 1));

        assertThat(order.getStatus()).isEqualTo("PAID");
        assertThat(order.getReceivedAmount()).isEqualTo(1470);
        assertThat(order.getChangeAmount()).isZero();
    }

    @Test
    void pay_shouldRejectInsufficientOrMissingCash() {
        Order order = givenOrder("UNPAID", TODAY);

        assertThat(error(() -> paymentService.pay(ORDER_ID, request("CASH", 1469))).getErrorCode())
                .isEqualTo(ErrorCode.INSUFFICIENT_AMOUNT);
        BusinessException missing = error(() -> paymentService.pay(ORDER_ID, request("CASH", null)));
        assertThat(missing.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
        assertThat(missing.getData()).asInstanceOf(InstanceOfAssertFactories.MAP)
                .containsKey("fieldErrors");
        assertThat(order.getStatus()).isEqualTo("UNPAID");
        assertThat(order.getPaidAt()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PAID", "CANCELLED", "REFUNDED"})
    void payAndCancel_shouldRejectOrderAlreadyProcessed(String status) {
        Order order = givenOrder(status, TODAY);

        for (ThrowingCallable action : List.<ThrowingCallable>of(
                () -> paymentService.pay(ORDER_ID, request("CASH", 2000)),
                () -> paymentService.cancel(ORDER_ID))) {
            BusinessException ex = error(action);
            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATUS_CONFLICT);
            assertThat(ex.getData()).isEqualTo(new OrderConflictResponse(ORDER_ID, status));
        }
        assertThat(order.getStatus()).isEqualTo(status);
        verifyNoInteractions(dailyStockRepository);
    }

    @Test
    void pay_shouldRejectUnpaidOrderOfPreviousDay() {
        Order order = givenOrder("UNPAID", TODAY.minusDays(1));

        BusinessException ex = error(() -> paymentService.pay(ORDER_ID, request("CASH", 2000)));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATUS_CONFLICT);
        assertThat(ex.getData()).isEqualTo(new OrderConflictResponse(ORDER_ID, "UNPAID"));
        assertThat(order.getStatus()).isEqualTo("UNPAID");
    }

    @Test
    void cancel_shouldRestoreBreadStockForTodayOrder() {
        Order order = givenOrder("UNPAID", TODAY);
        DailyStock stock = DailyStock.builder().id(new DailyStockId(TODAY, 1)).quantity(5).build();
        when(orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(ORDER_ID))
                .thenReturn(List.of(detail(1, 2), detail(51, 1), detail(1, 1)));
        when(dailyStockRepository.findAllForUpdateByDateAndProductIds(TODAY, Set.of(1, 51)))
                .thenReturn(List.of(stock));

        CancelOrderResponse result = paymentService.cancel(ORDER_ID);

        assertThat(stock.getQuantity()).isEqualTo(8);
        assertThat(result.stockRestored()).isTrue();
        assertThat(order.getStatus()).isEqualTo("CANCELLED");
        assertThat(order.getCancelType()).isEqualTo("MANUAL");
        assertThat(order.getCancelledAt()).isEqualTo(TODAY.atTime(18, 32, 5));
    }

    @Test
    void cancel_shouldNotRestoreStockForPreviousDayOrder() {
        Order order = givenOrder("UNPAID", TODAY.minusDays(1));

        CancelOrderResponse result = paymentService.cancel(ORDER_ID);

        assertThat(result.stockRestored()).isFalse();
        assertThat(order.getStatus()).isEqualTo("CANCELLED");
        assertThat(order.getCancelType()).isEqualTo("MANUAL");
        verifyNoInteractions(orderDetailRepository, dailyStockRepository);
    }

    @Test
    void payAndCancel_shouldReturnNotFoundForUnknownOrder() {
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.empty());

        assertThat(error(() -> paymentService.pay(ORDER_ID, request("CARD", null))).getErrorCode())
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        assertThat(error(() -> paymentService.cancel(ORDER_ID)).getErrorCode())
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    void paymentRequest_shouldValidateInput() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            Map.of(request("CASH", 9_999_999), 0, request("CARD", null), 0, request("CASH", 10_000_000), 1,
                            request("CASH", -1), 1, request("QR", 2000), 1, request(null, 2000), 1)
                    .forEach((request, errors) -> assertThat(validator.validate(request)).hasSize(errors));
        }
    }

    private Order givenOrder(String status, LocalDate orderDate) {
        Order order = Order.builder().orderId(ORDER_ID).orderNo(42).orderDate(orderDate).status(status)
                .totalAmount(1470).build();
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        return order;
    }

    private static BusinessException error(ThrowingCallable action) {
        return catchThrowableOfType(action, BusinessException.class);
    }

    private static PaymentRequest request(String method, Integer receivedAmount) {
        PaymentRequest request = new PaymentRequest();
        request.setPaymentMethod(method);
        request.setReceivedAmount(receivedAmount);
        return request;
    }

    private static OrderDetail detail(int productId, int quantity) {
        return OrderDetail.builder().product(Product.builder().productId(productId).build()).quantity(quantity).build();
    }
}
