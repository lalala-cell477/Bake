package com.project.app.dto.response.order;

import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.List;

/** API-01: Menu bán hàng và tồn kho hôm nay. */
@Getter
@Builder
public class MenuResponse {

    private final OffsetDateTime serverTime;
    private final boolean eatInAvailable;
    private final List<CategoryItem> categories;
    private final List<ProductItem> products;

    @Getter
    @Builder
    public static class CategoryItem {
        private final Integer categoryId;
        private final String categoryName;
        private final String productType;
        private final Integer sortOrder;
    }

    @Getter
    @Builder
    public static class ProductItem {
        private final Integer productId;
        private final Integer categoryId;
        private final String productName;
        private final String productNameKana;
        private final Integer price;
        // Dùng Boolean (không phải boolean) để JSON giữ đúng tên isDrink / isAlcohol
        private final Boolean isDrink;
        private final Boolean isAlcohol;
        private final String imagePath;
        private final String description;
        /** Đồ uống không đếm tồn nên luôn là null (R-04). */
        private final Integer stockQuantity;
        private final String status;
    }
}
