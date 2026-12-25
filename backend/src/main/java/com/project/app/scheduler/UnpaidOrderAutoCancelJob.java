package com.project.app.scheduler;

import com.project.app.entity.Order;
import com.project.app.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * R-16: Tự động hủy đơn UNPAID lúc 23:59 (cancel_type = AUTO, KHÔNG hoàn kho)
 * và chạy bù khi khởi động server cho các đơn UNPAID ngày trước.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UnpaidOrderAutoCancelJob {

    private final OrderRepository orderRepository;
    private final Clock clock;

    @Scheduled(cron = "0 59 23 * * *", zone = "${bakery.time-zone:}")
    @Transactional
    public void autoCancelUnpaidOrdersAtEndOfDay() {
        LocalDate today = LocalDate.now(clock);
        List<Order> unpaidOrders = orderRepository.findAllByStatusAndOrderDateLessThanEqual("UNPAID", today);
        int cancelledCount = cancelOrdersIndividually(unpaidOrders);
        log.info("[Batch 23:59] Auto-cancelled {} UNPAID order(s) with order_date <= {}", cancelledCount, today);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void autoCancelPastUnpaidOrdersOnStartup() {
        LocalDate today = LocalDate.now(clock);
        List<Order> pastUnpaidOrders = orderRepository.findAllByStatusAndOrderDateLessThan("UNPAID", today);
        int cancelledCount = cancelOrdersIndividually(pastUnpaidOrders);
        if (cancelledCount > 0) {
            log.info("[Startup Catch-up] Auto-cancelled {} past UNPAID order(s) with order_date < {}", cancelledCount, today);
        }
    }

    private int cancelOrdersIndividually(List<Order> candidates) {
        LocalDateTime now = LocalDateTime.now(clock);
        int count = 0;
        for (Order candidate : candidates) {
            orderRepository.findByIdForUpdate(candidate.getOrderId()).ifPresent(locked -> {
                if ("UNPAID".equals(locked.getStatus())) {
                    locked.setStatus("CANCELLED");
                    locked.setCancelType("AUTO");
                    locked.setCancelledAt(now);
                    orderRepository.save(locked);
                }
            });
            count++;
        }
        return count;
    }
}
