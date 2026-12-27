# ĐẶC TẢ & MÔ TẢ HỆ THỐNG WEBSITE THƯƠNG MẠI ĐIỆN TỬ FLASH SALE (EFSS)

> **Tên hệ thống:** EFSS — Sàn Thương mại Điện tử Flash Sale Chịu Tải Cao  
> **Kiến trúc:** Modular Monolith (8 mô-đun DAG 5 tầng) kết hợp 4 nguyên lý SOA (Đóng gói, Khớp nối lỏng, Tái sử dụng, Chuẩn hóa hợp đồng dịch vụ)  
> **Công nghệ:** Java 21 LTS + Spring Boot 3.4.5 + Spring Modulith 1.3.5 + PostgreSQL 16 + Flyway + Redis 7 + RabbitMQ 3 + Resilience4j + Next.js 16 (App Router)

---

## 1. Mục tiêu & Bài toán Cốt lõi được giải quyết

1. **Chống bán vượt tồn kho (BR-03, NFR-18):** Khóa bi quan `SELECT ... FOR UPDATE` sắp xếp thứ tự `campaignItemId` tăng dần (chống deadlock) trong giao dịch ACID cục bộ trên PostgreSQL 16 cùng ràng buộc `CHECK (remaining_qty + held_qty + sold_qty = allocated_qty)`.
2. **Giữ hàng 10 phút & Hoàn kho tự động ≤ 30 giây (BR-07, BR-08, NFR-21):** Mọi yêu cầu mua hợp lệ (cả *Mua ngay* và *Giỏ hàng* — BR-04) tạo `inventory_holds` + `orders` (`PENDING_PAYMENT`) với đơn giá chốt cố định (`order_items.locked_unit_price` — BR-02). `ExpirationWorker` chạy mỗi 10 giây dưới khóa phân tán (`DistributedLockService`) và khóa `FOR UPDATE` đảm bảo hoàn kho ≤ 30 giây, không hoàn kho kép.
3. **Giới hạn mua theo tài khoản (BR-05) & Chống trùng lặp (BR-06, NFR-19):** Kiểm tra `held + confirmed + requested <= max_qty_per_user` ngay trong transaction; ràng buộc `UNIQUE(user_id, idempotency_key)` trên `purchase_requests` và `UNIQUE(provider, provider_txn_ref)` trên `payment_transactions`.
4. **Phân quyền RBAC 5 vai trò & Bảo mật (FR-08, NFR-07..09, Fix TC13):**
   - 5 vai trò: `BUYER`, `MERCHANDISER`, `SALES_SUPPORT`, `OPERATIONS`, `ADMIN`.
   - Khóa tài khoản 15 phút sau 5 lần sai mật khẩu, Access Token 15 phút + Refresh Cookie tự gia hạn, 2FA OTP bắt buộc cho 4 nhóm nhân sự nội bộ.
   - Chống Bot bằng Rate Limiting (`≤ 5 req/s/user`, `≤ 20 req/s/IP`) trả HTTP `429` + thách thức CAPTCHA ký HMAC.
5. **Cách ly lỗi Cổng thanh toán ngoài (FR-06, QAS-04, NFR-12):** Mẫu `Adapter` (`PaymentGatewayPort` + `MockPaymentAdapter`) bọc bởi **Resilience4j Circuit Breaker + TimeLimiter** và xác thực chữ ký **HMAC-SHA256** cho Webhook.
6. **Hiệu năng đọc & Mở rộng (QAS-01, QAS-05):** Tách luồng đọc sang **Redis Read-Cache** (tự fallback In-Memory khi chạy local, trả header `X-Cache: HIT|MISS`), **Transactional Outbox + RabbitMQ + DLQ**, và WebSocket `/ws/events` cập nhật tồn kho realtime (độ trễ ≤ 2s), đồng hồ đếm ngược đồng bộ giờ máy chủ `/api/system/server-time` (độ lệch ≤ 1s).

---

## 2. Kiến trúc Modular Monolith (8 Mô-đun DAG 5 Tầng)

