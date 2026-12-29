package com.project.app.dto.request.history;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** API-03: Thanh toán đơn. receivedAmount chỉ dùng cho CASH, CARD thì bỏ qua. */
@Getter
@Setter
@NoArgsConstructor
public class PaymentRequest {

    @NotNull(message = "お支払い方法を選択してください。")
    @Pattern(regexp = "CASH|CARD", message = "お支払い方法が正しくありません。")
    private String paymentMethod;

    @Min(value = 0, message = "お預かり金額は0以上で入力してください。")
    @Max(value = 9_999_999, message = "お預かり金額は7桁以内で入力してください。")
    private Integer receivedAmount;
}
