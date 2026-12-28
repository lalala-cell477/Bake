package com.project.app.dto.request.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class OrderItemRequest {

    @NotNull(message = "商品を指定してください。")
    private Integer productId;

    @NotNull(message = "数量を入力してください。")
    @Min(value = 1, message = "数量は1〜99で入力してください。")
    @Max(value = 99, message = "数量は1〜99で入力してください。")
    private Integer quantity;

    @Size(max = 50, message = "備考は50文字以内で入力してください。")
    private String note;

    /** Cắt khoảng trắng ngay lúc nhận để kiểm tra 50 ký tự trên nội dung thật; rỗng thì là null. */
    public void setNote(String note) {
        this.note = note == null || note.isBlank() ? null : note.strip();
    }
}
