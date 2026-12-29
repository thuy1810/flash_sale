package com.efss.dungchung;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Dịch vụ khóa phân tán cho các tác vụ nền (tránh chạy trùng lặp giữa nhiều bản sao máy chủ).
 * Dùng Redis SET NX EX khi bật Redis, tự động dự phòng sang ReentrantLock nội bộ.
 */
@Service
public class DichVuKhoaPhanTan {
    private final StringRedisTemplate mauRedis;
    private final boolean batRedis;
    private final Map<String, ReentrantLock> cacKhoaCucBo = new ConcurrentHashMap<>();

    public DichVuKhoaPhanTan(
            ObjectProvider<StringRedisTemplate> boCungCapRedis,
            @Value("${efss.redis.enabled:false}") boolean batRedis
    ) {
        this.mauRedis = boCungCapRedis.getIfAvailable();
        this.batRedis = batRedis;
    }

    /** Thực thi tác vụ nếu giành được khóa phân tán theo khóa định danh và thời hạn TTL. */
    public boolean thucThiVoiKhoa(String tenKhoa, Duration thoiHan, Runnable tacVu) {
        if (batRedis && mauRedis != null) {
            String maPhienKhoa = UUID.randomUUID().toString();
            try {
                Boolean daGiuKhoa = mauRedis.opsForValue().setIfAbsent("lock:" + tenKhoa, maPhienKhoa, thoiHan);
                if (Boolean.TRUE.equals(daGiuKhoa)) {
                    try {
                        tacVu.run();
                    } finally {
                        String giaTriHienTai = mauRedis.opsForValue().get("lock:" + tenKhoa);
                        if (maPhienKhoa.equals(giaTriHienTai)) {
                            mauRedis.delete("lock:" + tenKhoa);
                        }
                    }
                    return true;
                }
                return false;
            } catch (Exception ignored) {
                // Tự động chuyển sang khóa cục bộ nếu Redis không khả dụng
            }
        }

        ReentrantLock khoaCucBo = cacKhoaCucBo.computeIfAbsent(tenKhoa, k -> new ReentrantLock());
        if (!khoaCucBo.tryLock()) {
            return false;
        }
        try {
            tacVu.run();
            return true;
        } finally {
            khoaCucBo.unlock();
        }
    }
}
