package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.config.BakeryProperties;
import com.project.app.dto.response.DashboardProductsResponse;
import com.project.app.dto.response.DashboardSummaryResponse;
import com.project.app.dto.response.dashboard.HeaderBadgesResponse;
import com.project.app.entity.Category;
import com.project.app.entity.Order;
import com.project.app.entity.OrderDetail;
import com.project.app.entity.Product;
import com.project.app.repository.OrderDetailRepository;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderDetailRepository orderDetailRepository;

    @Mock
    private ProductRepository productRepository;

    private BakeryProperties bakeryProperties;
    private DashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        bakeryProperties = new BakeryProperties();
        Clock fixedClock = Clock.fixed(
                Instant.parse("2026-12-15T09:30:00Z"), // 2026-12-15 18:30 JST
                ZONE
        );
        service = new DashboardServiceImpl(
                orderRepository, orderDetailRepository, productRepository, bakeryProperties, fixedClock
        );
    }

    private DashboardServiceImpl serviceAt(String instant) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZONE);
        return new DashboardServiceImpl(
                orderRepository, orderDetailRepository, productRepository, bakeryProperties, clock
        );
    }

    @Test
    void getHeaderBadges_shouldCountTodayWithConfiguredThreshold() {
        bakeryProperties.setLowStockThreshold(7);
        LocalDate today = LocalDate.of(2026, 12, 15);
        when(orderRepository.countByOrderDateAndStatus(today, "UNPAID")).thenReturn(2L);
        when(productRepository.countLowStockBreads(today, 7)).thenReturn(5L);

        HeaderBadgesResponse result = serviceAt("2026-12-15T09:30:12Z").getHeaderBadges();

        assertThat(result.getUnpaidOrderCount()).isEqualTo(2);
        assertThat(result.getLowStockCount()).isEqualTo(5);
        assertThat(result.getServerTime()).hasToString("2026-12-15T18:30:12+09:00");
    }

    @Test
    void getHeaderBadges_shouldUseServerDateAfterMidnight() {
        LocalDate serverToday = LocalDate.of(2026, 12, 16);
        when(orderRepository.countByOrderDateAndStatus(serverToday, "UNPAID")).thenReturn(1L);
        when(productRepository.countLowStockBreads(serverToday, 5)).thenReturn(3L);

        HeaderBadgesResponse result = serviceAt("2026-12-15T15:00:00Z").getHeaderBadges();

        assertThat(result.getUnpaidOrderCount()).isEqualTo(1);
        assertThat(result.getLowStockCount()).isEqualTo(3);
        assertThat(result.getServerTime().toLocalDate()).isEqualTo(serverToday);
    }

    @Test
    void getServerTime_shouldReturnServerTimeWithOffsetWithoutFraction() {
        OffsetDateTime result = serviceAt("2026-12-15T09:30:12.987Z").getServerTime().getServerTime();

        assertThat(result).hasToString("2026-12-15T18:30:12+09:00");
    }

    @Test
    void getSummary_allType_countsOnlyPaidByPaidAtAndZeroFillsDays() {
        LocalDate from = LocalDate.of(2026, 12, 13);
        LocalDate to = LocalDate.of(2026, 12, 15);

        Order paid1 = Order.builder()
                .orderId(1L).status("PAID").diningType("EAT_IN").paymentMethod("CASH")
                .totalAmount(1200).totalQuantity(3)
                .orderDate(LocalDate.of(2026, 12, 12))
                .orderedAt(LocalDateTime.of(2026, 12, 12, 20, 0))
                .paidAt(LocalDateTime.of(2026, 12, 13, 10, 15))
                .build();
        Order paid2 = Order.builder()
                .orderId(2L).status("PAID").diningType("TAKE_OUT").paymentMethod("CARD")
                .totalAmount(850).totalQuantity(2)
                .orderDate(LocalDate.of(2026, 12, 15))
                .orderedAt(LocalDateTime.of(2026, 12, 15, 11, 0))
                .paidAt(LocalDateTime.of(2026, 12, 15, 11, 5))
                .build();
        Order unpaid = Order.builder()
                .orderId(3L).status("UNPAID").diningType("TAKE_OUT").paymentMethod(null)
                .totalAmount(500).totalQuantity(2)
                .paidAt(LocalDateTime.of(2026, 12, 15, 12, 0))
                .build();
        Order cancelled = Order.builder()
                .orderId(4L).status("CANCELLED").diningType("EAT_IN").paymentMethod(null)
                .totalAmount(600).totalQuantity(1)
                .paidAt(LocalDateTime.of(2026, 12, 14, 12, 0))
                .build();
        Order refunded = Order.builder()
                .orderId(5L).status("REFUNDED").diningType("TAKE_OUT").paymentMethod("CASH")
                .totalAmount(900).totalQuantity(4)
                .paidAt(LocalDateTime.of(2026, 12, 15, 13, 0))
                .build();

        when(orderRepository.findPaidOrdersInRange(
                from.atStartOfDay(), to.plusDays(1).atStartOfDay()
        )).thenReturn(List.of(paid1, paid2, unpaid, cancelled, refunded));

        DashboardSummaryResponse result = service.getSummary(from, to, "ALL");

        assertThat(result.getGranularity()).isEqualTo("DAY");
        assertThat(result.getKpi().getSalesAmount()).isEqualTo(2050);
        assertThat(result.getKpi().getEatInAmount()).isEqualTo(1200);
        assertThat(result.getKpi().getTakeOutAmount()).isEqualTo(850);
        assertThat(result.getKpi().getCashAmount()).isEqualTo(1200);
        assertThat(result.getKpi().getCardAmount()).isEqualTo(850);
        assertThat(result.getKpi().getQuantity()).isEqualTo(5);
        assertThat(result.getKpi().getOrderCount()).isEqualTo(2);
        assertThat(result.getKpi().getEatInAmount() + result.getKpi().getTakeOutAmount())
                .isEqualTo(result.getKpi().getSalesAmount());
        assertThat(result.getKpi().getCashAmount() + result.getKpi().getCardAmount())
                .isEqualTo(result.getKpi().getSalesAmount());

        assertThat(result.getSeries()).hasSize(3);
        assertThat(result.getSeries().get(0).getLabel()).isEqualTo("2026-12-13");
        assertThat(result.getSeries().get(0).getSalesAmount()).isEqualTo(1200);
        assertThat(result.getSeries().get(1).getLabel()).isEqualTo("2026-12-14");
        assertThat(result.getSeries().get(1).getSalesAmount()).isEqualTo(0);
        assertThat(result.getSeries().get(2).getLabel()).isEqualTo("2026-12-15");
        assertThat(result.getSeries().get(2).getSalesAmount()).isEqualTo(850);
    }

    @Test
    void getSummary_singleDay_hourlyClampsBefore9AndAfter20() {
        Order early = Order.builder()
                .orderId(10L).status("PAID").diningType("TAKE_OUT").paymentMethod("CASH")
                .totalAmount(300).totalQuantity(1)
                .paidAt(LocalDateTime.of(2026, 12, 15, 8, 45))
                .build();
        Order mid = Order.builder()
                .orderId(11L).status("PAID").diningType("EAT_IN").paymentMethod("CARD")
                .totalAmount(700).totalQuantity(2)
                .paidAt(LocalDateTime.of(2026, 12, 15, 14, 10))
                .build();
        Order late = Order.builder()
                .orderId(12L).status("PAID").diningType("TAKE_OUT").paymentMethod("CASH")
                .totalAmount(450).totalQuantity(1)
                .paidAt(LocalDateTime.of(2026, 12, 15, 21, 5))
                .build();

        when(orderRepository.findPaidOrdersInRange(
                TODAY.atStartOfDay(), TODAY.plusDays(1).atStartOfDay()
        )).thenReturn(List.of(early, mid, late));

        DashboardSummaryResponse result = service.getSummary(TODAY, TODAY, "ALL");

        assertThat(result.getGranularity()).isEqualTo("HOUR");
        assertThat(result.getSeries()).hasSize(12);
        assertThat(result.getSeries().get(0).getLabel()).isEqualTo("9");
        assertThat(result.getSeries().get(0).getSalesAmount()).isEqualTo(300);
        assertThat(result.getSeries().get(5).getLabel()).isEqualTo("14");
        assertThat(result.getSeries().get(5).getSalesAmount()).isEqualTo(700);
        assertThat(result.getSeries().get(11).getLabel()).isEqualTo("20");
        assertThat(result.getSeries().get(11).getSalesAmount()).isEqualTo(450);

        int sumSeries = result.getSeries().stream()
                .mapToInt(DashboardSummaryResponse.SeriesPoint::getSalesAmount)
                .sum();
        assertThat(sumSeries).isEqualTo(result.getKpi().getSalesAmount());
    }

    @Test
    void getSummary_breadFilter_countsDistinctOrdersAndPreservesInvariants() {
        Category breadCat = Category.builder().categoryId(1).categoryName("食事パン").productType("BREAD").sortOrder(1).build();
        Product p1 = Product.builder().productId(1).category(breadCat).productName("食パン").productNameKana("しょくぱん").price(320).sortOrder(1).build();
        Product p2 = Product.builder().productId(2).category(breadCat).productName("クロワッサン").productNameKana("くろわっさん").price(260).sortOrder(2).build();

        Order o1 = Order.builder()
                .orderId(100L).status("PAID").diningType("EAT_IN").paymentMethod("CASH")
                .paidAt(LocalDateTime.of(2026, 12, 15, 10, 0))
                .build();
        Order o2 = Order.builder()
                .orderId(101L).status("PAID").diningType("TAKE_OUT").paymentMethod("CARD")
                .paidAt(LocalDateTime.of(2026, 12, 15, 15, 0))
                .build();

        OrderDetail d1 = OrderDetail.builder().order(o1).product(p1).quantity(2).subtotal(640).build();
        OrderDetail d2 = OrderDetail.builder().order(o1).product(p2).quantity(1).subtotal(260).build();
        OrderDetail d3 = OrderDetail.builder().order(o2).product(p2).quantity(3).subtotal(780).build();

        when(orderDetailRepository.findPaidDetailsInRange(
                TODAY.atStartOfDay(), TODAY.plusDays(1).atStartOfDay(), "BREAD"
        )).thenReturn(List.of(d1, d2, d3));

        DashboardSummaryResponse result = service.getSummary(TODAY, TODAY, "BREAD");

        assertThat(result.getKpi().getSalesAmount()).isEqualTo(1680);
        assertThat(result.getKpi().getEatInAmount()).isEqualTo(900);
        assertThat(result.getKpi().getTakeOutAmount()).isEqualTo(780);
        assertThat(result.getKpi().getCashAmount()).isEqualTo(900);
        assertThat(result.getKpi().getCardAmount()).isEqualTo(780);
        assertThat(result.getKpi().getQuantity()).isEqualTo(6);
        assertThat(result.getKpi().getOrderCount()).isEqualTo(2);
    }

    @Test
    void getSummary_validationBoundaries_31DaysAllowed_32DaysAndFutureRejected() {
        LocalDate from31 = TODAY.minusDays(30); // inclusive 31 days
        when(orderRepository.findPaidOrdersInRange(any(), any())).thenReturn(List.of());
        DashboardSummaryResponse ok = service.getSummary(from31, TODAY, "ALL");
        assertThat(ok.getSeries()).hasSize(31);

        LocalDate from32 = TODAY.minusDays(31); // inclusive 32 days
        assertThatThrownBy(() -> service.getSummary(from32, TODAY, "ALL"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        assertThatThrownBy(() -> service.getSummary(TODAY, TODAY.plusDays(1), "ALL"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        assertThatThrownBy(() -> service.getSummary(TODAY, TODAY.minusDays(1), "ALL"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void getProducts_includesZeroSalesProductsAndResolvesTop3SeriesAutomatically() {
        Category breadCat = Category.builder().categoryId(1).categoryName("菓子パン").productType("BREAD").sortOrder(1).build();
        Category drinkCat = Category.builder().categoryId(5).categoryName("ドリンク").productType("DRINK").sortOrder(5).build();

        Product melon = Product.builder().productId(1).category(breadCat).productName("メロンパン").productNameKana("めろんぱん").price(210).sortOrder(1).build();
        Product latte = Product.builder().productId(2).category(drinkCat).productName("カフェラテ").productNameKana("かふぇらて").price(420).sortOrder(2).build();
        Product unsold = Product.builder().productId(3).category(breadCat).productName("あんぱん").productNameKana("あんぱん").price(200).sortOrder(3).build();

        Order o1 = Order.builder()
                .orderId(1L).status("PAID").diningType("TAKE_OUT").paymentMethod("CASH")
                .paidAt(LocalDateTime.of(2026, 12, 14, 10, 0))
                .build();
        Order o2 = Order.builder()
                .orderId(2L).status("PAID").diningType("EAT_IN").paymentMethod("CARD")
                .paidAt(LocalDateTime.of(2026, 12, 15, 12, 0))
                .build();

        OrderDetail d1 = OrderDetail.builder().order(o1).product(melon).quantity(4).subtotal(840).build();
        OrderDetail d2 = OrderDetail.builder().order(o2).product(latte).quantity(2).subtotal(840).build();

        LocalDate from = LocalDate.of(2026, 12, 14);
        LocalDate to = LocalDate.of(2026, 12, 15);

        when(productRepository.findActiveProductsWithCategory(isNull()))
                .thenReturn(List.of(melon, latte, unsold));
        when(orderDetailRepository.findPaidDetailsInRange(
                eq(from.atStartOfDay()), eq(to.plusDays(1).atStartOfDay()), isNull()
        )).thenReturn(List.of(d1, d2));

        DashboardProductsResponse result = service.getProducts(
                from, to, "ALL", "AMOUNT", null, null, true
        );

        assertThat(result.getRanking()).hasSize(3);
        assertThat(result.getRanking().get(0).getProductId()).isEqualTo(1);
        assertThat(result.getRanking().get(1).getProductId()).isEqualTo(2);
        assertThat(result.getRanking().get(2).getProductId()).isEqualTo(3);
        assertThat(result.getRanking().get(2).getSalesAmount()).isEqualTo(0);
        assertThat(result.getRanking().get(2).getQuantity()).isEqualTo(0);

        assertThat(result.getSeries()).hasSize(2);
        assertThat(result.getSeries().get(0).getProductId()).isEqualTo(1);
        assertThat(result.getSeries().get(0).getSalesAmounts()).containsExactly(840, 0);
        assertThat(result.getSeries().get(1).getProductId()).isEqualTo(2);
        assertThat(result.getSeries().get(1).getSalesAmounts()).containsExactly(0, 840);
    }

    @Test
    void getProducts_moreThan5ProductIds_throwsValidationError() {
        assertThatThrownBy(() -> service.getProducts(
                TODAY, TODAY, "ALL", "AMOUNT", 10, "1,2,3,4,5,6", true
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }
}
