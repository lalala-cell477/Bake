# Database Reference — `bake_db` (MySQL 8.0 — Aiven Cloud)

> **Nguồn chuẩn:** Trích xuất trực tiếp từ `Database_FreshBakery.sql` (`fresh_bakery_schema.sql`) và `Database_Sample_Test.sql` (`seed.sql`).
> **Môi trường:** MySQL 8.0 trên **Aiven Cloud** (dùng chung cho cả nhóm 4 thành viên, không dùng Docker). **Không tự ý thay đổi tên bảng hoặc cột khi chưa thống nhất.**

---

## 1. Quy ước chung trên cả 8 bảng

* **Database Name:** `bake_db` (`CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci`, Engine `InnoDB`).
* **Múi giờ (`R-14`):** `DATETIME` lưu giờ địa phương của server (JDBC URL dùng `connectionTimeZone=LOCAL`). Backend dùng `Clock` bean thống nhất, không gọi `LocalDateTime.now()` trực tiếp.
* **Hibernate Mode:** `spring.jpa.hibernate.ddl-auto: none` (có thể bật `validate` sau khi hoàn thiện đủ 8 JPA Entity để đối chiếu schema).
* **Audit & Soft Delete (Lưu ý quan trọng khi map Entity):**
  * **Chỉ 2 bảng Master (`categories`, `products`) có cột `deleted_at DATETIME NULL`** -> Mọi truy vấn đọc menu / sản phẩm bắt buộc lọc `deleted_at IS NULL`.
  * **6 bảng giao dịch / lịch sử (`daily_stocks`, `stock_ins`, `orders`, `order_details`, `refunds`, `order_sequences`) KHÔNG có `deleted_at`** và không bao giờ xóa vật lý (đơn hàng chỉ đổi `status`). Không ép 6 bảng này kế thừa `BaseEntity` có trường `deletedAt` để tránh lỗi validate cột của Hibernate.
* **Thứ tự khóa chống Deadlock (`R-15`):** Mọi transaction có cập nhật tồn kho bắt buộc khóa `orders` trước (`SELECT ... FOR UPDATE`), sau đó mới khóa `daily_stocks` theo **`product_id ASC`**.

---

## 2. Chi tiết 8 bảng dữ liệu

