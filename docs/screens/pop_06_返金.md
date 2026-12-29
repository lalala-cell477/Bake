# Screen Specification: POP-06 — 返金ポップアップ（Hoàn tiền）

> **Mục tiêu tài liệu:** Đặc tả kỹ thuật chi tiết cho Backend (Spring Boot 3.3.5 / Java 21) và Frontend (ReactJS JavaScript + CSS Variables) để AI Agent triển khai đúng giao diện thiết kế (khớp ảnh mẫu `POP-06`), đúng hợp đồng `API-07`, xử lý chuẩn luồng hoàn tiền theo phương thức thanh toán (`CASH` / `CARD`) và cơ chế xung đột `R-17`.  
> **Tài liệu bắt buộc đọc kèm:** `AGENTS.md`, `.agents/rules/01-business-rules.md`, `.agents/rules/02-backend-springboot.md`, `.agents/rules/03-frontend-react.md`, `docs/01-api-contract-and-errors.md`, `docs/02-design-system.md`, `docs/03-db-reference.md`, `docs/screens/POP-05_注文詳細.md`.

---

## 1. Thông tin Tổng quan (Metadata)

| Hạng mục | Giá trị |
| :--- | :--- |
| **Mã màn hình / Popup** | `POP-06` (`返金` — Hoàn tiền toàn bộ đơn hàng) |
| **Loại hiển thị** | Modal M (căn giữa màn hình, phủ lớp nền mờ `backdrop` trên nền `SCR-02`; `POP-05` đóng lại khi mở `POP-06`) |
| **Mở từ** | `POP-05` — bấm nút `返金` (chỉ khả dụng với đơn `会計済` trong ngày hôm nay, `canRefund = true`) |
| **Vai trò được phép** | **Công khai nội bộ cửa hàng (Không có Login / Không phân quyền)** |
| **API liên quan** | `API-07` (`POST /api/v1/orders/{orderId}/refund`), nhận dữ liệu đơn từ `POP-05` (`API-06`) |
| **Luồng chuyển tiếp** | Hoàn tiền thành công $\rightarrow$ đóng `POP-06`, tự động mở `POP-04` loại `REFUND` (`返金レシート`) $\rightarrow$ đóng `POP-04` thì reload `SCR-02` + badge Header |
| **Phạm vi ngoài task** | Không hỗ trợ hoàn tiền một phần (chỉ hoàn toàn bộ 100%); không sửa logic thanh toán `POP-03` hay nhập kho `POP-07` |

---

## 2. Quy tắc Cốt lõi (Chống hiểu nhầm cho AI)

1. **Quy tắc hiển thị Top Message theo phương thức thanh toán từ `POP-05`:**
   * **Nếu đơn thanh toán bằng thẻ (`paymentMethod === 'CARD'`):** Hiển thị khung thông báo màu xanh dương (Top Message / Info Alert) ngay đầu Body của `POP-06` với nội dung:  
     `カード端末で取消（返品）操作を行ってから「返金する」を押してください。`
   * **Nếu đơn thanh toán bằng tiền mặt (`paymentMethod === 'CASH'`):** **KHÔNG hiển thị khung Top Message này** (ẩn hoàn toàn, không để khoảng trắng thừa).
2. **Hoàn tiền toàn bộ & Hoàn kho trong 1 Transaction (`R-10`):**
   * Chỉ hoàn toàn bộ `100%` giá trị đơn (`refundAmount = totalAmount`), phương thức hoàn bắt buộc giống phương thức thanh toán gốc (`refundMethod = paymentMethod`).
   * Chỉ được hoàn tiền cho đơn có trạng thái `PAID` **và** `order_date = hôm nay` (theo `Clock` của server).
   * Khi hoàn tiền thành công: tạo bản ghi `refunds`, chuyển `orders.status = 'REFUNDED'`, cộng lại tồn kho `daily_stocks` hôm nay cho các sản phẩm bánh (`BREAD`) và ghi lịch sử `stock_ins` (`stock_in_type = 'REFUND_RESTORE'`).
