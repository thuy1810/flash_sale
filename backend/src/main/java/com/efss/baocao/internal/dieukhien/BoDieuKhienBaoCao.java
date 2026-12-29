package com.efss.baocao.internal.dieukhien;

import com.efss.baocao.internal.dichvu.DichVuBaoCao;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Bộ điều khiển REST cung cấp bảng điều khiển quản trị, nhật ký kiểm toán, đối soát tồn kho và xuất báo cáo.
 */
@RestController
public class BoDieuKhienBaoCao {
    private final DichVuBaoCao dichVuBaoCao;

    public BoDieuKhienBaoCao(DichVuBaoCao dichVuBaoCao) {
        this.dichVuBaoCao = dichVuBaoCao;
    }

    @GetMapping({"/api/admin/dashboard", "/admin/dashboard"})
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','SALES_SUPPORT','OPERATIONS')")
    public Map<String, Object> bangDieuKhien() {
        return dichVuBaoCao.layTongQuanBangDieuKhien();
    }

    @GetMapping({"/api/admin/orders", "/admin/orders"})
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS','MERCHANDISER','SALES_SUPPORT')")
    public List<Map<String, Object>> danhSachDonHang(@RequestParam(value = "status", required = false) String trangThai) {
        return dichVuBaoCao.layDanhSachDonHangQuanTri(trangThai);
    }

    @GetMapping({"/api/admin/reservations", "/admin/reservations"})
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS')")
    public List<Map<String, Object>> danhSachGiuCho(@RequestParam(value = "status", required = false) String trangThai) {
        return dichVuBaoCao.layDanhSachGiuChoQuanTri(trangThai);
    }

    @GetMapping({"/api/admin/audit-logs", "/admin/audit-logs"})
    @PreAuthorize("hasRole('ADMIN')")
    public List<Map<String, Object>> nhatKyKiemToan(
            @RequestParam(value = "limit", defaultValue = "100") int gioiHan,
            @RequestParam(value = "action", required = false) String hanhDong
    ) {
        return dichVuBaoCao.layNhatKyKiemToan(gioiHan, hanhDong);
    }

    @GetMapping("/api/reporting/summary")
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','SALES_SUPPORT','OPERATIONS')")
    public Map<String, Object> tongHopBaoCao(
            @RequestParam(value = "campaignId", required = false) Long maChienDich,
            @RequestParam(value = "supplierCode", required = false) String maNhaCungCap
    ) {
        return dichVuBaoCao.layTongHopBaoCao(maChienDich, maNhaCungCap);
    }

    @GetMapping("/api/reporting/reconcile")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS')")
    public Map<String, Object> doiSoatTonKho() {
        return dichVuBaoCao.doiSoatTonKho();
    }

    @GetMapping("/api/reporting/export")
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANDISER','OPERATIONS')")
    public ResponseEntity<byte[]> xuatBaoCao(
            @RequestParam(value = "format", defaultValue = "xlsx") String dinhDang,
            @RequestParam(value = "campaignId", required = false) Long maChienDich,
            @RequestParam(value = "supplierCode", required = false) String maNhaCungCap
    ) {
        if ("csv".equalsIgnoreCase(dinhDang)) {
            byte[] duLieuCsv = dichVuBaoCao.xuatBaoCaoCsv(maChienDich, maNhaCungCap);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=efss-flash-sale-report.csv")
                    .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                    .body(duLieuCsv);
        }
        byte[] duLieuExcel = dichVuBaoCao.xuatBaoCaoExcel(maChienDich, maNhaCungCap);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=efss-flash-sale-report.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(duLieuExcel);
    }
}
