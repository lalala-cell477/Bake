# API Contract & Error Code Catalog (`API-01` ~ `API-15`)

> **Nguồn chuẩn:** Đồng bộ 100% từ `API仕様書.md`, `業務ルール.md` (`R-01` ~ `R-17`), `docs/screens/README.md` và cấu trúc Backend Spring Boot (`ApiResponse<T>`, `GlobalExceptionHandler.java`) + Frontend ReactJS (`src/services/api.js`).
> **Base URL:** `http://localhost:8080/api/v1`
> **Format:** RESTful JSON (`Content-Type: application/json; charset=UTF-8`), JSON dùng `camelCase` <-> MySQL dùng `snake_case`.

---

## 1. Quy ước Kỹ thuật Chung & Wrapper `ApiResponse<T>`

- **Wrapper bắt buộc cho mọi API:**
  - Thành công:
    ```json
    {
      "success": true,
      "message": "OK",
      "data": { ... },
      "timestamp": "2026-12-15T18:32:05+07:00"
    }
    ```
  - Lỗi (`4xx` / `5xx`):
    ```json
    {
      "success": false,
      "errorCode": "ORDER_STATUS_CONFLICT",
      "message": "この注文は他の端末で会計済みです。",
      "data": { "orderId": 1042, "currentStatus": "PAID" },
      "timestamp": "2026-12-15T18:32:05+07:00"
    }
    ```
  *(Trong mục 2 dưới đây, phần `Response` minh họa trực tiếp nội dung bên trong trường **`data`** của `ApiResponse<T>`.)*
  - Lỗi `VALIDATION_ERROR` trả lỗi theo từng field trong `data.fieldErrors`:
    ```json
    { "fieldErrors": [{ "field": "items[0].quantity", "message": "1〜30の範囲で入力してください" }] }
    ```
- **Xác thực (`R-15`):** **Không có đăng nhập / phân quyền.** Mọi máy quầy gọi API trực tiếp. CORS ở Backend phải mở cho origin của ReactJS (`http://localhost:5173`).
- **Giờ & Múi giờ (`R-14`):**
  - Ngày: `"YYYY-MM-DD"` (VD: `"2026-12-15"`).
  - Ngày giờ: ISO-8601 kèm offset của server (VD: `"2026-12-15T18:32:05+07:00"` hoặc `+09:00`). FE tính lệch giờ từ `serverTime` để hiển thị đồng hồ và ẩn/hiện theo mốc `17:00` / `20:30`.
  - "Hôm nay" luôn lấy theo **giờ server** (`Clock` bean), tuyệt đối không nhận từ Client.
- **Tiền tệ & Số đơn (`R-01`, `R-13`):**
  - Tiền là **số nguyên** (yên, đã gồm thuế), không gửi chuỗi `"¥1,470"`. Server luôn tự tính lại giá & thuế từ DB.
  - `orderNo`: chuỗi 4 chữ số có số 0 ở đầu (`"0042"`), đánh lại từ `"0001"` mỗi ngày.
- **Giá trị Enum chuẩn:**
  - `status` (đơn): `UNPAID` (`未会計`) | `PAID` (`会計済`) | `CANCELLED` (`取消`) | `REFUNDED` (`返金済`)
  - `diningType`: `EAT_IN` (`イートイン`) | `TAKE_OUT` (`テイクアウト`)
  - `paymentMethod` / `refundMethod`: `CASH` (`現金`) | `CARD` (`カード`)
  - `cancelType`: `MANUAL` (`手動取消`) | `AUTO` (`23:59 自動取消`)
  - `reason` (hoàn tiền): `WRONG_ORDER` | `CUSTOMER` | `OTHER`
  - `productType`: `BREAD` | `DRINK` (query dashboard thêm `ALL`)
  - `status` (bánh): `NORMAL` | `LOW_STOCK` | `SOLD_OUT`
  - `status` (đồ uống): `ON_SALE` | `SOLD_OUT`
  - `receipt type`: `SALE` (`領収書`) | `REFUND` (`返金レシート`)
