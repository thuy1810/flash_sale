package com.efss.dungchung;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Dịch vụ giới hạn tần suất theo cửa sổ trượt (<= 5 req/s mỗi tài khoản, <= 20 req/s mỗi IP).
 * Sử dụng Redis khi khả dụng, tự động dự phòng sang cửa sổ trượt trong bộ nhớ RAM.
 */
@Service
public class DichVuGioiHanTanSuat {
    private final StringRedisTemplate mauRedis;
    private final boolean batRedis;
    private final int toiDaMoiGiayNguoiDung;
    private final int toiDaMoiGiayIp;
    private final boolean dangBat;
    private final Map<String, Deque<Long>> cuaSoCucBo = new ConcurrentHashMap<>();
    private final AtomicLong soLuotBiChan = new AtomicLong(0);
    private final Counter boDemBiChan;

    public DichVuGioiHanTanSuat(
            ObjectProvider<StringRedisTemplate> boCungCapRedis,
            MeterRegistry soDangKyChiSo,
            @Value("${efss.redis.enabled:false}") boolean batRedis,
            @Value("${efss.rate-limit.enabled:true}") boolean dangBat,
            @Value("${efss.rate-limit.max-per-second-user:5}") int toiDaMoiGiayNguoiDung,
            @Value("${efss.rate-limit.max-per-second-ip:20}") int toiDaMoiGiayIp
    ) {
        this.mauRedis = boCungCapRedis.getIfAvailable();
        this.batRedis = batRedis;
        this.dangBat = dangBat;
        this.toiDaMoiGiayNguoiDung = toiDaMoiGiayNguoiDung;
        this.toiDaMoiGiayIp = toiDaMoiGiayIp;
        this.boDemBiChan = Counter.builder("efss.ratelimit.blocked").register(soDangKyChiSo);
    }

    public boolean choPhepTheoIp(String diaChiIp) {
        if (!dangBat) return true;
        boolean hopLe = kiemTraGioiHan("rl:ip:" + diaChiIp, toiDaMoiGiayIp);
        if (!hopLe) ghiNhanBiChan();
        return hopLe;
    }

    public boolean choPhepTheoNguoiDung(Long maNguoiDung) {
        if (!dangBat || maNguoiDung == null) return true;
        boolean hopLe = kiemTraGioiHan("rl:user:" + maNguoiDung, toiDaMoiGiayNguoiDung);
        if (!hopLe) ghiNhanBiChan();
        return hopLe;
    }

    public long laySoLuotBiChan() {
        return soLuotBiChan.get();
    }

    public void datLaiChoKiemThu() {
        cuaSoCucBo.clear();
    }

    private void ghiNhanBiChan() {
        soLuotBiChan.incrementAndGet();
        boDemBiChan.increment();
    }

    private boolean kiemTraGioiHan(String khoa, int gioiHan) {
        if (batRedis && mauRedis != null) {
            try {
                long mocGiay = System.currentTimeMillis() / 1000L;
                String khoaRedis = khoa + ":" + mocGiay;
                Long soDem = mauRedis.opsForValue().increment(khoaRedis);
                if (soDem != null && soDem == 1L) {
                    mauRedis.expire(khoaRedis, Duration.ofSeconds(2));
                }
                return soDem == null || soDem <= gioiHan;
            } catch (Exception ignored) {
                // Tự động chuyển sang bộ đếm cục bộ
            }
        }
        long hienTai = System.currentTimeMillis();
        Deque<Long> cuaSo = cuaSoCucBo.computeIfAbsent(khoa, k -> new ArrayDeque<>());
        synchronized (cuaSo) {
            while (!cuaSo.isEmpty() && hienTai - cuaSo.peekFirst() >= 1000L) {
                cuaSo.pollFirst();
            }
            if (cuaSo.size() >= gioiHan) {
                return false;
            }
            cuaSo.addLast(hienTai);
            return true;
        }
    }
}
