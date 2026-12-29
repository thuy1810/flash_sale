'use client';

import { useState, FormEvent, useEffect } from 'react';
import Link from 'next/link';
import { usePathname, useRouter, useSearchParams } from 'next/navigation';
import {
    Search,
    ShoppingCart,
    Zap,
    User as BieuTuongNguoiDung,
    LogOut,
    ShieldCheck,
    ClipboardList,
    PhoneCall,
    Truck,
    BadgeCheck,
    Menu,
    ChevronDown,
    X,
} from 'lucide-react';
import { gopLopCss } from '@/thu-vien/tienIch';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { useGioHang } from '@/ngu-canh/NguCanhGioHang';
import { useNguCanhWebSocket } from '@/ngu-canh/NguCanhWebSocket';
import { DANH_MUC_SAN_PHAM } from '@/thu-vien/troGiupSanPham';
import { NHAN_VAI_TRO } from '@/hang-so';

/**
 * Thanh đầu trang chính của gian hàng EFSS Flash Sale:
 * hiển thị trạng thái kết nối kho thời gian thực, thanh tìm kiếm, danh mục, giỏ hàng và tài khoản.
 */
export function ThanhDauTrang() {
    const duongDanHienTai = usePathname();
    const boDieuHuong = useRouter();
    const thamSoTruyVan = useSearchParams();
    const { nguoiDung, daDangNhap, laNhanVien, dangTai, dangXuat } = useXacThuc();
    const { tongSoLuong } = useGioHang();
    const { daKetNoi } = useNguCanhWebSocket();

    const [daGanKet, datDaGanKet] = useState(false);
    const [tuKhoaTimKiem, datTuKhoaTimKiem] = useState(thamSoTruyVan.get('search') || '');
    const [moMenuDiDong, datMoMenuDiDong] = useState(false);
    const [moDanhMucThaXuong, datMoDanhMucThaXuong] = useState(false);

    useEffect(() => {
        datDaGanKet(true);
    }, []);

    const ketNoiTrucTuyen = daGanKet && daKetNoi;
    const soLuongGioHienTai = daGanKet ? tongSoLuong : 0;
    const laNhanVienHienTai = daGanKet && laNhanVien;
    const hienDangTaiXacThuc = !daGanKet || dangTai;

    const danhMucDangChon = thamSoTruyVan.get('category') || 'ALL';
    const dangLocFlashSale = thamSoTruyVan.get('flashSale') === 'true';

    useEffect(() => {
        datTuKhoaTimKiem(thamSoTruyVan.get('search') || '');
    }, [thamSoTruyVan]);

    const xuLyTimKiem = (suKien: FormEvent) => {
        suKien.preventDefault();
        const thamSo = new URLSearchParams();
        if (tuKhoaTimKiem.trim()) {
            thamSo.set('search', tuKhoaTimKiem.trim());
        }
        const chuoiTruyVan = thamSo.toString();
        boDieuHuong.push(chuoiTruyVan ? `/?${chuoiTruyVan}` : '/');
        datMoMenuDiDong(false);
    };

    const chuyenDenDanhMuc = (danhMuc: string) => {
        datMoDanhMucThaXuong(false);
        datMoMenuDiDong(false);
        if (danhMuc === 'ALL') {
            boDieuHuong.push('/');
        } else if (danhMuc === 'FLASH') {
            boDieuHuong.push('/?flashSale=true');
        } else {
            boDieuHuong.push(`/?category=${encodeURIComponent(danhMuc)}`);
        }
    };

    return (
        <header className="sticky top-0 z-50 shadow-md">
            {/* Thanh tiện ích phía trên cùng */}
            <div className="bg-[#a80012] text-white/95 text-xs border-b border-white/10">
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-8 flex items-center justify-between gap-4">
                    <div className="flex items-center gap-4 overflow-hidden">
                        <span className="inline-flex items-center gap-1.5 whitespace-nowrap font-medium">
                            <BadgeCheck className="w-3.5 h-3.5 text-amber-300" />
                            100% Hàng chính hãng
                        </span>
                        <span className="hidden sm:inline-flex items-center gap-1.5 whitespace-nowrap text-white/85">
                            <Truck className="w-3.5 h-3.5 text-amber-300" />
                            Giao nhanh 2H · Đổi trả dễ dàng
                        </span>
                        <span className="hidden md:inline-flex items-center gap-1.5 whitespace-nowrap text-white/85">
                            <PhoneCall className="w-3.5 h-3.5 text-amber-300" />
                            Hotline: <strong className="text-white">1900 6868</strong>
                        </span>
                    </div>

                    <div className="flex items-center gap-3 shrink-0">
                        <div
                            className="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-full bg-black/20 text-[11px] font-medium"
                            title="Trạng thái kết nối tồn kho thời gian thực WebSocket"
                        >
                            <span
                                className={gopLopCss(
                                    'w-2 h-2 rounded-full',
                                    ketNoiTrucTuyen ? 'bg-emerald-400 animate-pulse' : 'bg-amber-400'
                                )}
                            />
                            <span className="hidden sm:inline">
                                {ketNoiTrucTuyen ? 'Kho Realtime' : 'Đang kết nối...'}
                            </span>
                        </div>

                        {laNhanVienHienTai && (
                            <Link
                                href="/admin"
                                className={gopLopCss(
                                    'inline-flex items-center gap-1 hover:text-amber-300 transition-colors font-semibold',
                                    duongDanHienTai.startsWith('/admin') && 'text-amber-300'
                                )}
                            >
                                <ShieldCheck className="w-3.5 h-3.5" />
                                <span>Cổng Nội bộ ({NHAN_VAI_TRO[nguoiDung!.role] || nguoiDung!.role})</span>
                            </Link>
                        )}
                    </div>
                </div>
            </div>

            {/* Thanh điều hướng thương hiệu chính */}
            <div className="bg-[#d70018] text-white">
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between gap-3 md:gap-5">
                    <Link href="/" className="flex items-center gap-2 shrink-0 group">
                        <div className="w-9 h-9 rounded-xl bg-white text-[#d70018] flex items-center justify-center shadow-sm group-hover:scale-105 transition-transform">
                            <Zap className="w-5 h-5 fill-[#d70018]" />
                        </div>
                        <div className="leading-tight">
                            <div className="text-lg sm:text-xl font-extrabold tracking-tight flex items-center">
                                EF<span className="text-amber-300">SS</span>
                            </div>
                            <div className="hidden sm:block text-[10px] text-white/80 font-medium tracking-wider uppercase">
                                Điện máy &amp; Công nghệ
                            </div>
                        </div>
                    </Link>

                    {/* Nút thả xuống chọn danh mục sản phẩm */}
                    <div className="relative hidden lg:block">
                        <button
                            type="button"
                            onClick={() => datMoDanhMucThaXuong((truocDo) => !truocDo)}
                            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-white/15 hover:bg-white/25 transition-colors text-sm font-semibold cursor-pointer"
                        >
                            <Menu className="w-4 h-4" />
                            <span>Danh mục</span>
                            <ChevronDown
                                className={gopLopCss(
                                    'w-3.5 h-3.5 transition-transform',
                                    moDanhMucThaXuong && 'rotate-180'
                                )}
                            />
                        </button>

                        {moDanhMucThaXuong && (
                            <>
                                <div
                                    className="fixed inset-0 z-40"
                                    onClick={() => datMoDanhMucThaXuong(false)}
                                />
                                <div className="absolute left-0 top-full mt-2 w-64 bg-white text-gray-800 rounded-xl shadow-xl border border-gray-100 py-2 z-50">
                                    <button
                                        type="button"
                                        onClick={() => chuyenDenDanhMuc('ALL')}
                                        className="w-full text-left px-4 py-2.5 text-sm hover:bg-red-50 hover:text-[#d70018] font-semibold flex items-center justify-between cursor-pointer"
                                    >
                                        <span>Tất cả sản phẩm</span>
                                        <span className="text-xs text-gray-400">20+</span>
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => chuyenDenDanhMuc('FLASH')}
                                        className="w-full text-left px-4 py-2.5 text-sm hover:bg-red-50 text-[#d70018] font-bold flex items-center gap-2 cursor-pointer"
                                    >
                                        <Zap className="w-4 h-4 fill-[#d70018]" />
                                        <span>Săn Deal Flash Sale</span>
                                    </button>
                                    <div className="my-1 border-t border-gray-100" />
                                    {DANH_MUC_SAN_PHAM.map((danhMuc) => (
                                        <button
                                            key={danhMuc.ten}
                                            type="button"
                                            onClick={() => chuyenDenDanhMuc(danhMuc.ten)}
                                            className={gopLopCss(
                                                'w-full text-left px-4 py-2 text-sm hover:bg-red-50 hover:text-[#d70018] transition-colors cursor-pointer',
                                                danhMucDangChon === danhMuc.ten &&
                                                    'bg-red-50 text-[#d70018] font-semibold'
                                            )}
                                        >
                                            <div>{danhMuc.ten}</div>
                                            <div className="text-[11px] text-gray-400">{danhMuc.moTaNgan}</div>
                                        </button>
                                    ))}
                                </div>
                            </>
                        )}
                    </div>

                    {/* Ô tìm kiếm sản phẩm */}
                    <form onSubmit={xuLyTimKiem} className="flex-1 max-w-xl">
                        <div className="relative flex items-center">
                            <input
                                type="text"
                                value={tuKhoaTimKiem}
                                onChange={(suKien) => datTuKhoaTimKiem(suKien.target.value)}
                                placeholder="Bạn cần tìm gì? (iPhone 16, Tivi OLED, Nồi chiên, Dyson...)"
                                className="w-full h-10 pl-4 pr-20 rounded-full bg-white text-gray-900 placeholder:text-gray-400 text-sm focus:outline-none focus:ring-2 focus:ring-amber-300 shadow-inner"
                            />
                            {tuKhoaTimKiem && (
                                <button
                                    type="button"
                                    onClick={() => {
                                        datTuKhoaTimKiem('');
                                        boDieuHuong.push('/');
                                    }}
                                    className="absolute right-12 p-1 text-gray-400 hover:text-gray-600 cursor-pointer"
                                    aria-label="Xóa từ khóa"
                                >
                                    <X className="w-4 h-4" />
                                </button>
                            )}
                            <button
                                type="submit"
                                className="absolute right-1 h-8 px-3.5 rounded-full bg-[#d70018] hover:bg-[#b30014] text-white flex items-center justify-center transition-colors cursor-pointer"
                                aria-label="Tìm kiếm"
                            >
                                <Search className="w-4 h-4" />
                            </button>
                        </div>
                    </form>

                    {/* Cụm biểu tượng hành động bên phải */}
                    <div className="flex items-center gap-1.5 sm:gap-2 shrink-0">
                        {laNhanVienHienTai ? (
                            <Link
                                href="/admin"
                                className={gopLopCss(
                                    'inline-flex items-center gap-1.5 px-3 py-2 rounded-lg text-sm font-bold bg-white/15 hover:bg-white/25 transition-colors',
                                    duongDanHienTai.startsWith('/admin') && 'bg-white/25 ring-1 ring-white/40'
                                )}
                            >
                                <ShieldCheck className="w-4 h-4 text-amber-300" />
                                <span className="hidden sm:inline">Cổng làm việc</span>
                            </Link>
                        ) : (
                            <>
                                <Link
                                    href="/reservations"
                                    className={gopLopCss(
                                        'hidden md:inline-flex items-center gap-1.5 px-3 py-2 rounded-lg text-sm font-medium hover:bg-white/15 transition-colors',
                                        duongDanHienTai === '/reservations' && 'bg-white/20'
                                    )}
                                >
                                    <ClipboardList className="w-4 h-4" />
                                    <span>Đơn hàng</span>
                                </Link>

                                <Link
                                    href="/cart"
                                    className={gopLopCss(
                                        'relative inline-flex items-center gap-1.5 px-3 py-2 rounded-lg text-sm font-semibold bg-white/15 hover:bg-white/25 transition-colors',
                                        duongDanHienTai === '/cart' && 'bg-white/25 ring-1 ring-white/40'
                                    )}
                                >
                                    <ShoppingCart className="w-4 h-4" />
                                    <span className="hidden sm:inline">Giỏ hàng</span>
                                    <span className="inline-flex items-center justify-center min-w-[20px] h-5 px-1.5 rounded-full bg-amber-300 text-[#990011] text-xs font-extrabold">
                                        {soLuongGioHienTai}
                                    </span>
                                </Link>
                            </>
                        )}

                        {hienDangTaiXacThuc ? (
                            <span className="text-xs px-2 text-white/75">...</span>
                        ) : daDangNhap ? (
                            <div className="hidden sm:flex items-center gap-1.5 pl-1">
                                <div className="flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-black/15 text-xs">
                                    <BieuTuongNguoiDung className="w-3.5 h-3.5 text-amber-300" />
                                    <span className="max-w-[120px] truncate font-medium">
                                        {nguoiDung?.name || nguoiDung?.email}
                                    </span>
                                </div>
                                <button
                                    type="button"
                                    onClick={() => dangXuat()}
                                    title="Đăng xuất"
                                    className="p-2 rounded-lg hover:bg-white/15 transition-colors cursor-pointer"
                                >
                                    <LogOut className="w-4 h-4" />
                                </button>
                            </div>
                        ) : (
                            <Link
                                href="/login"
                                className="hidden sm:inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-white text-[#d70018] hover:bg-amber-50 text-sm font-bold shadow-sm transition-colors"
                            >
                                <BieuTuongNguoiDung className="w-4 h-4" />
                                <span>Đăng nhập</span>
                            </Link>
                        )}

                        <button
                            type="button"
                            onClick={() => datMoMenuDiDong((truocDo) => !truocDo)}
                            className="md:hidden p-2 rounded-lg hover:bg-white/15 cursor-pointer"
                            aria-label="Menu"
                        >
                            {moMenuDiDong ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
                        </button>
                    </div>
                </div>
            </div>

            {/* Dải chọn nhanh danh mục trên màn hình rộng */}
            <div className="bg-white border-b border-gray-200 hidden md:block">
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-10 flex items-center gap-1 overflow-x-auto text-xs font-semibold">
                    <button
                        type="button"
                        onClick={() => chuyenDenDanhMuc('ALL')}
                        className={gopLopCss(
                            'px-3 py-1.5 rounded-full whitespace-nowrap transition-colors cursor-pointer',
                            duongDanHienTai === '/' && danhMucDangChon === 'ALL' && !dangLocFlashSale
                                ? 'bg-[#d70018] text-white'
                                : 'text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                        )}
                    >
                        Tất cả
                    </button>
                    <button
                        type="button"
                        onClick={() => chuyenDenDanhMuc('FLASH')}
                        className={gopLopCss(
                            'inline-flex items-center gap-1 px-3 py-1.5 rounded-full whitespace-nowrap transition-colors cursor-pointer',
                            dangLocFlashSale
                                ? 'bg-gradient-to-r from-[#d70018] to-orange-500 text-white shadow-sm'
                                : 'text-[#d70018] bg-red-50 hover:bg-red-100'
                        )}
                    >
                        <Zap className="w-3.5 h-3.5 fill-current" />
                        <span>Flash Sale Hot</span>
                    </button>
                    {DANH_MUC_SAN_PHAM.map((danhMuc) => (
                        <button
                            key={danhMuc.ten}
                            type="button"
                            onClick={() => chuyenDenDanhMuc(danhMuc.ten)}
                            className={gopLopCss(
                                'px-3 py-1.5 rounded-full whitespace-nowrap transition-colors cursor-pointer',
                                danhMucDangChon === danhMuc.ten
                                    ? 'bg-[#d70018] text-white'
                                    : 'text-gray-600 hover:bg-gray-100 hover:text-[#d70018]'
                            )}
                        >
                            {danhMuc.ten}
                        </button>
                    ))}
                </div>
            </div>

            {/* Ngăn kéo điều hướng cho thiết bị di động */}
            {moMenuDiDong && (
                <div className="md:hidden bg-white border-b border-gray-200 shadow-lg px-4 py-3 space-y-2">
                    <div className="flex flex-wrap gap-1.5 pb-2 border-b border-gray-100">
                        <button
                            type="button"
                            onClick={() => chuyenDenDanhMuc('ALL')}
                            className="px-2.5 py-1 rounded-full text-xs font-semibold bg-gray-100 text-gray-800"
                        >
                            Tất cả
                        </button>
                        <button
                            type="button"
                            onClick={() => chuyenDenDanhMuc('FLASH')}
                            className="px-2.5 py-1 rounded-full text-xs font-semibold bg-red-50 text-[#d70018]"
                        >
                            ⚡ Flash Sale
                        </button>
                        {DANH_MUC_SAN_PHAM.map((danhMuc) => (
                            <button
                                key={danhMuc.ten}
                                type="button"
                                onClick={() => chuyenDenDanhMuc(danhMuc.ten)}
                                className="px-2.5 py-1 rounded-full text-xs font-medium bg-gray-100 text-gray-700"
                            >
                                {danhMuc.tenNgan}
                            </button>
                        ))}
                    </div>
                    <div className="flex items-center justify-between pt-1">
                        <div className="flex gap-3 text-sm font-medium">
                            <Link
                                href="/reservations"
                                onClick={() => datMoMenuDiDong(false)}
                                className="text-gray-700 hover:text-[#d70018]"
                            >
                                Đơn hàng của tôi
                            </Link>
                            {laNhanVien && (
                                <Link
                                    href="/admin"
                                    onClick={() => datMoMenuDiDong(false)}
                                    className="text-gray-700 hover:text-[#d70018]"
                                >
                                    Quản trị
                                </Link>
                            )}
                        </div>
                        {daDangNhap ? (
                            <button
                                type="button"
                                onClick={() => {
                                    dangXuat();
                                    datMoMenuDiDong(false);
                                }}
                                className="text-sm font-semibold text-[#d70018]"
                            >
                                Đăng xuất
                            </button>
                        ) : (
                            <Link
                                href="/login"
                                onClick={() => datMoMenuDiDong(false)}
                                className="text-sm font-bold text-[#d70018]"
                            >
                                Đăng nhập
                            </Link>
                        )}
                    </div>
                </div>
            )}
        </header>
    );
}
