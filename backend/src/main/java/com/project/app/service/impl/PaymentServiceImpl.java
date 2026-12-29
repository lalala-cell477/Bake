package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.common.util.TaxCalculationHelper;
import com.project.app.config.BakeryProperties;
import com.project.app.dto.request.history.PaymentRequest;
import com.project.app.dto.response.history.CancelOrderResponse;
import com.project.app.dto.response.history.OrderConflictResponse;
import com.project.app.dto.response.history.PaymentResponse;
import com.project.app.dto.response.history.ReceiptResponse;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Refund;
import com.project.app.repository.DailyStockRepository;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.RefundRepository;
import com.project.app.service.OrderSequenceService;
import com.project.app.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentServiceImpl implements PaymentService {

    private static final String STATUS_UNPAID = "UNPAID";
    private static final String STATUS_PAID = "PAID";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String STATUS_REFUNDED = "REFUNDED";
    private static final String CANCEL_TYPE_MANUAL = "MANUAL";
    private static final String METHOD_CASH = "CASH";

    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final DailyStockRepository dailyStockRepository;
    private final RefundRepository refundRepository;
    private final OrderSequenceService orderSequenceService;
    private final BakeryProperties bakeryProperties;
    private final Clock clock;

    @Override
    @Transactional
    public PaymentResponse pay(Long orderId, PaymentRequest request) {
        Order order = findUnpaidOrderForUpdate(orderId);
        // Lấy giờ sau khi đã khóa đơn: chờ khóa qua nửa đêm thì đơn đã thành đơn ngày trước
        OffsetDateTime now = currentTime();
        if (!now.toLocalDate().equals(order.getOrderDate())) {
            throw conflict(order, "前日以前の注文は会計できません。"); // R-16
        }

        int receivedAmount = resolveReceivedAmount(request, order.getTotalAmount());
        order.setStatus(STATUS_PAID);
        order.setPaymentMethod(request.getPaymentMethod());
        order.setReceivedAmount(receivedAmount);
        order.setChangeAmount(receivedAmount - order.getTotalAmount());
        order.setPaidAt(now.toLocalDateTime());

        return PaymentResponse.builder()
                .orderId(orderId)
                .orderNo(orderSequenceService.formatOrderNo(order.getOrderNo()))
                .status(order.getStatus())
                .paymentMethod(order.getPaymentMethod())
                .receivedAmount(order.getReceivedAmount())
                .changeAmount(order.getChangeAmount())
                .paidAt(now)
                .build();
    }

    @Override
    @Transactional
    public CancelOrderResponse cancel(Long orderId) {
        Order order = findUnpaidOrderForUpdate(orderId);
        OffsetDateTime now = currentTime();
        order.setStatus(STATUS_CANCELLED);
        order.setCancelType(CANCEL_TYPE_MANUAL);
        order.setCancelledAt(now.toLocalDateTime());

        boolean isTodayOrder = now.toLocalDate().equals(order.getOrderDate());
        if (isTodayOrder) {
            restoreStocks(orderId, order.getOrderDate()); // R-09
        }
        return new CancelOrderResponse(orderId, order.getStatus(), now, isTodayOrder);
    }

    @Override
    public ReceiptResponse getReceipt(Long orderId, ReceiptResponse.Type type) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("注文が見つかりません。"));
        boolean isRefund = type == ReceiptResponse.Type.REFUND;
        boolean isRefunded = STATUS_REFUNDED.equals(order.getStatus());
        if (!isRefunded && (isRefund || !STATUS_PAID.equals(order.getStatus()))) {
            throw receiptNotFound();
        }
        Refund refund = isRefund
                ? refundRepository.findByOrderOrderId(orderId).orElseThrow(this::receiptNotFound)
                : null;

        BakeryProperties.Store store = bakeryProperties.getStore();
        return ReceiptResponse.builder()
                .type(type)
                .orderId(orderId)
                .orderNo(orderSequenceService.formatOrderNo(order.getOrderNo()))
                .issuedAt(toServerTime(isRefund ? refund.getRefundedAt() : order.getPaidAt()))
                .diningType(order.getDiningType())
                .items(orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(orderId).stream()
                        .map(detail -> new ReceiptResponse.Item(detail.getProductName(), detail.getUnitPrice(),
                                detail.getQuantity(), detail.getSubtotal(), detail.getTaxRate()))
                        .toList())
                .totalAmount(order.getTotalAmount())
                .taxes(Stream.of(
                                new ReceiptResponse.TaxItem(TaxCalculationHelper.TAX_RATE_8,
                                        order.getTargetAmount8(), order.getTaxAmount8()),
                                new ReceiptResponse.TaxItem(TaxCalculationHelper.TAX_RATE_10,
                                        order.getTargetAmount10(), order.getTaxAmount10()))
                        .filter(tax -> tax.target() > 0)
                        .toList())
                .paymentMethod(order.getPaymentMethod())
                .receivedAmount(order.getReceivedAmount())
                .changeAmount(order.getChangeAmount())
                .refund(isRefund
                        ? new ReceiptResponse.RefundInfo(refund.getRefundMethod(), refund.getReason(),
                                refund.getReasonNote(), toServerTime(order.getPaidAt()))
                        : null)
                .store(new ReceiptResponse.Store(store.getName(), store.getAddress(), store.getTel(),
                        store.getRegistrationNo()))
                .build();
    }

    /** R-08: Khóa đơn trước rồi mới kiểm tra trạng thái. */
    private Order findUnpaidOrderForUpdate(Long orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("注文が見つかりません。"));
        if (!STATUS_UNPAID.equals(order.getStatus())) {
            throw conflict(order, switch (order.getStatus()) {
                case STATUS_PAID -> "この注文はすでに会計済みです。";
                case STATUS_CANCELLED -> "この注文はすでに取消されています。";
                default -> "この注文はすでに返金済みです。";
            });
        }
        return order;
    }

    private int resolveReceivedAmount(PaymentRequest request, int totalAmount) {
        if (!METHOD_CASH.equals(request.getPaymentMethod())) {
            return totalAmount;
        }
        Integer receivedAmount = request.getReceivedAmount();
        if (receivedAmount == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.getDefaultMessage(),
                    Map.of("fieldErrors", List.of(
                            Map.of("field", "receivedAmount", "message", "お預かり金額を入力してください。"))));
        }
        if (receivedAmount < totalAmount) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_AMOUNT);
        }
        return receivedAmount;
    }

    /** Khóa tồn kho theo product_id tăng dần (R-15). Đồ uống không có dòng tồn nên tự được bỏ qua. */
    private void restoreStocks(Long orderId, LocalDate stockDate) {
        Map<Integer, Integer> quantityByProduct = orderDetailRepository
                .findAllByOrderOrderIdOrderByLineNoAsc(orderId).stream()
                .collect(Collectors.groupingBy(detail -> detail.getProduct().getProductId(),
                        Collectors.summingInt(OrderDetail::getQuantity)));
        dailyStockRepository.findAllForUpdateByDateAndProductIds(stockDate, quantityByProduct.keySet())
                .forEach(stock -> stock.setQuantity(
                        stock.getQuantity() + quantityByProduct.get(stock.getId().getProductId())));
    }

    private BusinessException conflict(Order order, String message) {
        return new BusinessException(ErrorCode.ORDER_STATUS_CONFLICT, message,
                new OrderConflictResponse(order.getOrderId(), order.getStatus()));
    }

    private ResourceNotFoundException receiptNotFound() {
        return new ResourceNotFoundException("領収書が見つかりません。");
    }

    private OffsetDateTime toServerTime(LocalDateTime dateTime) {
        return dateTime.atZone(clock.getZone()).toOffsetDateTime();
    }

    private OffsetDateTime currentTime() {
        return OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
