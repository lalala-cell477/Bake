package com.project.app.service;

import com.project.app.dto.request.order.CreateOrderRequest;
import com.project.app.dto.response.order.CreateOrderResponse;
import com.project.app.dto.response.order.MenuResponse;

public interface OrderCreateService {

    /** API-01: Menu bán hàng và tồn kho hôm nay. */
    MenuResponse getMenu();

    /** API-02: Trừ kho và tạo đơn UNPAID trong 1 transaction. */
    CreateOrderResponse createOrder(CreateOrderRequest request);
}
