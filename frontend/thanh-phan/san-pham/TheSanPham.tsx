'use client';

import { useState } from 'react';
import Link from 'next/link';
import Image from 'next/image';
import { useRouter } from 'next/navigation';
import { toast } from 'sonner';
import { ShoppingCart, Zap, Star, ShieldAlert } from 'lucide-react';
import { dinhDangTienTe } from '@/thu-vien/tienIch';
import { tinhPhanTramGiam, layAnhSanPham } from '@/thu-vien/troGiupSanPham';
import { useGioHang } from '@/ngu-canh/NguCanhGioHang';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API } from '@/hang-so';
import { NhanTonKho } from './NhanTonKho';
import { HopThoaiCaptcha } from '@/thanh-phan/bao-mat/HopThoaiCaptcha';
import type { SanPham } from '@/kieu-du-lieu';

export interface ThuocTinhTheSanPham {
    sanPham: SanPham;
}

/**
 * Thẻ hiển thị sản phẩm Flash Sale kèm tiến độ tồn kho thời gian thực,
 * nút thêm vào giỏ và luồng "Mua ngay" 1 chạm có bảo vệ CAPTCHA chống bot.
 */
export function TheSanPham({ sanPham }: ThuocTinhTheSanPham) {
    const boDieuHuong = useRouter();
    const { themSanPham } = useGioHang();
    const { daDangNhap, laNhanVien } = useXacThuc();
    const [dangMuaNgay, datDangMuaNgay] = useState(false);
    const [moHopThoaiCaptcha, datMoHopThoaiCaptcha] = useState(false);

    const duongDanAnh = layAnhSanPham(sanPham);
    const phanTramGiam = tinhPhanTramGiam(sanPham.price, sanPham.originalPrice);
    const daHetHang = sanPham.availableStock <= 0;
    const chuaMoBan = sanPham.campaignStatus === 'UPCOMING';
    const daKetThuc =
        sanPham.campaignStatus === 'ENDED' || sanPham.campaignStatus === 'CANCELLED';
    const coTheMua = !daHetHang && !chuaMoBan && !daKetThuc && !dangMuaNgay;
    const diemDanhGia = sanPham.rating ? Number(sanPham.rating).toFixed(1) : '4.8';

    const xuLyThemVaoGio = (suKien: React.MouseEvent) => {
        suKien.preventDefault();
        suKien.stopPropagation();
        themSanPham(sanPham, 1);
        toast.success(`Đã thêm "${sanPham.name}" vào giỏ hàng`);
    };

    /**
     * NFR-22 & NFR-23: Mua ngay 1 chạm (<= 3 thao tác) + khóa nút tức thì (<= 0.1s) chống bấm trùng.
     */
    const thucHienMuaNgay = async (tieuDeCaptcha?: Record<string, string>) => {
        if (!daDangNhap) {
            boDieuHuong.push(`/login?redirect=/products/${sanPham.id}`);
            return;
        }
        datDangMuaNgay(true);
        try {
            const phanHoi = await goiApi.post(
                DIEM_CUOI_API.MUA_NGAY,
                {
                    items: [
                        {
                            productId: sanPham.id,
                            campaignItemId: sanPham.campaignItemId ?? undefined,
                            quantity: 1,
                        },
                    ],
                    idempotencyKey: self.crypto.randomUUID(),
                    sourceType: 'BUY_NOW',
                },
                tieuDeCaptcha ? { headers: tieuDeCaptcha } : undefined
            );
            toast.success('Giữ hàng 10 phút & tạo đơn thành công! Chuyển sang thanh toán...');
            boDieuHuong.push(`/checkout?reservationId=${phanHoi.data.id}`);
        } catch (loi: any) {
            if (loi.response?.status === 429 && loi.response?.data?.requireCaptcha) {
                datMoHopThoaiCaptcha(true);
            }
        } finally {
            datDangMuaNgay(false);
        }
    };

    const xuLyMuaNgay = (suKien: React.MouseEvent) => {
        suKien.preventDefault();
        suKien.stopPropagation();
        if (!coTheMua) return;
        thucHienMuaNgay();
    };

    return (
        <>
            <div className="bg-white rounded-xl border border-gray-100 hover:border-red-200 shadow-xs hover:shadow-xl hover:-translate-y-0.5 transition-all duration-200 flex flex-col h-full group overflow-hidden">
                <Link
                    href={`/products/${sanPham.id}`}
                    className="relative block aspect-square bg-white p-4 overflow-hidden border-b border-gray-50"
                >
                    <div className="absolute top-2.5 left-2.5 z-10 flex flex-col gap-1 items-start">
                        {phanTramGiam > 0 && (
                            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-[#d70018] text-white text-xs font-extrabold shadow-xs">
                                -{phanTramGiam}%
                            </span>
                        )}
                        {sanPham.badge && (
                            <span className="inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 border border-amber-200 text-[10px] font-bold uppercase tracking-tight">
                                {sanPham.isFlashSale && (
                                    <Zap className="w-2.5 h-2.5 fill-amber-500 text-amber-600" />
                                )}
                                {sanPham.badge}
                            </span>
                        )}
                    </div>

                    {sanPham.brand && (
                        <span className="absolute top-2.5 right-2.5 z-10 px-2 py-0.5 rounded-full bg-gray-100/90 text-gray-600 text-[10px] font-semibold">
                            {sanPham.brand}
                        </span>
                    )}

                    <div className="relative w-full h-full">
                        <Image
                            src={duongDanAnh}
                            alt={sanPham.name}
                            fill
                            className="object-contain p-2 group-hover:scale-105 transition-transform duration-300"
                            sizes="(max-width: 768px) 50vw, (max-width: 1200px) 33vw, 25vw"
                        />
                    </div>

                    {(daHetHang || daKetThuc || chuaMoBan) && (
                        <div className="absolute inset-0 bg-white/65 backdrop-blur-[1px] flex items-center justify-center z-20">
                            <span className="px-4 py-1.5 rounded-full bg-gray-900/85 text-white text-xs font-bold uppercase tracking-wider">
                                {chuaMoBan
                                    ? 'Sắp mở bán'
                                    : daKetThuc
                                        ? 'Đã kết thúc'
                                        : 'Tạm hết hàng'}
                            </span>
                        </div>
                    )}
                </Link>

                <div className="p-3.5 flex flex-col flex-1 gap-2.5">
                    <div className="flex-1 space-y-1.5">
                        <div className="flex items-center justify-between gap-2 text-[11px] font-medium text-gray-400">
                            <span className="truncate">{sanPham.category}</span>
                            {sanPham.maxQtyPerUser && sanPham.maxQtyPerUser <= 10 && (
                                <span className="inline-flex items-center gap-0.5 text-[10px] font-bold text-amber-700 bg-amber-50 px-1.5 py-0.2 rounded shrink-0">
                                    <ShieldAlert className="w-2.5 h-2.5" />
                                    Max {sanPham.maxQtyPerUser}/TK
                                </span>
                            )}
                        </div>

                        <Link href={`/products/${sanPham.id}`} className="block">
                            <h3 className="text-sm font-semibold text-gray-900 group-hover:text-[#d70018] transition-colors line-clamp-2 min-h-[2.5rem] leading-snug">
                                {sanPham.name}
                            </h3>
                        </Link>

                        <div className="flex items-center gap-1.5 text-xs">
                            <div className="flex items-center gap-0.5 text-amber-400">
                                <Star className="w-3.5 h-3.5 fill-amber-400" />
                                <span className="font-bold text-gray-800">{diemDanhGia}</span>
                            </div>
                            <span className="text-gray-300">|</span>
                            <span className="text-gray-500 text-[11px]">
                                {sanPham.reviewCount || 0} đánh giá
                            </span>
                        </div>

                        <div className="pt-1">
                            <div className="text-lg font-extrabold text-[#d70018] leading-tight">
                                {dinhDangTienTe(sanPham.price)}
                            </div>
                            {sanPham.originalPrice &&
                                Number(sanPham.originalPrice) > Number(sanPham.price) && (
                                    <div className="flex items-center gap-2 mt-0.5">
                                        <span className="text-xs text-gray-400 line-through">
                                            {dinhDangTienTe(sanPham.originalPrice)}
                                        </span>
                                        <span className="text-[11px] font-semibold text-emerald-600 bg-emerald-50 px-1.5 py-0.2 rounded">
                                            Tiết kiệm{' '}
                                            {dinhDangTienTe(
                                                Number(sanPham.originalPrice) - Number(sanPham.price)
                                            )}
                                        </span>
                                    </div>
                                )}
                        </div>
                    </div>

                    <NhanTonKho
                        tongTonKho={sanPham.totalStock}
                        tonKhoKhaDung={sanPham.availableStock}
                        tonKhoDangGiu={sanPham.reservedStock}
                        tonKhoDaBan={sanPham.soldStock}
                    />

                    <div className="flex gap-2 pt-1">
                        {laNhanVien ? (
                            <Link
                                href={`/products/${sanPham.id}`}
                                className="flex-1 inline-flex items-center justify-center h-9 px-3 rounded-lg bg-gray-100 hover:bg-gray-200 text-gray-600 text-xs font-bold transition-colors"
                            >
                                Xem trước (Tài khoản nội bộ)
                            </Link>
                        ) : (
                            <>
                                <button
                                    type="button"
                                    onClick={xuLyThemVaoGio}
                                    disabled={!coTheMua}
                                    title="Thêm vào giỏ hàng"
                                    className="inline-flex items-center justify-center gap-1 px-2.5 h-9 rounded-lg border border-[#d70018] text-[#d70018] bg-red-50/40 hover:bg-red-50 text-xs font-bold transition-colors disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
                                >
                                    <ShoppingCart className="w-3.5 h-3.5" />
                                    <span className="hidden xl:inline">Giỏ</span>
                                </button>
                                <button
                                    type="button"
                                    onClick={xuLyMuaNgay}
                                    disabled={!coTheMua}
                                    className="flex-1 inline-flex items-center justify-center gap-1 h-9 px-3 rounded-lg bg-[#d70018] hover:bg-[#b30014] text-white text-xs font-bold shadow-xs transition-colors disabled:bg-gray-300 disabled:cursor-not-allowed cursor-pointer"
                                >
                                    <Zap className="w-3.5 h-3.5 fill-amber-300 text-amber-300" />
                                    <span>
                                        {dangMuaNgay
                                            ? 'Đang giữ...'
                                            : chuaMoBan
                                                ? 'Sắp mở'
                                                : daKetThuc
                                                    ? 'Đã đóng'
                                                    : daHetHang
                                                        ? 'Hết hàng'
                                                        : 'Mua ngay'}
                                    </span>
                                </button>
                            </>
                        )}
                    </div>
                </div>
            </div>

            <HopThoaiCaptcha
                dangMo={moHopThoaiCaptcha}
                khiDong={() => datMoHopThoaiCaptcha(false)}
                khiGiaiXong={(maToken, dapAn) => {
                    datMoHopThoaiCaptcha(false);
                    thucHienMuaNgay({
                        'X-Captcha-Token': maToken,
                        'X-Captcha-Answer': dapAn,
                    });
                }}
            />
        </>
    );
}
