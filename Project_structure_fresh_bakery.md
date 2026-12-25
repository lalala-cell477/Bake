# Project Structure — FRESH BAKERY

> **Nguồn chuẩn:** Đồng bộ 100% với `agents_md_fresh_bakery.md` (`AGENTS.md`), `claude_md_fresh_bakery.md` (`CLAUDE.md`), bộ rules trong `rules/` (`backend_coding_rules`, `business_rules_domain_invariants`, `frontend_coding_rules`), `docs/01` ~ `docs/05`, `fresh_bakery_schema.sql` và `seed.sql`.
>
> **Locked Tech Stack:**
> - **Backend (`backend/`):** Java 21, Maven, Spring Boot 3.3.5, Spring Web, Spring Data JPA, Validation, Lombok, Springdoc OpenAPI `2.6.0`. **Không** Spring Security/JWT, **không** Docker. Root package: **`com.project.app`**.
> - **Frontend (`frontend/`):** Node.js 20.x, ReactJS (**JavaScript `.jsx`/`.js` — không TypeScript**), Vite, React Router DOM, Axios, Chart.js + `react-chartjs-2`, CSS Variables (`main.css` — **không** Tailwind CSS).
> - **Database:** MySQL 8.0 (Aiven Cloud) — `bake_db` (8 bảng), `ddl-auto: none`, `connectionTimeZone=LOCAL`.

---

## 1. Cấu trúc Thư mục Tổng thể

```text
fresh-bakery/
├── AGENTS.md                                   # (Đổi tên từ agents_md_fresh_bakery.md để Antigravity/Codex tự nạp)
├── CLAUDE.md                                   # (Đổi tên từ claude_md_fresh_bakery.md để Claude Code tự nạp)
├── .agents/
│   └── rules/                                  # (Di chuyển/đổi tên từ thư mục rules/ để AI tự nạp đúng đường dẫn)
│       ├── 01-business-rules.md                # <- rules/business_rules_domain_invariants_fresh_bakery.md
│       ├── 02-backend-springboot.md            # <- rules/backend_coding_rules_fresh_bakery.md
│       └── 03-frontend-react.md                # <- rules/frontend_coding_rules_fresh_bakery_reactjs.md
│
├── fresh_bakery_schema.sql                     # DDL 8 bảng bake_db
├── seed.sql                                    # Dữ liệu mẫu (5 danh mục, 60 SP, 8 đơn mẫu)
│
├── docs/
│   ├── 01. Api_contract_error_code_catalog_fresh_bakery.md
│   ├── 02. Global_design_system_ui_standards_fresh_bakery.md
│   ├── 03. Database_reference_fresh_bakery.md
│   ├── 04. Shared_modules_ownership_git_workflow_fresh_bakery.md
│   ├── 05. Ai_coding_guide_fresh_bakery.md
│   ├── 06. Project_structure_fresh_bakery.md
│   └── screens/                                # Spec chi tiết từng màn (COM-01, SCR-01~04, POP-01~09, DLG-01~04)
│
├── backend/                                    # Spring Boot 3.3.5 (Java 21 + Maven)
└── frontend/                                   # ReactJS (JavaScript) + Vite + CSS Variables
```

---

## 2. Cấu trúc Backend (`backend/` — Root Package `com.project.app`)

Tuân thủ tuyệt đối kiến trúc phân tầng trong `backend_coding_rules_fresh_bakery.md`:

