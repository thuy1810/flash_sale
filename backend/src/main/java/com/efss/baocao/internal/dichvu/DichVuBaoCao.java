package com.efss.baocao.internal.dichvu;

import com.efss.chiendich.CongGiaoTiepChienDich;
import com.efss.chiendich.DuLieuChienDich;
import com.efss.chiendich.ThongTinSanPhamChienDich;
import com.efss.donhang.CongGiaoTiepDonHang;
import com.efss.donhang.DuLieuDonHang;
import com.efss.dungchung.DichVuBoDem;
import com.efss.dungchung.DichVuNhatKyKiemToan;
import com.efss.dungchung.ThucTheNhatKyKiemToan;
import com.efss.muahang.CongGiaoTiepMuaHang;
import com.efss.nguoidung.CongGiaoTiepNguoiDung;
import com.efss.nguoidung.DuLieuNguoiDung;
import com.efss.sanpham.CongGiaoTiepSanPham;
import com.efss.sanpham.DuLieuSanPham;
import com.efss.thanhtoan.CongGiaoTiepThanhToan;
import com.efss.tonkho.CongGiaoTiepTonKho;
import com.efss.tonkho.DuLieuGiuHang;
import com.efss.tonkho.DuLieuTonKho;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Dịch vụ tổng hợp bảng điều khiển quản trị, đối soát bất biến tồn kho và xuất báo cáo Excel/CSV (FR-07, NFR-21).
 */
@Service
public class DichVuBaoCao {
    private final CongGiaoTiepChienDich congChienDich;
    private final CongGiaoTiepSanPham congSanPham;
    private final CongGiaoTiepTonKho congTonKho;
    private final CongGiaoTiepDonHang congDonHang;
    private final CongGiaoTiepMuaHang congMuaHang;
    private final CongGiaoTiepThanhToan congThanhToan;
    private final CongGiaoTiepNguoiDung congNguoiDung;
    private final DichVuNhatKyKiemToan dichVuNhatKyKiemToan;
    private final DichVuBoDem dichVuBoDem;

    public DichVuBaoCao(
            CongGiaoTiepChienDich congChienDich,
            CongGiaoTiepSanPham congSanPham,
            CongGiaoTiepTonKho congTonKho,
            CongGiaoTiepDonHang congDonHang,
            CongGiaoTiepMuaHang congMuaHang,
            CongGiaoTiepThanhToan congThanhToan,
            CongGiaoTiepNguoiDung congNguoiDung,
            DichVuNhatKyKiemToan dichVuNhatKyKiemToan,
            DichVuBoDem dichVuBoDem
    ) {
        this.congChienDich = congChienDich;
        this.congSanPham = congSanPham;
        this.congTonKho = congTonKho;
        this.congDonHang = congDonHang;
        this.congMuaHang = congMuaHang;
        this.congThanhToan = congThanhToan;
        this.congNguoiDung = congNguoiDung;
        this.dichVuNhatKyKiemToan = dichVuNhatKyKiemToan;
        this.dichVuBoDem = dichVuBoDem;
    }

