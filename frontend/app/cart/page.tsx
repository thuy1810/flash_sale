'use client';

import { useState } from 'react';
import { useRouter } from 'next/navigation';
import Link from 'next/link';
import Image from 'next/image';
import { ShoppingBag, Trash2, Lock, ShieldCheck, ArrowLeft, Minus, Plus } from 'lucide-react';
import { useGioHang } from '@/ngu-canh/NguCanhGioHang';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API } from '@/hang-so';
import { dinhDangTienTe } from '@/thu-vien/tienIch';
import { layAnhSanPham } from '@/thu-vien/troGiupSanPham';
import { NutBam } from '@/thanh-phan/giao-dien';
import { HopThoaiCaptcha } from '@/thanh-phan/bao-mat/HopThoaiCaptcha';
import type { PhienGiuHang } from '@/kieu-du-lieu';

/** Trang giỏ hàng cho phép điều chỉnh số lượng và giữ chỗ 10 phút khi đặt mua. */
export default function TrangGioHang() {
    const dieuHuong = useRouter();
    const {
        danhSachMuc,
        tongSoLuong,
        tongTien,
        capNhatSoLuong,
        xoaSanPham,
        xoaTatCaGioHang,
    } = useGioHang();
    const { daDangNhap, laNhanVien } = useXacThuc();

    const [dangGiuHang, datDangGiuHang] = useState(false);
    const [moHopThoaiCaptcha, datMoHopThoaiCaptcha] = useState(false);
    const [loi, datLoi] = useState<string | null>(null);

    const tongTietKiem = danhSachMuc.reduce((tong, muc) => {
        const giaGoc = Number(muc.product.originalPrice || muc.product.price);
        const chenhLech = Math.max(0, giaGoc - Number(muc.product.price));
        return tong + chenhLech * muc.quantity;
    }, 0);

    const thucHienThanhToanGioHang = async (tieuDeCaptcha?: Record<string, string>) => {
        if (!daDangNhap) {
            dieuHuong.push('/login?redirect=/cart');
            return;
        }
        if (danhSachMuc.length === 0) return;

        datLoi(null);
        datDangGiuHang(true);
        try {
            const phanHoi = await goiApi.post<PhienGiuHang>(
                DIEM_CUOI_API.THANH_TOAN_GIO_HANG,
                {
                    items: danhSachMuc.map((muc) => ({
                        productId: muc.product.id,
                        campaignItemId: muc.product.campaignItemId ?? undefined,
                        quantity: muc.quantity,
                    })),
                    idempotencyKey: self.crypto.randomUUID(),
                    sourceType: 'CART',
                },
                tieuDeCaptcha ? { headers: tieuDeCaptcha } : undefined
            );

            xoaTatCaGioHang();
            dieuHuong.push(`/checkout?reservationId=${phanHoi.data.id}`);
        } catch (suCo: any) {
            if (suCo.response?.status === 429 && suCo.response?.data?.requireCaptcha) {
                datMoHopThoaiCaptcha(true);
            } else {
                datLoi(
                    suCo.response?.data?.message ||
                        'Không thể giữ hàng. Vui lòng kiểm tra lại số lượng tồn kho.'
                );
            }
        } finally {
            datDangGiuHang(false);
        }
    };

    if (laNhanVien) {
        return (
            <div className="max-w-xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-amber-200 p-8 text-center space-y-4 shadow-sm">
                    <ShieldCheck className="w-12 h-12 text-[#d70018] mx-auto" />
                    <h1 className="text-xl font-extrabold text-gray-900">
                        Chức năng chỉ dành cho Khách hàng
                    </h1>
                    <p className="text-sm text-gray-600">
                        Tài khoản nhân sự nội bộ không được phép thêm giỏ hàng hoặc đặt mua sản phẩm Flash Sale nhằm đảm bảo minh bạch vận hành.
                    </p>
                    <NutBam
                        onClick={() => dieuHuong.push('/admin')}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white"
                    >
                        Quay về Cổng Nội bộ
                    </NutBam>
                </div>
            </div>
        );
    }

    if (danhSachMuc.length === 0) {
        return (
            <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-12">
                <div className="bg-white rounded-2xl border border-gray-100 shadow-xs text-center py-16 px-6 space-y-4">
                    <div className="w-16 h-16 rounded-full bg-red-50 text-[#d70018] flex items-center justify-center mx-auto">
                        <ShoppingBag className="w-8 h-8" />
                    </div>
                    <h1 className="text-xl font-extrabold text-gray-900">
                        Giỏ hàng của bạn đang trống
                    </h1>
                    <p className="text-sm text-gray-500 max-w-md mx-auto">
                        Thêm sản phẩm vào giỏ chưa giữ tồn kho. Bấm đặt mua để khóa suất ưu tiên trong 10 phút!
                    </p>
                    <NutBam
                        onClick={() => dieuHuong.push('/')}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white"
                    >
                        Khám phá Flash Sale ngay
                    </NutBam>
                </div>
            </div>
        );
    }

    return (
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 space-y-5">
            <div className="flex items-center justify-between">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        Giỏ hàng của bạn <span className="text-[#d70018]">({tongSoLuong})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Hệ thống sẽ kiểm tra tồn kho, giới hạn mua và giữ suất ưu tiên 10 phút khi bạn bấm đặt mua
                    </p>
                </div>
                <Link
                    href="/"
                    className="inline-flex items-center gap-1.5 text-sm font-semibold text-gray-600 hover:text-[#d70018]"
                >
                    <ArrowLeft className="w-4 h-4" />
                    Tiếp tục mua sắm
                </Link>
            </div>

            {loi && (
                <div className="p-3.5 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm font-medium">
                    {loi}
                </div>
            )}

            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                <div className="lg:col-span-8 space-y-3">
                    {danhSachMuc.map((muc) => (
                        <div
                            key={muc.product.id}
                            className="bg-white rounded-2xl border border-gray-100 shadow-xs p-4 flex gap-4 items-center relative"
                        >
                            <Link
                                href={`/products/${muc.product.id}`}
                                className="relative w-24 h-24 shrink-0 rounded-xl overflow-hidden bg-white border border-gray-100 p-2"
                            >
                                <Image
                                    src={layAnhSanPham(muc.product)}
                                    alt={muc.product.name}
                                    fill
                                    className="object-contain p-1"
                                    sizes="96px"
                                />
                            </Link>

                            <div className="flex-1 min-w-0 flex flex-col sm:flex-row sm:items-center justify-between gap-4 pr-6">
                                <div className="space-y-1">
                                    <span className="text-[11px] font-semibold text-gray-400">
                                        {muc.product.brand} · {muc.product.category}
                                    </span>
                                    <Link
                                        href={`/products/${muc.product.id}`}
                                        className="block font-bold text-gray-900 hover:text-[#d70018] line-clamp-2 text-sm sm:text-base"
                                    >
                                        {muc.product.name}
                                    </Link>
                                    <div className="flex items-baseline gap-2">
                                        <span className="text-base font-extrabold text-[#d70018]">
                                            {dinhDangTienTe(muc.product.price)}
                                        </span>
                                        {muc.product.originalPrice &&
                                            Number(muc.product.originalPrice) >
                                                Number(muc.product.price) && (
                                                <span className="text-xs text-gray-400 line-through">
                                                    {dinhDangTienTe(muc.product.originalPrice)}
                                                </span>
                                            )}
                                    </div>
                                    <p className="text-xs text-emerald-600 font-medium">
                                        Kho còn {muc.product.availableStock} suất
                                        {muc.product.maxQtyPerUser
                                            ? ` · Tối đa ${muc.product.maxQtyPerUser}/TK`
                                            : ''}
                                    </p>
                                </div>

                                <div className="inline-flex items-center rounded-lg border border-gray-200 bg-gray-50 self-start sm:self-center">
                                    <button
                                        type="button"
                                        onClick={() =>
                                            capNhatSoLuong(muc.product.id, muc.quantity - 1)
                                        }
                                        disabled={muc.quantity <= 1}
                                        className="w-8 h-8 flex items-center justify-center hover:bg-gray-200 disabled:opacity-40 rounded-l-lg cursor-pointer"
                                    >
                                        <Minus className="w-3.5 h-3.5" />
                                    </button>
                                    <span className="w-9 text-center font-bold text-sm font-mono">
                                        {muc.quantity}
                                    </span>
                                    <button
                                        type="button"
                                        onClick={() =>
                                            capNhatSoLuong(muc.product.id, muc.quantity + 1)
                                        }
                                        disabled={
                                            muc.quantity >=
                                            Math.min(
                                                muc.product.availableStock,
                                                muc.product.maxQtyPerUser || 999
                                            )
                                        }
                                        className="w-8 h-8 flex items-center justify-center hover:bg-gray-200 disabled:opacity-40 rounded-r-lg cursor-pointer"
                                    >
                                        <Plus className="w-3.5 h-3.5" />
                                    </button>
                                </div>
                            </div>

                            <button
                                type="button"
                                onClick={() => xoaSanPham(muc.product.id)}
                                className="absolute top-3 right-3 p-1.5 rounded-lg text-gray-400 hover:text-[#d70018] hover:bg-red-50 transition-colors cursor-pointer"
                                aria-label="Xóa sản phẩm"
                            >
                                <Trash2 className="w-4 h-4" />
                            </button>
                        </div>
                    ))}
                </div>

                <div className="lg:col-span-4">
                    <div className="bg-white rounded-2xl border border-gray-100 shadow-sm p-5 sticky top-32 space-y-4">
                        <h2 className="text-base font-extrabold text-gray-900 border-b border-gray-100 pb-3">
                            Tóm tắt đơn hàng
                        </h2>

                        <div className="space-y-2.5 text-sm">
                            <div className="flex justify-between text-gray-600">
                                <span>Tổng số lượng</span>
                                <span className="font-semibold text-gray-900">
                                    {tongSoLuong} sản phẩm
                                </span>
                            </div>
                            {tongTietKiem > 0 && (
                                <div className="flex justify-between text-emerald-600">
                                    <span>Tiết kiệm Flash Sale</span>
                                    <span className="font-bold">
                                        -{dinhDangTienTe(tongTietKiem)}
                                    </span>
                                </div>
                            )}
                            <div className="flex justify-between text-gray-600">
                                <span>Phí vận chuyển</span>
                                <span className="font-semibold text-emerald-600">Miễn phí</span>
                            </div>
                            <div className="pt-3 border-t border-gray-100 flex justify-between items-baseline">
                                <span className="font-bold text-gray-900">Tổng thanh toán</span>
                                <span className="text-2xl font-extrabold text-[#d70018]">
                                    {dinhDangTienTe(tongTien)}
                                </span>
                            </div>
                        </div>

                        <NutBam
                            className="w-full h-12 bg-[#d70018] hover:bg-[#b30014] text-white font-extrabold text-sm rounded-xl shadow-md"
                            kichThuoc="lon"
                            onClick={() => thucHienThanhToanGioHang()}
                            dangTai={dangGiuHang}
                            disabled={dangGiuHang}
                        >
                            <Lock className="w-4 h-4 mr-2" />
                            Giữ hàng &amp; Tạo đơn (10 phút)
                        </NutBam>

                        <div className="rounded-xl bg-amber-50 border border-amber-100 p-3 text-xs text-amber-900 flex items-start gap-2">
                            <ShieldCheck className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
                            <span>
                                Giữ tồn kho ưu tiên trong 10 phút và chốt cố định đơn giá khuyến mãi cho đơn hàng của bạn.
                            </span>
                        </div>
                    </div>
                </div>
            </div>

            <HopThoaiCaptcha
                dangMo={moHopThoaiCaptcha}
                khiDong={() => datMoHopThoaiCaptcha(false)}
                khiGiaiXong={(maToken, dapAn) => {
                    datMoHopThoaiCaptcha(false);
                    thucHienThanhToanGioHang({
                        'X-Captcha-Token': maToken,
                        'X-Captcha-Answer': dapAn,
                    });
                }}
            />
        </div>
    );
}
