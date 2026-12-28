package com.project.app.service.impl;

import com.project.app.config.BakeryProperties;
import com.project.app.dto.response.dashboard.HeaderBadgesResponse;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    private final BakeryProperties bakeryProperties = new BakeryProperties();

    private DashboardServiceImpl serviceAt(String instant) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneId.of("Asia/Tokyo"));
        return new DashboardServiceImpl(orderRepository, productRepository, bakeryProperties, clock);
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
        // UTC vẫn là 15/12 nhưng giờ server (Tokyo) đã sang 16/12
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
}
