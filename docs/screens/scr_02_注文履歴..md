# Screen Specification: SCR-02 — 注文履歴画面（Lịch sử đơn hàng）

> **Mục tiêu tài liệu:** Đặc tả kỹ thuật chi tiết cho Backend (Spring Boot 3.3.5 / Java 21) và Frontend (ReactJS JavaScript + CSS Variables) để AI Agent triển khai đúng giao diện thiết kế (khớp 100% ảnh mẫu `SCR-02`), đúng hợp đồng API, không sửa lấn sang các màn hình khác (`SCR-01`, `SCR-03`, `SCR-04`) và tuân thủ đầy đủ quy tắc nghiệp vụ `FRESH BAKERY`.  
> **Tài liệu bắt buộc đọc kèm:** `AGENTS.md`, `.agents/rules/01-business-rules.md`, `.agents/rules/02-backend-springboot.md`, `.agents/rules/03-frontend-react.md`, `docs/01-api-contract-and-errors.md`, `docs/02-design-system.md`, `docs/03-db-reference.md`.

---

## 1. Thông tin Tổng quan (Metadata)

| Hạng mục | Giá trị |
| :--- | :--- |
| **Mã màn hình** | `SCR-02` (`注文履歴画面` — Lịch sử đơn hàng) |
| **Mục Header Navigation** | Tab thứ 2: `注文履歴` (hiển thị badge đỏ đếm số đơn `未会計` khi `unpaidCount > 0`) |
| **Frontend Route** | `/history` |
| **Vai trò được phép** | **Công khai nội bộ cửa hàng (Không có Login / Không phân quyền)** — mọi nhân viên thao tác trực tiếp |
| **API liên quan** | `API-05` (`GET /api/v1/orders`), mở Popup chi tiết `POP-05` qua `API-06` (`GET /api/v1/orders/{orderId}`) |
| **Popup liên kết** | `POP-05` (Chi tiết đơn hàng — bấm vào dòng), `POP-03` (Thanh toán đơn `未会計`), `POP-06` (Hoàn tiền `返金`), `DLG-02` (Hủy đơn `注文取消`) |
| **Phạm vi ngoài task** | Không sửa logic tạo đơn ở `SCR-01`, không sửa màn tồn kho `SCR-03` và Dashboard `SCR-04` |

---

## 2. Quy tắc Cốt lõi (Chống hiểu nhầm cho AI)

1. **Khớp 100% giao diện ảnh thiết kế `SCR-02`:**
   * **Bộ lọc trạng thái (`注文状態`) là Dropdown**, KHÔNG dùng dãy Chip rời như bản nháp cũ. Toàn bộ 5 thành phần lọc nằm trên **1 hàng ngang duy nhất** bên trong thẻ nội dung chính.
   * **Bảng hiển thị đúng 6 cột dữ liệu chính** (`注文時刻`, `ご利用区分`, `点数`, `合計 (税込)`, `お支払い方法`, `状態`), **KHÔNG hiển thị cột `No.`** ở đầu bảng.
   * **Làm nổi bật dòng `未会計`:** Các dòng có trạng thái `UNPAID` (`未会計`) phải có nền màu kem cam nhạt (`#FFF7ED` / `var(--color-row-unpaid)`) để nhân viên nhận diện ngay đơn chưa thu tiền, khác biệt với nền trắng (`#FFFFFF`) của các trạng thái khác.
   * **Phân trang:** Mặc định **10 dòng/trang**, thanh phân trang (`<` `1` `2` `3` `>`) căn **góc dưới bên phải** bên trong Card chính (không hiển thị dòng chữ `48件中 1-20件を表示` ở góc trái).
2. **Nghiệp vụ đơn `未会計` quá ngày (`R-16`):**
   * Bình thường đơn `未会計` của ngày trước sẽ tự động chuyển sang `取消` lúc `23:59`.
   * Nếu batch lỗi khiến đơn ngày trước vẫn còn trạng thái `未会計`, khi mở `POP-05` chỉ cho phép `注文取消` (không hoàn kho), không cho phép thanh toán (`会計`).
3. **Tự động cập nhật (Polling) & Đồng bộ Badge Header:**
   * Tự động gọi lại `API-05` mỗi **15 giây** cho trang hiện tại (giữ nguyên bộ lọc và số trang đang xem).
   * Cập nhật lại số đếm badge đỏ trên tab `注文履歴` (`unpaidCount`) từ response của `API-05` và sau khi đóng `POP-03` / `DLG-02` / `POP-06` thành công.
