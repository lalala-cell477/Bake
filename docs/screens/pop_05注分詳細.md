# Screen Specification: POP-05 — 注文詳細ポップアップ（Chi tiết đơn hàng）

> **Mục tiêu tài liệu:** Đặc tả kỹ thuật chi tiết cho Backend (Spring Boot 3.3.5 / Java 21) và Frontend (ReactJS JavaScript + CSS Variables) để AI Agent triển khai đúng giao diện thiết kế (khớp 100% ảnh mẫu `POP-05`), đúng hợp đồng API, xử lý chuẩn luồng xung đột `R-17` và không làm ảnh hưởng các màn hình khác.  
> **Tài liệu bắt buộc đọc kèm:** `AGENTS.md`, `.agents/rules/01-business-rules.md`, `.agents/rules/02-backend-springboot.md`, `.agents/rules/03-frontend-react.md`, `docs/01-api-contract-and-errors.md`, `docs/02-design-system.md`, `docs/03-db-reference.md`, `docs/screens/DLG-02_注文取消確認.md`.

---

## 1. Thông tin Tổng quan (Metadata)

| Hạng mục | Giá trị |
| :--- | :--- |
| **Mã màn hình / Popup** | `POP-05` (`注文詳細` — Chi tiết đơn hàng) |
| **Loại hiển thị** | Modal L (căn giữa màn hình, phủ lớp nền mờ `backdrop`) |
| **Mở từ** | `SCR-02` (click vào 1 dòng đơn hàng) · hoặc **tự động mở lại sau xung đột (`R-17`)** từ `POP-03` / `DLG-02` / `POP-06` |
| **Vai trò được phép** | **Công khai nội bộ cửa hàng (Không có Login / Không phân quyền)** |
| **API liên quan** | `API-06` (`GET /api/v1/orders/{orderId}`), liên kết `API-04` (`POST /api/v1/orders/{orderId}/cancel` qua `DLG-02`) |
| **Popup liên kết** | `POP-03` (Thanh toán), `DLG-02` (Xác nhận hủy đơn), `POP-06` (Hoàn tiền), `POP-04` (Xem hóa đơn bán / hóa đơn hoàn tiền) |
| **Phạm vi ngoài task** | Không sửa logic tạo đơn `SCR-01`, không tự ý thay đổi logic tính thuế/tồn kho ngoài phạm vi xem chi tiết và điều phối popup con |

---

## 2. Quy tắc Cốt lõi (Chống hiểu nhầm cho AI)

1. **Khớp 100% giao diện ảnh thiết kế `POP-05`:**
   * **Header Popup:** Hiển thị tiêu đề `注文詳細` + mã đơn `No.XXXX` + badge trạng thái 4 màu (`未会計` / `会計済` / `取消` / `返金済`) bên trái; nút đóng `×` bo góc nền kem nhạt ở góc trên bên phải.
   * **Khối thông tin tóm tắt (Metadata Box):** Nền kem nhạt (`#FAF7F2`), bo góc, bố cục **2 cột** hiển thị thông tin theo trạng thái đơn (không liệt kê dàn trải thành 1 cột dọc).
   * **Bảng chi tiết món (5 cột):** `商品名` | `単価` | `数量` | `税率` | `金額 (税込)`. Cột `税率` hiển thị dạng pill nhỏ (`8%` / `10%`).
   * **Khối thuế & tổng cộng:** Căn phải bên dưới bảng món; dòng thuế hiển thị `8%対象 ¥1,470  うち消費税 ¥108` (và dòng `10%対象` nếu có); dòng `合計 (税込)` hiển thị số tiền cỡ lớn màu nâu đậm (`#8B5A2B`).