3. **Thứ tự thao tác nghiệp vụ (業務フロー ③):**
   * **Với Thẻ (`CARD`):** Nhân viên hủy giao dịch (`返品`) trên máy quẹt thẻ **trước**, chỉ khi máy thẻ báo thành công mới bấm `返金する` trên hệ thống. Nếu máy thẻ lỗi $\rightarrow$ bấm `キャンセル`.
   * **Với Tiền mặt (`CASH`):** Nhân viên bấm `返金する` trên hệ thống trước; chỉ đưa tiền mặt cho khách **sau khi** hệ thống báo thành công.
4. **Tuân thủ chuẩn chung của dự án:**
   * Frontend dùng **ReactJS (JavaScript `.jsx`/`.js` + CSS Variables, KHÔNG dùng TypeScript, KHÔNG dùng Tailwind CSS)**.
   * Backend dùng **Spring Boot 3.3.5 + Java 21**, bọc JSON trong `ApiResponse<T>`, khóa dòng `orders` trước rồi khóa `daily_stocks` theo `product_id ASC` để chống deadlock.

---

## 3. Yêu cầu Giao diện & Thành phần UI (Khớp Design `POP-06`)

### 3.1. Bố cục tổng thể Modal (`RefundModal.jsx`)
- **Overlay:** Nền tối mờ phủ toàn màn hình (`rgba(0, 0, 0, 0.45)`), click `×` hoặc `キャンセル` (hoặc nhấn `Escape`) để đóng Modal và bỏ dữ liệu đang nhập.
- **Khung Modal:** Chiều rộng tiêu chuẩn Modal M (`max-width: 600px; width: 92%`), nền `#FFFFFF`, `border-radius: 16px`, chia 3 vùng: **Header** – **Body (cuộn dọc nếu nhiều món)** – **Footer**.
- **Header Modal (`padding: 20px 24px`, viền dưới `1px solid #F0ECE6`):**
  - Trái: `返金` (`font-size: 18px; font-weight: 700; color: #1F1A17`) + `No.0043` (`font-size: 15px; color: #6B625B; margin-left: 12px`) + Badge `会計済` (màu xanh chuẩn `SCR-02`).
  - Phải: Nút `×` vuông bo góc (`36px × 36px`, nền `#F5F1EB`, `border-radius: 8px`).

### 3.2. Nội dung Body (theo thứ tự từ trên xuống)
1. **Top Message — Hướng dẫn thao tác máy thẻ (CÓ ĐIỀU KIỆN):**
   - **Chỉ render khi `order.paymentMethod === 'CARD'`. Khi `order.paymentMethod === 'CASH'` thì không render.**
   - Giao diện: Khung bo góc (`border-radius: 10px`), nền xanh nhạt `#EFF6FF`, viền `1px solid #60A5FA`, chữ `#1D4ED8`, kèm icon thẻ tín dụng bên trái.
   - Nội dung: `カード端末で取消（返品）操作を行ってから「返金する」を押してください。`
2. **Khối thông tin đơn hàng (Metadata Box — 2 cột):**
   - Nền kem nhạt `#FAF7F2`, `border-radius: 10px`, `padding: 12px 16px`, bố cục 2 cột:
     - Cột trái: `注文時刻` (`HH:mm`, VD: `18:28`) · `ご利用区分` (`イートイン` / `テイクアウト`).
     - Cột phải: `会計時刻` (`HH:mm`, VD: `18:30`) · `お支払い方法` (`カード` / `現金`).
3. **Bảng danh sách món (3 cột, chỉ đọc):**
   - Viền mảnh `#EAE4DC`, `border-radius: 10px`, header nền `#F3EFEA`:
     - `商品名` (căn trái, in đậm) | `数量` (căn giữa) | `金額 (税込)` (căn phải, `tabular-nums`, VD: `¥400`).
4. **Khối Số tiền hoàn (`返金額`) & Thuế:**
   - Dòng chính (`display: flex; justify-content: space-between; align-items: baseline`):
     - Trái: `返金額` (màu đỏ đậm `#B91C1C`, `font-weight: 700`).
     - Phải: `¥1,470` (cỡ lớn `24px`, màu đỏ đậm `#B91C1C`, `font-weight: 700`, `tabular-nums`).
   - Dòng phụ căn phải bên dưới: `(8%対象 ¥1,470  うち消費税 ¥108)` (hiển thị thêm `10%対象` nếu đơn có món 10%).
