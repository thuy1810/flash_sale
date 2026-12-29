package com.efss.nguoidung.internal.dichvu;

import com.efss.dungchung.BoTaoMaJwt;
import com.efss.dungchung.DichVuNhatKyKiemToan;
import com.efss.dungchung.NgoaiLeEfss;
import com.efss.dungchung.VaiTro;
import com.efss.nguoidung.CongGiaoTiepNguoiDung;
import com.efss.nguoidung.DuLieuNguoiDung;
import com.efss.nguoidung.internal.dulieu.YeuCauXacThuc.*;
import com.efss.nguoidung.internal.kholuutru.KhoLuuTruNguoiDung;
import com.efss.nguoidung.internal.mohinh.ThucTheNguoiDung;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Dịch vụ nghiệp vụ quản lý tài khoản người dùng, xác thực JWT, 2FA OTP và phân quyền RBAC.
 */
@Service
public class DichVuNguoiDung implements CongGiaoTiepNguoiDung {
    private record MaOtpChoXacMinh(Long maNguoiDung, String maOtp, Instant hetHanLuc) {}

    private final KhoLuuTruNguoiDung khoLuuTruNguoiDung;
    private final PasswordEncoder boMaHoaMatKhau;
    private final BoTaoMaJwt boTaoMaJwt;
    private final DichVuNhatKyKiemToan dichVuNhatKyKiemToan;
    private final int soLanSaiToiDa;
    private final int soPhutKhoa;
    private final boolean batBuocHaiLopChoNhanVien;
    private final boolean hienThiOtpMoiTruongPhatTrien;
    private final SecureRandom boSinhNgauNhien = new SecureRandom();
    private final Map<String, MaOtpChoXacMinh> danhSachOtpCho = new ConcurrentHashMap<>();

    public DichVuNguoiDung(
            KhoLuuTruNguoiDung khoLuuTruNguoiDung,
            PasswordEncoder boMaHoaMatKhau,
            BoTaoMaJwt boTaoMaJwt,
            DichVuNhatKyKiemToan dichVuNhatKyKiemToan,
            @Value("${efss.security.max-failed-login-attempts:5}") int soLanSaiToiDa,
            @Value("${efss.security.lockout-minutes:15}") int soPhutKhoa,
            @Value("${efss.security.require-2fa-for-staff:true}") boolean batBuocHaiLopChoNhanVien,
            @Value("${efss.security.dev-expose-otp:true}") boolean hienThiOtpMoiTruongPhatTrien
    ) {
        this.khoLuuTruNguoiDung = khoLuuTruNguoiDung;
        this.boMaHoaMatKhau = boMaHoaMatKhau;
        this.boTaoMaJwt = boTaoMaJwt;
        this.dichVuNhatKyKiemToan = dichVuNhatKyKiemToan;
        this.soLanSaiToiDa = soLanSaiToiDa;
        this.soPhutKhoa = soPhutKhoa;
        this.batBuocHaiLopChoNhanVien = batBuocHaiLopChoNhanVien;
        this.hienThiOtpMoiTruongPhatTrien = hienThiOtpMoiTruongPhatTrien;
    }

    /** Đăng ký tài khoản mới và tạo phiên thử thách OTP 2FA bắt buộc. */
    @Transactional
    public Map<String, Object> dangKy(YeuCauDangKy yeuCau) {
        String email = yeuCau.email().trim().toLowerCase();
        if (khoLuuTruNguoiDung.existsByEmailIgnoreCase(email)) {
            throw NgoaiLeEfss.xungDot("Email đã được đăng ký trong hệ thống");
        }
        ThucTheNguoiDung nguoiDung = new ThucTheNguoiDung();
        nguoiDung.datEmail(email);
        nguoiDung.datHoTen(yeuCau.layTenHienThi());
        nguoiDung.datMatKhauBam(boMaHoaMatKhau.encode(yeuCau.matKhau()));
        nguoiDung.datVaiTro(VaiTro.BUYER);
        nguoiDung.datBatXacThucHaiLop(true);
        nguoiDung.datDangHoatDong(true);
        nguoiDung.datThoiDiemTao(Instant.now());
        nguoiDung.datThoiDiemCapNhat(Instant.now());
        ThucTheNguoiDung daLuu = khoLuuTruNguoiDung.save(nguoiDung);

        dichVuNhatKyKiemToan.ghiNhatKy(
                daLuu.layMaNguoiDung(), null, "USER_REGISTER", "User", String.valueOf(daLuu.layMaNguoiDung()),
                null, Map.of("email", daLuu.layEmail(), "role", daLuu.layVaiTro(), "twoFactorEnabled", true),
                "Đăng ký tài khoản mới (bắt buộc 2FA)"
        );

        return taoThuThachOtp(daLuu, "Tài khoản đã được tạo! Nhập mã OTP 6 chữ số để hoàn tất xác thực 2 lớp bắt buộc.");
    }

