package com.efss.chiendich.internal.dieukhien;

import com.efss.chiendich.DuLieuChienDich;
import com.efss.chiendich.ThongTinSanPhamChienDich;
import com.efss.chiendich.internal.dichvu.DichVuChienDich;
import com.efss.chiendich.internal.dulieu.YeuCauChienDich.*;
import com.efss.dungchung.DichVuBoDem;
import com.efss.dungchung.ThongTinNguoiDungHienTai;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * Bộ điều khiển REST phục vụ danh mục gian hàng công khai (kèm Redis Cache-Aside) và quản trị chiến dịch Flash Sale.
 */
@RestController
public class BoDieuKhienChienDich {
    private final DichVuChienDich dichVuChienDich;
    private final DichVuBoDem dichVuBoDem;

    public BoDieuKhienChienDich(DichVuChienDich dichVuChienDich, DichVuBoDem dichVuBoDem) {
        this.dichVuChienDich = dichVuChienDich;
        this.dichVuBoDem = dichVuBoDem;
    }

    // ---- Danh mục gian hàng & Chiến dịch công khai (Redis Cache-Aside kèm header X-Cache - QAS-01 / NFR-01) ----

    @GetMapping({"/api/campaigns", "/campaigns"})
    public ResponseEntity<List<DuLieuChienDich>> layDanhSachChienDich() {
        var ketQua = dichVuBoDem.layHoacTai("campaigns:all", new TypeReference<List<DuLieuChienDich>>() {},
                dichVuChienDich::layTatCaChienDich);
        return ResponseEntity.ok().header("X-Cache", ketQua.trungDem() ? "HIT" : "MISS").body(ketQua.giaTri());
    }

    @GetMapping({"/api/campaigns/{id}/items", "/campaigns/{id}/items"})
    public ResponseEntity<List<ThongTinSanPhamChienDich>> layDanhSachMucChienDich(@PathVariable("id") Long maChienDich) {
        var ketQua = dichVuBoDem.layHoacTai("campaigns:items:" + maChienDich, new TypeReference<List<ThongTinSanPhamChienDich>>() {},
                () -> dichVuChienDich.layDanhSachMucTheoChienDich(maChienDich));
        return ResponseEntity.ok().header("X-Cache", ketQua.trungDem() ? "HIT" : "MISS").body(ketQua.giaTri());
    }

    @GetMapping({"/api/products", "/products"})
    public ResponseEntity<List<ThongTinSanPhamChienDich>> laySanPhamGianHang(
            @RequestParam(name = "search", required = false) String tuKhoa,
            @RequestParam(name = "category", required = false) String danhMuc,
            @RequestParam(name = "brand", required = false) String thuongHieu,
            @RequestParam(name = "flashSale", required = false) String laFlashSale,
            @RequestParam(name = "campaignId", required = false) Long maChienDich,
            @RequestParam(name = "sort", required = false) String sapXep
    ) {
        String khoaBoDem = "products:list:" + tuKhoa + ":" + danhMuc + ":" + thuongHieu + ":" + laFlashSale + ":" + maChienDich + ":" + sapXep;
        var ketQua = dichVuBoDem.layHoacTai(khoaBoDem, new TypeReference<List<ThongTinSanPhamChienDich>>() {},
                () -> dichVuChienDich.truyVanSanPhamGianHang(tuKhoa, danhMuc, thuongHieu, laFlashSale, maChienDich, sapXep));
        return ResponseEntity.ok().header("X-Cache", ketQua.trungDem() ? "HIT" : "MISS").body(ketQua.giaTri());
    }

    @GetMapping({"/api/products/categories", "/products/categories"})
    public ResponseEntity<List<Map<String, Object>>> layDanhMucSanPham() {
        var ketQua = dichVuBoDem.layHoacTai("products:categories", new TypeReference<List<Map<String, Object>>>() {},
                dichVuChienDich::layDanhMucGianHang);
        return ResponseEntity.ok().header("X-Cache", ketQua.trungDem() ? "HIT" : "MISS").body(ketQua.giaTri());
    }

    @GetMapping({"/api/products/stats", "/products/stats"})
    public ResponseEntity<Map<String, Object>> layThongKeGianHang() {
        var ketQua = dichVuBoDem.layHoacTai("products:stats", new TypeReference<Map<String, Object>>() {},
                dichVuChienDich::layThongKeGianHang);
        return ResponseEntity.ok().header("X-Cache", ketQua.trungDem() ? "HIT" : "MISS").body(ketQua.giaTri());
    }

    @GetMapping({"/api/products/{id}", "/products/{id}"})
    public ResponseEntity<ThongTinSanPhamChienDich> layChiTietSanPham(@PathVariable("id") Long maSanPham) {
        var ketQua = dichVuBoDem.layHoacTai("products:detail:" + maSanPham, new TypeReference<ThongTinSanPhamChienDich>() {},
                () -> dichVuChienDich.timChiTietSanPhamGianHang(maSanPham));
        return ResponseEntity.ok().header("X-Cache", ketQua.trungDem() ? "HIT" : "MISS").body(ketQua.giaTri());
    }

