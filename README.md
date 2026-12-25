# FRESH BAKERY 販売管理システム (Java 21 + ReactJS + MySQL 8.0)

Hệ thống quản lý bán hàng tại quầy cho tiệm bánh **FRESH BAKERY**, được tách biệt rõ ràng giữa **Backend (`backend/`)** và **Frontend (`frontend/`)**. Hệ thống vận hành trực tiếp trên trình duyệt PC (không yêu cầu đăng nhập, dùng chung nhiều máy quầy), hỗ trợ đăng ký đơn hàng & thanh toán, quản lý tồn kho bánh theo ngày, tra cứu lịch sử đơn hàng/hoàn tiền và thống kê doanh thu trực quan.

> Xem chi tiết kiến trúc thư mục tại [PROJECT_STRUCTURE.md](./PROJECT_STRUCTURE.md), quy chuẩn phát triển cho AI tại [AGENTS.md](./AGENTS.md) và bộ tài liệu đặc tả trong thư mục [`docs/`](./docs/).

---

## 1. Công nghệ sử dụng (Tech Stack)

| Thành phần | Công nghệ / Phiên bản | Ghi chú |
| :--- | :--- | :--- |
| **Backend** | Java 21 (LTS), Spring Boot 3.3.5, Maven | Spring Web, Spring Data JPA, Validation, Lombok, Swagger (Springdoc OpenAPI `2.6.0`). Không dùng Spring Security / JWT. |
| **Frontend** | Node.js 20.x, ReactJS (JavaScript `.jsx`/`.js`), Vite | React Router DOM, Axios, Chart.js + `react-chartjs-2`, CSS Variables (`main.css`, không dùng Tailwind CSS / TypeScript). |
| **Database** | MySQL 8.0 (**Aiven Cloud**) | Database chung `bake_db` (8 bảng), kết nối qua SSL (`Require`), không sử dụng Docker. |

---

## 2. Yêu cầu môi trường (Prerequisites)

Đảm bảo máy phát triển đã cài đặt các công cụ sau:

| Công cụ | Phiên bản tối thiểu | Lệnh kiểm tra |
| :--- | :--- | :--- |
| **JDK** | Java 21 | `java -version` |
| **Maven** | 3.9+ | `mvn -version` |
| **Node.js** | 20.x LTS (hoặc 18.18+) | `node -v` |
| **npm** | 9+ | `npm -v` |
| **MySQL Workbench** | 8.0 CE | Dùng để kết nối Aiven Cloud và chạy script SQL |

---

## 3. Hướng dẫn Setup & Chạy dự án

### Bước 1: Chuẩn bị biến môi trường

1. **Backend:** Cấu hình kết nối MySQL Aiven (`bake_db`) và thông số cửa hàng nằm trong `backend/src/main/resources/application.yml`.
   - **Lưu ý bảo mật:** Tuyệt đối **không commit mật khẩu Aiven** lên Git. Truyền mật khẩu khi chạy lệnh hoặc cấu hình qua biến môi trường / file `.env` cục bộ.
2. **Frontend:** Kiểm tra file `frontend/.env.development` (nếu chưa có thì copy từ `.env.example`):
   ```bash
   VITE_API_BASE_URL=http://localhost:8080/api/v1
   ```

---

### Bước 2: Khởi tạo / Reset Database (MySQL 8.0 — Aiven Cloud)

Cả nhóm dùng chung database **`bake_db`** trên Aiven Cloud. Khi cần dựng mới hoặc reset dữ liệu mẫu sạch trước khi test/demo:

1. Mở **MySQL Workbench 8.0 CE** và kết nối vào server Aiven (`bake_db`, SSL `Require` + file CA `.pem`).
2. Chạy file **`Database_FreshBakery.sql`** (tại thư mục gốc) để tạo đủ **8 bảng**: `categories`, `products`, `daily_stocks`, `stock_ins`, `orders`, `order_details`, `refunds`, `order_sequences`.
3. Chạy file **`Database_Sample_Test.sql`** để tự động `TRUNCATE` và nạp bộ dữ liệu mẫu chuẩn:
   - 5 danh mục, 50 loại bánh (khớp `bread-sprite.css`), 10 đồ uống (gồm 4 đồ uống có cồn).
   - Tồn kho hôm nay đủ 3 trạng thái (`通常`, `要発注 <= 5`, `売切 = 0`).
   - 8 đơn hàng mẫu trong 3 ngày gần nhất đủ 4 trạng thái (`PAID`, `UNPAID`, `CANCELLED`, `REFUNDED`).

---

### Bước 3: Chạy Backend (Java 21 + Spring Boot)

Mở terminal tại thư mục gốc và di chuyển vào `backend`:
```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.arguments="--spring.datasource.password=MAT_KHAU_AIVEN"
```

- **Backend API Base URL:** `http://localhost:8080/api/v1`
- **Swagger UI (API Docs):** `http://localhost:8080/swagger-ui.html`
- **Múi giờ server (`R-14`):** Mặc định lấy theo múi giờ hệ điều hành của máy chạy server (`bakery.time-zone: ${APP_TIME_ZONE:}`).

Chạy Unit Test của Backend (bao phủ 19 case nghiệp vụ `R-01 ~ R-17`):
```bash
mvn test
```

---

### Bước 4: Chạy Frontend (ReactJS + Vite)

Mở một terminal mới, di chuyển vào thư mục `frontend`:
```bash
cd frontend
npm install
npm run dev
```

- **Frontend URL:** `http://localhost:5173`
- Kiểm tra build production trước khi tạo Pull Request:
  ```bash
  npm run build
  ```

---

## 4. Tổng quan 4 Màn hình & Nhóm API chính (`API-01` ~ `API-15`)

| Màn hình / Module | Route FE | Endpoint chính (`/api/v1/...`) | Mô tả |
| :--- | :--- | :--- | :--- |
| **SCR-01: 注文登録** (Đăng ký đơn) | `/` | `GET /products/menu`, `POST /orders` | Chọn món, ẩn rượu `< 17:00`, khóa Eat-in `>= 20:30`, trừ kho lúc `注文確定` |
| **SCR-02: 注文履歴** (Lịch sử & Thanh toán) | `/history` | `GET /orders`, `POST /orders/{id}/payment`, `/cancel`, `/refund`, `GET /receipt` | Thanh toán Cash/Card, in hóa đơn, hủy đơn hoàn kho, hoàn tiền trong ngày |
| **SCR-03: 在庫一覧** (Tồn kho bánh) | `/inventory` | `GET /stocks`, `POST /stocks/in`, `PUT /products/{id}/sold-out` | Theo dõi tồn kho bánh, nhập kho `1..30` cái/lần, đặt/bỏ `売切` đồ uống |
| **SCR-04: 売上ダッシュボード** (Dashboard) | `/dashboard` | `GET /dashboard/summary`, `GET /dashboard/products` | KPI doanh thu & biểu đồ xu hướng/ranking (chỉ tính đơn `PAID` theo `paid_at`) |
| **COM-01: 共通ヘッダー** (Header) | *(Mọi màn)* | `GET /header/badges`, `GET /server-time` | Đồng hồ giờ server & badge đếm đơn `未会計`, bánh `要発注 + 売切` |

Tất cả API đều trả về cấu trúc chuẩn `ApiResponse<T>`:
```json
{
  "success": true,
  "message": "OK",
  "data": {},
  "timestamp": "2026-12-15T18:32:05+07:00"
}
```