# POP-02 注文確定

| Mục | Nội dung |
| :--- | :--- |
| Mục đích | Đọc lại đơn cho khách, chốt đơn: **trừ kho + tạo đơn `未会計`** |
| Mở từ | `SCR-01` — nút `注文確定へ →` |
| Kích thước | Modal L (~760px) |
| API | `API-02 POST /orders` |
| Sang | `POP-03` 会計 (thành công). Khi chưa có POP-03: xem §5 |

## 1. Bố cục
```
┌ 注文確定 ───────────────────────────────── × ┐
│ ご利用区分                      [テイクアウト]   │
│ 商品名                  単価    数量     小計   │
│ メロンパン               ¥210     2     ¥420   │
│  ✎ 温めてください                              │
│ カフェラテ               ¥420     1     ¥420   │
│ ...                                          │
│                                    点数 3点   │
│                           合計 ¥840 (税込)    │
│                    8%対象 ¥840  消費税 ¥62    │
│ ⓘ 確定すると在庫から引き当てられます。           │
│   お会計前であれば取消できます。                 │
├──────────────────────────────────────────────┤
│                          [戻る] [✓ 注文確定]   │
└──────────────────────────────────────────────┘
```

## 2. Hạng mục
| # | Hạng mục | Nội dung |
| :---: | :--- | :--- |
| 1 | ご利用区分 | `イートイン` / `テイクアウト` (chỉ hiển thị, đổi ở SCR-01) |
| 2 | Bảng món | 商品名 (+ ghi chú), 単価, 数量, 小計. Cuộn trong bảng nếu > 8 dòng. Không có cột 税率. Giá lấy theo menu mới nhất (`API-01`), không theo giá lúc bỏ vào giỏ |
| 3 | 点数 / 合計 | `点数 N点`, `合計 ¥N (税込)`, căn phải |
| 4 | Dòng thuế | Chỉ hiện mức có trong đơn: `8%対象 ¥N 消費税 ¥N`, `10%対象 ¥N 消費税 ¥N`. Công thức `R-01`, `R-02` |
| 5 | Dòng hướng dẫn | `ⓘ 確定すると在庫から引き当てられます。お会計前であれば取消できます。` |
| 6 | Alert | Chỉ hiện khi có lỗi (xem §4) |
| 7 | `戻る` | Bên phải, cạnh `注文確定`. Đóng, về SCR-01, giữ giỏ, tải lại menu ngay |
| 8 | `注文確定` | Icon ✓. Gọi `API-02`. Disabled khi giỏ trống |

**Thao tác**
- Mở popup: focus `戻る`. `×` và `Esc` = `戻る`. Bấm overlay không đóng.
- Đang gửi: `注文確定` hiện loading; khóa cả `戻る`, `×`, `Esc` để không tạo trùng đơn.
- Polling `API-01` của SCR-01 tạm dừng khi popup đang mở.

## 3. Xử lý server (`API-02`) — 1 transaction
1. Tìm sản phẩm; sản phẩm hoặc danh mục đã xóa → `RESOURCE_NOT_FOUND` + `productIds`.
2. Kiểm tra giờ: イートイン từ 20:30 → `EAT_IN_CLOSED`; có đồ uống có cồn trước 17:00 → `ALCOHOL_NOT_AVAILABLE`; đồ uống `sold_out_date = hôm nay` → `PRODUCT_SOLD_OUT`.
3. Gộp số lượng theo `product_id`, `SELECT … FOR UPDATE` các dòng `daily_stocks` hôm nay của bánh trong đơn (sắp theo `product_id` để tránh deadlock). Không có dòng = tồn 0.
4. Thiếu hàng → rollback, trả `STOCK_SHORTAGE` + số còn lại của mọi sản phẩm thiếu.
5. Trừ kho; cấp `order_no` từ bảng `order_sequences` (`R-13`).
6. Insert `orders` (`status = UNPAID`, `ordered_at`, totals, target/tax từng mức) + `order_details` (snapshot tên, giá, thuế suất, ghi chú).
7. Trả về `orderId`, `orderNo`, tổng tiền, thuế từng mức.

