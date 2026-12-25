---
trigger: glob
glob: "frontend/src/**/*.{js,jsx,css}"
---

# Frontend Coding Rules (ReactJS [JavaScript] + Vite + CSS Variables)

> **Căn cứ:** Đồng bộ 100% với `docs/02-design-system.md` (`Design_Definition_v1.1`), `docs/01-api-contract-and-errors.md` (`API-01 ~ API-15`) và cấu trúc thư mục ReactJS JavaScript của FRESH BAKERY.

## 1. Cấu trúc Thư mục `frontend/src/` (Bắt buộc tuân thủ)

```text
frontend/src/
├── assets/
│   ├── images/          # bread-sprite.png, ảnh đồ uống (/images/drinks/...)
│   └── styles/          # main.css (CSS Variables + class chung), bread-sprite.css (50 ô bánh)
├── components/
│   ├── common/          # Header.jsx (COM-01), ConfirmDialog.jsx (DLG-01~04), Toast.jsx, Modal.jsx
│   └── payment/         # PaymentModal.jsx (POP-03), ReceiptModal.jsx (POP-04) — dùng chung SCR-01 & SCR-02
├── context/             # ServerTimeContext.jsx (đồng hồ giờ server + refreshBadges)
├── hooks/               # useOrderConflict.js (R-17), usePolling.js
├── pages/
│   ├── order/           # SCR-01, POP-01, POP-02, DLG-01
│   ├── history/         # SCR-02, POP-05, POP-06
│   ├── inventory/       # SCR-03, POP-07
│   └── dashboard/       # SCR-04, POP-08, POP-09
├── services/            # api.js (axios instance) + orderApi.js, stockApi.js, dashboardApi.js
├── utils/               # format.js (¥1,470, YYYY/MM/DD (曜), HH:mm)
├── App.jsx              # BrowserRouter + 4 route chính (/ , /history , /inventory , /dashboard)
└── main.jsx             # Import main.css & bread-sprite.css
```

## 2. Quy ước Code ReactJS (JavaScript)

- **JavaScript thuần (`.jsx` / `.js`):** **KHÔNG** tạo file TypeScript (`.ts`/`.tsx`). Dùng Functional Components và React Hooks (`useState`, `useEffect`, `useMemo`, `useCallback`, `useRef`).
- **Tách tầng gọi API:** Component không gọi `axios` trực tiếp — mọi request phải đi qua `src/services/*Api.js` (sử dụng chung `src/services/api.js`).
- **Không dùng Tailwind CSS:** Toàn bộ giao diện viết bằng CSS Variables trong `src/assets/styles/main.css` kết hợp file CSS riêng của từng màn/component (`.css` hoặc `.module.css`).
- **Thư viện biểu đồ:** Dùng **`chart.js` + `react-chartjs-2`** (cài sẵn trên `main`). Không dùng `vue-chartjs`, không tự ý cài thêm thư viện ngoài `package.json` khi chưa báo nhóm.

## 3. Đồng bộ Axios, Base URL & Xử lý Lỗi (`ApiResponse<T>`)

- **Base URL:** `http://localhost:8080/api/v1` (cấu hình trong `frontend/.env.development` -> `VITE_API_BASE_URL`).
- **Không có Auth / Token (`R-15`):** Không gắn `Authorization` header, không redirect `/login`.
- **Unwrap Response:** `api.js` đọc `response.data.data` khi `success === true`. Khi lỗi (`4xx`/`5xx`), giữ nguyên `{ errorCode, message, data }` để màn hình xử lý chính xác:
  - `409 STOCK_SHORTAGE` (`POP-02`): Tự động giảm số lượng trong giỏ theo `data.shortages[]` + hiện alert cam.
  - `409 ORDER_STATUS_CONFLICT` / `422 REFUND_NOT_ALLOWED`: Gọi hook `useOrderConflict(orderId, currentStatus)` (`R-17`).
  - `400 VALIDATION_ERROR`: Hiển thị lỗi theo `data.fieldErrors` ngay dưới ô nhập.
  - Lỗi mạng / `500`: Giữ nguyên giỏ hàng / form đang nhập, hiện `通信エラーが発生しました。もう一度お試しください。`.

## 4. Styling, Ảnh bánh & Polling

- **Ảnh 50 loại bánh (`bread-sprite.css`):**
  ```jsx
  <div className={`bread-img ${product.imagePath} ${isSoldOut ? 'out-of-stock' : ''}`} />
  ```
- **Tiền tệ & Số liệu:** Mọi cột tiền, số lượng, giờ bắt buộc dùng `font-variant-numeric: tabular-nums;`, căn phải trong bảng, format `¥1,470 (税込)`.
- **Màu trạng thái chuẩn:** `UNPAID` (`#B45309`/`#FFF4E0`), `PAID` (`#047857`/`#D1FAE5`), `CANCELLED` (`#64748B`/`#F1F5F9`), `REFUNDED` (`#DC2626`/`#FDECEC` — cấm màu tím).
- **Polling & Cleanup:** Dùng `useEffect` + `setInterval` (`15s` cho `COM-01`, `SCR-01 ~ 03`; `60s` cho `SCR-04`), bắt buộc `clearInterval` trong cleanup function. **Tạm dừng polling** khi đang mở modal ghi dữ liệu (`POP-02/03/06/07`) hoặc hộp thoại (`DLG-01 ~ 04`).

## 5. Quy tắc UX & Accessibility Bắt buộc

- **Vùng chạm:** Tối thiểu `44×44px` cho nút chính; không có chức năng chỉ hiện khi hover.
- **Hộp thoại xác nhận `DLG-01 ~ DLG-04` (`ConfirmDialog.jsx`):** Không có nút `×`; `Esc` = nút trái; bấm overlay không đóng; khi mở tự động **focus nút trái** bằng `useRef`; lỗi mạng hiện alert ngay bên trong DLG.
- **Modal (`POP-01 ~ POP-09`):** `Header` -> `Body` -> `Footer` (nút nguy hiểm đặt bên trái, nút chính bên phải). Riêng `POP-03`: `×` / `Esc` mở `DLG-02`.
- **Label & Required:** Mọi input có `<label>`; trường bắt buộc có `<span className="required-mark" aria-hidden="true">*</span><span className="sr-only">（必須）</span>` và `aria-required="true"`. Nút Icon-only bắt buộc có `aria-label` và `title`.
- **Chống bấm đúp:** Nút gọi API ghi dữ liệu bắt buộc bật trạng thái `loading` + `disabled` trong lúc chờ response.