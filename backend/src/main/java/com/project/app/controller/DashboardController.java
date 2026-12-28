package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.DashboardProductsResponse;
import com.project.app.dto.response.DashboardSummaryResponse;
import com.project.app.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;
    private final Clock clock;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> getSummary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "ALL") String productType
    ) {
        DashboardSummaryResponse response = dashboardService.getSummary(from, to, productType);
        return ResponseEntity.ok(ApiResponse.ok(response, clock));
    }

    @GetMapping("/products")
    public ResponseEntity<ApiResponse<DashboardProductsResponse>> getProducts(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "ALL") String productType,
            @RequestParam(defaultValue = "AMOUNT") String sort,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String productIds,
            @RequestParam(defaultValue = "false") boolean withSeries
    ) {
        DashboardProductsResponse response = dashboardService.getProducts(
                from, to, productType, sort, limit, productIds, withSeries
        );
        return ResponseEntity.ok(ApiResponse.ok(response, clock));
    }
}