5. **Thanh Phương thức hoàn tiền (`返金方法`):**
   - Khung bo góc nền `#FAF7F2`, viền `1px solid #EAE4DC`, `padding: 10px 14px`:
     - Nếu `CARD`: Icon thẻ + `返金方法：カード（お支払い方法と同じ）`
     - Nếu `CASH`: Icon tiền mặt + `返金方法：現金（お支払い方法と同じ）`
6. **Chọn lý do hoàn tiền (`返金理由 *` — Bắt buộc):**
   - 3 thẻ Radio nằm trên **1 hàng ngang** (`display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px`), mặc định **chưa chọn**:
     - `注文間違い` (`WRONG_ORDER`)
     - `お客様都合` (`CUSTOMER`)
     - `その他` (`OTHER`)
7. **Ô nhập ghi chú (`備考`):**
   - Nhãn: `備考（その他の場合は必須）` *(khi chọn `その他` thêm dấu `*` đỏ và `aria-required="true"`)*.
   - Kèm bộ đếm ký tự góc phải (`0/100`), tối đa `100` ký tự, tự `trim` khi gửi. Placeholder: `詳細があれば入力してください`.
8. **Checkbox xác nhận hàng còn tại quầy (Bắt buộc):**
   - Khung bo góc nền `#FAF7F2`, viền `1px solid #EAE4DC`, `padding: 12px 14px`.
   - Ô tích **vuông** (`<input type="checkbox">`) + nhãn `商品はまだお客様にお渡ししていません（カウンターにあります）` + dấu `*` đỏ.
   - Ghi chú nhỏ bên dưới (hoặc tích hợp tinh gọn): `ⓘ 返金すると在庫が元に戻ります。`

### 3.3. Footer & Validation tại chỗ
- **Bố cục Footer (`padding: 16px 24px`, viền trên `1px solid #F0ECE6`, căn phải, `gap: 12px`):**
  - `キャンセル` (Secondary — nền trắng, viền `#D6CFC7`): đóng `POP-06`, quay lại `SCR-02` (hủy dữ liệu đang nhập).
  - `返金する` (Danger — nền đỏ `#DC2626` chữ trắng khi hợp lệ; **`disabled`** nền xám kem `#EAE4DC` chữ `#9E958E` cho đến khi đã chọn `返金理由`, đã tick Checkbox xác nhận, và đã nhập `備考` nếu chọn `その他`).
- **Thông báo lỗi validation tại chỗ (nếu submit thiếu):**
  - Thiếu lý do: `返金理由を選択してください`
  - Chọn `その他` nhưng thiếu ghi chú: `備考を入力してください`
  - Chưa tick checkbox: `商品がカウンターにあることを確認してチェックを入れてください`

---

## 4. Đặc tả API Contract (Backend <-> Frontend)

> **Đồng bộ Wrapper:** Sử dụng prefix `/api/v1` và bọc JSON trong `ApiResponse<T>` theo `API仕様書.md`.

### 4.1. `API-07` — Thực hiện hoàn tiền đơn hàng
- **Endpoint:** `POST /api/v1/orders/{orderId}/refund`
- **Request Body:**
  ```json
  {
    "reason": "OTHER",
    "reasonNote": "商品破損",
    "confirmedAtCounter": true
  }
  ```
  - `reason`: Bắt buộc (`WRONG_ORDER` | `CUSTOMER` | `OTHER`).
  - `reasonNote`: Bắt buộc khi `reason === "OTHER"`, tối đa `100` ký tự, trim.
  - `confirmedAtCounter`: Bắt buộc phải là `true` (`R-10`).
- **Response `200 OK`:**
  ```json
  {
    "success": true,
    "message": "OK",
    "data": {
      "orderId": 1043,
      "status": "REFUNDED",
      "refundAmount": 1470,
      "refundMethod": "CARD",
      "refundedAt": "2026-12-15T18:50:00+09:00"
    },
    "timestamp": "2026-12-15T18:50:00+09:00"
  }
  ```
