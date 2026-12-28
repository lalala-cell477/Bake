package com.project.app.mapper;

import com.project.app.dto.response.order.MenuResponse;
import com.project.app.entity.Category;
import com.project.app.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {

    public MenuResponse.CategoryItem toCategoryItem(Category category) {
        return MenuResponse.CategoryItem.builder()
                .categoryId(category.getCategoryId())
                .categoryName(category.getCategoryName())
                .productType(category.getProductType())
                .sortOrder(category.getSortOrder())
                .build();
    }

    public MenuResponse.ProductItem toProductItem(Product product, Category category, boolean isDrink,
                                                  Integer stockQuantity, String status) {
        return MenuResponse.ProductItem.builder()
                .productId(product.getProductId())
                .categoryId(category.getCategoryId())
                .productName(product.getProductName())
                .productNameKana(product.getProductNameKana())
                .price(product.getPrice())
                .isDrink(isDrink)
                .isAlcohol(product.getIsAlcohol())
                .imagePath(product.getImagePath())
                .description(product.getDescription())
                .stockQuantity(stockQuantity)
                .status(status)
                .build();
    }
}
