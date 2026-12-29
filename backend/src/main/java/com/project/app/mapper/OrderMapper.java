package com.project.app.mapper;

import com.project.app.common.util.TaxCalculationHelper;
import com.project.app.common.util.TaxCalculationHelper.TaxSummary;
import com.project.app.dto.request.order.OrderItemRequest;
import com.project.app.dto.response.order.CreateOrderResponse;
import com.project.app.dto.response.order.MenuResponse;
import com.project.app.entity.Category;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Product;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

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

    public Order toUnpaidOrder(String diningType, int orderNo, int totalQuantity, TaxSummary taxSummary,
                               LocalDateTime orderedAt) {
        return Order.builder()
                .orderDate(orderedAt.toLocalDate())
                .orderNo(orderNo)
                .diningType(diningType)
                .status("UNPAID")
                .totalQuantity(totalQuantity)
                .totalAmount(taxSummary.totalAmount())
                .targetAmount8(taxSummary.targetAmount8())
                .taxAmount8(taxSummary.taxAmount8())
                .targetAmount10(taxSummary.targetAmount10())
                .taxAmount10(taxSummary.taxAmount10())
                .orderedAt(orderedAt)
                .build();
    }

    /** R-02: Chốt tên, giá và thuế suất tại lúc 注文確定. */
    public OrderDetail toOrderDetail(OrderItemRequest item, Product product, int lineNo, int taxRate) {
        return OrderDetail.builder()
                .lineNo(lineNo)
                .product(product)
                .productName(product.getProductName())
                .unitPrice(product.getPrice())
                .quantity(item.getQuantity())
                .subtotal(product.getPrice() * item.getQuantity())
                .taxRate(taxRate)
                .note(item.getNote())
                .build();
    }

    public CreateOrderResponse toCreateOrderResponse(Order order, String orderNo) {
        List<CreateOrderResponse.TaxItem> taxes = Stream.of(
                        new CreateOrderResponse.TaxItem(TaxCalculationHelper.TAX_RATE_8,
                                order.getTargetAmount8(), order.getTaxAmount8()),
                        new CreateOrderResponse.TaxItem(TaxCalculationHelper.TAX_RATE_10,
                                order.getTargetAmount10(), order.getTaxAmount10()))
                .filter(tax -> tax.target() > 0)
                .toList();
        return CreateOrderResponse.builder()
                .orderId(order.getOrderId())
                .orderNo(orderNo)
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .totalQuantity(order.getTotalQuantity())
                .taxes(taxes)
                .build();
    }
}