- **Quy tắc xử lý BE (1 Transaction):**
  1. `SELECT ... FOR UPDATE` trên bảng `orders` theo `orderId`. Không tìm thấy $\rightarrow$ `404 RESOURCE_NOT_FOUND`.
  2. Kiểm tra `status != PAID` $\rightarrow$ `409 ORDER_STATUS_CONFLICT` kèm `data: { orderId, currentStatus }`.
  3. Kiểm tra `order_date != today` (theo `Clock` server) $\rightarrow$ `422 REFUND_NOT_ALLOWED` kèm `data: { orderId, orderDate }`.
  4. Insert bảng `refunds` (`order_id` UNIQUE chặn hoàn 2 lần, `refund_amount = total_amount`, `refund_method = payment_method`, `reason`, `reason_note`, `refunded_at = now`).
  5. Cập nhật `orders.status = 'REFUNDED'`.
  6. Với các dòng `order_details` là bánh (`product_type = 'BREAD'`), khóa `daily_stocks` hôm nay theo `product_id ASC`, cộng lại `quantity` và insert `stock_ins` (`stock_in_type = 'REFUND_RESTORE'`, `order_id`).

---

## 5. Bảng Dữ liệu Database liên quan (`bake_db`)

| Bảng | Cột sử dụng | Lưu ý truy vấn bắt buộc |
| :--- | :--- | :--- |
| `orders` | `order_id`, `order_date`, `status`, `total_amount`, `payment_method` | Khóa dòng `FOR UPDATE` trước khi kiểm tra trạng thái & cập nhật `status = 'REFUNDED'`. |
| `refunds` | `refund_id`, `order_id`, `refund_amount`, `refund_method`, `reason`, `reason_note`, `refunded_at` | `UNIQUE(order_id)` đảm bảo 1 đơn chỉ hoàn tối đa 1 lần. |
| `order_details` | `order_id`, `product_id`, `quantity` | Join `products` + `categories` để lọc các dòng `product_type = 'BREAD'` cần hoàn kho. |
| `daily_stocks` | `stock_date`, `product_id`, `quantity` | Khóa `FOR UPDATE` theo `product_id ASC`, cộng lại tồn kho ngày hôm nay. |
| `stock_ins` | `stock_date`, `product_id`, `stock_in_type`, `order_id`, `quantity` | Ghi nhận lịch sử hoàn kho với `stock_in_type = 'REFUND_RESTORE'`. |

---

## 6. Xử lý Lỗi & Xung đột (Error Handling & `R-17`)

| HTTP Status | `errorCode` | Điều kiện phát sinh | Cách xử lý ở FE (`POP-06`) |
| :-: | :--- | :--- | :--- |
| `400` | `VALIDATION_ERROR` | Thiếu `reason`, thiếu `reasonNote` khi `OTHER`, vượt 100 ký tự, hoặc `confirmedAtCounter != true` | Hiển thị lỗi tương ứng dưới từng trường nhập, giữ nguyên Modal. |
| `404` | `RESOURCE_NOT_FOUND` | Đơn hàng không tồn tại | Đóng `POP-06`, hiển thị Toast `注文が見つかりません。`, reload `SCR-02`. |
| `409` | `ORDER_STATUS_CONFLICT` | Máy khác đã hoàn tiền (`REFUNDED`) hoặc trạng thái đơn thay đổi | Theo **`R-17`**: đóng `POP-06` (bỏ dữ liệu đang nhập) $\rightarrow$ reload `SCR-02` + badge $\rightarrow$ mở lại `POP-05` kèm Top Message cảnh báo tương ứng. |
| `422` | `REFUND_NOT_ALLOWED` | Quá `0:00` sang ngày mới (`order_date != today`) | Theo **`R-17`**: đóng `POP-06` $\rightarrow$ reload `SCR-02` $\rightarrow$ mở lại `POP-05` kèm cảnh báo `当日の注文のみ返金できます。`. |
| `500` / Mạng | `INTERNAL_SERVER_ERROR` | Lỗi mạng / lỗi máy chủ | Hiển thị Alert đỏ `通信エラーが発生しました。もう一度お試しください。` ngay trong `POP-06`, **giữ nguyên dữ liệu đang nhập** để nhân viên bấm `返金する` lại (không hủy lại trên máy thẻ). |

---

## 7. Cấu trúc File dự kiến & Phạm vi Cô lập (Scope Control)

> **Lưu ý cho AI:** Chỉ sửa/tạo các file thuộc phạm vi `POP-06`. Không tự ý thay đổi logic tạo đơn `SCR-01` hay thanh toán `POP-03`.

