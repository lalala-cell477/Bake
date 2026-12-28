package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.dashboard.HeaderBadgesResponse;
import com.project.app.dto.response.dashboard.ServerTimeResponse;
import com.project.app.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

/** COM-01 共通ヘッダー: API-14, API-15. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class HeaderController {

    private final DashboardService dashboardService;
    private final Clock clock;

    @GetMapping("/header/badges")
    public ResponseEntity<ApiResponse<HeaderBadgesResponse>> getHeaderBadges() {
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getHeaderBadges(), clock));
    }

    @GetMapping("/server-time")
    public ResponseEntity<ApiResponse<ServerTimeResponse>> getServerTime() {
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getServerTime(), clock));
    }
}
