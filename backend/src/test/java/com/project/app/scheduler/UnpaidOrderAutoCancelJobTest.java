package com.project.app.scheduler;

import com.project.app.entity.Order;
import com.project.app.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UnpaidOrderAutoCancelJobTest {

    @Mock
    private OrderRepository orderRepository;

    private Clock fixedClock;
    private UnpaidOrderAutoCancelJob job;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-12-15T14:59:00Z"), ZoneId.of("Asia/Tokyo"));
        job = new UnpaidOrderAutoCancelJob(orderRepository, fixedClock);
    }

    @Test
    void autoCancelAtEndOfDay_shouldCancelUnpaidOrdersWithoutTouchingPaid() {
        LocalDate today = LocalDate.now(fixedClock);
        Order unpaidOrder = Order.builder()
                .orderId(1L)
                .orderDate(today)
                .status("UNPAID")
                .build();
        Order alreadyPaid = Order.builder()
                .orderId(2L)
                .orderDate(today)
                .status("PAID")
                .build();

        when(orderRepository.findAllByStatusAndOrderDateLessThanEqual("UNPAID", today))
                .thenReturn(List.of(unpaidOrder, alreadyPaid));
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(unpaidOrder));
        when(orderRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(alreadyPaid));

        job.autoCancelUnpaidOrdersAtEndOfDay();

        assertThat(unpaidOrder.getStatus()).isEqualTo("CANCELLED");
        assertThat(unpaidOrder.getCancelType()).isEqualTo("AUTO");
        assertThat(unpaidOrder.getCancelledAt()).isEqualTo(LocalDateTime.now(fixedClock));
        verify(orderRepository).save(unpaidOrder);

        assertThat(alreadyPaid.getStatus()).isEqualTo("PAID");
        verify(orderRepository, never()).save(alreadyPaid);
    }
}
