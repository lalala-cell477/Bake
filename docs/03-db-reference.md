# Database Reference — `bake_db` (MySQL 8.0 — Aiven Cloud)

> **Nguồn chuẩn:** Trích xuất trực tiếp từ `Database_FreshBakery.sql` (`fresh_bakery_schema.sql`) và `Database_Sample_Test.sql` (`seed.sql`) bản mới nhất (đủ 8 bảng + dữ liệu test 76 ngày).
> **Môi trường:** MySQL 8.0 trên **Aiven Cloud** (dùng chung cho cả nhóm 4 thành viên, không dùng Docker). **Không tự ý thay đổi tên bảng hoặc cột khi chưa thống nhất.**

---

## 1. Quy ước chung trên cả 8 bảng

* **Database Name:** `bake_db` (`CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci`, Engine `InnoDB`).
* **Múi giờ (`R-14`):** `DATETIME` lưu giờ địa phương của server (JDBC URL dùng `connectionTimeZone=LOCAL`). Backend dùng `Clock` bean thống nhất, không gọi `LocalDateTime.now()` trực tiếp.
* **Hibernate Mode:** `spring.jpa.hibernate.ddl-auto: none` (có thể bật `validate` sau khi hoàn thiện đủ 8 JPA Entity để đối chiếu schema).
* **Audit & Soft Delete (Lưu ý quan trọng khi map Entity):**
  * **Chỉ 2 bảng Master (`categories`, `products`) có cột `deleted_at DATETIME NULL`** -> Mọi truy vấn đọc menu / sản phẩm bắt buộc lọc `deleted_at IS NULL`.
  * **6 bảng giao dịch / lịch sử (`daily_stocks`, `orders`, `order_details`, `refunds`, `stock_ins`, `order_sequences`) KHÔNG có `deleted_at`** và không bao giờ xóa vật lý (đơn hàng chỉ đổi `status`). Không ép 6 bảng này kế thừa `BaseEntity` có trường `deletedAt` để tránh lỗi validate cột của Hibernate.
* **Thứ tự tạo bảng (FK Dependency):** Bảng `stock_ins` có khóa ngoại `order_id -> orders.order_id` nên bắt buộc được tạo **sau** bảng `orders` trong file DDL.
* **Thứ tự khóa chống Deadlock (`R-15`):** Mọi transaction có cập nhật tồn kho bắt buộc khóa `orders` trước (`SELECT ... FOR UPDATE`), sau đó mới khóa `daily_stocks` theo **`product_id ASC`**.

---

## 2. Chi tiết 8 bảng dữ liệu (theo đúng thứ tự DDL)

