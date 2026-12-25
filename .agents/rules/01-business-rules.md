---
trigger: always_on
---

# Business Rules & Domain Invariants (`R-01` ~ `R-17`)

> **Phạm vi áp dụng:** Bắt buộc enforce 100% tại **Backend (Java 21 / Spring Boot)** và đồng bộ validation UX tại **Frontend (ReactJS JavaScript)**. Mọi lỗi trả về theo chuẩn `ApiResponse` (`success: false`, `errorCode`, `message`, `data`).

## 1. Tiền & Thuế (`R-01`, `R-02`)

### R-01: Giá đã gồm thuế (`税込`), thuế tách ngược làm tròn xuống
- `products.price` là giá đã gồm thuế, dùng chung cho cả `イートイン` và `テイクアウト`.
- Thuế tính **1 lần trên tổng từng mức thuế** trong 1 đơn (không tính từng dòng rồi cộng), làm tròn xuống bằng **phép chia số nguyên** (cấm dùng `double`/`float`):
  ```text
  subtotal         = unit_price * quantity
  target_amount_8  = SUM(subtotal WHERE tax_rate == 8)
  target_amount_10 = SUM(subtotal WHERE tax_rate == 10)
  tax_amount_8     = target_amount_8  * 8  / 108
  tax_amount_10    = target_amount_10 * 10 / 110
  total_amount     = target_amount_8 + target_amount_10
  ```
- Server **luôn tự tính lại** giá và thuế từ DB, không tin số Client gửi.

### R-02: Thuế suất & Snapshot
- `TAKE_OUT` (bánh, đồ uống không cồn): **8%**.
- `EAT_IN` (mọi sản phẩm): **10%**.
- Đồ uống có cồn (`is_alcohol = 1`), kể cả `TAKE_OUT`: **luôn 10%**.
- Thuế suất, `product_name`, `unit_price` được chốt và lưu **snapshot** vào `order_details` lúc `注文確定` (`API-02`).

## 2. Tồn kho & Nhập kho (`R-03`, `R-04`, `R-05`, `R-11`)

- **`R-05` (Tồn kho theo ngày):** `daily_stocks` chỉ dành cho **bánh (`BREAD`)**. Không có dòng hôm nay -> tồn `= 0` (không mang sang ngày sau). Trạng thái: `0` -> `SOLD_OUT` (`売切`), `1..5` -> `LOW_STOCK` (`残りわずか` / `要発注`), `>= 6` -> `NORMAL` (`通常`). Ngưỡng `5` cấu hình tại `bakery.low-stock-threshold`.
- **`R-03` (Trừ kho lúc `注文確定`):** Trong 1 `@Transactional`, gộp số lượng theo `productId`, `SELECT ... FOR UPDATE` các dòng `daily_stocks` hôm nay theo **`product_id ASC`** (chống deadlock). Thiếu bất kỳ bánh nào -> rollback toàn bộ, ném `409 STOCK_SHORTAGE` kèm `shortages[]` của mọi SP thiếu. `quantity` không bao giờ âm.
- **`R-04` (Đồ uống):** Không có dòng `daily_stocks`, stepper max `99`. `products.sold_out_date == hôm nay` -> `SOLD_OUT`, khác hoặc `NULL` -> `ON_SALE` (qua ngày tự mở lại). Đơn mới chứa đồ uống `売切` -> `422 PRODUCT_SOLD_OUT`.
- **`R-11` (Nhập kho):** Chỉ bánh (`BREAD`), chỉ hôm nay, mỗi dòng `1 <= quantity <= 30` (cấu hình `bakery.stock-in-max`), không trùng `productId`, **all-or-nothing**. Insert `stock_ins` + upsert `daily_stocks` trong 1 transaction.

## 3. Giờ bán & Múi giờ Server (`R-06`, `R-07`, `R-14`)

- **`R-14` (Giờ server):** Mọi mốc giờ lấy từ bean **`Clock`** (`LocalDate.now(clock)`, `LocalTime.now(clock)`), cấm gọi `now()` không tham số. Cấu hình `bakery.time-zone: ${APP_TIME_ZONE:}` (để trống = múi giờ hệ điều hành của máy server). FE đọc `serverTime` từ API để tính độ lệch, không dùng giờ trình duyệt.
- **`R-06` (`イートイン` đến `20:30`):** Từ `20:30` trở đi (`bakery.eat-in-close-time`), `SCR-01` khóa `イートイン` và tự chuyển `テイクアウト`; server nhận `EAT_IN` -> `422 EAT_IN_CLOSED`.
- **`R-07` (Đồ uống có cồn từ `17:00`):** Trước `17:00` (`bakery.alcohol-start-time`), `API-01` không trả SP có `is_alcohol = 1`; `API-02` nhận SP có cồn -> `422 ALCOHOL_NOT_AVAILABLE` (`data.productIds`).

## 4. Đơn hàng, Hủy đơn & Hoàn tiền (`R-08`, `R-09`, `R-10`, `R-13`, `R-16`)