- **Thứ tự khóa chống Deadlock (`R-15`):** Mọi transaction ghi dữ liệu luôn khóa `orders` trước, sau đó mới khóa `daily_stocks` theo `product_id` tăng dần (`SELECT ... FOR UPDATE`).

---

## 2. Chi tiết 15 Endpoints (`API-01` ~ `API-15`)

### Nhóm 1: Đăng ký đơn hàng & Thanh toán (`SCR-01`, `POP-01` ~ `POP-04`, `DLG-02`)

#### `API-01` — Lấy menu bán hàng & tồn kho hôm nay (`GET /api/v1/products/menu`)
- **Dùng ở:** `SCR-01` (load ban đầu & polling 15 giây).
- **Xử lý BE:**
  - Lấy `categories`, `products` có `deleted_at IS NULL`, sắp theo `sort_order`.
  - Bánh: `stockQuantity` = `daily_stocks.quantity` hôm nay (không có dòng -> `0`). `0` -> `SOLD_OUT`, `1–5` -> `LOW_STOCK`, `>= 6` -> `NORMAL`.
  - Đồ uống: `stockQuantity = null`; `sold_out_date = hôm nay` -> `SOLD_OUT`, ngược lại `NORMAL`.
  - Trước `17:00`: **không trả** sản phẩm `is_alcohol = 1` (`R-07`).
  - `eatInAvailable = false` khi giờ server `>= 20:30` (`R-06`).
- **Response `200 OK`:**
  ```json
  {
    "serverTime": "2026-12-15T18:30:12+07:00",
    "eatInAvailable": true,
    "categories": [
      { "categoryId": 1, "categoryName": "食事パン", "productType": "BREAD", "sortOrder": 1 }
    ],
    "products": [
      {
        "productId": 11,
        "categoryId": 2,
        "productName": "メロンパン",
        "productNameKana": "めろんぱん",
        "price": 210,
        "isDrink": false,
        "isAlcohol": false,
        "imagePath": "bread-melonpan",
        "description": "サクサクのクッキー生地とふわふわの中身",
        "stockQuantity": 5,
        "status": "LOW_STOCK"
      }
    ]
  }
  ```

#### `API-02` — Xác nhận đơn hàng / 注文確定 (`POST /api/v1/orders`)
- **Dùng ở:** `POP-02` (tạo đơn `UNPAID` và trừ kho ngay lập tức).
- **Request Body:**
  ```json
  {
    "diningType": "TAKE_OUT",
    "items": [
      { "productId": 11, "quantity": 2, "note": "温めてください" },
      { "productId": 51, "quantity": 1, "note": null }
    ]
  }
  ```
- **Validation:** `diningType` (`EAT_IN` | `TAKE_OUT`), `items` >= 1 dòng, `quantity` nguyên `1..99`, `note` <= 50 ký tự (trim, rỗng -> `null`).
- **Xử lý BE (`@Transactional`):**
  1. Kiểm tra giờ bán: `EAT_IN` lúc `>= 20:30` -> `422 EAT_IN_CLOSED`; có rượu trước `17:00` -> `422 ALCOHOL_NOT_AVAILABLE`; đồ uống `sold_out_date = hôm nay` -> `422 PRODUCT_SOLD_OUT`.
  2. Gộp số lượng theo `productId`, khóa `daily_stocks` hôm nay (`FOR UPDATE`, sort `product_id ASC`). Thiếu bất kỳ bánh nào -> rollback toàn bộ, trả `409 STOCK_SHORTAGE` kèm `shortages[]`.
  3. Trừ kho, cấp `order_no` từ `order_sequences` (`FOR UPDATE` + `last_no + 1`).
  4. Tính thuế (`R-01`, `R-02`): `TAKE_OUT` = 8%, `EAT_IN` = 10%, rượu luôn = 10%. `tax = target * rate / (100 + rate)` (chia nguyên làm tròn xuống).
  5. Insert `orders` (`status = UNPAID`) + `order_details` (snapshot `product_name`, `unit_price`, `tax_rate`).
