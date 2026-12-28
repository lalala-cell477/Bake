package com.project.app.dto.response.order;

import java.util.List;

/** API-02: data của lỗi STOCK_SHORTAGE, gồm mọi SP thiếu hàng. */
public record StockShortageResponse(List<Shortage> shortages) {

    public record Shortage(Integer productId, int requested, int available) {
    }
}
