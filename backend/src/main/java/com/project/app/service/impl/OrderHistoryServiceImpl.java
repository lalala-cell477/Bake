package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.response.PageMeta;
import com.project.app.dto.response.OrderHistoryItemResponse;
import com.project.app.dto.response.OrderHistoryListResponse;
import com.project.app.entity.Order;
import com.project.app.entity.Refund;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.RefundRepository;
import com.project.app.service.OrderHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderHistoryServiceImpl implements OrderHistoryService {

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    private static final Set<String> VALID_STATUSES = Set.of("UNPAID", "PAID", "CANCELLED", "REFUNDED");
    private static final Set<String> VALID_DINING_TYPES = Set.of("EAT_IN", "TAKE_OUT");
    private static final Set<String> VALID_PAYMENT_METHODS = Set.of("CASH", "CARD");

    private final OrderRepository orderRepository;
    private final RefundRepository refundRepository;
    private final Clock clock;

    @Override
    public OrderHistoryListResponse getOrderHistory(
            String date,
            String status,
            String diningType,
            String paymentMethod,
            String orderNo,
            Integer page,
            Integer size
    ) {
        LocalDate today = LocalDate.now(clock);
        LocalDate targetDate = parseAndValidateDate(date, today);
        String normalizedStatus = normalizeEnum(status, VALID_STATUSES, "status");
        String normalizedDiningType = normalizeEnum(diningType, VALID_DINING_TYPES, "diningType");
        String normalizedPaymentMethod = normalizeEnum(paymentMethod, VALID_PAYMENT_METHODS, "paymentMethod");
        Integer parsedOrderNo = parseAndValidateOrderNo(orderNo);

        int pageNumber = page != null ? page : DEFAULT_PAGE;
        int pageSize = size != null ? size : DEFAULT_SIZE;
        if (pageNumber < 1) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "pageは1以上を指定してください。");
        }
        if (pageSize < 1 || pageSize > MAX_SIZE) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sizeは1〜100の範囲で指定してください。");
        }

        Page<Order> orderPage = orderRepository.searchOrderHistory(
                targetDate,
                normalizedStatus,
                normalizedDiningType,
                normalizedPaymentMethod,
                parsedOrderNo,
                PageRequest.of(pageNumber - 1, pageSize)
        );

        List<Order> orders = orderPage.getContent();
        Map<Long, Integer> refundAmountMap = loadRefundAmountMap(orders);
        ZoneId zoneId = clock.getZone();

        List<OrderHistoryItemResponse> items = orders.stream()
                .map(order -> toItemResponse(order, refundAmountMap.get(order.getOrderId()), zoneId))
                .toList();

        long unpaidCount = orderRepository.countByOrderDateAndStatus(today, "UNPAID");

        PageMeta pageMeta = PageMeta.builder()
                .page(pageNumber)
                .size(pageSize)
                .totalItems(orderPage.getTotalElements())
                .totalPages(orderPage.getTotalPages())
                .build();

        return OrderHistoryListResponse.builder()
                .items(items)
                .unpaidCount(unpaidCount)
                .page(pageMeta)
                .build();
    }

    private LocalDate parseAndValidateDate(String date, LocalDate today) {
        if (date == null || date.isBlank()) {
            return today;
        }
        LocalDate parsed;
        try {
            parsed = LocalDate.parse(date.trim());
        } catch (DateTimeParseException ex) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "日付の形式が正しくありません（YYYY-MM-DD）。");
        }
        if (parsed.isAfter(today)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "未来の日付は指定できません。");
        }
        return parsed;
    }

    private String normalizeEnum(String value, Set<String> allowed, String fieldName) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!allowed.contains(normalized)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, fieldName + "の値が不正です。");
        }
        return normalized;
    }

    private Integer parseAndValidateOrderNo(String orderNo) {
        if (orderNo == null || orderNo.isBlank()) {
            return null;
        }
        String trimmed = orderNo.trim();
        if (!trimmed.matches("\\d+")) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "注文No.は数値で入力してください。");
        }
        try {
            int parsed = Integer.parseInt(trimmed);
            if (parsed < 1) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "注文No.は1以上を入力してください。");
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "注文No.の値が不正です。");
        }
    }

    private Map<Long, Integer> loadRefundAmountMap(List<Order> orders) {
        List<Long> refundedOrderIds = orders.stream()
                .filter(order -> "REFUNDED".equals(order.getStatus()))
                .map(Order::getOrderId)
                .toList();
        if (refundedOrderIds.isEmpty()) {
            return Map.of();
        }
        return refundRepository.findAllByOrderOrderIdIn(refundedOrderIds).stream()
                .collect(Collectors.toMap(
                        refund -> refund.getOrder().getOrderId(),
                        Refund::getRefundAmount,
                        (existing, replacement) -> existing
                ));
    }

    private OrderHistoryItemResponse toItemResponse(Order order, Integer refundAmount, ZoneId zoneId) {
        OffsetDateTime orderedAt = order.getOrderedAt() != null
                ? order.getOrderedAt().atZone(zoneId).toOffsetDateTime()
                : null;
        return OrderHistoryItemResponse.builder()
                .orderId(order.getOrderId())
                .orderNo(String.format("%04d", order.getOrderNo()))
                .orderedAt(orderedAt)
                .diningType(order.getDiningType())
                .totalQuantity(order.getTotalQuantity())
                .totalAmount(order.getTotalAmount())
                .refundAmount(refundAmount)
                .paymentMethod(order.getPaymentMethod())
                .status(order.getStatus())
                .build();
    }
}