4. **Tuân thủ chuẩn chung của dự án:**
   * Frontend dùng **ReactJS (JavaScript `.jsx`/`.js` + CSS Variables, KHÔNG dùng TypeScript, KHÔNG dùng Tailwind CSS)**.
   * Backend dùng **Spring Boot 3.3.5 + Java 21**, bọc JSON trong `ApiResponse<T>`, dùng `Clock` tiêm qua Spring Bean cho xử lý ngày/giờ (`R-14`).

---

## 3. Yêu cầu Giao diện & Thành phần UI (Khớp Design `SCR-02`)

### 3.1. Bố cục tổng thể
- **Nền trang (Page Background):** Màu kem ấm (`#FAF7F2` / `var(--color-bg-page)`).
- **Header chung (`COM-01` — `Header.jsx`):**
  - Thanh ngang trên cùng nền trắng `#FFFFFF`, có viền dưới mảnh.
  - **Trái:** Icon bánh mì nền nâu bo góc (`#8B5A2B`) + tên hệ thống `ベーカリー販売管理`.
  - **Giữa:** 4 nút điều hướng dạng pill/bo góc:
    1. `注文登録`
    2. **`注文履歴` (Active):** Nền nâu đậm `#8B5A2B`, chữ trắng, có badge tròn đỏ góc trên bên phải hiển thị `unpaidCount` (VD: `2`, ẩn khi `= 0`).
    3. `在庫一覧`: Có badge tròn đỏ hiển thị số bánh tồn kho thấp $\le 5$ (VD: `5`).
    4. `売上ダッシュボード`
  - **Phải:** Khối hiển thị ngày giờ hiện tại dạng `YYYY/MM/DD (曜) HH:mm` (VD: `2026/12/15 (火) 19:05`), nền kem nhạt `#F3EFEA`, bo góc `8px`.
- **Thẻ nội dung chính (Main Card):**
  - Nằm giữa trang, nền `#FFFFFF`, viền `1px solid #EAE4DC`, `border-radius: 16px`, `box-shadow` nhẹ, chứa trọn bộ **Thanh bộ lọc + Bảng dữ liệu + Phân trang**.
- **Khu vực bộ lọc (Filter Bar — nằm trên cùng bên trong Main Card, 1 hàng ngang `display: flex; gap: 12px; padding: 20px;`):**
  1. **Chọn ngày (Date Picker):**
     - Hiển thị icon lịch + ngày định dạng `YYYY/MM/DD (曜)` (VD: `2026/12/15 (火)`), nền `#FAF8F5`, viền `1px solid #E2DCD5`, `border-radius: 10px`.
     - Mặc định: Ngày hiện tại. **Không cho phép chọn ngày tương lai** (`max = today`).
  2. **Dropdown `注文状態` (Trạng thái đơn):**
     - Hiển thị nhãn tiền tố mờ `注文状態` + giá trị đang chọn in đậm (VD: `注文状態 すべて ⌄`).
     - Các tùy chọn: `すべて` (mặc định) / `未会計` / `会計済` / `取消` / `返金済`.
  3. **Dropdown `ご利用区分` (Hình thức phục vụ):**
     - Hiển thị `ご利用区分 すべて ⌄`.
     - Các tùy chọn: `すべて` (mặc định) / `イートイン` / `テイクアウト`.
  4. **Dropdown `お支払い方法` (Phương thức thanh toán):**
     - Hiển thị `お支払い方法 すべて ⌄`.
     - Các tùy chọn: `すべて` (mặc định) / `現金` / `カード` *(Lưu ý: đơn `未会計` và `取消` không khớp khi chọn `現金` hoặc `カード`)*.
  5. **Ô tìm kiếm `注文No.で検索`:**
     - Chiếm phần chiều rộng còn lại (`flex: 1`), có icon kính lúp bên trái, placeholder `注文No.で検索`.
     - Chỉ nhận số, khớp chính xác sau khi bỏ các số `0` ở đầu (VD: nhập `42` khớp với `0042`).
  - **Quy tắc chung bộ lọc:** Thay đổi bất kỳ bộ lọc nào $\rightarrow$ tự động reset `page = 1` và gọi lại `API-05`.

