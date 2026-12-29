package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.config.BakeryProperties;
import com.project.app.dto.request.history.PaymentRequest;
import com.project.app.dto.response.history.CancelOrderResponse;
import com.project.app.dto.response.history.OrderConflictResponse;
import com.project.app.dto.response.history.PaymentResponse;
import com.project.app.dto.response.history.ReceiptResponse;
import com.project.app.entity.DailyStock;
import com.project.app.entity.DailyStockId;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Product;
import com.project.app.entity.Refund;
import com.project.app.repository.DailyStockRepository;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.RefundRepository;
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
    private RefundRepository refundRepository;
    @Mock
    private OrderSequenceService orderSequenceService;

    private PaymentServiceImpl paymentService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(18, 32, 5).atZone(ZONE).toInstant(), ZONE);
        BakeryProperties properties = new BakeryProperties();
        properties.getStore().setName("FRESH BAKERY");
        properties.getStore().setRegistrationNo("T1234567890123");
        paymentService = new PaymentServiceImpl(orderRepository, orderDetailRepository, dailyStockRepository,
                refundRepository, orderSequenceService, properties, clock);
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

    @ParameterizedTest
    @CsvSource({"PAID, CASH, 2000, 360", "PAID, CARD, 1640, 0", "REFUNDED, CASH, 2000, 360"})
    void getReceipt_shouldReturnSaleReceiptFromOrderSnapshot(String status, String method, int received, int change) {
        givenMixedTaxOrder(status, method, received, change);

        ReceiptResponse result = paymentService.getReceipt(ORDER_ID, ReceiptResponse.Type.SALE);

        assertThat(result.getOrderNo()).isEqualTo("0042");
        assertThat(result.getIssuedAt()).isEqualTo(TODAY.atTime(18, 32, 5).atZone(ZONE).toOffsetDateTime());
        assertThat(result.getItems()).containsExactly(
                new ReceiptResponse.Item("メロンパン", 200, 2, 400, 8),
                new ReceiptResponse.Item("クロワッサン", 230, 3, 690, 8),
                new ReceiptResponse.Item("生ビール", 550, 1, 550, 10));
        assertThat(result.getTaxes()).containsExactly(
                new ReceiptResponse.TaxItem(8, 1090, 80), new ReceiptResponse.TaxItem(10, 550, 50));
        assertThat(result.getTotalAmount()).isEqualTo(1640);
        assertThat(result.getPaymentMethod()).isEqualTo(method);
        assertThat(result.getReceivedAmount()).isEqualTo(received);
        assertThat(result.getChangeAmount()).isEqualTo(change);
        assertThat(result.getRefund()).isNull();
        assertThat(result.getStore().name()).isEqualTo("FRESH BAKERY");
        assertThat(result.getStore().registrationNo()).isEqualTo("T1234567890123");
        verifyNoInteractions(refundRepository, dailyStockRepository);
    }

    @Test
    void getReceipt_shouldOmitTaxRateNotInOrder() {
        Order order = givenMixedTaxOrder("PAID", "CASH", 2000, 360);
        order.setTargetAmount8(0);
        order.setTaxAmount8(0);

        assertThat(paymentService.getReceipt(ORDER_ID, ReceiptResponse.Type.SALE).getTaxes())
                .containsExactly(new ReceiptResponse.TaxItem(10, 550, 50));
    }

    @Test
    void getReceipt_shouldReturnRefundReceipt() {
        givenMixedTaxOrder("REFUNDED", "CASH", 2000, 360);
        when(refundRepository.findByOrderOrderId(ORDER_ID)).thenReturn(Optional.of(Refund.builder()
                .refundMethod("CASH").reason("OTHER").reasonNote("商品破損").refundedAt(TODAY.atTime(19, 5)).build()));

        ReceiptResponse result = paymentService.getReceipt(ORDER_ID, ReceiptResponse.Type.REFUND);

        assertThat(result.getIssuedAt()).isEqualTo(TODAY.atTime(19, 5).atZone(ZONE).toOffsetDateTime());
        assertThat(result.getTotalAmount()).isEqualTo(1640);
        assertThat(result.getRefund()).isEqualTo(new ReceiptResponse.RefundInfo("CASH", "OTHER", "商品破損",
                TODAY.atTime(18, 32, 5).atZone(ZONE).toOffsetDateTime()));
    }

    @ParameterizedTest
    @CsvSource({"UNPAID, SALE", "CANCELLED, SALE", "UNPAID, REFUND", "CANCELLED, REFUND", "PAID, REFUND"})
    void getReceipt_shouldReturnNotFoundWhenStatusDoesNotMatchType(String status, ReceiptResponse.Type type) {
        when(orderRepository.findById(ORDER_ID))
                .thenReturn(Optional.of(Order.builder().orderId(ORDER_ID).status(status).build()));

        assertThat(error(() -> paymentService.getReceipt(ORDER_ID, type)).getErrorCode())
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    void getReceipt_shouldReturnNotFoundForUnknownOrder() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.empty());

        assertThat(error(() -> paymentService.getReceipt(ORDER_ID, ReceiptResponse.Type.SALE)).getErrorCode())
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

    /** Đơn trong ảnh design: 2 món thuế 8% và 1 món có cồn 10%, thanh toán lúc 18:32:05. */
    private Order givenMixedTaxOrder(String status, String method, int received, int change) {
        Order order = Order.builder().orderId(ORDER_ID).orderNo(42).orderDate(TODAY).diningType("TAKE_OUT")
                .status(status).totalAmount(1640).targetAmount8(1090).taxAmount8(80).targetAmount10(550)
                .taxAmount10(50).paymentMethod(method).receivedAmount(received).changeAmount(change)
                .paidAt(TODAY.atTime(18, 32, 5)).build();
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));
        when(orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(ORDER_ID)).thenReturn(List.of(
                receiptLine("メロンパン", 200, 2, 8), receiptLine("クロワッサン", 230, 3, 8),
                receiptLine("生ビール", 550, 1, 10)));
        return order;
    }

    private static OrderDetail receiptLine(String name, int unitPrice, int quantity, int taxRate) {
        return OrderDetail.builder().productName(name).unitPrice(unitPrice).quantity(quantity)
                .subtotal(unitPrice * quantity).taxRate(taxRate).build();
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
