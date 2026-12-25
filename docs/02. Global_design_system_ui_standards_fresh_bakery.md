# Global Design System & UI Standards (`Design_Definition_v1.1` — ReactJS)

> **Nguồn chuẩn:** Trích xuất trực tiếp từ `Design_Definition_v1.1.md` (Google Stitch đã chốt) và ánh xạ vào **ReactJS (`frontend/src/assets/styles/main.css` + CSS Modules / file `.css` theo component, không dùng Tailwind CSS)**.
> **Phạm vi:** Header chung `COM-01`, 4 màn hình `SCR-01 ~ SCR-04`, 9 popup `POP-01 ~ POP-09` và 4 hộp thoại xác nhận `DLG-01 ~ DLG-04`.
> **Thiết bị chuẩn:** PC viewport **1920×1080** (không vỡ layout ở **1024–1366px**). Ngôn ngữ UI: **Tiếng Nhật**.

---

## 1. Nguyên tắc thiết kế cốt lõi

1. **Nhanh tại quầy:** Luồng chính (`SCR-01` → `POP-02` → `POP-03`) tối đa 3 bước; màn `SCR-01` không cuộn trang tổng thể.
2. **Chạm được:** Vùng bấm tối thiểu **44×44px** (nút trong bảng cao tối thiểu `32px`, vùng chạm `44px`); không có chức năng chỉ hiện khi hover.
3. **Không nhầm tiền:** Số tiền luôn dạng `¥1,470`, giá bán kèm `(税込)`, căn phải, dùng `font-variant-numeric: tabular-nums`.
4. **Trạng thái nhất quán:** Mỗi trạng thái có **1 màu + 1 nhãn cố định** xuyên suốt mọi màn hình.
5. **Không mất dữ liệu đang nhập:** Khi API lỗi (`4xx`/`5xx`), giữ nguyên giỏ hàng / form và chỉ hiện thông báo lỗi đúng vị trí.

---

## 2. Color Palette (`frontend/src/assets/styles/main.css`)

### 2.1. Brand & Neutral Colors
| CSS Variable | Tên | Hex | Dùng cho |
| :--- | :--- | :---: | :--- |
| `--color-primary` | Bread Brown | `#8B5E34` | Nút chính, tab/segment/chip đang chọn, tổng tiền |
| `--color-primary-hover` | Dark Brown | `#744C28` | Hover / pressed của nút chính |
| `--color-primary-light` | Cream Tint | `#F5EBDD` | Nền mục đang chọn, khoảng ngày trong lịch, hover dòng |
| `--color-espresso` | Espresso | `#3B2A1E` | Tiêu đề trang, tên sản phẩm |
| `--color-bg` | Page Cream | `#FAF7F2` | Nền toàn trang, nền body modal hóa đơn |
| `--color-surface` | Surface | `#FFFFFF` | Card, panel, modal |
| `--color-surface-muted` | Flour | `#F3EEE6` | Chip chưa chọn, nút phụ, stepper, header bảng |
| `--color-border` | Border | `#E7DFD3` | Viền input, card, bảng |
| `--color-text` | Body Text | `#2D2A26` | Chữ nội dung |
| `--color-text-sub` | Sub Text | `#6B6259` | Chữ phụ: đơn giá, `在庫 N`, ghi chú, chevron sort chưa chọn |
| `--color-placeholder` | Placeholder | `#9A9088` | Placeholder |

### 2.2. Semantic & Status Colors
| CSS Variable | Trạng thái | Chữ / Viền | Nền nhạt | Dùng cho |
| :--- | :--- | :---: | :---: | :--- |
| `--color-success` | Success | `#10B981` (`#047857`) | `#D1FAE5` | `会計済`, `販売中`, `通常`, icon DLG loại Info |
| `--color-warning` | Warning | `#B45309` / `#F59E0B` | `#FFF4E0` | `残りわずか`, `要発注`, `未会計`, cảnh báo xung đột |
| `--color-danger` | Error | `#EF4444` (`#DC2626`) | `#FDECEC` | Lỗi, `売切`, `返金済`, nút nguy hiểm, badge đếm |
| `--color-info` | Info | `#2563EB` | `#EAF2FE` | Hướng dẫn (VD: thanh toán thẻ) |
| `--color-disabled` | Disabled | `#94A3B8` | `#F1F5F9` | Nút bị khóa, ngày tương lai, `取消` |
| `--color-alcohol-bg` | Alcohol | `#FFFFFF` | `#1F2937` | Nhãn `アルコール` |