```text
backend/
├── pom.xml                                     # Spring Boot 3.3.5, Java 21, JPA, Validation, Lombok, Springdoc 2.6.0
└── src/
    ├── main/
    │   ├── java/com/project/app/
    │   │   ├── FreshBakeryApplication.java
    │   │   │
    │   │   ├── common/                         # [Shared Base]
    │   │   │   ├── exception/
    │   │   │   │   ├── ErrorCode.java          # Enum mã lỗi chuẩn (API Contract mục 3)
    │   │   │   │   ├── BusinessException.java
    │   │   │   │   ├── ResourceNotFoundException.java
    │   │   │   │   └── GlobalExceptionHandler.java
    │   │   │   ├── response/
    │   │   │   │   ├── ApiResponse.java        # Wrapper {success, message, errorCode, data, timestamp}
    │   │   │   │   └── PageMeta.java           # Metadata phân trang (page, size, totalItems, totalPages)
    │   │   │   └── util/
    │   │   │       └── TaxCalculationHelper.java # Tính thuế 8%/10% chia nguyên làm tròn xuống (R-01)
    │   │   │
    │   │   ├── config/                         # [Shared Base]
    │   │   │   ├── CorsConfig.java             # Mở CORS cho http://localhost:5173
    │   │   │   ├── ClockConfig.java            # Bean Clock thống nhất (R-14)
    │   │   │   ├── JpaAuditingConfig.java      # Auditing cho created_at / updated_at
    │   │   │   └── BakeryProperties.java       # Đọc bakery.* (eat-in-close-time, alcohol-start-time, store.*)
    │   │   │
    │   │   ├── scheduler/                      # [Shared Base]
    │   │   │   └── UnpaidOrderAutoCancelJob.java # @Scheduled 23:59 + ApplicationReadyEvent (R-16)
    │   │   │
    │   │   ├── entity/                         # [Shared Base] 8 Entity khớp 100% bake_db
    │   │   │   ├── Category.java               # Có created_at, updated_at, deleted_at
    │   │   │   ├── Product.java                # Có created_at, updated_at, deleted_at
    │   │   │   ├── DailyStock.java             # @EmbeddedId (DailyStockId), không có deleted_at
    │   │   │   ├── DailyStockId.java
    │   │   │   ├── StockIn.java                # Chỉ có created_at
    │   │   │   ├── Order.java                  # Không có deleted_at
    │   │   │   ├── OrderDetail.java            # Chỉ có created_at
    │   │   │   ├── Refund.java                 # Không có deleted_at
    │   │   │   └── OrderSequence.java          # Chỉ có updated_at
    │   │   │
    │   │   ├── repository/                     # [Shared Base] 8 Repository (kèm @Lock(PESSIMISTIC_WRITE))
    │   │   │   ├── CategoryRepository.java     # Luôn lọc deletedAt IS NULL
    │   │   │   ├── ProductRepository.java      # Luôn lọc deletedAt IS NULL
    │   │   │   ├── DailyStockRepository.java   # FOR UPDATE theo product_id ASC (R-15)
    │   │   │   ├── StockInRepository.java
    │   │   │   ├── OrderRepository.java        # FOR UPDATE đơn hàng (R-08, R-15)
    │   │   │   ├── OrderDetailRepository.java
    │   │   │   ├── RefundRepository.java
    │   │   │   └── OrderSequenceRepository.java
    │   │   │
    │   │   ├── dto/
    │   │   │   ├── request/                    # Request DTOs (@Valid, Jakarta Validation)
    │   │   │   │   ├── order/                  # Phương: CreateOrderRequest, OrderItemRequest
    │   │   │   │   ├── history/                # Thịnh: PaymentRequest, RefundRequest
    │   │   │   │   └── stock/                  # Lan Anh: StockInRequest, DrinkSoldOutRequest
    │   │   │   └── response/                   # Response DTOs (camelCase, không trả Entity)
    │   │   │       ├── order/                  # Phương: MenuResponse, CreateOrderResponse
    │   │   │       ├── history/                # Thịnh: OrderListResponse, OrderDetailResponse, PaymentResponse, RefundResponse, ReceiptResponse
    │   │   │       ├── stock/                  # Lan Anh: StockListResponse, StockInResponse, DrinkSoldOutResponse
    │   │   │       └── dashboard/              # Uyên: DashboardSummaryResponse, DashboardProductsResponse, HeaderBadgesResponse, ServerTimeResponse
    │   │   │
    │   │   ├── mapper/                         # Chuyển đổi Request <-> Entity <-> Response
    │   │   │   ├── OrderMapper.java
    │   │   │   ├── StockMapper.java
    │   │   │   └── DashboardMapper.java
    │   │   │
    │   │   ├── service/                        # Interface nghiệp vụ
    │   │   │   ├── OrderSequenceService.java   # [Shared Base] Cấp order_no (R-13)
    │   │   │   ├── OrderCreateService.java     # Phương (API-01, 02)
    │   │   │   ├── PaymentService.java         # Thịnh (API-03, 04, 05, 06, 08)
    │   │   │   ├── RefundService.java          # Thịnh (API-07)
    │   │   │   ├── StockService.java           # Lan Anh (API-09, 10)
    │   │   │   ├── DrinkStatusService.java     # Lan Anh (API-11)
    │   │   │   ├── DashboardService.java       # Uyên (API-12, 13, 14, 15)
    │   │   │   └── impl/                       # Implementation (@Service, @RequiredArgsConstructor)
    │   │   │       ├── OrderSequenceServiceImpl.java
    │   │   │       ├── OrderCreateServiceImpl.java
    │   │   │       ├── PaymentServiceImpl.java
    │   │   │       ├── RefundServiceImpl.java
    │   │   │       ├── StockServiceImpl.java
    │   │   │       ├── DrinkStatusServiceImpl.java
    │   │   │       └── DashboardServiceImpl.java
    │   │   │
    │   │   └── controller/                     # Prefix bắt buộc: /api/v1/...
    │   │       ├── MenuController.java         # Phương: API-01
    │   │       ├── OrderCreateController.java  # Phương: API-02
    │   │       ├── OrderQueryController.java   # Thịnh: API-05, 06, 08
    │   │       ├── OrderActionController.java  # Thịnh: API-03, 04, 07
    │   │       ├── StockController.java        # Lan Anh: API-09, 10, 11
    │   │       ├── DashboardController.java    # Uyên: API-12, 13
    │   │       └── HeaderController.java       # Uyên: API-14, 15
    │   │
    │   └── resources/
    │       └── application.yml                 # DB Aiven (không commit password), ddl-auto: none, bakery.*
    │
    └── test/
        └── java/com/project/app/               # JUnit 5 + Mockito + AssertJ (bao phủ đủ 19 case R-01 ~ R-17)
            ├── common/util/
            │   └── TaxCalculationHelperTest.java
            ├── service/impl/
            │   ├── OrderCreateServiceImplTest.java
            │   ├── PaymentServiceImplTest.java
            │   ├── RefundServiceImplTest.java
            │   ├── StockServiceImplTest.java
            │   └── DashboardServiceImplTest.java
            └── scheduler/
                └── UnpaidOrderAutoCancelJobTest.java
```

