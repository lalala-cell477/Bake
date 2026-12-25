# DLG-01 カートクリア

| Mục | Nội dung |
| :--- | :--- |
| Mục đích | Xác nhận trước khi xóa toàn bộ giỏ hàng |
| Mở từ | `SCR-01` — nút `クリア` ở panel giỏ (disabled khi giỏ trống) |
| Loại / Kích thước | Danger · Dialog S (400px) — style theo Design Definition 6.11 |
| API | Không gọi API (giỏ chỉ ở client: Pinia store + `sessionStorage`) |
| Chức năng | `F-05` |

## 1. Bố cục
```
┌──────────────────────────────────┐
│               (🗑)                │  icon đỏ trên nền #FDECEC
│       カートを空にしますか？         │
│ カート内の商品（6点）がすべて削除されます。│
│                                  │
│  [ キャンセル ]    [ クリアする ]     │  2 nút bằng nhau
└──────────────────────────────────┘
```

## 2. Hạng mục
| # | Hạng mục | Nội dung |
| :---: | :--- | :--- |
| 1 | Icon | `🗑` đỏ, nền tròn `#FDECEC` |
| 2 | Tiêu đề | `カートを空にしますか？` |
| 3 | Nội dung | `カート内の商品（N点）がすべて削除されます。` — `N` = tổng số lượng mọi dòng giỏ (giống `合計 N点`) |
| 4 | `キャンセル` | Secondary (trái) |
| 5 | `クリアする` | Danger (phải) |

Không có nút `×`. Không có ô nhập.

## 3. Sự kiện
| Sự kiện | Xử lý |
| :--- | :--- |
| Mở | Focus nút `キャンセル` (tránh xóa nhầm khi bấm Enter) |
| `キャンセル` / `Esc` | Đóng, giữ nguyên giỏ |
| Bấm overlay | Không làm gì |
| `クリアする` | Xóa giỏ (store + `sessionStorage`), ご利用区分 về `テイクアウト`, đóng DLG, toast `カートを空にしました` |

## 4. Trường hợp đặc biệt
- Đang mở DLG-01 mà polling `API-01` chạy: không ảnh hưởng (polling không sửa giỏ, xem SCR-01 §3).
- Không có lỗi API (không gọi server).

## 5. Biến thể đã thiết kế
DLG-01 trên nền SCR-01 (giỏ có hàng).
