package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.order.MenuResponse;
import com.project.app.service.OrderCreateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

/** SCR-01 注文登録: API-01. */
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class MenuController {

    private final OrderCreateService orderCreateService;
    private final Clock clock;

    @GetMapping("/menu")
    public ResponseEntity<ApiResponse<MenuResponse>> getMenu() {
        return ResponseEntity.ok(ApiResponse.ok(orderCreateService.getMenu(), clock));
    }
}
