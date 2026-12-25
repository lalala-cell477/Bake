# POP-02 注文確定

| Mục | Nội dung |
| :--- | :--- |
| Mục đích | Đọc lại đơn cho khách, chốt đơn: **trừ kho + tạo đơn `未会計`** |
| Mở từ | `SCR-01` — nút `注文確定へ →` |
| Kích thước | Modal L (~760px) |
| API | `API-02 POST /orders` |
| Sang | `POP-03` 会計 (thành công) |

## 1. Bố cục
```
┌ 注文内容の確認 ─────────────────────────── × ┐
│ ご利用区分：テイクアウト                          │
│ 商品名            単価    数量   税率   小計      │
│ メロンパン          ¥200    2    8%    ¥400     │
│  ✎ 温めてください                                │
│ カフェラテ          ¥380    1    8%    ¥380     │
│ ...                                            │
├────────────────────────────────────────────────┤
│ 合計 6点                         ¥1,470        │
│ (8%対象 ¥1,470  消費税 ¥108)                     │
│ うち消費税 ¥108                                  │
├────────────────────────────────────────────────┤
│ [戻る]                          [注文確定]       │
└────────────────────────────────────────────────┘
```

## 2. Hạng mục
| # | Hạng mục | Nội dung |
| :---: | :--- | :--- |
| 1 | ご利用区分 | `イートイン` / `テイクアウト` (chỉ hiển thị, đổi ở SCR-01) |
| 2 | Bảng món | 商品名 (+ ghi chú), 単価, 数量, 税率 (`8%`/`10%`), 小計. Cuộn nếu > 8 dòng |
| 3 | 合計 | `N点` + tổng tiền |
| 4 | Dòng thuế | Theo từng mức có trong đơn: `(8%対象 ¥N 消費税 ¥N)`, `(10%対象 ¥N 消費税 ¥N)` |
| 5 | `うち消費税` | Tổng thuế |
| 6 | Alert | Chỉ hiện khi có lỗi (xem §4) |
| 7 | `戻る` | Đóng, về SCR-01, giữ giỏ |
| 8 | `注文確定` | Gọi `API-02`; loading khi gửi |

## 3. Xử lý server (`API-02`) — 1 transaction
1. Kiểm tra giờ: イートイン sau 20:30 → `EAT_IN_CLOSED`; có đồ uống có cồn trước 17:00 → `ALCOHOL_NOT_AVAILABLE`; đồ uống `sold_out_date = hôm nay` → `PRODUCT_SOLD_OUT`.
2. `SELECT … FOR UPDATE` các dòng `daily_stocks` hôm nay của bánh trong đơn (sắp theo `product_id` để tránh deadlock).
3. Thiếu hàng → rollback, trả `STOCK_SHORTAGE` + số còn lại từng sản phẩm.
4. Trừ kho; cấp `order_no` = max(order_no hôm nay) + 1.
5. Insert `orders` (`status = UNPAID`, `ordered_at`, totals, target/tax từng mức) + `order_details` (snapshot tên, giá, thuế suất, ghi chú).
6. Trả về `orderId`, `orderNo`, tổng tiền.

Giá, thuế **server tự tính lại** từ DB; không tin số client gửi.

## 4. Lỗi & hành vi
| errorCode | Hành vi trên POP-02 |
| :--- | :--- |
| `STOCK_SHORTAGE` | Tự giảm số lượng trong giỏ về số còn lại (về 0 → xóa dòng). Alert cam: `他の端末で販売されたため、在庫に合わせて数量を変更しました。内容をお客様にご確認ください。` Dòng bị đổi tô cam + nhãn `3→1` / `売切のため削除しました`. Tổng tiền tính lại. Nhân viên bấm `注文確定` lần nữa. Giỏ trống → nút disabled |
| `EAT_IN_CLOSED` | Alert đỏ `20:30以降はイートインをご利用いただけません。テイクアウトに変更してください。` → `戻る` đổi ở SCR-01 |
| `ALCOHOL_NOT_AVAILABLE` | Alert đỏ `アルコールは17:00から販売できます。カートから削除しました。`, xóa các dòng đó khỏi giỏ (`data.productIds`), tính lại tổng |
| `PRODUCT_SOLD_OUT` | Alert đỏ `売切の商品が含まれていたため、カートから削除しました。`, xóa các dòng đó khỏi giỏ, tính lại tổng |
| Lỗi mạng / 500 | Alert đỏ `通信エラーが発生しました。もう一度お試しください。`, giữ nguyên giỏ |

## 5. Thành công
- Xóa giỏ (store + sessionStorage), ご利用区分 về `テイクアウト`.
- Đóng POP-02, mở **POP-03** với `orderId`.
- Gọi lại `API-14` (badge 未会計 +1).

## 6. API-02
Request:
```json
{ "diningType": "TAKE_OUT",
  "items": [{ "productId": 12, "quantity": 2, "note": "温めてください" }, { "productId": 41, "quantity": 1, "note": null }] }
```
Response `201`:
```json
{ "orderId": 1042, "orderNo": "0042", "status": "UNPAID", "totalAmount": 1470, "totalQuantity": 6 }
```
Lỗi `STOCK_SHORTAGE` `data`: `{ "shortages": [{ "productId": 12, "requested": 3, "available": 1 }] }`.

## 7. Biến thể đã thiết kế
Mặc định (テイクアウト, 8%) · イートイン (10%) · Có đồ uống có cồn (dòng 8% + 10%) · Cảnh báo thiếu hàng tự điều chỉnh.
