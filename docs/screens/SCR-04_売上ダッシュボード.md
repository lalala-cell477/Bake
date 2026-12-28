# SCR-04 売上ダッシュボード — Đặc tả chi tiết (Implementation Spec)

## 0. Tài liệu tham chiếu bắt buộc (Read Before Coding)

Trước khi triển khai Backend và Frontend cho màn hình này, **bắt buộc đọc các tài liệu nguồn trong repository** để nắm chuẩn Tech Stack, quy ước code, Design Tokens, API Envelope và cấu trúc DB hiện hành:

- **Quy tắc chung & Tech Stack:** `AGENTS.md`, `.agents/rules/01-business-rules.md`, `.agents/rules/02-backend-springboot.md`, `.agents/rules/03-frontend-react.md`, `PROJECT_STRUCTURE.md`
- **Hợp đồng API & Mã lỗi:** `docs/01-api-contract-and-errors.md` (tuân thủ base path, cấu trúc `ApiResponse`, schema API và mã lỗi chuẩn `ErrorCode`)
- **Design System & Màu sắc biểu đồ:** `docs/02-design-system.md` (tuân thủ bảng màu, typography, spacing, định dạng ngày mục 6.16)
- **Tham chiếu Database:** `docs/03-db-reference.md` và các Entity Java hiện có (`Order`, `OrderDetail`, `Product`, `Category`) để khớp chính xác tên cột và giá trị enum (`PAID`, `EAT_IN`, `TAKE_OUT`/`TAKEOUT`, `CASH`, `CARD`, `BREAD`, `DRINK`)
- **Module dùng chung (PHẢI tái sử dụng, không viết trùng):**
  - **Backend:** `ApiResponse`, `ErrorCode`, `BusinessException`, `Clock` (`ClockConfig`), `OrderRepository`, `OrderDetailRepository`
  - **Frontend:** `src/services/api.js`, `src/context/ServerTimeContext.jsx`, `src/hooks/usePolling.js`, `src/utils/format.js`, `src/utils/constants.js`, `src/components/common/Modal.jsx`, `src/components/common/Toast.jsx`
  - **Chuẩn tham khảo màn hình khác:** `docs/screens/SCR-01_注文登録.md`
- **Thư viện biểu đồ (Frontend):** Kiểm tra `frontend/package.json`. Nếu chưa cài thư viện chart, ưu tiên dùng `chart.js` + `react-chartjs-2` (và `chartjs-plugin-datalabels` cho nhãn số trên điểm/đỉnh cột). **Lưu ý:** Dự án dùng React, KHÔNG dùng Vue/`vue-chartjs`.

---

## 1. Tổng quan màn hình & Quy tắc nghiệp vụ cốt lõi

| Hạng mục | Nội dung |
| :--- | :--- |
| **Mã màn hình** | `SCR-04` |
| **Tên màn hình** | 売上ダッシュボード |
| **Route** | `/dashboard` (mở từ tab `売上ダッシュボード` trên `COM-01 共通ヘッダー`) |
| **Component đích (FE)** | `frontend/src/pages/dashboard/DashboardPage.jsx` (tách sub-component trong `frontend/src/pages/dashboard/`) |
| **Mục đích nghiệp vụ** | Xem doanh thu / số lượng bán theo khoảng ngày để quyết định kế hoạch sản xuất (nướng bổ sung từ xưởng) |
| **Tính chất thao tác** | **Chỉ đọc (Read-only)** — không làm thay đổi dữ liệu đơn hàng hay tồn kho |
| **API sử dụng** | `API-12 GET /dashboard/summary`, `API-13 GET /dashboard/products` |
| **Popup / Popover mở từ màn** | Calendar Popover (`期間を指定…`), `POP-08 商品別売上一覧` (`すべての商品を見る ›`), `POP-09 グラフ拡大表示` (`⤢`) |