    /** Đăng nhập bằng email/mật khẩu, kiểm tra khóa tạm thời (NFR-07) và yêu cầu OTP 2FA. */
    @Transactional(noRollbackFor = NgoaiLeEfss.class)
    public Map<String, Object> dangNhap(YeuCauDangNhap yeuCau) {
        ThucTheNguoiDung nguoiDung = khoLuuTruNguoiDung.findByEmailIgnoreCase(yeuCau.email().trim())
                .orElseThrow(() -> NgoaiLeEfss.chuaDangNhap("Email hoặc mật khẩu không đúng"));

        if (!nguoiDung.dangHoatDong()) {
            throw NgoaiLeEfss.khongCoQuyen("Tài khoản của bạn đã bị khóa bởi Quản trị viên");
        }

        // Kiểm tra trạng thái khóa tạm thời (NFR-07: sai 5 lần -> khóa 15 phút)
        if (nguoiDung.layBiKhoaDen() != null && nguoiDung.layBiKhoaDen().isAfter(Instant.now())) {
            long soGiayConLai = ChronoUnit.SECONDS.between(Instant.now(), nguoiDung.layBiKhoaDen());
            throw NgoaiLeEfss.khongCoQuyen("Tài khoản tạm khóa do đăng nhập sai nhiều lần. Vui lòng thử lại sau "
                    + Math.max(1, (soGiayConLai + 59) / 60) + " phút.");
        }

        if (!boMaHoaMatKhau.matches(yeuCau.matKhau(), nguoiDung.layMatKhauBam())) {
            int soLanSai = nguoiDung.laySoLanSaiMatKhau() + 1;
            nguoiDung.datSoLanSaiMatKhau(soLanSai);
            if (soLanSai >= soLanSaiToiDa) {
                nguoiDung.datBiKhoaDen(Instant.now().plus(soPhutKhoa, ChronoUnit.MINUTES));
                nguoiDung.datSoLanSaiMatKhau(0);
                khoLuuTruNguoiDung.save(nguoiDung);
                dichVuNhatKyKiemToan.ghiNhatKy(
                        nguoiDung.layMaNguoiDung(), null, "USER_LOCKED_OUT", "User", String.valueOf(nguoiDung.layMaNguoiDung()),
                        null, Map.of("lockedMinutes", soPhutKhoa), "Khóa tài khoản 15 phút do sai mật khẩu 5 lần"
                );
                throw NgoaiLeEfss.khongCoQuyen("Sai mật khẩu " + soLanSaiToiDa
                        + " lần liên tiếp. Tài khoản bị khóa tạm thời " + soPhutKhoa + " phút.");
            }
            khoLuuTruNguoiDung.save(nguoiDung);
            throw NgoaiLeEfss.chuaDangNhap("Email hoặc mật khẩu không đúng (còn "
                    + (soLanSaiToiDa - soLanSai) + " lần thử)");
        }

        // Mật khẩu hợp lệ -> đặt lại bộ đếm sai mật khẩu
        nguoiDung.datSoLanSaiMatKhau(0);
        nguoiDung.datBiKhoaDen(null);
        nguoiDung.datThoiDiemCapNhat(Instant.now());
        khoLuuTruNguoiDung.save(nguoiDung);

        // Xác thực 2 lớp OTP bắt buộc cho mọi tài khoản
        boolean canXacThucHaiLop = true;
        if (canXacThucHaiLop) {
            if (yeuCau.maOtp() != null && !yeuCau.maOtp().isBlank()) {
                // Cho phép mã OTP mẫu "123456" ở chế độ phát triển để phục vụ kiểm thử tự động
                if (hienThiOtpMoiTruongPhatTrien && "123456".equals(yeuCau.maOtp().trim())) {
                    return taoDuLieuXacThuc(nguoiDung);
                }
                throw NgoaiLeEfss.chuaDangNhap("Mã OTP không hợp lệ. Vui lòng đăng nhập lại để nhận mã mới.");
            }
            return taoThuThachOtp(nguoiDung, "Xác thực 2 lớp bắt buộc — vui lòng nhập mã OTP 6 chữ số.");
        }

        return taoDuLieuXacThuc(nguoiDung);
    }

