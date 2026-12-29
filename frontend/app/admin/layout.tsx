'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import {
    ShieldCheck,
    ShoppingBag,
    Clock,
    ScrollText,
    LayoutDashboard,
    Package,
    Flame,
    Users,
    BarChart3,
    ShieldBan,
    ExternalLink,
    Warehouse,
    Briefcase,
    Headphones,
} from 'lucide-react';
import { gopLopCss } from '@/thu-vien/tienIch';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { useNguCanhWebSocket } from '@/ngu-canh/NguCanhWebSocket';
import { layDiaChiApiGoc, NHAN_VAI_TRO } from '@/hang-so';
import type { VaiTroNguoiDung } from '@/kieu-du-lieu';

interface MucDieuHuong {
    duongDan: string;
    nhan: string;
    nhanVanHanh?: string;
    nhanNgan: string;
    bieuTuong: React.ComponentType<{ className?: string }>;
    vaiTroChoPhep: VaiTroNguoiDung[];
}

/** Danh mục điều hướng phân quyền theo 4 vai trò nhân sự nội bộ. */
const MUC_DIEU_HUONG_QUAN_TRI: MucDieuHuong[] = [
    {
        duongDan: '/admin',
        nhan: 'Tổng quan Hệ thống',
        nhanVanHanh: 'Trung tâm Vận hành',
        nhanNgan: 'Tổng quan',
        bieuTuong: LayoutDashboard,
        vaiTroChoPhep: ['ADMIN', 'MERCHANDISER', 'SALES_SUPPORT', 'OPERATIONS'],
    },
    {
        duongDan: '/admin/campaigns',
        nhan: 'Chiến dịch Flash Sale',
        nhanNgan: 'Chiến dịch',
        bieuTuong: Flame,
        vaiTroChoPhep: ['ADMIN', 'MERCHANDISER', 'SALES_SUPPORT'],
    },
    {
        duongDan: '/admin/products',
        nhan: 'Sản phẩm & Giá sàn',
        nhanVanHanh: 'Kho hàng & Nhập xuất',
        nhanNgan: 'Kho / SP',
        bieuTuong: Package,
        vaiTroChoPhep: ['ADMIN', 'MERCHANDISER', 'SALES_SUPPORT', 'OPERATIONS'],
    },
    {
        duongDan: '/admin/orders',
        nhan: 'Quản lý Đơn hàng',
        nhanVanHanh: 'Xử lý Đơn hàng',
        nhanNgan: 'Đơn hàng',
        bieuTuong: ShoppingBag,
        vaiTroChoPhep: ['ADMIN', 'OPERATIONS', 'MERCHANDISER', 'SALES_SUPPORT'],
    },
    {
        duongDan: '/admin/reservations',
        nhan: 'Phiên giữ chỗ (10p)',
        nhanNgan: 'Giữ chỗ',
        bieuTuong: Clock,
        vaiTroChoPhep: ['ADMIN', 'OPERATIONS'],
    },
    {
        duongDan: '/admin/reports',
        nhan: 'Báo cáo & Đối soát',
        nhanVanHanh: 'Đối soát Tồn kho',
        nhanNgan: 'Đối soát',
        bieuTuong: BarChart3,
        vaiTroChoPhep: ['ADMIN', 'MERCHANDISER', 'SALES_SUPPORT', 'OPERATIONS'],
    },
    {
        duongDan: '/admin/users',
        nhan: 'Tài khoản & Phân quyền',
        nhanNgan: 'Tài khoản',
        bieuTuong: Users,
        vaiTroChoPhep: ['ADMIN'],
    },
    {
        duongDan: '/admin/audit-logs',
        nhan: 'Nhật ký Kiểm toán',
        nhanNgan: 'Kiểm toán',
        bieuTuong: ScrollText,
        vaiTroChoPhep: ['ADMIN'],
    },
];

