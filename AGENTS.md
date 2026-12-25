# AGENTS.md — Project-2: FRESH BAKERY 販売管理システム

> **Vai trò của file này:** Đây là "Hiến pháp dự án" (Single Source of Truth) cho toàn bộ AI Agent (Antigravity, Claude Code và Codex). Mọi hành động phân tích, lập kế hoạch và viết code (Backend & Frontend) **bắt buộc** tuân thủ các quy tắc trong file này để 4 thành viên phát triển song song không xung đột kiến trúc, dữ liệu hay nghiệp vụ.

## 1. Tổng quan Dự án & Phạm vi (Scope)

- **Tên hệ thống:** FRESH BAKERY — Hệ thống quản lý bán hàng tiệm bánh (`ベーカリー販売管理システム`).
- **Môi trường vận hành:** Chạy trên **PC** (viewport chuẩn `1920×1080`, không vỡ ở `1024–1366px`), kết nối **MySQL 8.0 trên Aiven Cloud** dùng chung cho cả 4 thành viên (**không sử dụng Docker**).
- **Phạm vi ngoài dự án (Out of Scope — KHÔNG tự ý code thêm):**
  - Đăng nhập / đăng ký / phân quyền tài khoản cá nhân (`R-15`: mọi máy quầy dùng chung dữ liệu).
  - Thanh toán mã QR (chỉ hỗ trợ `CASH` Tiền mặt và `CARD` Thẻ).
  - Quản lý số lượng tồn kho cho đồ uống (đồ uống chỉ có trạng thái `売切` theo ngày qua `sold_out_date`).
  - Màn hình CRUD danh mục / sản phẩm master (quản lý trực tiếp bằng SQL).
  - Kết nối máy in hóa đơn vật lý (dùng `window.print()`).
- **Trạng thái nền tảng:** DDL 8 bảng (`Database_FreshBakery.sql`) và dữ liệu mẫu (`Database_Sample_Test.sql`) đã được nạp lên `bake_db` (Aiven Cloud). **Không tự ý thay đổi cấu trúc 8 bảng DB** khi chưa có sự thống nhất của cả nhóm.

## 2. Tech Stack & Cấu hình thực tế (Locked Stack)

Tuyệt đối không tự ý cài thêm framework/thư viện thay thế ngoài bộ công nghệ đã chốt:

| Thành phần | Công nghệ & Phiên bản chuẩn trong Code Base |
| :--- | :--- |
| **Backend (`backend/`)** | **Java 21**, **Maven**, **Spring Boot 3.3.5**, Spring Web, Spring Data JPA, Validation, Lombok, Swagger (Springdoc OpenAPI `2.6.0`). **KHÔNG dùng Spring Security / JWT.** |
| **Frontend (`frontend/`)** | **Node.js 20.x**, **ReactJS (JavaScript `.jsx` / `.js` — KHÔNG dùng TypeScript)**, Vite, React Router DOM, Axios, **Chart.js + `react-chartjs-2`**. |
| **Styling & Assets** | **CSS Variables (`frontend/src/assets/styles/main.css`) + CSS theo component (KHÔNG dùng Tailwind CSS)**. Ảnh 50 loại bánh dùng CSS Sprite (`bread-sprite.css` + `bread-sprite.jpg`). |
| **Database** | **MySQL 8.0 (Aiven Cloud)** — Database name: **`bake_db`** (`utf8mb4` / `utf8mb4_unicode_ci`), `ddl-auto: none`, `connectionTimeZone=LOCAL`. |
| **API Base URL** | **`http://localhost:8080/api/v1`** (CORS mở cho `http://localhost:5173`). |

## 3. Bản đồ 18 Màn hình, Popup & Hộp thoại (`COM-01`, `SCR-01 ~ 04`, `POP-01 ~ 09`, `DLG-01 ~ 04`)

Mọi tên file, route, component và tài liệu phải ánh xạ đúng danh sách sau:

| Mã chuẩn | Loại | Tên màn hình / Popup | API liên quan | Lưu ý chốt quan trọng |
| :--- | :--- | :--- | :--- | :--- |
| **`COM-01`** | Component | 共通ヘッダー (Header dùng chung) | `API-14, 15` | 4 tab đúng thứ tự; đồng hồ giờ server; badge đỏ `注文履歴` (`未会計` hôm nay) và `在庫一覧` (`要発注 + 売切` hôm nay); polling 15s |
| **`SCR-01`** | Screen | 注文登録 (Đăng ký đơn hàng) | `API-01` | 2 cột không cuộn trang; ẩn rượu `< 17:00`; khóa `イートイン` `>= 20:30`; ảnh bánh dùng `bread-sprite.css`; polling 15s |
| **`POP-01`** | Modal M | 商品詳細 (Chi tiết sản phẩm) | — | Chọn số lượng (bánh <= tồn còn lại, đồ uống max 99) + ghi chú `備考` (<= 50 ký tự) |
| **`POP-02`** | Modal L | 注文確定 (Xác nhận đơn hàng) | `API-02` | Tạo đơn `UNPAID` & **trừ kho ngay**; thiếu hàng (`409 STOCK_SHORTAGE`) -> tự giảm giỏ + cảnh báo để xác nhận lại |
| **`POP-03`** | Modal L | 会計 (Thanh toán) | `API-03, 06` | Chọn `CASH` / `CARD`; `×` / `Esc` mở `DLG-02` (không đóng treo đơn `未会計`) |
| **`POP-04`** | Modal M | レシート (Hóa đơn / Hoàn tiền) | `API-08` | In bằng `window.print()`, không in `note`; hiển thị thuế tách riêng 8% / 10% |
| **`SCR-02`** | Screen | 注文履歴 (Lịch sử đơn hàng) | `API-05` | Phân trang 20 dòng; không có hàng chip tổng hợp ngày; chip `未会計` có badge đếm; polling 15s |
| **`POP-05`** | Modal L | 注文詳細 (Chi tiết đơn hàng) | `API-06` | Hiện nút theo cờ `canPay`, `canCancel`, `canRefund`; nơi nhận cảnh báo xung đột `R-17` |
| **`POP-06`** | Modal M | 返金 (Hoàn tiền) | `API-07` | Toàn bộ đơn, trong ngày, bắt buộc chọn lý do (`その他` bắt buộc `備考`) + tick checkbox bánh còn ở quầy |
| **`SCR-03`** | Screen | 在庫一覧 (Quản lý tồn kho) | `API-09` | 2 tab `パン｜ドリンク`; lọc bằng dropdown (`カテゴリ`, `状態`); đồ uống dùng nút `売切にする` / `販売再開` (không toggle); polling 15s |
| **`POP-07`** | Modal L/M | 入庫 (Nhập kho bánh) | `API-09, 10` | Chỉ bánh, chỉ hôm nay, `1..30` cái/SP/lần, all-or-nothing |
| **`SCR-04`** | Screen | 売上ダッシュボード (Dashboard) | `API-12, 13` | Chỉ tính đơn `PAID` theo `paid_at`; `表示：売上｜個数` dùng chung 4 biểu đồ; KPI 3:1:1; tối đa 31 ngày; polling 60s |
| **`POP-08`** | Modal L | 商品別売上一覧 (Bảng chi tiết SP) | `API-13` | Sort chevron 2 cột `販売個数` / `売上（税込）`, hiện cả SP bán `0` ở cuối |
| **`POP-09`** | Modal XL | グラフ拡大表示 (Phóng to biểu đồ) | `API-12, 13` | Mở từ nút `⤢` trên 3 biểu đồ của `SCR-04` |
| **`DLG-01 ~ 04`** | Dialog S | カートクリア / 注文取消 / 売切 / 販売再開 | `API-04, 11` | Không có nút `×`; `Esc` = nút trái; mở lên **focus nút trái**; lỗi mạng hiện alert trong DLG |

## 4. Quy tắc Nghiệp vụ Bất biến (`R-01` ~ `R-17`)

Xem chi tiết công thức và 19 Unit Test bắt buộc tại `.agents/rules/01-business-rules.md`. Tóm tắt cốt lõi:
- **`R-01`, `R-02`:** Giá đã gồm thuế (`税込`). Thuế tách ngược theo từng mức, làm tròn xuống bằng chia nguyên: `tax = target * rate / (100 + rate)` (`TAKE_OUT` 8%, `EAT_IN` 10%, có cồn luôn 10%).
- **`R-03`, `R-05`, `R-11`:** Trừ kho bánh lúc `注文確定` (`API-02`), tồn kho theo ngày (không mang sang hôm sau), `要発注` khi tồn `<= 5`, nhập kho `1..30` cái/lần.
- **`R-04`:** Đồ uống không đếm tồn, chỉ có `sold_out_date = hôm nay` (qua ngày tự hết).
- **`R-06`, `R-07`, `R-14`:** `イートイン` đến `20:30` (`EAT_IN_CLOSED`); đồ uống có cồn từ `17:00` (`ALCOHOL_NOT_AVAILABLE`). Mọi mốc giờ lấy theo **giờ máy server** qua bean `Clock`.
- **`R-08`, `R-09`, `R-10`, `R-16`:** 4 trạng thái (`UNPAID`, `PAID`, `CANCELLED`, `REFUNDED`). Hủy `UNPAID` hôm nay hoàn kho; batch `23:59` tự hủy `UNPAID` không hoàn kho; hoàn tiền toàn bộ đơn `PAID` trong ngày khi bánh còn ở quầy (`confirmedAtCounter = true`).
- **`R-12`, `R-13`, `R-15`, `R-17`:** Dashboard chỉ tính `PAID` theo `paid_at`; `order_no` đánh lại từ `0001` mỗi ngày; khóa dòng `orders` -> `daily_stocks` (`product_id ASC`); xung đột trạng thái (`409 ORDER_STATUS_CONFLICT`) xử lý tập trung bằng hook `useOrderConflict`.