### 2.3. Quy chuẩn Badge Trạng thái (Bắt buộc thống nhất)

* **Đơn hàng (`orders.status`):**
  * `UNPAID` → `未会計` (`#B45309` / `#FFF4E0`)
  * `PAID` → `会計済` (`#047857` / `#D1FAE5`)
  * `CANCELLED` → `取消` (`#64748B` / `#F1F5F9`)
  * `REFUNDED` → `返金済` (`#DC2626` / `#FDECEC` — **không dùng màu tím**)
* **Sản phẩm:**
  * Bánh tồn $\ge 6$ (`NORMAL`): `通常` (xanh ở `SCR-03`; không badge ở `SCR-01`).
  * Bánh tồn $1\text{–}5$ (`LOW_STOCK`): `要発注` (cam ở `SCR-03`, dòng nền cam nhạt); `残りわずか` (cam + viền card `#F59E0B` ở `SCR-01`).
  * Bánh tồn $= 0$ / Đồ uống hết hàng (`SOLD_OUT`): `売切` (đỏ); `SCR-01` gắn class `.out-of-stock` (grayscale + mờ 50%, không bấm được, xếp cuối).
  * Đồ uống đang bán (`ON_SALE`): `販売中` (xanh ở `SCR-03`).
  * Đồ uống có cồn (`is_alcohol = 1`): `アルコール` (nền `#1F2937` chữ trắng; **ẩn khỏi `SCR-01` trước 17:00**).

### 2.4. Màu Biểu đồ (`SCR-04`, `POP-09`)
* Đường / thanh chính (`売上推移` / `販売個数推移` / Ranking): `#8B5E34`
* `イートイン` (dưới) / `テイクアウト` (trên): `#8B5E34` / `#F4A867`
* `現金` / `カード` (KPI): `#475569` / `#94A3B8`
* `商品別推移` (tối đa 5 SP theo thứ tự chip): `#8B5E34`, `#D4A373`, `#2F6F73`, `#C2410C`, `#6B7280`
* Lưới / trục: `#E7DFD3`

---

## 3. Typography, Spacing, Radius & Shadow

* **Font:** `'Noto Sans JP', Arial, sans-serif` (nhúng Google Fonts trong `frontend/index.html`).
* **Scale chữ:** `H1: 24px (700)` · `H2: 20px (700)` · `H3: 16–18px (700)` · `Price XL: 32px (700)` · `Price L: 20–24px (700)` · `Body: 14px (400/700)` · `Caption: 12px (400)` · `Chart label: 10–11px` · `Button: 14px (500–700, footer 16px)`.
* **Spacing (bội số `4px`):** `4 · 8 · 12 · 16 · 20 (card padding) · 24 · 32`.
* **Border:** Mặc định `1px solid var(--color-border)` · Focus `2px solid var(--color-primary)` · Lỗi `1px solid var(--color-danger)`.
* **Radius:** `SM: 6px` (badge) · `MD: 8px` (input/nút/dropdown) · `LG: 12px` (card/panel/modal) · `XL: 16px` (modal hóa đơn) · `Full: 999px` (chip/pill/badge đếm).
* **Shadow & Overlay:**
  * `--shadow-sm`: `0 1px 2px rgba(59, 42, 30, 0.08)`
  * `--shadow-md`: `0 2px 8px rgba(59, 42, 30, 0.10)`
  * `--shadow-lg`: `0 12px 32px rgba(59, 42, 30, 0.18)`
  * `--overlay`: `rgba(43, 33, 24, 0.45)`

---

## 4. Layout & Kích thước Modal