### Quy tắc dữ liệu bắt buộc (`R-12`, `R-14`, `R-15`)
1. **Phạm vi đơn hàng tính doanh thu (`R-12`):** Chỉ thống kê các đơn có `orders.status = 'PAID'` (`会計済`). **Loại trừ hoàn toàn** các đơn `UNPAID` (`未会計`), `CANCELLED` (`取消` — cả hủy tay lẫn hủy tự động 23:59), và `REFUNDED` (`返金済`).
   - Khi một đơn `PAID` bị hoàn tiền trong ngày, trạng thái đổi thành `REFUNDED` nên bị trừ khỏi số liệu ở lần tải lại hoặc polling tiếp theo.
2. **Mốc thời gian thống kê (`R-12`):** Mọi điều kiện lọc ngày và phân nhóm giờ/ngày đều căn cứ theo **`orders.paid_at`** (KHÔNG dùng `ordered_at`, `order_date`, hay `created_at`).
3. **Giờ hệ thống & Khái niệm "Hôm nay" (`R-14`):** Mọi mốc giờ/ngày đều lấy theo **giờ của máy chạy server** thông qua `Clock` bean (`ClockConfig.java`) ở Backend và `ServerTimeContext.jsx` ở Frontend. Không gọi trực tiếp `LocalDate.now()` / `LocalDateTime.now()` hay dùng giờ cục bộ của trình duyệt để chốt `今日` và chặn ngày tương lai.
4. **Đơn vị tiền tệ (`R-01`, `R-12`):** Mọi số tiền là **giá đã gồm thuế (`税込`)**, số nguyên JPY, định dạng có dấu phẩy và ký hiệu `¥` (VD: `¥421,400`).
5. **Dữ liệu sản phẩm bị xóa mềm (`deleted_at`) [Bổ sung kỹ thuật]:**
   - Khi tính KPI, chuỗi thời gian và doanh số lịch sử: **KHÔNG** lọc `products.deleted_at IS NULL` để tránh hụt doanh thu quá khứ của các đơn `PAID`.
   - Trong dropdown tìm kiếm `＋ 商品を追加`: hiển thị các sản phẩm đang bán thuộc `productType` hiện tại cộng thêm sản phẩm có phát sinh bán trong kỳ đang xem.

---

## 2. Bố cục màn hình (Layout)

Màn hình tối ưu cho tablet ngang (1024px+) và desktop, đặt dưới `COM-01 共通ヘッダー`:

```text
売上ダッシュボード          期間[📅 12/09 (水) 〜 12/15 (火) ⌄]  表示[売上|個数]  商品区分[すべて|パン|ドリンク]  [↻]
┌ 売上合計（税込）  ¥421,400  ● イートイン ¥… ● テイクアウト ¥… ┐┌ 販売個数 ┐┌ 注文件数 ┐
│                            ● 現金 ¥…      ● カード ¥…      ││ 1,763個 ││ 578件  │
└──────────────────────────────────────────────────────┘└────────┘└────────┘
┌ 売上推移                         ⤢ ┐┌ イートイン・テイクアウト別   ●● ⤢ ┐
│ (line + fill)                     ││ (stacked bar)                   │
└──────────────────────────────────┘└────────────────────────────────┘
┌ 商品別推移  [●メロンパン×][●カフェラテ×][●クロワッサン×][＋ 商品を追加] ⤢ ┐┌ 商品別ランキング  すべての商品を見る › ┐
│ (multi line, không legend dưới)                        ││ top 10 thanh ngang             │
└───────────────────────────────────────────────────────┘└───────────────────────────────┘
```

- Không đặt biểu tượng tooltip thông tin `ⓘ` cạnh tiêu đề card.
- Nút phóng to `⤢` **chỉ xuất hiện ở 3 biểu đồ**: `売上推移/販売個数推移`, `イートイン・テイクアウト別`, và `商品別推移`. Biểu đồ `商品別ランキング` **không có `⤢`**, thay bằng liên kết `すべての商品を見る ›`.

---

## 3. Đặc tả Bộ lọc (Filter Bar & Calendar Popover)

### 3.1. Danh sách điều khiển

