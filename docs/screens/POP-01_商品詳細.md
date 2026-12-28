# POP-01 商品詳細

| Mục | Nội dung |
| :--- | :--- |
| Mục đích | Xem thông tin sản phẩm, chọn số lượng + ghi chú, thêm vào giỏ |
| Mở từ | `SCR-01` — bấm card sản phẩm còn hàng |
| Kích thước | Modal M (~560px) |
| API | Không gọi API (dùng dữ liệu `API-01` đã có) |

## 1. Bố cục
```
┌ 商品詳細 ─────────────────────── × ┐
│ [ảnh 4:3]                          │
│ [菓子パン] [残りわずか] [アルコール]    │
│ メロンパン                          │
│ サクサクのクッキー生地とふわふわの中身    │
│ ¥210 (税込)              在庫 3個    │
│ [−]             1             [+]  │
│            最大 3個まで              │
│ 備考（任意）                         │
│ [例：温めてください               ]   │
│                              0/50  │
│ [      カートに追加（¥210）        ]  │
└────────────────────────────────────┘
```

## 2. Hạng mục
| # | Hạng mục | Loại | Bắt buộc | Nội dung / Validation |
| :---: | :--- | :--- | :---: | :--- |
| 1 | Ảnh | Image | — | Không có ảnh → ảnh placeholder |
| 2 | Badge | Badge | — | Tên danh mục, `残りわずか` (tồn 1–5), `アルコール` |
| 3 | Tên, giá | Text | — | `¥210 (税込)` |
| 4 | `在庫 N個` | Text | — | Chỉ bánh. Đồ uống: không hiện |
| 5 | Mô tả | Text | — | `products.description`, tối đa 3 dòng, nằm giữa tên và giá |
| 6 | 数量 | Stepper | ✓ | Mặc định 1; min 1; max = tồn kho − số đã có trong giỏ (mọi dòng của SP này); đồ uống max 99 − số trong giỏ. Chỉ số nguyên |
| 7 | Helper | Text | — | Bình thường: xám `最大 N個まで`; đạt max: cam `在庫の上限です（最大 N個）`; gõ quá max: đỏ + viền đỏ |
| 8 | 備考（任意） | Input | — | Tối đa **50 ký tự**, placeholder `例：温めてください`, đếm `N/50`. Không có chip gợi ý. Trim khoảng trắng |
| 9 | `カートに追加（¥N）` | Primary | — | Rộng hết hàng (không có nút `キャンセル`). Số tiền = giá × số lượng, cập nhật theo stepper. Disabled khi số lượng không hợp lệ |

## 3. Sự kiện
| Sự kiện | Xử lý |
| :--- | :--- |
| Mở | Focus stepper; số lượng = 1, ghi chú trống |
| `+` / `−` / gõ số | Cập nhật số lượng, tiền ở nút, helper |
| `カートに追加` | Thêm vào giỏ theo quy tắc gộp dòng (SCR-01 §2.2), đóng, toast `〇〇 をN個追加しました` |
| `×` / `Esc` / bấm overlay | Đóng, không thêm |

## 4. Trường hợp đặc biệt
| Trường hợp | Xử lý |
| :--- | :--- |
| Giỏ đã chứa toàn bộ tồn kho (max = 0) | Stepper hiện `0`, cả `+ −` disabled, helper cam `在庫の上限です（最大 0個）`, nút thêm disabled |
| Polling cập nhật tồn kho khi popup đang mở | Không cập nhật trong popup; server kiểm tra lại khi 注文確定 |

## 5. Biến thể đã thiết kế
Mặc định · Có ghi chú (`温めてください 7/50`) · Đạt giới hạn tồn kho · Vượt giới hạn (lỗi đỏ) · Đồ uống có cồn.