### 3.2. Bảng danh sách lịch sử đơn hàng (6 cột chính)
- **Header bảng:** Nền kem xám nhạt (`#F3EFEA`), chữ nhỏ đậm màu nâu xám (`#6B625B`), không có đường kẻ dọc giữa các cột, chỉ có đường kẻ ngang mảnh (`1px solid #F0ECE6`) ngăn cách các dòng.
- **Số liệu dùng `font-variant-numeric: tabular-nums;`.**

| STT | Tên cột (JP) | Field nguồn (`API-05`) | Căn lề | Định dạng hiển thị & Quy tắc UI |
| :-: | :--- | :--- | :---: | :--- |
| 1 | `注文時刻` | `orderedAt` | Trái / Giữa | Định dạng `HH:mm` (VD: `18:41`, `18:38`), màu chữ `#5C534B`. |
| 2 | `ご利用区分` | `diningType` | Trái | Map: `EAT_IN` $\rightarrow$ `イートイン`, `TAKE_OUT` $\rightarrow$ `テイクアウト`, chữ đậm vừa `#2C241E`. |
| 3 | `点数` | `totalQuantity` | Giữa | Định dạng `N点` (VD: `3点`, `2点`, `6点`). |
| 4 | `合計 (税込)` | `totalAmount`, `refundAmount` | Phải | Định dạng `¥1,120` (in đậm `#1F1A17`). Nếu đơn `返金済` có `refundAmount`, hiển thị `¥1,640` (không gạch ngang). |
| 5 | `お支払い方法` | `paymentMethod` | Trái | Map: `CASH` $\rightarrow$ `現金`, `CARD` $\rightarrow$ `カード`, `null` (với `未会計`/`取消`) $\rightarrow$ `—`. |
| 6 | `状態` | `status` | Giữa | Badge dạng pill bo tròn (`border-radius: 999px`, `font-size: 12px`, `font-weight: 600`) với 4 màu chuẩn:<br>• `UNPAID` (`未会計`): nền `#FFF3E0`, viền `#F59E0B`, chữ `#C2410C`.<br>• `PAID` (`会計済`): nền `#DCFCE7`, viền `#86EFAC`, chữ `#15803D`.<br>• `CANCELLED` (`取消`): nền `#F3F4F6`, viền `#D1D5DB`, chữ `#4B5563`.<br>• `REFUNDED` (`返金済`): nền `#FEE2E2`, viền `#FCA5A5`, chữ `#B91C1C`. |

- **Màu nền dòng (Row Styling):**
  - Dòng có `status === 'UNPAID'` (`未会計`): nền `#FFF7ED` (nhấn mạnh đơn cần xử lý).
  - Các dòng khác (`PAID`, `CANCELLED`, `REFUNDED`): nền `#FFFFFF`, hover chuyển `#FAF7F2`, `cursor: pointer`.
- **Sắp xếp mặc định:** Mới nhất trên cùng (`orderNo DESC` / `orderedAt DESC`).

### 3.3. Tương tác, Trạng thái & Phân trang
- **Click vào dòng đơn hàng:** Mở Popup chi tiết `POP-05` (`OrderDetailModal.jsx`), truyền `orderId` để tải chi tiết món, thuế 8%/10% và các nút thao tác (`会計` / `注文取消` với đơn `未会計`, `返金` với đơn `会計済`).
- **Phân trang (Server-side Pagination):**
  - Đặt ở góc dưới **bên phải** bên trong Main Card (`display: flex; justify-content: flex-end; gap: 8px; padding: 16px 20px;`).
  - Các nút vuông bo góc (`36px × 36px`, `border-radius: 8px`): `<`, `1`, `2`, `3`, `>`.
  - Trang hiện tại: nền nâu đậm `#8B5A2B`, chữ trắng; các trang khác: nền trắng, viền `#E2DCD5`. Nút `<` disable ở trang 1, nút `>` disable ở trang cuối.
  - Kích thước trang mặc định: **`size = 10`** bản ghi/trang.
- **Trạng thái UI bắt buộc:**
  - `Loading`: Hiển thị trạng thái tải nhẹ (không giật layout khi polling 15 giây chạy ngầm).
  - `Empty State`: Khi `items.length === 0` $\rightarrow$ hiển thị giữa bảng dòng chữ `該当する注文がありません`.
  - `Error State`: Hiển thị Toast thông báo lỗi khi gọi API thất bại.

---

## 4. Đặc tả API Contract (Backend <-> Frontend)

> **Đồng bộ Wrapper:** Mọi endpoint sử dụng prefix `/api/v1` và bọc JSON trong `ApiResponse<T>` theo chuẩn `docs/01-api-contract-and-errors.md`.