| Hạng mục | Loại UI | Mặc định | Nội dung & Hành vi chi tiết |
| :--- | :--- | :--- | :--- |
| **`期間`** | Dropdown + lịch (Popover) | `過去7日間` | 4 tùy chọn:<br>1. `今日`: `from = serverToday`, `to = serverToday` (1 ngày)<br>2. `過去7日間`: `from = serverToday - 6 ngày`, `to = serverToday` (7 ngày gồm hôm nay)<br>3. `過去30日間`: `from = serverToday - 29 ngày`, `to = serverToday` (30 ngày gồm hôm nay)<br>4. `期間を指定…`: Mở Calendar Popover cho chọn khoảng ngày tùy ý `[from, to]` (1–31 ngày, không ngày tương lai) |
| **`表示`** | Segmented | `売上` | `売上` / `個数` — áp dụng cho **cả 4 biểu đồ** (đổi tiêu đề Chart 1 giữa `売上推移` ↔ `販売個数推移`, đơn vị và thứ tự xếp hạng); **3 thẻ KPI không đổi** |
| **`商品区分`** | Segmented | `すべて` | `すべて` (`ALL`) / `パン` (`BREAD`) / `ドリンク` (`DRINK`) — áp dụng cho **KPI + cả 4 biểu đồ** |
| **`↻`** | Icon Button | — | Tải lại dữ liệu với bộ lọc hiện tại |

### 3.2. Hiển thị ô `期間` & Validate khoảng ngày
- **Nhãn hiển thị trên nút `期間`:** Chỉ hiển thị ngày, không hiển thị tên preset (`今日` / `過去7日間`...) theo Design Definition mục 6.16:
  - 1 ngày (`from === to`): `📅 MM/DD (曜)` (VD: `📅 12/15 (火)`).
  - Nhiều ngày (`from < to`): `📅 MM/DD (曜) 〜 MM/DD (曜)` (VD: `📅 12/09 (水) 〜 12/15 (火)`).
- **Quy tắc kiểm tra hợp lệ (FE + BE):**
  - `from <= to`.
  - Độ dài khoảng chọn tính cả 2 đầu: `1 <= (to - from + 1) <= 31` ngày.
  - Không chọn ngày tương lai: `to <= serverToday` (disable toàn bộ ngày `> serverToday` trên lịch UI).
  - Nếu vi phạm ở API → trả `400 VALIDATION_ERROR`.

### 3.3. Phản ứng khi đổi bộ lọc / tải lại
- **Đổi bất kỳ bộ lọc nào (`期間` / `表示` / `商品区分`):** Gọi lại API tương ứng; `商品別推移` **chọn lại Top 3** theo điều kiện lọc và tiêu chí sắp xếp mới.
- **Bấm `↻` hoặc Polling 1 phút [Bổ sung UX]:** Gọi lại `API-12` + `API-13` nhưng **giữ nguyên danh sách chip `selectedProductIds`** người dùng đang chọn trên `商品別推移` (gửi kèm `productIds` lên `API-13`), không reset về Top 3 để tránh làm gián đoạn việc theo dõi.

---

## 4. Đặc tả 3 thẻ KPI & Công thức tổng hợp

| Thẻ KPI | Hiển thị | Công thức khi `商品区分 = すべて` (`ALL`) | Công thức khi `商品区分 = パン` / `ドリンク` |
| :--- | :--- | :--- | :--- |
| **`売上合計（税込）`** | `¥421,400`<br>`● イートイン ¥…` / `● テイクアウト ¥…`<br>`● 現金 ¥…` / `● カード ¥…` | `SUM(o.total_amount)` của đơn `PAID` theo `paid_at`; chia `イートイン/テイクアウト` theo `o.dining_type` và `現金/カード` theo `o.payment_method` | `SUM(od.subtotal)` của các dòng thuộc `product_type` đó trong các đơn `PAID`; chia `イートイン/テイクアウト` và `現金/カード` theo đơn cha của dòng đó |
| **`販売個数`** | `1,763個` | `SUM(od.quantity)` các dòng của đơn `PAID` | `SUM(od.quantity)` các dòng thuộc `product_type` đó |
| **`注文件数`** | `578件` | `COUNT(o.order_id)` các đơn `PAID` | `COUNT(DISTINCT o.order_id)` — số đơn `PAID` có **ít nhất 1 dòng** thuộc `product_type` đó |

