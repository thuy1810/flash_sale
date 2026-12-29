package com.efss.thanhtoan.internal.tichhop;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Bộ chuyển đổi cổng thanh toán giả lập được bảo vệ bởi Resilience4j Circuit Breaker (QAS-04, NFR-12, AS-02).
 * Mô phỏng các kịch bản SUCCESS, FAILED, TIMEOUT_ERROR và sự cố gián đoạn cổng toàn cục mà không ảnh hưởng luồng xem/giữ hàng.
 */
@Component
public class BoChuyenDoiThanhToanGiaLap implements CongKetNoiThanhToan {
    private static final Logger nhatKy = LoggerFactory.getLogger(BoChuyenDoiThanhToanGiaLap.class);
    private final AtomicBoolean batGiaLapSuCo = new AtomicBoolean(false);
    private final AtomicInteger doTreGiaLapMs = new AtomicInteger(0);

    @Override
    @CircuitBreaker(name = "paymentGateway", fallbackMethod = "duPhongThuTien")
    public KetQuaThuTienCong thuTien(Long maDonHang, BigDecimal soTien, String khoaChongTrung, String cheDoGiaLap) {
        int doTre = doTreGiaLapMs.get();
        if (doTre > 0) {
            try {
                Thread.sleep(Math.min(doTre, 4000));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }

        if (batGiaLapSuCo.get() || "TIMEOUT_ERROR".equalsIgnoreCase(cheDoGiaLap)) {
            nhatKy.warn("BoChuyenDoiThanhToanGiaLap: giả lập cổng thanh toán quá thời gian/sự cố cho đơn hàng #{}", maDonHang);
            throw new IllegalStateException("Cổng thanh toán bên thứ ba không phản hồi (Timeout/Outage)");
        }

        if ("FAILED".equalsIgnoreCase(cheDoGiaLap)) {
            return new KetQuaThuTienCong(
                    true, false, false, khoaChongTrung,
                    "Ngân hàng/Ví điện tử từ chối giao dịch (Số dư không đủ hoặc thẻ bị từ chối)"
            );
        }

        return new KetQuaThuTienCong(
                true, true, false, khoaChongTrung,
                "Cổng thanh toán xác nhận giao dịch thành công"
        );
    }

    @SuppressWarnings("unused")
    public KetQuaThuTienCong duPhongThuTien(
            Long maDonHang, BigDecimal soTien, String khoaChongTrung, String cheDoGiaLap, Throwable ngoaiLe) {
        boolean ngatMachDangMo = ngoaiLe instanceof CallNotPermittedException;
        nhatKy.warn("Kích hoạt dự phòng CircuitBreaker thanh toán cho đơn hàng #{} (ngatMachDangMo={}): {}",
                maDonHang, ngatMachDangMo, ngoaiLe.getMessage());
        return new KetQuaThuTienCong(
                false, false, ngatMachDangMo, khoaChongTrung,
                ngatMachDangMo
                        ? "Cổng thanh toán đang tạm ngắt mạch bảo vệ (Circuit Breaker OPEN). Đơn hàng vẫn được giữ trong 10 phút để bạn thử lại!"
                        : "Cổng thanh toán tạm thời gián đoạn. Đơn hàng vẫn được giữ ở trạng thái Chờ thanh toán trong hạn 10 phút."
        );
    }

    @Override
    public void cauHinhGiaLap(boolean batGiaLapSuCo, int doTreGiaLapMs) {
        this.batGiaLapSuCo.set(batGiaLapSuCo);
        this.doTreGiaLapMs.set(Math.max(0, doTreGiaLapMs));
    }

    @Override
    public boolean dangGiaLapSuCo() {
        return batGiaLapSuCo.get();
    }

    @Override
    public int layDoTreGiaLapMs() {
        return doTreGiaLapMs.get();
    }
}