* **Header `COM-01`:** Cao `64px`, nền trắng, viền dưới. Trái: logo + `ベーカリー販売管理`. Giữa: 4 tab đúng thứ tự `注文登録 · 注文履歴 · 在庫一覧 · 売上ダッシュボード`. Phải: **chỉ** ô ngày giờ server `2026/12/15 (火) 18:30`. Badge đếm tròn đỏ `#EF4444` (`18px`) trên tab `注文履歴` (`未会計` hôm nay) và `在庫一覧` (`要発注 + 売切` hôm nay); `0` → ẩn, `> 99` → `99+`.
* **Bố cục 4 màn hình:**
  * `SCR-01`: 2 cột — trái: tìm kiếm + chip phân loại + lưới SP (6 cột @1920, 4 @1366, 3 @1024); phải: panel `注文内容` rộng `420px`, sticky.
  * `SCR-02`: Hàng bộ lọc → bảng **phân trang 20 dòng** (không có hàng chip tổng hợp ngày).
  * `SCR-03`: Tiêu đề + `↻` + `＋ まとめて入庫` (tab パン) → tab `パン｜ドリンク` → 1 hàng lọc (tìm kiếm + dropdown `カテゴリ` + dropdown `状態`) → bảng cuộn dọc sticky header.
  * `SCR-04`: Tiêu đề (không ⓘ) + lọc bên phải (`期間` → `表示（売上｜個数）` → `商品区分` → `↻`) → hàng KPI tỉ lệ **3 : 1 : 1** → lưới biểu đồ 2×2.
* **Kích thước Modal:**
  * `S (400px)`: `DLG-01 ~ DLG-04`
  * `M (520–600px)`: `POP-01`, `POP-04`, `POP-06`, `POP-07` (đơn)
  * `L (720–780px)`: `POP-02`, `POP-03`, `POP-05`, `POP-07` (hàng loạt), `POP-08`
  * `XL (90vw × 85vh, max 1600px)`: `POP-09`

---

## 5. Components & Quy ước triển khai ReactJS

* **Ảnh 50 loại bánh (`bread-sprite.css`):** Import `src/assets/styles/bread-sprite.css` vào `main.jsx`. Render bánh bằng `<div className={`bread-img ${product.imagePath} ${isSoldOut ? 'out-of-stock' : ''}`} />`. Đồ uống render bằng `<img>` từ `product.imagePath`.
* **Thư viện biểu đồ:** Dùng **`chart.js` + `react-chartjs-2`** (cài sẵn trên nhánh `main` trước khi tách nhánh).
* **Buttons:** `Primary` (`--color-primary`), `Secondary` (`--color-surface-muted`), `Outline`, `Danger outline`, `Danger` (`#EF4444`), `Icon-only` (bắt buộc `aria-label` + `title`), `Disabled`. Khi đang gọi API → bật trạng thái loading + disabled chống bấm đúp.
* **Hộp thoại xác nhận `DLG-01 ~ DLG-04`:** Tách thành component dùng chung (`ConfirmDialog.jsx`). **Không có nút `×`**; `Esc` = nút trái; bấm overlay không đóng; khi mở tự động **focus nút trái**; lỗi mạng hiện alert ngay trong DLG.
* **Modal (`POP-01 ~ POP-09`):** `Header` → `Body` (cuộn dọc) → `Footer` (nút nguy hiểm đặt bên trái, nút chính bên phải). Riêng `POP-03`: `×` / `Esc` mở `DLG-02`.
* **Toast:** Giữa dưới, nền `#2D2A26`, tự ẩn sau **2 giây** (thành công: `✓` xanh lá; lỗi chung khi popup đã đóng: `!` đỏ).
* **Polling & Cleanup trong ReactJS:** Dùng `useEffect` + `setInterval` (`15s` cho `COM-01`, `SCR-01 ~ 03`; `60s` cho `SCR-04`), bắt buộc `return () => clearInterval(timer)` khi unmount. Tạm dừng polling khi đang mở modal ghi dữ liệu (`POP-02/03/06/07`) hoặc `DLG-01 ~ 04`.
* **Accessibility:** Mọi input có `<label>`, trường bắt buộc có `<span className="required-mark" aria-hidden="true">*</span>` + `<span className="sr-only">（必須）</span>` + `aria-required="true"`.

---