### Backend (`backend/src/main/java/com/project/app/`)
- `controller/OrderRefundController.java` (hoặc `OrderController.java`): Endpoint `POST /api/v1/orders/{orderId}/refund` (`API-07`).
- `service/OrderRefundService.java` & `service/impl/OrderRefundServiceImpl.java`: Transaction khóa `orders` $\rightarrow$ insert `refunds` $\rightarrow$ update `orders` $\rightarrow$ hoàn `daily_stocks` + insert `stock_ins`.
- `repository/OrderRepository.java`, `RefundRepository.java`, `DailyStockRepository.java`, `StockInRepository.java`.
- `dto/request/RefundRequest.java`, `dto/response/RefundResponse.java`.
- `src/test/java/.../OrderRefundServiceImplTest.java`.

### Frontend (`frontend/src/`)
- `services/orderHistoryApi.js`: Bổ sung hàm `refundOrder(orderId, payload)` gọi `POST /api/v1/orders/{orderId}/refund`.
- `pages/history/RefundModal.jsx`: Component Modal `POP-06` (điều kiện hiển thị Top Message theo `paymentMethod === 'CARD'`, form lý do/ghi chú/checkbox, gọi `API-07` và điều phối mở `POP-04 REFUND` hoặc `R-17`).
- `pages/history/RefundModal.css`: CSS thuần dùng CSS Variables (khung Top Message xanh dương, khối `返金額` đỏ, 3 thẻ radio ngang, nút `返金する` danger/disabled).

---

## 8. Tiêu chí Nghiệm thu & Test Cases (Checklist)

### 8.1. Backend Unit Tests (JUnit 5 + Mockito)
1. **Hoàn tiền thành công (`PAID` hôm nay):** Insert `refunds`, chuyển `orders.status = REFUNDED`, cộng đúng số lượng bánh vào `daily_stocks` hôm nay (không cộng đồ uống `DRINK`), ghi `stock_ins` loại `REFUND_RESTORE`.
2. **Chặn hoàn tiền 2 lần / sai trạng thái:** Đơn đã `REFUNDED` hoặc `UNPAID` $\rightarrow$ ném `409 ORDER_STATUS_CONFLICT` kèm `currentStatus`.
3. **Chặn hoàn tiền đơn ngày trước:** Đơn `PAID` có `order_date < today` $\rightarrow$ ném `422 REFUND_NOT_ALLOWED`.
4. **Validation Request:** `reason = OTHER` nhưng `reasonNote` rỗng/chỉ có khoảng trắng, hoặc `confirmedAtCounter = false` $\rightarrow$ trả `400 VALIDATION_ERROR`.

### 8.2. Frontend / QA Manual Checklist
- [ ] Mở `POP-06` từ đơn thanh toán bằng **Thẻ (`CARD`)**: hiển thị khung Top Message màu xanh `カード端末で取消（返品）操作を行ってから「返金する」を押してください。` ngay đầu Body, thanh `返金方法` ghi `カード（お支払い方法と同じ）`.
- [ ] Mở `POP-06` từ đơn thanh toán bằng **Tiền mặt (`CASH`)**: **KHÔNG hiển thị** khung Top Message màu xanh; thanh `返金方法` ghi `現金（お支払い方法と同じ）`.
- [ ] Nút `返金する` ở trạng thái `disabled` khi mới mở; chỉ sáng đỏ khi đã chọn `返金理由`, tick Checkbox xác nhận (và nhập `備考` nếu chọn `その他`).
- [ ] Chọn `その他`: nhãn `備考` hiện dấu `*` đỏ; nhập vượt 100 ký tự bị chặn, bộ đếm `N/100` cập nhật đúng.
- [ ] Bấm `返金する` thành công: đóng `POP-06`, tự động mở `POP-04` loại `REFUND`; đóng `POP-04` thì `SCR-02` cập nhật trạng thái đơn thành `返金済` và tồn kho bánh ở `SCR-03` tăng lại đúng số lượng.
- [ ] Giả lập `409 ORDER_STATUS_CONFLICT` (máy khác đã hoàn): đóng `POP-06`, reload `SCR-02`, tự động mở lại `POP-05` kèm Top Message cảnh báo đúng theo `R-17`.
- [ ] Chạy `mvn test` (Backend) và `npm run build` (Frontend) đều pass 0 lỗi.