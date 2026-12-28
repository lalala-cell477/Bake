package com.project.app.service;

import com.project.app.dto.response.DashboardProductsResponse;
import com.project.app.dto.response.DashboardSummaryResponse;
import com.project.app.dto.response.dashboard.HeaderBadgesResponse;
import com.project.app.dto.response.dashboard.ServerTimeResponse;

import java.time.LocalDate;

public interface DashboardService {

    /** API-12: KPI và chuỗi thời gian doanh thu / số lượng bán. */
    DashboardSummaryResponse getSummary(LocalDate from, LocalDate to, String productType);

    /** API-13: Ranking và chuỗi doanh thu theo từng sản phẩm. */
    DashboardProductsResponse getProducts(
            LocalDate from,
            LocalDate to,
            String productType,
            String sort,
            Integer limit,
            String productIds,
            boolean withSeries
    );

    /** API-14: Đếm đơn 未会計 và bánh 要発注 + 売切 của hôm nay, kèm giờ server. */
    HeaderBadgesResponse getHeaderBadges();

    /** API-15: Giờ server. */
    ServerTimeResponse getServerTime();
}
