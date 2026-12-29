# POP-04 レシート（領収書／返金レシート）

| Mục | Nội dung |
| :--- | :--- |
| Mục đích | Hiển thị và in hóa đơn bán hàng hoặc hóa đơn hoàn tiền |
| Mở từ | `POP-03` (sau 会計完了) · `POP-06` (sau 返金) · `POP-05` (`領収書を表示` / `返金レシートを表示`) |
| Kích thước | Modal M, giấy hóa đơn ~320px giữa nền kem |
| API | `API-08 GET /orders/{id}/receipt?type=SALE|REFUND` |

## 1. Hai loại
| Loại | Tiêu đề trên giấy | Khác biệt |
| :--- | :--- | :--- |
| `SALE` 領収書 | `領収書` | Có phương thức thanh toán, お預り, お釣り, `ありがとうございました` |
| `REFUND` 返金レシート | `【返金】 領収書` (chữ đỏ) | Số tiền âm `-¥1,640` (tổng màu đỏ), `返金方法`, `返金理由`, ngày giờ hoàn tiền và đơn gốc; **không** có お預り/お釣り; không có lời cảm ơn |

**Tiêu đề popup**
| Mở từ | Tiêu đề | Icon |
| :--- | :--- | :--- |
| POP-03 | `会計が完了しました` | ✓ xanh lá |
| POP-06 | `返金が完了しました` | ↩ vàng |
| POP-05 | `領収書` / `返金レシート` | Không có |

## 2. Nội dung giấy (thứ tự)
1. Tên cửa hàng, địa chỉ, TEL, `登録番号 T1234567890123` (lấy từ API; tên tiệm trong ảnh design chỉ là minh họa).
2. Tiêu đề.
3. `SALE`: ngày giờ (`paid_at`) · `No.0042`, dòng dưới `ご利用区分：テイクアウト`.
   `REFUND`: `返金日時` (`refunded_at`, chữ đỏ) · `元の注文 No.0042（18:32）` (giờ của `paid_at`) · `ご利用区分：テイクアウト`.
4. Dòng hàng: tên (`※` **sau** tên nếu thuế 8%), `2 × ¥200`, thành tiền (`REFUND`: số âm). Ghi chú **không** in.
5. `SALE`: `合計 ¥1,640`. `REFUND`: `返金合計 -¥1,640` (chữ đỏ).
6. Thuế: `（8%対象 ¥1,090 消費税 ¥80）` / `（10%対象 ¥550 消費税 ¥50）`, chỉ mức có trong đơn. `REFUND`: số âm.
7. `SALE`: `お支払い方法 現金` · `お預り ¥2,000` · `お釣り ¥360` (カード: chỉ `お支払い方法 カード`).
   `REFUND`: `返金方法 現金` · `返金理由 注文間違い`.
8. `※印は軽減税率（8%）対象商品です` (khi có hàng 8%).
9. `ありがとうございました` (chỉ `SALE`).

**返金理由:** `WRONG_ORDER` → `注文間違い`, `CUSTOMER` → `お客様都合`, `OTHER` → `その他（備考）`.

## 3. Nút footer theo nguồn mở
| Mở từ | Nút | Hành vi |
| :--- | :--- | :--- |
| POP-03 (luồng SCR-01) | `印刷` · `次の注文へ →` | `次の注文へ` → đóng, về SCR-01 giỏ trống |
| POP-03 (luồng SCR-02 / POP-05) | `印刷` · `閉じる` | Đóng, reload SCR-02 |
| POP-06 | `印刷` · `閉じる` | Đóng, reload SCR-02 |
| POP-05 | `印刷` · `閉じる` | Đóng, quay lại POP-05 |

- `印刷`: `window.print()` với CSS `@media print` chỉ in phần giấy, nội dung rộng 80mm. Khổ giấy do người dùng chọn trong hộp thoại in. Không có máy in thật trong phạm vi dự án.
- `×` / `Esc` = nút phải (`次の注文へ` hoặc `閉じる`). Bấm overlay: không làm gì.
- Khi mở **không** focus nút phải, tránh nhấn giữ `Enter` ở POP-03 làm hóa đơn đóng ngay.
- Đơn nhiều món: phần giấy cuộn, footer luôn thấy.

**Lỗi tải hóa đơn:** giữ popup, hiện nút `再読み込み`, khóa `印刷`, nút phải vẫn bấm được. Phải báo rõ giao dịch đã xong để không thu / hoàn tiền lần 2:
| Mở từ | Thông báo |
| :--- | :--- |
| POP-03 | `会計は完了しています。領収書を表示できませんでした。` |
| POP-06 | `返金は完了しています。返金レシートを表示できませんでした。` |
| POP-05 | `通信エラーが発生しました。もう一度お試しください。` |

**Tạm thời khi chưa có POP-05, POP-06:** chỉ mở được `領収書` sau 会計 từ SCR-01. Giao diện và API của `返金レシート` đã có sẵn, chưa có nút mở.

## 4. Nền (dùng khi chụp ảnh tài liệu)
- 領収書 sau 会計 từ SCR-01 → nền **SCR-01** (giỏ trống).
- 領収書 / 返金レシート mở từ SCR-02 → nền **SCR-02**.

## 5. API-08 Response (tóm tắt)
`SALE`:
```json
{ "type": "SALE", "orderId": 1042, "orderNo": "0042", "issuedAt": "2026-12-15T18:32:05+07:00", "diningType": "TAKE_OUT",
  "items": [{ "productName": "メロンパン", "unitPrice": 200, "quantity": 2, "amount": 400, "taxRate": 8 }],
  "totalAmount": 400, "taxes": [{ "rate": 8, "target": 400, "tax": 29 }],
  "paymentMethod": "CASH", "receivedAmount": 1000, "changeAmount": 600,
  "refund": null, "store": { "name": "…", "address": "…", "tel": "…", "registrationNo": "T…" } }
```
`REFUND`: `issuedAt` = `refunded_at` và có thêm:
```json
"refund": { "refundMethod": "CASH", "reason": "WRONG_ORDER", "reasonNote": null, "originalPaidAt": "2026-12-15T18:32:05+07:00" }
```
- Số tiền trong API luôn **dương**, FE tự thêm dấu trừ cho `REFUND`.
- Tên món, giá, thuế lấy từ snapshot của đơn (`R-02`), không tính lại.
- `SALE` chỉ cho đơn `PAID` / `REFUNDED`, `REFUND` chỉ cho `REFUNDED`; sai → `404`. `type` thiếu hoặc sai → `400`.
- Thông tin cửa hàng lấy từ `application.yml`.

## 6. Biến thể đã thiết kế
領収書 現金 (nền SCR-01) · 領収書 カード · 領収書 từ SCR-02 · 返金レシート (nền SCR-02).