    /** Tổng hợp các chỉ số KPI thời gian thực cho bảng điều khiển quản trị. */
    public Map<String, Object> layTongQuanBangDieuKhien() {
        List<DuLieuDonHang> danhSachDonHang = congDonHang.layTatCa(null);
        List<DuLieuGiuHang> danhSachGiuHang = congTonKho.layTatCaLuotGiu(null);
        List<ThongTinSanPhamChienDich> danhSachSanPham = congChienDich.layTatCaSanPhamGianHangDangMo();
        long tongNguoiDung = congNguoiDung.demSoNguoiDung();

        List<DuLieuDonHang> donDaThanhToan = danhSachDonHang.stream()
                .filter(d -> "PAID".equals(d.trangThai())).toList();
        long soDonChoThanhToan = danhSachDonHang.stream()
                .filter(d -> "PENDING_PAYMENT".equals(d.trangThai())).count();
        long soLuotGiuHoatDong = danhSachGiuHang.stream()
                .filter(g -> "ACTIVE".equals(g.trangThai())).count();

        BigDecimal tongDoanhThu = donDaThanhToan.stream()
                .map(DuLieuDonHang::tongThanhToan)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int tongTonKhaDung = danhSachSanPham.stream().mapToInt(ThongTinSanPhamChienDich::tonKhaDung).sum();
        int tongDangGiu = danhSachSanPham.stream().mapToInt(ThongTinSanPhamChienDich::dangGiu).sum();
        int tongDaBan = danhSachSanPham.stream().mapToInt(ThongTinSanPhamChienDich::daBan).sum();
        long soSapHetHang = danhSachSanPham.stream()
                .filter(sp -> sp.tonKhaDung() > 0 && sp.tonKhaDung() <= 15).count();
        long soHetHang = danhSachSanPham.stream()
                .filter(sp -> sp.tonKhaDung() <= 0).count();

        Map<String, Object> tongQuan = new LinkedHashMap<>();
        tongQuan.put("totalRevenue", tongDoanhThu);
        tongQuan.put("totalOrders", danhSachDonHang.size());
        tongQuan.put("paidOrdersCount", donDaThanhToan.size());
        tongQuan.put("pendingOrdersCount", soDonChoThanhToan);
        tongQuan.put("activeReservationsCount", soLuotGiuHoatDong);
        tongQuan.put("totalReservations", danhSachGiuHang.size());
        tongQuan.put("totalProducts", danhSachSanPham.size());
        tongQuan.put("lowStockCount", soSapHetHang);
        tongQuan.put("outOfStockCount", soHetHang);
        tongQuan.put("totalAvailableStock", tongTonKhaDung);
        tongQuan.put("totalReservedStock", tongDangGiu);
        tongQuan.put("totalSoldStock", tongDaBan);
        tongQuan.put("totalUsers", tongNguoiDung);
        tongQuan.put("cache", dichVuBoDem.layThongKe());
        tongQuan.put("paymentCircuitBreaker", congThanhToan.layTrangThaiNgatMach());
        return tongQuan;
    }

    /** Lấy danh sách đơn hàng kèm thông tin tài khoản khách hàng cho trang quản trị. */
    public List<Map<String, Object>> layDanhSachDonHangQuanTri(String trangThai) {
        List<DuLieuDonHang> danhSachDon = congDonHang.layTatCa(trangThai);
        Map<Long, DuLieuNguoiDung> banDoNguoiDung = congNguoiDung.layTatCaDangBanDo();
        return danhSachDon.stream().map(don -> {
            Map<String, Object> dong = new LinkedHashMap<>();
            dong.put("id", don.maDonHang());
            dong.put("orderCode", don.soDonHang());
            dong.put("userId", don.maNguoiDung());
            DuLieuNguoiDung nguoiDung = banDoNguoiDung.get(don.maNguoiDung());
            dong.put("user", nguoiDung != null
                    ? Map.of("id", nguoiDung.maNguoiDung(), "name", nguoiDung.hoTen(), "email", nguoiDung.email(), "role", nguoiDung.vaiTro())
                    : null);
            dong.put("reservationId", don.maYeuCauMua());
            dong.put("totalAmount", don.tongThanhToan());
            dong.put("discountAmount", don.tongGiamGia());
            dong.put("status", don.trangThai());
            dong.put("paymentDeadline", don.hanThanhToan());
            dong.put("paidAt", don.thanhToanLuc());
            dong.put("createdAt", don.thoiDiemTao());
            dong.put("items", don.danhSachMatHang());
            return dong;
        }).toList();
    }

