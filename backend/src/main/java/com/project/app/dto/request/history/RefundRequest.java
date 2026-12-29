package com.project.app.dto.request.history;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RefundRequest {

    @NotBlank(message = "返金理由を選択してください")
    @Pattern(regexp = "WRONG_ORDER|CUSTOMER|OTHER", message = "返金理由が不正です")
    private String reason;

    @Size(max = 100, message = "備考は100文字以内で入力してください")
    private String reasonNote;

    @NotNull(message = "商品がカウンターにあることを確認してチェックを入れてください")
    private Boolean confirmedAtCounter;
}
