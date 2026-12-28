package com.project.app.service.impl;

import com.project.app.entity.OrderSequence;
import com.project.app.repository.OrderSequenceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderSequenceServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    @Mock
    private OrderSequenceRepository orderSequenceRepository;
    @InjectMocks
    private OrderSequenceServiceImpl orderSequenceService;

    @Test
    void nextOrderNo_shouldIncrementBeforeReading() {
        when(orderSequenceRepository.findByOrderDateForUpdate(TODAY))
                .thenReturn(Optional.of(OrderSequence.builder().orderDate(TODAY).lastNo(1).build()));

        assertThat(orderSequenceService.nextOrderNo(TODAY)).isEqualTo(1);

        InOrder order = inOrder(orderSequenceRepository);
        order.verify(orderSequenceRepository).incrementLastNo(TODAY);
        order.verify(orderSequenceRepository).findByOrderDateForUpdate(TODAY);
    }

    @Test
    void formatOrderNo_shouldPadToFourDigits() {
        assertThat(orderSequenceService.formatOrderNo(1)).isEqualTo("0001");
        assertThat(orderSequenceService.formatOrderNo(42)).isEqualTo("0042");
    }
}