### Lưu ý kỹ thuật truy vấn [Bổ sung Backend]
- **Tránh Join Fan-out:** Khi `productType = ALL`, tính các chỉ số tiền và `orderCount` trực tiếp trên bảng `orders` (không `JOIN order_details` trong cùng truy vấn `SUM(o.total_amount)`).
- **Lọc thời gian tận dụng Index:** Dùng khoảng nửa mở trên `orders.paid_at`:
  ```sql
  o.status = 'PAID'
  AND o.paid_at >= :fromStartOfDay   -- from 00:00:00 theo timezone của Clock
  AND o.paid_at <  :toNextDayStart   -- (to + 1 ngày) 00:00:00
  ```
- **Bất biến dữ liệu:** `eatInAmount + takeOutAmount === salesAmount` và `cashAmount + cardAmount === salesAmount`. Không có đơn nào thì trả `0` (hiển thị `¥0`, `0個`, `0件`), không trả `null`.

---

## 5. Đặc tả chi tiết 4 Biểu đồ

### 5.1. Quy tắc chung (Biểu đồ 1, 2, 3)
- **Trục X (`granularity`):**
  - **1 ngày (`from === to`) → `HOUR`:** 12 mốc `9時〜20時` (nhãn API `"9"`…`"20"`).
    - *[Bổ sung edge case]:* Nếu có đơn đặt trước 21:00 nhưng `paid_at` rơi vào `>= 21:00` (hoặc `< 9:00`) trong cùng ngày, gom `HOUR < 9` vào mốc `"9"` và `HOUR >= 21` vào mốc `"20"` để tổng 12 mốc bằng đúng KPI `売上合計`.
  - **Nhiều ngày (`from < to`) → `DAY`:** Mỗi ngày trong `[from, to]` là 1 điểm (nhãn API `"YYYY-MM-DD"`).
- **Điểm không có dữ liệu:** Giờ/ngày không có đơn vẫn trả và vẽ giá trị `0`.
- **Mật độ nhãn:**
  - `<= 14` điểm: hiển thị giá trị số trực tiếp trên điểm / đỉnh cột.
  - `> 14` điểm: ẩn giá trị số trên biểu đồ (chỉ xem qua tooltip), nhãn trục X giãn cách **mỗi 5 ngày**.
- **Loading & Trạng thái rỗng:**
  - Đang tải (lần đầu / đổi bộ lọc): hiển thị skeleton.
  - Polling nền 1 phút: cập nhật mượt tại chỗ, không nháy skeleton.
  - Không có dữ liệu: hiển thị `該当するデータがありません` căn giữa trong card.

### 5.2. Chi tiết từng biểu đồ

| Biểu đồ | Loại & Bố cục | Dữ liệu & Tương tác |
| :--- | :--- | :--- |
| **1. `売上推移` / `販売個数推移`** | Line + area fill; có nút `⤢` | Tiêu đề đổi theo `表示` (`売上推移` ↔ `販売個数推移`). Vẽ `salesAmount` (`¥`) hoặc `quantity` (`個`). |
| **2. `イートイン・テイクアウト別`** | Stacked Bar (`イートイン` dưới, `テイクアウト` trên) + tổng trên đỉnh cột (khi `<= 14` điểm); legend đặt góc phải thanh tiêu đề; có nút `⤢` | Tooltip **chỉ hiển thị đúng phần đang trỏ chuột** (`intersect: true, mode: 'nearest'`), không gộp cả 2 phần. |
| **3. `商品別推移`** | Multi-line tối đa **5 đường**; thanh chip `[● 商品名 ×]` + nút `＋ 商品を追加` đóng vai trò legend (**không có legend bên dưới**); có nút `⤢` | Mặc định chọn Top 3 ranking.<br>• Bấm `×`: gỡ đường đó (client-side); được xóa hết → hiển thị vùng trống `商品を追加してください`.<br>• Bấm `＋ 商品を追加`: mở dropdown có tìm kiếm (tên / kana, lọc theo `productType` và ẩn SP đã chọn); đủ 5 sản phẩm → nút **disabled**. |
| **4. `商品別ランキング`** | Horizontal Bar Top 10; **không có `⤢`**; góc phải tiêu đề có `すべての商品を見る ›` → mở `POP-08` | Sắp xếp giảm dần theo `表示` (`売上` hoặc `個数`); bằng nhau thì xếp theo chỉ số còn lại (`R-12`). |

