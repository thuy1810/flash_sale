'use client';

import { Suspense, useState, FormEvent } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import Link from 'next/link';
import { Zap, ShieldCheck, KeyRound, Eye, EyeOff } from 'lucide-react';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NutBam, ONhapCoNhan } from '@/thanh-phan/giao-dien';

/** Biểu mẫu đăng nhập và bước xác thực 2 lớp (2FA OTP). */
function NoiDungBieuMauDangNhap() {
    const dieuHuong = useRouter();
    const thamSoTimKiem = useSearchParams();
    const { dangNhap, xacMinhHaiLop, dangTai: dangTaiXacThuc } = useXacThuc();

    const [email, datEmail] = useState('');
    const [matKhau, datMatKhau] = useState('');
    const [hienMatKhau, datHienMatKhau] = useState(false);
    const [loi, datLoi] = useState('');
    const [dangGui, datDangGui] = useState(false);

    // Bước xác thực 2FA OTP bắt buộc
    const [maThuThach, datMaThuThach] = useState<string | null>(null);
    const [goiYOtpPhatTrien, datGoiYOtpPhatTrien] = useState<string | null>(null);
    const [maOtp, datMaOtp] = useState('');

    const xuLyDangNhap = async (suKien: FormEvent) => {
        suKien.preventDefault();
        datLoi('');
        datDangGui(true);

        try {
            const phanHoi = await dangNhap({ email, password: matKhau });
            if (phanHoi.requiresTwoFactor && phanHoi.challengeToken) {
                datMaThuThach(phanHoi.challengeToken);
                datGoiYOtpPhatTrien(phanHoi.devOtpHint || null);
                datMaOtp('');
                return;
            }
            const duongDanDich =
                thamSoTimKiem.get('redirect') ||
                (phanHoi.user.role !== 'BUYER' ? '/admin' : '/');
            dieuHuong.push(duongDanDich);
        } catch (suCo: any) {
            const thongBaoMayChu = suCo.response?.data?.message;
            datLoi(thongBaoMayChu || suCo.message || 'Đăng nhập thất bại');
        } finally {
            datDangGui(false);
        }
    };

    const xuLyXacMinhHaiLop = async (suKien: FormEvent) => {
        suKien.preventDefault();
        if (!maThuThach) return;
        datLoi('');
        datDangGui(true);
        try {
            const phanHoi = await xacMinhHaiLop(maThuThach, maOtp);
            const duongDanDich =
                thamSoTimKiem.get('redirect') ||
                (phanHoi.user.role !== 'BUYER' ? '/admin' : '/');
            dieuHuong.push(duongDanDich);
        } catch (suCo: any) {
            datLoi(suCo.response?.data?.message || 'Mã OTP không chính xác');
        } finally {
            datDangGui(false);
        }
    };

    return (
        <div className="min-h-[calc(100vh-140px)] flex items-center justify-center px-4 py-10">
            <div className="w-full max-w-md bg-white rounded-2xl shadow-lg border border-gray-100 overflow-hidden">
                <div className="bg-gradient-to-r from-[#d70018] to-[#ff5e00] px-6 py-6 text-white text-center space-y-1.5">
                    <div className="w-11 h-11 rounded-xl bg-white text-[#d70018] flex items-center justify-center mx-auto shadow">
                        {maThuThach ? (
                            <KeyRound className="w-6 h-6" />
                        ) : (
                            <Zap className="w-6 h-6 fill-[#d70018]" />
                        )}
                    </div>
                    <h1 className="text-xl font-extrabold">
                        {maThuThach ? 'Xác thực 2 lớp (2FA OTP)' : 'Đăng nhập EFSS'}
                    </h1>
                    <p className="text-xs text-white/90">
                        {maThuThach
                            ? 'Vui lòng nhập mã xác thực OTP 6 chữ số để hoàn tất đăng nhập'
                            : 'Đăng nhập để săn Flash Sale và theo dõi đơn hàng của bạn'}
                    </p>
                </div>

                <div className="p-6 sm:p-8 space-y-5">
                    {loi && (
                        <div className="p-3 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm font-medium">
                            {loi}
                        </div>
                    )}

                    {maThuThach ? (
                        <form onSubmit={xuLyXacMinhHaiLop} className="space-y-4">
                            {goiYOtpPhatTrien && (
                                <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-900 space-y-1">
                                    <div className="font-semibold">
                                        Mã OTP xác thực phiên đăng nhập ({email}):
                                    </div>
                                    <div className="font-mono font-extrabold text-[#d70018] text-lg tracking-widest">
                                        {goiYOtpPhatTrien}
                                    </div>
                                </div>
                            )}
                            <ONhapCoNhan
                                nhan="Mã OTP (6 chữ số)"
                                type="text"
                                inputMode="numeric"
                                value={maOtp}
                                onChange={(suKien) =>
                                    datMaOtp(suKien.target.value.replace(/\D/g, '').slice(0, 6))
                                }
                                placeholder="Nhập 6 chữ số OTP"
                                required
                                maxLength={6}
                                autoFocus
                                disabled={dangGui}
                            />
                            <div className="flex gap-2">
                                <NutBam
                                    type="button"
                                    bienThe="vien"
                                    className="flex-1"
                                    onClick={() => {
                                        datMaThuThach(null);
                                        datGoiYOtpPhatTrien(null);
                                        datMaOtp('');
                                        datLoi('');
                                    }}
                                >
                                    Quay lại
                                </NutBam>
                                <NutBam
                                    type="submit"
                                    className="flex-[1.5] h-11 bg-[#d70018] hover:bg-[#b30014] text-white font-bold rounded-xl"
                                    dangTai={dangGui}
                                    disabled={dangGui || maOtp.length < 6}
                                >
                                    Xác nhận OTP
                                </NutBam>
                            </div>
                        </form>
                    ) : (
                        <>
                            <form onSubmit={xuLyDangNhap} className="space-y-4">
                                <ONhapCoNhan
                                    nhan="Email"
                                    type="email"
                                    value={email}
                                    onChange={(suKien) => datEmail(suKien.target.value)}
                                    placeholder="Nhập địa chỉ email của bạn"
                                    autoComplete="email"
                                    required
                                    disabled={dangGui}
                                />

                                <div className="space-y-1.5">
                                    <label className="block text-sm font-medium text-gray-700">
                                        Mật khẩu
                                    </label>
                                    <div className="relative">
                                        <input
                                            type={hienMatKhau ? 'text' : 'password'}
                                            value={matKhau}
                                            onChange={(suKien) => datMatKhau(suKien.target.value)}
                                            placeholder="Nhập mật khẩu"
                                            autoComplete="current-password"
                                            required
                                            disabled={dangGui}
                                            className="w-full h-10 px-3.5 pr-10 rounded-lg border border-gray-300 bg-white text-sm text-gray-900 placeholder:text-gray-400 focus:outline-none focus:ring-2 focus:ring-[#d70018]/25 focus:border-[#d70018] disabled:bg-gray-50"
                                        />
                                        <button
                                            type="button"
                                            onClick={() => datHienMatKhau((truocDo) => !truocDo)}
                                            aria-label={
                                                hienMatKhau ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'
                                            }
                                            className="absolute right-2.5 top-1/2 -translate-y-1/2 text-gray-400 hover:text-gray-600 p-1 cursor-pointer"
                                        >
                                            {hienMatKhau ? (
                                                <EyeOff className="w-4 h-4" />
                                            ) : (
                                                <Eye className="w-4 h-4" />
                                            )}
                                        </button>
                                    </div>
                                </div>

                                <div className="flex items-center gap-2 px-3 py-2 rounded-xl bg-emerald-50/70 border border-emerald-200 text-xs text-emerald-900">
                                    <ShieldCheck className="w-4 h-4 text-emerald-600 shrink-0" />
                                    <span>
                                        Đăng nhập được bảo vệ bằng{' '}
                                        <strong>xác thực 2 lớp (2FA OTP)</strong>.
                                    </span>
                                </div>

                                <NutBam
                                    type="submit"
                                    className="w-full h-11 bg-[#d70018] hover:bg-[#b30014] text-white font-bold rounded-xl"
                                    dangTai={dangGui || dangTaiXacThuc}
                                    disabled={dangGui || dangTaiXacThuc}
                                >
                                    Tiếp tục đăng nhập
                                </NutBam>
                            </form>

                            <p className="text-center text-sm text-gray-600 pt-2 border-t border-gray-100">
                                Chưa có tài khoản?{' '}
                                <Link
                                    href="/register"
                                    className="text-[#d70018] hover:underline font-bold"
                                >
                                    Đăng ký ngay
                                </Link>
                            </p>
                        </>
                    )}
                </div>
            </div>
        </div>
    );
}

/** Trang đăng nhập EFSS bọc trong Suspense để đọc tham số chuyển hướng. */
export default function TrangDangNhap() {
    return (
        <Suspense fallback={<div className="min-h-[60vh]" />}>
            <NoiDungBieuMauDangNhap />
        </Suspense>
    );
}