2. **Ẩn/hiện nút thao tác dựa trên cờ từ Server (`canPay`, `canCancel`, `canRefund`):**
   * Frontend **không tự suy đoán nghiệp vụ ngày/giờ** để bật/tắt nút mà tuân theo các cờ boolean `canPay`, `canCancel`, `canRefund` trả về từ `API-06`.
   * Đơn `未会計` của **ngày trước** (trường hợp batch 23:59 lỗi — `R-16`): server trả `canPay = false`, `canCancel = true` $\rightarrow$ chỉ hiện nút `注文取消` (mở biến thể ngày trước của `DLG-02`, không hoàn kho) và `閉じる`.
   * Đơn `会計済` của **ngày trước**: server trả `canRefund = false` $\rightarrow$ ẩn nút `返金`, chỉ cho phép xem hóa đơn (`レシート表示`).
3. **Cơ chế tự mở lại khi xung đột (`R-17`):**
   * Khi thao tác tại `POP-03` / `DLG-02` / `POP-06` nhận lỗi `409 ORDER_STATUS_CONFLICT` hoặc `422 REFUND_NOT_ALLOWED`, hệ thống đóng toàn bộ popup hiện tại, reload `SCR-02` + badge Header, gọi `API-06` và **tự mở lại `POP-05`** kèm **khung cảnh báo cam (Alert warning)** ở đầu phần nội dung khớp với trạng thái thanh toán mới nhất (tránh thu tiền 2 lần hoặc nhầm lẫn thao tác hoàn tiền).
4. **Tuân thủ chuẩn chung của dự án:**
   * Frontend dùng **ReactJS (JavaScript `.jsx`/`.js` + CSS Variables, KHÔNG dùng TypeScript, KHÔNG dùng Tailwind CSS)**.
   * Backend dùng **Spring Boot 3.3.5 + Java 21**, bọc JSON trong `ApiResponse<T>`.

---

## 3. Yêu cầu Giao diện & Thành phần UI (Khớp Design `POP-05`)

### 3.1. Bố cục tổng thể Modal (`OrderDetailModal.jsx`)
- **Overlay:** Nền tối mờ phủ toàn màn hình (`rgba(0, 0, 0, 0.45)`), click nút `×` hoặc nút `閉じる` (hoặc nhấn `Escape`) để đóng Modal.
- **Khung Modal:** Chiều rộng tiêu chuẩn Modal L (`max-width: 680px; width: 92%`), nền `#FFFFFF`, `border-radius: 16px`, `box-shadow` đậm, chia 3 vùng rõ rệt: **Header** – **Body (cuộn dọc nếu nhiều món)** – **Footer**.
- **Header Modal (`padding: 20px 24px`, viền dưới `1px solid #F0ECE6`):**
  - Trái: `注文詳細` (`font-size: 18px; font-weight: 700; color: #1F1A17`) + `No.0043` (`font-size: 15px; color: #6B625B; margin-left: 12px`) + Badge trạng thái (`会計済`, `未会計`, `取消`, `返金済` — dùng chung 4 màu chuẩn với `SCR-02`).
  - Phải: Nút `×` hình vuông bo góc (`36px × 36px`, nền `#F5F1EB`, `border-radius: 8px`).

### 3.2. Nội dung Body
1. **Khung cảnh báo xung đột (Top Message — Chỉ hiển thị khi mở lại do `R-17`):**
   - Đặt ngay đầu Body, nền cam nhạt (`#FFF7ED`), viền `1px solid #F59E0B`, chữ `#9A3412`, kèm icon `⚠`. Biến mất khi đóng `POP-05`.
