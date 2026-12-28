package com.project.app.service;

import com.project.app.dto.response.DashboardProductsResponse;
import com.project.app.dto.response.DashboardSummaryResponse;

import java.time.LocalDate;

public interface DashboardService {

    DashboardSummaryResponse getSummary(LocalDate from, LocalDate to, String productType);

    DashboardProductsResponse getProducts(
            LocalDate from,
            LocalDate to,
            String productType,
            String sort,
            Integer limit,
            String productIds,
            boolean withSeries
    );
}