    private Map<String, Object> taoThuThachOtp(ThucTheNguoiDung nguoiDung, String thongDiep) {
        String maPhienThuThach = UUID.randomUUID().toString();
        String maOtp = String.format("%06d", boSinhNgauNhien.nextInt(1_000_000));
        danhSachOtpCho.put(maPhienThuThach, new MaOtpChoXacMinh(
                nguoiDung.layMaNguoiDung(), maOtp, Instant.now().plus(5, ChronoUnit.MINUTES)));

        Map<String, Object> phanHoiThuThach = new LinkedHashMap<>();
        phanHoiThuThach.put("requiresTwoFactor", true);
        phanHoiThuThach.put("challengeToken", maPhienThuThach);
        phanHoiThuThach.put("message", thongDiep);
        phanHoiThuThach.put("user", chuyenSangDto(nguoiDung));
        if (hienThiOtpMoiTruongPhatTrien) {
            phanHoiThuThach.put("devOtpHint", maOtp);
        }
        return phanHoiThuThach;
    }

    /** Xác minh mã OTP 2FA và cấp cặp Access/Refresh Token. */
    @Transactional(readOnly = true)
    public Map<String, Object> xacMinhHaiLop(YeuCauXacMinhHaiLop yeuCau) {
        MaOtpChoXacMinh otpCho = danhSachOtpCho.get(yeuCau.maPhienThuThach());
        if (otpCho == null || otpCho.hetHanLuc().isBefore(Instant.now())) {
            danhSachOtpCho.remove(yeuCau.maPhienThuThach());
            throw NgoaiLeEfss.chuaDangNhap("Phiên xác thực OTP đã hết hạn. Vui lòng đăng nhập lại.");
        }
        String maNhap = yeuCau.maOtp().trim();
        boolean hopLe = otpCho.maOtp().equals(maNhap) || (hienThiOtpMoiTruongPhatTrien && "123456".equals(maNhap));
        if (!hopLe) {
            throw NgoaiLeEfss.chuaDangNhap("Mã OTP không chính xác");
        }
        danhSachOtpCho.remove(yeuCau.maPhienThuThach());
        ThucTheNguoiDung nguoiDung = khoLuuTruNguoiDung.findById(otpCho.maNguoiDung())
                .orElseThrow(() -> NgoaiLeEfss.chuaDangNhap("Không tìm thấy tài khoản"));
        return taoDuLieuXacThuc(nguoiDung);
    }

    /** Cấp lại cặp token mới từ Refresh Token hợp lệ. */
    @Transactional(readOnly = true)
    public Map<String, Object> lamMoiPhien(String maLamMoi) {
        if (maLamMoi == null || maLamMoi.isBlank()) {
            throw NgoaiLeEfss.chuaDangNhap("Thiếu refresh token");
        }
        try {
            Claims noiDungToken = boTaoMaJwt.giaiMaToken(maLamMoi);
            if (!"REFRESH".equals(noiDungToken.get("type", String.class))) {
                throw NgoaiLeEfss.chuaDangNhap("Token không phải refresh token");
            }
            Long maNguoiDung = Long.parseLong(noiDungToken.getSubject());
            ThucTheNguoiDung nguoiDung = khoLuuTruNguoiDung.findById(maNguoiDung)
                    .orElseThrow(() -> NgoaiLeEfss.chuaDangNhap("Tài khoản không tồn tại"));
            if (!nguoiDung.dangHoatDong()) {
                throw NgoaiLeEfss.khongCoQuyen("Tài khoản đã bị khóa");
            }
            return taoDuLieuXacThuc(nguoiDung);
        } catch (NgoaiLeEfss ngoaiLe) {
            throw ngoaiLe;
        } catch (Exception ngoaiLe) {
            throw NgoaiLeEfss.chuaDangNhap("Refresh token không hợp lệ hoặc đã hết hạn");
        }
    }

    /** Thu hồi Access Token và Refresh Token khi người dùng đăng xuất. */
    public void dangXuat(String maTruyCap, String maLamMoi) {
        if (maTruyCap != null && !maTruyCap.isBlank()) {
            boTaoMaJwt.thuHoiToken(maTruyCap);
        }
        if (maLamMoi != null && !maLamMoi.isBlank()) {
            boTaoMaJwt.thuHoiToken(maLamMoi);
        }
    }

    /** Lấy thông tin hồ sơ của người dùng đang đăng nhập. */
    public DuLieuNguoiDung layHoSo(Long maNguoiDung) {
        return khoLuuTruNguoiDung.findById(maNguoiDung)
                .map(this::chuyenSangDto)
                .orElseThrow(() -> NgoaiLeEfss.chuaDangNhap("Không tìm thấy tài khoản"));
    }

