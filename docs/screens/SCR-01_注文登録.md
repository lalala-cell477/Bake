# SCR-01 注文登録

| Mục | Nội dung |
| :--- | :--- |
| Mục đích | Nhân viên chọn bánh / đồ uống cho khách, tạo giỏ hàng, chuyển sang xác nhận đơn |
| Route đề xuất | `/` hoặc `/order` |
| API | `API-01 GET /products/menu`, `API-15` giờ server |
| Mở popup | `POP-01` (bấm card), `POP-02` (注文確定へ), `DLG-01` (クリア) |
| Giỏ hàng | Lưu ở Pinia store (`cartStore`) + `sessionStorage` để F5 không mất. Giỏ **không** giữ hàng trong kho |

## 1. Bố cục
```
┌ COM-01 ────────────────────────────────────────────────────────────────────┐
├──────────────────────────────────────────────────────┬─────────────────────┤
│ [🔍 商品名で検索（ひらがな可）]                           │ 注文内容   [クリア]   │
│ 商品をタップして注文に追加                                │ [イートイン|テイクアウト]│
│ [すべて][食事パン][菓子パン][調理パン・惣菜パン][その他][ドリンク] │ ─ dòng giỏ ─         │
│ ┌card┐┌card┐┌card┐┌card┐┌card┐┌card┐                    │ 合計 6点   ¥1,470   │
│ └────┘└────┘└────┘└────┘└────┘└────┘ (cuộn trong vùng này) │ うち消費税 ¥108       │
│                                                      │ [ 注文確定へ → ]      │
└──────────────────────────────────────────────────────┴─────────────────────┘
```

## 2. Hạng mục

### 2.1. Vùng sản phẩm (trái)
| # | Hạng mục | Loại | Nội dung |
| :---: | :--- | :--- | :--- |
| 1 | Ô tìm kiếm | Input | Placeholder `商品名で検索（ひらがな可）`; tìm theo `product_name` và `product_name_kana` (chứa, không phân biệt hiragana/katakana); kết hợp với chip đang chọn |
| 2 | Gợi ý | Text | `商品をタップして注文に追加` |
| 3 | Chip phân loại | Chip (chọn 1) | `すべて`(mặc định) · `食事パン` · `菓子パン` · `調理パン・惣菜パン` · `その他` · `ドリンク` |
| 4 | Lưới card | Card | Ảnh, tên, `¥230 (税込)`, `在庫 3` (bánh) / `ドリンク`. Badge: `残りわずか` (1–5), `売切`, `アルコール`, `カート N` |
| 5 | Empty | Text | `該当する商品がありません` khi lọc không ra |

**Thứ tự card:** theo `sort_order` của category rồi sản phẩm; card `売切` luôn xuống **cuối**.
**Ẩn:** đồ uống có cồn trước 17:00 (theo giờ server). Đến 17:00 tự hiện ở lần polling kế tiếp.

### 2.2. Panel giỏ hàng (phải, 420px)
| # | Hạng mục | Loại | Nội dung |
| :---: | :--- | :--- | :--- |
| 6 | Tiêu đề `注文内容` + nút `クリア` | Text / Button | `クリア` disabled khi giỏ trống; bấm → `DLG-01` |
| 7 | `イートイン｜テイクアウト` | Segmented | Mặc định `テイクアウト`. Sau 20:30: `イートイン` disabled + tự chuyển `テイクアウト` |
| 8 | Dòng giỏ | List | Tên SP, ghi chú `✎ 温めてください` (nếu có), đơn giá, stepper `− N +`, thành tiền, `×` xóa dòng |
| 9 | Empty | Text | Icon giỏ + `商品を選択してください` |
| 10 | `合計 N点` | Text | Tổng số lượng mọi dòng |
| 11 | Tổng tiền | Text | `¥1,470` (Price XL) |
| 12 | `うち消費税 ¥N` | Text | Tính theo `R-01`, `R-02` với ご利用区分 đang chọn |
| 13 | `注文確定へ →` | Primary | Disabled khi giỏ trống → mở `POP-02` |

**Gộp dòng:** cùng `product_id` **và** cùng ghi chú → cộng số lượng vào dòng cũ; khác ghi chú → dòng mới.
**Stepper trong giỏ:** min 1 (muốn bỏ thì bấm `×`), max = tồn kho − số lượng của SP đó ở dòng khác (đồ uống 99). Đạt max → `+` disabled.

## 3. Sự kiện
| Sự kiện | Xử lý |
| :--- | :--- |
| Mở màn | Gọi `API-01`; khôi phục giỏ từ `sessionStorage` |
| Polling 15 giây | Gọi lại `API-01`: cập nhật `在庫`, badge, ẩn/hiện đồ uống có cồn. Nếu SP trong giỏ thành `売切` / thiếu → chỉ **cảnh báo** trên dòng giỏ (chữ cam `在庫が不足しています`), không tự sửa giỏ (sửa khi 注文確定) |
| Bấm card (còn hàng) | Mở `POP-01` |
| Bấm card `売切` | Không làm gì (cursor not-allowed) |
| `POP-01` → `カートに追加` | Thêm vào giỏ, đóng popup, toast `〇〇 をN個追加しました` |
| Bấm `×` dòng giỏ | Xóa ngay (không hỏi) |
| `クリア` | Mở `DLG-01` |
| Đổi ご利用区分 | Tính lại thuế |
| `注文確定へ →` | Mở `POP-02` |

## 4. DLG-01 カートクリア
Xem [DLG-01_カートクリア.md](DLG-01_カートクリア.md).

## 5. Biến thể đã thiết kế (Stitch)
| Biến thể | Mô tả |
| :--- | :--- |
| Mặc định | Giỏ có hàng, tab `すべて` |
| Giỏ trống | Empty state, nút `注文確定へ` disabled |
| Sau 20:30 | `イートイン` disabled |
| Lọc + tìm kiếm | Chip `菓子パン` + từ khóa |
| Có card 残りわずか / 売切 / カート N | — |
| DLG-01 | Hộp thoại xóa giỏ |

## 6. API-01 Response
```json
{
  "serverTime": "2026-12-15T18:30:12+07:00",
  "eatInAvailable": true,
  "categories": [{ "categoryId": 1, "categoryName": "食事パン", "productType": "BREAD", "sortOrder": 1 }],
  "products": [{
    "productId": 12, "categoryId": 2, "productName": "メロンパン", "productNameKana": "めろんぱん",
    "price": 200, "isDrink": false, "isAlcohol": false, "imagePath": "/images/melonpan.jpg",
    "description": "外はサクサク、中はふんわり。", "stockQuantity": 3, "status": "LOW_STOCK"
  }]
}
```
`status`: `NORMAL` / `LOW_STOCK` / `SOLD_OUT`. Đồ uống: `stockQuantity = null`. Đồ uống có cồn không được trả về trước 17:00.