2. **Khối thông tin đơn hàng (Metadata Box — nền `#FAF7F2`, `border-radius: 10px`, `padding: 16px 20px`, lưới 2 cột):**

   | Trạng thái đơn | Cột trái | Cột phải |
   | :--- | :--- | :--- |
   | **`会計済`** *(như ảnh mẫu)* | • `注文時刻`: `2026/12/15 (火) 18:28`<br>• `会計時刻`: `18:30`<br>• `お預り`: `¥2,000` *(chỉ khi `CASH`)* | • `ご利用区分`: `テイクアウト` / `イートイン`<br>• `お支払い方法`: `現金` / `カード`<br>• `お釣り`: `¥530` *(chỉ khi `CASH`)* |
   | **`未会計`** | • `注文時刻`: `YYYY/MM/DD (曜) HH:mm` | • `ご利用区分`: `テイクアウト` / `イートイン` |
   | **`取消`** | • `注文時刻`: `YYYY/MM/DD (曜) HH:mm`<br>• `取消時刻`: `HH:mm` | • `ご利用区分`: `テイクアウト` / `イートイン` |
   | **`返金済`** | Hiển thị đủ thông tin như `会計済` + **Khối thông tin hoàn tiền** (nền đỏ nhạt `#FEF2F2`, viền `#FECACA`) ngay bên dưới gồm: `返金日時`, `返金理由` và `備考` (nếu có). |

3. **Bảng chi tiết sản phẩm (5 cột, bo góc `10px`, viền `1px solid #EAE4DC`, header nền `#F3EFEA`):**
   - Dùng `font-variant-numeric: tabular-nums;` cho tất cả cột số.

   | STT | Tên cột (JP) | Field nguồn (`API-06`) | Căn lề | Định dạng hiển thị |
   | :-: | :--- | :--- | :---: | :--- |
   | 1 | `商品名` | `productName`, `note` | Trái | Tên món in đậm `#1F1A17`. Nếu có `note`, hiển thị dòng nhỏ phía dưới kèm icon `✎ 温めてください`. |
   | 2 | `単価` | `unitPrice` | Phải | `¥200` (màu chữ `#6B625B`). |
   | 3 | `数量` | `quantity` | Giữa | Số nguyên `2`, `3`, `1`. |
   | 4 | `税率` | `taxRate` | Giữa | Pill nhỏ nền `#F5F1EB`, chữ `#6B625B`, VD: `8%` hoặc `10%`. |
   | 5 | `金額 (税込)` | `amount` | Phải | `¥400` (in đậm `#1F1A17`). |

4. **Khối Thuế & Tổng tiền (căn phải bên dưới bảng món):**
   - Dòng chi tiết thuế theo từng mức có trong `taxes[]`: `8%対象 ¥1,470    うち消費税 ¥108` (chữ nhỏ `#6B625B`).
   - Đường kẻ ngang mảnh (`1px solid #F0ECE6`).
   - Dòng tổng cộng: Nhãn `合計 (税込)` (`font-weight: 700; color: #1F1A17`) + Giá trị `¥1,470` (`font-size: 26px; font-weight: 700; color: #8B5A2B`).

### 3.3. Footer & Quy tắc Nút theo Trạng thái (`padding: 16px 24px`, viền trên `1px solid #F0ECE6`)

| Trạng thái đơn | Nút bên trái | Nút bên phải |
| :--- | :--- | :--- |
| **`未会計` (hôm nay)** (`canPay=true, canCancel=true`) | `注文取消` (Danger outline) $\rightarrow$ mở `DLG-02` | `会計へ →` (Primary `#8B5A2B`) $\rightarrow$ mở `POP-03` |
| **`未会計` (ngày trước — `R-16`)** (`canPay=false, canCancel=true`) | `注文取消` (Danger outline) $\rightarrow$ mở `DLG-02` (biến thể ngày trước) | `閉じる` (Primary `#8B5A2B`) |
| **`会計済` (hôm nay)** (`canRefund=true`) *(như ảnh mẫu)* | `↩ 返金` (Danger outline: viền & chữ đỏ `#DC2626`) $\rightarrow$ mở `POP-06` | `🧾 レシート表示` (Outline viền `#D6CFC7`) $\rightarrow$ mở `POP-04 (SALE)` · `閉じる` (Primary `#8B5A2B`) |
| **`会計済` (ngày trước)** (`canRefund=false`) | *(Trống)* | `🧾 レシート表示` $\rightarrow$ mở `POP-04 (SALE)` · `閉じる` (Primary `#8B5A2B`) |
| **`返金済`** | *(Trống)* | `🧾 レシート表示` (`POP-04 SALE`) · `返金レシート表示` (`POP-04 REFUND`) · `閉じる` |
| **`取消`** | *(Trống)* | `閉じる` (Primary `#8B5A2B`) |