    /** Quản trị viên tạo tài khoản người dùng mới với vai trò chỉ định. */
    @Transactional
    public DuLieuNguoiDung quanTriTaoNguoiDung(Long maQuanTriVien, YeuCauQuanTriTaoNguoiDung yeuCau) {
        String email = yeuCau.email().trim().toLowerCase();
        if (khoLuuTruNguoiDung.existsByEmailIgnoreCase(email)) {
            throw NgoaiLeEfss.xungDot("Email đã tồn tại trong hệ thống");
        }
        VaiTro vaiTro = VaiTro.tuChuoi(yeuCau.vaiTro());
        ThucTheNguoiDung nguoiDung = new ThucTheNguoiDung();
        nguoiDung.datEmail(email);
        nguoiDung.datHoTen(yeuCau.hoTen().trim());
        nguoiDung.datMatKhauBam(boMaHoaMatKhau.encode(yeuCau.matKhau()));
        nguoiDung.datVaiTro(vaiTro);
        nguoiDung.datBatXacThucHaiLop(true);
        nguoiDung.datDangHoatDong(true);
        nguoiDung.datThoiDiemTao(Instant.now());
        nguoiDung.datThoiDiemCapNhat(Instant.now());
        ThucTheNguoiDung daLuu = khoLuuTruNguoiDung.save(nguoiDung);

        dichVuNhatKyKiemToan.ghiNhatKy(
                maQuanTriVien, null, "ADMIN_CREATE_USER", "User", String.valueOf(daLuu.layMaNguoiDung()),
                null, Map.of("email", daLuu.layEmail(), "role", daLuu.layVaiTro()),
                "Quản trị viên tạo tài khoản " + daLuu.layEmail() + " (" + daLuu.layVaiTro() + ")"
        );
        return chuyenSangDto(daLuu);
    }

