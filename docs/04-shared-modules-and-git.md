# Shared Modules Ownership & Git Workflow (4 Members)

> **Mục tiêu:** Tránh xung đột Git Merge Conflict khi 4 thành viên (dùng song song Antigravity, Claude Code và Codex) phát triển cùng lúc 4 màn hình, 9 popup và 4 hộp thoại (`SCR-01 ~ SCR-04`, `POP-01 ~ POP-09`, `DLG-01 ~ DLG-04`).
> **Mô hình triển khai:** **1 người = 1 cụm màn hình (phụ trách trọn gói cả Frontend ReactJS và Backend Spring Boot)**.

---

## 1. Quy tắc Dựng Shared Base trước khi tách nhánh

Trước khi 4 thành viên tách nhánh code song song, các thành phần dùng chung sau **phải được chốt và merge vào `main` trước** (chỉ 1 người đại diện tạo, các nhánh feature khác **chỉ tái sử dụng, không tự tạo trùng**):

| Nhóm Shared Module | Các file cốt lõi | Ghi chú chống xung đột |
| :--- | :--- | :--- |
| **BE Entities & Repositories** | 8 Entity (`Category`, `Product`, `DailyStock`, `StockIn`, `Order`, `OrderDetail`, `Refund`, `OrderSequence`) + 8 Repository | Chỉ `Category` và `Product` có `deletedAt`. Nhánh feature chỉ thêm custom query method nếu cần, không tự ý sửa tên trường Entity. |
| **BE Core, CORS & Clock (`R-14`, `R-15`)** | `ApiResponse.java`, `BusinessException.java`, `GlobalExceptionHandler.java`, `CorsConfig.java`, `ClockConfig.java` | Dùng chung 1 bộ mã lỗi `errorCode` trong `docs/01-api-contract-and-errors.md`. Không có Security/JWT; mở CORS cho `http://localhost:5173`. Mọi Service inject `Clock` bean. |
| **BE Shared Helpers & Batch (`R-01`, `R-13`, `R-16`)** | `TaxCalculationHelper.java`, `OrderSequenceService.java`, `UnpaidOrderAutoCancelJob.java` | Tập trung logic tách thuế 8%/10% làm tròn xuống, cấp số `order_no` an toàn và batch tự hủy `UNPAID` lúc 23:59. |
| **FE Design Tokens & Assets** | `src/assets/styles/main.css`, `src/assets/styles/bread-sprite.css`, `src/assets/images/bread-sprite.jpg` | Cài sẵn `axios`, `react-router-dom`, `chart.js`, `react-chartjs-2` trong `package.json` trên nhánh `main`. |
| **FE Core & Common Components** | `src/services/api.js`, `src/context/ServerTimeContext.jsx`, `src/components/Header.jsx` (`COM-01`), `src/components/ConfirmDialog.jsx` (`DLG-xx`), `src/components/Toast.jsx`, `src/hooks/useOrderConflict.js` (`R-17`), `src/App.jsx` | Khai báo sẵn 4 route khung (`/`, `/history`, `/inventory`, `/dashboard`) trong `App.jsx` để 4 nhánh chỉ gắn Page của mình vào. |

---

## 2. Phân chia Nhánh Git & Phạm vi File (4 Thành viên)

- **Nhánh chính:** `main` (luôn ở trạng thái build sạch `mvn test` & `npm run build`).
- **Quy ước đặt tên nhánh tính năng:** `feat/<screen-id>-<short-name>`
  - Ví dụ: `feat/scr-01-order`, `feat/scr-02-history-payment`, `feat/scr-03-inventory`, `feat/scr-04-dashboard`.
- **Phạm vi tách biệt tuyệt đối (FE + BE):**

| Thành viên | Cụm màn hình phụ trách | API phụ trách | Thư mục FE (`frontend/src/pages/`) | Module BE (`backend/.../`) |
| :--- | :--- | :--- | :--- | :--- |
| **Phương** | `SCR-01` (注文登録), `POP-01` (商品詳細), `POP-02` (注文確定), `DLG-01` (カートクリア) | `API-01`, `API-02` | `pages/order/` | `OrderCreateController`, `MenuController`, `OrderCreateService` |
| **Thịnh** | `SCR-02` (注文履歴), `POP-03` (会計), `POP-04` (レシート), `POP-05` (注文詳細), `POP-06` (返金), `DLG-02` (注文取消確認) | `API-03` ~ `API-08` | `pages/history/` (+ `components/payment/`) | `OrderQueryController`, `OrderActionController`, `PaymentService`, `RefundService` |
| **Lan Anh** | `SCR-03` (在庫一覧), `POP-07` (入庫), `DLG-03` (売切確認), `DLG-04` (販売再開確認) | `API-09` ~ `API-11` | `pages/inventory/` | `StockController`, `StockService`, `DrinkStatusService` |
| **Uyên** | `COM-01` (共通ヘッダー / Khung dùng chung), `SCR-04` (売上ダッシュボード), `POP-08` (商品別売上一覧), `POP-09` (グラフ拡大表示) | `API-12` ~ `API-15` | `pages/dashboard/` (+ `components/Header.jsx`) | `DashboardController`, `HeaderController`, `DashboardService` |

---

## 3. Quy ước Giao tiếp giữa các Màn hình (Tránh đè code)

1. **Cập nhật Badge Header (`COM-01`):** `ServerTimeContext.jsx` cung cấp hàm `refreshBadges()`. Sau khi `SCR-01` (xác nhận đơn), `SCR-02` (thanh toán/hủy/hoàn tiền) hoặc `SCR-03` (nhập kho) gọi API thành công, chỉ cần gọi `refreshBadges()` để đồng bộ ngay số đếm trên Header.
2. **Xung đột đơn hàng (`R-17`):** `POP-03`, `DLG-02`, `POP-05`, `POP-06` dùng chung hook `useOrderConflict(orderId, currentStatus)` để điều hướng về `/history` (`SCR-02`) và tự mở lại `POP-05` kèm cảnh báo cam.
3. **Không sửa chéo file:** Thành viên làm màn nào chỉ tạo/sửa file trong thư mục màn đó. Nếu cần sửa file Shared Base (`GlobalExceptionHandler`, `main.css`, `App.jsx`, `api.js`), phải báo cả nhóm và tách PR nhỏ merge vào `main` trước.

---

## 4. Checklist Bắt buộc trước khi tạo Pull Request

1. `git pull origin main` và xử lý conflict (nếu có) ngay trên máy local.
2. Backend: chạy `cd backend && mvn test` -> đạt `BUILD SUCCESS` (bao gồm Unit Test cho các quy tắc `R-01 ~ R-17` thuộc màn mình làm).
3. Frontend: chạy `cd frontend && npm run build` -> build sạch không lỗi cú pháp / import sai.
4. **Không commit** mật khẩu Aiven Cloud (`application.yml`, `.env`, file chứng chỉ `.pem` cá nhân nếu chưa được chuẩn hóa).
5. Không tự ý cài thêm thư viện ngoài `pom.xml` / `package.json` khi chưa thống nhất với cả nhóm.