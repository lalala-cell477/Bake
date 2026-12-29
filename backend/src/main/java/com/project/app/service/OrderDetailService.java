package com.project.app.service;

import com.project.app.dto.response.OrderDetailResponse;

public interface OrderDetailService {

    OrderDetailResponse getOrderDetail(Long orderId);
}