- **Response `201 Created`:**
  ```json
  {
    "orderId": 1042,
    "orderNo": "0042",
    "status": "UNPAID",
    "totalAmount": 1470,
    "totalQuantity": 6,
    "taxes": [{ "rate": 8, "target": 1470, "tax": 108 }]
  }
  ```
- **Lỗi:** `400 VALIDATION_ERROR`, `404 RESOURCE_NOT_FOUND`, `409 STOCK_SHORTAGE`, `422 EAT_IN_CLOSED`, `422 ALCOHOL_NOT_AVAILABLE`, `422 PRODUCT_SOLD_OUT`.

#### `API-03` — Thanh toán / 会計完了 (`POST /api/v1/orders/{orderId}/payment`)
- **Dùng ở:** `POP-03`.
- **Request Body:** `{ "paymentMethod": "CASH", "receivedAmount": 2000 }` (`CARD` bỏ qua `receivedAmount`).
- **Xử lý BE (`@Transactional`):**
  1. Khóa `orders` (`FOR UPDATE`). Không tồn tại -> `404`.
  2. `status != UNPAID` hoặc `order_date != hôm nay` (`R-16`) -> `409 ORDER_STATUS_CONFLICT` (`{ orderId, currentStatus }`).
  3. `CASH`: `receivedAmount < totalAmount` -> `400 INSUFFICIENT_AMOUNT`; `change_amount = received - total`. `CARD`: `received_amount = total_amount`, `change_amount = 0`.
  4. Cập nhật `status = PAID`, `payment_method`, `paid_at = now`.
- **Response `200 OK`:**
  ```json
  {
    "orderId": 1042,
    "orderNo": "0042",
    "status": "PAID",
    "paymentMethod": "CASH",
    "receivedAmount": 2000,
    "changeAmount": 530,
    "paidAt": "2026-12-15T18:32:05+07:00"
  }
  ```

#### `API-04` — Hủy đơn chưa thanh toán / 取消 (`POST /api/v1/orders/{orderId}/cancel`)
- **Dùng ở:** `DLG-02` (mở từ `POP-03` hoặc `POP-05`). Không có Request Body.
- **Xử lý BE (`@Transactional`):**
  1. Khóa `orders` (`FOR UPDATE`). `status != UNPAID` -> `409 ORDER_STATUS_CONFLICT`.
  2. Cập nhật `status = CANCELLED`, `cancelled_at = now`, `cancel_type = MANUAL`.
  3. Nếu `order_date == hôm nay`: khóa `daily_stocks` (`product_id ASC`) và cộng hoàn kho (`R-09`). Nếu `order_date < hôm nay`: **không hoàn kho** (`R-16`).
- **Response `200 OK`:**
  ```json
  { "orderId": 1042, "status": "CANCELLED", "cancelledAt": "2026-12-15T18:35:00+07:00", "stockRestored": true }
  ```

---

### Nhóm 2: Lịch sử đơn hàng, Hoàn tiền & Hóa đơn (`SCR-02`, `POP-04` ~ `POP-06`)

#### `API-05` — Danh sách đơn hàng (`GET /api/v1/orders`)
- **Dùng ở:** `SCR-02` (phân trang 20 dòng, sắp xếp `order_no DESC`).
- **Query Params:** `date` (`YYYY-MM-DD`, mặc định hôm nay, không quá hôm nay), `status`, `diningType`, `paymentMethod`, `orderNo` (số nguyên >= 1), `page` (mặc định `1`), `size` (mặc định `20`, tối đa `100`).
- **Response `200 OK`:**
  ```json
  {
    "items": [
      {
        "orderId": 1048,
        "orderNo": "0048",
        "orderedAt": "2026-12-15T18:40:00+07:00",
        "diningType": "TAKE_OUT",
        "totalQuantity": 3,
        "totalAmount": 620,
        "refundAmount": null,
        "paymentMethod": null,
        "status": "UNPAID"
      }
    ],
    "unpaidCount": 2,
    "page": { "page": 1, "size": 20, "totalItems": 48, "totalPages": 3 }
  }
  ```

