# DLG-02 注文取消確認（dùng chung）

| Mục | Nội dung |
| :--- | :--- |
| Mục đích | Xác nhận hủy 1 đơn `未会計` |
| Mở từ | `POP-03` 会計 — `×` / `Esc` / `注文取消` · `POP-05` 注文詳細 — `注文取消` (chỉ đơn `未会計`) |
| Loại / Kích thước | Danger · Dialog S (400px) — style theo `docs/02-design-system.md` §6, dùng `ConfirmDialog.jsx` |
| API | `API-04 POST /orders/{orderId}/cancel` |
| Chức năng | `F-11` (từ POP-03), `F-17` (từ POP-05) |
| Quy tắc | `R-09` (hủy đơn 未会計, hoàn kho), `R-16` (đơn ngày trước), `R-17` (xung đột) |

> FE làm **1 component dùng chung** (`components/payment/OrderCancelDialog.jsx`) nhận `orderId`, `orderDate` và nguồn mở (`POP-03` / `POP-05`).

## 1. Bố cục
```
┌──────────────────────────────────┐
│                (⚠)               │  icon đỏ trên nền #FDECEC
│        この注文を取消しますか？       │
│ 在庫が元に戻ります。この操作は元に戻せません。│
│ [alert đỏ khi lỗi mạng]             │
│   [ 戻る ]          [ 取消する ]      │
└──────────────────────────────────┘
```

## 2. Hạng mục
| # | Hạng mục | Nội dung |
| :---: | :--- | :--- |
| 1 | Icon | `⚠` đỏ, nền tròn `#FDECEC` |
| 2 | Tiêu đề | `この注文を取消しますか？` |
| 3 | Nội dung | Theo `orderDate` (xem §3) |
| 4 | Alert lỗi | Chỉ khi lỗi mạng / 500 (§6) |
| 5 | `戻る` | Secondary (trái) |
| 6 | `取消する` | Danger (phải), loading khi gửi |

## 3. Câu nội dung theo đơn
| Đơn | Nội dung |
| :--- | :--- |
| Hôm nay (`orderDate` = hôm nay) | `在庫が元に戻ります。この操作は元に戻せません。` |
| Ngày trước (batch 23:59 lỗi, `R-16`) | `前日の注文のため在庫は戻りません。この操作は元に戻せません。` |

- POP-03 chỉ mở cho đơn hôm nay (đơn ngày trước không 会計 được) → luôn dùng câu thứ nhất.
- POP-05 chọn câu theo `orderDate` của `API-06` so với giờ server.

## 4. Sự kiện
| Sự kiện | Mở từ POP-03 | Mở từ POP-05 |
| :--- | :--- | :--- |
| Mở | Focus `戻る` | Focus `戻る` |
| `戻る` / `Esc` | Đóng DLG, quay lại POP-03, **giữ** phương thức + số tiền đang nhập | Đóng DLG, quay lại POP-05 |
| Bấm overlay | Không làm gì | Không làm gì |
| `取消する` thành công | Đóng DLG + POP-03, toast `注文を取消しました`, chuyển **SCR-02** (kể cả khi đang ở luồng SCR-01), reload danh sách + badge | Đóng DLG + POP-05, toast `注文を取消しました`, reload SCR-02 + badge |
| `取消する` xung đột | Theo §6 | Theo §6 |

**Tạm thời khi chưa có SCR-02** (mở từ POP-03): `取消する` thành công → đóng DLG + POP-03, **ở lại SCR-01**, tải lại menu và badge, toast `注文を取消しました`. Xung đột → đóng hết, ở lại SCR-01, toast lỗi theo `message` server trả về (POP-03 §4).

## 5. Xử lý server (`API-04`) — 1 transaction
> Đơn `未会計` luôn hủy được, không cần tick xác nhận: nhân viên chỉ lấy bánh khỏi kệ **sau khi in hóa đơn**, nên lúc chưa thanh toán bánh vẫn trên kệ (`R-09`).

1. Khóa `orders` (`FOR UPDATE`). Không có → `404 RESOURCE_NOT_FOUND`. `status != UNPAID` → `409 ORDER_STATUS_CONFLICT` (`data.currentStatus`).
2. `status = CANCELLED`, `cancelled_at = now`, `cancel_type = MANUAL`.
3. `order_date` = hôm nay → cộng lại `daily_stocks` hôm nay cho các dòng bánh (khóa theo `product_id` tăng dần).
4. `order_date` < hôm nay → **hủy thành công nhưng không hoàn kho** (`R-16`, 業務フロー② ※2/※3).

Response: `{ "orderId": 1042, "status": "CANCELLED", "cancelledAt": "…", "stockRestored": true }` (chi tiết: `docs/01-api-contract-and-errors.md`).

## 6. Lỗi
| Lỗi | Hành vi |
| :--- | :--- |
| `ORDER_STATUS_CONFLICT` | Theo `R-17`: đóng DLG-02 và popup đã mở nó → SCR-02 (tải lại + badge) → mở **POP-05** của đơn + khung cảnh báo cam (câu theo `currentStatus`, POP-05 §6.2). Không dùng toast |
| `RESOURCE_NOT_FOUND` | Đóng DLG + popup, toast `注文が見つかりません。`, reload SCR-02 |
| Mạng / 500 | **Giữ DLG mở**, hiện alert đỏ `通信エラーが発生しました。もう一度お試しください。` trong DLG; nhân viên bấm `取消する` lại hoặc `戻る` |

## 7. Biến thể đã thiết kế
DLG-02 trên nền POP-03 · DLG-02 trên nền POP-05. *(Chưa có trên Stitch: biến thể đơn ngày trước, biến thể lỗi mạng.)*
