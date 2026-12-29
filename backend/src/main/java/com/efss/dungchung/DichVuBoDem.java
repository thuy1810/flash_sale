package com.efss.dungchung;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Dịch vụ bộ đệm đọc theo mẫu Cache-Aside (ưu tiên Redis 7, tự động dự phòng sang bộ nhớ RAM).
 * Tích hợp khóa chống dội tải (single-flight) và xóa đệm sau khi giao dịch DB cam kết thành công.
 */
@Service
public class DichVuBoDem {
    private static final Logger nhatKy = LoggerFactory.getLogger(DichVuBoDem.class);

    private record MucBoDemCucBo(String chuoiJson, long hetHanLucMs) {}
    public record KetQuaBoDem<T>(T giaTri, boolean trungDem) {}

    private final StringRedisTemplate mauRedis;
    private final ObjectMapper boChuyenDoiJson;
    private final boolean batRedis;
    private final long thoiGianSongMacDinhGiay;
    private final Map<String, MucBoDemCucBo> boDemCucBo = new ConcurrentHashMap<>();
    private final Map<String, Object> khoaTheoKhoa = new ConcurrentHashMap<>();
    private final AtomicLong soLuotTrung = new AtomicLong(0);
    private final AtomicLong soLuotTruot = new AtomicLong(0);
    private final Counter boDemTrung;
    private final Counter boDemTruot;

    public DichVuBoDem(
            ObjectProvider<StringRedisTemplate> boCungCapRedis,
            ObjectMapper boChuyenDoiJson,
            MeterRegistry soDangKyChiSo,
            @Value("${efss.redis.enabled:false}") boolean batRedis,
            @Value("${efss.redis.cache-ttl-seconds:30}") long thoiGianSongMacDinhGiay
    ) {
        this.mauRedis = boCungCapRedis.getIfAvailable();
        this.boChuyenDoiJson = boChuyenDoiJson;
        this.batRedis = batRedis;
        this.thoiGianSongMacDinhGiay = thoiGianSongMacDinhGiay;
        this.boDemTrung = Counter.builder("efss.cache.hits").register(soDangKyChiSo);
        this.boDemTruot = Counter.builder("efss.cache.misses").register(soDangKyChiSo);
    }

    public <T> Optional<T> lay(String khoa, TypeReference<T> kieuThamChieu) {
        String duLieuTho = docTho(khoa);
        if (duLieuTho == null) {
            soLuotTruot.incrementAndGet();
            boDemTruot.increment();
            return Optional.empty();
        }
        try {
            T ketQua = boChuyenDoiJson.readValue(duLieuTho, kieuThamChieu);
            soLuotTrung.incrementAndGet();
            boDemTrung.increment();
            return Optional.of(ketQua);
        } catch (Exception ngoaiLe) {
            nhatKy.warn("Không thể giải mã bộ đệm cho khóa '{}': {}", khoa, ngoaiLe.getMessage());
            xoa(khoa);
            soLuotTruot.incrementAndGet();
            boDemTruot.increment();
            return Optional.empty();
        }
    }

    /** Đọc từ bộ đệm hoặc tải một lần duy nhất (chống cache stampede khi Flash Sale mở bán). */
    public <T> KetQuaBoDem<T> layHoacTai(String khoa, TypeReference<T> kieuThamChieu, Supplier<T> hamTai) {
        Optional<T> trungNhanh = thuDoc(khoa, kieuThamChieu);
        if (trungNhanh.isPresent()) {
            soLuotTrung.incrementAndGet();
            boDemTrung.increment();
            return new KetQuaBoDem<>(trungNhanh.get(), true);
        }
        Object khoaDon = khoaTheoKhoa.computeIfAbsent(khoa, k -> new Object());
        synchronized (khoaDon) {
            Optional<T> kiemTraLanHai = thuDoc(khoa, kieuThamChieu);
            if (kiemTraLanHai.isPresent()) {
                soLuotTrung.incrementAndGet();
                boDemTrung.increment();
                return new KetQuaBoDem<>(kiemTraLanHai.get(), true);
            }
            soLuotTruot.incrementAndGet();
            boDemTruot.increment();
            T duLieuMoi = hamTai.get();
            luu(khoa, duLieuMoi);
            return new KetQuaBoDem<>(duLieuMoi, false);
        }
    }

