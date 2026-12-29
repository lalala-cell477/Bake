package com.project.app.service;

import com.project.app.dto.request.history.PaymentRequest;
import com.project.app.dto.response.history.CancelOrderResponse;
import com.project.app.dto.response.history.PaymentResponse;
import com.project.app.dto.response.history.ReceiptResponse;

public interface PaymentService {

    /** API-03: UNPAID -> PAID. Chỉ nhận đơn hôm nay. */
    PaymentResponse pay(Long orderId, PaymentRequest request);

    /** API-04: UNPAID -> CANCELLED. Đơn hôm nay thì hoàn kho bánh, đơn ngày trước thì không. */
    CancelOrderResponse cancel(Long orderId);

    /** API-08: SALE cho đơn PAID / REFUNDED, REFUND chỉ cho đơn REFUNDED. */
    ReceiptResponse getReceipt(Long orderId, ReceiptResponse.Type type);
}