/** Chủ đề màu sắc và tiêu đề cổng nội bộ tương ứng từng vai trò nhân sự. */
const CHU_DE_CONG_THEO_VAI_TRO: Record<
    Exclude<VaiTroNguoiDung, 'BUYER'>,
    {
        tieuDe: string;
        moTaNgan: string;
        lopNhanVaiTro: string;
        lopMucDangChon: string;
        lopMucDiChuot: string;
        mauBieuTuong: string;
        BieuTuong: React.ComponentType<{ className?: string }>;
    }
> = {
    ADMIN: {
        tieuDe: 'Quản trị Hệ thống',
        moTaNgan: 'Toàn quyền · Phân quyền · Giá sàn · Kiểm toán',
        lopNhanVaiTro: 'bg-red-50 text-[#d70018] border-red-200',
        lopMucDangChon: 'bg-[#d70018] text-white shadow-xs',
        lopMucDiChuot: 'hover:bg-red-50 hover:text-[#d70018]',
        mauBieuTuong: 'text-[#d70018]',
        BieuTuong: ShieldCheck,
    },
    OPERATIONS: {
        tieuDe: 'Vận hành Kho & Đơn',
        moTaNgan: 'Nhập kho · Nhả giữ chỗ · Thu hồi đơn · Đối soát',
        lopNhanVaiTro: 'bg-sky-50 text-sky-800 border-sky-200',
        lopMucDangChon: 'bg-sky-700 text-white shadow-xs',
        lopMucDiChuot: 'hover:bg-sky-50 hover:text-sky-800',
        mauBieuTuong: 'text-sky-700',
        BieuTuong: Warehouse,
    },
    MERCHANDISER: {
        tieuDe: 'Kinh doanh Flash Sale',
        moTaNgan: 'Chiến dịch · Giá khuyến mãi · Doanh thu',
        lopNhanVaiTro: 'bg-amber-50 text-amber-800 border-amber-200',
        lopMucDangChon: 'bg-amber-600 text-white shadow-xs',
        lopMucDiChuot: 'hover:bg-amber-50 hover:text-amber-800',
        mauBieuTuong: 'text-amber-600',
        BieuTuong: Briefcase,
    },
    SALES_SUPPORT: {
        tieuDe: 'Hỗ trợ Bán hàng',
        moTaNgan: 'Tra cứu chiến dịch, sản phẩm & đơn hàng (chỉ đọc)',
        lopNhanVaiTro: 'bg-indigo-50 text-indigo-800 border-indigo-200',
        lopMucDangChon: 'bg-indigo-600 text-white shadow-xs',
        lopMucDiChuot: 'hover:bg-indigo-50 hover:text-indigo-800',
        mauBieuTuong: 'text-indigo-600',
        BieuTuong: Headphones,
    },
};