    public void luu(String khoa, Object giaTri) {
        luu(khoa, giaTri, thoiGianSongMacDinhGiay);
    }

    public void luu(String khoa, Object giaTri, long thoiGianSongGiay) {
        try {
            String chuoiJson = boChuyenDoiJson.writeValueAsString(giaTri);
            if (batRedis && mauRedis != null) {
                try {
                    mauRedis.opsForValue().set(khoa, chuoiJson, Duration.ofSeconds(thoiGianSongGiay));
                    return;
                } catch (Exception ignored) {
                }
            }
            boDemCucBo.put(khoa, new MucBoDemCucBo(chuoiJson, System.currentTimeMillis() + thoiGianSongGiay * 1000L));
        } catch (Exception ngoaiLe) {
            nhatKy.warn("Không thể ghi bộ đệm cho khóa '{}': {}", khoa, ngoaiLe.getMessage());
        }
    }

    /** Xóa các khóa đệm theo tiền tố ngay sau khi giao dịch CSDL cam kết thành công. */
    public void xoaSauKhiCamKet(String... cacTienTo) {
        if (cacTienTo == null || cacTienTo.length == 0) return;
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    for (String tienTo : cacTienTo) {
                        xoaTheoTienTo(tienTo);
                    }
                }
            });
        } else {
            for (String tienTo : cacTienTo) {
                xoaTheoTienTo(tienTo);
            }
        }
    }

    private <T> Optional<T> thuDoc(String khoa, TypeReference<T> kieuThamChieu) {
        String duLieuTho = docTho(khoa);
        if (duLieuTho == null) return Optional.empty();
        try {
            return Optional.of(boChuyenDoiJson.readValue(duLieuTho, kieuThamChieu));
        } catch (Exception ngoaiLe) {
            nhatKy.warn("Không thể đọc bộ đệm cho khóa '{}': {}", khoa, ngoaiLe.getMessage());
            xoa(khoa);
            return Optional.empty();
        }
    }

    public void xoa(String khoa) {
        boDemCucBo.remove(khoa);
        if (batRedis && mauRedis != null) {
            try {
                mauRedis.delete(khoa);
            } catch (Exception ignored) {
            }
        }
    }

    public void xoaTheoTienTo(String tienTo) {
        boDemCucBo.keySet().removeIf(k -> k.startsWith(tienTo));
        if (batRedis && mauRedis != null) {
            try {
                var cacKhoa = mauRedis.keys(tienTo + "*");
                if (cacKhoa != null && !cacKhoa.isEmpty()) {
                    mauRedis.delete(cacKhoa);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public boolean kiemTraRedisKhaDung() {
        if (!batRedis || mauRedis == null) return false;
        try {
            String phanHoi = mauRedis.getConnectionFactory().getConnection().ping();
            return "PONG".equalsIgnoreCase(phanHoi);
        } catch (Exception ngoaiLe) {
            return false;
        }
    }

    public Map<String, Object> layThongKe() {
        long trung = soLuotTrung.get();
        long truot = soLuotTruot.get();
        long tong = trung + truot;
        double tyLeTrung = tong == 0 ? 100.0 : Math.round((trung * 10000.0) / tong) / 100.0;
        return Map.of(
                "backend", kiemTraRedisKhaDung() ? "REDIS_7" : "IN_MEMORY_FALLBACK",
                "redisEnabled", batRedis,
                "redisHealthy", kiemTraRedisKhaDung(),
                "hits", trung,
                "misses", truot,
                "hitRatePercent", tyLeTrung
        );
    }

    private String docTho(String khoa) {
        if (batRedis && mauRedis != null) {
            try {
                return mauRedis.opsForValue().get(khoa);
            } catch (Exception ignored) {
            }
        }
        MucBoDemCucBo muc = boDemCucBo.get(khoa);
        if (muc == null) return null;
        if (System.currentTimeMillis() > muc.hetHanLucMs()) {
            boDemCucBo.remove(khoa);
            return null;
        }
        return muc.chuoiJson();
    }
}
