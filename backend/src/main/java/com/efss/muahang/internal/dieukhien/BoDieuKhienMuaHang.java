package com.efss.muahang.internal.dieukhien;

import com.efss.donhang.DuLieuDonHang;
import com.efss.dungchung.ThongTinNguoiDungHienTai;
import com.efss.muahang.internal.dichvu.DichVuMuaHang;
import com.efss.muahang.internal.dulieu.YeuCauMuaHang.YeuCauTaoDonTuGiuCho;
import com.efss.muahang.internal.dulieu.YeuCauMuaHang.YeuCauTaoMuaHang;
import com.efss.muahang.internal.tacvunen.TacVuQuetQuaHan;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Bộ điều khiển REST điều phối đặt mua Flash Sale, giữ chỗ, hủy đơn và quét quá hạn thủ công.
 */
@RestController
public class BoDieuKhienMuaHang {
    private final DichVuMuaHang dichVuMuaHang;
    private final TacVuQuetQuaHan tacVuQuetQuaHan;

    public BoDieuKhienMuaHang(DichVuMuaHang dichVuMuaHang, TacVuQuetQuaHan tacVuQuetQuaHan) {
        this.dichVuMuaHang = dichVuMuaHang;
        this.tacVuQuetQuaHan = tacVuQuetQuaHan;
    }

    // ---- API Đặt mua EFSS hợp nhất (BUY_NOW & CART) ----

    @PostMapping("/api/purchase/buy-now")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<Map<String, Object>> muaNgay(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @Valid @RequestBody YeuCauTaoMuaHang yeuCau
    ) {
        var yeuCauChuanHoa = new YeuCauTaoMuaHang(
                yeuCau.danhSachMatHang(), yeuCau.khoaChongTrung(), "BUY_NOW", yeuCau.hangDoiBatDongBo()
        );
        return ResponseEntity.status(201).body(dichVuMuaHang.guiYeuCauMua(nguoiDung.maNguoiDung(), yeuCauChuanHoa));
    }

    @PostMapping("/api/purchase/checkout-cart")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<Map<String, Object>> thanhToanGioHang(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @Valid @RequestBody YeuCauTaoMuaHang yeuCau
    ) {
        var yeuCauChuanHoa = new YeuCauTaoMuaHang(
                yeuCau.danhSachMatHang(), yeuCau.khoaChongTrung(), "CART", yeuCau.hangDoiBatDongBo()
        );
        return ResponseEntity.status(201).body(dichVuMuaHang.guiYeuCauMua(nguoiDung.maNguoiDung(), yeuCauChuanHoa));
    }

    // ---- API Giữ chỗ & Đơn hàng tương thích ngược (TC04 - TC11) ----

    @PostMapping({"/api/reservations", "/reservations"})
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<Map<String, Object>> taoGiuCho(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @Valid @RequestBody YeuCauTaoMuaHang yeuCau
    ) {
        return ResponseEntity.status(201).body(dichVuMuaHang.guiYeuCauMua(nguoiDung.maNguoiDung(), yeuCau));
    }

    @GetMapping({"/api/reservations", "/reservations"})
    @PreAuthorize("hasRole('BUYER')")
    public List<Map<String, Object>> danhSachGiuChoCuaToi(@AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung) {
        return dichVuMuaHang.layDanhSachGiuChoKemDonHang(nguoiDung.maNguoiDung());
    }

    @GetMapping({"/api/reservations/{id}", "/reservations/{id}"})
    public Map<String, Object> chiTietGiuCho(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @PathVariable("id") Long maGiuCho
    ) {
        return dichVuMuaHang.layChiTietGiuCho(nguoiDung.maNguoiDung(), nguoiDung.vaiTro(), maGiuCho);
    }

    @PostMapping({"/api/reservations/{id}/cancel", "/reservations/{id}/cancel"})
    public Map<String, Object> huyGiuCho(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @PathVariable("id") Long maGiuCho
    ) {
        return dichVuMuaHang.huyTheoMaGiuCho(nguoiDung, maGiuCho);
    }

    @PostMapping({"/api/orders", "/orders"})
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<DuLieuDonHang> taoDonHang(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @Valid @RequestBody YeuCauTaoDonTuGiuCho yeuCau
    ) {
        return ResponseEntity.status(201).body(
                dichVuMuaHang.layHoacXacNhanDonTuGiuCho(nguoiDung.maNguoiDung(), yeuCau.maGiuCho())
        );
    }

    @PostMapping({"/api/orders/{id}/cancel", "/orders/{id}/cancel"})
    public DuLieuDonHang huyDonHang(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @PathVariable("id") Long maDonHang
    ) {
        return dichVuMuaHang.huyDonHang(nguoiDung, maDonHang);
    }

    @PostMapping("/api/admin/operations/sweep-expired")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS')")
    public Map<String, Object> quetDonQuaHanThuCong() {
        int soLuongDaQuet = tacVuQuetQuaHan.quetDonQuaHanNgay();
        return Map.of(
                "sweptCount", soLuongDaQuet,
                "message", soLuongDaQuet > 0
                        ? "Đã thu hồi và hoàn kho " + soLuongDaQuet + " đơn quá hạn giữ chỗ 10 phút."
                        : "Không có đơn hàng/phiên giữ chỗ nào quá hạn cần thu hồi.",
                "timestamp", Instant.now().toString()
        );
    }
}
