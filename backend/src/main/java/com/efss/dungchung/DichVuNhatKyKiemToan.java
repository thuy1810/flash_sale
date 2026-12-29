package com.efss.dungchung;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Dịch vụ ghi nhận và tra cứu nhật ký kiểm toán các thao tác quản trị và mua hàng.
 */
@Service
public class DichVuNhatKyKiemToan {
    private final KhoLuuTruNhatKyKiemToan khoLuuTru;
    private final ObjectMapper boChuyenDoiJson;

    public DichVuNhatKyKiemToan(KhoLuuTruNhatKyKiemToan khoLuuTru, ObjectMapper boChuyenDoiJson) {
        this.khoLuuTru = khoLuuTru;
        this.boChuyenDoiJson = boChuyenDoiJson;
    }

    /** Ghi một dòng nhật ký kiểm toán trong cùng giao dịch hiện tại. */
    @Transactional(propagation = Propagation.REQUIRED)
    public void ghiNhatKy(Long maNguoiDung, Long maChienDich, String hanhDong, String loaiTaiNguyen,
                          String maTaiNguyen, Object duLieuCu, Object duLieuMoi, String ghiChu) {
        ThucTheNhatKyKiemToan banGhi = new ThucTheNhatKyKiemToan();
        banGhi.datMaNguoiDung(maNguoiDung);
        banGhi.datMaChienDich(maChienDich);
        banGhi.datHanhDong(hanhDong);
        banGhi.datLoaiTaiNguyen(loaiTaiNguyen);
        banGhi.datMaTaiNguyen(maTaiNguyen);
        banGhi.datDuLieuCu(chuyenSangJson(duLieuCu));
        banGhi.datDuLieuMoi(chuyenSangJson(duLieuMoi));
        banGhi.datGhiChu(ghiChu);
        banGhi.datThoiDiemTao(Instant.now());
        khoLuuTru.save(banGhi);
    }

    /** Lấy danh sách nhật ký kiểm toán gần nhất, có hỗ trợ lọc theo loại hành động. */
    public List<ThucTheNhatKyKiemToan> layGanDay(int gioiHan, String hanhDong) {
        var phanTrang = PageRequest.of(0, Math.min(Math.max(gioiHan, 1), 200));
        if (hanhDong != null && !hanhDong.isBlank() && !"ALL".equalsIgnoreCase(hanhDong)) {
            return khoLuuTru.findByHanhDongOrderByThoiDiemTaoDesc(hanhDong, phanTrang);
        }
        return khoLuuTru.findByOrderByThoiDiemTaoDesc(phanTrang);
    }

    private String chuyenSangJson(Object giaTri) {
        if (giaTri == null) return null;
        if (giaTri instanceof String chuoi) return chuoi;
        try {
            return boChuyenDoiJson.writeValueAsString(giaTri);
        } catch (Exception ngoaiLe) {
            return String.valueOf(giaTri);
        }
    }
}