| STT | Tên bảng | Khóa chính (PK) & Kiểu Java | Các cột nghiệp vụ chính | Ràng buộc FK / UNIQUE / CHECK & Lưu ý triển khai BE |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `categories` | `category_id` (`INT` AI -> `Integer`) | `category_name` (`VARCHAR(50)`), `product_type` (`VARCHAR(10)`), `sort_order` (`INT`), `deleted_at` | `UNIQUE (category_name)`, `CHECK (product_type IN ('BREAD', 'DRINK'))`. Gồm 5 danh mục: 4 nhóm bánh + 1 nhóm `ドリンク`. |
| 2 | `products` | `product_id` (`INT` AI -> `Integer`) | `category_id` (`INT`), `product_name` (`VARCHAR(50)`), `product_name_kana` (`VARCHAR(100)`), `price` (`INT`), `is_alcohol` (`TINYINT` -> `Boolean`), `description` (`VARCHAR(200)`), `image_path` (`VARCHAR(255)`), `sold_out_date` (`DATE NULL`), `sort_order` (`INT`), `deleted_at` | `FK (category_id)`, `INDEX (category_id)`. `price` là giá **đã gồm thuế**. `image_path` của bánh là tên class CSS Sprite (VD: `bread-melonpan`), của đồ uống là đường dẫn ảnh. `sold_out_date = hôm nay` nghĩa là đồ uống hết hàng (`R-04`). |
| 3 | `daily_stocks` | **Composite PK:** `(stock_date, product_id)` (`@EmbeddedId`) | `stock_date` (`DATE` -> `LocalDate`), `product_id` (`INT` -> `Integer`), `quantity` (`INT DEFAULT 0`) | `FK (product_id)`, `CHECK (quantity >= 0)`. **Chỉ lưu bánh (`BREAD`).** Không có dòng của hôm nay = tồn `0` (`R-05`). Luôn `SELECT ... FOR UPDATE` khi trừ/cộng kho. |
| 4 | `stock_ins` | `stock_in_id` (`BIGINT` AI -> `Long`) | `stock_date` (`DATE`), `product_id` (`INT`), `quantity` (`INT`), `created_at` | `FK (product_id)`, `INDEX (stock_date, product_id)`, `CHECK (quantity BETWEEN 1 AND 30)`. Insert cùng transaction với upsert `daily_stocks` (`R-11`). Không có `updated_at`. |
| 5 | `orders` | `order_id` (`BIGINT` AI -> `Long`) | `order_date` (`DATE`), `order_no` (`INT`), `dining_type` (`EAT_IN`/`TAKE_OUT`), `status` (`UNPAID`/`PAID`/`CANCELLED`/`REFUNDED`), `total_quantity`, `total_amount`, `target_amount_8`, `tax_amount_8`, `target_amount_10`, `tax_amount_10`, `payment_method` (`CASH`/`CARD`), `received_amount`, `change_amount`, `ordered_at`, `paid_at`, `cancelled_at`, `cancel_type` (`MANUAL`/`AUTO`) | `UNIQUE (order_date, order_no)`, `INDEX (order_date, status)`, `INDEX (status, paid_at)`. `order_no` lưu số nguyên `1, 2...`, FE/API format chuỗi 4 chữ số `"0001"` (`R-13`). Dashboard chỉ tổng hợp đơn `PAID` theo `paid_at` (`R-12`). |
| 6 | `order_details` | `order_detail_id` (`BIGINT` AI -> `Long`) | `order_id` (`BIGINT`), `line_no` (`INT`), `product_id` (`INT`), `product_name` (`VARCHAR(50)`), `unit_price` (`INT`), `quantity` (`INT`), `subtotal` (`INT`), `tax_rate` (`INT`: `8` hoặc `10`), `note` (`VARCHAR(50) NULL`) | `UNIQUE (order_id, line_no)`, `FK (order_id)`, `FK (product_id)`, `CHECK (quantity >= 1)`, `CHECK (tax_rate IN (8, 10))`. Lưu **snapshot** tên, giá, thuế suất tại lúc 注文確定 (`R-02`). Cùng SP nhưng khác `note` là 2 dòng riêng. |
| 7 | `refunds` | `refund_id` (`BIGINT` AI -> `Long`) | `order_id` (`BIGINT`), `refund_amount` (`INT`), `refund_method` (`CASH`/`CARD`), `reason` (`WRONG_ORDER`/`CUSTOMER`/`OTHER`), `reason_note` (`VARCHAR(100) NULL`), `refunded_at` (`DATETIME`) | `UNIQUE (order_id)`, `FK (order_id)`. Tối đa 1 bản ghi / đơn (hoàn toàn bộ đơn, `R-10`). Insert cùng transaction với cập nhật `orders.status = 'REFUNDED'` và hoàn kho bánh. |
| 8 | `order_sequences` | `order_date` (`DATE` -> `LocalDate`) | `last_no` (`INT DEFAULT 0`), `updated_at` (`DATETIME`) | Không có FK. Dùng `INSERT INTO order_sequences (order_date, last_no) VALUES (:today, 1) ON DUPLICATE KEY UPDATE last_no = last_no + 1` (hoặc khóa dòng) để cấp `order_no` an toàn khi nhiều máy xác nhận đơn cùng lúc. |

---

## 3. Hướng dẫn kết nối Aiven Cloud & Nạp Dữ liệu mẫu

### 3.1. Nạp / Reset Database bằng MySQL Workbench 8.0 CE
1. Mở kết nối Aiven Cloud (`bake_db`, SSL `Require` + file CA `.pem`).
2. Chạy **`Database_FreshBakery.sql`** (`Ctrl + Shift + Enter`) -> tạo đủ 8 bảng.
3. Chạy **`Database_Sample_Test.sql`** (`Ctrl + Shift + Enter`) -> tự động `TRUNCATE` và nạp lại bộ dữ liệu mẫu sạch:
   * **5** danh mục (`categories`), **60** sản phẩm (**50** bánh + **10** đồ uống gồm **4** đồ uống có cồn).
   * Tồn kho hôm nay (`daily_stocks`): đủ 3 nhóm trạng thái (**4** món hết hàng `= 0`, **6** món sắp hết `1–5`, **40** món bình thường `10–24`).
   * **8** đơn hàng mẫu trải đều 3 ngày gần nhất (đủ 4 trạng thái `PAID`, `UNPAID`, `CANCELLED`, `REFUNDED`, có đơn hỗn hợp 8%/10% và 1 bản ghi `refunds`) + đồng bộ `order_sequences` (`last_no`: `2, 2, 4`).

### 3.2. Chạy Backend an toàn (Không commit mật khẩu lên Git)
Truyền thông tin kết nối Aiven qua biến môi trường hoặc tham số dòng lệnh thay vì ghi cứng vào `application.yml`:
```powershell
cd backend
mvn spring-boot:run -Dspring-boot.run.arguments="--spring.datasource.password=MAT_KHAU_AIVEN"
```