    /** Lấy danh sách phiên giữ chỗ được gom nhóm theo yêu cầu đặt mua cho trang vận hành. */
    public List<Map<String, Object>> layDanhSachGiuChoQuanTri(String trangThai) {
        List<DuLieuGiuHang> danhSachGiu = congTonKho.layTatCaLuotGiu(trangThai);
        Map<Long, DuLieuNguoiDung> banDoNguoiDung = congNguoiDung.layTatCaDangBanDo();
        Map<Long, ThongTinSanPhamChienDich> banDoMuc = new HashMap<>();
        for (DuLieuChienDich chienDich : congChienDich.layTatCaChienDich()) {
            for (ThongTinSanPhamChienDich muc : congChienDich.layDanhSachMucTheoChienDich(chienDich.maChienDich())) {
                banDoMuc.put(muc.maMucChienDich(), muc);
            }
        }

        // Gom các lượt giữ hàng cùng một yêu cầu mua để hiển thị gọn theo từng phiên giữ chỗ
        Map<Long, List<DuLieuGiuHang>> gomTheoYeuCau = danhSachGiu.stream()
                .collect(Collectors.groupingBy(DuLieuGiuHang::maYeuCauMua, LinkedHashMap::new, Collectors.toList()));

        List<Map<String, Object>> ketQua = new ArrayList<>();
        for (Map.Entry<Long, List<DuLieuGiuHang>> nhom : gomTheoYeuCau.entrySet()) {
            DuLieuGiuHang dauTien = nhom.getValue().get(0);
            DuLieuNguoiDung nguoiDung = banDoNguoiDung.get(dauTien.maNguoiDung());
            List<Map<String, Object>> danhSachMatHang = nhom.getValue().stream().map(luotGiu -> {
                ThongTinSanPhamChienDich thongTin = banDoMuc.get(luotGiu.maMucChienDich());
                Map<String, Object> banDoMatHang = new LinkedHashMap<>();
                banDoMatHang.put("id", luotGiu.maPhienGiu());
                banDoMatHang.put("productId", thongTin != null ? thongTin.maSanPham() : luotGiu.maMucChienDich());
                banDoMatHang.put("campaignItemId", luotGiu.maMucChienDich());
                banDoMatHang.put("quantity", luotGiu.soLuong());
                if (thongTin != null) {
                    banDoMatHang.put("product", Map.of(
                            "id", thongTin.maSanPham(),
                            "name", thongTin.tenSanPham(),
                            "skuCode", thongTin.maSku(),
                            "price", thongTin.giaKhuyenMai()
                    ));
                }
                return banDoMatHang;
            }).toList();

            Map<String, Object> dong = new LinkedHashMap<>();
            dong.put("id", dauTien.maYeuCauMua());
            dong.put("orderId", dauTien.maDonHang());
            dong.put("userId", dauTien.maNguoiDung());
            dong.put("user", nguoiDung != null
                    ? Map.of("id", nguoiDung.maNguoiDung(), "name", nguoiDung.hoTen(), "email", nguoiDung.email())
                    : null);
            dong.put("status", "CONFIRMED".equals(dauTien.trangThai())
                    ? "COMPLETED"
                    : ("RELEASED".equals(dauTien.trangThai()) ? "CANCELLED" : dauTien.trangThai()));
            dong.put("expiresAt", dauTien.hetHanLuc());
            dong.put("releasedAt", dauTien.giaiPhongLuc());
            dong.put("createdAt", dauTien.thoiDiemTao());
            dong.put("items", danhSachMatHang);
            ketQua.add(dong);
        }
        return ketQua;
    }

    /** Tra cứu nhật ký kiểm toán gần đây kèm thông tin tài khoản thực hiện. */
    public List<Map<String, Object>> layNhatKyKiemToan(int gioiHan, String hanhDong) {
        List<ThucTheNhatKyKiemToan> danhSachNhatKy = dichVuNhatKyKiemToan.layGanDay(gioiHan, hanhDong);
        Map<Long, DuLieuNguoiDung> banDoNguoiDung = congNguoiDung.layTatCaDangBanDo();
        return danhSachNhatKy.stream().map(banGhi -> {
            Map<String, Object> dong = new LinkedHashMap<>();
            dong.put("id", banGhi.layMaNhatKy());
            dong.put("campaignId", banGhi.layMaChienDich());
            dong.put("action", banGhi.layHanhDong());
            dong.put("resourceType", banGhi.layLoaiTaiNguyen());
            dong.put("resourceId", banGhi.layMaTaiNguyen());
            dong.put("userId", banGhi.layMaNguoiDung());
            DuLieuNguoiDung nguoiDung = banGhi.layMaNguoiDung() != null ? banDoNguoiDung.get(banGhi.layMaNguoiDung()) : null;
            dong.put("user", nguoiDung != null
                    ? Map.of("id", nguoiDung.maNguoiDung(), "name", nguoiDung.hoTen(), "email", nguoiDung.email(), "role", nguoiDung.vaiTro())
                    : null);
            dong.put("oldData", banGhi.layDuLieuCu());
            dong.put("newData", banGhi.layDuLieuMoi());
            dong.put("note", banGhi.layGhiChu());
            dong.put("createdAt", banGhi.layThoiDiemTao());
            return dong;
        }).toList();
    }

