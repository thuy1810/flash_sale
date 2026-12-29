'use client';

import { useState, FormEvent } from 'react';
import { useRouter } from 'next/navigation';
import Link from 'next/link';
import { Zap, KeyRound, ShieldCheck } from 'lucide-react';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NutBam, ONhapCoNhan } from '@/thanh-phan/giao-dien';

/** Trang đăng ký tài khoản mới kèm kích hoạt bắt buộc xác thực 2 lớp (2FA OTP). */
export default function TrangDangKy() {
    const dieuHuong = useRouter();
    const { dangKy, xacMinhHaiLop, dangTai: dangTaiXacThuc } = useXacThuc();

    const [hoTen, datHoTen] = useState('');
    const [email, datEmail] = useState('');
    const [matKhau, datMatKhau] = useState('');
    const [xacNhanMatKhau, datXacNhanMatKhau] = useState('');
    const [loi, datLoi] = useState('');
    const [dangGui, datDangGui] = useState(false);

    // Bước xác thực mã OTP 2FA sau khi tạo tài khoản
    const [maThuThach, datMaThuThach] = useState<string | null>(null);
    const [goiYOtpPhatTrien, datGoiYOtpPhatTrien] = useState<string | null>(null);
    const [maOtp, datMaOtp] = useState('');

    const xuLyDangKy = async (suKien: FormEvent) => {
        suKien.preventDefault();
        datLoi('');

        if (matKhau !== xacNhanMatKhau) {
            datLoi('Mật khẩu xác nhận không khớp');
            return;
        }

        datDangGui(true);

        try {
            const phanHoi = await dangKy({
                name: hoTen,
                email,
                password: matKhau,
                twoFactorEnabled: true,
            });
            if (phanHoi.requiresTwoFactor && phanHoi.challengeToken) {
                datMaThuThach(phanHoi.challengeToken);
                datGoiYOtpPhatTrien(phanHoi.devOtpHint || null);
                datMaOtp('');
                return;
            }
            dieuHuong.push('/');
        } catch (suCo: any) {
            datLoi(
                suCo?.response?.data?.message ||
                    (suCo instanceof Error ? suCo.message : 'Đăng ký thất bại')
            );
        } finally {
            datDangGui(false);
        }
    };

    const xuLyXacMinhOtp = async (suKien: FormEvent) => {
        suKien.preventDefault();
        if (!maThuThach) return;
        datLoi('');
        datDangGui(true);
        try {
            await xacMinhHaiLop(maThuThach, maOtp);
            dieuHuong.push('/');
        } catch (suCo: any) {
            datLoi(
                suCo?.response?.data?.message || 'Mã OTP không chính xác hoặc đã hết hạn'
            );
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
                        {maThuThach ? 'Xác thực 2 lớp (2FA OTP)' : 'Tạo tài khoản EFSS'}
                    </h1>
                    <p className="text-xs text-white/90">
                        {maThuThach
                            ? 'Nhập mã xác thực 6 chữ số để hoàn tất đăng ký và kích hoạt bảo mật 2 lớp'
                            : 'Tham gia săn Deal Flash Sale chính hãng giảm đến 38%'}
                    </p>
                </div>

                <div className="p-6 sm:p-8 space-y-5">
                    {loi && (
                        <div className="p-3 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm font-medium">
                            {loi}
                        </div>
                    )}

                    {maThuThach ? (
                        <form onSubmit={xuLyXacMinhOtp} className="space-y-4">
                            <div className="rounded-xl bg-amber-50 border border-amber-200 p-3.5 text-xs text-amber-900 space-y-1">
                                <div className="font-bold">Mã OTP xác thực cho {email}:</div>
                                {goiYOtpPhatTrien ? (
                                    <div className="font-mono text-lg font-extrabold tracking-widest text-[#d70018]">
                                        {goiYOtpPhatTrien}
                                    </div>
                                ) : (
                                    <div>
                                        Vui lòng kiểm tra mã OTP 6 chữ số được gửi tới bạn.
                                    </div>
                                )}
                            </div>

                            <ONhapCoNhan
                                nhan="Mã OTP (6 chữ số)"
                                type="text"
                                inputMode="numeric"
                                value={maOtp}
                                onChange={(suKien) =>
                                    datMaOtp(suKien.target.value.replace(/\D/g, '').slice(0, 6))
                                }
                                placeholder="Nhập 6 chữ số OTP"
                                maxLength={6}
                                autoFocus
                                required
                                disabled={dangGui}
                            />

                            <div className="flex gap-2">
                                <NutBam
                                    type="button"
                                    bienThe="vien"
                                    className="flex-1"
                                    onClick={() => {
                                        datMaThuThach(null);
                                        datMaOtp('');
                                        datLoi('');
                                    }}
                                >
                                    Quay lại
                                </NutBam>
                                <NutBam
                                    type="submit"
                                    className="flex-[1.5] bg-[#d70018] hover:bg-[#b30014] text-white font-bold"
                                    dangTai={dangGui}
                                    disabled={dangGui}
                                >
                                    Xác nhận &amp; Vào trang chủ
                                </NutBam>
                            </div>
                        </form>
                    ) : (
                        <>
                            <form onSubmit={xuLyDangKy} className="space-y-4">
                                <ONhapCoNhan
                                    nhan="Họ và tên"
                                    type="text"
                                    value={hoTen}
                                    onChange={(suKien) => datHoTen(suKien.target.value)}
                                    placeholder="Nguyễn Văn A"
                                    required
                                    disabled={dangGui}
                                />

                                <ONhapCoNhan
                                    nhan="Email"
                                    type="email"
                                    value={email}
                                    onChange={(suKien) => datEmail(suKien.target.value)}
                                    placeholder="email@example.com"
                                    required
                                    disabled={dangGui}
                                />

                                <ONhapCoNhan
                                    nhan="Mật khẩu"
                                    type="password"
                                    value={matKhau}
                                    onChange={(suKien) => datMatKhau(suKien.target.value)}
                                    placeholder="••••••••"
                                    required
                                    minLength={6}
                                    disabled={dangGui}
                                />

                                <ONhapCoNhan
                                    nhan="Xác nhận mật khẩu"
                                    type="password"
                                    value={xacNhanMatKhau}
                                    onChange={(suKien) => datXacNhanMatKhau(suKien.target.value)}
                                    placeholder="••••••••"
                                    required
                                    disabled={dangGui}
                                />

                                <div className="flex items-start gap-2.5 p-3 rounded-xl bg-emerald-50/70 border border-emerald-200">
                                    <ShieldCheck className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
                                    <div className="text-xs text-emerald-950 leading-relaxed">
                                        <span className="font-bold block">
                                            Xác thực 2 lớp (2FA OTP) — Bắt buộc
                                        </span>
                                        <span className="text-emerald-800/90">
                                            Mọi tài khoản đều yêu cầu nhập mã OTP 6 chữ số để hoàn tất đăng ký và mỗi lần đăng nhập.
                                        </span>
                                    </div>
                                </div>

                                <NutBam
                                    type="submit"
                                    className="w-full h-11 bg-[#d70018] hover:bg-[#b30014] text-white font-bold rounded-xl"
                                    dangTai={dangGui || dangTaiXacThuc}
                                    disabled={dangGui || dangTaiXacThuc}
                                >
                                    Đăng ký ngay
                                </NutBam>
                            </form>

                            <p className="text-center text-sm text-gray-600">
                                Đã có tài khoản?{' '}
                                <Link
                                    href="/login"
                                    className="text-[#d70018] hover:underline font-bold"
                                >
                                    Đăng nhập
                                </Link>
                            </p>
                        </>
                    )}
                </div>
            </div>
        </div>
    );
}
