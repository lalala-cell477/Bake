package com.project.app.dto.response.order;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** API-02: Kết quả tạo đơn. */
@Getter
@Builder
public class CreateOrderResponse {

    private final Long orderId;
    private final String orderNo;
    private final String status;
    private final Integer totalAmount;
    private final Integer totalQuantity;
    /** Chỉ gồm mức thuế có trong đơn. */
    private final List<TaxItem> taxes;

    public record TaxItem(int rate, int target, int tax) {
    }
}
