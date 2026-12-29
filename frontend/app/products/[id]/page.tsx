'use client';

import { toast } from 'sonner';
import Link from 'next/link';
import Image from 'next/image';
import { useState, useEffect, useCallback } from 'react';
import { useParams, useRouter } from 'next/navigation';
import {
    ShoppingCart,
    Zap,
    Star,
    ShieldCheck,
    Truck,
    RotateCcw,
    ChevronRight,
    CheckCircle2,
    Radio,
    Minus,
    Plus,
    ShieldAlert,
} from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, SU_KIEN_WEBSOCKET } from '@/hang-so';
import { dinhDangTienTe } from '@/thu-vien/tienIch';
import { tinhPhanTramGiam, layAnhSanPham } from '@/thu-vien/troGiupSanPham';
import { useGioHang } from '@/ngu-canh/NguCanhGioHang';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { useSuKienWebSocket } from '@/moc-xu-ly/useSuKienWebSocket';
import { NhanTonKho } from '@/thanh-phan/san-pham/NhanTonKho';
import { DemNguocFlashSale } from '@/thanh-phan/trang-chu/DemNguocFlashSale';
import { HopThoaiCaptcha } from '@/thanh-phan/bao-mat/HopThoaiCaptcha';
import { NutBam, VongXoayTrang } from '@/thanh-phan/giao-dien';
import type { SanPham, SuKienCapNhatTonKho } from '@/kieu-du-lieu';

