# POP-03 会計

| Mục | Nội dung |
| :--- | :--- |
| Mục đích | Nhận tiền (現金 / カード), chuyển đơn `未会計` → `会計済` |
| Mở từ | `POP-02` (sau 注文確定) · `POP-05` nút `会計へ →` (đơn 未会計) |
| Kích thước | Modal L, 2 cột |
| API | `API-06 GET /orders/{id}` (khi mở từ POP-05), `API-03 POST /orders/{id}/payment`, `API-04` (qua DLG-02) |
| Sang | `POP-04` 領収書 |

## 1. Bố cục
```
┌ お会計  No.0042 [未会計] ───────────────────────────── × ┐
│ 注文内容（左）                │ お支払い方法（右）            │
│ メロンパン ×2       ¥400      │ [💴 現金] [💳 カード]          │
│ カフェラテ ×1       ¥380      │ お預かり金額                   │
│ ...                         │ [¥ 2,000           ]         │
│ ご利用区分 テイクアウト          │ [ちょうど][¥1,000][¥5,000][¥10,000] │
│ 合計 6点          ¥1,470     │ お釣り            ¥530        │
│ うち消費税 ¥108               │                              │
├─────────────────────────────────────────────────────────┤
│ [注文取消]                                   [会計完了]   │
└─────────────────────────────────────────────────────────┘
```

## 2. Hạng mục
| # | Hạng mục | Loại | Bắt buộc | Nội dung / Validation |
| :---: | :--- | :--- | :---: | :--- |
| 1 | Tiêu đề | Text | — | `お会計` + `No.0042` + badge `未会計` |
| 2 | Danh sách món | List | — | Chỉ đọc, cuộn nếu dài |
| 3 | 合計 / うち消費税 | Text | — | Từ đơn đã lưu |
| 4 | お支払い方法 | Segmented lớn | ✓ | `現金` (mặc định) / `カード` |
| 5 | お預かり金額 | Input số | ✓ (現金) | Số nguyên ≥ 0, tối đa 7 chữ số, hiển thị dấu phẩy. Focus khi mở |
| 6 | Nút nhanh | Button | — | `ちょうど` (= tổng), `¥1,000`, `¥5,000`, `¥10,000` (đặt giá trị, không cộng dồn) |
| 7 | お釣り | Text | — | = tiền nhận − tổng; < 0 → đỏ `お預かり金額が不足しています（あと ¥N）` |
| 8 | Hướng dẫn thẻ | Alert info | — | Khi chọn `カード`: ẩn #5–#7, hiện `カード端末で決済を完了してから「会計完了」を押してください。` |
| 9 | `注文取消` | Danger outline (trái) | — | Mở `DLG-02` |
| 10 | `会計完了` | Primary | — | 現金: disabled khi trống hoặc thiếu tiền. カード: luôn enabled |

## 3. Sự kiện
| Sự kiện | Xử lý |
| :--- | :--- |
| Mở từ POP-02 | Dùng dữ liệu trả về + giỏ vừa xác nhận (hoặc gọi `API-06`) |
| Mở từ POP-05 (`会計へ →`) | Gọi `API-06` trước; đơn không còn `UNPAID` → **không mở POP-03**, tải lại POP-05 + khung cảnh báo (`R-17`, POP-05 §6) |
| `会計完了` | Gọi `API-03`. Thành công → đóng POP-03, mở `POP-04` (領収書) với nguồn mở tương ứng. Xung đột → `R-17` (đóng POP-03 → SCR-02 → POP-05 của đơn + cảnh báo), kể cả khi đang ở luồng SCR-01 |
| `×` / `Esc` / `注文取消` | Mở `DLG-02` (không đóng ngay). Bấm overlay: không làm gì |

## 4. Xử lý server (`API-03`)
- Khóa dòng `orders` (`FOR UPDATE`); `status != UNPAID` → `409 ORDER_STATUS_CONFLICT` (`data.currentStatus`).
- `order_date` khác hôm nay mà vẫn `UNPAID` (batch 23:59 lỗi) → **không cho 会計**, trả `409 ORDER_STATUS_CONFLICT` với `currentStatus = UNPAID` → FE theo `R-17` (POP-05 chỉ còn nút `注文取消`).
- 現金: `receivedAmount >= totalAmount`, nếu không → `400 INSUFFICIENT_AMOUNT`; lưu `received_amount`, `change_amount`.
- カード: `received_amount = total`, `change_amount = 0`.
- Cập nhật `status = PAID`, `payment_method`, `paid_at = now`.

Request: `{ "paymentMethod": "CASH", "receivedAmount": 2000 }` · Response: `{ "orderId": 1042, "status": "PAID", "changeAmount": 530, "paidAt": "2026-12-15T18:32:05+07:00" }`.

## 5. DLG-02 注文取消確認
Xem [DLG-02_注文取消確認.md](DLG-02_注文取消確認.md) (dùng chung với POP-05). Từ POP-03: `戻る` giữ số tiền đang nhập; `取消する` thành công → chuyển **SCR-02**.

> Vì sao 中断 = 取消: đơn đã trừ kho lúc 注文確定; nếu để đơn 未会計 treo thì bánh bị giữ. Vì vậy POP-03 không có cách đóng mà để đơn treo — nhân viên phải 会計 hoặc 取消. Đơn 未会計 chỉ còn sót lại khi lỗi mạng / tắt trình duyệt, và được xử lý từ SCR-02 (POP-05 → `会計へ` hoặc `注文取消`).

## 6. Lỗi
| Lỗi | Hành vi |
| :--- | :--- |
| `ORDER_STATUS_CONFLICT` | Theo `R-17` (POP-05 §6) |
| `INSUFFICIENT_AMOUNT` | Lỗi đỏ dưới ô お預かり金額, giữ dữ liệu |
| Mạng / 500 | Alert đỏ `通信エラーが発生しました。もう一度お試しください。`, giữ dữ liệu, không đóng popup |

## 7. Biến thể đã thiết kế
現金 (nhập đủ, có お釣り) · 現金 thiếu tiền · カード · DLG-02 trên nền POP-03.