---

## 4. Đặc tả API Contract (Backend <-> Frontend)

> **Đồng bộ Wrapper:** Mọi endpoint sử dụng prefix `/api/v1` và bọc JSON trong `ApiResponse<T>`.

### 4.1. `API-06` — Lấy chi tiết 1 đơn hàng
- **Endpoint:** `GET /api/v1/orders/{orderId}`
- **Path Param:** `orderId` (`Long`, bắt buộc).
- **Response `200 OK`:**
  ```json
  {
    "success": true,
    "message": "OK",
    "data": {
      "orderId": 1043,
      "orderNo": "0043",
      "orderDate": "2026-12-15",
      "status": "PAID",
      "cancelType": null,
      "diningType": "TAKE_OUT",
      "orderedAt": "2026-12-15T18:28:00+07:00",
      "paidAt": "2026-12-15T18:30:00+07:00",
      "cancelledAt": null,
      "paymentMethod": "CASH",
      "receivedAmount": 2000,
      "changeAmount": 530,
      "totalQuantity": 6,
      "totalAmount": 1470,
      "taxes": [
        { "rate": 8, "target": 1470, "tax": 108 }
      ],
      "items": [
        {
          "productName": "メロンパン",
          "unitPrice": 200,
          "quantity": 2,
          "taxRate": 8,
          "amount": 400,
          "note": null
        },
        {
          "productName": "クロワッサン",
          "unitPrice": 230,
          "quantity": 3,
          "taxRate": 8,
          "amount": 690,
          "note": "温めてください"
        },
        {
          "productName": "カフェラテ",
          "unitPrice": 380,
          "quantity": 1,
          "taxRate": 8,
          "amount": 380,
          "note": null
        }
      ],
      "refund": null,
      "canRefund": true,
      "canCancel": false,
      "canPay": false
    }
  }
  ```
- **Quy tắc BE tính cờ quyền thao tác (dựa trên `LocalDate.now(clock)`):**
  - `canPay = (status == UNPAID) && orderDate.equals(today)`
  - `canCancel = (status == UNPAID)` *(cho phép hủy cả đơn ngày trước nếu batch lỗi — `R-16`)*
  - `canRefund = (status == PAID) && orderDate.equals(today)`

### 4.2. `API-04` — Hủy đơn hàng (khi bấm `注文取消` qua `DLG-02`)
- **Endpoint:** `POST /api/v1/orders/{orderId}/cancel`
- Chi tiết xử lý hoàn kho (chỉ hoàn kho khi đơn cùng ngày) và cập nhật `status = 'CANCELLED'` xem tại `docs/screens/DLG-02_注文取消確認.md`.

---

## 5. Bảng Dữ liệu Database liên quan (`bake_db`)

| Bảng | Cột sử dụng | Lưu ý truy vấn bắt buộc |
| :--- | :--- | :--- |
| `orders` | `order_id`, `order_no`, `order_date`, `dining_type`, `status`, `cancel_type`, `total_quantity`, `total_amount`, `target_amount_8`, `tax_amount_8`, `target_amount_10`, `tax_amount_10`, `payment_method`, `received_amount`, `change_amount`, `ordered_at`, `paid_at`, `cancelled_at` | Truy vấn theo `order_id`. Không tồn tại $\rightarrow$ trả `404 ORDER_NOT_FOUND`. |
| `order_details` | `order_detail_id`, `order_id`, `line_no`, `product_name`, `unit_price`, `quantity`, `subtotal`, `tax_rate`, `note` | Sắp xếp `line_no ASC`. Dùng dữ liệu snapshot tại thời điểm đặt hàng (không join lại giá mới từ `products`). |
| `refunds` | `refund_id`, `order_id`, `refund_amount`, `refund_method`, `reason`, `reason_note`, `refunded_at` | Left join theo `order_id` (chỉ có dữ liệu khi `status = 'REFUNDED'`). |