| STT | Tên bảng | Khóa chính (PK) & Kiểu Java | Các cột nghiệp vụ chính | Ràng buộc FK / UNIQUE / CHECK & Lưu ý triển khai BE |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `categories` | `category_id` (`INT` AI -> `Integer`) | `category_name` (`VARCHAR(50)`), `product_type` (`VARCHAR(10)`), `sort_order` (`INT`), `deleted_at` | `UNIQUE (category_name)` (`uk_categories_name`), `CHECK (product_type IN ('BREAD', 'DRINK'))` (`chk_categories_product_type`). Gồm 5 danh mục: 4 nhóm bánh + 1 nhóm `ドリンク`. |
| 2 | `products` | `product_id` (`INT` AI -> `Integer`) | `category_id` (`INT`), `product_name` (`VARCHAR(50)`), `product_name_kana` (`VARCHAR(100)`), `price` (`INT`), `is_alcohol` (`TINYINT` -> `Boolean`), `description` (`VARCHAR(200)`), `image_path` (`VARCHAR(255)`), `sold_out_date` (`DATE NULL`), `sort_order` (`INT`), `deleted_at` | `FK (category_id)` (`fk_products_category`), `INDEX (category_id)` (`idx_products_category`). `price` là giá **đã gồm thuế**. `image_path` lưu tên class CSS Sprite cho cả bánh (`bread-*`, VD: `bread-melonpan`) và đồ uống (`drink-*`, VD: `drink-hot-coffee`). `sold_out_date = hôm nay` nghĩa là đồ uống hết hàng (`R-04`). |
| 3 | `daily_stocks` | **Composite PK:** `(stock_date, product_id)` (`@EmbeddedId`) | `stock_date` (`DATE` -> `LocalDate`), `product_id` (`INT` -> `Integer`), `quantity` (`INT DEFAULT 0`) | `FK (product_id)` (`fk_daily_stocks_product`), `CHECK (quantity >= 0)` (`chk_daily_stocks_quantity`). **Chỉ lưu bánh (`BREAD`).** Không có dòng của hôm nay = tồn `0` (`R-05`). Luôn `SELECT ... FOR UPDATE` khi trừ/cộng kho. |
| 4 | `orders` | `order_id` (`BIGINT` AI -> `Long`) | `order_date` (`DATE`), `order_no` (`INT`), `dining_type` (`EAT_IN`/`TAKE_OUT`), `status` (`UNPAID`/`PAID`/`CANCELLED`/`REFUNDED`), `total_quantity`, `total_amount`, `target_amount_8`, `tax_amount_8`, `target_amount_10`, `tax_amount_10`, `payment_method` (`CASH`/`CARD`), `received_amount`, `change_amount`, `ordered_at`, `paid_at`, `cancelled_at`, `cancel_type` (`MANUAL`/`AUTO`) | `UNIQUE (order_date, order_no)` (`uk_orders_date_no`), `INDEX (order_date, status)` (`idx_orders_status`), `INDEX (status, paid_at)` (`idx_orders_status_paid_at`), `CHECK (dining_type)`, `CHECK (status)`. `order_no` lưu số nguyên `1, 2...`, FE/API format chuỗi 4 chữ số `"0001"` (`R-13`). Dashboard chỉ tổng hợp đơn `PAID` theo `paid_at` (`R-12`). |
| 5 | `order_details` | `order_detail_id` (`BIGINT` AI -> `Long`) | `order_id` (`BIGINT`), `line_no` (`INT`), `product_id` (`INT`), `product_name` (`VARCHAR(50)`), `unit_price` (`INT`), `quantity` (`INT`), `subtotal` (`INT`), `tax_rate` (`INT`: `8` hoặc `10`), `note` (`VARCHAR(50) NULL`) | `UNIQUE (order_id, line_no)` (`uk_order_details_line`), `FK (order_id)`, `FK (product_id)`, `INDEX (product_id)`, `CHECK (quantity >= 1)`, `CHECK (tax_rate IN (8, 10))`. Lưu **snapshot** tên, giá, thuế suất tại lúc 注文確定 (`R-02`). Cùng SP nhưng khác `note` là 2 dòng riêng. |
| 6 | `refunds` | `refund_id` (`BIGINT` AI -> `Long`) | `order_id` (`BIGINT`), `refund_amount` (`INT`), `refund_method` (`CASH`/`CARD`), `reason` (`WRONG_ORDER`/`CUSTOMER`/`OTHER`), `reason_note` (`VARCHAR(100) NULL`), `refunded_at` (`DATETIME`) | `UNIQUE (order_id)` (`uk_refunds_order`), `FK (order_id)`, `CHECK (refund_method IN ('CASH', 'CARD'))`, `CHECK (reason IN ('WRONG_ORDER', 'CUSTOMER', 'OTHER'))`. Tối đa 1 bản ghi / đơn (hoàn toàn bộ đơn, `R-10`). Insert cùng transaction với cập nhật `orders.status = 'REFUNDED'`, hoàn kho `daily_stocks` và ghi log `stock_ins` (`REFUND_RESTORE`). |
| 7 | `stock_ins` | `stock_in_id` (`BIGINT` AI -> `Long`) | `stock_date` (`DATE`), `product_id` (`INT`), `stock_in_type` (`VARCHAR(20)` DEFAULT `'FACTORY'`: `FACTORY` / `CANCEL_RESTORE` / `REFUND_RESTORE`), `order_id` (`BIGINT NULL` -> `Long`), `quantity` (`INT`), `created_at` (`DATETIME`) | `FK (product_id)` (`fk_stock_ins_product`), `FK (order_id)` (`fk_stock_ins_order`), `INDEX (stock_date, product_id)`, `INDEX (order_id)`. `CHECK (stock_in_type IN ('FACTORY', 'CANCEL_RESTORE', 'REFUND_RESTORE'))` và `CHECK ((stock_in_type = 'FACTORY' AND quantity BETWEEN 1 AND 30) OR (stock_in_type IN ('CANCEL_RESTORE', 'REFUND_RESTORE') AND quantity >= 1))`. `order_id` là `NULL` khi nhập xưởng (`FACTORY`) và `NOT NULL` khi hoàn kho do hủy/hoàn đơn. Insert cùng transaction với upsert `daily_stocks` (`R-11`). Không có `updated_at`. |
| 8 | `order_sequences` | `order_date` (`DATE` -> `LocalDate`) | `last_no` (`INT DEFAULT 0`), `updated_at` (`DATETIME`) | Không có FK. Dùng `INSERT INTO order_sequences (order_date, last_no) VALUES (:today, 1) ON DUPLICATE KEY UPDATE last_no = last_no + 1` (hoặc khóa dòng) để cấp `order_no` an toàn khi nhiều máy xác nhận đơn cùng lúc. |

