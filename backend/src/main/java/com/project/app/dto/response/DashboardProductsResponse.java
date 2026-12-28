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
public class DashboardProductsResponse {

    private String granularity;
    private List<String> labels;
    private List<ProductRankingItem> ranking;
    private List<ProductSeriesItem> series;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductRankingItem {
        private int rank;
        private Integer productId;
        private String productName;
        private String productNameKana;
        private Integer categoryId;
        private String categoryName;
        private String productType;
        private int quantity;
        private int salesAmount;
        private int eatInQuantity;
        private int takeOutQuantity;
        private int eatInAmount;
        private int takeOutAmount;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductSeriesItem {
        private Integer productId;
        private String productName;
        private List<Integer> salesAmounts;
        private List<Integer> quantities;
    }
}