    // ---- Các API quản trị nội bộ (Phân quyền RBAC chặt chẽ theo 5 vai trò) ----

    @GetMapping({"/api/admin/products", "/admin/products"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','SALES_SUPPORT','OPERATIONS')")
    public List<ThongTinSanPhamChienDich> quanTriLayDanhSachSanPham() {
        return dichVuChienDich.layTatCaSanPhamGianHangDangMo();
    }

    @PatchMapping({"/api/admin/products/{id}/restock", "/admin/products/{id}/restock"})
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS','MERCHANDISER')")
    public ThongTinSanPhamChienDich quanTriNhapThemKho(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maSanPham,
            @Valid @RequestBody YeuCauNhapThemKho yeuCau
    ) {
        return dichVuChienDich.nhapThemKhoTrongChienDichDangMo(nguoiThucHien.maNguoiDung(), maSanPham, yeuCau.soLuongThem());
    }

    @GetMapping({"/api/admin/campaigns", "/admin/campaigns"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','SALES_SUPPORT','OPERATIONS')")
    public List<DuLieuChienDich> quanTriLayDanhSachChienDich() {
        return dichVuChienDich.layTatCaChienDich();
    }

    @PostMapping({"/api/admin/campaigns", "/admin/campaigns"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public ResponseEntity<DuLieuChienDich> taoChienDich(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @Valid @RequestBody YeuCauTaoChienDich yeuCau
    ) {
        return ResponseEntity.status(201).body(dichVuChienDich.taoChienDich(nguoiThucHien.maNguoiDung(), yeuCau));
    }

    @PatchMapping({"/api/admin/campaigns/{id}", "/admin/campaigns/{id}"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public DuLieuChienDich capNhatChienDich(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maChienDich,
            @Valid @RequestBody YeuCauCapNhatChienDich yeuCau
    ) {
        return dichVuChienDich.capNhatChienDich(nguoiThucHien.maNguoiDung(), maChienDich, yeuCau);
    }

    @PostMapping({"/api/admin/campaigns/{id}/extend", "/admin/campaigns/{id}/extend"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public DuLieuChienDich giaHanChienDich(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maChienDich,
            @Valid @RequestBody YeuCauGiaHanChienDich yeuCau
    ) {
        return dichVuChienDich.giaHanChienDich(nguoiThucHien.maNguoiDung(), maChienDich, yeuCau);
    }

    @PostMapping({"/api/admin/campaigns/{id}/emergency-cancel", "/admin/campaigns/{id}/emergency-cancel"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public DuLieuChienDich huyKhanCapChienDich(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maChienDich,
            @RequestBody(required = false) YeuCauHuyChienDich yeuCau
    ) {
        return dichVuChienDich.huyKhanCapChienDich(nguoiThucHien.maNguoiDung(), maChienDich, yeuCau);
    }

    @PostMapping({"/api/admin/campaigns/{id}/items", "/admin/campaigns/{id}/items"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public ResponseEntity<ThongTinSanPhamChienDich> themMucChienDich(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maChienDich,
            @Valid @RequestBody YeuCauThemMucChienDich yeuCau
    ) {
        return ResponseEntity.status(201).body(dichVuChienDich.themMucChienDich(nguoiThucHien.maNguoiDung(), maChienDich, yeuCau));
    }

    @PostMapping({"/api/admin/campaigns/{id}/items/by-category", "/admin/campaigns/{id}/items/by-category"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public Map<String, Object> themMucTheoDanhMuc(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maChienDich,
            @Valid @RequestBody YeuCauThemTheoDanhMuc yeuCau
    ) {
        return dichVuChienDich.themMucTheoDanhMuc(nguoiThucHien.maNguoiDung(), maChienDich, yeuCau);
    }

    @PostMapping({"/api/admin/campaigns/{id}/items/import-excel", "/admin/campaigns/{id}/items/import-excel"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER')")
    public Map<String, Object> nhapMucTuExcel(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maChienDich,
            @RequestParam("file") MultipartFile tepExcel
    ) {
        return dichVuChienDich.nhapMucTuExcel(nguoiThucHien.maNguoiDung(), maChienDich, tepExcel);
    }

    @PatchMapping({"/api/admin/campaigns/{id}/items/{itemId}", "/admin/campaigns/{id}/items/{itemId}"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','OPERATIONS')")
    public ThongTinSanPhamChienDich capNhatMucChienDich(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiThucHien,
            @PathVariable("id") Long maChienDich,
            @PathVariable("itemId") Long maMucChienDich,
            @Valid @RequestBody YeuCauCapNhatMucChienDich yeuCau
    ) {
        return dichVuChienDich.capNhatMucChienDich(nguoiThucHien.maNguoiDung(), maChienDich, maMucChienDich, yeuCau);
    }
}
