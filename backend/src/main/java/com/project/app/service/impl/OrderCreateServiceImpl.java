package com.project.app.service.impl;

import com.project.app.config.BakeryProperties;
import com.project.app.dto.response.order.MenuResponse;
import com.project.app.entity.Category;
import com.project.app.entity.DailyStock;
import com.project.app.entity.Product;
import com.project.app.mapper.OrderMapper;
import com.project.app.repository.CategoryRepository;
import com.project.app.repository.DailyStockRepository;
import com.project.app.repository.ProductRepository;
import com.project.app.service.OrderCreateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderCreateServiceImpl implements OrderCreateService {

    private static final String TYPE_DRINK = "DRINK";
    private static final String STATUS_NORMAL = "NORMAL";
    private static final String STATUS_LOW_STOCK = "LOW_STOCK";
    private static final String STATUS_SOLD_OUT = "SOLD_OUT";

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final DailyStockRepository dailyStockRepository;
    private final OrderMapper orderMapper;
    private final BakeryProperties bakeryProperties;
    private final Clock clock;

    @Override
    public MenuResponse getMenu() {
        // Đọc Clock đúng 1 lần để ngày, giờ bán và serverTime luôn khớp nhau (R-14)
        OffsetDateTime now = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        LocalDate today = now.toLocalDate();
        LocalTime time = now.toLocalTime();
        boolean alcoholAvailable = !time.isBefore(bakeryProperties.getAlcoholStartTime());

        List<Category> categories = categoryRepository.findAllByDeletedAtIsNullOrderBySortOrderAsc();
        Map<Integer, List<Product>> productsByCategory = productRepository
                .findAllByDeletedAtIsNullOrderBySortOrderAsc().stream()
                .collect(Collectors.groupingBy(product -> product.getCategory().getCategoryId()));
        Map<Integer, Integer> stockByProduct = dailyStockRepository.findAllByIdStockDate(today).stream()
                .collect(Collectors.toMap(stock -> stock.getId().getProductId(), DailyStock::getQuantity));

        // Duyệt theo danh mục còn hiệu lực: giữ đúng thứ tự và bỏ SP thuộc danh mục đã xóa
        List<MenuResponse.ProductItem> products = new ArrayList<>();
        for (Category category : categories) {
            boolean isDrink = TYPE_DRINK.equals(category.getProductType());
            for (Product product : productsByCategory.getOrDefault(category.getCategoryId(), List.of())) {
                if (Boolean.TRUE.equals(product.getIsAlcohol()) && !alcoholAvailable) {
                    continue; // R-07
                }
                // R-05: bánh không có dòng tồn hôm nay = 0. R-04: đồ uống không đếm tồn
                Integer stockQuantity = isDrink ? null : stockByProduct.getOrDefault(product.getProductId(), 0);
                String status = isDrink ? drinkStatus(product, today) : breadStatus(stockQuantity);
                products.add(orderMapper.toProductItem(product, category, isDrink, stockQuantity, status));
            }
        }

        return MenuResponse.builder()
                .serverTime(now)
                .eatInAvailable(time.isBefore(bakeryProperties.getEatInCloseTime())) // R-06
                .categories(categories.stream().map(orderMapper::toCategoryItem).toList())
                .products(products)
                .build();
    }

    private String drinkStatus(Product product, LocalDate today) {
        return today.equals(product.getSoldOutDate()) ? STATUS_SOLD_OUT : STATUS_NORMAL;
    }

    private String breadStatus(int quantity) {
        if (quantity <= 0) {
            return STATUS_SOLD_OUT;
        }
        return quantity <= bakeryProperties.getLowStockThreshold() ? STATUS_LOW_STOCK : STATUS_NORMAL;
    }
}