### 4.1. `API-05` — Lấy danh sách lịch sử đơn hàng
- **Endpoint:** `GET /api/v1/orders`
- **Query Params:**
  - `date`: `YYYY-MM-DD` (tùy chọn, mặc định ngày hôm nay theo `Clock` của server; không hợp lệ nếu là ngày tương lai).
  - `status`: `String` (tùy chọn: `UNPAID` | `PAID` | `CANCELLED` | `REFUNDED`; bỏ trống hoặc không truyền = `すべて`).
  - `diningType`: `String` (tùy chọn: `EAT_IN` | `TAKE_OUT`; bỏ trống = `すべて`).
  - `paymentMethod`: `String` (tùy chọn: `CASH` | `CARD`; bỏ trống = `すべて`).
  - `orderNo`: `String` (tùy chọn, chỉ số; BE chuẩn hóa bỏ số `0` đầu hoặc pad 4 chữ số để khớp chính xác `42` = `0042`).
  - `page`: `Integer` (tùy chọn, mặc định `1`, bắt buộc `>= 1`).
  - `size`: `Integer` (tùy chọn, mặc định **`10`**, bắt buộc `>= 1`).
- **Response `200 OK`:**
  ```json
  {
    "success": true,
    "message": "OK",
    "data": {
      "items": [
        {
          "orderId": 1048,
          "orderNo": "0048",
          "orderedAt": "2026-12-15T18:41:00+07:00",
          "diningType": "EAT_IN",
          "totalQuantity": 3,
          "totalAmount": 690,
          "refundAmount": null,
          "paymentMethod": null,
          "status": "UNPAID"
        },
        {
          "orderId": 1047,
          "orderNo": "0047",
          "orderedAt": "2026-12-15T18:38:00+07:00",
          "diningType": "TAKE_OUT",
          "totalQuantity": 2,
          "totalAmount": 580,
          "refundAmount": null,
          "paymentMethod": null,
          "status": "UNPAID"
        }
      ],
      "unpaidCount": 2,
      "page": {
        "page": 1,
        "size": 10,
        "totalItems": 28,
        "totalPages": 3
      }
    }
  }
  ```
- **Quy tắc BE:**
  - `unpaidCount`: Luôn đếm tổng số đơn `status = 'UNPAID'` của **ngày hôm nay** (hoặc ngày đang lọc theo quy ước chung `COM-01`) để hiển thị đồng bộ trên badge Header.
  - Sắp xếp kết quả theo `ordered_at DESC, order_id DESC`.

---

## 5. Bảng Dữ liệu Database liên quan (`bake_db`)

| Bảng | Cột sử dụng | Lưu ý truy vấn bắt buộc |
| :--- | :--- | :--- |
| `orders` | `order_id`, `order_no`, `order_date`, `ordered_at`, `dining_type`, `total_quantity`, `total_amount`, `payment_method`, `status` | Lọc theo `order_date = :date` và các điều kiện bộ lọc tùy chọn. Sắp xếp `ordered_at DESC`. |
| `refunds` | `refund_id`, `order_id`, `refund_amount`, `refunded_at` | Left join để lấy `refundAmount` cho các đơn có `status = 'REFUNDED'`. |
| `order_details` | `order_detail_id`, `order_id`, `product_name`, `quantity`, `unit_price`, `tax_rate` | Dùng khi mở chi tiết `POP-05` (`API-06`). |

---

## 6. Xử lý Lỗi (Error Handling)

| HTTP Status | `errorCode` | Điều kiện phát sinh | Cách xử lý ở FE (`SCR-02`) |
| :-: | :--- | :--- | :--- |
| `400` | `VALIDATION_ERROR` | `date` sai định dạng / là ngày tương lai, hoặc `page < 1` / `size < 1` | Hiển thị Toast lỗi tham số, giữ nguyên dữ liệu bảng hiện tại. |
| `404` | `RESOURCE_NOT_FOUND` | Bấm vào dòng nhưng đơn không còn tồn tại khi gọi `POP-05` | Hiển thị Toast không tìm thấy đơn và tự động reload danh sách `API-05`. |
| `500` | `INTERNAL_SERVER_ERROR` | Lỗi máy chủ / kết nối Aiven MySQL | Hiển thị Toast lỗi hệ thống chung, không làm trắng trang. |

---

## 7. Cấu trúc File dự kiến & Phạm vi Cô lập (Scope Control)

