package com.project.app.service;

import com.project.app.dto.response.order.MenuResponse;

public interface OrderCreateService {

    /** API-01: Menu bán hàng và tồn kho hôm nay. */
    MenuResponse getMenu();
}