    /**
     * FR-07: Báo cáo tổng hợp theo chiến dịch và nhà cung cấp.
     */
    public Map<String, Object> layTongHopBaoCao(Long maChienDich, String maNhaCungCap) {
        List<ThongTinSanPhamChienDich> danhSachMuc = (maChienDich != null)
                ? congChienDich.layDanhSachMucTheoChienDich(maChienDich)
                : congChienDich.layTatCaSanPhamGianHangDangMo();

        if (maNhaCungCap != null && !maNhaCungCap.isBlank() && !"ALL".equalsIgnoreCase(maNhaCungCap)) {
            danhSachMuc = danhSachMuc.stream()
                    .filter(muc -> maNhaCungCap.equalsIgnoreCase(muc.maNhaCungCap()))
                    .toList();
        }

        List<DuLieuDonHang> tatCaDonHang = congDonHang.layTatCa(null);
        Map<String, Long> donTheoTrangThai = tatCaDonHang.stream()
                .collect(Collectors.groupingBy(DuLieuDonHang::trangThai, Collectors.counting()));

        BigDecimal doanhThuDaThu = tatCaDonHang.stream()
                .filter(d -> "PAID".equals(d.trangThai()))
                .map(DuLieuDonHang::tongThanhToan)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal tongGiamGiaDaCap = tatCaDonHang.stream()
                .filter(d -> "PAID".equals(d.trangThai()))
                .map(DuLieuDonHang::tongGiamGia)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Danh sách nhà cung cấp phục vụ bộ lọc giao diện
        List<Map<String, String>> danhSachNhaCungCap = congSanPham.layTatCa().stream()
                .collect(Collectors.toMap(DuLieuSanPham::maNhaCungCap, DuLieuSanPham::tenNhaCungCap, (a, b) -> a))
                .entrySet().stream()
                .map(muc -> Map.of("supplierCode", muc.getKey(), "supplierName", muc.getValue()))
                .sorted(Comparator.comparing(m -> m.get("supplierCode")))
                .toList();

        List<Map<String, Object>> bangSanPham = danhSachMuc.stream()
                .sorted(Comparator.comparingInt(ThongTinSanPhamChienDich::daBan).reversed())
                .map(muc -> {
                    Map<String, Object> dong = new LinkedHashMap<>();
                    dong.put("productId", muc.maSanPham());
                    dong.put("campaignItemId", muc.maMucChienDich());
                    dong.put("skuCode", muc.maSku());
                    dong.put("name", muc.tenSanPham());
                    dong.put("category", muc.danhMuc());
                    dong.put("supplierCode", muc.maNhaCungCap());
                    dong.put("supplierName", muc.tenNhaCungCap());
                    dong.put("originalPrice", muc.giaGoc());
                    dong.put("salePrice", muc.giaKhuyenMai());
                    dong.put("allocatedQty", muc.tongTonKho());
                    dong.put("remainingQty", muc.tonKhaDung());
                    dong.put("heldQty", muc.dangGiu());
                    dong.put("soldQty", muc.daBan());
                    dong.put("estimatedRevenue", muc.giaKhuyenMai().multiply(BigDecimal.valueOf(muc.daBan())));
                    return dong;
                }).toList();

        Map<String, Object> baoCao = new LinkedHashMap<>();
        baoCao.put("generatedAt", Instant.now().toString());
        baoCao.put("totalPurchaseRequests", congMuaHang.demTatCaYeuCau());
        baoCao.put("succeededRequests", congMuaHang.demTheoTrangThai("SUCCEEDED"));
        baoCao.put("rejectedRequests", congMuaHang.demTheoTrangThai("REJECTED"));
        baoCao.put("ordersByStatus", donTheoTrangThai);
        baoCao.put("paidRevenue", doanhThuDaThu);
        baoCao.put("totalDiscountGiven", tongGiamGiaDaCap);
        baoCao.put("suppliers", danhSachNhaCungCap);
        baoCao.put("products", bangSanPham);
        return baoCao;
    }