| Tầng | Package | Bảng sở hữu | Trách nhiệm |
| :-: | :--- | :--- | :--- |
| **Tầng 4** | `com.efss.reporting` | *(Chỉ đọc)* | Dashboard KPI, Báo cáo lọc theo nhà cung cấp, Đối soát bất biến tồn kho (`diff = 0`), Xuất Excel (`.xlsx`) / CSV |
| **Tầng 3** | `com.efss.purchase` | `carts`, `cart_items`, `purchase_requests`, `purchase_request_items` | Thống nhất luồng Mua ngay & Giỏ hàng, Idempotency, Bounded Queue, `ExpirationWorker` (10s) |
| **Tầng 3** | `com.efss.payment` | `payment_transactions` | `PaymentGatewayPort` + `MockPaymentAdapter`, Resilience4j Circuit Breaker, Webhook HMAC-SHA256 |
| **Tầng 2** | `com.efss.campaign` | `flash_sale_campaigns`, `campaign_items` | Lập lịch tự động mở/đóng, gia hạn, hủy khẩn cấp, thêm SP (lẻ/danh mục/Excel `.xlsx`), Storefront Cache-Aside |
| **Tầng 1** | `com.efss.user` | `users` | Đăng ký, Đăng nhập, 2FA OTP, Khóa 5 lần sai, RBAC 5 vai trò, Quản trị tài khoản |
| **Tầng 1** | `com.efss.product` | `products` | Danh mục SP gốc, `sku_code`, `safety_floor_price` (chỉ ADMIN sửa), thông tin nhà cung cấp |
| **Tầng 1** | `com.efss.inventory` | `campaign_inventories`, `inventory_holds` | Tồn kho phân bổ, trừ kho nguyên tử `FOR UPDATE`, giới hạn mua/TK, giữ hàng 10p |
| **Tầng 1** | `com.efss.order` | `orders`, `order_items` | Tạo đơn hàng, chốt cố định `locked_unit_price`, vòng đời trạng thái đơn |
| **Tầng 0** | `com.efss.shared` | `outbox_messages`, `campaign_audit_logs` | Spring Security 6, JWT, Rate Limit, CAPTCHA, Redis Cache, Distributed Lock, Outbox/DLQ, Audit Log, WebSocket `/ws/events`, OpenAPI |

*Ranh giới 8 mô-đun và tính không chu trình (DAG) được kiểm chứng tự động bởi `ModulithArchitectureTest`.*

---

## 3. Lược đồ Cơ sở Dữ liệu (15 Bảng — Flyway)
Quản lý tại [V1__init_efss_schema.sql](file:///c:/Users/PV/Downloads/PPLLT/flash_sale/backend/src/main/resources/db/migration/V1__init_efss_schema.sql):
1. `users` · 2. `products` · 3. `flash_sale_campaigns` · 4. `campaign_items` · 5. `campaign_inventories` · 6. `carts` · 7. `cart_items` · 8. `purchase_requests` · 9. `purchase_request_items` · 10. `inventory_holds` · 11. `orders` · 12. `order_items` · 13. `payment_transactions` · 14. `outbox_messages` · 15. `campaign_audit_logs`.

---

## 4. Các Màn hình Frontend (Next.js 16 — 5 Vai trò)
- **Khách hàng (`BUYER`):** Trang chủ Chiến dịch Flash Sale (`/`), Chi tiết SP (`/products/[id]`), Giỏ hàng (`/cart`), Thanh toán kèm Bộ giả lập Cổng thanh toán & Circuit Breaker (`/checkout`), Đơn hàng & Giữ chỗ (`/reservations`), Đăng nhập 5 vai trò + 2FA OTP (`/login`), Đăng ký (`/register`), Modal CAPTCHA chống Bot.
- **Cổng Nội bộ (`/admin/*` — chặn `BUYER` với HTTP 403):**
  - `/admin`: Dashboard KPI + Giám sát Cache Hit, Circuit Breaker, Outbox/DLQ, nút ngắt cổng thanh toán giả lập.
  - `/admin/campaigns`: Quản lý chiến dịch (tạo/gia hạn/hủy khẩn cấp, thêm SP lẻ/theo danh mục/nhập Excel `.xlsx`).
  - `/admin/products`: Danh mục sản phẩm & Nhập kho Realtime (`+20 kho`).
  - `/admin/orders` & `/admin/reservations`: Theo dõi & Hủy/Nhả kho đơn hàng, phiên giữ chỗ.
  - `/admin/reports`: Thống kê lọc theo nhà cung cấp, Đối soát bất biến kho (`diff = 0`) & Xuất Excel (`.xlsx`) / CSV.
  - `/admin/users`: Quản lý tài khoản, đổi vai trò RBAC, bật/tắt 2FA, mở khóa tài khoản (`ADMIN`).
  - `/admin/audit-logs`: Nhật ký kiểm toán kèm thay đổi `oldData` → `newData`.