---

## 6. Xử lý Lỗi & Xung đột (Error & Conflict Handling — `R-17`)

### 6.1. Luồng xử lý xung đột (`409 ORDER_STATUS_CONFLICT` / `422 REFUND_NOT_ALLOWED`)
1. Khi thao tác tại `POP-03` / `DLG-02` / `POP-06` nhận mã lỗi xung đột, đóng toàn bộ popup/dialog đang mở.
2. Nếu đang đứng ở `SCR-01` thì chuyển sang `SCR-02` (lọc đúng ngày của đơn).
3. Tải lại danh sách `SCR-02` và cập nhật badge Header.
4. Gọi `API-06` và **tự mở lại `POP-05`** với dữ liệu trạng thái mới nhất, hiển thị khung cảnh báo cam (Top Message / Alert `warning`) ở đầu Body.

### 6.2. Bảng Top Message theo Trạng thái thanh toán (`status` / `paymentMethod` / `cancelType` / `errorCode`)

| Trạng thái đơn (`status`) | Điều kiện chi tiết (PTTT / Loại hủy / Mã lỗi) | Nội dung Top Message (Alert cam) |
| :--- | :--- | :--- |
| **`UNPAID` (`未会計`)** | Đơn ngày trước, bấm `会計` (`R-16`, `409`) | `前日の未会計注文のため会計できません。注文取消を行ってください。` |
| **`PAID` (`会計済`)** | `paymentMethod = CASH` (xung đột `409` từ `POP-03` / `DLG-02`) | `この注文は他の端末で現金にて会計済みです。` |
| **`PAID` (`会計済`)** | `paymentMethod = CARD` (xung đột `409` từ `POP-03` / `DLG-02`) | `この注文は他の端末でカードにて会計済みです。` |
| **`PAID` (`会計済`)** | Đơn ngày trước, bấm `返金` (`422 REFUND_NOT_ALLOWED`) | `当日の会計済み注文のみ返金できます。` |
| **`REFUNDED` (`返金済`)** | `paymentMethod = CASH` (xung đột `409` từ `POP-06`) | `この注文は他の端末で返金済み（現金）です。必要に応じて返金レシートを表示してお客様にお渡しください。` |
| **`REFUNDED` (`返金済`)** | `paymentMethod = CARD` (xung đột `409` từ `POP-06`) | `この注文は他の端末で返金済み（カード）です。カード端末での取消が完了している場合は、返金レシートを表示してお客様にお渡しください。` |
| **`CANCELLED` (`取消`)** | `cancelType = MANUAL` (xung đột `409` từ `POP-03` / `DLG-02`) | `この注文は他の端末で取消されています。` |
| **`CANCELLED` (`取消`)** | `cancelType = AUTO` (batch 23:59 tự động hủy — `R-16`) | `この注文は営業日終了（23:59）により自動取消されています。` |

### 6.3. Lỗi hệ thống khác
| HTTP Status | `errorCode` | Cách xử lý ở FE (`POP-05`) |
| :-: | :--- | :--- |
| `404` | `RESOURCE_NOT_FOUND` / `ORDER_NOT_FOUND` | Đóng `POP-05`, hiển thị Toast `注文が見つかりません。` và reload danh sách `SCR-02`. |
| `500` / Network | `INTERNAL_SERVER_ERROR` | Hiển thị Alert đỏ `通信エラーが発生しました。もう一度お試しください。` ngay trong popup, giữ nguyên trạng thái. |

---

## 7. Cấu trúc File dự kiến & Phạm vi Cô lập (Scope Control)

> **Lưu ý cho AI:** Chỉ sửa/tạo các file liên quan đến `POP-05` và tích hợp mở từ `SCR-02`. Không sửa logic màn khác.