Giá, thuế **server tự tính lại** từ DB; không tin số client gửi.

## 4. Lỗi & hành vi
| errorCode | Hành vi trên POP-02 |
| :--- | :--- |
| `STOCK_SHORTAGE` | Tự giảm số lượng trong giỏ về số còn lại (về 0 → xóa dòng). Alert cam: `他の端末で販売されたため、在庫に合わせて数量を変更しました。内容をお客様にご確認ください。` Dòng bị đổi tô cam + nhãn `3→1` / `売切のため削除しました`. Tổng tiền tính lại. Nhân viên bấm `注文確定` lần nữa. Giỏ trống → nút disabled |
| `EAT_IN_CLOSED` | Alert đỏ `20:30以降はイートインをご利用いただけません。テイクアウトに変更してください。`, khóa `注文確定`. `戻る` → SCR-01 tải lại menu và tự chuyển `テイクアウト` |
| `ALCOHOL_NOT_AVAILABLE` | Alert đỏ `アルコールは17:00から販売できます。カートから削除しました。`, xóa các dòng đó khỏi giỏ (`data.productIds`), tính lại tổng |
| `PRODUCT_SOLD_OUT` | Alert đỏ `売切の商品が含まれていたため、カートから削除しました。`, xóa các dòng đó khỏi giỏ (`data.productIds`), tính lại tổng |
| `RESOURCE_NOT_FOUND` | Alert đỏ `販売を終了した商品が含まれていたため、カートから削除しました。`, xóa các dòng đó khỏi giỏ (`data.productIds`), tính lại tổng |
| Lỗi mạng / 500 / lỗi khác | Alert đỏ `通信エラーが発生しました。もう一度お試しください。`, giữ nguyên giỏ |

- **Cùng bánh nhưng nhiều dòng ghi chú:** giữ dòng trên, giảm từ dòng dưới lên. VD 2 + 1, còn 1 → dòng dưới bị xóa, dòng trên `2→1`.
- Giỏ ở SCR-01 và popup luôn khớp nhau sau khi điều chỉnh.
- **Giới hạn đã biết:** mất mạng sau khi server đã tạo đơn mà client chưa nhận được phản hồi thì bấm lại sẽ tạo đơn thứ 2. Cần kiểm tra `注文履歴` (đơn `未会計`) trước khi bấm lại.

## 5. Thành công
- Xóa giỏ (state + `sessionStorage`), ご利用区分 về `テイクアウト`.
- Đóng POP-02, mở **POP-03** với `orderId`.
- **Tạm thời khi chưa có POP-03:** đóng POP-02, hiện toast `注文を確定しました（No.0042）`.
- Gọi lại `API-01` (tồn kho) và `API-14` (badge 未会計 +1).

## 6. API-02
Request (`note` tối đa 50 ký tự, trim, rỗng → `null`):
```json
{ "diningType": "TAKE_OUT",
  "items": [{ "productId": 12, "quantity": 2, "note": "温めてください" }, { "productId": 51, "quantity": 1, "note": null }] }
```
Response `201`:
```json
{ "orderId": 1042, "orderNo": "0042", "status": "UNPAID", "totalAmount": 1470, "totalQuantity": 6,
  "taxes": [{ "rate": 8, "target": 1470, "tax": 108 }] }
```
Lỗi `STOCK_SHORTAGE` `data`: `{ "shortages": [{ "productId": 12, "requested": 3, "available": 1 }] }`.
Lỗi `ALCOHOL_NOT_AVAILABLE`, `PRODUCT_SOLD_OUT`, `RESOURCE_NOT_FOUND` `data`: `{ "productIds": [57] }`.

## 7. Biến thể đã thiết kế
Mặc định (テイクアウト, 8%) · イートイン (10%) · Có đồ uống có cồn (8% + 10%) · Cảnh báo thiếu hàng tự điều chỉnh.