> **Lưu ý cho AI:** Chỉ sửa/tạo các file thuộc phạm vi `SCR-02`. Không tự ý chỉnh sửa logic của `SCR-01`, `SCR-03`, `SCR-04`.

### Backend (`backend/src/main/java/com/project/app/`)
- `controller/OrderHistoryController.java` (hoặc `OrderController.java`): Endpoint `GET /api/v1/orders` (`API-05`).
- `service/OrderHistoryService.java` & `service/impl/OrderHistoryServiceImpl.java`.
- `repository/OrderRepository.java`: Query động lọc theo `orderDate`, `status`, `diningType`, `paymentMethod`, `orderNo` + phân trang `Pageable`.
- `dto/response/OrderHistoryListResponse.java`, `OrderHistoryItemResponse.java`.
- `src/test/java/.../OrderHistoryServiceImplTest.java`.

### Frontend (`frontend/src/`)
- `services/orderHistoryApi.js`: Hàm `getOrderHistory(params)` gọi `GET /api/v1/orders`.
- `pages/history/HistoryPage.jsx`: Trang chính `SCR-02` (Main Card chứa Filter Bar 1 hàng, Bảng 6 cột, Phân trang góc dưới phải, Polling 15 giây).
- `pages/history/HistoryPage.css`: CSS thuần sử dụng CSS Variables từ `docs/02-design-system.md` (nền dòng `未会計`, 4 màu badge, nút phân trang nâu `#8B5A2B`).
- `pages/history/OrderDetailModal.jsx`: Popup `POP-05` khi click vào 1 dòng đơn hàng.
- `App.jsx`: Route `/history` đã trỏ sẵn tới `HistoryPage.jsx` trong Shared Base (không cần sửa).

---

## 8. Tiêu chí Nghiệm thu & Test Cases (Checklist)

### 8.1. Backend Unit Tests (JUnit 5 + Mockito)
1. **Lọc mặc định theo ngày hôm nay:** Không truyền `date` $\rightarrow$ tự động lấy ngày theo `Clock`, trả tối đa `10` bản ghi/trang, sắp xếp mới nhất trước.
2. **Lọc theo `orderNo` bỏ số 0 đầu:** Truyền `orderNo="42"` khớp đúng bản ghi `order_no="0042"`.
3. **Lọc kết hợp `status`, `diningType`, `paymentMethod`:** Truyền `paymentMethod="CASH"` không trả về đơn `UNPAID` hoặc `CANCELLED`.
4. **Validation ngày tương lai:** Truyền `date` lớn hơn ngày hiện tại $\rightarrow$ trả `400 VALIDATION_ERROR`.

### 8.2. Frontend / QA Manual Checklist
- [ ] Giao diện khớp ảnh thiết kế: nền trang kem ấm `#FAF7F2`, 1 Main Card trắng bo góc chứa đủ Filter Bar (1 hàng ngang), Bảng 6 cột và Phân trang góc dưới bên phải.
- [ ] Header active đúng tab `注文履歴` màu nâu đậm kèm badge đỏ `unpaidCount` (ẩn khi `= 0`).
- [ ] 5 bộ lọc hoạt động đúng: Date Picker (chặn ngày tương lai), 3 Dropdown (`注文状態`, `ご利用区分`, `お支払い方法`) và ô tìm `注文No.で検索`; đổi bất kỳ bộ lọc nào đều reset về trang `1`.
- [ ] Bảng hiển thị đúng 6 cột (`注文時刻`, `ご利用区分`, `点数`, `合計 (税込)`, `お支払い方法`, `状態`), tối đa **10 dòng/trang**, không thừa cột `No.`.
- [ ] Các dòng `未会計` được tô nền kem cam nhạt nổi bật; 4 trạng thái (`未会計`, `会計済`, `取消`, `返金済`) hiển thị đúng 4 màu badge pill.
- [ ] Bấm vào bất kỳ dòng nào đều mở `POP-05` đúng `orderId`; đóng `POP-03` / `DLG-02` / `POP-06` thành công thì bảng và badge tự cập nhật.
- [ ] Polling mỗi 15 giây tự cập nhật dữ liệu trang hiện tại mà không làm mất bộ lọc đang chọn.
- [ ] Khi không có đơn phù hợp, hiển thị đúng thông báo `該当する注文がありません`.
- [ ] Chạy `mvn test` (Backend) và `npm run build` (Frontend) đều pass 0 lỗi.