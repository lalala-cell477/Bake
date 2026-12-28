package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.config.BakeryProperties;
import com.project.app.dto.response.DashboardProductsResponse;
import com.project.app.dto.response.DashboardSummaryResponse;
import com.project.app.dto.response.dashboard.HeaderBadgesResponse;
import com.project.app.dto.response.dashboard.ServerTimeResponse;
import com.project.app.entity.Category;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Product;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.ProductRepository;
import com.project.app.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    private static final String STATUS_UNPAID = "UNPAID";
    private static final String STATUS_PAID = "PAID";
    private static final String DINING_EAT_IN = "EAT_IN";
    private static final String DINING_TAKE_OUT = "TAKE_OUT";
    private static final String PAYMENT_CASH = "CASH";
    private static final String PAYMENT_CARD = "CARD";
    private static final String TYPE_ALL = "ALL";
    private static final String TYPE_BREAD = "BREAD";
    private static final String TYPE_DRINK = "DRINK";
    private static final String SORT_AMOUNT = "AMOUNT";
    private static final String SORT_QUANTITY = "QUANTITY";
    private static final String GRANULARITY_HOUR = "HOUR";
    private static final String GRANULARITY_DAY = "DAY";
    private static final int MAX_RANGE_DAYS = 31;
    private static final int MAX_PRODUCT_SERIES = 5;
    private static final int DEFAULT_TOP_SERIES = 3;
    private static final int MIN_HOUR_BUCKET = 9;
    private static final int MAX_HOUR_BUCKET = 20;

    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final ProductRepository productRepository;
    private final BakeryProperties bakeryProperties;
    private final Clock clock;

    @Override
    public HeaderBadgesResponse getHeaderBadges() {
        // Đọc Clock đúng 1 lần để "hôm nay" và serverTime không lệch ngày lúc nửa đêm (R-14)
        OffsetDateTime now = currentServerTime();
        LocalDate today = now.toLocalDate();

        return HeaderBadgesResponse.builder()
                .unpaidOrderCount(orderRepository.countByOrderDateAndStatus(today, STATUS_UNPAID))
                .lowStockCount(productRepository.countLowStockBreads(today, bakeryProperties.getLowStockThreshold()))
                .serverTime(now)
                .build();
    }

    @Override
    public ServerTimeResponse getServerTime() {
        return ServerTimeResponse.builder()
                .serverTime(currentServerTime())
                .build();
    }

    @Override
    public DashboardSummaryResponse getSummary(LocalDate from, LocalDate to, String productType) {
        validateDateRange(from, to);
        String normalizedType = normalizeProductType(productType);

        boolean isHourly = from.equals(to);
        String granularity = isHourly ? GRANULARITY_HOUR : GRANULARITY_DAY;
        List<String> labels = buildLabels(from, to, isHourly);

        Map<String, TimeBucket> buckets = new LinkedHashMap<>();
        for (String label : labels) {
            buckets.put(label, new TimeBucket());
        }

        LocalDateTime fromStart = from.atStartOfDay();
        LocalDateTime toNextStart = to.plusDays(1).atStartOfDay();

        int salesAmount = 0;
        int eatInAmount = 0;
        int takeOutAmount = 0;
        int cashAmount = 0;
        int cardAmount = 0;
        int quantity = 0;
        int orderCount = 0;

        if (TYPE_ALL.equals(normalizedType)) {
            List<Order> orders = orderRepository.findPaidOrdersInRange(fromStart, toNextStart);
            for (Order order : orders) {
                if (!isEligiblePaidOrder(order, fromStart, toNextStart)) {
                    continue;
                }
                int amount = safeInt(order.getTotalAmount());
                int qty = safeInt(order.getTotalQuantity());
                boolean isEatIn = DINING_EAT_IN.equals(order.getDiningType());
                boolean isTakeOut = DINING_TAKE_OUT.equals(order.getDiningType());
                boolean isCash = PAYMENT_CASH.equals(order.getPaymentMethod());
                boolean isCard = PAYMENT_CARD.equals(order.getPaymentMethod());

                salesAmount += amount;
                quantity += qty;
                orderCount++;
                if (isEatIn) {
                    eatInAmount += amount;
                } else if (isTakeOut) {
                    takeOutAmount += amount;
                }
                if (isCash) {
                    cashAmount += amount;
                } else if (isCard) {
                    cardAmount += amount;
                }

                TimeBucket bucket = buckets.get(resolveLabel(order.getPaidAt(), isHourly));
                if (bucket != null) {
                    bucket.salesAmount += amount;
                    bucket.quantity += qty;
                    if (isEatIn) {
                        bucket.eatInAmount += amount;
                        bucket.eatInQuantity += qty;
                    } else if (isTakeOut) {
                        bucket.takeOutAmount += amount;
                        bucket.takeOutQuantity += qty;
                    }
                }
            }
        } else {
            List<OrderDetail> details = orderDetailRepository.findPaidDetailsInRange(
                    fromStart, toNextStart, normalizedType);
            Set<Long> distinctOrderIds = new HashSet<>();
            for (OrderDetail detail : details) {
                if (!isEligiblePaidDetail(detail, fromStart, toNextStart, normalizedType)) {
                    continue;
                }
                Order order = detail.getOrder();
                int amount = safeInt(detail.getSubtotal());
                int qty = safeInt(detail.getQuantity());
                boolean isEatIn = DINING_EAT_IN.equals(order.getDiningType());
                boolean isTakeOut = DINING_TAKE_OUT.equals(order.getDiningType());
                boolean isCash = PAYMENT_CASH.equals(order.getPaymentMethod());
                boolean isCard = PAYMENT_CARD.equals(order.getPaymentMethod());

                salesAmount += amount;
                quantity += qty;
                if (order.getOrderId() != null) {
                    distinctOrderIds.add(order.getOrderId());
                }
                if (isEatIn) {
                    eatInAmount += amount;
                } else if (isTakeOut) {
                    takeOutAmount += amount;
                }
                if (isCash) {
                    cashAmount += amount;
                } else if (isCard) {
                    cardAmount += amount;
                }

                TimeBucket bucket = buckets.get(resolveLabel(order.getPaidAt(), isHourly));
                if (bucket != null) {
                    bucket.salesAmount += amount;
                    bucket.quantity += qty;
                    if (isEatIn) {
                        bucket.eatInAmount += amount;
                        bucket.eatInQuantity += qty;
                    } else if (isTakeOut) {
                        bucket.takeOutAmount += amount;
                        bucket.takeOutQuantity += qty;
                    }
                }
            }
            orderCount = distinctOrderIds.size();
        }

        List<DashboardSummaryResponse.SeriesPoint> seriesPoints = new ArrayList<>(labels.size());
        for (String label : labels) {
            TimeBucket b = buckets.get(label);
            seriesPoints.add(DashboardSummaryResponse.SeriesPoint.builder()
                    .label(label)
                    .salesAmount(b.salesAmount)
                    .quantity(b.quantity)
                    .eatInAmount(b.eatInAmount)
                    .takeOutAmount(b.takeOutAmount)
                    .eatInQuantity(b.eatInQuantity)
                    .takeOutQuantity(b.takeOutQuantity)
                    .build());
        }

        return DashboardSummaryResponse.builder()
                .granularity(granularity)
                .kpi(DashboardSummaryResponse.Kpi.builder()
                        .salesAmount(salesAmount)
                        .eatInAmount(eatInAmount)
                        .takeOutAmount(takeOutAmount)
                        .cashAmount(cashAmount)
                        .cardAmount(cardAmount)
                        .quantity(quantity)
                        .orderCount(orderCount)
                        .build())
                .series(seriesPoints)
                .build();
    }

    @Override
    public DashboardProductsResponse getProducts(
            LocalDate from,
            LocalDate to,
            String productType,
            String sort,
            Integer limit,
            String productIds,
            boolean withSeries
    ) {
        validateDateRange(from, to);
        String normalizedType = normalizeProductType(productType);
        String normalizedSort = normalizeSort(sort);
        validateLimit(limit);
        List<Integer> requestedProductIds = parseProductIds(productIds);

        boolean isHourly = from.equals(to);
        String granularity = isHourly ? GRANULARITY_HOUR : GRANULARITY_DAY;
        List<String> labels = buildLabels(from, to, isHourly);

        LocalDateTime fromStart = from.atStartOfDay();
        LocalDateTime toNextStart = to.plusDays(1).atStartOfDay();
        String filterType = TYPE_ALL.equals(normalizedType) ? null : normalizedType;

        Map<Integer, ProductAccumulator> accMap = new LinkedHashMap<>();
        List<Product> activeProducts = productRepository.findActiveProductsWithCategory(filterType);
        for (Product product : activeProducts) {
            accMap.put(product.getProductId(), ProductAccumulator.fromProduct(product));
        }

        List<OrderDetail> details = orderDetailRepository.findPaidDetailsInRange(
                fromStart, toNextStart, filterType);
        for (OrderDetail detail : details) {
            if (!isEligiblePaidDetail(detail, fromStart, toNextStart, filterType)) {
                continue;
            }
            Product product = detail.getProduct();
            Integer productId = product.getProductId();
            ProductAccumulator acc = accMap.computeIfAbsent(
                    productId,
                    id -> ProductAccumulator.fromProduct(product)
            );

            int amount = safeInt(detail.getSubtotal());
            int qty = safeInt(detail.getQuantity());
            Order order = detail.getOrder();

            acc.salesAmount += amount;
            acc.quantity += qty;
            if (DINING_EAT_IN.equals(order.getDiningType())) {
                acc.eatInAmount += amount;
                acc.eatInQuantity += qty;
            } else if (DINING_TAKE_OUT.equals(order.getDiningType())) {
                acc.takeOutAmount += amount;
                acc.takeOutQuantity += qty;
            }

            if (withSeries) {
                String label = resolveLabel(order.getPaidAt(), isHourly);
                acc.addSeriesValue(label, amount, qty);
            }
        }

        List<ProductAccumulator> sortedList = new ArrayList<>(accMap.values());
        Comparator<ProductAccumulator> comparator = SORT_QUANTITY.equals(normalizedSort)
                ? Comparator.comparingInt((ProductAccumulator a) -> a.quantity).reversed()
                        .thenComparing(Comparator.comparingInt((ProductAccumulator a) -> a.salesAmount).reversed())
                        .thenComparingInt(a -> a.productId)
                : Comparator.comparingInt((ProductAccumulator a) -> a.salesAmount).reversed()
                        .thenComparing(Comparator.comparingInt((ProductAccumulator a) -> a.quantity).reversed())
                        .thenComparingInt(a -> a.productId);
        sortedList.sort(comparator);

        List<DashboardProductsResponse.ProductSeriesItem> seriesItems = Collections.emptyList();
        if (withSeries) {
            List<ProductAccumulator> targetSeriesProducts = new ArrayList<>();
            if (!requestedProductIds.isEmpty()) {
                for (Integer pid : requestedProductIds) {
                    ProductAccumulator acc = accMap.get(pid);
                    if (acc != null) {
                        targetSeriesProducts.add(acc);
                    }
                }
            } else {
                for (ProductAccumulator acc : sortedList) {
                    if (acc.quantity > 0 || acc.salesAmount > 0) {
                        targetSeriesProducts.add(acc);
                        if (targetSeriesProducts.size() >= DEFAULT_TOP_SERIES) {
                            break;
                        }
                    }
                }
            }

            seriesItems = new ArrayList<>(targetSeriesProducts.size());
            for (ProductAccumulator acc : targetSeriesProducts) {
                List<Integer> salesAmounts = new ArrayList<>(labels.size());
                List<Integer> quantities = new ArrayList<>(labels.size());
                for (String label : labels) {
                    salesAmounts.add(acc.seriesSales.getOrDefault(label, 0));
                    quantities.add(acc.seriesQty.getOrDefault(label, 0));
                }
                seriesItems.add(DashboardProductsResponse.ProductSeriesItem.builder()
                        .productId(acc.productId)
                        .productName(acc.productName)
                        .salesAmounts(salesAmounts)
                        .quantities(quantities)
                        .build());
            }
        }

        int resultSize = limit != null ? Math.min(limit, sortedList.size()) : sortedList.size();
        List<DashboardProductsResponse.ProductRankingItem> rankingItems = new ArrayList<>(resultSize);
        for (int i = 0; i < resultSize; i++) {
            ProductAccumulator acc = sortedList.get(i);
            rankingItems.add(DashboardProductsResponse.ProductRankingItem.builder()
                    .rank(i + 1)
                    .productId(acc.productId)
                    .productName(acc.productName)
                    .productNameKana(acc.productNameKana)
                    .categoryId(acc.categoryId)
                    .categoryName(acc.categoryName)
                    .productType(acc.productType)
                    .quantity(acc.quantity)
                    .salesAmount(acc.salesAmount)
                    .eatInQuantity(acc.eatInQuantity)
                    .takeOutQuantity(acc.takeOutQuantity)
                    .eatInAmount(acc.eatInAmount)
                    .takeOutAmount(acc.takeOutAmount)
                    .build());
        }

        return DashboardProductsResponse.builder()
                .granularity(granularity)
                .labels(labels)
                .ranking(rankingItems)
                .series(seriesItems)
                .build();
    }

    private OffsetDateTime currentServerTime() {
        return OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "集計期間の開始日・終了日を指定してください。");
        }
        if (from.isAfter(to)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "開始日は終了日以前を指定してください。");
        }
        LocalDate serverToday = LocalDate.now(clock);
        if (to.isAfter(serverToday)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "未来の日付は指定できません。");
        }
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days > MAX_RANGE_DAYS) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "集計期間は最大31日間まで指定できます。");
        }
    }

    private String normalizeProductType(String productType) {
        if (productType == null || productType.isBlank()) {
            return TYPE_ALL;
        }
        String upper = productType.trim().toUpperCase(Locale.ROOT);
        if (!TYPE_ALL.equals(upper) && !TYPE_BREAD.equals(upper) && !TYPE_DRINK.equals(upper)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "商品区分が不正です。");
        }
        return upper;
    }

    private String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return SORT_AMOUNT;
        }
        String upper = sort.trim().toUpperCase(Locale.ROOT);
        if (!SORT_AMOUNT.equals(upper) && !SORT_QUANTITY.equals(upper)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "並び順が不正です。");
        }
        return upper;
    }

    private void validateLimit(Integer limit) {
        if (limit != null && (limit < 1 || limit > 100)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "取得件数は1〜100の範囲で指定してください。");
        }
    }

    private List<Integer> parseProductIds(String productIds) {
        if (productIds == null || productIds.isBlank()) {
            return Collections.emptyList();
        }
        String[] parts = productIds.split(",");
        Set<Integer> idSet = new LinkedHashSet<>();
        for (String raw : parts) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                int id = Integer.parseInt(trimmed);
                if (id <= 0) {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR, "商品IDが不正です。");
                }
                idSet.add(id);
            } catch (NumberFormatException ex) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "商品IDが不正です。");
            }
        }
        if (idSet.size() > MAX_PRODUCT_SERIES) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "商品は最大5件まで選択できます。");
        }
        return new ArrayList<>(idSet);
    }

    private List<String> buildLabels(LocalDate from, LocalDate to, boolean isHourly) {
        List<String> labels = new ArrayList<>();
        if (isHourly) {
            for (int h = MIN_HOUR_BUCKET; h <= MAX_HOUR_BUCKET; h++) {
                labels.add(String.valueOf(h));
            }
        } else {
            LocalDate current = from;
            while (!current.isAfter(to)) {
                labels.add(current.toString());
                current = current.plusDays(1);
            }
        }
        return labels;
    }

    private String resolveLabel(LocalDateTime paidAt, boolean isHourly) {
        if (isHourly) {
            int hour = paidAt.getHour();
            if (hour < MIN_HOUR_BUCKET) {
                hour = MIN_HOUR_BUCKET;
            } else if (hour > MAX_HOUR_BUCKET) {
                hour = MAX_HOUR_BUCKET;
            }
            return String.valueOf(hour);
        }
        return paidAt.toLocalDate().toString();
    }

    private boolean isEligiblePaidOrder(Order order, LocalDateTime fromStart, LocalDateTime toNextStart) {
        return order != null
                && STATUS_PAID.equals(order.getStatus())
                && order.getPaidAt() != null
                && !order.getPaidAt().isBefore(fromStart)
                && order.getPaidAt().isBefore(toNextStart);
    }

    private boolean isEligiblePaidDetail(
            OrderDetail detail,
            LocalDateTime fromStart,
            LocalDateTime toNextStart,
            String filterType
    ) {
        if (detail == null || detail.getOrder() == null || detail.getProduct() == null) {
            return false;
        }
        if (!isEligiblePaidOrder(detail.getOrder(), fromStart, toNextStart)) {
            return false;
        }
        Category category = detail.getProduct().getCategory();
        if (filterType != null) {
            return category != null && filterType.equals(category.getProductType());
        }
        return true;
    }

    private int safeInt(Integer value) {
        return value != null ? value : 0;
    }

    private static class TimeBucket {
        int salesAmount;
        int quantity;
        int eatInAmount;
        int takeOutAmount;
        int eatInQuantity;
        int takeOutQuantity;
    }

    private static class ProductAccumulator {
        final Integer productId;
        final String productName;
        final String productNameKana;
        final Integer categoryId;
        final String categoryName;
        final String productType;
        int quantity;
        int salesAmount;
        int eatInQuantity;
        int takeOutQuantity;
        int eatInAmount;
        int takeOutAmount;
        final Map<String, Integer> seriesSales = new HashMap<>();
        final Map<String, Integer> seriesQty = new HashMap<>();

        private ProductAccumulator(
                Integer productId,
                String productName,
                String productNameKana,
                Integer categoryId,
                String categoryName,
                String productType
        ) {
            this.productId = productId;
            this.productName = productName;
            this.productNameKana = productNameKana;
            this.categoryId = categoryId;
            this.categoryName = categoryName;
            this.productType = productType;
        }

        static ProductAccumulator fromProduct(Product product) {
            Category category = product.getCategory();
            return new ProductAccumulator(
                    product.getProductId(),
                    product.getProductName(),
                    product.getProductNameKana(),
                    category != null ? category.getCategoryId() : null,
                    category != null ? category.getCategoryName() : null,
                    category != null ? category.getProductType() : null
            );
        }

        void addSeriesValue(String label, int amount, int qty) {
            seriesSales.merge(label, amount, Integer::sum);
            seriesQty.merge(label, qty, Integer::sum);
        }
    }
}