---

## 3. Cấu trúc Frontend (`frontend/` — ReactJS JavaScript + Vite)

Tuân thủ tuyệt đối cấu trúc trong `frontend_coding_rules_fresh_bakery_reactjs.md`:

```text
frontend/
├── index.html                                  # Nhúng Google Fonts 'Noto Sans JP'
├── .env.development                            # VITE_API_BASE_URL=http://localhost:8080/api/v1
├── package.json                                # react, react-dom, react-router-dom, axios, chart.js, react-chartjs-2
├── vite.config.js
└── src/
    ├── main.jsx                                # Import main.css & bread-sprite.css
    ├── App.jsx                                 # [Shared Base] BrowserRouter + 4 route: /, /history, /inventory, /dashboard
    │
    ├── assets/
    │   ├── images/
    │   │   ├── bread-sprite.png                # Ảnh sprite 50 loại bánh
    │   │   └── drinks/                         # Ảnh 10 loại đồ uống
    │   └── styles/
    │       ├── main.css                        # [Shared Base] CSS Variables & Global Styles
    │       └── bread-sprite.css                # [Shared Base] CSS Sprite 50 ô bánh
    │
    ├── components/
    │   ├── common/                             # [Shared Base]
    │   │   ├── Header.jsx                      # COM-01 (Uyên phụ trách)
    │   │   ├── Header.css
    │   │   ├── ConfirmDialog.jsx               # DLG-01 ~ DLG-04 (không ×, Esc = nút trái, focus nút trái)
    │   │   ├── ConfirmDialog.css
    │   │   ├── Modal.jsx                       # Khung Modal S/M/L/XL
    │   │   ├── Modal.css
    │   │   ├── Toast.jsx                       # Toast tự ẩn sau 2s
    │   │   ├── Toast.css
    │   │   └── StatusBadge.jsx                 # Badge trạng thái chuẩn màu & nhãn
    │   └── payment/                            # Dùng chung SCR-01 & SCR-02 (Thịnh phụ trách)
    │       ├── PaymentModal.jsx                # POP-03 (会計)
    │       ├── PaymentModal.css
    │       ├── ReceiptModal.jsx                # POP-04 (レシート / 返金レシート)
    │       └── ReceiptModal.css
    │
    ├── context/
    │   └── ServerTimeContext.jsx               # [Shared Base] Đồng hồ giờ server + refreshBadges()
    │
    ├── hooks/
    │   ├── useOrderConflict.js                 # [Shared Base] Xử lý xung đột R-17
    │   └── usePolling.js                       # [Shared Base] Polling 15s/60s, tạm dừng khi mở modal ghi dữ liệu
    │
    ├── pages/                                  # Tách biệt tuyệt đối theo 4 thành viên
    │   ├── order/                              # Phương: SCR-01, POP-01, POP-02, DLG-01
    │   │   ├── OrderPage.jsx
    │   │   ├── OrderPage.css
    │   │   ├── ProductDetailModal.jsx          # POP-01
    │   │   └── OrderConfirmModal.jsx           # POP-02
    │   ├── history/                            # Thịnh: SCR-02, POP-05, POP-06, DLG-02
    │   │   ├── HistoryPage.jsx
    │   │   ├── HistoryPage.css
    │   │   ├── OrderDetailModal.jsx            # POP-05
    │   │   └── RefundModal.jsx                 # POP-06
    │   ├── inventory/                          # Lan Anh: SCR-03, POP-07, DLG-03, DLG-04
    │   │   ├── InventoryPage.jsx
    │   │   ├── InventoryPage.css
    │   │   └── StockInModal.jsx                # POP-07
    │   └── dashboard/                          # Uyên: SCR-04, POP-08, POP-09
    │       ├── DashboardPage.jsx
    │       ├── DashboardPage.css
    │       ├── ProductRankingModal.jsx         # POP-08
    │       └── ChartExpandModal.jsx            # POP-09
    │
    ├── services/
    │   ├── api.js                              # [Shared Base] Axios instance + unwrap ApiResponse<T>
    │   ├── orderApi.js                         # API-01, API-02
    │   ├── historyApi.js                       # API-03 ~ API-08
    │   ├── stockApi.js                         # API-09 ~ API-11
    │   └── dashboardApi.js                     # API-12 ~ API-15
    │
    └── utils/
        ├── format.js                           # Format ¥1,470, YYYY/MM/DD (曜), HH:mm, No.0042
        └── constants.js                        # Enum trạng thái, màu badge, thông báo lỗi tiếng Nhật
```

