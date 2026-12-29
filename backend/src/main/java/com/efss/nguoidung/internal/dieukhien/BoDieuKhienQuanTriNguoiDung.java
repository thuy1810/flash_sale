package com.efss.nguoidung.internal.dieukhien;

import com.efss.dungchung.ThongTinNguoiDungHienTai;
import com.efss.nguoidung.DuLieuNguoiDung;
import com.efss.nguoidung.internal.dichvu.DichVuNguoiDung;
import com.efss.nguoidung.internal.dulieu.YeuCauXacThuc.*;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Bộ điều khiển REST dành cho Quản trị viên quản lý danh sách tài khoản và phân quyền RBAC.
 */
@RestController
@RequestMapping({"/api/admin/users", "/admin/users"})
@PreAuthorize("hasRole('ADMIN')")
public class BoDieuKhienQuanTriNguoiDung {
    private final DichVuNguoiDung dichVuNguoiDung;

    public BoDieuKhienQuanTriNguoiDung(DichVuNguoiDung dichVuNguoiDung) {
        this.dichVuNguoiDung = dichVuNguoiDung;
    }

    @GetMapping
    public List<DuLieuNguoiDung> layDanhSachNguoiDung() {
        return dichVuNguoiDung.layTatCa();
    }

    @PostMapping
    public DuLieuNguoiDung taoNguoiDung(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai quanTriVien,
            @Valid @RequestBody YeuCauQuanTriTaoNguoiDung yeuCau
    ) {
        return dichVuNguoiDung.quanTriTaoNguoiDung(quanTriVien.maNguoiDung(), yeuCau);
    }

    @PatchMapping("/{id}")
    public DuLieuNguoiDung capNhatNguoiDung(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai quanTriVien,
            @PathVariable("id") Long maNguoiDung,
            @Valid @RequestBody YeuCauQuanTriCapNhatNguoiDung yeuCau
    ) {
        return dichVuNguoiDung.quanTriCapNhatNguoiDung(quanTriVien.maNguoiDung(), maNguoiDung, yeuCau);
    }

    @PatchMapping("/{id}/unlock")
    public DuLieuNguoiDung moKhoaNguoiDung(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai quanTriVien,
            @PathVariable("id") Long maNguoiDung
    ) {
        return dichVuNguoiDung.quanTriMoKhoaNguoiDung(quanTriVien.maNguoiDung(), maNguoiDung);
    }
}
