package com.project.app.dto.request.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/** API-02: Xác nhận đơn hàng. Không nhận giá và thuế từ client (R-01). */
@Getter
@Setter
@NoArgsConstructor
public class CreateOrderRequest {

    @NotNull(message = "ご利用区分を選択してください。")
    @Pattern(regexp = "EAT_IN|TAKE_OUT", message = "ご利用区分が正しくありません。")
    private String diningType;

    @NotEmpty(message = "商品を選択してください。")
    private List<@NotNull(message = "商品を指定してください。") @Valid OrderItemRequest> items;
}
