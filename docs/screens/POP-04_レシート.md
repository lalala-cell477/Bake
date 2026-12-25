# POP-04 レシート（領収書／返金レシート）

| Mục | Nội dung |
| :--- | :--- |
| Mục đích | Hiển thị và in hóa đơn bán hàng hoặc hóa đơn hoàn tiền |
| Mở từ | `POP-03` (sau 会計完了) · `POP-06` (sau 返金) · `POP-05` (`領収書を表示` / `返金レシートを表示`) |
| Kích thước | Modal M, giấy hóa đơn ~320px giữa nền kem |
| API | `API-08 GET /orders/{id}/receipt?type=SALE|REFUND` |

## 1. Hai loại
| Loại | Tiêu đề | Khác biệt |
| :--- | :--- | :--- |
| `SALE` 領収書 | `領収書` | Có phương thức thanh toán, お預かり, お釣り, `ありがとうございました` |
| `REFUND` 返金レシート | `【返金】 領収書` (chữ đỏ) | Số tiền âm đỏ `-¥1,640`, `返金方法`, `返金理由`, ngày giờ hoàn tiền; **không** có お預かり/お釣り; không có lời cảm ơn |

## 2. Nội dung giấy (thứ tự)
1. Tên cửa hàng, địa chỉ, TEL, `登録番号 T1234567890123`.
2. Tiêu đề.
3. Ngày giờ (`SALE`: `paid_at`; `REFUND`: `refunded_at`), `No.0042`, ご利用区分.
4. Dòng hàng: tên (`※` cam trước tên nếu thuế 8%), `¥200 × 2`, thành tiền. Ghi chú **không** in.
5. `合計 ¥1,470`.
6. Thuế: `(8%対象 ¥1,470 消費税 ¥108)` / `(10%対象 …)` — chỉ mức có trong đơn.
7. `SALE`: `お支払い 現金` · `お預かり ¥2,000` · `お釣り ¥530` (カード: chỉ `お支払い カード`).
   `REFUND`: `返金方法 現金` · `返金理由 注文間違い` (その他 → `その他（備考）`).
8. `※印は軽減税率（8%）対象商品です` (khi có hàng 8%).
9. `ありがとうございました` (chỉ `SALE`).

## 3. Nút footer theo nguồn mở
| Mở từ | Nút | Hành vi |
| :--- | :--- | :--- |
| POP-03 (luồng SCR-01) | `印刷` · `次の注文へ →` | `次の注文へ` → đóng, về SCR-01 giỏ trống |
| POP-03 (luồng SCR-02 / POP-05) | `印刷` · `閉じる` | Đóng, reload SCR-02 |
| POP-06 | `印刷` · `閉じる` | Đóng, reload SCR-02 |
| POP-05 | `印刷` · `閉じる` | Đóng, quay lại POP-05 |

- `印刷`: `window.print()` với CSS `@media print` chỉ in phần giấy (khổ 80mm). Không có máy in thật trong phạm vi dự án.
- `×` / `Esc` = nút phải (`次の注文へ` hoặc `閉じる`).

## 4. Nền (dùng khi chụp ảnh tài liệu)
- 領収書 sau 会計 từ SCR-01 → nền **SCR-01** (giỏ trống).
- 領収書 / 返金レシート mở từ SCR-02 → nền **SCR-02**.

## 5. API-08 Response (tóm tắt)
```json
{ "type": "SALE", "orderNo": "0042", "issuedAt": "2026-12-15T18:32:05+07:00", "diningType": "TAKE_OUT",
  "items": [{ "productName": "メロンパン", "unitPrice": 200, "quantity": 2, "amount": 400, "taxRate": 8 }],
  "totalAmount": 1470, "taxes": [{ "rate": 8, "target": 1470, "tax": 108 }],
  "paymentMethod": "CASH", "receivedAmount": 2000, "changeAmount": 530,
  "refund": null, "store": { "name": "…", "address": "…", "tel": "…", "registrationNo": "T…" } }
```
Thông tin cửa hàng lấy từ `application.yml`.

## 6. Biến thể đã thiết kế
領収書 現金 (nền SCR-01) · 領収書 カード · 領収書 từ SCR-02 · 返金レシート (nền SCR-02).
