package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.OrderDetailResponse;
import com.project.app.dto.response.OrderHistoryListResponse;
import com.project.app.service.OrderDetailService;
import com.project.app.service.OrderHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "注文履歴 API (SCR-02 / POP-05)")
public class OrderHistoryController {

    private final OrderHistoryService orderHistoryService;
    private final OrderDetailService orderDetailService;
    private final Clock clock;

    @GetMapping
    @Operation(summary = "API-05: 注文履歴一覧取得")
    public ApiResponse<OrderHistoryListResponse> getOrderHistory(
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String diningType,
            @RequestParam(required = false) String paymentMethod,
            @RequestParam(required = false) String orderNo,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "10") Integer size
    ) {
        OrderHistoryListResponse response = orderHistoryService.getOrderHistory(
                date, status, diningType, paymentMethod, orderNo, page, size
        );
        return ApiResponse.ok(response, clock);
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "API-06: 注文詳細取得")
    public ApiResponse<OrderDetailResponse> getOrderDetail(@PathVariable Long orderId) {
        OrderDetailResponse response = orderDetailService.getOrderDetail(orderId);
        return ApiResponse.ok(response, clock);
    }
}
