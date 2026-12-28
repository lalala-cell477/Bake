package com.project.app.service.impl;

import com.project.app.config.BakeryProperties;
import com.project.app.dto.response.dashboard.HeaderBadgesResponse;
import com.project.app.dto.response.dashboard.ServerTimeResponse;
import com.project.app.repository.OrderRepository;
import com.project.app.repository.ProductRepository;
import com.project.app.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    private static final String STATUS_UNPAID = "UNPAID";

    private final OrderRepository orderRepository;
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

    private OffsetDateTime currentServerTime() {
        return OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
