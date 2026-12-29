package com.efss;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Kiểm thử tự động ranh giới kiến trúc Modular Monolith (Spring Modulith).
 * Sẽ báo lỗi ngay nếu phát sinh phụ thuộc vòng hoặc truy cập trái phép vào gói .internal.* của mô-đun khác.
 */
class KiemThuKienTrucModulith {

    @Test
    void xacMinhRanhGioiMoDunVaDoThiKhongChuTrinh() {
        ApplicationModules cacMoDun = ApplicationModules.of(UngDungEfss.class);
        cacMoDun.verify();
    }
}
