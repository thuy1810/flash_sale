package com.efss.dungchung;

import org.springframework.http.HttpStatus;

/**
 * Ngoại lệ nghiệp vụ chuẩn hóa của hệ thống EFSS kèm mã HTTP, mã lỗi và cờ yêu cầu CAPTCHA.
 */
public class NgoaiLeEfss extends RuntimeException {
    private final HttpStatus trangThaiHttp;
    private final String maLoi;
    private final boolean yeuCauCaptcha;

    public NgoaiLeEfss(HttpStatus trangThaiHttp, String maLoi, String thongDiep) {
        this(trangThaiHttp, maLoi, thongDiep, false);
    }

    public NgoaiLeEfss(HttpStatus trangThaiHttp, String maLoi, String thongDiep, boolean yeuCauCaptcha) {
        super(thongDiep);
        this.trangThaiHttp = trangThaiHttp;
        this.maLoi = maLoi;
        this.yeuCauCaptcha = yeuCauCaptcha;
    }

    public HttpStatus layTrangThaiHttp() { return trangThaiHttp; }
    public String layMaLoi() { return maLoi; }
    public boolean coYeuCauCaptcha() { return yeuCauCaptcha; }

    public static NgoaiLeEfss yeuCauKhongHopLe(String thongDiep) {
        return new NgoaiLeEfss(HttpStatus.BAD_REQUEST, "BAD_REQUEST", thongDiep);
    }

    public static NgoaiLeEfss yeuCauKhongHopLe(String maLoi, String thongDiep) {
        return new NgoaiLeEfss(HttpStatus.BAD_REQUEST, maLoi, thongDiep);
    }

    public static NgoaiLeEfss chuaDangNhap(String thongDiep) {
        return new NgoaiLeEfss(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", thongDiep);
    }

    public static NgoaiLeEfss khongCoQuyen(String thongDiep) {
        return new NgoaiLeEfss(HttpStatus.FORBIDDEN, "FORBIDDEN", thongDiep);
    }

    public static NgoaiLeEfss khongTimThay(String thongDiep) {
        return new NgoaiLeEfss(HttpStatus.NOT_FOUND, "NOT_FOUND", thongDiep);
    }

    public static NgoaiLeEfss xungDot(String thongDiep) {
        return new NgoaiLeEfss(HttpStatus.CONFLICT, "CONFLICT", thongDiep);
    }

    public static NgoaiLeEfss vuotGioiHanTanSuat(String thongDiep, boolean yeuCauCaptcha) {
        return new NgoaiLeEfss(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED", thongDiep, yeuCauCaptcha);
    }

    public static NgoaiLeEfss dichVuTamNgung(String maLoi, String thongDiep) {
        return new NgoaiLeEfss(HttpStatus.SERVICE_UNAVAILABLE, maLoi, thongDiep);
    }
}