    /**
     * NFR-21 & BR-03: Kiểm tra đối soát bất biến tồn kho (remaining + held + sold == allocated, sai lệch phải bằng 0).
     */
    public Map<String, Object> doiSoatTonKho() {
        List<DuLieuTonKho> tatCaTonKho = congTonKho.layTatCaTonKho();
        List<Map<String, Object>> chiTiet = new ArrayList<>();
        int soSaiLechBatBien = 0;

        for (DuLieuTonKho tonKho : tatCaTonKho) {
            int tongCong = tonKho.tonKhaDung() + tonKho.dangGiu() + tonKho.daBan();
            int saiLech = tongCong - tonKho.soLuongPhanBo();
            boolean coSoAm = tonKho.tonKhaDung() < 0 || tonKho.dangGiu() < 0 || tonKho.daBan() < 0 || tonKho.soLuongPhanBo() < 0;
            boolean hopLe = saiLech == 0 && !coSoAm;
            if (!hopLe) soSaiLechBatBien++;

            Map<String, Object> dong = new LinkedHashMap<>();
            dong.put("inventoryId", tonKho.maTonKho());
            dong.put("campaignItemId", tonKho.maMucChienDich());
            dong.put("allocatedQty", tonKho.soLuongPhanBo());
            dong.put("remainingQty", tonKho.tonKhaDung());
            dong.put("heldQty", tonKho.dangGiu());
            dong.put("soldQty", tonKho.daBan());
            dong.put("invariantDiff", saiLech);
            dong.put("valid", hopLe);
            chiTiet.add(dong);
        }

        // Đối chiếu chéo tổng số lượng giữ chỗ ACTIVE với cột heldQty trong bảng tồn kho
        List<DuLieuGiuHang> cacLuotGiuHoatDong = congTonKho.layTatCaLuotGiu("ACTIVE");
        Map<Long, Integer> tongGiuTheoMuc = cacLuotGiuHoatDong.stream()
                .collect(Collectors.groupingBy(DuLieuGiuHang::maMucChienDich, Collectors.summingInt(DuLieuGiuHang::soLuong)));
        int soLechGiuCho = 0;
        for (DuLieuTonKho tonKho : tatCaTonKho) {
            int tongDangGiuThucTe = tongGiuTheoMuc.getOrDefault(tonKho.maMucChienDich(), 0);
            if (tongDangGiuThucTe != tonKho.dangGiu()) {
                soLechGiuCho++;
            }
        }

        return Map.of(
                "checkedAt", Instant.now().toString(),
                "healthy", soSaiLechBatBien == 0 && soLechGiuCho == 0,
                "totalInventoriesChecked", tatCaTonKho.size(),
                "invariantDiscrepancies", soSaiLechBatBien,
                "activeHoldMismatches", soLechGiuCho,
                "items", chiTiet
        );
    }

