'use client';

import { Suspense, useState, useEffect, useMemo } from 'react';
import Image from 'next/image';
import { useRouter, useSearchParams } from 'next/navigation';
import {
    Smartphone,
    Tv,
    Utensils,
    Laptop,
    Wind,
    Headphones,
    Zap,
    ChevronRight,
    SlidersHorizontal,
    Sparkles,
    Flame,
    RotateCcw,
    ShieldCheck,
    Clock,
    TrendingUp,
} from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, SU_KIEN_WEBSOCKET } from '@/hang-so';
import { useSuKienWebSocket } from '@/moc-xu-ly/useSuKienWebSocket';
import { DANH_MUC_SAN_PHAM } from '@/thu-vien/troGiupSanPham';
import { TheSanPham } from '@/thanh-phan/san-pham/TheSanPham';
import { LuoiKhungTaiSanPham } from '@/thanh-phan/san-pham/KhungTaiSanPham';
import { DemNguocFlashSale } from '@/thanh-phan/trang-chu/DemNguocFlashSale';
import { gopLopCss } from '@/thu-vien/tienIch';
import type {
    ChienDich,
    TongHopDanhMuc,
    SanPham,
    SuKienCapNhatTonKho,
    ThongKeCuaHang,
} from '@/kieu-du-lieu';

const BIEU_TUONG_DANH_MUC = {
    smartphone: Smartphone,
    tv: Tv,
    chef: Utensils,
    laptop: Laptop,
    wind: Wind,
    headphones: Headphones,
};

const TUY_CHON_SAP_XEP = [
    { giaTri: 'popular', nhan: 'Nổi bật' },
    { giaTri: 'discount', nhan: 'Giảm sâu nhất' },
    { giaTri: 'bestseller', nhan: 'Bán chạy nhất' },
    { giaTri: 'price_asc', nhan: 'Giá thấp → cao' },
    { giaTri: 'price_desc', nhan: 'Giá cao → thấp' },
    { giaTri: 'stock_asc', nhan: 'Sắp hết hàng' },
];

const NHAN_TRANG_THAI_CHIEN_DICH: Record<string, string> = {
    ACTIVE: 'Đang diễn ra',
    UPCOMING: 'Sắp mở bán',
    ENDED: 'Đã kết thúc',
    CANCELLED: 'Đã hủy',
};

