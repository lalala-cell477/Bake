package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.request.order.CreateOrderRequest;
import com.project.app.dto.response.order.CreateOrderResponse;
import com.project.app.service.OrderCreateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

/** POP-02 注文確定: API-02. */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderCreateController {

    private final OrderCreateService orderCreateService;
    private final Clock clock;

    @PostMapping
    public ResponseEntity<ApiResponse<CreateOrderResponse>> createOrder(
            @Valid @RequestBody CreateOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(orderCreateService.createOrder(request), clock));
    }
}
