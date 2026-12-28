package com.project.app.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.app.config.BakeryProperties;
import com.project.app.dto.response.order.MenuResponse;
import com.project.app.entity.Category;
import com.project.app.entity.DailyStock;
import com.project.app.entity.DailyStockId;
import com.project.app.entity.Product;
import com.project.app.mapper.OrderMapper;
import com.project.app.repository.CategoryRepository;
import com.project.app.repository.DailyStockRepository;
import com.project.app.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderCreateServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final Category BREAD = category(1, "BREAD", 1);
    private static final Category DRINK = category(5, "DRINK", 5);

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private DailyStockRepository dailyStockRepository;

    @ParameterizedTest
    @CsvSource({"16:59, false", "17:00, true"})
    void getMenu_shouldShowAlcoholOnlyFrom1700(String time, boolean visible) {
        MenuResponse menu = getMenuAt(time, List.of(product(57, DRINK, true, null)), List.of());

        assertThat(menu.getProducts()).hasSize(visible ? 1 : 0);
    }

    @ParameterizedTest
    @CsvSource({"20:29, true", "20:30, false"})
    void getMenu_shouldCloseEatInFrom2030(String time, boolean available) {
        assertThat(getMenuAt(time, List.of(), List.of()).isEatInAvailable()).isEqualTo(available);
    }

    @ParameterizedTest
    @CsvSource({"0, SOLD_OUT", "1, LOW_STOCK", "5, LOW_STOCK", "6, NORMAL"})
    void getMenu_shouldMapBreadStatusByStock(int quantity, String status) {
        MenuResponse menu = getMenuAt("10:00", List.of(product(1, BREAD, false, null)), List.of(stock(1, quantity)));

        assertThat(menu.getProducts().get(0).getStockQuantity()).isEqualTo(quantity);
        assertThat(menu.getProducts().get(0).getStatus()).isEqualTo(status);
    }

    @Test
    void getMenu_shouldTreatBreadWithoutTodayStockAsSoldOut() {
        MenuResponse menu = getMenuAt("10:00", List.of(product(1, BREAD, false, null)), List.of());

        assertThat(menu.getProducts().get(0).getStockQuantity()).isZero();
        assertThat(menu.getProducts().get(0).getStatus()).isEqualTo("SOLD_OUT");
    }

    @Test
    void getMenu_shouldMarkDrinkSoldOutOnlyForToday() {
        MenuResponse menu = getMenuAt("10:00", List.of(
                product(51, DRINK, false, TODAY),
                product(52, DRINK, false, TODAY.minusDays(1)),
                product(53, DRINK, false, null)), List.of());

        assertThat(menu.getProducts()).extracting(MenuResponse.ProductItem::getStatus)
                .containsExactly("SOLD_OUT", "NORMAL", "NORMAL");
        assertThat(menu.getProducts()).extracting(MenuResponse.ProductItem::getStockQuantity).containsOnlyNulls();
    }

    @Test
    void getMenu_shouldSortByCategoryAndSkipDeletedCategory() {
        Category deleted = category(9, "BREAD", 0);

        MenuResponse menu = getMenuAt("10:00", List.of(
                product(51, DRINK, false, null),
                product(90, deleted, false, null),
                product(1, BREAD, false, null),
                product(2, BREAD, false, null)), List.of());

        assertThat(menu.getProducts()).extracting(MenuResponse.ProductItem::getProductId).containsExactly(1, 2, 51);
    }

    @Test
    void menuJson_shouldKeepIsPrefixInFieldNames() {
        MenuResponse menu = getMenuAt("18:00", List.of(product(57, DRINK, true, null)), List.of());

        JsonNode json = new ObjectMapper().valueToTree(menu.getProducts().get(0));

        assertThat(json.path("isDrink").asBoolean()).isTrue();
        assertThat(json.path("isAlcohol").asBoolean()).isTrue();
    }

    private MenuResponse getMenuAt(String time, List<Product> products, List<DailyStock> stocks) {
        when(categoryRepository.findAllByDeletedAtIsNullOrderBySortOrderAsc()).thenReturn(List.of(BREAD, DRINK));
        when(productRepository.findAllByDeletedAtIsNullOrderBySortOrderAsc()).thenReturn(products);
        when(dailyStockRepository.findAllByIdStockDate(TODAY)).thenReturn(stocks);
        Clock clock = Clock.fixed(TODAY.atTime(LocalTime.parse(time)).atZone(ZONE).toInstant(), ZONE);
        return new OrderCreateServiceImpl(categoryRepository, productRepository, dailyStockRepository,
                new OrderMapper(), new BakeryProperties(), clock).getMenu();
    }

    private static Category category(int id, String type, int sortOrder) {
        return Category.builder().categoryId(id).categoryName("C" + id).productType(type).sortOrder(sortOrder).build();
    }

    private static Product product(int id, Category category, boolean alcohol, LocalDate soldOutDate) {
        return Product.builder().productId(id).category(category).productName("P" + id).price(100)
                .isAlcohol(alcohol).soldOutDate(soldOutDate).sortOrder(id).build();
    }

    private static DailyStock stock(int productId, int quantity) {
        return DailyStock.builder().id(new DailyStockId(TODAY, productId)).quantity(quantity).build();
    }
}