---

## 6. Sự kiện, Polling & Tích hợp Popup

| Sự kiện | Xử lý |
| :--- | :--- |
| **Mở màn (`Mount`)** | Khởi tạo `過去7日間`, `売上`, `すべて` → gọi song song `API-12` + `API-13` |
| **Polling 1 phút (`usePolling`, 60s)** | Chỉ chạy khi khoảng ngày **chứa ngày hôm nay** (`from <= serverToday && to >= serverToday`). Tạm dừng khi mở `POP-08`, `POP-09`, Calendar Popover hoặc tab ẩn (`document.hidden`). Nếu lỗi mạng khi polling, giữ dữ liệu cũ và báo toast nhẹ. |
| **Đổi bộ lọc** | Hủy request cũ đang chạy (`AbortController`) tránh race condition; hiện skeleton; reset `商品別推移` về Top 3 mới. |
| **Bấm `↻`** | Tải lại `API-12` + `API-13`, giữ nguyên các chip sản phẩm đang chọn. |
| **Bấm `×` trên chip** | Xóa đường đó khỏi Chart 3 (không cần gọi API); rỗng hết thì hiện `商品を追加してください`. |
| **Chọn SP từ `＋ 商品を追加`** | Thêm chip mới (tối đa 5), gọi `API-13` kèm `productIds` mới và `withSeries=true`. |
| **Bấm `すべての商品を見る ›`** | Mở `POP-08` (Modal L) với bộ lọc `{ from, to, productType, displayMode }`. `POP-08` gọi `API-13` bỏ trống `limit`, `withSeries=false`; theo `R-12`, sản phẩm không bán được vẫn hiện với giá trị `0` ở cuối bảng. |
| **Bấm `⤢`** | Mở `POP-09` (Modal XL) với loại biểu đồ (`SALES_TREND` / `DINING_TYPE` / `PRODUCT_TREND`), bộ lọc hiện tại và dữ liệu đã tải ở `SCR-04` (không gọi lại API). |

---

## 7. Đặc tả API (`API-12` & `API-13`)

> **Lưu ý quan trọng:** Kiểm tra `docs/01-api-contract-and-errors.md` trước khi code. Nếu tài liệu hợp đồng API trong repo đã cố định tên field hoặc cấu trúc JSON chi tiết, **ưu tiên tuyệt đối theo `docs/01-api-contract-and-errors.md`**. Mọi response đều bọc trong `ApiResponse` chuẩn.

### 7.1. `API-12` — `GET /dashboard/summary`
**Query:** `from=YYYY-MM-DD` (bắt buộc), `to=YYYY-MM-DD` (bắt buộc), `productType=ALL|BREAD|DRINK` (mặc định `ALL`).

**Validation:** `from <= to`, `to <= serverToday`, tổng số ngày `1..31`; vi phạm trả `400 VALIDATION_ERROR`.

**Response `data`:**
```json
{
  "granularity": "DAY",
  "kpi": {
    "salesAmount": 421400,
    "eatInAmount": 145200,
    "takeOutAmount": 276200,
    "cashAmount": 250400,
    "cardAmount": 171000,
    "quantity": 1763,
    "orderCount": 578
  },
  "series": [
    {
      "label": "2026-12-09",
      "salesAmount": 52300,
      "quantity": 234,
      "eatInAmount": 18200,
      "takeOutAmount": 34100,
      "eatInQuantity": 78,
      "takeOutQuantity": 156
    }
  ]
}
```
- `granularity = "HOUR"` khi `from == to` (12 phần tử, `label` là `"9"`…`"20"`).
- `granularity = "DAY"` khi `from < to` (đủ mọi ngày từ `from` đến `to`, ngày trống trả `0`).

### 7.2. `API-13` — `GET /dashboard/products`
**Query:** `from`, `to`, `productType=ALL|BREAD|DRINK`, `sort=AMOUNT|QUANTITY`, `limit` (VD `10` cho `SCR-04`; bỏ trống lấy toàn bộ SP gồm cả `0` cho `POP-08`), `productIds` (tối đa 5 ID, cách nhau bởi dấu phẩy), `withSeries=true|false`.