## 5. Quy ước Kỹ thuật API, Database & Design System

- **Wrapper Response chuẩn (`ApiResponse<T>`):** Mọi API bọc trong `ApiResponse<T>` (`success`, `message`, `data`, `timestamp`, và `errorCode` khi lỗi).
- **Entity & Soft Delete:** Chỉ `categories` và `products` có `deleted_at` (mọi query bắt buộc lọc `deleted_at IS NULL`). 6 bảng giao dịch (`daily_stocks`, `stock_ins`, `orders`, `order_details`, `refunds`, `order_sequences`) **không có `deleted_at`**.
- **Mã `errorCode` chuẩn:** `VALIDATION_ERROR` (400), `INSUFFICIENT_AMOUNT` (400), `RESOURCE_NOT_FOUND` (404), `STOCK_SHORTAGE` (409), `ORDER_STATUS_CONFLICT` (409), `EAT_IN_CLOSED` (422), `ALCOHOL_NOT_AVAILABLE` (422), `PRODUCT_SOLD_OUT` (422), `REFUND_NOT_ALLOWED` (422), `INTERNAL_SERVER_ERROR` (500).

## 6. Bản đồ Tài liệu Tham chiếu trong Repository

- `CLAUDE.md` — File cầu nối nạp ngữ cảnh cho thành viên dùng Claude Code.
- `.agents/rules/01-business-rules.md` — Chi tiết quy tắc `R-01 ~ R-17` và 19 Unit Test bắt buộc.
- `.agents/rules/02-backend-springboot.md` — Quy chuẩn phân tầng `com.project.app` (Java 21 / Spring Boot 3.3.5).
- `.agents/rules/03-frontend-react.md` — Quy chuẩn ReactJS (JavaScript `.jsx`/`.js`), CSS Variables, `bread-sprite.css`, `react-chartjs-2`.
- `docs/01-api-contract-and-errors.md` — Đặc tả đầy đủ 15 API (`/api/v1/...`, bọc `ApiResponse<T>`) và bảng mã lỗi.
- `docs/02-design-system.md` — Chi tiết token giao diện ánh xạ trực tiếp vào `main.css`.
- `docs/03-db-reference.md` — Tóm tắt 8 bảng MySQL (`bake_db` trên Aiven Cloud).
- `docs/04-shared-modules-and-git.md` — Phân chia Shared Base & 4 nhánh Git (Phương, Thịnh, Lan Anh, Uyên).
- `docs/05-ai-coding-guide.md` — Quy trình 4 bước và mẫu prompt giao task cho team.
- `docs/screens/<MÃ_MÀN>_*.md` — Đặc tả chi tiết riêng của từng màn hình/popup/hộp thoại.

## 7. Quy trình Làm việc Bắt buộc cho AI Agent (AI-First Workflow)

Mọi AI Agent (Antigravity, Claude Code & Codex) **phải** thực hiện đúng 4 bước sau cho mỗi tác vụ:

1. **Bước 1 — Đọc ngữ cảnh (Read Before Write):** Đọc `docs/screens/<MÃ_MÀN>_*.md`, phần API tương ứng trong `docs/01-api-contract-and-errors.md`, `docs/02-design-system.md`, `docs/03-db-reference.md` và kiểm tra file Shared Base hiện có.
2. **Bước 2 — Trình bày Kế hoạch & Luồng xử lý bằng tiếng Việt (Plan & Flow First):** Trước khi tạo/sửa code, trình bày ngắn gọn luồng `UI (ReactJS) -> API -> Controller -> Service -> Repository -> MySQL`, các quy tắc `R-xx` & `errorCode` sẽ kiểm tra, danh sách file dự kiến tạo/sửa, và **chờ thành viên xác nhận**.
3. **Bước 3 — Code sạch & Cô lập phạm vi (Scoped Implementation):** Chỉ tạo/sửa file thuộc cụm màn hình được giao. Không sửa file Shared Base (`GlobalExceptionHandler`, `CorsConfig`, `ClockConfig`, `main.css`, `api.js`, `App.jsx`) nếu không được yêu cầu. Viết Unit Test cho Service chứa logic nghiệp vụ.
4. **Bước 4 — Báo cáo Luồng sau khi code (Walkthrough):** Tóm tắt bằng tiếng Việt luồng hoạt động thực tế, cách test local (`mvn test`, `npm run build`) và lưu ý khi merge Git.