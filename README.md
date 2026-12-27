# Hệ thống Flash Sale Thương mại Điện tử (EFSS)

Hệ thống thương mại điện tử Flash Sale chịu tải cao được thiết kế và hoàn thiện theo đúng đề xuất **Báo cáo Học phần Thiết kế Kiến trúc Phần mềm** (**Kiến trúc Modular Monolith kết hợp 4 nguyên lý SOA**).

## Kiến trúc & Công nghệ

| Thành phần | Công nghệ | Vai trò |
| :--- | :--- | :--- |
| **Backend** | **Java 21 LTS, Spring Boot 3.4.5, Spring Modulith 1.3.5** | 8 mô-đun nghiệp vụ DAG 5 tầng + `shared`, kiểm chứng ranh giới tự động |
| **Database** | **PostgreSQL 16, Spring Data JPA, Flyway** | 15 bảng chuẩn hóa (Bảng 3.12), khóa `SELECT ... FOR UPDATE`, ACID, `CHECK`/`UNIQUE` |
| **Cache & Lock** | **Redis 7.x** *(có In-Memory fallback tự động)* | Read-Cache (`X-Cache: HIT/MISS`), Rate Limiting (`≤ 5 req/s/user`, `≤ 20 req/s/IP`), Distributed Lock |
| **Message Queue** | **RabbitMQ 3.13 + Transactional Outbox + DLQ** | Điều tiết luồng mua (`QAS-05`), đồng bộ Cache & WebSocket Realtime |
| **Resilience** | **Resilience4j (Circuit Breaker + TimeLimiter)** | Cô lập lỗi cổng thanh toán ngoài (`QAS-04`, `NFR-12`) |
| **Security** | **Spring Security 6, JWT (15p) + Refresh Cookie, 2FA OTP, CAPTCHA** | RBAC 5 vai trò (`BUYER`, `MERCHANDISER`, `SALES_SUPPORT`, `OPERATIONS`, `ADMIN`), khóa 15p sau 5 lần sai MK |
| **Observability** | **Swagger OpenAPI (`/api/docs`), Actuator, Prometheus, Grafana** | Hợp đồng API chuẩn hóa, giám sát P95/Cache Hit/Circuit Breaker |
| **Frontend** | **Next.js 16 (App Router), React 19, TypeScript, Tailwind CSS 4, shadcn/ui** | Giao diện khách hàng + Cổng nội bộ phân quyền theo 5 vai trò |

## 8 Mô-đun Nghiệp vụ (DAG 5 Tầng — `com.efss`)
- **Tầng 4:** `com.efss.reporting` — Thống kê doanh thu, lọc nhà cung cấp, đối soát bất biến kho (`diff = 0`), xuất Excel (`.xlsx`) / CSV.
- **Tầng 3:** `com.efss.purchase` (Giỏ hàng, Mua ngay, Idempotency, ExpirationWorker 10s), `com.efss.payment` (Adapter, Resilience4j Circuit Breaker, Webhook HMAC-SHA256).
- **Tầng 2:** `com.efss.campaign` (Chiến dịch Flash Sale, lịch tự động mở/đóng, gia hạn/hủy khẩn cấp, thêm SP lẻ/danh mục/nhập Excel `.xlsx`, Storefront Cache-Aside).
- **Tầng 1:** `com.efss.user`, `com.efss.product`, `com.efss.inventory`, `com.efss.order`.
- **Tầng 0:** `com.efss.shared` (Security/JWT/RateLimit/CAPTCHA, Cache, DistributedLock, Transactional Outbox + DLQ, AuditLog, WebSocket `/ws/events`, Server Time).

---

## Hướng dẫn Cài đặt & Chạy

### 1. Khởi động Hạ tầng (Docker Compose)
```bash
# Khởi động PostgreSQL 16 + Redis 7 + RabbitMQ 3
docker compose up -d postgres redis rabbitmq

# (Tùy chọn) Chạy toàn bộ gồm Backend + Nginx + Prometheus + Grafana
docker compose --profile full --profile monitoring up -d --build
```