#### `API-06` — Chi tiết đơn hàng (`GET /api/v1/orders/{orderId}`)
- **Dùng ở:** `POP-05`, `POP-03`.
- **Response `200 OK`:** Trả đầy đủ thông tin đơn, `taxes[]`, `items[]`, `refund` (hoặc `null`) và 3 cờ thao tác:
  - `canPay`: `status == UNPAID && orderDate == hôm nay`
  - `canCancel`: `status == UNPAID` (kể cả ngày trước)
  - `canRefund`: `status == PAID && orderDate == hôm nay`

#### `API-07` — Hoàn tiền toàn bộ đơn / 返金 (`POST /api/v1/orders/{orderId}/refund`)
- **Dùng ở:** `POP-06`.
- **Request Body:** `{ "reason": "OTHER", "reasonNote": "商品破損", "confirmedAtCounter": true }`
- **Validation:** `reason` bắt buộc (`WRONG_ORDER` | `CUSTOMER` | `OTHER`); `reasonNote` bắt buộc khi `OTHER` (<= 100 ký tự); `confirmedAtCounter` bắt buộc `true` (`R-10`).
- **Xử lý BE (`@Transactional`):**
  1. Khóa `orders` (`FOR UPDATE`). `status != PAID` -> `409 ORDER_STATUS_CONFLICT`. `order_date != hôm nay` -> `422 REFUND_NOT_ALLOWED`.
  2. Insert `refunds` (`refund_amount = total_amount`, `refund_method = payment_method`), cập nhật `orders.status = REFUNDED`.
  3. Khóa `daily_stocks` (`product_id ASC`) và cộng hoàn kho bánh hôm nay.
- **Response `200 OK`:**
  ```json
  { "orderId": 1042, "status": "REFUNDED", "refundAmount": 1470, "refundMethod": "CASH", "refundedAt": "2026-12-15T18:50:00+07:00" }
  ```

#### `API-08` — Dữ liệu in hóa đơn / biên lai hoàn tiền (`GET /api/v1/orders/{orderId}/receipt`)
- **Dùng ở:** `POP-04`.
- **Query Param:** `type` (`SALE` | `REFUND`, bắt buộc). `SALE` hợp lệ khi đơn `PAID`/`REFUNDED`; `REFUND` chỉ hợp lệ khi `REFUNDED` (sai -> `404`).
- **Lưu ý BE:** Không trả `note` của món; thông tin `store` (`name`, `address`, `tel`, `registrationNo`) lấy từ `application.yml` (`bakery.store.*`). Tên món, giá, thuế lấy từ snapshot của đơn (`R-02`). `type` thiếu hoặc sai -> `400 VALIDATION_ERROR`.
- **Response `200 OK`:** số tiền luôn dương (FE tự thêm dấu trừ cho `REFUND`). `issuedAt` = `paid_at` (`SALE`) hoặc `refunded_at` (`REFUND`). `refund` là `null` khi `SALE`.
  ```json
  {
    "type": "REFUND",
    "orderId": 1042,
    "orderNo": "0042",
    "issuedAt": "2026-12-15T19:05:00+07:00",
    "diningType": "TAKE_OUT",
    "items": [{ "productName": "メロンパン", "unitPrice": 200, "quantity": 2, "amount": 400, "taxRate": 8 }],
    "totalAmount": 400,
    "taxes": [{ "rate": 8, "target": 400, "tax": 29 }],
    "paymentMethod": "CASH",
    "receivedAmount": 1000,
    "changeAmount": 600,
    "refund": {
      "refundMethod": "CASH",
      "reason": "WRONG_ORDER",
      "reasonNote": null,
      "originalPaidAt": "2026-12-15T18:32:05+07:00"
    },
    "store": { "name": "…", "address": "…", "tel": "…", "registrationNo": "T…" }
  }
  ```

