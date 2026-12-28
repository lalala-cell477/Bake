package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummaryResponse {

    private String granularity;
    private Kpi kpi;
    private List<SeriesPoint> series;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Kpi {
        private int salesAmount;
        private int eatInAmount;
        private int takeOutAmount;
        private int cashAmount;
        private int cardAmount;
        private int quantity;
        private int orderCount;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SeriesPoint {
        private String label;
        private int salesAmount;
        private int quantity;
        private int eatInAmount;
        private int takeOutAmount;
        private int eatInQuantity;
        private int takeOutQuantity;
    }
}
