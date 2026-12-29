'use client';

import { useState, useEffect, useCallback, FormEvent } from 'react';
import { toast } from 'sonner';
import { Users, UserPlus, Unlock, ShieldCheck } from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, NHAN_VAI_TRO } from '@/hang-so';
import { NutBam, NhanTrangThai, VongXoayTrang } from '@/thanh-phan/giao-dien';
import type { NguoiDung, VaiTroNguoiDung } from '@/kieu-du-lieu';

const TAT_CA_VAI_TRO: VaiTroNguoiDung[] = [
    'BUYER',
    'MERCHANDISER',
    'SALES_SUPPORT',
    'OPERATIONS',
    'ADMIN',
];

/** Trang quản lý tài khoản người dùng, phân quyền RBAC 5 vai trò và mở khóa đăng nhập. */
export default function TrangQuanLyNguoiDung() {
    const [danhSachNguoiDung, setDanhSachNguoiDung] = useState<NguoiDung[]>([]);
    const [dangTai, setDangTai] = useState(true);
    const [hienBieuMauTao, setHienBieuMauTao] = useState(false);

    const [hoTen, setHoTen] = useState('');
    const [email, setEmail] = useState('');
    const [matKhau, setMatKhau] = useState('');
    const [vaiTro, setVaiTro] = useState<VaiTroNguoiDung>('MERCHANDISER');

    const taiDanhSachNguoiDung = useCallback(async () => {
        try {
            const phanHoi = await goiApi.get<NguoiDung[]>(DIEM_CUOI_API.QUAN_TRI_NGUOI_DUNG);
            setDanhSachNguoiDung(phanHoi.data);
        } finally {
            setDangTai(false);
        }
    }, []);

    useEffect(() => {
        taiDanhSachNguoiDung();
    }, [taiDanhSachNguoiDung]);

    const xuLyTaoNguoiDung = async (suKien: FormEvent) => {
        suKien.preventDefault();
        try {
            await goiApi.post(DIEM_CUOI_API.QUAN_TRI_NGUOI_DUNG, {
                fullName: hoTen,
                email,
                password: matKhau,
                role: vaiTro,
                twoFactorEnabled: true,
            });
            toast.success(`Đã tạo tài khoản ${email} (${vaiTro})`);
            setHienBieuMauTao(false);
            setHoTen('');
            setEmail('');
            setMatKhau('');
            taiDanhSachNguoiDung();
        } catch {
            // Đã xử lý qua bộ chặn HTTP
        }
    };

    const xuLyCapNhatNguoiDung = async (
        taiKhoan: NguoiDung,
        duLieuCapNhat: Partial<{
            role: VaiTroNguoiDung;
            isActive: boolean;
            twoFactorEnabled: boolean;
        }>
    ) => {
        try {
            await goiApi.patch(DIEM_CUOI_API.CHI_TIET_NGUOI_DUNG(taiKhoan.id), duLieuCapNhat);
            toast.success(`Đã cập nhật tài khoản ${taiKhoan.email}`);
            taiDanhSachNguoiDung();
        } catch {
            // Đã xử lý qua bộ chặn HTTP
        }
    };

    const xuLyMoKhoaNguoiDung = async (taiKhoan: NguoiDung) => {
        try {
            await goiApi.patch(DIEM_CUOI_API.MO_KHOA_NGUOI_DUNG(taiKhoan.id));
            toast.success(`Đã mở khóa tài khoản ${taiKhoan.email}`);
            taiDanhSachNguoiDung();
        } catch {
            // Đã xử lý qua bộ chặn HTTP
        }
    };

    if (dangTai) return <VongXoayTrang />;

    return (
        <div className="space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900 flex items-center gap-2">
                        <Users className="w-6 h-6 text-[#d70018]" />
                        Quản lý Tài khoản &amp; Phân quyền
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Quản trị vai trò người dùng, xác thực 2 bước (2FA OTP) và trạng thái khóa/mở khóa tài khoản
                    </p>
                </div>
                <NutBam
                    onClick={() => setHienBieuMauTao((hien) => !hien)}
                    className="bg-[#d70018] hover:bg-[#b30014] text-white font-bold gap-1.5 self-start"
                >
                    <UserPlus className="w-4 h-4" />
                    Thêm tài khoản
                </NutBam>
            </div>

            {hienBieuMauTao && (
                <form
                    onSubmit={xuLyTaoNguoiDung}
                    className="bg-red-50/40 border border-red-200 rounded-2xl p-4 grid grid-cols-1 sm:grid-cols-4 gap-3 items-end text-xs"
                >
                    <div>
                        <label className="block font-bold text-gray-700 mb-1">Họ tên *</label>
                        <input
                            type="text"
                            required
                            value={hoTen}
                            onChange={(e) => setHoTen(e.target.value)}
                            className="w-full h-9 px-2.5 rounded-lg border border-gray-300 bg-white"
                        />
                    </div>
                    <div>
                        <label className="block font-bold text-gray-700 mb-1">Email *</label>
                        <input
                            type="email"
                            required
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            className="w-full h-9 px-2.5 rounded-lg border border-gray-300 bg-white"
                        />
                    </div>
                    <div>
                        <label className="block font-bold text-gray-700 mb-1">Mật khẩu *</label>
                        <input
                            type="password"
                            required
                            minLength={6}
                            value={matKhau}
                            onChange={(e) => setMatKhau(e.target.value)}
                            className="w-full h-9 px-2.5 rounded-lg border border-gray-300 bg-white"
                        />
                    </div>
                    <div>
                        <label className="block font-bold text-gray-700 mb-1">Vai trò RBAC *</label>
                        <select
                            value={vaiTro}
                            onChange={(e) => setVaiTro(e.target.value as VaiTroNguoiDung)}
                            className="w-full h-9 px-2 rounded-lg border border-gray-300 bg-white"
                        >
                            {TAT_CA_VAI_TRO.map((vt) => (
                                <option key={vt} value={vt}>
                                    {NHAN_VAI_TRO[vt]} ({vt})
                                </option>
                            ))}
                        </select>
                    </div>
                    <div className="sm:col-span-4 flex flex-wrap items-center justify-between gap-2 pt-1">
                        <span className="inline-flex items-center gap-1.5 font-semibold text-emerald-700">
                            <ShieldCheck className="w-4 h-4" />
                            Xác thực 2 lớp (2FA OTP): Bắt buộc cho mọi tài khoản
                        </span>
                        <div className="flex gap-2">
                            <NutBam
                                type="button"
                                bienThe="vien"
                                kichThuoc="nho"
                                onClick={() => setHienBieuMauTao(false)}
                            >
                                Hủy
                            </NutBam>
                            <NutBam type="submit" kichThuoc="nho" className="bg-[#d70018] text-white">
                                Tạo tài khoản
                            </NutBam>
                        </div>
                    </div>
                </form>
            )}

            <div className="rounded-xl border border-gray-200 overflow-x-auto">
                <table className="w-full text-left border-collapse text-xs">
                    <thead className="bg-gray-50 border-b border-gray-200 text-[11px] font-bold uppercase text-gray-500">
                        <tr>
                            <th className="px-4 py-3">Tài khoản</th>
                            <th className="px-3 py-3">Vai trò (RBAC)</th>
                            <th className="px-3 py-3 text-center">2FA OTP</th>
                            <th className="px-3 py-3 text-center">Trạng thái</th>
                            <th className="px-3 py-3 text-right">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100">
                        {danhSachNguoiDung.map((taiKhoan) => {
                            const dangBiTamKhoa =
                                taiKhoan.lockedUntil && new Date(taiKhoan.lockedUntil) > new Date();
                            return (
                                <tr key={taiKhoan.id} className="hover:bg-red-50/20">
                                    <td className="px-4 py-3">
                                        <div className="font-bold text-gray-900">
                                            {taiKhoan.fullName || taiKhoan.name}
                                        </div>
                                        <div className="text-[11px] text-gray-400">{taiKhoan.email}</div>
                                    </td>
                                    <td className="px-3 py-3">
                                        <select
                                            value={taiKhoan.role}
                                            onChange={(e) =>
                                                xuLyCapNhatNguoiDung(taiKhoan, {
                                                    role: e.target.value as VaiTroNguoiDung,
                                                })
                                            }
                                            className="h-8 px-2 rounded-lg border border-gray-200 bg-white font-semibold"
                                        >
                                            {TAT_CA_VAI_TRO.map((vt) => (
                                                <option key={vt} value={vt}>
                                                    {NHAN_VAI_TRO[vt]} ({vt})
                                                </option>
                                            ))}
                                        </select>
                                    </td>
                                    <td className="px-3 py-3 text-center">
                                        <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full font-bold bg-emerald-50 text-emerald-700">
                                            <ShieldCheck className="w-3 h-3" />
                                            BẮT BUỘC
                                        </span>
                                    </td>
                                    <td className="px-3 py-3 text-center">
                                        {dangBiTamKhoa ? (
                                            <NhanTrangThai bienThe="nguyHiem">Khóa 15p (Sai MK)</NhanTrangThai>
                                        ) : taiKhoan.isActive ? (
                                            <NhanTrangThai bienThe="thanhCong">Hoạt động</NhanTrangThai>
                                        ) : (
                                            <NhanTrangThai bienThe="nguyHiem">Đã khóa</NhanTrangThai>
                                        )}
                                    </td>
                                    <td className="px-3 py-3 text-right space-x-1.5 whitespace-nowrap">
                                        {dangBiTamKhoa && (
                                            <button
                                                type="button"
                                                onClick={() => xuLyMoKhoaNguoiDung(taiKhoan)}
                                                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-amber-50 hover:bg-amber-100 text-amber-800 font-bold cursor-pointer"
                                            >
                                                <Unlock className="w-3 h-3" /> Mở khóa
                                            </button>
                                        )}
                                        <button
                                            type="button"
                                            onClick={() =>
                                                xuLyCapNhatNguoiDung(taiKhoan, {
                                                    isActive: !taiKhoan.isActive,
                                                })
                                            }
                                            className="px-2.5 py-1 rounded-lg border border-gray-200 hover:bg-gray-100 font-bold text-gray-700 cursor-pointer"
                                        >
                                            {taiKhoan.isActive ? 'Khóa TK' : 'Kích hoạt'}
                                        </button>
                                    </td>
                                </tr>
                            );
                        })}
                    </tbody>
                </table>
            </div>
        </div>
    );
}