/** Trang chi tiết sản phẩm Flash Sale hỗ trợ theo dõi tồn kho thời gian thực và mua ngay. */
export default function TrangChiTietSanPham() {
    const thamSoDuongDan = useParams();
    const dieuHuong = useRouter();
    const { themSanPham } = useGioHang();
    const { daDangNhap, laNhanVien } = useXacThuc();
    const maSanPham = Number(thamSoDuongDan.id);

    const [sanPham, datSanPham] = useState<SanPham | null>(null);
    const [soLuong, datSoLuong] = useState(1);
    const [dangTai, datDangTai] = useState(true);
    const [dangMua, datDangMua] = useState(false);
    const [moHopThoaiCaptcha, datMoHopThoaiCaptcha] = useState(false);
    const [loi, datLoi] = useState<string | null>(null);

    // Tải thông tin chi tiết sản phẩm theo mã
    useEffect(() => {
        const taiChiTietSanPham = async () => {
            try {
                const phanHoi = await goiApi.get<SanPham>(
                    DIEM_CUOI_API.CHI_TIET_SAN_PHAM(maSanPham)
                );
                datSanPham(phanHoi.data);
            } catch (suCo) {
                datLoi('Không tìm thấy sản phẩm');
                console.error(suCo);
            } finally {
                datDangTai(false);
            }
        };
        if (maSanPham) taiChiTietSanPham();
    }, [maSanPham]);

    // Cập nhật tồn kho sản phẩm tức thì khi nhận sự kiện WebSocket
    useSuKienWebSocket<SuKienCapNhatTonKho>(
        SU_KIEN_WEBSOCKET.CAP_NHAT_TON_KHO,
        (suKien) => {
            if (suKien.productId === maSanPham) {
                datSanPham((truocDo) =>
                    truocDo
                        ? {
                              ...truocDo,
                              availableStock: suKien.availableStock,
                              reservedStock: suKien.reservedStock,
                              soldStock: suKien.soldStock,
                          }
                        : null
                );
            }
        },
        [maSanPham]
    );

    const xuLyThemVaoGio = useCallback(() => {
        if (!sanPham) return;
        themSanPham(sanPham, soLuong);
        toast.success(`Đã thêm ${soLuong} × "${sanPham.name}" vào giỏ hàng`);
    }, [sanPham, soLuong, themSanPham]);

    const thucHienMuaNgay = useCallback(
        async (tieuDeCaptcha?: Record<string, string>) => {
            if (!sanPham) return;
            if (!daDangNhap) {
                dieuHuong.push(`/login?redirect=/products/${sanPham.id}`);
                return;
            }
            datDangMua(true);
            try {
                const phanHoi = await goiApi.post(
                    DIEM_CUOI_API.MUA_NGAY,
                    {
                        items: [
                            {
                                productId: sanPham.id,
                                campaignItemId: sanPham.campaignItemId ?? undefined,
                                quantity: soLuong,
                            },
                        ],
                        idempotencyKey: self.crypto.randomUUID(),
                        sourceType: 'BUY_NOW',
                    },
                    tieuDeCaptcha ? { headers: tieuDeCaptcha } : undefined
                );
                toast.success('Đã giữ hàng 10 phút & khởi tạo đơn hàng thành công!');
                dieuHuong.push(`/checkout?reservationId=${phanHoi.data.id}`);
            } catch (suCo: any) {
                if (suCo.response?.status === 429 && suCo.response?.data?.requireCaptcha) {
                    datMoHopThoaiCaptcha(true);
                }
            } finally {
                datDangMua(false);
            }
        },
        [sanPham, soLuong, daDangNhap, dieuHuong]
    );

    if (dangTai) return <VongXoayTrang />;

    if (loi || !sanPham) {
        return (
            <div className="max-w-7xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-gray-100 text-center py-14 space-y-4">
                    <p className="text-[#d70018] font-semibold">
                        {loi || 'Sản phẩm không tồn tại'}
                    </p>
                    <NutBam onClick={() => dieuHuong.push('/')}>Về trang chủ</NutBam>
                </div>
            </div>
        );
    }

    const duongDanAnh = layAnhSanPham(sanPham);
    const phanTramGiam = tinhPhanTramGiam(sanPham.price, sanPham.originalPrice);
    const gioiHanMoiNguoi = sanPham.maxQtyPerUser || sanPham.availableStock;
    const soLuongToiDa = Math.max(0, Math.min(sanPham.availableStock, gioiHanMoiNguoi));
    const coTheMua = sanPham.availableStock > 0 && soLuong <= soLuongToiDa && !dangMua;
    const danhSachThongSo = sanPham.specs ? Object.entries(sanPham.specs) : [];

    return (
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 space-y-6">
            <nav className="flex items-center gap-1.5 text-xs sm:text-sm text-gray-500 flex-wrap">
                <Link href="/" className="hover:text-[#d70018] font-medium">
                    Trang chủ
                </Link>
                <ChevronRight className="w-4 h-4 text-gray-300" />
                <Link
                    href={`/?category=${encodeURIComponent(sanPham.category)}`}
                    className="hover:text-[#d70018] font-medium"
                >
                    {sanPham.category}
                </Link>
                <ChevronRight className="w-4 h-4 text-gray-300" />
                <span className="text-gray-900 font-semibold truncate max-w-md">
                    {sanPham.name}
                </span>
            </nav>

            <div className="bg-white rounded-2xl border border-gray-100 shadow-xs p-5 sm:p-8">
                <div className="grid grid-cols-1 lg:grid-cols-12 gap-8">
                    <div className="lg:col-span-5 space-y-4">
                        <div className="relative aspect-square rounded-2xl overflow-hidden bg-white border border-gray-100 p-6">
                            {phanTramGiam > 0 && (
                                <span className="absolute top-4 left-4 z-10 px-3 py-1 rounded-lg bg-[#d70018] text-white text-sm font-extrabold shadow">
                                    Giảm {phanTramGiam}%
                                </span>
                            )}
                            {sanPham.brand && (
                                <span className="absolute top-4 right-4 z-10 px-3 py-1 rounded-full bg-gray-100 text-gray-700 text-xs font-bold">
                                    {sanPham.brand}
                                </span>
                            )}
                            <Image
                                src={duongDanAnh}
                                alt={sanPham.name}
                                fill
                                className="object-contain p-4"
                                priority
                                sizes="(max-width: 1024px) 100vw, 45vw"
                            />
                        </div>

                        <div className="grid grid-cols-3 gap-2.5 text-center">
                            <div className="rounded-xl bg-gray-50 p-3 border border-gray-100">
                                <ShieldCheck className="w-5 h-5 text-[#d70018] mx-auto mb-1" />
                                <div className="text-[11px] font-bold text-gray-800">
                                    Chính hãng
                                </div>
                                <div className="text-[10px] text-gray-500">100% nguyên seal</div>
                            </div>
                            <div className="rounded-xl bg-gray-50 p-3 border border-gray-100">
                                <Truck className="w-5 h-5 text-orange-500 mx-auto mb-1" />
                                <div className="text-[11px] font-bold text-gray-800">Giao 2H</div>
                                <div className="text-[10px] text-gray-500">Freeship toàn quốc</div>
                            </div>
                            <div className="rounded-xl bg-gray-50 p-3 border border-gray-100">
                                <RotateCcw className="w-5 h-5 text-emerald-600 mx-auto mb-1" />
                                <div className="text-[11px] font-bold text-gray-800">1 đổi 1</div>
                                <div className="text-[10px] text-gray-500">Trong 30 ngày</div>
                            </div>
                        </div>
                    </div>

                    <div className="lg:col-span-7 flex flex-col gap-5">
                        <div className="space-y-2">
                            <div className="flex flex-wrap items-center gap-2">
                                {sanPham.badge && (
                                    <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full bg-red-50 text-[#d70018] border border-red-200 text-xs font-extrabold">
                                        <Zap className="w-3 h-3 fill-[#d70018]" />
                                        {sanPham.badge}
                                    </span>
                                )}
                                {sanPham.skuCode && (
                                    <span className="text-xs font-mono text-gray-400">
                                        SKU: {sanPham.skuCode}
                                    </span>
                                )}
                                <span className="text-gray-300">|</span>
                                <span className="inline-flex items-center gap-1 text-xs">
                                    <Star className="w-3.5 h-3.5 fill-amber-400 text-amber-400" />
                                    <strong className="text-gray-900">
                                        {Number(sanPham.rating || 4.8).toFixed(1)}
                                    </strong>
                                    <span className="text-gray-500">
                                        ({sanPham.reviewCount || 0} đánh giá)
                                    </span>
                                </span>
                            </div>

                            <h1 className="text-2xl sm:text-3xl font-extrabold text-gray-900 leading-tight">
                                {sanPham.name}
                            </h1>
                        </div>

                        <div className="rounded-2xl overflow-hidden border border-red-200">
                            <div className="bg-gradient-to-r from-[#d70018] to-[#ff6b00] px-4 py-2.5 flex flex-wrap items-center justify-between gap-2">
                                <div className="flex items-center gap-1.5 text-white font-extrabold text-xs sm:text-sm uppercase italic">
                                    <Zap className="w-4 h-4 fill-amber-300 text-amber-300" />
                                    <span>
                                        {sanPham.campaignName || 'Giá Flash Sale Đặc Biệt'}
                                    </span>
                                </div>
                                <div className="flex items-center gap-2">
                                    <span className="text-[11px] text-white/90 font-medium">
                                        Kết thúc sau:
                                    </span>
                                    <DemNguocFlashSale thoiDiemDichIso={sanPham.campaignEndAt} />
                                </div>
                            </div>
                            <div className="bg-red-50/50 p-4 flex flex-wrap items-baseline gap-3">
                                <span className="text-3xl sm:text-4xl font-extrabold text-[#d70018]">
                                    {dinhDangTienTe(sanPham.price)}
                                </span>
                                {sanPham.originalPrice &&
                                    Number(sanPham.originalPrice) > Number(sanPham.price) && (
                                        <>
                                            <span className="text-base text-gray-400 line-through">
                                                {dinhDangTienTe(sanPham.originalPrice)}
                                            </span>
                                            <span className="px-2 py-0.5 rounded-md bg-emerald-100 text-emerald-700 text-xs font-bold">
                                                Tiết kiệm{' '}
                                                {dinhDangTienTe(
                                                    Number(sanPham.originalPrice) -
                                                        Number(sanPham.price)
                                                )}
                                            </span>
                                        </>
                                    )}
                            </div>
                        </div>

                        <div className="p-4 bg-gray-50 rounded-2xl border border-gray-200/80 space-y-2">
                            <div className="flex items-center justify-between">
                                <h3 className="text-xs font-extrabold uppercase tracking-wider text-gray-700 flex items-center gap-1.5">
                                    <Radio className="w-3.5 h-3.5 text-emerald-500 animate-pulse" />
                                    Tình trạng tồn kho Realtime
                                </h3>
                                {sanPham.maxQtyPerUser && (
                                    <span className="inline-flex items-center gap-1 text-[11px] font-bold text-amber-700 bg-amber-50 border border-amber-200 px-2 py-0.5 rounded-full">
                                        <ShieldAlert className="w-3 h-3" />
                                        Giới hạn mua: tối đa {sanPham.maxQtyPerUser} suất/TK
                                    </span>
                                )}
                            </div>
                            <NhanTonKho
                                tongTonKho={sanPham.totalStock}
                                tonKhoKhaDung={sanPham.availableStock}
                                tonKhoDangGiu={sanPham.reservedStock}
                                tonKhoDaBan={sanPham.soldStock}
                                hienChiTiet
                            />
                        </div>

                        {laNhanVien ? (
                            <div className="rounded-xl bg-amber-50 border border-amber-200 p-4 text-xs text-amber-900 space-y-2">
                                <div className="font-extrabold text-sm">
                                    Chế độ xem trước dành cho tài khoản nội bộ
                                </div>
                                <p>
                                    Theo quy tắc phân tách quyền (RBAC), chức năng giỏ hàng và đặt mua Flash Sale chỉ áp dụng cho vai trò{' '}
                                    <strong>Khách hàng (BUYER)</strong>.
                                </p>
                                <Link
                                    href="/admin"
                                    className="inline-flex items-center justify-center px-3.5 py-2 rounded-lg bg-[#d70018] text-white font-bold hover:bg-[#b30014]"
                                >
                                    Quay về Cổng làm việc nội bộ
                                </Link>
                            </div>
                        ) : (
                            <>
                                <div className="flex flex-wrap items-center gap-4">
                                    <span className="text-sm font-bold text-gray-700">
                                        Số lượng mua:
                                    </span>
                                    <div className="inline-flex items-center rounded-xl border border-gray-200 bg-white overflow-hidden">
                                        <button
                                            type="button"
                                            onClick={() =>
                                                datSoLuong((hienTai) => Math.max(1, hienTai - 1))
                                            }
                                            disabled={soLuong <= 1}
                                            className="w-10 h-10 flex items-center justify-center hover:bg-gray-100 disabled:opacity-40 cursor-pointer"
                                        >
                                            <Minus className="w-4 h-4" />
                                        </button>
                                        <span className="w-12 text-center font-extrabold text-gray-900 font-mono">
                                            {soLuong}
                                        </span>
                                        <button
                                            type="button"
                                            onClick={() =>
                                                datSoLuong((hienTai) =>
                                                    Math.min(soLuongToiDa, hienTai + 1)
                                                )
                                            }
                                            disabled={soLuong >= soLuongToiDa}
                                            className="w-10 h-10 flex items-center justify-center hover:bg-gray-100 disabled:opacity-40 cursor-pointer"
                                        >
                                            <Plus className="w-4 h-4" />
                                        </button>
                                    </div>
                                    <span className="text-xs text-gray-500">
                                        (Tối đa <strong>{soLuongToiDa}</strong> suất có thể chọn)
                                    </span>
                                </div>

                                <div className="flex flex-col sm:flex-row gap-3 pt-1">
                                    <button
                                        type="button"
                                        disabled={!coTheMua}
                                        onClick={xuLyThemVaoGio}
                                        className="flex-1 h-12 px-5 rounded-xl border-2 border-[#d70018] text-[#d70018] bg-red-50/40 hover:bg-red-50 font-bold text-sm inline-flex items-center justify-center gap-2 transition-colors disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
                                    >
                                        <ShoppingCart className="w-4 h-4" />
                                        <span>Thêm vào giỏ hàng</span>
                                    </button>
                                    <button
                                        type="button"
                                        disabled={!coTheMua}
                                        onClick={() => thucHienMuaNgay()}
                                        className="flex-[1.3] h-12 px-6 rounded-xl bg-gradient-to-r from-[#d70018] to-[#f03813] hover:from-[#b30014] hover:to-[#d70018] text-white font-extrabold text-sm shadow-md inline-flex items-center justify-center gap-2 transition-all disabled:from-gray-400 disabled:to-gray-400 disabled:cursor-not-allowed cursor-pointer"
                                    >
                                        <Zap className="w-4 h-4 fill-amber-300 text-amber-300" />
                                        <span>
                                            {dangMua
                                                ? 'Đang giữ hàng & tạo đơn...'
                                                : sanPham.availableStock <= 0
                                                  ? 'Đã hết hàng'
                                                  : 'Mua ngay · Giữ chỗ 10 phút'}
                                        </span>
                                    </button>
                                </div>
                            </>
                        )}

                        <div className="rounded-xl bg-emerald-50/70 border border-emerald-100 p-3.5 text-xs text-emerald-900 space-y-1.5">
                            <div className="flex items-center gap-2">
                                <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                                <span>
                                    Đơn giá khuyến mãi được <strong>chốt cố định</strong> ngay khi giữ chỗ thành công.
                                </span>
                            </div>
                            <div className="flex items-center gap-2">
                                <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                                <span>
                                    Tự động hoàn kho ngay lập tức nếu hủy hoặc hết 10 phút giữ hàng.
                                </span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                <div className="lg:col-span-7 bg-white rounded-2xl border border-gray-100 shadow-xs p-6 space-y-3">
                    <h2 className="text-lg font-extrabold text-gray-900 border-b border-gray-100 pb-3">
                        Đặc điểm nổi bật
                    </h2>
                    <p className="text-sm text-gray-700 leading-relaxed">
                        {sanPham.description ||
                            'Sản phẩm chính hãng phân phối tại EFSS với chính sách bảo hành đầy đủ.'}
                    </p>
                </div>

                <div className="lg:col-span-5 bg-white rounded-2xl border border-gray-100 shadow-xs p-6 space-y-3">
                    <h2 className="text-lg font-extrabold text-gray-900 border-b border-gray-100 pb-3">
                        Thông số kỹ thuật
                    </h2>
                    {danhSachThongSo.length > 0 ? (
                        <div className="divide-y divide-gray-100 text-sm">
                            {danhSachThongSo.map(([tenThongSo, giaTri], chiSo) => (
                                <div
                                    key={tenThongSo}
                                    className={`py-2.5 px-2 grid grid-cols-5 gap-2 rounded ${chiSo % 2 === 0 ? 'bg-gray-50/70' : ''}`}
                                >
                                    <span className="col-span-2 text-gray-500 font-medium">
                                        {tenThongSo}
                                    </span>
                                    <span className="col-span-3 text-gray-900 font-semibold">
                                        {giaTri}
                                    </span>
                                </div>
                            ))}
                        </div>
                    ) : (
                        <p className="text-sm text-gray-500">Đang cập nhật thông số chi tiết.</p>
                    )}
                </div>
            </div>

            <HopThoaiCaptcha
                dangMo={moHopThoaiCaptcha}
                khiDong={() => datMoHopThoaiCaptcha(false)}
                khiGiaiXong={(maToken, dapAn) => {
                    datMoHopThoaiCaptcha(false);
                    thucHienMuaNgay({ 'X-Captcha-Token': maToken, 'X-Captcha-Answer': dapAn });
                }}
            />
        </div>
    );
}
