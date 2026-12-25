package com.project.app.service.impl;

import com.project.app.entity.OrderSequence;
import com.project.app.repository.OrderSequenceRepository;
import com.project.app.service.OrderSequenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class OrderSequenceServiceImpl implements OrderSequenceService {

    private final OrderSequenceRepository orderSequenceRepository;

    @Override
    @Transactional
    public int nextOrderNo(LocalDate orderDate) {
        OrderSequence sequence = orderSequenceRepository.findByOrderDateForUpdate(orderDate)
                .orElseGet(() -> OrderSequence.builder()
                        .orderDate(orderDate)
                        .lastNo(0)
                        .build());

        int nextNo = sequence.getLastNo() + 1;
        sequence.setLastNo(nextNo);
        orderSequenceRepository.save(sequence);
        return nextNo;
    }

    @Override
    public String formatOrderNo(int orderNo) {
        return String.format("%04d", orderNo);
    }
}