    /**
     * FR-07 & Bảng 3.5: Xuất báo cáo định dạng Excel (.xlsx) theo chiến dịch và nhà cung cấp.
     */
    @SuppressWarnings("unchecked")
    public byte[] xuatBaoCaoExcel(Long maChienDich, String maNhaCungCap) {
        Map<String, Object> tongHop = layTongHopBaoCao(maChienDich, maNhaCungCap);
        List<Map<String, Object>> danhSachDong = (List<Map<String, Object>>) tongHop.get("products");

        try (Workbook soTinh = new XSSFWorkbook(); ByteArrayOutputStream luongRa = new ByteArrayOutputStream()) {
            Sheet trangTinh = soTinh.createSheet("BaoCaoFlashSale");

            CellStyle kieuTieuDe = soTinh.createCellStyle();
            Font chuTieuDe = soTinh.createFont();
            chuTieuDe.setBold(true);
            kieuTieuDe.setFont(chuTieuDe);
            kieuTieuDe.setFillForegroundColor(IndexedColors.ROSE.getIndex());
            kieuTieuDe.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] tenCot = {
                    "STT", "Mã SKU", "Tên sản phẩm", "Ngành hàng", "Mã NCC", "Nhà cung cấp",
                    "Giá gốc (VND)", "Giá Flash Sale (VND)", "Phân bổ", "Còn lại", "Đang giữ", "Đã bán", "Doanh thu ước tính (VND)"
            };
            Row dongTieuDe = trangTinh.createRow(0);
            for (int i = 0; i < tenCot.length; i++) {
                Cell o = dongTieuDe.createCell(i);
                o.setCellValue(tenCot[i]);
                o.setCellStyle(kieuTieuDe);
            }

            int chiSoDong = 1;
            for (Map<String, Object> duLieuDong : danhSachDong) {
                Row dong = trangTinh.createRow(chiSoDong);
                dong.createCell(0).setCellValue(chiSoDong);
                dong.createCell(1).setCellValue(String.valueOf(duLieuDong.get("skuCode")));
                dong.createCell(2).setCellValue(String.valueOf(duLieuDong.get("name")));
                dong.createCell(3).setCellValue(String.valueOf(duLieuDong.get("category")));
                dong.createCell(4).setCellValue(String.valueOf(duLieuDong.get("supplierCode")));
                dong.createCell(5).setCellValue(String.valueOf(duLieuDong.get("supplierName")));
                dong.createCell(6).setCellValue(((BigDecimal) duLieuDong.get("originalPrice")).doubleValue());
                dong.createCell(7).setCellValue(((BigDecimal) duLieuDong.get("salePrice")).doubleValue());
                dong.createCell(8).setCellValue(((Integer) duLieuDong.get("allocatedQty")));
                dong.createCell(9).setCellValue(((Integer) duLieuDong.get("remainingQty")));
                dong.createCell(10).setCellValue(((Integer) duLieuDong.get("heldQty")));
                dong.createCell(11).setCellValue(((Integer) duLieuDong.get("soldQty")));
                dong.createCell(12).setCellValue(((BigDecimal) duLieuDong.get("estimatedRevenue")).doubleValue());
                chiSoDong++;
            }

            for (int i = 0; i < tenCot.length; i++) {
                trangTinh.autoSizeColumn(i);
            }
            soTinh.write(luongRa);
            return luongRa.toByteArray();
        } catch (Exception ngoaiLe) {
            throw new IllegalStateException("Không thể xuất tệp Excel: " + ngoaiLe.getMessage(), ngoaiLe);
        }
    }

    /**
     * Xuất báo cáo định dạng CSV (UTF-8 kèm BOM) theo chiến dịch và nhà cung cấp.
     */
    @SuppressWarnings("unchecked")
    public byte[] xuatBaoCaoCsv(Long maChienDich, String maNhaCungCap) {
        Map<String, Object> tongHop = layTongHopBaoCao(maChienDich, maNhaCungCap);
        List<Map<String, Object>> danhSachDong = (List<Map<String, Object>>) tongHop.get("products");

        StringBuilder boDemChuoi = new StringBuilder("\uFEFF");
        boDemChuoi.append("STT,SKU,TenSanPham,NganhHang,MaNCC,NhaCungCap,GiaGoc,GiaFlashSale,PhanBo,ConLai,DangGiu,DaBan,DoanhThu\n");
        int soThuTu = 1;
        for (Map<String, Object> duLieuDong : danhSachDong) {
            boDemChuoi.append(soThuTu++).append(',')
                    .append(thoatKyTuCsv(duLieuDong.get("skuCode"))).append(',')
                    .append(thoatKyTuCsv(duLieuDong.get("name"))).append(',')
                    .append(thoatKyTuCsv(duLieuDong.get("category"))).append(',')
                    .append(thoatKyTuCsv(duLieuDong.get("supplierCode"))).append(',')
                    .append(thoatKyTuCsv(duLieuDong.get("supplierName"))).append(',')
                    .append(duLieuDong.get("originalPrice")).append(',')
                    .append(duLieuDong.get("salePrice")).append(',')
                    .append(duLieuDong.get("allocatedQty")).append(',')
                    .append(duLieuDong.get("remainingQty")).append(',')
                    .append(duLieuDong.get("heldQty")).append(',')
                    .append(duLieuDong.get("soldQty")).append(',')
                    .append(duLieuDong.get("estimatedRevenue")).append('\n');
        }
        return boDemChuoi.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String thoatKyTuCsv(Object giaTri) {
        String chuoi = giaTri == null ? "" : String.valueOf(giaTri);
        return "\"" + chuoi.replace("\"", "\"\"") + "\"";
    }
}
