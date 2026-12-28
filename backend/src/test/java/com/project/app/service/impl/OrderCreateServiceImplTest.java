package com.project.app.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.config.BakeryProperties;
import com.project.app.dto.request.order.CreateOrderRequest;
import com.project.app.dto.request.order.OrderItemRequest;
import com.project.app.dto.response.order.CreateOrderResponse;
import com.project.app.dto.response.order.MenuResponse;
import com.project.app.dto.response.order.StockShortageResponse;
import com.project.app.entity.Category;
import com.project.app.entity.DailyStock;
import com.project.app.entity.DailyStockId;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Product;
import com.project.app.mapper.OrderMapper;
import com.project.app.repository.CategoryRepository;
import com.project.app.repository.DailyStockRepository;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.ProductRepository;
import com.project.app.service.OrderSequenceService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderDetailRepository orderDetailRepository;
    @Mock
    private OrderSequenceService orderSequenceService;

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

    @Test
    void createOrder_shouldApply8PercentForTakeOut() {
        CreateOrderResponse result = createAt("10:00", "TAKE_OUT", List.of(priced(1, BREAD, 1470)),
                List.of(stock(1, 5)), item(1, 1, null));

        assertThat(result.getTaxes()).containsExactly(new CreateOrderResponse.TaxItem(8, 1470, 108));
        assertThat(savedOrder().getTargetAmount10()).isZero();
        assertThat(savedOrder().getTaxAmount10()).isZero();
    }

    @Test
    void createOrder_shouldApply10PercentForEatIn() {
        CreateOrderResponse result = createAt("10:00", "EAT_IN", List.of(priced(1, BREAD, 1470)),
                List.of(stock(1, 5)), item(1, 1, null));

        assertThat(result.getTaxes()).containsExactly(new CreateOrderResponse.TaxItem(10, 1470, 133));
    }

    @Test
    void createOrder_shouldSplitTaxWhenTakeOutHasAlcohol() {
        Product beer = priced(57, DRINK, 550);
        beer.setIsAlcohol(true);

        CreateOrderResponse result = createAt("17:00", "TAKE_OUT", List.of(priced(1, BREAD, 1090), beer),
                List.of(stock(1, 5)), item(1, 1, null), item(57, 1, null));

        assertThat(result.getTotalAmount()).isEqualTo(1640);
        assertThat(result.getTaxes()).containsExactly(
                new CreateOrderResponse.TaxItem(8, 1090, 80), new CreateOrderResponse.TaxItem(10, 550, 50));
    }

    @Test
    void createOrder_shouldCalculateTaxOnTotalNotPerLine() {
        CreateOrderResponse result = createAt("10:00", "TAKE_OUT", List.of(priced(1, BREAD, 120)),
                List.of(stock(1, 5)), item(1, 1, null), item(1, 1, "a"), item(1, 1, "b"));

        assertThat(result.getTaxes()).containsExactly(new CreateOrderResponse.TaxItem(8, 360, 26));
    }

    @Test
    void createOrder_shouldDeductStockAndSaveUnpaidOrderWithSnapshot() {
        DailyStock stock = stock(1, 5);

        CreateOrderResponse result = createAt("10:00", "TAKE_OUT",
                List.of(priced(1, BREAD, 200), priced(51, DRINK, 380)), List.of(stock),
                item(1, 2, "温めてください"), item(51, 1, null), item(1, 1, null));

        assertThat(stock.getQuantity()).isEqualTo(2);
        assertThat(result.getOrderNo()).isEqualTo("0001");
        assertThat(result.getStatus()).isEqualTo("UNPAID");
        assertThat(result.getTotalQuantity()).isEqualTo(4);
        assertThat(result.getTotalAmount()).isEqualTo(980);
        assertThat(savedOrder().getOrderDate()).isEqualTo(TODAY);
        assertThat(savedOrder().getOrderedAt()).isEqualTo(TODAY.atTime(10, 0));
        assertThat(savedDetails())
                .extracting(OrderDetail::getLineNo, OrderDetail::getProductName, OrderDetail::getUnitPrice,
                        OrderDetail::getQuantity, OrderDetail::getSubtotal, OrderDetail::getTaxRate, OrderDetail::getNote)
                .containsExactly(
                        tuple(1, "P1", 200, 2, 400, 8, "温めてください"),
                        tuple(2, "P51", 380, 1, 380, 8, null),
                        tuple(3, "P1", 200, 1, 200, 8, null));
    }

    @Test
    void createOrder_shouldReportAllShortagesAndChangeNothing() {
        DailyStock enough = stock(1, 5);
        DailyStock few = stock(2, 1);

        BusinessException ex = failAt("10:00", "TAKE_OUT",
                List.of(priced(1, BREAD, 200), priced(2, BREAD, 200), priced(3, BREAD, 200)), List.of(enough, few),
                item(3, 1, null), item(2, 3, null), item(1, 2, null));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STOCK_SHORTAGE);
        assertThat(ex.getData()).isEqualTo(new StockShortageResponse(List.of(
                new StockShortageResponse.Shortage(2, 3, 1), new StockShortageResponse.Shortage(3, 1, 0))));
        assertThat(enough.getQuantity()).isEqualTo(5);
        assertThat(few.getQuantity()).isEqualTo(1);
    }

    @Test
    void createOrder_shouldSumQuantityOfSameProductWithDifferentNotes() {
        BusinessException ex = failAt("10:00", "TAKE_OUT", List.of(priced(1, BREAD, 200)), List.of(stock(1, 3)),
                item(1, 2, "a"), item(1, 2, null));

        assertThat(ex.getData()).isEqualTo(
                new StockShortageResponse(List.of(new StockShortageResponse.Shortage(1, 4, 3))));
    }

    @Test
    void createOrder_shouldRejectEatInFrom2030() {
        List<Product> drink = List.of(priced(51, DRINK, 380));

        assertThat(createAt("20:29", "EAT_IN", drink, List.of(), item(51, 1, null)).getOrderNo()).isEqualTo("0001");
        assertThat(errorAt("20:30", "EAT_IN", drink, item(51, 1, null)).getErrorCode())
                .isEqualTo(ErrorCode.EAT_IN_CLOSED);
    }

    @Test
    void createOrder_shouldRejectAlcoholBefore1700() {
        List<Product> beer = List.of(product(57, DRINK, true, null));

        assertThat(createAt("17:00", "TAKE_OUT", beer, List.of(), item(57, 1, null)).getOrderNo()).isEqualTo("0001");
        BusinessException ex = errorAt("16:59", "TAKE_OUT", beer, item(57, 1, null));
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ALCOHOL_NOT_AVAILABLE);
        assertThat(ex.getData()).isEqualTo(Map.of("productIds", List.of(57)));
    }

    @Test
    void createOrder_shouldRejectDrinkSoldOutTodayOnly() {
        BusinessException ex = failAt("10:00", "TAKE_OUT", List.of(product(51, DRINK, false, TODAY)), List.of(),
                item(51, 1, null));
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PRODUCT_SOLD_OUT);
        assertThat(ex.getData()).isEqualTo(Map.of("productIds", List.of(51)));

        assertThat(createAt("10:00", "TAKE_OUT", List.of(product(51, DRINK, false, TODAY.minusDays(1))), List.of(),
                item(51, 1, null)).getOrderNo()).isEqualTo("0001");
    }

    @Test
    void createOrder_shouldRejectDeletedProductOrCategory() {
        Category deleted = category(9, "BREAD", 0);
        deleted.setDeletedAt(TODAY.atStartOfDay());

        BusinessException ex = failAt("10:00", "TAKE_OUT", List.of(priced(90, deleted, 100)), List.of(),
                item(90, 1, null), item(99, 1, null));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        assertThat(ex.getData()).isEqualTo(Map.of("productIds", List.of(90, 99)));
    }

    @Test
    void createOrderRequest_shouldValidateInputAndTrimNote() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            assertThat(validator.validate(request("TAKE_OUT", item(1, 99, " " + "あ".repeat(50) + "　")))).isEmpty();
            assertThat(validator.validate(request("TAKE_OUT", item(1, 1, "あ".repeat(51))))).hasSize(1);
            assertThat(validator.validate(request("TAKE_OUT", item(1, 0, null)))).hasSize(1);
            assertThat(validator.validate(request("TAKE_OUT", item(1, 100, null)))).hasSize(1);
            assertThat(validator.validate(request("OTHER", item(1, 1, null)))).hasSize(1);
            assertThat(validator.validate(request("TAKE_OUT"))).hasSize(1);
        }
        assertThat(item(1, 1, " 　 ").getNote()).isNull();
        assertThat(item(1, 1, " 温め　").getNote()).isEqualTo("温め");
    }

    private CreateOrderResponse createAt(String time, String diningType, List<Product> products,
                                         List<DailyStock> stocks, OrderItemRequest... items) {
        lenient().when(dailyStockRepository.findAllForUpdateByDateAndProductIds(eq(TODAY), any())).thenReturn(stocks);
        lenient().when(orderSequenceService.nextOrderNo(TODAY)).thenReturn(1);
        lenient().when(orderSequenceService.formatOrderNo(1)).thenReturn("0001");
        lenient().when(orderRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(productRepository.findAllByProductIdInAndDeletedAtIsNull(any())).thenReturn(products);
        return serviceAt(time).createOrder(request(diningType, items));
    }

    /** Như errorAt, thêm điều kiện không được cấp số đơn và không lưu gì. */
    private BusinessException failAt(String time, String diningType, List<Product> products,
                                     List<DailyStock> stocks, OrderItemRequest... items) {
        BusinessException ex = catchThrowableOfType(
                () -> createAt(time, diningType, products, stocks, items), BusinessException.class);
        verifyNoInteractions(orderSequenceService, orderRepository, orderDetailRepository);
        return ex;
    }

    private BusinessException errorAt(String time, String diningType, List<Product> products,
                                      OrderItemRequest... items) {
        return catchThrowableOfType(
                () -> createAt(time, diningType, products, List.of(), items), BusinessException.class);
    }

    private Order savedOrder() {
        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository, atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<OrderDetail> savedDetails() {
        ArgumentCaptor<List<OrderDetail>> captor = ArgumentCaptor.forClass(List.class);
        verify(orderDetailRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private OrderCreateServiceImpl serviceAt(String time) {
        Clock clock = Clock.fixed(TODAY.atTime(LocalTime.parse(time)).atZone(ZONE).toInstant(), ZONE);
        return new OrderCreateServiceImpl(categoryRepository, productRepository, dailyStockRepository,
                orderRepository, orderDetailRepository, orderSequenceService,
                new OrderMapper(), new BakeryProperties(), clock);
    }

    private static CreateOrderRequest request(String diningType, OrderItemRequest... items) {
        CreateOrderRequest request = new CreateOrderRequest();
        request.setDiningType(diningType);
        request.setItems(List.of(items));
        return request;
    }

    private static OrderItemRequest item(int productId, int quantity, String note) {
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(productId);
        item.setQuantity(quantity);
        item.setNote(note);
        return item;
    }

    private static Product priced(int id, Category category, int price) {
        Product product = product(id, category, false, null);
        product.setPrice(price);
        return product;
    }

    private MenuResponse getMenuAt(String time, List<Product> products, List<DailyStock> stocks) {
        when(categoryRepository.findAllByDeletedAtIsNullOrderBySortOrderAsc()).thenReturn(List.of(BREAD, DRINK));
        when(productRepository.findAllByDeletedAtIsNullOrderBySortOrderAsc()).thenReturn(products);
        when(dailyStockRepository.findAllByIdStockDate(TODAY)).thenReturn(stocks);
        return serviceAt(time).getMenu();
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