---

## 3. Hướng dẫn kết nối Aiven Cloud & Nạp Dữ liệu mẫu

### 3.1. Nạp / Reset Database bằng MySQL Workbench 8.0 CE
1. Mở kết nối Aiven Cloud (`bake_db`, SSL `Require` + file CA `.pem`).
2. Chạy **`Database_FreshBakery.sql`** (`Ctrl + Shift + Enter`) -> tạo đủ 8 bảng trong `bake_db`.
   *(Nếu cần dựng lại sạch từ đầu khi cấu trúc bảng thay đổi, chạy trước `SET FOREIGN_KEY_CHECKS = 0; DROP TABLE IF EXISTS order_sequences, stock_ins, refunds, order_details, orders, daily_stocks, products, categories; SET FOREIGN_KEY_CHECKS = 1;`)*
3. Chạy **`Database_Sample_Test.sql`** (`Ctrl + Shift + Enter`) -> tự động `TRUNCATE` và nạp lại bộ dữ liệu test **76 ngày (`2026-10-15` ～ `2026-12-29`)**:
   * **5** danh mục (`categories`), **60** sản phẩm (**50** bánh `bread-*` + **10** đồ uống `drink-*` gồm **5** không cồn và **5** có cồn).
   * Tồn kho ngày `2026-12-29` (`daily_stocks`): đủ 3 nhóm trạng thái (**4** món hết hàng `= 0`, **6** món sắp hết `1–5`, **40** món bình thường `10–24`).
   * **330** đơn hàng mẫu (`orders`) và **664** chi tiết đơn (`order_details`) trải đều 3 tháng 10–12: gồm **286** `PAID`, **27** `CANCELLED` (cả `MANUAL` và `AUTO` lúc `23:59:59`), **16** `REFUNDED` và **1** `UNPAID` trong ngày `2026-12-29`.
   * **16** bản ghi hoàn tiền (`refunds`) khớp 1-1 với 16 đơn `REFUNDED`.
   * **102** bản ghi lịch sử nhập/hoàn kho (`stock_ins`): **46** `FACTORY` (ngày `2026-12-29`) + **56** hoàn kho (`CANCEL_RESTORE` / `REFUND_RESTORE`).
   * **76** ngày đồng bộ sẵn `last_no` trong `order_sequences` (`2026-10-15` ～ `2026-12-29`).

### 3.2. Chạy Backend an toàn (Không commit mật khẩu lên Git)
Truyền thông tin kết nối Aiven qua file `backend/.env` (đã thêm vào `.gitignore`) hoặc biến môi trường thay vì ghi cứng mật khẩu vào `application.yml`:
```powershell
cd backend
mvn spring-boot:run '-Dspring-boot.run.arguments=--spring.datasource.password=MAT_KHAU_AIVEN'
```
