package com.efss.thanhtoan.internal.dieukhien;

import com.efss.dungchung.ThongTinNguoiDungHienTai;
import com.efss.thanhtoan.internal.dichvu.DichVuThanhToan;
import com.efss.thanhtoan.internal.dulieu.YeuCauThanhToan.*;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Bộ điều khiển REST phục vụ thanh toán đơn hàng, tiếp nhận Webhook ký HMAC-SHA256 và giám sát Circuit Breaker.
 */
@RestController
public class BoDieuKhienThanhToan {
    private final DichVuThanhToan dichVuThanhToan;

    public BoDieuKhienThanhToan(DichVuThanhToan dichVuThanhToan) {
        this.dichVuThanhToan = dichVuThanhToan;
    }

    @PostMapping({"/api/orders/{id}/pay", "/orders/{id}/pay"})
    @PreAuthorize("hasRole('BUYER')")
    public Map<String, Object> thanhToanDonHang(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @PathVariable("id") Long maDonHang,
            @RequestBody(required = false) YeuCauThanhToanDonHang yeuCau
    ) {
        return dichVuThanhToan.thanhToanDonHang(nguoiDung.maNguoiDung(), maDonHang, yeuCau);
    }

    @PostMapping("/api/payments/webhook")
    public Map<String, Object> nhanWebhook(
            @RequestHeader(value = "X-Payment-Signature", required = false) String chuKy,
            @Valid @RequestBody YeuCauWebhookThanhToan yeuCau
    ) {
        return dichVuThanhToan.xuLyWebhookCoChuKy(yeuCau, chuKy);
    }

    @GetMapping("/api/payments/circuit-breaker/status")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS','MERCHANDISER','SALES_SUPPORT')")
    public Map<String, Object> layTrangThaiNgatMach() {
        return dichVuThanhToan.layTrangThaiNgatMach();
    }

    @PostMapping("/api/payments/mock-config")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS')")
    public Map<String, Object> cauHinhCongGiaLap(@RequestBody YeuCauCauHinhCongGiaLap yeuCau) {
        return dichVuThanhToan.cauHinhCongGiaLap(yeuCau);
    }
}
