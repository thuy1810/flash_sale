/**
 * Gói Hạ tầng Dùng chung (Shared Kernel) cho toàn bộ hệ thống EFSS.
 * Mở công khai cho tất cả các mô-đun nghiệp vụ sử dụng theo chuẩn Spring Modulith.
 */
@org.springframework.modulith.ApplicationModule(
        displayName = "Tầng Hạ tầng Dùng chung EFSS",
        type = org.springframework.modulith.ApplicationModule.Type.OPEN
)
package com.efss.dungchung;