- **`R-08` (Trạng thái đơn):** Chỉ có 3 đường chuyển: `UNPAID -> PAID` (`API-03`), `UNPAID -> CANCELLED` (`API-04` / batch), `PAID -> REFUNDED` (`API-07`). Luôn khóa `orders` (`FOR UPDATE`) trước khi kiểm tra trạng thái; sai -> `409 ORDER_STATUS_CONFLICT` (`{ orderId, currentStatus }`).
- **Thanh toán (`API-03`):** `CASH`: `receivedAmount >= totalAmount` (thiếu -> `400 INSUFFICIENT_AMOUNT`), `changeAmount = received - total`. `CARD`: `receivedAmount = totalAmount`, `changeAmount = 0`.
- **`R-13` (Số đơn):** `order_no` tăng dần theo `order_date` từ `1` mỗi ngày (format `"0001"`), cấp qua bảng `order_sequences`.
- **`R-09` & `R-16` (Hủy đơn & Batch 23:59):**
  - Hủy tay (`MANUAL`): đơn `UNPAID` hôm nay -> **hoàn kho bánh**; đơn `UNPAID` ngày trước (batch lỗi) -> hủy được nhưng **không hoàn kho**, và **không cho thanh toán** (`409 ORDER_STATUS_CONFLICT`).
  - Batch `@Scheduled(cron = "0 59 23 * * *", zone = "${bakery.time-zone:}")` và chạy bù `ApplicationReadyEvent`: hủy mọi `UNPAID` (`order_date <= hôm nay` / `< hôm nay`) thành `CANCELLED`, `cancel_type = AUTO`, **không hoàn kho**.
- **`R-10` (Hoàn tiền `API-07`):** Chỉ đơn `PAID` **trong ngày** (khác ngày -> `422 REFUND_NOT_ALLOWED`), toàn bộ đơn (`refund_amount = total_amount`), phương thức hoàn = `payment_method`, bắt buộc `reason` (`OTHER` bắt buộc `reasonNote <= 100`) và `confirmedAtCounter = true`, **hoàn kho bánh** trong cùng 1 transaction.

## 5. Thống kê & Nhiều máy quầy (`R-12`, `R-15`, `R-17`)

- **`R-12` (Dashboard):** Chỉ tính đơn `PAID`, lọc theo **`paid_at`** (không dùng `ordered_at`), khoảng ngày `1..31` ngày, không quá hôm nay. `from == to` -> theo giờ `9..20`; nhiều ngày -> theo ngày.
- **`R-15` (Nhiều máy):** Không có đăng nhập. Thứ tự khóa cố định: **`orders` -> `daily_stocks` (`product_id ASC`)**.
- **`R-17` (Xung đột đơn hàng):** Khi `API-03`, `API-04`, `API-07` trả `409 ORDER_STATUS_CONFLICT` hoặc `422 REFUND_NOT_ALLOWED`, FE gọi hook `useOrderConflict(orderId, currentStatus)`: đóng mọi popup -> về `SCR-02` -> tải lại danh sách + badge -> mở lại `POP-05` của đơn đó kèm khung cảnh báo cam.

## 6. Checklist 19 Unit Test Bắt buộc (JUnit 5 + Mockito + AssertJ)

1. `TAKE_OUT` ¥1,470 -> 8%対象 `1470`, thuế `108`, 10% `= 0`.
2. `EAT_IN` ¥1,470 -> 10%対象 `1470`, thuế `133`.
3. `TAKE_OUT` + bia (¥1,090 + ¥550) -> thuế 8% `80`, thuế 10% `50`, tổng `1640`.
4. Thuế tính trên tổng mức (3 dòng ¥120 `TAKE_OUT` -> `floor(360*8/108) = 26`, không phải `24`).
5. `注文確定` đủ hàng -> trừ kho; thiếu 1 SP -> `STOCK_SHORTAGE`, rollback toàn bộ.
6. Cùng SP 2 dòng khác `note` (2 + 2) với tồn 3 -> `STOCK_SHORTAGE`.
7. `入庫` `30` -> OK; `0` / `31` / đồ uống -> `VALIDATION_ERROR`; 1 dòng lỗi -> rollback toàn bộ.
8. `EAT_IN` lúc `20:29` -> OK; `20:30` -> `EAT_IN_CLOSED`.
9. Rượu lúc `16:59` -> `ALCOHOL_NOT_AVAILABLE`; `17:00` -> OK; menu trước `17:00` không có rượu.
10. Đồ uống `sold_out_date = hôm nay` -> `PRODUCT_SOLD_OUT`; `= hôm qua` -> OK.
11. `会計` `CASH` thiếu tiền -> `INSUFFICIENT_AMOUNT`; đủ -> `PAID` + `changeAmount`; `CARD` -> `changeAmount = 0`.
12. `会計` / `取消` đơn đã `PAID` / `CANCELLED` -> `ORDER_STATUS_CONFLICT` kèm `currentStatus`.
13. `会計` đơn `UNPAID` ngày trước -> `ORDER_STATUS_CONFLICT` (`currentStatus = UNPAID`).
14. `取消` đơn hôm nay -> hoàn kho, `MANUAL`; đơn ngày trước -> không hoàn kho.
15. Batch `23:59` -> hủy mọi `UNPAID <= hôm nay` thành `CANCELLED` (`AUTO`), không hoàn kho; không đụng `PAID`.
16. `返金` đơn `PAID` hôm nay đủ điều kiện -> `REFUNDED`, hoàn kho, `refundMethod = paymentMethod`.
17. `返金` ngày trước -> `REFUND_NOT_ALLOWED`; `OTHER` thiếu `reasonNote` hoặc `confirmedAtCounter = false` -> `VALIDATION_ERROR`; hoàn lần 2 -> `ORDER_STATUS_CONFLICT`.
18. Số đơn đầu tiên trong ngày -> `0001`; ngày mới đánh lại từ `0001`.
19. Dashboard chỉ cộng `PAID` theo `paid_at`; loại `UNPAID`/`CANCELLED`/`REFUNDED`; khoảng `32` ngày -> `VALIDATION_ERROR`.