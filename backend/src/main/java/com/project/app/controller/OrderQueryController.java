package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.history.ReceiptResponse;
import com.project.app.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

/** POP-04 レシート: API-08. */
@RestController
@RequestMapping("/api/v1/orders/{orderId}")
@RequiredArgsConstructor
public class OrderQueryController {

    private final PaymentService paymentService;
    private final Clock clock;

    @GetMapping("/receipt")
    public ResponseEntity<ApiResponse<ReceiptResponse>> getReceipt(@PathVariable("orderId") Long orderId,
                                                                   @RequestParam("type") ReceiptResponse.Type type) {
        return ResponseEntity.ok(ApiResponse.ok(paymentService.getReceipt(orderId, type), clock));
    }
}
