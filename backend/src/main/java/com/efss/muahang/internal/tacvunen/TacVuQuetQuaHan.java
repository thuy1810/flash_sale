package com.efss.muahang.internal.tacvunen;

import com.efss.donhang.CongGiaoTiepDonHang;
import com.efss.donhang.DuLieuDonHang;
import com.efss.dungchung.DichVuKhoaPhanTan;
import com.efss.muahang.internal.dichvu.DichVuMuaHang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Tác vụ nền quét đơn hàng và phiên giữ chỗ quá hạn (BR-08, NFR-21, R-03):
 * Chạy mỗi 10 giây dưới Khóa phân tán để thu hồi phiên giữ hàng 10 phút trong <= 30 giây
 * và tuyệt đối không chạy trùng lặp giữa nhiều bản sao máy chủ.
 */
@Component
public class TacVuQuetQuaHan {
    private static final Logger nhatKy = LoggerFactory.getLogger(TacVuQuetQuaHan.class);

    private final CongGiaoTiepDonHang congDonHang;
    private final DichVuMuaHang dichVuMuaHang;
    private final DichVuKhoaPhanTan dichVuKhoa;

    public TacVuQuetQuaHan(
            CongGiaoTiepDonHang congDonHang,
            DichVuMuaHang dichVuMuaHang,
            DichVuKhoaPhanTan dichVuKhoa
    ) {
        this.congDonHang = congDonHang;
        this.dichVuMuaHang = dichVuMuaHang;
        this.dichVuKhoa = dichVuKhoa;
    }

    @Scheduled(fixedDelayString = "${efss.reservation.expiration-poll-ms:10000}")
    public void quetDonQuaHanDinhKy() {
        quetDonQuaHanNgay();
    }

    /** Thực thi quét và thu hồi ngay lập tức các đơn hàng PENDING_PAYMENT đã quá hạn. */
    public int quetDonQuaHanNgay() {
        final int[] soLuongDaQuet = {0};
        dichVuKhoa.thucThiVoiKhoa("worker:order-expiration", Duration.ofSeconds(15), () -> {
            List<DuLieuDonHang> danhSachQuaHan = congDonHang.timDonChoThanhToanQuaHan(Instant.now());
            if (danhSachQuaHan.isEmpty()) return;
            nhatKy.info("TacVuQuetQuaHan phát hiện {} đơn hàng PENDING_PAYMENT đã quá hạn", danhSachQuaHan.size());
            for (DuLieuDonHang donHang : danhSachQuaHan) {
                try {
                    if (dichVuMuaHang.hetHanDonHangNguyenTu(donHang.maDonHang())) {
                        soLuongDaQuet[0]++;
                    }
                } catch (Exception ngoaiLe) {
                    nhatKy.error("Không thể hết hạn đơn hàng #{}: {}", donHang.maDonHang(), ngoaiLe.getMessage());
                }
            }
        });
        return soLuongDaQuet[0];
    }
}
