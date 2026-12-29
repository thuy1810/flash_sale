package com.efss.sanpham.internal.dichvu;

import com.efss.dungchung.DichVuBoDem;
import com.efss.dungchung.DichVuNhatKyKiemToan;
import com.efss.dungchung.NgoaiLeEfss;
import com.efss.dungchung.ThongTinNguoiDungHienTai;
import com.efss.dungchung.VaiTro;
import com.efss.sanpham.CongGiaoTiepSanPham;
import com.efss.sanpham.DuLieuSanPham;
import com.efss.sanpham.internal.dulieu.YeuCauSanPham.*;
import com.efss.sanpham.internal.kholuutru.KhoLuuTruSanPham;
import com.efss.sanpham.internal.mohinh.ThucTheSanPham;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Dịch vụ nghiệp vụ quản lý danh mục sản phẩm gốc, giá sàn an toàn và tồn kho tổng.
 */
@Service
public class DichVuSanPham implements CongGiaoTiepSanPham {
    private final KhoLuuTruSanPham khoLuuTru;
    private final DichVuNhatKyKiemToan dichVuNhatKyKiemToan;
    private final DichVuBoDem dichVuBoDem;
    private final ObjectMapper boChuyenDoiJson;

    public DichVuSanPham(
            KhoLuuTruSanPham khoLuuTru,
            DichVuNhatKyKiemToan dichVuNhatKyKiemToan,
            DichVuBoDem dichVuBoDem,
            ObjectMapper boChuyenDoiJson
    ) {
        this.khoLuuTru = khoLuuTru;
        this.dichVuNhatKyKiemToan = dichVuNhatKyKiemToan;
        this.dichVuBoDem = dichVuBoDem;
        this.boChuyenDoiJson = boChuyenDoiJson;
    }

