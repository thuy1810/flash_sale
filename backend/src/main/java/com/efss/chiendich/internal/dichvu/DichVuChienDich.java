package com.efss.chiendich.internal.dichvu;

import com.efss.chiendich.CongGiaoTiepChienDich;
import com.efss.chiendich.DuLieuChienDich;
import com.efss.chiendich.ThongTinSanPhamChienDich;
import com.efss.chiendich.internal.dulieu.YeuCauChienDich.*;
import com.efss.chiendich.internal.kholuutru.KhoLuuTruChienDichFlashSale;
import com.efss.chiendich.internal.kholuutru.KhoLuuTruMucChienDich;
import com.efss.chiendich.internal.mohinh.ThucTheChienDichFlashSale;
import com.efss.chiendich.internal.mohinh.ThucTheMucChienDich;
import com.efss.dungchung.DichVuBoDem;
import com.efss.dungchung.DichVuKhoaPhanTan;
import com.efss.dungchung.DichVuNhatKyKiemToan;
import com.efss.dungchung.DichVuOutbox;
import com.efss.dungchung.NgoaiLeEfss;
import com.efss.sanpham.CongGiaoTiepSanPham;
import com.efss.sanpham.DuLieuSanPham;
import com.efss.tonkho.CongGiaoTiepTonKho;
import com.efss.tonkho.DuLieuTonKho;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Dịch vụ nghiệp vụ quản lý chiến dịch Flash Sale, mặt hàng khuyến mãi và vòng đời tự động theo giờ máy chủ.
 */
@Service
public class DichVuChienDich implements CongGiaoTiepChienDich {
    private static final Logger nhatKy = LoggerFactory.getLogger(DichVuChienDich.class);

    private final KhoLuuTruChienDichFlashSale khoChienDich;
    private final KhoLuuTruMucChienDich khoMucChienDich;
    private final CongGiaoTiepSanPham congSanPham;
    private final CongGiaoTiepTonKho congTonKho;
    private final DichVuNhatKyKiemToan dichVuNhatKyKiemToan;
    private final DichVuOutbox dichVuOutbox;
    private final DichVuBoDem dichVuBoDem;
    private final DichVuKhoaPhanTan dichVuKhoaPhanTan;

    public DichVuChienDich(
            KhoLuuTruChienDichFlashSale khoChienDich,
            KhoLuuTruMucChienDich khoMucChienDich,
            CongGiaoTiepSanPham congSanPham,
            CongGiaoTiepTonKho congTonKho,
            DichVuNhatKyKiemToan dichVuNhatKyKiemToan,
            DichVuOutbox dichVuOutbox,
            DichVuBoDem dichVuBoDem,
            DichVuKhoaPhanTan dichVuKhoaPhanTan
    ) {
        this.khoChienDich = khoChienDich;
        this.khoMucChienDich = khoMucChienDich;
        this.congSanPham = congSanPham;
        this.congTonKho = congTonKho;
        this.dichVuNhatKyKiemToan = dichVuNhatKyKiemToan;
        this.dichVuOutbox = dichVuOutbox;
        this.dichVuBoDem = dichVuBoDem;
        this.dichVuKhoaPhanTan = dichVuKhoaPhanTan;
    }

    /**
     * BR-01 & NFR-24: Tạo chiến dịch mới và kiểm tra thời điểm bắt đầu/kết thúc theo giờ máy chủ.
     */
    @Transactional
    public DuLieuChienDich taoChienDich(Long maNguoiThucHien, YeuCauTaoChienDich yeuCau) {
        Instant hienTai = Instant.now();
        if (yeuCau.batDauLuc().isBefore(hienTai.minusSeconds(60))) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("BR_01_INVALID_TIME",
                    "Không thể tạo chiến dịch với thời điểm bắt đầu trong quá khứ.");
        }
        if (!yeuCau.ketThucLuc().isAfter(yeuCau.batDauLuc())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("BR_01_INVALID_TIME",
                    "Thời điểm kết thúc phải lớn hơn thời điểm bắt đầu.");
        }

        String duongDanTinh = (yeuCau.duongDanTinh() != null && !yeuCau.duongDanTinh().isBlank())
                ? yeuCau.duongDanTinh().trim().toLowerCase().replaceAll("[^a-z0-9-]+", "-")
                : "flash-sale-" + hienTai.toEpochMilli();
        if (khoChienDich.findByDuongDanTinh(duongDanTinh).isPresent()) {
            throw NgoaiLeEfss.xungDot("Đường dẫn (slug) chiến dịch '" + duongDanTinh + "' đã tồn tại.");
        }

        ThucTheChienDichFlashSale chienDich = new ThucTheChienDichFlashSale();
        chienDich.datTenChienDich(yeuCau.tenChienDich().trim());
        chienDich.datDuongDanTinh(duongDanTinh);
        chienDich.datBatDauLuc(yeuCau.batDauLuc());
        chienDich.datKetThucLuc(yeuCau.ketThucLuc());
        chienDich.datTrangThai(yeuCau.batDauLuc().isAfter(hienTai) ? "UPCOMING" : "ACTIVE");
        chienDich.datChoPhepKetHopUuDai(Boolean.TRUE.equals(yeuCau.choPhepKetHopUuDai()));
        chienDich.datAnhBiaMayTinh(yeuCau.anhBiaMayTinh() != null ? yeuCau.anhBiaMayTinh() : "/images/hero-banner-1.jpg");
        chienDich.datAnhBiaDiDong(yeuCau.anhBiaDiDong() != null ? yeuCau.anhBiaDiDong() : "/images/hero-banner-1.jpg");
        chienDich.datNguoiTao(maNguoiThucHien);
        chienDich.datThoiDiemTao(hienTai);
        chienDich.datThoiDiemCapNhat(hienTai);
        ThucTheChienDichFlashSale daLuu = khoChienDich.save(chienDich);

