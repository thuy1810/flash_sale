package com.efss.dungchung;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dịch vụ tạo và xác minh câu hỏi CAPTCHA ký chữ ký HMAC-SHA256 nhằm chống bot săn hàng.
 */
@Service
public class DichVuCaptcha {
    private final String khoaBiMat;
    private final SecureRandom boSinhNgauNhien = new SecureRandom();
    private final Set<String> danhSachMaDaDung = ConcurrentHashMap.newKeySet();

    public DichVuCaptcha(@Value("${efss.jwt.secret}") String khoaBiMat) {
        this.khoaBiMat = khoaBiMat;
    }

    /** Tạo thử thách phép cộng đơn giản kèm token ký HMAC có hiệu lực 180 giây. */
    public Map<String, Object> taoThuThach() {
        int soThuNhat = 2 + boSinhNgauNhien.nextInt(15);
        int soThuHai = 1 + boSinhNgauNhien.nextInt(12);
        int dapAn = soThuNhat + soThuHai;
        long hetHanLuc = Instant.now().plusSeconds(180).getEpochSecond();
        String chuoiNgauNhien = Long.toHexString(boSinhNgauNhien.nextLong());
        String noiDung = dapAn + ":" + hetHanLuc + ":" + chuoiNgauNhien;
        String chuKy = tinhHmac(noiDung);
        String maCaptcha = Base64.getUrlEncoder().withoutPadding()
                .encodeToString((noiDung + ":" + chuKy).getBytes(StandardCharsets.UTF_8));
        return Map.of(
                "captchaToken", maCaptcha,
                "question", soThuNhat + " + " + soThuHai + " = ?",
                "expiresInSeconds", 180
        );
    }

    /** Xác minh câu trả lời CAPTCHA và đánh dấu đã dùng (chống phát lại). */
    public boolean xacMinh(String maCaptcha, String cauTraLoiNguoiDung) {
        if (maCaptcha == null || maCaptcha.isBlank() || cauTraLoiNguoiDung == null || cauTraLoiNguoiDung.isBlank()) {
            return false;
        }
        if (danhSachMaDaDung.contains(maCaptcha)) {
            return false;
        }
        try {
            String daGiaiMa = new String(Base64.getUrlDecoder().decode(maCaptcha), StandardCharsets.UTF_8);
            String[] cacPhan = daGiaiMa.split(":");
            if (cacPhan.length != 4) return false;
            String dapAnDung = cacPhan[0];
            long hetHanLuc = Long.parseLong(cacPhan[1]);
            String chuoiNgauNhien = cacPhan[2];
            String chuKy = cacPhan[3];
            if (Instant.now().getEpochSecond() > hetHanLuc) return false;
            String chuKyKyVong = tinhHmac(dapAnDung + ":" + hetHanLuc + ":" + chuoiNgauNhien);
            if (!chuKyKyVong.equals(chuKy)) return false;
            if (!dapAnDung.equals(cauTraLoiNguoiDung.trim())) return false;
            danhSachMaDaDung.add(maCaptcha);
            return true;
        } catch (Exception ngoaiLe) {
            return false;
        }
    }

    private String tinhHmac(String duLieu) {
        try {
            Mac boKy = Mac.getInstance("HmacSHA256");
            boKy.init(new SecretKeySpec(khoaBiMat.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(boKy.doFinal(duLieu.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ngoaiLe) {
            throw new IllegalStateException("Lỗi tạo chữ ký HMAC cho CAPTCHA", ngoaiLe);
        }
    }
}