---

### Nhóm 3: Quản lý tồn kho & Nhập kho (`SCR-03`, `POP-07`, `DLG-03`, `DLG-04`)

#### `API-09` — Danh sách tồn kho hôm nay (`GET /api/v1/stocks`)
- **Dùng ở:** `SCR-03`, `POP-07`.
- **Query Param:** `type` (`BREAD` | `DRINK`, bắt buộc). Lọc tên / phân loại / trạng thái thực hiện ở Client.
- **Xử lý BE:**
  - `BREAD`: trả `stockInToday` (tổng `stock_ins` hôm nay), `soldToday` (tổng số lượng đơn `UNPAID`/`PAID` hôm nay), `stockQuantity`, `status` (`SOLD_OUT` -> `LOW_STOCK` -> `NORMAL`, trong nhóm theo `sort_order`).
  - `DRINK`: trả `isAlcohol`, `soldToday`, `status` (`ON_SALE` | `SOLD_OUT`).

#### `API-10` — Nhập kho bánh / 入庫 (`POST /api/v1/stocks/in`)
- **Dùng ở:** `POP-07` (nhập đơn hoặc nhập hàng loạt).
- **Request Body:** `{ "items": [{ "productId": 11, "quantity": 20 }, { "productId": 3, "quantity": 15 }] }`
- **Validation (`R-11`):** >= 1 dòng, không trùng `productId`, sản phẩm phải là `BREAD`, `quantity` nguyên `1..30`. All-or-nothing.
- **Xử lý BE (`@Transactional`):** Insert `stock_ins` (`stock_date` = hôm nay) + upsert `daily_stocks` (`quantity += N`, `FOR UPDATE`).

#### `API-11` — Đặt / bỏ trạng thái hết hàng đồ uống (`PUT /api/v1/products/{productId}/sold-out`)
- **Dùng ở:** `DLG-03`, `DLG-04`.
- **Request Body:** `{ "soldOut": true }`
- **Xử lý BE:** Chỉ áp dụng cho `DRINK` (`BREAD` -> `400 VALIDATION_ERROR`). `true` -> `sold_out_date = hôm nay`; `false` -> `NULL`. Gửi trùng trạng thái hiện tại vẫn trả `200 OK` (idempotent).

---

### Nhóm 4: Dashboard Doanh thu & Hệ thống (`SCR-04`, `POP-08`, `POP-09`, `COM-01`)

#### `API-12` — KPI & Chuỗi thời gian doanh thu (`GET /api/v1/dashboard/summary`)
- **Dùng ở:** `SCR-04`, `POP-09`.
- **Query Params:** `from`, `to` (`YYYY-MM-DD`, bắt buộc, `from <= to`, không quá hôm nay, tối đa **31 ngày**), `productType` (`ALL` | `BREAD` | `DRINK`, mặc định `ALL`).
- **Xử lý BE (`R-12`):** Chỉ tính đơn `PAID` theo ngày/giờ của `paid_at`. `from == to` -> `granularity = HOUR` (`"9"`..`"20"`); nhiều ngày -> `granularity = DAY`. Điểm không có dữ liệu vẫn trả `0`.

#### `API-13` — Ranking & Chuỗi doanh thu theo sản phẩm (`GET /api/v1/dashboard/products`)
- **Dùng ở:** `SCR-04`, `POP-08`, `POP-09`.
- **Query Params:** `from`, `to`, `productType`, `sort` (`AMOUNT` | `QUANTITY`), `limit` (`1..100`, bỏ trống = tất cả), `productIds` (tối đa 5 ID cách nhau dấu `,`), `withSeries` (`true` | `false`).
- **Lưu ý BE:** Sản phẩm không bán được vẫn trả trong `items[]` với giá trị `0` ở cuối.

#### `API-14` — Badge Header & Giờ server (`GET /api/v1/header/badges`)
- **Dùng ở:** `COM-01` (polling 15 giây).
- **Response `200 OK`:** `{ "unpaidOrderCount": 2, "lowStockCount": 5, "serverTime": "2026-12-15T18:30:12+07:00" }`