/** Bố cục chung của Cổng Quản trị & Vận hành nội bộ, kiểm tra đăng nhập và phân quyền RBAC. */
export default function BoCucQuanTri({ children }: { children: React.ReactNode }) {
    const duongDanHienTai = usePathname();
    const { nguoiDung, daDangNhap, laNhanVien, dangTai } = useXacThuc();
    const { daKetNoi } = useNguCanhWebSocket();

    if (dangTai) {
        return (
            <div className="flex items-center justify-center min-h-[400px]">
                <span className="text-gray-500">Đang kiểm tra phiên đăng nhập...</span>
            </div>
        );
    }

    if (!daDangNhap) {
        return (
            <div className="max-w-xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-gray-100 p-8 text-center space-y-4 shadow-sm">
                    <ShieldCheck className="w-10 h-10 text-[#d70018] mx-auto" />
                    <h1 className="text-xl font-extrabold text-gray-900">Yêu cầu đăng nhập Cổng Nội bộ</h1>
                    <p className="text-sm text-gray-500">
                        Vui lòng đăng nhập bằng tài khoản nhân sự nội bộ được cấp quyền kèm xác thực 2 lớp (2FA OTP).
                    </p>
                    <Link
                        href="/login?redirect=/admin"
                        className="inline-flex items-center justify-center px-5 py-2.5 rounded-xl bg-[#d70018] text-white font-bold text-sm hover:bg-[#b30014]"
                    >
                        Đăng nhập ngay
                    </Link>
                </div>
            </div>
        );
    }

    if (!laNhanVien || !nguoiDung) {
        return (
            <div className="max-w-xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-red-200 p-8 text-center space-y-4 shadow-sm">
                    <ShieldBan className="w-12 h-12 text-[#d70018] mx-auto" />
                    <h1 className="text-xl font-extrabold text-gray-900">403 — Không có quyền truy cập</h1>
                    <p className="text-sm text-gray-600">
                        Tài khoản của bạn thuộc vai trò <strong>Khách hàng</strong>. Cổng quản trị &amp; vận hành chỉ dành cho nhân sự nội bộ được cấp quyền.
                    </p>
                    <Link
                        href="/"
                        className="inline-flex items-center justify-center px-5 py-2.5 rounded-xl bg-[#d70018] text-white font-bold text-sm hover:bg-[#b30014]"
                    >
                        Quay lại trang mua sắm
                    </Link>
                </div>
            </div>
        );
    }

    const chuDe =
        CHU_DE_CONG_THEO_VAI_TRO[nguoiDung.role as Exclude<VaiTroNguoiDung, 'BUYER'>] ||
        CHU_DE_CONG_THEO_VAI_TRO.ADMIN;
    const BieuTuongCong = chuDe.BieuTuong;
    const cacMucHienThi = MUC_DIEU_HUONG_QUAN_TRI.filter((muc) =>
        muc.vaiTroChoPhep.includes(nguoiDung.role)
    );
    const quyTacHienTai = MUC_DIEU_HUONG_QUAN_TRI.find((muc) => muc.duongDan === duongDanHienTai);
    const duocPhepTruyCap = !quyTacHienTai || quyTacHienTai.vaiTroChoPhep.includes(nguoiDung.role);

    return (
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6">
            {/* Thanh điều hướng trên thiết bị di động */}
            <div className="lg:hidden mb-5 bg-white rounded-2xl border border-gray-100 p-4">
                <div className="flex items-center justify-between mb-3">
                    <h2 className="text-base font-extrabold text-gray-900 flex items-center gap-2">
                        <BieuTuongCong className={gopLopCss('w-5 h-5', chuDe.mauBieuTuong)} />
                        {chuDe.tieuDe}
                    </h2>
                    <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-gray-600">
                        <span
                            className={gopLopCss(
                                'w-2 h-2 rounded-full',
                                daKetNoi ? 'bg-emerald-500 animate-pulse' : 'bg-red-500'
                            )}
                        />
                        {daKetNoi ? 'Realtime ON' : 'Offline'}
                    </span>
                </div>
                <nav className="flex gap-2 overflow-x-auto pb-1">
                    {cacMucHienThi.map((muc) => {
                        const BieuTuong = muc.bieuTuong;
                        const dangChon = duongDanHienTai === muc.duongDan;
                        return (
                            <Link
                                key={muc.duongDan}
                                href={muc.duongDan}
                                className={gopLopCss(
                                    'flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold whitespace-nowrap',
                                    dangChon ? chuDe.lopMucDangChon : 'bg-gray-100 text-gray-700'
                                )}
                            >
                                <BieuTuong className="w-3.5 h-3.5" />
                                {muc.nhanNgan}
                            </Link>
                        );
                    })}
                </nav>
            </div>

            <div className="flex gap-6">
                {/* Thanh điều hướng bên trái trên màn hình lớn */}
                <aside className="hidden lg:block w-64 shrink-0">
                    <div className="sticky top-32 bg-white rounded-2xl border border-gray-100 shadow-xs p-4 space-y-4">
                        <div className="border-b border-gray-100 pb-3 space-y-2">
                            <h2 className="text-base font-extrabold text-gray-900 flex items-center gap-2">
                                <BieuTuongCong className={gopLopCss('w-5 h-5 shrink-0', chuDe.mauBieuTuong)} />
                                <span>{chuDe.tieuDe}</span>
                            </h2>
                            <div
                                className={gopLopCss(
                                    'inline-block px-2.5 py-0.5 rounded-full border text-[11px] font-extrabold',
                                    chuDe.lopNhanVaiTro
                                )}
                            >
                                {NHAN_VAI_TRO[nguoiDung.role]}
                            </div>
                            <p className="text-[11px] text-gray-500 leading-snug">{chuDe.moTaNgan}</p>
                            <div className="flex items-center gap-1.5 text-xs font-semibold text-gray-600">
                                <span
                                    className={gopLopCss(
                                        'w-2 h-2 rounded-full',
                                        daKetNoi ? 'bg-emerald-500 animate-pulse' : 'bg-red-500'
                                    )}
                                />
                                <span>{daKetNoi ? 'Đồng bộ Realtime' : 'Đang kết nối lại...'}</span>
                            </div>
                        </div>

                        <nav className="space-y-1">
                            {cacMucHienThi.map((muc) => {
                                const BieuTuong = muc.bieuTuong;
                                const dangChon = duongDanHienTai === muc.duongDan;
                                const nhanHienThi =
                                    nguoiDung.role === 'OPERATIONS' && muc.nhanVanHanh
                                        ? muc.nhanVanHanh
                                        : muc.nhan;
                                return (
                                    <Link
                                        key={muc.duongDan}
                                        href={muc.duongDan}
                                        className={gopLopCss(
                                            'flex items-center gap-2.5 px-3.5 py-2.5 rounded-xl text-sm font-semibold transition-colors whitespace-nowrap',
                                            dangChon
                                                ? chuDe.lopMucDangChon
                                                : gopLopCss('text-gray-700', chuDe.lopMucDiChuot)
                                        )}
                                    >
                                        <BieuTuong className="w-4 h-4 shrink-0" />
                                        <span>{nhanHienThi}</span>
                                    </Link>
                                );
                            })}
                        </nav>

                        {nguoiDung.role === 'ADMIN' && (
                            <div className="pt-3 border-t border-gray-100 space-y-1.5">
                                <div className="text-[10px] font-bold uppercase tracking-wider text-gray-400 px-1">
                                    Công cụ Quản trị viên
                                </div>
                                <a
                                    href="/api/docs"
                                    onClick={(suKien) => {
                                        const diaChiGoc = layDiaChiApiGoc();
                                        if (diaChiGoc) {
                                            suKien.preventDefault();
                                            window.open(`${diaChiGoc}/api/docs`, '_blank', 'noopener,noreferrer');
                                        }
                                    }}
                                    target="_blank"
                                    rel="noreferrer"
                                    className="flex items-center justify-between px-3 py-2 rounded-xl bg-gray-50 hover:bg-gray-100 text-xs font-bold text-gray-700"
                                >
                                    <span>Swagger OpenAPI Docs</span>
                                    <ExternalLink className="w-3.5 h-3.5" />
                                </a>
                            </div>
                        )}
                    </div>
                </aside>

                <main className="flex-1 min-w-0 bg-white rounded-2xl border border-gray-100 shadow-xs p-5 sm:p-6">
                    {duocPhepTruyCap ? (
                        children
                    ) : (
                        <div className="py-12 text-center space-y-3">
                            <ShieldBan className="w-10 h-10 text-[#d70018] mx-auto" />
                            <h2 className="text-lg font-extrabold text-gray-900">
                                Phân hệ không thuộc phạm vi vai trò của bạn
                            </h2>
                            <p className="text-sm text-gray-500 max-w-md mx-auto">
                                Vai trò <strong>{NHAN_VAI_TRO[nguoiDung.role]}</strong> không được cấp quyền thao tác tại mục này. Vui lòng quay lại trang làm việc chính.
                            </p>
                            <Link
                                href="/admin"
                                className="inline-flex items-center justify-center px-4 py-2 rounded-xl bg-[#d70018] text-white text-sm font-bold hover:bg-[#b30014]"
                            >
                                Về trang chính ({chuDe.tieuDe})
                            </Link>
                        </div>
                    )}
                </main>
            </div>
        </div>
    );
}