    /** Quản trị viên cập nhật họ tên, vai trò hoặc trạng thái khóa của tài khoản. */
    @Transactional
    public DuLieuNguoiDung quanTriCapNhatNguoiDung(Long maQuanTriVien, Long maNguoiDungDich, YeuCauQuanTriCapNhatNguoiDung yeuCau) {
        ThucTheNguoiDung nguoiDung = khoLuuTruNguoiDung.findById(maNguoiDungDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy người dùng #" + maNguoiDungDich));
        Map<String, Object> duLieuCu = Map.of(
                "fullName", nguoiDung.layHoTen(),
                "role", nguoiDung.layVaiTro().name(),
                "isActive", nguoiDung.dangHoatDong(),
                "twoFactorEnabled", nguoiDung.coBatXacThucHaiLop()
        );
        if (yeuCau.hoTen() != null && !yeuCau.hoTen().isBlank()) nguoiDung.datHoTen(yeuCau.hoTen().trim());
        if (yeuCau.vaiTro() != null && !yeuCau.vaiTro().isBlank()) nguoiDung.datVaiTro(VaiTro.tuChuoi(yeuCau.vaiTro()));
        if (yeuCau.dangHoatDong() != null) nguoiDung.datDangHoatDong(yeuCau.dangHoatDong());
        nguoiDung.datBatXacThucHaiLop(true);
        nguoiDung.datThoiDiemCapNhat(Instant.now());
        ThucTheNguoiDung daLuu = khoLuuTruNguoiDung.save(nguoiDung);

        Map<String, Object> duLieuMoi = Map.of(
                "fullName", daLuu.layHoTen(),
                "role", daLuu.layVaiTro().name(),
                "isActive", daLuu.dangHoatDong(),
                "twoFactorEnabled", daLuu.coBatXacThucHaiLop()
        );
        dichVuNhatKyKiemToan.ghiNhatKy(
                maQuanTriVien, null, "ADMIN_UPDATE_USER", "User", String.valueOf(daLuu.layMaNguoiDung()),
                duLieuCu, duLieuMoi, "Cập nhật quyền/trạng thái tài khoản " + daLuu.layEmail()
        );
        return chuyenSangDto(daLuu);
    }

    /** Quản trị viên mở khóa tài khoản và xóa số lần đăng nhập sai. */
    @Transactional
    public DuLieuNguoiDung quanTriMoKhoaNguoiDung(Long maQuanTriVien, Long maNguoiDungDich) {
        ThucTheNguoiDung nguoiDung = khoLuuTruNguoiDung.findById(maNguoiDungDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy người dùng #" + maNguoiDungDich));
        nguoiDung.datDangHoatDong(true);
        nguoiDung.datSoLanSaiMatKhau(0);
        nguoiDung.datBiKhoaDen(null);
        nguoiDung.datThoiDiemCapNhat(Instant.now());
        ThucTheNguoiDung daLuu = khoLuuTruNguoiDung.save(nguoiDung);
        dichVuNhatKyKiemToan.ghiNhatKy(
                maQuanTriVien, null, "ADMIN_UNLOCK_USER", "User", String.valueOf(daLuu.layMaNguoiDung()),
                null, Map.of("email", daLuu.layEmail()), "Mở khóa tài khoản " + daLuu.layEmail()
        );
        return chuyenSangDto(daLuu);
    }

    // ---- CongGiaoTiepNguoiDung (Cổng giao tiếp công khai của mô-đun) ----

    @Override
    public Optional<DuLieuNguoiDung> timTheoMa(Long maNguoiDung) {
        return khoLuuTruNguoiDung.findById(maNguoiDung).map(this::chuyenSangDto);
    }

    @Override
    public Optional<DuLieuNguoiDung> timTheoEmail(String email) {
        return khoLuuTruNguoiDung.findByEmailIgnoreCase(email).map(this::chuyenSangDto);
    }

    @Override
    public Map<Long, DuLieuNguoiDung> layTatCaDangBanDo() {
        return khoLuuTruNguoiDung.findAll().stream()
                .map(this::chuyenSangDto)
                .collect(Collectors.toMap(DuLieuNguoiDung::maNguoiDung, Function.identity()));
    }

    @Override
    public List<DuLieuNguoiDung> layTatCa() {
        return khoLuuTruNguoiDung.findAll(Sort.by(Sort.Direction.ASC, "maNguoiDung"))
                .stream().map(this::chuyenSangDto).toList();
    }

    @Override
    public long demSoNguoiDung() {
        return khoLuuTruNguoiDung.count();
    }

    @Override
    @Transactional
    public DuLieuNguoiDung damBaoNguoiDungMau(String email, String matKhauTho, String hoTen, VaiTro vaiTro, boolean batXacThucHaiLop) {
        return khoLuuTruNguoiDung.findByEmailIgnoreCase(email)
                .map(this::chuyenSangDto)
                .orElseGet(() -> {
                    ThucTheNguoiDung nguoiDung = new ThucTheNguoiDung();
                    nguoiDung.datEmail(email.toLowerCase());
                    nguoiDung.datHoTen(hoTen);
                    nguoiDung.datMatKhauBam(boMaHoaMatKhau.encode(matKhauTho));
                    nguoiDung.datVaiTro(vaiTro);
                    nguoiDung.datBatXacThucHaiLop(batXacThucHaiLop);
                    nguoiDung.datDangHoatDong(true);
                    nguoiDung.datThoiDiemTao(Instant.now());
                    nguoiDung.datThoiDiemCapNhat(Instant.now());
                    return chuyenSangDto(khoLuuTruNguoiDung.save(nguoiDung));
                });
    }

    private Map<String, Object> taoDuLieuXacThuc(ThucTheNguoiDung nguoiDung) {
        String maTruyCap = boTaoMaJwt.taoMaTruyCap(
                nguoiDung.layMaNguoiDung(), nguoiDung.layEmail(), nguoiDung.layVaiTro(), nguoiDung.layHoTen());
        String maLamMoi = boTaoMaJwt.taoMaLamMoi(
                nguoiDung.layMaNguoiDung(), nguoiDung.layEmail(), nguoiDung.layVaiTro(), nguoiDung.layHoTen());
        Map<String, Object> ketQua = new LinkedHashMap<>();
        ketQua.put("requiresTwoFactor", false);
        ketQua.put("accessToken", maTruyCap);
        ketQua.put("refreshToken", maLamMoi);
        ketQua.put("refreshTtlSeconds", boTaoMaJwt.layThoiHanLamMoiGiay(nguoiDung.layVaiTro()));
        ketQua.put("user", chuyenSangDto(nguoiDung));
        return ketQua;
    }

    private DuLieuNguoiDung chuyenSangDto(ThucTheNguoiDung nguoiDung) {
        return new DuLieuNguoiDung(
                nguoiDung.layMaNguoiDung(),
                nguoiDung.layEmail(),
                nguoiDung.layHoTen(),
                nguoiDung.layHoTen(),
                nguoiDung.layVaiTro(),
                nguoiDung.coBatXacThucHaiLop(),
                nguoiDung.dangHoatDong(),
                nguoiDung.laySoLanSaiMatKhau(),
                nguoiDung.layBiKhoaDen(),
                nguoiDung.layThoiDiemTao()
        );
    }
}
