package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDetailItemResponse {

    private String productName;
    private Integer unitPrice;
    private Integer quantity;
    private Integer taxRate;
    private Integer amount;
    private String note;
}