### Backend (`backend/src/main/java/com/project/app/`)
- `controller/OrderHistoryController.java` (hoặc `OrderController.java`): Endpoint `GET /api/v1/orders/{orderId}` (`API-06`).
- `service/OrderDetailService.java` & `service/impl/OrderDetailServiceImpl.java`: Lấy dữ liệu đơn, chi tiết món, thông tin hoàn tiền và tính cờ `canPay` / `canCancel` / `canRefund`.
- `repository/OrderRepository.java`, `OrderDetailRepository.java`, `RefundRepository.java`.
- `dto/response/OrderDetailResponse.java`, `OrderDetailItemResponse.java`, `OrderTaxSummaryResponse.java`, `OrderRefundResponse.java`.
- `src/test/java/.../OrderDetailServiceImplTest.java`.

### Frontend (`frontend/src/`)
- `services/orderHistoryApi.js`: Bổ sung hàm `getOrderDetail(orderId)` gọi `GET /api/v1/orders/${orderId}`.
- `pages/history/OrderDetailModal.jsx`: Component `POP-05` (hỗ trợ prop `orderId`, `conflictMessage`, `onClose`, `onOpenPay`, `onOpenCancel`, `onOpenRefund`, `onOpenReceipt`).
- `pages/history/OrderDetailModal.css`: CSS thuần dùng CSS Variables (khối metadata 2 cột nền `#FAF7F2`, bảng 5 cột, pill thuế suất, tổng tiền nâu `#8B5A2B`, nút footer).

---

## 8. Tiêu chí Nghiệm thu & Test Cases (Checklist)

### 8.1. Backend Unit Tests (JUnit 5 + Mockito)
1. **Lấy chi tiết đơn `PAID` hôm nay:** Trả đủ `items[]` đúng thứ tự `line_no ASC`, `taxes[]`, `receivedAmount`, `changeAmount`, và `canRefund = true, canCancel = false, canPay = false`.
2. **Lấy chi tiết đơn `PAID` ngày trước:** `canRefund = false` (chặn hoàn tiền qua ngày).
3. **Lấy chi tiết đơn `UNPAID` ngày trước (`R-16`):** `canPay = false`, `canCancel = true`.
4. **Lấy chi tiết đơn `REFUNDED`:** Trả kèm object `refund` (`reason`, `reasonNote`, `refundedAt`) và cả 3 cờ `canPay/canCancel/canRefund = false`.
5. **Đơn không tồn tại:** Truyền `orderId` không có trong DB $\rightarrow$ ném `404 ORDER_NOT_FOUND`.

### 8.2. Frontend / QA Manual Checklist
- [ ] Giao diện khớp ảnh thiết kế: Header hiển thị `注文詳細 No.XXXX` + badge trạng thái + nút `×`; Khối metadata 2 cột nền kem nhạt; Bảng 5 cột có pill `8%`/`10%`; Phần thuế & `合計 (税込)` căn phải màu nâu đậm.
- [ ] Hiển thị đúng dòng ghi chú `✎ ...` bên dưới tên món nếu sản phẩm có `note`.
- [ ] Đơn `会計済` (hôm nay): Footer hiển thị đúng `↩ 返金` bên trái, `🧾 レシート表示` và `閉じる` bên phải; đơn `会計済` (ngày trước) ẩn nút `↩ 返金`.
- [ ] Đơn `未会計` (hôm nay): hiển thị `注文取消` và `会計へ →`; đơn `未会計` (ngày trước) chỉ hiển thị `注文取消` và `閉じる`.
- [ ] Đơn `返金済`: hiển thị khối nền đỏ nhạt thông tin hoàn tiền và 2 nút xem hóa đơn (`レシート表示` & `返金レシート表示`).
- [ ] Khi có xung đột `409` / `422`: Top Message hiển thị khớp đúng trạng thái (`UNPAID` / `PAID` / `REFUNDED` / `CANCELLED`), phương thức thanh toán (`現金` / `カード`) và loại hủy (`MANUAL` / `AUTO`), đồng thời tự mất khi đóng `POP-05`.
- [ ] Chạy `mvn test` (Backend) và `npm run build` (Frontend) đều pass 0 lỗi.