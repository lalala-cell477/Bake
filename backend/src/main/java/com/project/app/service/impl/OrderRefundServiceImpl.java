package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.request.history.RefundRequest;
import com.project.app.dto.response.history.OrderConflictResponse;
import com.project.app.dto.response.history.RefundResponse;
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
import com.project.app.service.OrderRefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderRefundServiceImpl implements OrderRefundService {

    private static final String STATUS_PAID = "PAID";
    private static final String STATUS_REFUNDED = "REFUNDED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String REASON_OTHER = "OTHER";
    private static final String PRODUCT_TYPE_BREAD = "BREAD";
    private static final String STOCK_IN_TYPE_REFUND_RESTORE = "REFUND_RESTORE";
    private static final int MAX_REASON_NOTE_LENGTH = 100;

    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final RefundRepository refundRepository;
    private final DailyStockRepository dailyStockRepository;
    private final StockInRepository stockInRepository;
    private final Clock clock;

    @Override
    @Transactional
    public RefundResponse refund(Long orderId, RefundRequest request) {
        String normalizedNote = validateRequest(request);

        // R-08 & R-15: Khóa dòng orders trước khi kiểm tra trạng thái và tồn kho
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("注文が見つかりません。"));

        if (!STATUS_PAID.equals(order.getStatus())) {
            throw new BusinessException(
                    ErrorCode.ORDER_STATUS_CONFLICT,
                    conflictMessage(order.getStatus()),
                    new OrderConflictResponse(order.getOrderId(), order.getStatus())
            );
        }

        // R-10 & R-14: Chỉ hoàn tiền cho đơn PAID trong ngày hôm nay theo giờ server
        OffsetDateTime now = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        LocalDate today = now.toLocalDate();
        if (!today.equals(order.getOrderDate())) {
            throw new BusinessException(
                    ErrorCode.REFUND_NOT_ALLOWED,
                    "当日の注文のみ返金できます。",
                    Map.of("orderId", order.getOrderId(), "orderDate", order.getOrderDate().toString())
            );
        }

        Refund refund = Refund.builder()
                .order(order)
                .refundAmount(order.getTotalAmount())
                .refundMethod(order.getPaymentMethod())
                .reason(request.getReason())
                .reasonNote(normalizedNote)
                .refundedAt(now.toLocalDateTime())
                .build();
        refundRepository.save(refund);

        order.setStatus(STATUS_REFUNDED);

        restoreBreadStocks(order, today);

        return RefundResponse.builder()
                .orderId(order.getOrderId())
                .status(STATUS_REFUNDED)
                .refundAmount(refund.getRefundAmount())
                .refundMethod(refund.getRefundMethod())
                .refundedAt(now)
                .build();
    }

    private String validateRequest(RefundRequest request) {
        List<Map<String, String>> fieldErrors = new ArrayList<>();

        String reason = request.getReason();
        if (reason == null || (!"WRONG_ORDER".equals(reason) && !"CUSTOMER".equals(reason) && !REASON_OTHER.equals(reason))) {
            fieldErrors.add(Map.of("field", "reason", "message", "返金理由を選択してください"));
        }

        String trimmedNote = request.getReasonNote() == null ? null : request.getReasonNote().trim();
        if (trimmedNote != null && trimmedNote.isEmpty()) {
            trimmedNote = null;
        }
        if (REASON_OTHER.equals(reason) && trimmedNote == null) {
            fieldErrors.add(Map.of("field", "reasonNote", "message", "備考を入力してください"));
        } else if (trimmedNote != null && trimmedNote.length() > MAX_REASON_NOTE_LENGTH) {
            fieldErrors.add(Map.of("field", "reasonNote", "message", "備考は100文字以内で入力してください"));
        }

        if (!Boolean.TRUE.equals(request.getConfirmedAtCounter())) {
            fieldErrors.add(Map.of(
                    "field", "confirmedAtCounter",
                    "message", "商品がカウンターにあることを確認してチェックを入れてください"
            ));
        }

        if (!fieldErrors.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    ErrorCode.VALIDATION_ERROR.getDefaultMessage(),
                    Map.of("fieldErrors", fieldErrors)
            );
        }
        return trimmedNote;
    }

    /** R-10 & R-15: Chỉ hoàn kho bánh (BREAD), khóa daily_stocks theo product_id ASC và ghi log stock_ins. */
    private void restoreBreadStocks(Order order, LocalDate today) {
        List<OrderDetail> details = orderDetailRepository.findAllByOrderOrderIdOrderByLineNoAsc(order.getOrderId());
        Map<Integer, Integer> quantityByProductId = new TreeMap<>();
        Map<Integer, Product> productById = new HashMap<>();

        for (OrderDetail detail : details) {
            Product product = detail.getProduct();
            if (product == null || product.getCategory() == null) {
                continue;
            }
            if (!PRODUCT_TYPE_BREAD.equals(product.getCategory().getProductType())) {
                continue;
            }
            Integer productId = product.getProductId();
            quantityByProductId.merge(productId, detail.getQuantity(), Integer::sum);
            productById.putIfAbsent(productId, product);
        }

        if (quantityByProductId.isEmpty()) {
            return;
        }

        Map<Integer, DailyStock> existingStocks = dailyStockRepository
                .findAllForUpdateByDateAndProductIds(today, quantityByProductId.keySet())
                .stream()
                .collect(Collectors.toMap(s -> s.getId().getProductId(), Function.identity()));

        for (Map.Entry<Integer, Integer> entry : quantityByProductId.entrySet()) {
            Integer productId = entry.getKey();
            Integer restoredQty = entry.getValue();
            Product product = productById.get(productId);

            DailyStock stock = existingStocks.get(productId);
            if (stock != null) {
                stock.setQuantity(stock.getQuantity() + restoredQty);
            } else {
                dailyStockRepository.save(DailyStock.builder()
                        .id(new DailyStockId(today, productId))
                        .product(product)
                        .quantity(restoredQty)
                        .build());
            }

            stockInRepository.save(StockIn.builder()
                    .stockDate(today)
                    .product(product)
                    .stockInType(STOCK_IN_TYPE_REFUND_RESTORE)
                    .order(order)
                    .quantity(restoredQty)
                    .build());
        }
    }

    private String conflictMessage(String currentStatus) {
        return switch (currentStatus) {
            case STATUS_REFUNDED -> "この注文はすでに返金済みです。";
            case STATUS_CANCELLED -> "この注文はすでに取消されています。";
            default -> "未会計の注文は返金できません。";
        };
    }
}