        dichVuNhatKyKiemToan.ghiNhatKy(maNguoiThucHien, daLuu.layMaChienDich(), "CAMPAIGN_CREATE", "Campaign", String.valueOf(daLuu.layMaChienDich()),
                null, Map.of("name", daLuu.layTenChienDich(), "startAt", daLuu.layBatDauLuc(), "endAt", daLuu.layKetThucLuc(), "status", daLuu.layTrangThai()),
                "Tạo chiến dịch Flash Sale '" + daLuu.layTenChienDich() + "'");
        phatSuKienCapNhatChienDich(daLuu);
        return sangDuLieuChienDich(daLuu);
    }

    /**
     * Cập nhật thông tin cấu hình của chiến dịch đang chờ hoặc đang diễn ra.
     */
    @Transactional
    public DuLieuChienDich capNhatChienDich(Long maNguoiThucHien, Long maChienDich, YeuCauCapNhatChienDich yeuCau) {
        ThucTheChienDichFlashSale chienDich = khoChienDich.findById(maChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy chiến dịch #" + maChienDich));
        if ("ENDED".equals(chienDich.layTrangThai()) || "CANCELLED".equals(chienDich.layTrangThai())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Không thể chỉnh sửa chiến dịch ở trạng thái " + chienDich.layTrangThai());
        }
        Map<String, Object> duLieuCu = Map.of(
                "name", chienDich.layTenChienDich(),
                "startAt", chienDich.layBatDauLuc(),
                "endAt", chienDich.layKetThucLuc()
        );

        if (yeuCau.tenChienDich() != null && !yeuCau.tenChienDich().isBlank()) {
            chienDich.datTenChienDich(yeuCau.tenChienDich().trim());
        }
        if (yeuCau.batDauLuc() != null) chienDich.datBatDauLuc(yeuCau.batDauLuc());
        if (yeuCau.ketThucLuc() != null) chienDich.datKetThucLuc(yeuCau.ketThucLuc());
        if (!chienDich.layKetThucLuc().isAfter(chienDich.layBatDauLuc())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("BR_01_INVALID_TIME", "Thời điểm kết thúc phải lớn hơn thời điểm bắt đầu.");
        }
        if (yeuCau.choPhepKetHopUuDai() != null) chienDich.datChoPhepKetHopUuDai(yeuCau.choPhepKetHopUuDai());
        if (yeuCau.anhBiaMayTinh() != null) chienDich.datAnhBiaMayTinh(yeuCau.anhBiaMayTinh());
        if (yeuCau.anhBiaDiDong() != null) chienDich.datAnhBiaDiDong(yeuCau.anhBiaDiDong());
        chienDich.datThoiDiemCapNhat(Instant.now());

        ThucTheChienDichFlashSale daLuu = khoChienDich.save(chienDich);
        dichVuNhatKyKiemToan.ghiNhatKy(maNguoiThucHien, daLuu.layMaChienDich(), "CAMPAIGN_UPDATE", "Campaign", String.valueOf(daLuu.layMaChienDich()),
                duLieuCu, Map.of("name", daLuu.layTenChienDich(), "startAt", daLuu.layBatDauLuc(), "endAt", daLuu.layKetThucLuc()),
                "Cập nhật thông tin chiến dịch #" + daLuu.layMaChienDich());
        phatSuKienCapNhatChienDich(daLuu);
        return sangDuLieuChienDich(daLuu);
    }

    /**
     * Bảng 3.5: Gia hạn thời gian kết thúc của chiến dịch Flash Sale.
     */
    @Transactional
    public DuLieuChienDich giaHanChienDich(Long maNguoiThucHien, Long maChienDich, YeuCauGiaHanChienDich yeuCau) {
        ThucTheChienDichFlashSale chienDich = khoChienDich.findById(maChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy chiến dịch #" + maChienDich));
        if ("CANCELLED".equals(chienDich.layTrangThai())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Không thể gia hạn chiến dịch đã bị hủy.");
        }
        if (!yeuCau.ketThucMoiLuc().isAfter(chienDich.layKetThucLuc()) || !yeuCau.ketThucMoiLuc().isAfter(Instant.now())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Thời điểm kết thúc mới phải lớn hơn thời điểm kết thúc hiện tại và lớn hơn giờ máy chủ.");
        }
        Instant ketThucCu = chienDich.layKetThucLuc();
        chienDich.datKetThucLuc(yeuCau.ketThucMoiLuc());
        if ("ENDED".equals(chienDich.layTrangThai())) {
            chienDich.datTrangThai("ACTIVE");
        }
        chienDich.datThoiDiemCapNhat(Instant.now());
        ThucTheChienDichFlashSale daLuu = khoChienDich.save(chienDich);
        dichVuNhatKyKiemToan.ghiNhatKy(maNguoiThucHien, daLuu.layMaChienDich(), "CAMPAIGN_EXTEND", "Campaign", String.valueOf(daLuu.layMaChienDich()),
                Map.of("endAt", ketThucCu), Map.of("endAt", daLuu.layKetThucLuc()),
                "Gia hạn chiến dịch: " + (yeuCau.lyDo() != null ? yeuCau.lyDo() : "Mở rộng khung giờ Flash Sale"));
        phatSuKienCapNhatChienDich(daLuu);
        return sangDuLieuChienDich(daLuu);
    }

    /**
     * Bảng 3.5: Hủy khẩn cấp chiến dịch Flash Sale.
     */
    @Transactional
    public DuLieuChienDich huyKhanCapChienDich(Long maNguoiThucHien, Long maChienDich, YeuCauHuyChienDich yeuCau) {
        ThucTheChienDichFlashSale chienDich = khoChienDich.findById(maChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy chiến dịch #" + maChienDich));
        String trangThaiCu = chienDich.layTrangThai();
        chienDich.datTrangThai("CANCELLED");
        chienDich.datThoiDiemCapNhat(Instant.now());
        ThucTheChienDichFlashSale daLuu = khoChienDich.save(chienDich);
        dichVuNhatKyKiemToan.ghiNhatKy(maNguoiThucHien, daLuu.layMaChienDich(), "CAMPAIGN_EMERGENCY_CANCEL", "Campaign", String.valueOf(daLuu.layMaChienDich()),
                Map.of("status", trangThaiCu), Map.of("status", "CANCELLED"),
                "Hủy khẩn cấp chiến dịch: " + (yeuCau != null && yeuCau.lyDo() != null ? yeuCau.lyDo() : "Yêu cầu vận hành"));
        phatSuKienCapNhatChienDich(daLuu);
        return sangDuLieuChienDich(daLuu);
    }

    /**
     * Thêm một sản phẩm vào chiến dịch kèm kiểm tra đầy đủ BR-02, BR-03, BR-05 và giá sàn an toàn.
     */
    @Transactional
    public ThongTinSanPhamChienDich themMucChienDich(Long maNguoiThucHien, Long maChienDich, YeuCauThemMucChienDich yeuCau) {
        ThucTheChienDichFlashSale chienDich = khoChienDich.findById(maChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy chiến dịch #" + maChienDich));
        DuLieuSanPham sanPham = congSanPham.timTheoMa(yeuCau.maSanPham())
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy sản phẩm #" + yeuCau.maSanPham()));

        kiemTraGiaVaTonKhoMuc(sanPham, yeuCau.giaKhuyenMai(), yeuCau.soLuongPhanBo(), yeuCau.gioiHanMoiNguoi());

        if (khoMucChienDich.findByMaChienDichAndMaSanPham(maChienDich, yeuCau.maSanPham()).isPresent()) {
            throw NgoaiLeEfss.xungDot("Sản phẩm '" + sanPham.tenSanPham() + "' đã có trong chiến dịch này.");
        }

        ThucTheMucChienDich muc = new ThucTheMucChienDich();
        muc.datMaChienDich(maChienDich);
        muc.datMaSanPham(sanPham.maSanPham());
        muc.datMaSku(sanPham.maSku());
        muc.datGiaGoc(sanPham.giaGoc());
        muc.datGiaSan(sanPham.giaSanAnToan());
        muc.datLoaiGiamGia("FIXED_PRICE");
        muc.datGiaTriGiam(sanPham.giaGoc().subtract(yeuCau.giaKhuyenMai()));
        muc.datGiaKhuyenMai(yeuCau.giaKhuyenMai());
        muc.datGioiHanMoiNguoi(yeuCau.gioiHanMoiNguoi());
        muc.datThoiDiemTao(Instant.now());
        muc.datThoiDiemCapNhat(Instant.now());
        ThucTheMucChienDich daLuu = khoMucChienDich.save(muc);

        DuLieuTonKho tonKho = congTonKho.khoiTaoTonKho(daLuu.layMaMucChienDich(), yeuCau.soLuongPhanBo(), 0);
        dichVuNhatKyKiemToan.ghiNhatKy(maNguoiThucHien, maChienDich, "CAMPAIGN_ADD_ITEM", "CampaignItem", String.valueOf(daLuu.layMaMucChienDich()),
                null, Map.of("productId", sanPham.maSanPham(), "salePrice", daLuu.layGiaKhuyenMai(), "allocatedQty", yeuCau.soLuongPhanBo(), "maxQtyPerUser", yeuCau.gioiHanMoiNguoi()),
                "Thêm sản phẩm '" + sanPham.tenSanPham() + "' vào chiến dịch '" + chienDich.layTenChienDich() + "'");
        phatSuKienCapNhatChienDich(chienDich);
        return sangThongTinSanPhamChienDich(chienDich, daLuu, sanPham, tonKho);
    }

    /**
     * Bảng 3.5: Thêm hàng loạt sản phẩm theo danh mục vào chiến dịch.
     */
    @Transactional
    public Map<String, Object> themMucTheoDanhMuc(Long maNguoiThucHien, Long maChienDich, YeuCauThemTheoDanhMuc yeuCau) {
        khoChienDich.findById(maChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy chiến dịch #" + maChienDich));
        List<DuLieuSanPham> danhSachSanPham = congSanPham.timTheoDanhMuc(yeuCau.danhMuc());
        if (danhSachSanPham.isEmpty()) {
            throw NgoaiLeEfss.khongTimThay("Không có sản phẩm nào trong danh mục '" + yeuCau.danhMuc() + "'");
        }
        int soLuongDaThem = 0;
        List<String> danhSachBoQua = new ArrayList<>();
        BigDecimal heSoGia = BigDecimal.ONE.subtract(
                BigDecimal.valueOf(yeuCau.phanTramGiamGia()).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP)
        );

        for (DuLieuSanPham sanPham : danhSachSanPham) {
            if (khoMucChienDich.findByMaChienDichAndMaSanPham(maChienDich, sanPham.maSanPham()).isPresent()) {
                danhSachBoQua.add(sanPham.maSku() + " (đã tồn tại)");
                continue;
            }
            BigDecimal giaKhuyenMai = sanPham.giaGoc().multiply(heSoGia).setScale(0, RoundingMode.HALF_UP);
            if (giaKhuyenMai.compareTo(sanPham.giaSanAnToan()) < 0) {
                giaKhuyenMai = sanPham.giaSanAnToan();
            }
            if (giaKhuyenMai.compareTo(sanPham.giaGoc()) >= 0 || yeuCau.soLuongPhanBo() > sanPham.tonKhoGoc()) {
                danhSachBoQua.add(sanPham.maSku() + " (vi phạm giá sàn/tồn kho)");
                continue;
            }
            themMucChienDich(maNguoiThucHien, maChienDich,
                    new YeuCauThemMucChienDich(sanPham.maSanPham(), giaKhuyenMai, yeuCau.soLuongPhanBo(), yeuCau.gioiHanMoiNguoi()));
            soLuongDaThem++;
        }
        return Map.of("campaignId", maChienDich, "addedCount", soLuongDaThem, "skipped", danhSachBoQua);
    }

    /**
     * Bảng 3.5: Nhập danh sách sản phẩm vào chiến dịch từ tệp Excel (.xlsx).
     * Định dạng cột kỳ vọng: sku_code | sale_price | allocated_qty | max_qty_per_user
     */
    @Transactional
    public Map<String, Object> nhapMucTuExcel(Long maNguoiThucHien, Long maChienDich, MultipartFile tepExcel) {
        khoChienDich.findById(maChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy chiến dịch #" + maChienDich));
        int soLuongDaNhap = 0;
        List<String> danhSachLoi = new ArrayList<>();

        try (Workbook soTinh = new XSSFWorkbook(tepExcel.getInputStream())) {
            Sheet trangTinh = soTinh.getSheetAt(0);
            DataFormatter boDinhDang = new DataFormatter();
            for (int dong = 1; dong <= trangTinh.getLastRowNum(); dong++) {
                Row hang = trangTinh.getRow(dong);
                if (hang == null) continue;
                String maSku = boDinhDang.formatCellValue(hang.getCell(0)).trim();
                if (maSku.isBlank()) continue;
                try {
                    BigDecimal giaKhuyenMai = new BigDecimal(boDinhDang.formatCellValue(hang.getCell(1)).trim().replace(",", ""));
                    int soLuongPhanBo = Integer.parseInt(boDinhDang.formatCellValue(hang.getCell(2)).trim());
                    int gioiHanMoiNguoi = Integer.parseInt(boDinhDang.formatCellValue(hang.getCell(3)).trim());
                    DuLieuSanPham sanPham = congSanPham.timTheoMaSku(maSku)
                            .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy SKU " + maSku));
                    themMucChienDich(maNguoiThucHien, maChienDich,
                            new YeuCauThemMucChienDich(sanPham.maSanPham(), giaKhuyenMai, soLuongPhanBo, gioiHanMoiNguoi));
                    soLuongDaNhap++;
                } catch (Exception ngoaiLe) {
                    danhSachLoi.add("Dòng " + (dong + 1) + " (" + maSku + "): " + ngoaiLe.getMessage());
                }
            }
        } catch (Exception ngoaiLe) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Không thể đọc tệp Excel (.xlsx): " + ngoaiLe.getMessage());
        }
        return Map.of("campaignId", maChienDich, "importedCount", soLuongDaNhap, "errors", danhSachLoi);
    }

    /**
     * Cập nhật giá khuyến mãi, giới hạn mua hoặc phân bổ tồn kho của mặt hàng trong chiến dịch.
     */
    @Transactional
    public ThongTinSanPhamChienDich capNhatMucChienDich(Long maNguoiThucHien, Long maChienDich, Long maMucChienDich, YeuCauCapNhatMucChienDich yeuCau) {
        ThucTheChienDichFlashSale chienDich = khoChienDich.findById(maChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy chiến dịch #" + maChienDich));
        ThucTheMucChienDich muc = khoMucChienDich.findById(maMucChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy mặt hàng chiến dịch #" + maMucChienDich));
        if (!muc.layMaChienDich().equals(maChienDich)) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Mặt hàng không thuộc chiến dịch #" + maChienDich);
        }
        DuLieuSanPham sanPham = congSanPham.timTheoMa(muc.layMaSanPham())
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy sản phẩm #" + muc.layMaSanPham()));

        Map<String, Object> duLieuCu = Map.of(
                "salePrice", muc.layGiaKhuyenMai(),
                "maxQtyPerUser", muc.layGioiHanMoiNguoi()
        );

        if (yeuCau.giaKhuyenMai() != null) {
            if (yeuCau.giaKhuyenMai().compareTo(sanPham.giaGoc()) >= 0) {
                throw NgoaiLeEfss.yeuCauKhongHopLe("BR_02_INVALID_PRICE", "Giá khuyến mãi phải nhỏ hơn giá gốc.");
            }
            if (yeuCau.giaKhuyenMai().compareTo(sanPham.giaSanAnToan()) < 0) {
                throw NgoaiLeEfss.yeuCauKhongHopLe("SAFETY_FLOOR_VIOLATION",
                        "Giá khuyến mãi (" + yeuCau.giaKhuyenMai() + ") thấp hơn giá sàn an toàn (" + sanPham.giaSanAnToan() + ").");
            }
            muc.datGiaKhuyenMai(yeuCau.giaKhuyenMai());
            muc.datGiaTriGiam(sanPham.giaGoc().subtract(yeuCau.giaKhuyenMai()));
        }
        if (yeuCau.gioiHanMoiNguoi() != null) {
            if (yeuCau.gioiHanMoiNguoi() < 1) {
                throw NgoaiLeEfss.yeuCauKhongHopLe("Giới hạn mua phải >= 1");
            }
            muc.datGioiHanMoiNguoi(yeuCau.gioiHanMoiNguoi());
        }
        muc.datThoiDiemCapNhat(Instant.now());
        ThucTheMucChienDich daLuu = khoMucChienDich.save(muc);

        DuLieuTonKho tonKho;
        if (yeuCau.soLuongPhanBo() != null) {
            if (yeuCau.soLuongPhanBo() > sanPham.tonKhoGoc()) {
                throw NgoaiLeEfss.yeuCauKhongHopLe("BR_03_EXCEEDS_MASTER",
                        "Số lượng phân bổ (" + yeuCau.soLuongPhanBo() + ") vượt quá tồn kho gốc (" + sanPham.tonKhoGoc() + ").");
            }
            tonKho = congTonKho.dieuChinhPhanBo(maNguoiThucHien, maChienDich, daLuu.layMaMucChienDich(), sanPham.maSanPham(), yeuCau.soLuongPhanBo());
        } else {
            tonKho = congTonKho.timTheoMaMucChienDich(daLuu.layMaMucChienDich()).orElseThrow();
        }

        dichVuNhatKyKiemToan.ghiNhatKy(maNguoiThucHien, maChienDich, "CAMPAIGN_UPDATE_ITEM", "CampaignItem", String.valueOf(daLuu.layMaMucChienDich()),
                duLieuCu, Map.of("salePrice", daLuu.layGiaKhuyenMai(), "maxQtyPerUser", daLuu.layGioiHanMoiNguoi(), "allocatedQty", tonKho.soLuongPhanBo()),
                "Cập nhật cấu hình giá/kho cho '" + sanPham.tenSanPham() + "' (không ảnh hưởng đơn đã chốt giá)");
        dichVuBoDem.xoaSauKhiCamKet("products:", "campaigns:");
        return sangThongTinSanPhamChienDich(chienDich, daLuu, sanPham, tonKho);
    }

    /**
     * Nhập bổ sung tồn kho gốc và đồng bộ ngay vào kho phân bổ của chiến dịch đang mở bán (nếu có).
     */
    @Transactional
    public ThongTinSanPhamChienDich nhapThemKhoTrongChienDichDangMo(Long maNguoiThucHien, Long maSanPham, int soLuongThem) {
        DuLieuSanPham sanPhamCapNhat = congSanPham.dieuChinhTonKhoGoc(maNguoiThucHien, maSanPham, soLuongThem);
        Optional<ThongTinSanPhamChienDich> mucDangMo = timMucDangMoTheoMaSanPham(maSanPham);
        if (mucDangMo.isPresent()) {
            ThongTinSanPhamChienDich thongTin = mucDangMo.get();
            DuLieuTonKho tonKho = congTonKho.nhapThemKho(
                    maNguoiThucHien, thongTin.maChienDich(), thongTin.maMucChienDich(), maSanPham, soLuongThem
            );
            dichVuBoDem.xoaSauKhiCamKet("products:", "campaigns:");
            return new ThongTinSanPhamChienDich(
                    thongTin.maSanPham(), thongTin.maMucChienDich(), thongTin.maChienDich(), thongTin.tenChienDich(), thongTin.trangThaiChienDich(),
                    thongTin.batDauChienDich(), thongTin.ketThucChienDich(), thongTin.maSku(), thongTin.tenSanPham(), thongTin.danhMuc(), thongTin.thuongHieu(),
                    thongTin.maNhaCungCap(), thongTin.tenNhaCungCap(), thongTin.giaKhuyenMai(), thongTin.giaGoc(), thongTin.giaSanAnToan(),
                    thongTin.gioiHanMoiNguoi(), thongTin.duongDanAnh(), thongTin.moTa(), thongTin.thongSoKyThuat(), thongTin.diemDanhGia(), thongTin.soLuotDanhGia(),
                    thongTin.nhanHienThi(), thongTin.laFlashSale(), tonKho.soLuongPhanBo(), tonKho.tonKhaDung(), tonKho.dangGiu(), tonKho.daBan(),
                    sanPhamCapNhat.tonKhoGoc(), thongTin.thoiDiemTao(), Instant.now()
            );
        }
        return timChiTietSanPhamGianHang(maSanPham);
    }

    /**
     * Tác vụ nền: Tự động mở bán chiến dịch UPCOMING và tự động đóng chiến dịch ACTIVE theo đồng hồ máy chủ (BR-01).
     */
    @Scheduled(fixedDelay = 10000)
    public void dongBoVongDoiChienDich() {
        dichVuKhoaPhanTan.thucThiVoiKhoa("worker:campaign-lifecycle", Duration.ofSeconds(8), this::chayDongBoVongDoi);
    }

    @Transactional
    public void chayDongBoVongDoi() {
        Instant hienTai = Instant.now();
        for (ThucTheChienDichFlashSale chienDich : khoChienDich.findByTrangThaiAndBatDauLucLessThanEqual("UPCOMING", hienTai)) {
            chienDich.datTrangThai("ACTIVE");
            chienDich.datThoiDiemCapNhat(hienTai);
            khoChienDich.save(chienDich);
            dichVuNhatKyKiemToan.ghiNhatKy(null, chienDich.layMaChienDich(), "CAMPAIGN_AUTO_START", "Campaign", String.valueOf(chienDich.layMaChienDich()),
                    Map.of("status", "UPCOMING"), Map.of("status", "ACTIVE"), "Tự động mở bán chiến dịch theo giờ máy chủ");
            phatSuKienCapNhatChienDich(chienDich);
            nhatKy.info("Chiến dịch #{} '{}' đã chuyển trạng thái UPCOMING -> ACTIVE", chienDich.layMaChienDich(), chienDich.layTenChienDich());
        }
        for (ThucTheChienDichFlashSale chienDich : khoChienDich.findByTrangThaiAndKetThucLucLessThanEqual("ACTIVE", hienTai)) {
            chienDich.datTrangThai("ENDED");
            chienDich.datThoiDiemCapNhat(hienTai);
            khoChienDich.save(chienDich);
            dichVuNhatKyKiemToan.ghiNhatKy(null, chienDich.layMaChienDich(), "CAMPAIGN_AUTO_END", "Campaign", String.valueOf(chienDich.layMaChienDich()),
                    Map.of("status", "ACTIVE"), Map.of("status", "ENDED"), "Tự động đóng chiến dịch khi hết khung giờ");
            phatSuKienCapNhatChienDich(chienDich);
            nhatKy.info("Chiến dịch #{} '{}' đã chuyển trạng thái ACTIVE -> ENDED", chienDich.layMaChienDich(), chienDich.layTenChienDich());
        }
    }

    // ---- Truy vấn gian hàng công khai (dùng kèm bộ đệm Redis Cache-Aside tại bộ điều khiển) ----

    public List<ThongTinSanPhamChienDich> truyVanSanPhamGianHang(
            String tuKhoa, String danhMuc, String thuongHieu, String laFlashSale, Long maChienDich, String sapXep) {
        List<ThongTinSanPhamChienDich> danhSachGoc = (maChienDich != null)
                ? layDanhSachMucTheoChienDich(maChienDich)
                : layTatCaSanPhamGianHangDangMo();

        var luongDuLieu = danhSachGoc.stream();
        if (tuKhoa != null && !tuKhoa.isBlank()) {
            String tuKhoaThuong = tuKhoa.trim().toLowerCase();
            luongDuLieu = luongDuLieu.filter(sp ->
                    sp.tenSanPham().toLowerCase().contains(tuKhoaThuong)
                            || sp.thuongHieu().toLowerCase().contains(tuKhoaThuong)
                            || sp.danhMuc().toLowerCase().contains(tuKhoaThuong)
                            || (sp.moTa() != null && sp.moTa().toLowerCase().contains(tuKhoaThuong))
                            || sp.maSku().toLowerCase().contains(tuKhoaThuong)
            );
        }
        if (danhMuc != null && !danhMuc.isBlank() && !"ALL".equalsIgnoreCase(danhMuc)) {
            luongDuLieu = luongDuLieu.filter(sp -> sp.danhMuc().equalsIgnoreCase(danhMuc));
        }
        if (thuongHieu != null && !thuongHieu.isBlank() && !"ALL".equalsIgnoreCase(thuongHieu)) {
            luongDuLieu = luongDuLieu.filter(sp -> sp.thuongHieu().equalsIgnoreCase(thuongHieu));
        }
        if ("true".equalsIgnoreCase(laFlashSale)) {
            luongDuLieu = luongDuLieu.filter(ThongTinSanPhamChienDich::laFlashSale);
        }

        Comparator<ThongTinSanPhamChienDich> boSoSanh = switch (sapXep != null ? sapXep : "popular") {
            case "price_asc" -> Comparator.comparing(ThongTinSanPhamChienDich::giaKhuyenMai)
                    .thenComparing(ThongTinSanPhamChienDich::maSanPham);
            case "price_desc" -> Comparator.comparing(ThongTinSanPhamChienDich::giaKhuyenMai).reversed()
                    .thenComparing(ThongTinSanPhamChienDich::maSanPham);
            case "discount" -> Comparator.comparingDouble((ThongTinSanPhamChienDich sp) -> {
                if (sp.giaGoc() == null || sp.giaGoc().signum() <= 0) return 0.0;
                return sp.giaGoc().subtract(sp.giaKhuyenMai()).doubleValue() / sp.giaGoc().doubleValue();
            }).reversed().thenComparing(ThongTinSanPhamChienDich::maSanPham);
            case "bestseller" -> Comparator.comparingInt(ThongTinSanPhamChienDich::daBan).reversed()
                    .thenComparing(ThongTinSanPhamChienDich::maSanPham);
            case "stock_asc" -> Comparator.comparingInt(ThongTinSanPhamChienDich::tonKhaDung)
                    .thenComparing(ThongTinSanPhamChienDich::maSanPham);
            default -> Comparator.comparing(ThongTinSanPhamChienDich::maSanPham);
        };

        return luongDuLieu.sorted(boSoSanh).toList();
    }

    public ThongTinSanPhamChienDich timChiTietSanPhamGianHang(Long maSanPham) {
        Optional<ThongTinSanPhamChienDich> mucDangMo = timMucDangMoTheoMaSanPham(maSanPham);
        if (mucDangMo.isPresent()) return mucDangMo.get();

        DuLieuSanPham sanPham = congSanPham.timTheoMa(maSanPham)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy sản phẩm #" + maSanPham));
        // Dự phòng khi sản phẩm chưa nằm trong chiến dịch đang mở bán
        return new ThongTinSanPhamChienDich(
                sanPham.maSanPham(), null, null, null, "NONE", null, null,
                sanPham.maSku(), sanPham.tenSanPham(), sanPham.danhMuc(), sanPham.thuongHieu(), sanPham.maNhaCungCap(), sanPham.tenNhaCungCap(),
                sanPham.giaGoc(), sanPham.giaGoc(), sanPham.giaSanAnToan(), 5,
                sanPham.duongDanAnh(), sanPham.moTa(), sanPham.thongSoKyThuat(), sanPham.diemDanhGia(), sanPham.soLuotDanhGia(),
                sanPham.nhanHienThi(), false, sanPham.tonKhoGoc(), sanPham.tonKhoGoc(), 0, 0, sanPham.tonKhoGoc(),
                sanPham.thoiDiemTao(), sanPham.thoiDiemCapNhat()
        );
    }

    public List<Map<String, Object>> layDanhMucGianHang() {
        List<ThongTinSanPhamChienDich> tatCa = layTatCaSanPhamGianHangDangMo();
        Map<String, List<ThongTinSanPhamChienDich>> theoDanhMuc = tatCa.stream()
                .collect(Collectors.groupingBy(ThongTinSanPhamChienDich::danhMuc));
        return theoDanhMuc.entrySet().stream()
                .map(muc -> {
                    BigDecimal giaThapNhat = muc.getValue().stream()
                            .map(ThongTinSanPhamChienDich::giaKhuyenMai)
                            .min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
                    Map<String, Object> banDo = new LinkedHashMap<>();
                    banDo.put("category", muc.getKey());
                    banDo.put("count", muc.getValue().size());
                    banDo.put("minPrice", giaThapNhat);
                    return banDo;
                })
                .sorted((a, b) -> Integer.compare((Integer) b.get("count"), (Integer) a.get("count")))
                .toList();
    }

    public Map<String, Object> layThongKeGianHang() {
        List<ThongTinSanPhamChienDich> tatCa = layTatCaSanPhamGianHangDangMo();
        long soSanPhamFlashSale = tatCa.stream().filter(ThongTinSanPhamChienDich::laFlashSale).count();
        int tongKhaDung = tatCa.stream().mapToInt(ThongTinSanPhamChienDich::tonKhaDung).sum();
        int tongDangGiu = tatCa.stream().mapToInt(ThongTinSanPhamChienDich::dangGiu).sum();
        int tongDaBan = tatCa.stream().mapToInt(ThongTinSanPhamChienDich::daBan).sum();
        return Map.of(
                "totalProducts", tatCa.size(),
                "flashSaleCount", soSanPhamFlashSale,
                "totalAvailableStock", tongKhaDung,
                "totalReservedStock", tongDangGiu,
                "totalSoldStock", tongDaBan
        );
    }

    // ---- Triển khai cổng giao tiếp công khai CongGiaoTiepChienDich ----

    @Override
    public List<DuLieuChienDich> layTatCaChienDich() {
        return khoChienDich.findAllByOrderByBatDauLucDesc().stream().map(this::sangDuLieuChienDich).toList();
    }

    @Override
    public Optional<DuLieuChienDich> timChienDichTheoMa(Long maChienDich) {
        return khoChienDich.findById(maChienDich).map(this::sangDuLieuChienDich);
    }

    @Override
    public Optional<ThongTinSanPhamChienDich> timMucTheoMaMucChienDich(Long maMucChienDich) {
        return khoMucChienDich.findById(maMucChienDich).map(muc -> {
            ThucTheChienDichFlashSale chienDich = khoChienDich.findById(muc.layMaChienDich()).orElseThrow();
            DuLieuSanPham sanPham = congSanPham.timTheoMa(muc.layMaSanPham()).orElseThrow();
            DuLieuTonKho tonKho = congTonKho.timTheoMaMucChienDich(muc.layMaMucChienDich()).orElseThrow();
            return sangThongTinSanPhamChienDich(chienDich, muc, sanPham, tonKho);
        });
    }

    @Override
    public Optional<ThongTinSanPhamChienDich> timMucDangMoTheoMaSanPham(Long maSanPham) {
        List<ThucTheChienDichFlashSale> danhSachDangMo = khoChienDich.findByTrangThaiOrderByBatDauLucAsc("ACTIVE");
        for (ThucTheChienDichFlashSale chienDich : danhSachDangMo) {
            Optional<ThucTheMucChienDich> mucOpt = khoMucChienDich.findByMaChienDichAndMaSanPham(chienDich.layMaChienDich(), maSanPham);
            if (mucOpt.isPresent()) {
                DuLieuSanPham sanPham = congSanPham.timTheoMa(maSanPham).orElseThrow();
                DuLieuTonKho tonKho = congTonKho.timTheoMaMucChienDich(mucOpt.get().layMaMucChienDich()).orElseThrow();
                return Optional.of(sangThongTinSanPhamChienDich(chienDich, mucOpt.get(), sanPham, tonKho));
            }
        }
        return Optional.empty();
    }

    @Override
    public List<ThongTinSanPhamChienDich> layTatCaSanPhamGianHangDangMo() {
        List<DuLieuSanPham> danhSachSanPham = congSanPham.layTatCa();
        List<ThucTheChienDichFlashSale> chienDichDangMo = khoChienDich.findByTrangThaiOrderByBatDauLucAsc("ACTIVE");
        Map<Long, ThucTheChienDichFlashSale> banDoChienDich = chienDichDangMo.stream()
                .collect(Collectors.toMap(ThucTheChienDichFlashSale::layMaChienDich, Function.identity()));

        List<ThucTheMucChienDich> danhSachMucDangMo = chienDichDangMo.isEmpty()
                ? List.of()
                : khoMucChienDich.findByMaChienDichInOrderByMaMucChienDichAsc(banDoChienDich.keySet());

        Map<Long, ThucTheMucChienDich> mucTheoSanPham = new LinkedHashMap<>();
        for (ThucTheMucChienDich muc : danhSachMucDangMo) {
            mucTheoSanPham.putIfAbsent(muc.layMaSanPham(), muc);
        }

        List<Long> danhSachMaMuc = mucTheoSanPham.values().stream().map(ThucTheMucChienDich::layMaMucChienDich).toList();
        Map<Long, DuLieuTonKho> banDoTonKho = congTonKho.timTheoDanhSachMaMucDangBanDo(danhSachMaMuc);

        List<ThongTinSanPhamChienDich> ketQua = new ArrayList<>();
        for (DuLieuSanPham sanPham : danhSachSanPham) {
            ThucTheMucChienDich muc = mucTheoSanPham.get(sanPham.maSanPham());
            if (muc != null) {
                ThucTheChienDichFlashSale chienDich = banDoChienDich.get(muc.layMaChienDich());
                DuLieuTonKho tonKho = banDoTonKho.get(muc.layMaMucChienDich());
                if (chienDich != null && tonKho != null) {
                    ketQua.add(sangThongTinSanPhamChienDich(chienDich, muc, sanPham, tonKho));
                    continue;
                }
            }
            ketQua.add(new ThongTinSanPhamChienDich(
                    sanPham.maSanPham(), null, null, null, "NONE", null, null,
                    sanPham.maSku(), sanPham.tenSanPham(), sanPham.danhMuc(), sanPham.thuongHieu(), sanPham.maNhaCungCap(), sanPham.tenNhaCungCap(),
                    sanPham.giaGoc(), sanPham.giaGoc(), sanPham.giaSanAnToan(), 5,
                    sanPham.duongDanAnh(), sanPham.moTa(), sanPham.thongSoKyThuat(), sanPham.diemDanhGia(), sanPham.soLuotDanhGia(),
                    sanPham.nhanHienThi(), false, sanPham.tonKhoGoc(), sanPham.tonKhoGoc(), 0, 0, sanPham.tonKhoGoc(),
                    sanPham.thoiDiemTao(), sanPham.thoiDiemCapNhat()
            ));
        }
        return ketQua;
    }

    @Override
    public List<ThongTinSanPhamChienDich> layDanhSachMucTheoChienDich(Long maChienDich) {
        ThucTheChienDichFlashSale chienDich = khoChienDich.findById(maChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy chiến dịch #" + maChienDich));
        List<ThucTheMucChienDich> danhSachMuc = khoMucChienDich.findByMaChienDichOrderByMaMucChienDichAsc(maChienDich);
        if (danhSachMuc.isEmpty()) return List.of();
        Map<Long, DuLieuSanPham> banDoSanPham = congSanPham.layTatCaDangBanDo();
        Map<Long, DuLieuTonKho> banDoTonKho = congTonKho.timTheoDanhSachMaMucDangBanDo(
                danhSachMuc.stream().map(ThucTheMucChienDich::layMaMucChienDich).toList()
        );
        return danhSachMuc.stream()
                .filter(muc -> banDoSanPham.containsKey(muc.layMaSanPham()) && banDoTonKho.containsKey(muc.layMaMucChienDich()))
                .map(muc -> sangThongTinSanPhamChienDich(chienDich, muc, banDoSanPham.get(muc.layMaSanPham()), banDoTonKho.get(muc.layMaMucChienDich())))
                .toList();
    }

    @Override
    @Transactional
    public DuLieuChienDich damBaoChienDichMau(String duongDanTinh, String tenChienDich, Instant batDauLuc, Instant ketThucLuc, String trangThai, Long nguoiTao) {
        return khoChienDich.findByDuongDanTinh(duongDanTinh)
                .map(hienCo -> {
                    Instant hienTai = Instant.now();
                    if ("ACTIVE".equals(trangThai) && !"CANCELLED".equals(hienCo.layTrangThai())
                            && ("ENDED".equals(hienCo.layTrangThai()) || hienCo.layKetThucLuc().isBefore(hienTai.plusSeconds(3600)))) {
                        hienCo.datTrangThai("ACTIVE");
                        hienCo.datBatDauLuc(batDauLuc);
                        hienCo.datKetThucLuc(ketThucLuc);
                        hienCo.datThoiDiemCapNhat(hienTai);
                        return sangDuLieuChienDich(khoChienDich.save(hienCo));
                    }
                    if ("UPCOMING".equals(trangThai) && !"CANCELLED".equals(hienCo.layTrangThai())
                            && hienCo.layKetThucLuc().isBefore(hienTai)) {
                        hienCo.datTrangThai("UPCOMING");
                        hienCo.datBatDauLuc(batDauLuc);
                        hienCo.datKetThucLuc(ketThucLuc);
                        hienCo.datThoiDiemCapNhat(hienTai);
                        return sangDuLieuChienDich(khoChienDich.save(hienCo));
                    }
                    return sangDuLieuChienDich(hienCo);
                })
                .orElseGet(() -> {
                    ThucTheChienDichFlashSale chienDich = new ThucTheChienDichFlashSale();
                    chienDich.datDuongDanTinh(duongDanTinh);
                    chienDich.datTenChienDich(tenChienDich);
                    chienDich.datBatDauLuc(batDauLuc);
                    chienDich.datKetThucLuc(ketThucLuc);
                    chienDich.datTrangThai(trangThai);
                    chienDich.datChoPhepKetHopUuDai(false);
                    chienDich.datAnhBiaMayTinh("/images/hero-banner-1.jpg");
                    chienDich.datAnhBiaDiDong("/images/hero-banner-1.jpg");
                    chienDich.datNguoiTao(nguoiTao);
                    chienDich.datThoiDiemTao(Instant.now());
                    chienDich.datThoiDiemCapNhat(Instant.now());
                    return sangDuLieuChienDich(khoChienDich.save(chienDich));
                });
    }

    @Override
    @Transactional
    public ThongTinSanPhamChienDich damBaoMucChienDichMau(Long maChienDich, Long maSanPham, BigDecimal giaKhuyenMai, int gioiHanMoiNguoi, int soLuongPhanBo, int soLuongDaBanBanDau) {
        ThucTheChienDichFlashSale chienDich = khoChienDich.findById(maChienDich).orElseThrow();
        DuLieuSanPham sanPham = congSanPham.timTheoMa(maSanPham).orElseThrow();
        ThucTheMucChienDich muc = khoMucChienDich.findByMaChienDichAndMaSanPham(maChienDich, maSanPham)
                .orElseGet(() -> {
                    ThucTheMucChienDich mucMoi = new ThucTheMucChienDich();
                    mucMoi.datMaChienDich(maChienDich);
                    mucMoi.datMaSanPham(maSanPham);
                    mucMoi.datMaSku(sanPham.maSku());
                    mucMoi.datGiaGoc(sanPham.giaGoc());
                    mucMoi.datGiaSan(sanPham.giaSanAnToan());
                    mucMoi.datLoaiGiamGia("FIXED_PRICE");
                    mucMoi.datGiaTriGiam(sanPham.giaGoc().subtract(giaKhuyenMai));
                    mucMoi.datGiaKhuyenMai(giaKhuyenMai);
                    mucMoi.datGioiHanMoiNguoi(gioiHanMoiNguoi);
                    mucMoi.datThoiDiemTao(Instant.now());
                    mucMoi.datThoiDiemCapNhat(Instant.now());
                    return khoMucChienDich.save(mucMoi);
                });
        DuLieuTonKho tonKho = congTonKho.khoiTaoTonKho(muc.layMaMucChienDich(), soLuongPhanBo, soLuongDaBanBanDau);
        return sangThongTinSanPhamChienDich(chienDich, muc, sanPham, tonKho);
    }

    private void kiemTraGiaVaTonKhoMuc(DuLieuSanPham sanPham, BigDecimal giaKhuyenMai, int soLuongPhanBo, int gioiHanMoiNguoi) {
        if (giaKhuyenMai.compareTo(sanPham.giaGoc()) >= 0) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("BR_02_INVALID_PRICE",
                    "Giá khuyến mãi (" + giaKhuyenMai + ") phải nhỏ hơn giá gốc (" + sanPham.giaGoc() + ").");
        }
        if (giaKhuyenMai.compareTo(sanPham.giaSanAnToan()) < 0) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("SAFETY_FLOOR_VIOLATION",
                    "Giá khuyến mãi (" + giaKhuyenMai + ") thấp hơn giá sàn an toàn (" + sanPham.giaSanAnToan() + ").");
        }
        if (soLuongPhanBo > sanPham.tonKhoGoc()) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("BR_03_EXCEEDS_MASTER",
                    "Số lượng phân bổ (" + soLuongPhanBo + ") vượt quá tồn kho khả dụng (" + sanPham.tonKhoGoc() + ").");
        }
        if (gioiHanMoiNguoi < 1) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("BR_05_INVALID_LIMIT", "Giới hạn mua mỗi tài khoản phải >= 1.");
        }
    }

    private void phatSuKienCapNhatChienDich(ThucTheChienDichFlashSale chienDich) {
        dichVuBoDem.xoaSauKhiCamKet("campaigns:", "products:");
        dichVuOutbox.duaVaoHangDoi("Campaign", String.valueOf(chienDich.layMaChienDich()), "campaign_updated", Map.of(
                "campaignId", chienDich.layMaChienDich(),
                "status", chienDich.layTrangThai(),
                "startAt", chienDich.layBatDauLuc().toString(),
                "endAt", chienDich.layKetThucLuc().toString()
        ));
    }

    private DuLieuChienDich sangDuLieuChienDich(ThucTheChienDichFlashSale chienDich) {
        int soLuongMatHang = (int) khoMucChienDich.countByMaChienDich(chienDich.layMaChienDich());
        return new DuLieuChienDich(
                chienDich.layMaChienDich(), chienDich.layTenChienDich(), chienDich.layDuongDanTinh(),
                chienDich.layBatDauLuc(), chienDich.layKetThucLuc(), chienDich.layTrangThai(),
                chienDich.coChoPhepKetHopUuDai(), chienDich.layAnhBiaMayTinh(), chienDich.layAnhBiaDiDong(),
                chienDich.layNguoiTao(), chienDich.layThoiDiemTao(), soLuongMatHang
        );
    }

    private ThongTinSanPhamChienDich sangThongTinSanPhamChienDich(
            ThucTheChienDichFlashSale chienDich, ThucTheMucChienDich muc, DuLieuSanPham sanPham, DuLieuTonKho tonKho) {
        boolean laFlashSale = "ACTIVE".equals(chienDich.layTrangThai());
        return new ThongTinSanPhamChienDich(
                sanPham.maSanPham(), muc.layMaMucChienDich(), chienDich.layMaChienDich(), chienDich.layTenChienDich(),
                chienDich.layTrangThai(), chienDich.layBatDauLuc(), chienDich.layKetThucLuc(),
                sanPham.maSku(), sanPham.tenSanPham(), sanPham.danhMuc(), sanPham.thuongHieu(),
                sanPham.maNhaCungCap(), sanPham.tenNhaCungCap(),
                muc.layGiaKhuyenMai(), muc.layGiaGoc(), sanPham.giaSanAnToan(), muc.layGioiHanMoiNguoi(),
                sanPham.duongDanAnh(), sanPham.moTa(), sanPham.thongSoKyThuat(), sanPham.diemDanhGia(), sanPham.soLuotDanhGia(),
                sanPham.nhanHienThi() != null ? sanPham.nhanHienThi() : "FLASH SALE", laFlashSale,
                tonKho.soLuongPhanBo(), tonKho.tonKhaDung(), tonKho.dangGiu(), tonKho.daBan(), sanPham.tonKhoGoc(),
                muc.layThoiDiemTao(), muc.layThoiDiemCapNhat()
        );
    }
}
