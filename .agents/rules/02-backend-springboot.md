---
trigger: glob
glob: "backend/**/*.java"
---

# Backend Coding Rules (Java 21 + Spring Boot 3.3.5 + MySQL 8 Aiven Cloud)

> **Căn cứ:** Kế thừa cấu trúc phân tầng `com.project.app` từ Project 1 (`ApiResponse.java`, `GlobalExceptionHandler.java`, `BusinessException.java`) và ánh xạ 100% với `Database_FreshBakery.sql` (`bake_db`).

## 1. Cấu trúc Package & Kiến trúc Phân tầng (Bắt buộc giữ nguyên)

Root package: `com.project.app`

```text
com.project.app/
├── common/
│   ├── exception/       # GlobalExceptionHandler, ResourceNotFoundException, BusinessException
│   └── response/        # ApiResponse<T>, PageMeta (pagination)
├── config/              # CorsConfig, ClockConfig, JpaAuditingConfig, BakeryProperties
├── scheduler/           # UnpaidOrderAutoCancelJob (batch 23:59 + ApplicationReadyEvent)
├── controller/          # REST Controllers (@RestController, @RequestMapping("/api/v1/..."))
├── dto/
│   ├── request/         # Request DTOs (kèm Jakarta Validation @NotBlank, @NotNull, @Min, @Max...)
│   └── response/        # Response DTOs (camelCase, tuyệt đối không trả Entity)
├── entity/              # 8 JPA Entities ánh xạ bake_db (KHÔNG có User/Auth)
├── mapper/              # Component Mapper chuyển đổi Request <-> Entity <-> Response
├── repository/          # Spring Data JPA Repositories (có @Lock(PESSIMISTIC_WRITE) cho FOR UPDATE)
└── service/
    ├── *Service.java    # Interface nghiệp vụ
    └── impl/
        └── *ServiceImpl.java  # Implementation (@Service, @RequiredArgsConstructor)
```

### Luật phân tầng:
- **Controller:** Prefix bắt buộc là **`/api/v1/...`**. Chỉ nhận request, validate `@Valid`, gọi `Service`, trả `ResponseEntity<ApiResponse<T>>`. **Không** viết logic nghiệp vụ hoặc gọi `Repository` trực tiếp.
- **Service:** Dùng Constructor Injection (`@RequiredArgsConstructor` + `private final`). Đặt `@Transactional(readOnly = true)` ở cấp class và `@Transactional` ở các hàm ghi (`POST`/`PUT`). Toàn bộ quy tắc `R-01 ~ R-17`, tính thuế, kiểm tra giờ bán qua `Clock` và khóa dòng phải nằm ở Service.
- **Repository:**
  - Mọi query đọc trên `categories` và `products` bắt buộc lọc `deletedAt IS NULL`.
  - Dùng `@Lock(LockModeType.PESSIMISTIC_WRITE)` cho các truy vấn khóa `orders`, `daily_stocks` và `order_sequences`.

## 2. Quy ước Entity & ánh xạ `bake_db` (8 bảng)

- **KHÔNG ép dùng chung 1 `BaseEntity` có `deletedAt` cho cả 8 bảng:**
  - Chỉ `Category` và `Product` có `deleted_at` (`created_at`, `updated_at`, `deleted_at`).
  - 6 bảng còn lại (`DailyStock`, `StockIn`, `Order`, `OrderDetail`, `Refund`, `OrderSequence`) **không có `deleted_at`** (`StockIn` và `OrderDetail` chỉ có `created_at`; `OrderSequence` chỉ có `updated_at`). Khai báo đúng cột thực tế trong `Database_FreshBakery.sql` để tránh lỗi Hibernate.
- **Khóa chính phức hợp:** `DailyStock` dùng `@EmbeddedId` cho `(stock_date, product_id)`.
- **Không dùng `double` / `BigDecimal` cho tiền & thuế:** Toàn bộ giá, tổng tiền, thuế đều là `Integer` (`INT`) theo quy tắc `R-01`.

## 3. Cấu hình Đặc thù của FRESH BAKERY (KHÔNG ghi đè tùy tiện)

- **Không có Spring Security / JWT (`R-15`):** Gỡ bỏ hoặc tắt hoàn toàn Security Filter chặn request. Mở CORS trong `CorsConfig.java` cho `http://localhost:5173`.
- **Database Aiven Cloud (Không dùng Docker):** `application.yml` dùng `ddl-auto: none`, `connectionTimeZone=LOCAL`. **Cấm commit mật khẩu Aiven** vào `application.yml`.
- **Bean `Clock` (`R-14`):** Tạo `ClockConfig` đọc `bakery.time-zone: ${APP_TIME_ZONE:}` (rỗng = `ZoneId.systemDefault()`). Mọi Service bắt buộc inject `Clock` để lấy `LocalDate.now(clock)` / `LocalTime.now(clock)` / `LocalDateTime.now(clock)`.
- **Cấu hình `bakery.*` (`BakeryProperties`):**
  - `bakery.eat-in-close-time: 20:30`
  - `bakery.alcohol-start-time: 17:00`
  - `bakery.low-stock-threshold: 5`
  - `bakery.stock-in-max: 30`
  - `bakery.store.*`: `name`, `address`, `tel`, `registration-no` (dùng cho `API-08`).
- **Thứ tự khóa chống Deadlock (`R-15`):** Luôn khóa `orders` trước, sau đó mới khóa `daily_stocks` theo danh sách `product_id` đã sort tăng dần.

## 4. Quy tắc Unit Test (`src/test/java`)

- Viết Unit Test bằng **JUnit 5 + Mockito + AssertJ** (`@ExtendWith(MockitoExtension.class)`).
- Inject `Clock.fixed(...)` vào Service trong test để kiểm thử chính xác các mốc biên `16:59` vs `17:00`, `20:29` vs `20:30`, và đơn ngày hôm trước.
- Bao phủ đủ 19 case trong `.agents/rules/01-business-rules.md`. Chạy `mvn test` đạt `BUILD SUCCESS` trước khi commit.