## 6. Định dạng dữ liệu & Văn bản UI chuẩn

* **Định dạng:** Tiền `¥1,470 (税込)` · Hoàn tiền `-¥1,640` (đỏ) · Giỏ `N点` · SP/Tồn `N個` / `在庫 N` · Số đơn `No.0042` · Ngày `2026/12/15 (火)` · Giờ `18:30` · Thuế hóa đơn `(8%対象 ¥1,090 消費税 ¥80)` · Thuế modal `うち消費税 ¥130`.
* **Hộp thoại xác nhận (`DLG-01 ~ DLG-04`):**
  * `DLG-01` (Xóa giỏ): `カートを空にしますか？` (`キャンセル` · `クリアする`)
  * `DLG-02` (Hủy đơn): `この注文を取消しますか？` (`戻る` · `取消する`)
  * `DLG-03` (Hết đồ uống): `〇〇 を売切にしますか？` (`キャンセル` · `売切にする`)
  * `DLG-04` (Mở bán lại): `〇〇 の販売を再開しますか？` (`キャンセル` · `販売再開する`)
* **Thông báo lỗi quan trọng:**
  * Thiếu tồn kho lúc xác nhận: `他の端末で販売されたため、在庫に合わせて数量を変更しました。内容をお客様にご確認ください。`
  * Sau 20:30: `20:30以降はイートインをご利用いただけません。テイクアウトに変更してください。`
  * Rượu trước 17:00: `アルコールは17:00から販売できます。カートから削除しました。`
  * Xung đột đơn hàng (`R-17`): `この注文は他の端末で会計済みです。` / `取消されています。` / `返金済みです。...`
  * Lỗi mạng / 500: `通信エラーが発生しました。もう一度お試しください。`

---

## 7. CSS Variables (`frontend/src/assets/styles/main.css`)

```css
:root {
  /* Brand & Neutral */
  --color-primary: #8B5E34;
  --color-primary-hover: #744C28;
  --color-primary-light: #F5EBDD;
  --color-espresso: #3B2A1E;
  --color-bg: #FAF7F2;
  --color-surface: #FFFFFF;
  --color-surface-muted: #F3EEE6;
  --color-border: #E7DFD3;
  --color-text: #2D2A26;
  --color-text-sub: #6B6259;
  --color-placeholder: #9A9088;

  /* Semantic */
  --color-success: #10B981;
  --color-success-text: #047857;
  --color-success-bg: #D1FAE5;
  --color-warning: #B45309;
  --color-warning-border: #F59E0B;
  --color-warning-bg: #FFF4E0;
  --color-danger: #EF4444;
  --color-danger-text: #DC2626;
  --color-danger-bg: #FDECEC;
  --color-info: #2563EB;
  --color-info-bg: #EAF2FE;
  --color-disabled: #94A3B8;
  --color-disabled-bg: #F1F5F9;
  --color-alcohol-bg: #1F2937;

  /* Chart */
  --chart-main: #8B5E34;
  --chart-eat-in: #8B5E34;
  --chart-take-out: #F4A867;
  --chart-cash: #475569;
  --chart-card: #94A3B8;
  --chart-series-1: #8B5E34;
  --chart-series-2: #D4A373;
  --chart-series-3: #2F6F73;
  --chart-series-4: #C2410C;
  --chart-series-5: #6B7280;
  --chart-grid: #E7DFD3;

  /* Typography, Radius, Shadow & Size */
  --font-family: 'Noto Sans JP', Arial, sans-serif;
  --radius-sm: 6px;
  --radius-md: 8px;
  --radius-lg: 12px;
  --radius-xl: 16px;
  --radius-full: 999px;
  --shadow-sm: 0 1px 2px rgba(59, 42, 30, 0.08);
  --shadow-md: 0 2px 8px rgba(59, 42, 30, 0.10);
  --shadow-lg: 0 12px 32px rgba(59, 42, 30, 0.18);
  --overlay: rgba(43, 33, 24, 0.45);
  --header-height: 64px;
  --touch-min: 44px;
  --cart-panel-width: 420px;
  --modal-s: 400px;
  --modal-m: 560px;
  --modal-l: 760px;
}
```