### 2. Chạy Backend Spring Boot (Local)
```bash
cd backend

# Chạy bộ kiểm thử kiến trúc Spring Modulith + JUnit 5 Integration Tests
.\mvnw.cmd test

# Khởi động server (mặc định http://localhost:3001)
.\mvnw.cmd spring-boot:run
```
- **Swagger OpenAPI Docs:** `http://localhost:3001/api/docs`
- **Actuator Health / Prometheus:** `http://localhost:3001/actuator/health`, `http://localhost:3001/actuator/prometheus`

### 3. Chạy Frontend Next.js
```bash
cd frontend
npm install
npm run dev
```
Truy cập Web tại: `http://localhost:3000`

### 4. Tài khoản Demo 5 Vai trò RBAC (Mật khẩu chung: `password123`)
| Vai trò | Email | 2FA OTP | Phạm vi quyền |
| :--- | :--- | :---: | :--- |
| `BUYER` | `user@example.com` (và `user2`, `user3`) | Không | Mua sắm, giỏ hàng, thanh toán, hủy/xem đơn của mình (bị chặn 403 ở `/admin/*`) |
| `MERCHANDISER` | `merchandiser@example.com` | Có (hiển thị gợi ý OTP demo) | Tạo/sửa/gia hạn/hủy chiến dịch, thêm SP (lẻ/danh mục/Excel), xem báo cáo & xuất Excel |
| `SALES_SUPPORT` | `support@example.com` | Có | Tra cứu chiến dịch, sản phẩm & xem tình hình bán hàng (chỉ đọc) |
| `OPERATIONS` | `ops@example.com` | Có | Quản lý tồn kho, đơn hàng, lượt giữ chỗ, đối soát bất biến kho, ngắt/khôi phục mock thanh toán |
| `ADMIN` | `admin@example.com` | Có | Toàn quyền + quản lý tài khoản/phân quyền `/admin/users`, cài đặt giá sàn an toàn |

---

## Kiểm thử & Đo tải (Verification)

1. **Kiểm thử Kiến trúc Modular Monolith & JUnit 5 (Tự động):**
   ```bash
   cd backend
   .\mvnw.cmd test
   ```
   Bao gồm: `ModulithArchitectureTest` (xác minh DAG 8 mô-đun) và `EfssCoreIntegrationTest` (RBAC 5 vai trò + TC13, 2FA, BR-01..08, 4 kịch bản NFR-17, Circuit Breaker, Duplicate Webhook, 20-thread Concurrency Anti-Oversell, Reconciliation = 0).

2. **Kiểm thử Bộ 16 Ca API (TC01–TC13 Chương 5 + TC14–TC16 mở rộng):**
   ```bash
   node tests/api/run-tc01-tc13.mjs http://localhost:3001
   ```

3. **Kiểm thử Hiệu năng, Cache Hit & Chống Bot (Load Test + JMeter):**
   ```bash
   node tests/load/load-test.mjs http://localhost:3001
   # Hoặc mở tests/load/efss-flash-sale.jmx bằng Apache JMeter
   ```

## Cấu trúc Thư mục
- `backend/`: Backend **Java 21 + Spring Boot 3.4 + Spring Modulith** (15 bảng Flyway, 8 mô-đun).
- `frontend/`: Giao diện **Next.js 16** cho Khách hàng & 4 vai trò nội bộ.
- `infra/`: Cấu hình `nginx.conf` và `prometheus.yml`.
- `tests/`: Bộ kiểm thử API (`tests/api/`) và kiểm thử tải (`tests/load/` + `.jmx`).
- `docs/SYSTEM_SPECIFICATION.md`: Tài liệu đặc tả kiến trúc & nghiệm thu hệ thống.
- `start-efss.bat`: Script khởi động nhanh 1 chạm (Docker DB + Backend + Frontend).
