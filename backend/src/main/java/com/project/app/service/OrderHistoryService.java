package com.project.app.service;

import com.project.app.dto.response.OrderHistoryListResponse;

public interface OrderHistoryService {

    OrderHistoryListResponse getOrderHistory(
            String date,
            String status,
            String diningType,
            String paymentMethod,
            String orderNo,
            Integer page,
            Integer size
    );
}