    /** Tạo sản phẩm gốc mới trong hệ thống và kiểm tra ràng buộc giá sàn an toàn. */
    @Transactional
    public DuLieuSanPham taoSanPham(ThongTinNguoiDungHienTai nguoiThucHien, YeuCauTaoSanPham yeuCau) {
        BigDecimal giaGoc = yeuCau.giaGoc() != null ? yeuCau.giaGoc() : yeuCau.giaBan();
        if (giaGoc == null || giaGoc.compareTo(BigDecimal.valueOf(1000)) < 0) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Giá gốc sản phẩm phải tối thiểu 1.000đ");
        }
        BigDecimal giaSan = yeuCau.giaSanAnToan() != null
                ? yeuCau.giaSanAnToan()
                : giaGoc.multiply(new BigDecimal("0.50")).setScale(0, RoundingMode.HALF_UP);
        if (giaSan.compareTo(BigDecimal.ZERO) < 0 || giaSan.compareTo(giaGoc) > 0) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Giá sàn an toàn phải nằm trong khoảng [0, giá gốc]");
        }
        if (yeuCau.giaSanAnToan() != null && nguoiThucHien.vaiTro() != VaiTro.ADMIN) {
            throw NgoaiLeEfss.khongCoQuyen("Chỉ Quản trị viên (ADMIN) mới được cài đặt giá sàn an toàn chống bán lỗ");
        }

        String maSku = (yeuCau.maSku() != null && !yeuCau.maSku().isBlank())
                ? yeuCau.maSku().trim().toUpperCase()
                : "SKU-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (khoLuuTru.findByMaSkuIgnoreCase(maSku).isPresent()) {
            throw NgoaiLeEfss.xungDot("Mã SKU " + maSku + " đã tồn tại");
        }

        ThucTheSanPham thucThe = new ThucTheSanPham();
        thucThe.datMaSku(maSku);
        thucThe.datTenSanPham(yeuCau.tenSanPham().trim());
        thucThe.datMaDanhMuc(yeuCau.danhMuc().trim());
        thucThe.datThuongHieu(yeuCau.thuongHieu().trim());
        thucThe.datMaNhaCungCap(yeuCau.maNhaCungCap() != null && !yeuCau.maNhaCungCap().isBlank()
                ? yeuCau.maNhaCungCap().trim().toUpperCase() : "SUP-" + yeuCau.thuongHieu().trim().toUpperCase());
        thucThe.datTenNhaCungCap(yeuCau.tenNhaCungCap() != null && !yeuCau.tenNhaCungCap().isBlank()
                ? yeuCau.tenNhaCungCap().trim() : yeuCau.thuongHieu().trim() + " Vietnam Official");
        thucThe.datGiaGoc(giaGoc);
        thucThe.datGiaSanAnToan(giaSan);
        thucThe.datTonKhoGoc(yeuCau.tongTonKho());
        thucThe.datDuongDanAnh(yeuCau.duongDanAnh() != null && !yeuCau.duongDanAnh().isBlank()
                ? yeuCau.duongDanAnh().trim() : "/images/products/phone-iphone.jpg");
        thucThe.datMoTa(yeuCau.moTa() != null ? yeuCau.moTa().trim() : "Sản phẩm chính hãng tại EFSS.");
        thucThe.datChuoiThongSoJson(chuyenThongSoSangJson(yeuCau.thongSoKyThuat()));
        thucThe.datNhanHienThi(yeuCau.nhanHienThi() != null && !yeuCau.nhanHienThi().isBlank()
                ? yeuCau.nhanHienThi().trim() : "MỚI");
        thucThe.datDangKinhDoanh(true);
        thucThe.datThoiDiemTao(Instant.now());
        thucThe.datThoiDiemCapNhat(Instant.now());

        ThucTheSanPham daLuu = khoLuuTru.save(thucThe);
        dichVuBoDem.xoaTheoTienTo("products:");
        dichVuNhatKyKiemToan.ghiNhatKy(
                nguoiThucHien.maNguoiDung(), null, "ADMIN_CREATE_PRODUCT", "Product", String.valueOf(daLuu.layMaSanPham()),
                null, Map.of(
                        "sku", daLuu.layMaSku(),
                        "name", daLuu.layTenSanPham(),
                        "originalPrice", daLuu.layGiaGoc(),
                        "masterStock", daLuu.layTonKhoGoc()
                ),
                "Thêm sản phẩm mới " + daLuu.layTenSanPham()
        );
        return chuyenSangDto(daLuu);
    }

    /** Cập nhật thông tin sản phẩm gốc (riêng giá sàn an toàn chỉ ADMIN được chỉnh sửa). */
    @Transactional
    public DuLieuSanPham capNhatSanPham(ThongTinNguoiDungHienTai nguoiThucHien, Long maSanPham, YeuCauCapNhatSanPham yeuCau) {
        ThucTheSanPham thucThe = khoLuuTru.findById(maSanPham)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy sản phẩm #" + maSanPham));
        if (yeuCau.giaSanAnToan() != null && nguoiThucHien.vaiTro() != VaiTro.ADMIN) {
            throw NgoaiLeEfss.khongCoQuyen("Chỉ Quản trị viên (ADMIN) mới được thay đổi mức giá sàn an toàn");
        }

        Map<String, Object> duLieuCu = Map.of(
                "name", thucThe.layTenSanPham(),
                "originalPrice", thucThe.layGiaGoc(),
                "safetyFloorPrice", thucThe.layGiaSanAnToan(),
                "isActive", thucThe.dangKinhDoanh()
        );

        if (yeuCau.tenSanPham() != null && !yeuCau.tenSanPham().isBlank()) thucThe.datTenSanPham(yeuCau.tenSanPham().trim());
        if (yeuCau.danhMuc() != null && !yeuCau.danhMuc().isBlank()) thucThe.datMaDanhMuc(yeuCau.danhMuc().trim());
        if (yeuCau.thuongHieu() != null && !yeuCau.thuongHieu().isBlank()) thucThe.datThuongHieu(yeuCau.thuongHieu().trim());
        if (yeuCau.maNhaCungCap() != null && !yeuCau.maNhaCungCap().isBlank()) {
            thucThe.datMaNhaCungCap(yeuCau.maNhaCungCap().trim().toUpperCase());
        }
        if (yeuCau.tenNhaCungCap() != null && !yeuCau.tenNhaCungCap().isBlank()) {
            thucThe.datTenNhaCungCap(yeuCau.tenNhaCungCap().trim());
        }
        if (yeuCau.giaGoc() != null) thucThe.datGiaGoc(yeuCau.giaGoc());
        if (yeuCau.giaSanAnToan() != null) thucThe.datGiaSanAnToan(yeuCau.giaSanAnToan());
        if (thucThe.layGiaSanAnToan().compareTo(thucThe.layGiaGoc()) > 0) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Giá sàn an toàn không được lớn hơn giá gốc");
        }
        if (yeuCau.duongDanAnh() != null && !yeuCau.duongDanAnh().isBlank()) {
            thucThe.datDuongDanAnh(yeuCau.duongDanAnh().trim());
        }
        if (yeuCau.moTa() != null) thucThe.datMoTa(yeuCau.moTa());
        if (yeuCau.thongSoKyThuat() != null) thucThe.datChuoiThongSoJson(chuyenThongSoSangJson(yeuCau.thongSoKyThuat()));
        if (yeuCau.nhanHienThi() != null) thucThe.datNhanHienThi(yeuCau.nhanHienThi());
        if (yeuCau.dangKinhDoanh() != null) thucThe.datDangKinhDoanh(yeuCau.dangKinhDoanh());
        thucThe.datThoiDiemCapNhat(Instant.now());

        ThucTheSanPham daLuu = khoLuuTru.save(thucThe);
        dichVuBoDem.xoaTheoTienTo("products:");
        Map<String, Object> duLieuMoi = Map.of(
                "name", daLuu.layTenSanPham(),
                "originalPrice", daLuu.layGiaGoc(),
                "safetyFloorPrice", daLuu.layGiaSanAnToan(),
                "isActive", daLuu.dangKinhDoanh()
        );
        dichVuNhatKyKiemToan.ghiNhatKy(
                nguoiThucHien.maNguoiDung(), null, "ADMIN_UPDATE_PRODUCT", "Product", String.valueOf(daLuu.layMaSanPham()),
                duLieuCu, duLieuMoi, "Cập nhật thông tin sản phẩm #" + daLuu.layMaSanPham()
        );
        return chuyenSangDto(daLuu);
    }

    /** Xóa mềm (ngừng kinh doanh) một sản phẩm gốc. */
    @Transactional
    public void xoaMemSanPham(ThongTinNguoiDungHienTai nguoiThucHien, Long maSanPham) {
        ThucTheSanPham thucThe = khoLuuTru.findById(maSanPham)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy sản phẩm #" + maSanPham));
        thucThe.datDangKinhDoanh(false);
        thucThe.datThoiDiemCapNhat(Instant.now());
        khoLuuTru.save(thucThe);
        dichVuBoDem.xoaTheoTienTo("products:");
        dichVuNhatKyKiemToan.ghiNhatKy(
                nguoiThucHien.maNguoiDung(), null, "ADMIN_DELETE_PRODUCT", "Product", String.valueOf(maSanPham),
                Map.of("isActive", true), Map.of("isActive", false), "Ngừng kinh doanh sản phẩm #" + maSanPham
        );
    }

    // ---- CongGiaoTiepSanPham (Cổng giao tiếp công khai của mô-đun) ----

    @Override
    public Optional<DuLieuSanPham> timTheoMa(Long maSanPham) {
        return khoLuuTru.findById(maSanPham).map(this::chuyenSangDto);
    }

    @Override
    public Optional<DuLieuSanPham> timTheoMaSku(String maSku) {
        return khoLuuTru.findByMaSkuIgnoreCase(maSku).map(this::chuyenSangDto);
    }

    @Override
    public List<DuLieuSanPham> layTatCa() {
        return khoLuuTru.findAll(Sort.by(Sort.Direction.ASC, "maSanPham"))
                .stream().filter(ThucTheSanPham::dangKinhDoanh).map(this::chuyenSangDto).toList();
    }

    @Override
    public List<DuLieuSanPham> timTheoDanhMuc(String danhMuc) {
        return khoLuuTru.findByMaDanhMucIgnoreCaseAndDangKinhDoanhTrue(danhMuc)
                .stream().map(this::chuyenSangDto).toList();
    }

    @Override
    public Map<Long, DuLieuSanPham> layTatCaDangBanDo() {
        return khoLuuTru.findAll().stream()
                .map(this::chuyenSangDto)
                .collect(Collectors.toMap(DuLieuSanPham::maSanPham, Function.identity()));
    }

    @Override
    public long demSoSanPham() {
        return khoLuuTru.count();
    }

    @Override
    @Transactional
    public DuLieuSanPham dieuChinhTonKhoGoc(Long maQuanTriVien, Long maSanPham, int soLuongThayDoi) {
        ThucTheSanPham thucThe = khoLuuTru.timTheoMaDeCapNhat(maSanPham)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy sản phẩm #" + maSanPham));
        int tonKhoCu = thucThe.layTonKhoGoc();
        int tonKhoMoi = tonKhoCu + soLuongThayDoi;
        if (tonKhoMoi < 0) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Tồn kho tổng không đủ để điều chỉnh");
        }
        thucThe.datTonKhoGoc(tonKhoMoi);
        thucThe.datThoiDiemCapNhat(Instant.now());
        ThucTheSanPham daLuu = khoLuuTru.save(thucThe);
        dichVuBoDem.xoaTheoTienTo("products:");
        dichVuNhatKyKiemToan.ghiNhatKy(
                maQuanTriVien, null, "ADMIN_RESTOCK_MASTER", "Product", String.valueOf(maSanPham),
                Map.of("masterStock", tonKhoCu), Map.of("masterStock", tonKhoMoi),
                "Điều chỉnh tồn kho gốc +" + soLuongThayDoi + " cho " + daLuu.layTenSanPham()
        );
        return chuyenSangDto(daLuu);
    }

    @Override
    @Transactional
    public DuLieuSanPham damBaoSanPhamMau(
            String maSku, String tenSanPham, String danhMuc, String thuongHieu,
            String maNhaCungCap, String tenNhaCungCap,
            BigDecimal giaGoc, BigDecimal giaSanAnToan, int tonKhoGoc,
            String duongDanAnh, String moTa, Map<String, String> thongSoKyThuat,
            BigDecimal diemDanhGia, int soLuotDanhGia, String nhanHienThi
    ) {
        return khoLuuTru.findByMaSkuIgnoreCase(maSku)
                .map(this::chuyenSangDto)
                .orElseGet(() -> {
                    ThucTheSanPham thucThe = new ThucTheSanPham();
                    thucThe.datMaSku(maSku);
                    thucThe.datTenSanPham(tenSanPham);
                    thucThe.datMaDanhMuc(danhMuc);
                    thucThe.datThuongHieu(thuongHieu);
                    thucThe.datMaNhaCungCap(maNhaCungCap);
                    thucThe.datTenNhaCungCap(tenNhaCungCap);
                    thucThe.datGiaGoc(giaGoc);
                    thucThe.datGiaSanAnToan(giaSanAnToan);
                    thucThe.datTonKhoGoc(tonKhoGoc);
                    thucThe.datDuongDanAnh(duongDanAnh);
                    thucThe.datMoTa(moTa);
                    thucThe.datChuoiThongSoJson(chuyenThongSoSangJson(thongSoKyThuat));
                    thucThe.datDiemDanhGia(diemDanhGia);
                    thucThe.datSoLuotDanhGia(soLuotDanhGia);
                    thucThe.datNhanHienThi(nhanHienThi);
                    thucThe.datDangKinhDoanh(true);
                    thucThe.datThoiDiemTao(Instant.now());
                    thucThe.datThoiDiemCapNhat(Instant.now());
                    return chuyenSangDto(khoLuuTru.save(thucThe));
                });
    }

    private DuLieuSanPham chuyenSangDto(ThucTheSanPham thucThe) {
        return new DuLieuSanPham(
                thucThe.layMaSanPham(),
                thucThe.layMaSku(),
                thucThe.layTenSanPham(),
                thucThe.layMaDanhMuc(),
                thucThe.layThuongHieu(),
                thucThe.layMaNhaCungCap(),
                thucThe.layTenNhaCungCap(),
                thucThe.layGiaGoc(),
                thucThe.layGiaSanAnToan(),
                thucThe.layTonKhoGoc(),
                thucThe.layDuongDanAnh(),
                thucThe.layMoTa(),
                giaiMaThongSoTuJson(thucThe.layChuoiThongSoJson()),
                thucThe.layDiemDanhGia(),
                thucThe.laySoLuotDanhGia(),
                thucThe.layNhanHienThi(),
                thucThe.dangKinhDoanh(),
                thucThe.layThoiDiemTao(),
                thucThe.layThoiDiemCapNhat()
        );
    }

    private String chuyenThongSoSangJson(Map<String, String> thongSo) {
        if (thongSo == null) return null;
        try {
            return boChuyenDoiJson.writeValueAsString(thongSo);
        } catch (Exception ngoaiLe) {
            return null;
        }
    }

    private Map<String, String> giaiMaThongSoTuJson(String chuoiJson) {
        if (chuoiJson == null || chuoiJson.isBlank()) return Map.of();
        try {
            return boChuyenDoiJson.readValue(chuoiJson, new TypeReference<>() {});
        } catch (Exception ngoaiLe) {
            return Map.of();
        }
    }
}