- **Quy ước tránh gọi 2 lượt API [Bổ sung]:** Khi `withSeries=true` và `productIds` bỏ trống, Backend tự trả `series` cho **Top 3** sản phẩm đầu tiên trong `ranking`. Khi người dùng thêm sản phẩm thủ công hoặc reload/polling, Frontend truyền tường minh `productIds`.
- **Nguồn danh sách cho `＋ 商品を追加`:** Lấy từ danh sách sản phẩm thuộc `productType` (gọi `API-13` không truyền `limit`, hoặc trường danh sách sản phẩm theo `docs/01-api-contract-and-errors.md`) để có thể tìm và thêm cả sản phẩm nằm ngoài Top 10.

**Response `data` tham chiếu (đối chiếu lại với `docs/01-api-contract-and-errors.md`):**
```json
{
  "granularity": "DAY",
  "labels": ["2026-12-09", "2026-12-10", "2026-12-11"],
  "ranking": [
    {
      "rank": 1,
      "productId": 12,
      "productName": "メロンパン",
      "productNameKana": "めろんぱん",
      "categoryId": 2,
      "categoryName": "菓子パン",
      "productType": "BREAD",
      "quantity": 185,
      "salesAmount": 45200,
      "eatInQuantity": 52,
      "takeOutQuantity": 133,
      "eatInAmount": 12700,
      "takeOutAmount": 32500
    }
  ],
  "series": [
    {
      "productId": 12,
      "productName": "メロンパン",
      "salesAmounts": [6400, 7200, 5800],
      "quantities": [26, 30, 24]
    }
  ]
}
```

---

## 8. Biến thể đã thiết kế & Checklist kiểm thử

**Biến thể UI cần kiểm tra:** `過去7日間 売上` · `過去7日間 個数` · `今日` (theo giờ `9時〜20時`) · `過去30日間` (ẩn số, trục X mỗi 5 ngày) · `期間を指定` (lịch mở) · Dropdown `期間` mở.

**Checklist xác minh (Backend Unit Test + Frontend E2E):**
1. Chỉ đơn `PAID` được tính theo ngày `paid_at`; đơn `UNPAID` / `CANCELLED` / `REFUNDED` bị loại trừ hoàn toàn; hoàn tiền trong ngày làm giảm số liệu tương ứng (`R-12`).
2. Khoảng 32 ngày, `from > to`, hoặc ngày tương lai → chặn ở UI và Backend trả `400 VALIDATION_ERROR`.
3. Lọc `商品区分 = パン` / `ドリンク`: `salesAmount` và `quantity` chỉ tính dòng thuộc loại đó; `orderCount` đếm đơn có `>= 1` dòng thuộc loại đó; `eatIn + takeOut === salesAmount`, `cash + card === salesAmount`.
4. Đổi `表示` (`売上` ↔ `個数`): 3 thẻ KPI giữ nguyên; cả 4 biểu đồ đổi đơn vị, tiêu đề Chart 1 đổi `売上推移` ↔ `販売個数推移`, Top 10 & Top 3 cập nhật đúng thứ tự (hòa thì xét chỉ số còn lại).
5. `商品別推移`: thêm được SP ngoài Top 10 qua tìm kiếm tên/kana; đạt 5 chip thì `＋ 商品を追加` disabled; xóa hết chip hiện `商品を追加してください`.
6. `イートイン・テイクアウト別`: `イートイン` ở dưới, tổng ở đỉnh cột (khi `<= 14` điểm), legend góc phải header, tooltip chỉ hiện phần đang trỏ.
7. Polling 1 phút chỉ chạy khi khoảng ngày chứa `serverToday`, tạm dừng khi mở `POP-08`/`POP-09`, và không làm mất các chip SP đang chọn.
8. Khi không có dữ liệu: KPI hiện `¥0 / 0個 / 0件`, các biểu đồ hiện `該当するデータがありません`; `POP-08` hiển thị cả sản phẩm chưa bán với giá trị `0` ở cuối.