# COM-01 共通ヘッダー

| Mục | Nội dung |
| :--- | :--- |
| Loại | Component dùng chung (hiển thị trên SCR-01 ~ SCR-04) |
| API | `API-14 GET /header/badges` (kèm giờ server) |
| Component đề xuất | `components/common/Header.jsx` |

## 1. Bố cục
```
[🥐 ベーカリー販売管理]   [🛒 注文登録] [🧾 注文履歴 ②] [📦 在庫一覧 ⑤] [📊 売上ダッシュボード]   [2026/12/15 (火) 18:30]
```

## 2. Hạng mục
| # | Hạng mục | Nội dung |
| :---: | :--- | :--- |
| 1 | Logo + tên hệ thống | Bấm → về `SCR-01` |
| 2 | Tab `注文登録` | → `SCR-01` |
| 3 | Tab `注文履歴` + badge | → `SCR-02`. Badge = số đơn `未会計` hôm nay (đơn còn sót được tự động 取消 lúc 23:59, `R-16`) |
| 4 | Tab `在庫一覧` + badge | → `SCR-03`. Badge = số loại **bánh** có tồn hôm nay ≤ 5 (`要発注` + `売切`). Đồ uống 売切 không tính. Bánh chưa có dòng tồn hôm nay tính là 0 (`R-05`) nên cũng được đếm |
| 5 | Tab `売上ダッシュボード` | → `SCR-04` |
| 6 | Ngày giờ | `YYYY/MM/DD (曜) HH:mm`, theo **giờ server** (lấy lệch giờ lúc tải, tự tăng mỗi phút ở client) |

- Tab đang mở: nền nâu, icon + chữ trắng. Tab thường: nền trắng, có viền. Thứ tự tab cố định.
- Icon dùng SVG nét theo ảnh design (emoji ở mục 1 chỉ để minh họa).
- Badge tròn đỏ `#EF4444`, đè lên góc trên bên phải của tab.
- Badge: `0` → ẩn; `> 99` → `99+`. **Không có** pill `未会計 N件` bên phải.

## 3. Sự kiện
| Sự kiện | Xử lý |
| :--- | :--- |
| Mở app / đổi màn | Gọi `API-14` |
| Polling | 15 giây gọi lại `API-14` |
| Sau khi 注文確定 / 会計 / 取消 / 返金 / 入庫 / 売切 | Gọi lại `API-14` ngay (không chờ polling) |
| Lỗi API | Giữ badge cũ, không hiện lỗi |

## 4. API-14 Response
```json
{ "unpaidOrderCount": 2, "lowStockCount": 5, "serverTime": "2026-12-15T18:30:12+07:00" }
```
