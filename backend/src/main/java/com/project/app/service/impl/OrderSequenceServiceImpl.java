package com.project.app.service.impl;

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
        // Tăng trước rồi mới đọc: đọc trước khi dòng tồn tại sẽ deadlock lúc 2 máy cùng tạo đơn đầu ngày
        orderSequenceRepository.incrementLastNo(orderDate);
        return orderSequenceRepository.findByOrderDateForUpdate(orderDate).orElseThrow().getLastNo();
    }

    @Override
    public String formatOrderNo(int orderNo) {
        return String.format("%04d", orderNo);
    }
}
