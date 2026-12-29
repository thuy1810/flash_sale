package com.efss.dungchung;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Bộ xử lý ngoại lệ toàn cục chuyển mọi lỗi hệ thống về định dạng JSON thống nhất.
 */
@RestControllerAdvice
public class BoXuLyNgoaiLeToanCuc {
    private static final Logger nhatKy = LoggerFactory.getLogger(BoXuLyNgoaiLeToanCuc.class);

    @ExceptionHandler(NgoaiLeEfss.class)
    public ResponseEntity<Map<String, Object>> xuLyNgoaiLeEfss(NgoaiLeEfss ngoaiLe) {
        return taoPhanHoi(ngoaiLe.layTrangThaiHttp(), ngoaiLe.layMaLoi(), ngoaiLe.getMessage(), ngoaiLe.coYeuCauCaptcha());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> xuLyLoiKiemTraDuLieu(MethodArgumentNotValidException ngoaiLe) {
        String chiTiet = ngoaiLe.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return taoPhanHoi(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                chiTiet.isBlank() ? "Dữ liệu đầu vào không hợp lệ" : chiTiet, false);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> xuLyTuChoiTruyCap(AccessDeniedException ngoaiLe) {
        return taoPhanHoi(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "Bạn không có quyền thực hiện chức năng này (RBAC)", false);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> xuLyLoiXacThuc(AuthenticationException ngoaiLe) {
        return taoPhanHoi(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                "Vui lòng đăng nhập để tiếp tục", false);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> xuLyThamSoKhongHopLe(IllegalArgumentException ngoaiLe) {
        return taoPhanHoi(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", ngoaiLe.getMessage(), false);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> xuLyLoiHeThong(Exception ngoaiLe) {
        nhatKy.error("Lỗi hệ thống chưa được xử lý: {}", ngoaiLe.getMessage(), ngoaiLe);
        return taoPhanHoi(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "Hệ thống gặp sự cố tạm thời, vui lòng thử lại sau", false);
    }

    private ResponseEntity<Map<String, Object>> taoPhanHoi(HttpStatus trangThai, String maLoi, String thongDiep, boolean yeuCauCaptcha) {
        Map<String, Object> noiDung = new LinkedHashMap<>();
        noiDung.put("statusCode", trangThai.value());
        noiDung.put("error", trangThai.getReasonPhrase());
        noiDung.put("code", maLoi);
        noiDung.put("message", thongDiep);
        if (yeuCauCaptcha) {
            noiDung.put("requireCaptcha", true);
        }
        noiDung.put("timestamp", Instant.now().toString());
        return ResponseEntity.status(trangThai).body(noiDung);
    }
}
