package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.request.history.PaymentRequest;
import com.project.app.dto.request.history.RefundRequest;
import com.project.app.dto.response.history.CancelOrderResponse;
import com.project.app.dto.response.history.PaymentResponse;
import com.project.app.dto.response.history.RefundResponse;
import com.project.app.service.OrderRefundService;
import com.project.app.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

/** POP-03 会計: API-03. DLG-02 注文取消: API-04. POP-06 返金: API-07. */
@RestController
@RequestMapping("/api/v1/orders/{orderId}")
@RequiredArgsConstructor
public class OrderActionController {

    private final PaymentService paymentService;
    private final OrderRefundService orderRefundService;
    private final Clock clock;

    @PostMapping("/payment")
    public ResponseEntity<ApiResponse<PaymentResponse>> pay(@PathVariable("orderId") Long orderId,
                                                            @Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(paymentService.pay(orderId, request), clock));
    }

    @PostMapping("/cancel")
    public ResponseEntity<ApiResponse<CancelOrderResponse>> cancel(@PathVariable("orderId") Long orderId) {
        return ResponseEntity.ok(ApiResponse.ok(paymentService.cancel(orderId), clock));
    }

    @PostMapping("/refund")
    public ResponseEntity<ApiResponse<RefundResponse>> refund(@PathVariable("orderId") Long orderId,
                                                              @Valid @RequestBody RefundRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(orderRefundService.refund(orderId, request), clock));
    }
}