#### `API-15` — Lấy giờ server (`GET /api/v1/server-time`)
- **Dùng ở:** `COM-01`, `SCR-01` (dự phòng khi chưa gọi `API-01` / `API-14`).
- **Response `200 OK`:** `{ "serverTime": "2026-12-15T18:30:12+07:00" }`

---

## 3. Danh mục Mã lỗi chuẩn (Error Code Catalog)

| Error Code | HTTP Status | API phát sinh | Điều kiện kích hoạt (BE) & Xử lý (FE) |
| :--- | :---: | :--- | :--- |
| `VALIDATION_ERROR` | `400` | Mọi API có param/body | Sai định dạng, ngoài phạm vi (nhập kho ngoài `1..30`, ghi chú > 50, dashboard > 31 ngày, thiếu lý do hoàn tiền / chưa tick quầy). FE hiện lỗi theo `data.fieldErrors`. |
| `INSUFFICIENT_AMOUNT` | `400` | `API-03` | `receivedAmount < totalAmount` khi thanh toán tiền mặt. FE báo `お預かり金額が不足しています（あと ¥N）`. |
| `RESOURCE_NOT_FOUND` | `404` | `API-02~04, 06~08, 10, 11` | Không tìm thấy `orderId`, `productId` hoặc biên lai không khớp trạng thái. FE hiện Toast lỗi nếu popup đã đóng. |
| `STOCK_SHORTAGE` | `409` | `API-02` | Tồn kho bánh không đủ lúc 注文確定 (`data.shortages[]`). FE tự động giảm số lượng trong giỏ về mức còn lại + hiện cảnh báo cam để nhân viên xác nhận lại. |
| `ORDER_STATUS_CONFLICT` | `409` | `API-03, 04, 07` | Đơn đã bị máy khác xử lý (`PAID`/`CANCELLED`/`REFUNDED`) hoặc thanh toán đơn `UNPAID` ngày trước (`R-16`). FE gọi hook `useOrderConflict` (`R-17`): đóng popup -> về `SCR-02` -> mở lại `POP-05` + cảnh báo cam. |
| `EAT_IN_CLOSED` | `422` | `API-02` | Chọn `EAT_IN` khi giờ server `>= 20:30` (`R-06`). FE yêu cầu đổi sang `テイクアウト`. |
| `ALCOHOL_NOT_AVAILABLE` | `422` | `API-02` | Đơn chứa đồ uống có cồn trước `17:00` (`R-07`, `data.productIds`). FE tự xóa món khỏi giỏ + cảnh báo. |
| `PRODUCT_SOLD_OUT` | `422` | `API-02` | Đơn chứa đồ uống đã `売切` hôm nay (`data.productIds`). FE tự xóa món khỏi giỏ + cảnh báo. |
| `REFUND_NOT_ALLOWED` | `422` | `API-07` | Hoàn tiền đơn không phải hôm nay (`R-10`). FE xử lý theo `R-17`. |
| `INTERNAL_SERVER_ERROR` | `500` | Tất cả | Lỗi hệ thống / mạng. FE giữ nguyên dữ liệu đang nhập, hiện thông báo `通信エラーが発生しました。もう一度お試しください。`. |

---

## 4. Xử lý nền (Scheduled Batch — Không phải API)

| Tên | Lịch chạy | Xử lý |
| :--- | :--- | :--- |
| Tự động hủy đơn `未会計` (`R-16`) | `@Scheduled(cron = "0 59 23 * * *", zone = "${bakery.time-zone:}")` | Mọi đơn `UNPAID` có `order_date <= hôm nay` -> `CANCELLED`, `cancel_type = AUTO`, **không hoàn kho**. Khóa từng đơn độc lập. |
| Chạy bù khi khởi động server | `ApplicationReadyEvent` | Hủy mọi đơn `UNPAID` có `order_date < hôm nay`, `cancel_type = AUTO`, **không hoàn kho**. |