/** Nội dung chính của trang chủ gian hàng EFSS Flash Sale. */
function NoiDungTrangChu() {
    const dieuHuong = useRouter();
    const thamSoTimKiem = useSearchParams();

    const tuKhoaTimKiem = thamSoTimKiem.get('search') || '';
    const danhMucChon = thamSoTimKiem.get('category') || 'ALL';
    const chiFlashSale = thamSoTimKiem.get('flashSale') === 'true';

    const [danhSachSanPham, datDanhSachSanPham] = useState<SanPham[]>([]);
    const [danhSachChienDich, datDanhSachChienDich] = useState<ChienDich[]>([]);
    const [maChienDichChon, datMaChienDichChon] = useState<number | null>(null);
    const [sanPhamChienDich, datSanPhamChienDich] = useState<SanPham[]>([]);
    const [danhSachDanhMuc, datDanhSachDanhMuc] = useState<TongHopDanhMuc[]>([]);
    const [thongKeCuaHang, datThongKeCuaHang] = useState<ThongKeCuaHang | null>(null);
    const [thuongHieuChon, datThuongHieuChon] = useState<string>('ALL');
    const [sapXepTheo, datSapXepTheo] = useState<string>('popular');
    const [dangTai, datDangTai] = useState(true);
    const [loi, datLoi] = useState<string | null>(null);

    // Tải danh mục, thống kê cửa hàng và danh sách chiến dịch Flash Sale
    useEffect(() => {
        const taiDuLieuNen = async () => {
            try {
                const [phanHoiDanhMuc, phanHoiThongKe, phanHoiChienDich] = await Promise.all([
                    goiApi.get<TongHopDanhMuc[]>(DIEM_CUOI_API.DANH_MUC_SAN_PHAM),
                    goiApi.get<ThongKeCuaHang>(DIEM_CUOI_API.THONG_KE_SAN_PHAM),
                    goiApi.get<ChienDich[]>(DIEM_CUOI_API.CHIEN_DICH),
                ]);
                datDanhSachDanhMuc(phanHoiDanhMuc.data);
                datThongKeCuaHang(phanHoiThongKe.data);
                datDanhSachChienDich(phanHoiChienDich.data);
                const chienDichDangMo =
                    phanHoiChienDich.data.find((cd) => cd.status === 'ACTIVE') ||
                    phanHoiChienDich.data[0];
                if (chienDichDangMo) datMaChienDichChon(chienDichDangMo.id);
            } catch (suCo) {
                console.error('Không thể tải dữ liệu nền gian hàng:', suCo);
            }
        };
        taiDuLieuNen();
    }, []);

    // Tải sản phẩm thuộc chiến dịch đang chọn
    useEffect(() => {
        if (!maChienDichChon) return;
        goiApi
            .get<SanPham[]>(DIEM_CUOI_API.SAN_PHAM_CHIEN_DICH(maChienDichChon))
            .then((phanHoi) => datSanPhamChienDich(phanHoi.data))
            .catch(() => datSanPhamChienDich([]));
    }, [maChienDichChon]);

    // Tải danh sách sản phẩm theo bộ lọc tìm kiếm, danh mục, thương hiệu và sắp xếp
    useEffect(() => {
        const taiSanPham = async () => {
            datDangTai(true);
            datLoi(null);
            try {
                const thamSo: Record<string, string> = {};
                if (tuKhoaTimKiem) thamSo.search = tuKhoaTimKiem;
                if (danhMucChon && danhMucChon !== 'ALL') thamSo.category = danhMucChon;
                if (thuongHieuChon !== 'ALL') thamSo.brand = thuongHieuChon;
                if (chiFlashSale) thamSo.flashSale = 'true';
                if (sapXepTheo !== 'popular') thamSo.sort = sapXepTheo;

                const phanHoi = await goiApi.get<SanPham[]>(DIEM_CUOI_API.SAN_PHAM, {
                    params: thamSo,
                });
                datDanhSachSanPham(phanHoi.data);
            } catch (suCo) {
                datLoi(
                    'Không thể tải danh sách sản phẩm. Hãy đảm bảo Backend Spring Boot đang chạy ở cổng 3001.'
                );
                console.error(suCo);
            } finally {
                datDangTai(false);
            }
        };

        taiSanPham();
    }, [tuKhoaTimKiem, danhMucChon, thuongHieuChon, chiFlashSale, sapXepTheo]);

    // Cập nhật tồn kho thời gian thực qua WebSocket
    useSuKienWebSocket<SuKienCapNhatTonKho>(
        SU_KIEN_WEBSOCKET.CAP_NHAT_TON_KHO,
        (suKien) => {
            const capNhatDanhSach = (danhSach: SanPham[]) =>
                danhSach.map((sanPham) =>
                    sanPham.id === suKien.productId
                        ? {
                              ...sanPham,
                              availableStock: suKien.availableStock,
                              reservedStock: suKien.reservedStock,
                              soldStock: suKien.soldStock,
                          }
                        : sanPham
                );
            datDanhSachSanPham(capNhatDanhSach);
            datSanPhamChienDich(capNhatDanhSach);
        },
        []
    );

    const chienDichDaChon = useMemo(
        () => danhSachChienDich.find((cd) => cd.id === maChienDichChon) || null,
        [danhSachChienDich, maChienDichChon]
    );

    const banDoSoLuongDanhMuc = useMemo(() => {
        const banDo: Record<string, number> = {};
        danhSachDanhMuc.forEach((muc) => {
            banDo[muc.category] = muc.count;
        });
        return banDo;
    }, [danhSachDanhMuc]);

    const cacThuongHieuKhaDung = useMemo(() => {
        const tapThuongHieu = new Set<string>();
        danhSachSanPham.forEach((sp) => {
            if (sp.brand) tapThuongHieu.add(sp.brand);
        });
        return Array.from(tapThuongHieu).sort();
    }, [danhSachSanPham]);

    const dangLocDuLieu = Boolean(
        tuKhoaTimKiem || danhMucChon !== 'ALL' || chiFlashSale || thuongHieuChon !== 'ALL'
    );

    const xuLyChonDanhMuc = (tenDanhMuc: string) => {
        datThuongHieuChon('ALL');
        if (tenDanhMuc === 'ALL') dieuHuong.push('/');
        else dieuHuong.push(`/?category=${encodeURIComponent(tenDanhMuc)}`);
    };

    const xuLyXoaTatCaBoLoc = () => {
        datThuongHieuChon('ALL');
        datSapXepTheo('popular');
        dieuHuong.push('/');
    };

    return (
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-5 space-y-6">
            {/* 1. KHU VỰC BANNER NỔI BẬT & DANH MỤC */}
            {!dangLocDuLieu && (
                <section className="grid grid-cols-1 lg:grid-cols-12 gap-4 items-stretch">
                    <aside className="hidden lg:flex lg:col-span-3 flex-col bg-white rounded-2xl border border-gray-100 shadow-xs overflow-hidden">
                        <div className="px-4 py-3 bg-gradient-to-r from-red-50 to-white border-b border-gray-100 flex items-center justify-between">
                            <span className="text-xs font-extrabold uppercase tracking-wider text-[#d70018]">
                                Danh mục sản phẩm
                            </span>
                            <span className="text-[11px] font-semibold text-gray-400">
                                {thongKeCuaHang?.totalProducts ?? 20} SP
                            </span>
                        </div>
                        <div className="flex-1 divide-y divide-gray-50">
                            {DANH_MUC_SAN_PHAM.map((danhMuc) => {
                                const BieuTuong = BIEU_TUONG_DANH_MUC[danhMuc.khoaBieuTuong];
                                return (
                                    <button
                                        key={danhMuc.ten}
                                        type="button"
                                        onClick={() => xuLyChonDanhMuc(danhMuc.ten)}
                                        className="w-full px-4 py-3 flex items-center justify-between gap-2 hover:bg-red-50/70 transition-colors group text-left cursor-pointer"
                                    >
                                        <div className="flex items-center gap-3 min-w-0">
                                            <div className="w-8 h-8 rounded-lg bg-red-50 text-[#d70018] group-hover:bg-[#d70018] group-hover:text-white flex items-center justify-center transition-colors shrink-0">
                                                <BieuTuong className="w-4 h-4" />
                                            </div>
                                            <div className="min-w-0">
                                                <div className="text-sm font-semibold text-gray-800 group-hover:text-[#d70018] truncate">
                                                    {danhMuc.ten}
                                                </div>
                                                <div className="text-[11px] text-gray-400 truncate">
                                                    {danhMuc.moTaNgan}
                                                </div>
                                            </div>
                                        </div>
                                        <div className="flex items-center gap-1 shrink-0">
                                            {banDoSoLuongDanhMuc[danhMuc.ten] !== undefined && (
                                                <span className="text-[11px] font-semibold text-gray-400">
                                                    {banDoSoLuongDanhMuc[danhMuc.ten]}
                                                </span>
                                            )}
                                            <ChevronRight className="w-4 h-4 text-gray-300 group-hover:text-[#d70018] group-hover:translate-x-0.5 transition-all" />
                                        </div>
                                    </button>
                                );
                            })}
                        </div>
                    </aside>

                    <div className="lg:col-span-6 relative rounded-2xl overflow-hidden shadow-md min-h-[270px] sm:min-h-[340px] flex flex-col justify-between bg-gradient-to-br from-[#9e0012] via-[#d70018] to-[#ff6b00]">
                        <Image
                            src="/images/hero-banner-1.jpg"
                            alt="Siêu Sale Công Nghệ EFSS"
                            fill
                            priority
                            className="object-cover opacity-90"
                        />
                        <div className="absolute inset-0 bg-gradient-to-r from-black/75 via-black/35 to-transparent" />

                        <div className="relative z-10 p-6 sm:p-7 flex flex-col justify-between h-full">
                            <div className="flex items-center gap-2">
                                <span className="inline-flex items-center gap-1 px-3 py-1 rounded-full bg-amber-300 text-[#990011] text-xs font-extrabold uppercase tracking-wide shadow-sm">
                                    <Zap className="w-3.5 h-3.5 fill-[#990011]" />
                                    EFSS Modular Monolith · Java 21
                                </span>
                                <span className="hidden sm:inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-white/15 backdrop-blur-sm text-white text-[11px] font-semibold">
                                    <ShieldCheck className="w-3.5 h-3.5 text-emerald-300" />
                                    Chống Oversell 100%
                                </span>
                            </div>

                            <div className="max-w-md space-y-2.5 my-4">
                                <h1 className="text-2xl sm:text-4xl font-extrabold text-white leading-tight drop-shadow">
                                    Săn Deal Giá Sốc
                                    <span className="block text-amber-300">Giảm Tới 38% Hôm Nay</span>
                                </h1>
                                <p className="text-xs sm:text-sm text-white/90 leading-relaxed">
                                    Hàng chính hãng 100% · Chốt giá Flash Sale tức thì · Giữ hàng ưu tiên 10 phút thanh toán an toàn.
                                </p>
                            </div>

                            <div className="flex flex-wrap items-center gap-3">
                                <button
                                    type="button"
                                    onClick={() => dieuHuong.push('/?flashSale=true')}
                                    className="inline-flex items-center gap-2 px-5 py-2.5 rounded-full bg-amber-300 hover:bg-amber-200 text-[#990011] font-extrabold text-sm shadow-lg transition-all cursor-pointer"
                                >
                                    <Flame className="w-4 h-4 fill-[#d70018] text-[#d70018]" />
                                    <span>Săn Flash Sale Ngay</span>
                                </button>
                                <div className="flex items-center gap-3 text-white/90 text-xs bg-black/30 backdrop-blur-sm px-3.5 py-2 rounded-full">
                                    <span className="flex items-center gap-1">
                                        <TrendingUp className="w-3.5 h-3.5 text-emerald-300" />
                                        <strong>{thongKeCuaHang?.totalSoldStock ?? 600}+</strong> đã bán
                                    </span>
                                    <span className="text-white/40">|</span>
                                    <span className="flex items-center gap-1">
                                        <Clock className="w-3.5 h-3.5 text-amber-300" />
                                        Giữ chỗ <strong>10 phút</strong>
                                    </span>
                                </div>
                            </div>
                        </div>
                    </div>

                    <div className="lg:col-span-3 grid grid-cols-2 lg:grid-cols-1 gap-4">
                        <button
                            type="button"
                            onClick={() => xuLyChonDanhMuc('Gia dụng nhà bếp')}
                            className="relative rounded-2xl overflow-hidden shadow-sm hover:shadow-lg transition-all group min-h-[150px] text-left cursor-pointer"
                        >
                            <Image
                                src="/images/promo-side-1.jpg"
                                alt="Gia dụng nhà bếp"
                                fill
                                className="object-cover group-hover:scale-105 transition-transform duration-300"
                            />
                            <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/30 to-transparent" />
                            <div className="relative z-10 p-4 h-full flex flex-col justify-end">
                                <span className="inline-block w-fit px-2 py-0.5 rounded bg-[#d70018] text-white text-[10px] font-bold uppercase mb-1">
                                    Giảm đến 38%
                                </span>
                                <h3 className="text-sm sm:text-base font-extrabold text-white leading-snug">
                                    Gia Dụng Nhà Bếp Philips &amp; DeLonghi
                                </h3>
                                <span className="text-[11px] text-amber-300 font-semibold mt-0.5 inline-flex items-center gap-0.5">
                                    Xem ngay <ChevronRight className="w-3 h-3" />
                                </span>
                            </div>
                        </button>

                        <button
                            type="button"
                            onClick={() => xuLyChonDanhMuc('Chăm sóc sức khỏe')}
                            className="relative rounded-2xl overflow-hidden shadow-sm hover:shadow-lg transition-all group min-h-[150px] text-left cursor-pointer"
                        >
                            <Image
                                src="/images/promo-side-2.jpg"
                                alt="Sức khỏe & Âm thanh"
                                fill
                                className="object-cover group-hover:scale-105 transition-transform duration-300"
                            />
                            <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/30 to-transparent" />
                            <div className="relative z-10 p-4 h-full flex flex-col justify-end">
                                <span className="inline-block w-fit px-2 py-0.5 rounded bg-amber-400 text-gray-950 text-[10px] font-extrabold uppercase mb-1">
                                    Chính hãng 100%
                                </span>
                                <h3 className="text-sm sm:text-base font-extrabold text-white leading-snug">
                                    Dyson &amp; Roborock Làm Sạch Thông Minh
                                </h3>
                                <span className="text-[11px] text-amber-300 font-semibold mt-0.5 inline-flex items-center gap-0.5">
                                    Khám phá <ChevronRight className="w-3 h-3" />
                                </span>
                            </div>
                        </button>
                    </div>
                </section>
            )}

            {/* 2. KHU VỰC CHIẾN DỊCH FLASH SALE NỔI BẬT (Đồng bộ giờ máy chủ BR-01) */}
            {!dangLocDuLieu && danhSachChienDich.length > 0 && (
                <section className="rounded-2xl bg-gradient-to-r from-[#c80015] via-[#df1b1b] to-[#ff6b00] p-4 sm:p-5 shadow-lg">
                    <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 mb-4">
                        <div className="flex flex-wrap items-center gap-3">
                            <div className="inline-flex items-center gap-2">
                                <span className="w-9 h-9 rounded-xl bg-amber-300 text-[#b30014] flex items-center justify-center shadow">
                                    <Zap className="w-5 h-5 fill-[#b30014]" />
                                </span>
                                <div>
                                    <h2 className="text-xl sm:text-2xl font-extrabold text-white tracking-tight uppercase italic">
                                        {chienDichDaChon?.campaignName || 'Flash Sale Giá Sốc'}
                                    </h2>
                                    <p className="text-xs text-white/85">
                                        Đồng bộ giờ máy chủ (lệch ≤ 1s) · Hết suất tự động đóng deal
                                    </p>
                                </div>
                            </div>

                            {chienDichDaChon &&
                                (chienDichDaChon.status === 'ACTIVE' ||
                                    chienDichDaChon.status === 'UPCOMING') && (
                                    <div className="flex items-center gap-2 bg-black/20 px-3 py-1.5 rounded-xl">
                                        <span className="text-xs font-semibold text-white/90">
                                            {chienDichDaChon.status === 'UPCOMING'
                                                ? 'Mở bán sau:'
                                                : 'Kết thúc sau:'}
                                        </span>
                                        <DemNguocFlashSale
                                            thoiDiemDichIso={
                                                chienDichDaChon.status === 'UPCOMING'
                                                    ? chienDichDaChon.startAt
                                                    : chienDichDaChon.endAt
                                            }
                                        />
                                    </div>
                                )}
                        </div>

                        {/* Các thẻ chuyển chiến dịch từ cơ sở dữ liệu */}
                        <div className="flex items-center gap-2 overflow-x-auto">
                            {danhSachChienDich.slice(0, 3).map((chienDich) => (
                                <button
                                    key={chienDich.id}
                                    type="button"
                                    onClick={() => datMaChienDichChon(chienDich.id)}
                                    className={gopLopCss(
                                        'px-3.5 py-1.5 rounded-xl text-center transition-all whitespace-nowrap cursor-pointer',
                                        maChienDichChon === chienDich.id
                                            ? 'bg-white text-[#d70018] shadow-sm'
                                            : 'bg-white/15 text-white hover:bg-white/25'
                                    )}
                                >
                                    <div className="text-xs font-extrabold">
                                        {NHAN_TRANG_THAI_CHIEN_DICH[chienDich.status] ||
                                            chienDich.status}
                                    </div>
                                    <div className="text-[10px] opacity-80">
                                        {chienDich.itemCount} sản phẩm
                                    </div>
                                </button>
                            ))}
                        </div>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                        {sanPhamChienDich.slice(0, 4).map((sanPham) => (
                            <TheSanPham
                                key={`cd-${maChienDichChon}-${sanPham.id}`}
                                sanPham={sanPham}
                            />
                        ))}
                    </div>
                </section>
            )}

            {/* 3. THANH LỌC, SẮP XẾP VÀ LƯỚI DANH MỤC SẢN PHẨM */}
            <section className="space-y-4">
                <div className="bg-white rounded-2xl border border-gray-100 shadow-xs p-4 space-y-3">
                    <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
                        <div className="flex items-center gap-2 flex-wrap">
                            <Sparkles className="w-5 h-5 text-[#d70018]" />
                            <h2 className="text-lg sm:text-xl font-extrabold text-gray-900">
                                {tuKhoaTimKiem
                                    ? `Kết quả tìm kiếm "${tuKhoaTimKiem}"`
                                    : chiFlashSale
                                      ? 'Tất cả Deal Flash Sale Đang Mở'
                                      : danhMucChon !== 'ALL'
                                        ? danhMucChon
                                        : 'Gợi Ý Hôm Nay — Tất Cả Sản Phẩm'}
                            </h2>
                            <span className="px-2.5 py-0.5 rounded-full bg-red-50 text-[#d70018] text-xs font-bold">
                                {danhSachSanPham.length} sản phẩm
                            </span>
                            {dangLocDuLieu && (
                                <button
                                    type="button"
                                    onClick={xuLyXoaTatCaBoLoc}
                                    className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-gray-100 hover:bg-gray-200 text-gray-700 text-xs font-semibold transition-colors cursor-pointer"
                                >
                                    <RotateCcw className="w-3 h-3" />
                                    Xóa bộ lọc
                                </button>
                            )}
                        </div>

                        <div className="flex items-center gap-2 overflow-x-auto pb-0.5">
                            <span className="inline-flex items-center gap-1 text-xs font-semibold text-gray-500 shrink-0">
                                <SlidersHorizontal className="w-3.5 h-3.5" />
                                Sắp xếp:
                            </span>
                            {TUY_CHON_SAP_XEP.map((tuyChon) => (
                                <button
                                    key={tuyChon.giaTri}
                                    type="button"
                                    onClick={() => datSapXepTheo(tuyChon.giaTri)}
                                    className={gopLopCss(
                                        'px-3 py-1.5 rounded-lg text-xs font-semibold whitespace-nowrap transition-colors cursor-pointer',
                                        sapXepTheo === tuyChon.giaTri
                                            ? 'bg-[#d70018] text-white shadow-xs'
                                            : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                                    )}
                                >
                                    {tuyChon.nhan}
                                </button>
                            ))}
                        </div>
                    </div>

                    {cacThuongHieuKhaDung.length > 1 && (
                        <div className="flex items-center gap-1.5 flex-wrap pt-2 border-t border-gray-100">
                            <span className="text-xs font-semibold text-gray-400 mr-1">
                                Thương hiệu:
                            </span>
                            <button
                                type="button"
                                onClick={() => datThuongHieuChon('ALL')}
                                className={gopLopCss(
                                    'px-3 py-1 rounded-full text-xs font-semibold border transition-colors cursor-pointer',
                                    thuongHieuChon === 'ALL'
                                        ? 'border-[#d70018] bg-red-50 text-[#d70018]'
                                        : 'border-gray-200 bg-white text-gray-600 hover:border-red-200'
                                )}
                            >
                                Tất cả
                            </button>
                            {cacThuongHieuKhaDung.map((thuongHieu) => (
                                <button
                                    key={thuongHieu}
                                    type="button"
                                    onClick={() => datThuongHieuChon(thuongHieu)}
                                    className={gopLopCss(
                                        'px-3 py-1 rounded-full text-xs font-semibold border transition-colors cursor-pointer',
                                        thuongHieuChon === thuongHieu
                                            ? 'border-[#d70018] bg-red-50 text-[#d70018]'
                                            : 'border-gray-200 bg-white text-gray-600 hover:border-red-200'
                                    )}
                                >
                                    {thuongHieu}
                                </button>
                            ))}
                        </div>
                    )}
                </div>

                {dangTai ? (
                    <LuoiKhungTaiSanPham soLuong={8} />
                ) : loi ? (
                    <div className="bg-white rounded-2xl border border-red-100 p-10 text-center space-y-3">
                        <p className="text-[#d70018] font-semibold">{loi}</p>
                        <button
                            type="button"
                            onClick={() => window.location.reload()}
                            className="px-4 py-2 rounded-lg bg-[#d70018] text-white text-sm font-bold cursor-pointer"
                        >
                            Thử tải lại
                        </button>
                    </div>
                ) : danhSachSanPham.length === 0 ? (
                    <div className="bg-white rounded-2xl border border-gray-100 p-12 text-center space-y-3">
                        <p className="text-gray-600 font-medium">
                            Không tìm thấy sản phẩm phù hợp với bộ lọc hiện tại.
                        </p>
                        <button
                            type="button"
                            onClick={xuLyXoaTatCaBoLoc}
                            className="px-4 py-2 rounded-lg bg-[#d70018] text-white text-sm font-bold cursor-pointer"
                        >
                            Xem tất cả sản phẩm
                        </button>
                    </div>
                ) : (
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-4">
                        {danhSachSanPham.map((sanPham) => (
                            <TheSanPham key={sanPham.id} sanPham={sanPham} />
                        ))}
                    </div>
                )}
            </section>
        </div>
    );
}

/** Trang chủ gian hàng EFSS bọc trong Suspense để đọc tham số URL an toàn. */
export default function TrangChu() {
    return (
        <Suspense
            fallback={
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
                    <LuoiKhungTaiSanPham soLuong={8} />
                </div>
            }
        >
            <NoiDungTrangChu />
        </Suspense>
    );
}
