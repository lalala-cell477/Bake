# AI Coding Guide — Hướng dẫn Rule khi Code bằng AI cho cả Team

> **Áp dụng cho:** Toàn bộ thành viên (Phương, Thịnh, Lan Anh, Uyên) khi dùng **Antigravity**, **Claude Code** hoặc **OpenAI Codex** trên repository **FRESH BAKERY** (Spring Boot 3.3.5 + ReactJS [JavaScript + CSS Variables] + MySQL 8.0 Aiven Cloud).

---

## 1. Đọc đúng "Hiến pháp" trước khi ra lệnh

1. **Antigravity:** Tự đọc `AGENTS.md` và `.agents/rules/*.md`.
2. **Claude Code:** Tự đọc `CLAUDE.md` (trỏ sang `AGENTS.md` và `.agents/rules/*.md`).
3. **OpenAI Codex:** Tự đọc `AGENTS.md` — khi giao task nên nhắc thêm `.agents/rules/01-business-rules.md`, `.agents/rules/02-backend-springboot.md`, `.agents/rules/03-frontend-react.md` để đảm bảo nạp đủ rule.
4. **Quy tắc "Đọc 1 file spec":** Khi làm màn hình/popup/hộp thoại nào (`COM-01`, `SCR-01 ~ SCR-04`, `POP-01 ~ POP-09`, `DLG-01 ~ DLG-04`), **chỉ chỉ định đúng 1 file spec của màn đó** trong `docs/screens/` (không bảo AI đọc tràn lan tất cả file spec cùng lúc để tránh lẫn luồng).

---

## 2. Bắt buộc đi qua Luồng 4 Bước (Không để AI code mù)

- **Bước 1 — Đọc ngữ cảnh:** AI đọc file spec của màn đang làm, `docs/01-api-contract-and-errors.md`, `docs/02-design-system.md`, `docs/03-db-reference.md` và kiểm tra file Shared Base hiện có.
- **Bước 2 — Trình bày kế hoạch & luồng trước khi code:** AI **phải** trình bày bằng tiếng Việt trước khi sửa/tạo code:
  - Luồng `UI (ReactJS) -> API -> Controller -> Service -> Repository -> MySQL (bake_db)`.
  - Các quy tắc nghiệp vụ `R-01 ~ R-17` và `errorCode` cần kiểm tra.
  - Danh sách file dự kiến tạo/sửa.
  - **Bạn xác nhận xong mới cho AI viết code.**
- **Bước 3 — Code đúng phạm vi:** Chỉ tạo/sửa file thuộc cụm màn hình được giao; giữ code gọn, rõ, dễ đọc; viết Unit Test (JUnit 5 + Mockito) cho logic tính thuế / tồn kho / giờ bán / chuyển trạng thái đơn.
- **Bước 4 — Báo cáo luồng sau khi code:** AI tóm tắt luồng thực tế, cách chạy kiểm tra local (`mvn test`, `npm run build`) và lưu ý khi merge Git.

---

## 3. Các lỗi cấm tuyệt đối (Zero-Tolerance Rules)

- **Sai Tech Stack Frontend:** Frontend dùng **ReactJS + JavaScript (`.jsx`/`.js`) + CSS Variables (`main.css`)**. **Cấm** tự ý tạo file TypeScript (`.ts`/`.tsx`), cấm cài Tailwind CSS, cấm dùng `vue-chartjs` (dùng `chart.js` + `react-chartjs-2`). Ảnh bánh dùng `bread-sprite.css`.
- **Sai Base URL / Wrapper API:** Không đổi prefix khỏi `/api/v1`; mọi JSON response phải bọc trong `ApiResponse<T>`.
- **Sai Entity / DB / Docker:** Không dùng Docker; giữ nguyên 8 bảng `bake_db` trên Aiven và `ddl-auto: none`. Chỉ `categories` và `products` có `deleted_at` (6 bảng giao dịch không có `deleted_at`).
- **Tự thêm Login / Security (`R-15`):** Hệ thống **không có đăng nhập / phân quyền**. Không tự ý thêm màn Login, JWT hay Spring Security chặn API.
- **Sai Nghiệp vụ cốt lõi (`R-01 ~ R-17`):**
  - Không dùng `double` tính thuế (`R-01`, dùng chia nguyên `target * rate / (100 + rate)`).
  - Không gọi `LocalDateTime.now()` trực tiếp — luôn inject `Clock` bean (`R-14`).
  - Không trừ kho lúc thanh toán — phải trừ lúc `注文確定` (`API-02`) với khóa `orders` -> `daily_stocks` theo `product_id ASC` (`R-03`, `R-15`).
  - Không bỏ qua mốc `17:00` (ẩn rượu, `R-07`), `20:30` (khóa Eat-in, `R-06`), nhập kho `1..30` (`R-11`), hoặc xử lý xung đột `R-17` (`useOrderConflict`).
  - Không reset giỏ hàng / form khi API trả lỗi (`4xx`/`5xx`).
- **Lấn sân file người khác:** Không tự sửa file Shared Base (`GlobalExceptionHandler`, `CorsConfig`, `ClockConfig`, `main.css`, `api.js`, `App.jsx`) hoặc thư mục màn hình của thành viên khác nếu chưa báo nhóm.

---

## 4. Thao tác Git & Phiên chat an toàn

- Luôn làm việc trên nhánh riêng (`feat/<screen-id>-<short-name>`) và `git pull origin main` trước khi code.
- Mỗi khi chuyển sang màn hình/popup mới hoặc sau khi kéo bản cập nhật rule/API mới từ `main`, hãy mở **New Chat** mới trên AI để tránh lẫn ngữ cảnh cũ.
- Trước khi tạo PR / Push: chạy `cd backend && mvn test` và `cd frontend && npm run build`, đảm bảo **không commit mật khẩu Aiven** vào `application.yml` hoặc `.env`.

---

## 5. Mẫu Prompt Giao Task Chuẩn cho Cả Team

```text
Đọc AGENTS.md, .agents/rules/01-business-rules.md, .agents/rules/02-backend-springboot.md,
.agents/rules/03-frontend-react.md, docs/01-api-contract-and-errors.md, docs/02-design-system.md
và docs/screens/<FILE_SPEC_CUA_BAN>.md.

Lưu ý: Frontend dùng ReactJS (JavaScript .jsx/.js) và CSS Variables (main.css), không dùng TypeScript hay Tailwind.
Hãy thực hiện Bước 1 & Bước 2 theo quy trình: trình bày kế hoạch, luồng xử lý end-to-end
(UI -> API -> Controller -> Service -> Repository -> MySQL), các quy tắc R-xx / errorCode cần xử lý
và danh sách file dự kiến tạo/sửa bằng tiếng Việt.
CHƯA viết code cho đến khi tôi xác nhận. Chỉ làm trong phạm vi màn này,
không sửa file màn khác hay file Shared Base nếu không cần thiết.
```