---

## 4. Phân chia Quyền sở hữu & Trình tự Triển khai

| Giai đoạn | Nhánh Git | Người phụ trách | Phạm vi |
| :---: | :--- | :--- | :--- |
| **1. Shared Base** | `main` | 1 người đại diện | Toàn bộ file `[Shared Base]` ở Backend (`com.project.app`) & Frontend (`frontend/src/`) + kiểm tra `mvn test` & `npm run build` xanh. |
| **2. Feature 1** | `feat/scr-01-order` | **Phương** | `pages/order/`, `orderApi.js`, `dto/*/order/`, `MenuController`, `OrderCreateController`, `OrderCreateService*`. |
| **2. Feature 2** | `feat/scr-02-history-payment` | **Thịnh** | `pages/history/`, `components/payment/`, `historyApi.js`, `dto/*/history/`, `OrderQueryController`, `OrderActionController`, `PaymentService*`, `RefundService*`. |
| **2. Feature 3** | `feat/scr-03-inventory` | **Lan Anh** | `pages/inventory/`, `stockApi.js`, `dto/*/stock/`, `StockController`, `StockService*`, `DrinkStatusService*`. |
| **2. Feature 4** | `feat/scr-04-dashboard` | **Uyên** | `pages/dashboard/`, `components/common/Header.jsx`, `dashboardApi.js`, `dto/*/dashboard/`, `DashboardController`, `HeaderController`, `DashboardService*`. |
