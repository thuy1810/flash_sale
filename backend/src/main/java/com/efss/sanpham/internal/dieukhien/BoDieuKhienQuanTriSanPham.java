package com.efss.sanpham.internal.dieukhien;

import com.efss.dungchung.ThongTinNguoiDungHienTai;
import com.efss.sanpham.DuLieuSanPham;
import com.efss.sanpham.internal.dichvu.DichVuSanPham;
import com.efss.sanpham.internal.dulieu.YeuCauSanPham.*;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Bộ điều khiển REST dành cho Quản trị viên và Nhân viên Kinh doanh quản lý sản phẩm gốc.
 */
@RestController
@RequestMapping({"/api/admin/master-products"})
public class BoDieuKhienQuanTriSanPham {
    private final DichVuSanPham dichVuSanPham;

    public BoDieuKhienQuanTriSanPham(DichVuSanPham dichVuSanPham) {
        this.dichVuSanPham = dichVuSanPham;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public DuLieuSanPham taoSanPham(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @Valid @RequestBody YeuCauTaoSanPham yeuCau
    ) {
        return dichVuSanPham.taoSanPham(nguoiThucHien, yeuCau);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public DuLieuSanPham capNhatSanPham(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maSanPham,
            @Valid @RequestBody YeuCauCapNhatSanPham yeuCau
    ) {
        return dichVuSanPham.capNhatSanPham(nguoiThucHien, maSanPham, yeuCau);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> xoaSanPham(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maSanPham
    ) {
        dichVuSanPham.xoaMemSanPham(nguoiThucHien, maSanPham);
        return Map.of("deleted", true, "id", maSanPham);
    }
}
