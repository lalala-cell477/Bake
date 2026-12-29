package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.util.TaxCalculationHelper;
import com.project.app.common.util.TaxCalculationHelper.TaxSummary;
import com.project.app.common.util.TaxCalculationHelper.TaxableLine;
import com.project.app.config.BakeryProperties;
import com.project.app.dto.request.order.CreateOrderRequest;
import com.project.app.dto.request.order.OrderItemRequest;
import com.project.app.dto.response.order.CreateOrderResponse;
import com.project.app.dto.response.order.MenuResponse;
import com.project.app.dto.response.order.StockShortageResponse;
import com.project.app.entity.Category;
import com.project.app.entity.DailyStock;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Product;
import com.project.app.mapper.OrderMapper;
import com.project.app.repository.CategoryRepository;
import com.project.app.repository.DailyStockRepository;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.ProductRepository;
import com.project.app.service.OrderCreateService;
import com.project.app.service.OrderSequenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderCreateServiceImpl implements OrderCreateService {

    private static final String TYPE_DRINK = "DRINK";
    private static final String DINING_EAT_IN = "EAT_IN";
    private static final String STATUS_NORMAL = "NORMAL";
    private static final String STATUS_LOW_STOCK = "LOW_STOCK";
    private static final String STATUS_SOLD_OUT = "SOLD_OUT";

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final DailyStockRepository dailyStockRepository;
    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final OrderSequenceService orderSequenceService;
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
                if (isAlcohol(product) && !alcoholAvailable) {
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

    @Override
    @Transactional
    public CreateOrderResponse createOrder(CreateOrderRequest request) {
        // Bỏ phần lẻ của giây: cột DATETIME làm tròn lên có thể nhảy sang ngày hôm sau
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        List<OrderItemRequest> items = request.getItems();

        Map<Integer, Product> products = findProducts(items);
        validateSaleConditions(request.getDiningType(), products, now);
        deductStocks(items, products, now.toLocalDate());

        List<OrderDetail> details = new ArrayList<>();
        for (OrderItemRequest item : items) {
            Product product = products.get(item.getProductId());
            int taxRate = TaxCalculationHelper.resolveTaxRate(request.getDiningType(), isAlcohol(product));
            details.add(orderMapper.toOrderDetail(item, product, details.size() + 1, taxRate));
        }
        TaxSummary taxSummary = TaxCalculationHelper.calculateSummary(details.stream()
                .map(detail -> new TaxableLine(detail.getSubtotal(), detail.getTaxRate()))
                .toList());
        int totalQuantity = items.stream().mapToInt(OrderItemRequest::getQuantity).sum();

        int orderNo = orderSequenceService.nextOrderNo(now.toLocalDate());
        Order order = orderRepository.save(
                orderMapper.toUnpaidOrder(request.getDiningType(), orderNo, totalQuantity, taxSummary, now));
        details.forEach(detail -> detail.setOrder(order));
        orderDetailRepository.saveAll(details);

        return orderMapper.toCreateOrderResponse(order, orderSequenceService.formatOrderNo(orderNo));
    }

    private Map<Integer, Product> findProducts(List<OrderItemRequest> items) {
        List<Integer> productIds = items.stream().map(OrderItemRequest::getProductId).distinct().toList();
        Map<Integer, Product> products = productRepository.findAllByProductIdInAndDeletedAtIsNull(productIds).stream()
                .filter(product -> product.getCategory().getDeletedAt() == null)
                .collect(Collectors.toMap(Product::getProductId, Function.identity()));

        List<Integer> missingIds = productIds.stream().filter(id -> !products.containsKey(id)).toList();
        throwIfAny(missingIds, ErrorCode.RESOURCE_NOT_FOUND);
        return products;
    }

    private void validateSaleConditions(String diningType, Map<Integer, Product> products, LocalDateTime now) {
        LocalTime time = now.toLocalTime();
        if (DINING_EAT_IN.equals(diningType) && !time.isBefore(bakeryProperties.getEatInCloseTime())) {
            throw new BusinessException(ErrorCode.EAT_IN_CLOSED); // R-06
        }
        if (time.isBefore(bakeryProperties.getAlcoholStartTime())) {
            throwIfAny(findIds(products, this::isAlcohol), ErrorCode.ALCOHOL_NOT_AVAILABLE); // R-07
        }
        throwIfAny(findIds(products, product -> isDrink(product)
                && now.toLocalDate().equals(product.getSoldOutDate())), ErrorCode.PRODUCT_SOLD_OUT); // R-04
    }

    /** R-03: Khóa tồn kho hôm nay theo product_id tăng dần. Thiếu 1 SP thì không trừ SP nào. */
    private void deductStocks(List<OrderItemRequest> items, Map<Integer, Product> products, LocalDate today) {
        Map<Integer, Integer> requestedByProduct = items.stream()
                .filter(item -> !isDrink(products.get(item.getProductId())))
                .collect(Collectors.groupingBy(OrderItemRequest::getProductId, TreeMap::new,
                        Collectors.summingInt(OrderItemRequest::getQuantity)));
        if (requestedByProduct.isEmpty()) {
            return;
        }

        Map<Integer, DailyStock> stocks = dailyStockRepository
                .findAllForUpdateByDateAndProductIds(today, requestedByProduct.keySet()).stream()
                .collect(Collectors.toMap(stock -> stock.getId().getProductId(), Function.identity()));

        List<StockShortageResponse.Shortage> shortages = new ArrayList<>();
        requestedByProduct.forEach((productId, requested) -> {
            int available = stocks.containsKey(productId) ? stocks.get(productId).getQuantity() : 0;
            if (available < requested) {
                shortages.add(new StockShortageResponse.Shortage(productId, requested, available));
            }
        });
        if (!shortages.isEmpty()) {
            throw new BusinessException(ErrorCode.STOCK_SHORTAGE, ErrorCode.STOCK_SHORTAGE.getDefaultMessage(),
                    new StockShortageResponse(shortages));
        }

        requestedByProduct.forEach((productId, requested) -> {
            DailyStock stock = stocks.get(productId);
            stock.setQuantity(stock.getQuantity() - requested);
        });
    }

    private List<Integer> findIds(Map<Integer, Product> products, Predicate<Product> condition) {
        return products.values().stream().filter(condition).map(Product::getProductId).sorted().toList();
    }

    private void throwIfAny(List<Integer> productIds, ErrorCode errorCode) {
        if (!productIds.isEmpty()) {
            throw new BusinessException(errorCode, errorCode.getDefaultMessage(), Map.of("productIds", productIds));
        }
    }

    private boolean isDrink(Product product) {
        return TYPE_DRINK.equals(product.getCategory().getProductType());
    }

    private boolean isAlcohol(Product product) {
        return Boolean.TRUE.equals(product.getIsAlcohol());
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
