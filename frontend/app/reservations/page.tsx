'use client';

import { useState, useEffect, useCallback } from 'react';
import { useRouter } from 'next/navigation';
import { ClipboardList, Clock, ShoppingBag, XCircle } from 'lucide-react';
import { toast } from 'sonner';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, SU_KIEN_WEBSOCKET } from '@/hang-so';
import { useSuKienWebSocket } from '@/moc-xu-ly/useSuKienWebSocket';
import { dinhDangTienTe, dinhDangThoiGianConLai } from '@/thu-vien/tienIch';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NutBam, NhanTrangThai, VongXoayTrang } from '@/thanh-phan/giao-dien';
import type { PhienGiuHang, TrangThaiDonHang } from '@/kieu-du-lieu';

/** Đồng hồ đếm ngược thời hạn giữ hàng của từng đơn đang chờ thanh toán. */
function DongHoDemNguoc({ hanChot }: { hanChot: string }) {
    const [thoiGianConLai, datThoiGianConLai] = useState(dinhDangThoiGianConLai(hanChot));
    useEffect(() => {
        const boDem = setInterval(
            () => datThoiGianConLai(dinhDangThoiGianConLai(hanChot)),
            1000
        );
        return () => clearInterval(boDem);
    }, [hanChot]);
    return (
        <span
            className={`font-mono text-sm font-extrabold ${thoiGianConLai === 'Hết hạn' ? 'text-red-600' : 'text-[#d70018]'}`}
        >
            {thoiGianConLai}
        </span>
    );
}

/** Nhãn hiển thị trạng thái phiên giữ chỗ hoặc đơn hàng. */
function NhanTrangThaiPhien({ trangThai }: { trangThai: string }) {
    const bienTheMap: Record<string, 'canhBao' | 'thanhCong' | 'nguyHiem' | 'macDinh'> = {
        ACTIVE: 'canhBao',
        PENDING_PAYMENT: 'canhBao',
        PAID: 'thanhCong',
        COMPLETED: 'thanhCong',
        CANCELLED: 'nguyHiem',
        FAILED: 'nguyHiem',
        EXPIRED: 'macDinh',
    };
    const nhanMap: Record<string, string> = {
        ACTIVE: 'Đang giữ chỗ',
        PENDING_PAYMENT: 'Chờ thanh toán',
        PAID: 'Đã thanh toán',
        COMPLETED: 'Hoàn tất',
        CANCELLED: 'Đã hủy',
        FAILED: 'Thanh toán thất bại',
        EXPIRED: 'Hết hạn',
    };
    return (
        <NhanTrangThai bienThe={bienTheMap[trangThai] || 'macDinh'}>
            {nhanMap[trangThai] || trangThai}
        </NhanTrangThai>
    );
}

/** Trang theo dõi danh sách đơn hàng và phiên giữ chỗ cá nhân của khách hàng. */
export default function TrangDonHangVaGiuCho() {
    const dieuHuong = useRouter();
    const { daDangNhap, laNhanVien, dangTai: dangTaiXacThuc } = useXacThuc();
    const [danhSachPhienGiu, datDanhSachPhienGiu] = useState<PhienGiuHang[]>([]);
    const [dangTai, datDangTai] = useState(true);
    const [maDonDangHuy, datMaDonDangHuy] = useState<number | null>(null);

    const taiDanhSachPhienGiu = useCallback(async () => {
        try {
            const phanHoi = await goiApi.get<PhienGiuHang[]>(DIEM_CUOI_API.PHIEN_GIU_HANG);
            datDanhSachPhienGiu(phanHoi.data);
        } catch (suCo) {
            console.error('Không thể tải danh sách phiên giữ chỗ', suCo);
        } finally {
            datDangTai(false);
        }
    }, []);

    useEffect(() => {
        if (!dangTaiXacThuc && !daDangNhap) {
            dieuHuong.push('/login?redirect=/reservations');
        }
    }, [dangTaiXacThuc, daDangNhap, dieuHuong]);

    useEffect(() => {
        if (daDangNhap && !dangTaiXacThuc && !laNhanVien) {
            taiDanhSachPhienGiu();
        } else if (laNhanVien) {
            datDangTai(false);
        }
    }, [daDangNhap, dangTaiXacThuc, laNhanVien, taiDanhSachPhienGiu]);

    // Tự động làm mới danh sách khi có sự kiện thanh toán, hủy hoặc hết hạn qua WebSocket
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.DON_DA_THANH_TOAN, () => taiDanhSachPhienGiu(), [
        taiDanhSachPhienGiu,
    ]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.DON_HET_HAN, () => taiDanhSachPhienGiu(), [
        taiDanhSachPhienGiu,
    ]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.DON_DA_HUY, () => taiDanhSachPhienGiu(), [
        taiDanhSachPhienGiu,
    ]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.GIU_HANG_HET_HAN, () => taiDanhSachPhienGiu(), [
        taiDanhSachPhienGiu,
    ]);

    const xuLyHuyDonHang = async (maDonHang: number) => {
        if (!window.confirm(`Hủy đơn hàng #${maDonHang} và hoàn trả tồn kho ngay lập tức?`)) {
            return;
        }
        datMaDonDangHuy(maDonHang);
        try {
            await goiApi.post(DIEM_CUOI_API.HUY_DON_HANG(maDonHang));
            toast.success(`Đã hủy đơn hàng #${maDonHang} và hoàn trả tồn kho`);
            taiDanhSachPhienGiu();
        } catch (suCo: any) {
            toast.error(suCo.response?.data?.message || 'Không thể hủy đơn hàng');
        } finally {
            datMaDonDangHuy(null);
        }
    };

    if (dangTaiXacThuc || dangTai) return <VongXoayTrang />;

    if (laNhanVien) {
        return (
            <div className="max-w-xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-amber-200 p-8 text-center space-y-4 shadow-sm">
                    <ClipboardList className="w-12 h-12 text-[#d70018] mx-auto" />
                    <h1 className="text-xl font-extrabold text-gray-900">
                        Quản lý đơn hàng tại Cổng Nội bộ
                    </h1>
                    <p className="text-sm text-gray-600">
                        Tài khoản nội bộ không có giỏ mua cá nhân. Vui lòng theo dõi và xử lý đơn hàng khách tại Cổng Nội bộ.
                    </p>
                    <NutBam
                        onClick={() => dieuHuong.push('/admin/orders')}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white"
                    >
                        Mở Quản lý Đơn hàng (/admin/orders)
                    </NutBam>
                </div>
            </div>
        );
    }

    return (
        <div className="max-w-4xl mx-auto px-4 py-8 space-y-6">
            <div className="flex justify-between items-center">
                <div className="flex items-center gap-2.5">
                    <div className="w-10 h-10 rounded-xl bg-red-50 text-[#d70018] flex items-center justify-center">
                        <ClipboardList className="w-5 h-5" />
                    </div>
                    <div>
                        <h1 className="text-2xl font-extrabold text-gray-900">
                            Đơn hàng &amp; Giữ chỗ của tôi
                        </h1>
                        <p className="text-xs text-gray-500">
                            Cập nhật trạng thái realtime qua WebSocket · Hoàn kho tự động ≤ 30s
                        </p>
                    </div>
                </div>
                <NutBam bienThe="vien" onClick={() => dieuHuong.push('/')}>
                    Tiếp tục mua sắm
                </NutBam>
            </div>

            {danhSachPhienGiu.length === 0 ? (
                <div className="text-center py-14 bg-white rounded-2xl border border-gray-100 space-y-4">
                    <ShoppingBag className="w-10 h-10 text-gray-300 mx-auto" />
                    <p className="text-gray-500">
                        Bạn chưa có phiên giữ chỗ hoặc đơn hàng nào.
                    </p>
                    <NutBam
                        onClick={() => dieuHuong.push('/')}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white"
                    >
                        Săn Flash Sale ngay
                    </NutBam>
                </div>
            ) : (
                <div className="space-y-4">
                    {danhSachPhienGiu.map((phienGiu) => {
                        const donHang = phienGiu.order;
                        const trangThai = donHang?.status || phienGiu.status;
                        const dangChoThanhToan =
                            donHang?.status === ('PENDING_PAYMENT' as TrangThaiDonHang);
                        const hanChot = donHang?.paymentExpiresAt || phienGiu.expiresAt;

                        return (
                            <div
                                key={phienGiu.id}
                                className={`bg-white rounded-2xl p-5 border transition-all hover:shadow-md ${
                                    dangChoThanhToan
                                        ? 'border-red-200 shadow-sm'
                                        : 'border-gray-100'
                                }`}
                            >
                                <div className="flex flex-col md:flex-row justify-between gap-6">
                                    <div className="flex-1 space-y-3">
                                        <div className="flex items-center gap-3 flex-wrap">
                                            <span className="font-extrabold text-base text-gray-900 font-mono">
                                                {donHang?.orderCode ||
                                                    `Yêu cầu #${phienGiu.id}`}
                                            </span>
                                            <NhanTrangThaiPhien trangThai={trangThai} />
                                        </div>

                                        <p className="text-xs text-gray-500">
                                            Thời gian tạo:{' '}
                                            {new Date(phienGiu.createdAt).toLocaleString('vi-VN')}
                                        </p>

                                        <div className="bg-gray-50 rounded-xl p-3 space-y-1.5">
                                            {phienGiu.items?.map((muc, chiSo) => (
                                                <div
                                                    key={chiSo}
                                                    className="flex justify-between text-sm"
                                                >
                                                    <span className="font-semibold text-gray-800">
                                                        {muc.product?.name ||
                                                            `Sản phẩm #${muc.productId}`}
                                                    </span>
                                                    <span className="font-mono font-bold text-[#d70018]">
                                                        x{muc.quantity}
                                                    </span>
                                                </div>
                                            ))}
                                        </div>
                                    </div>

                                    <div className="flex flex-col items-end justify-center gap-2.5 min-w-[210px]">
                                        {dangChoThanhToan && donHang && (
                                            <>
                                                <div className="text-xs text-[#d70018] flex items-center gap-1.5 bg-red-50 border border-red-200 px-2.5 py-1 rounded-lg">
                                                    <Clock className="w-3.5 h-3.5" />
                                                    <span>Giữ hàng:</span>
                                                    <DongHoDemNguoc hanChot={hanChot} />
                                                </div>
                                                <NutBam
                                                    className="w-full bg-[#d70018] hover:bg-[#b30014] text-white font-bold"
                                                    onClick={() =>
                                                        dieuHuong.push(
                                                            `/checkout?reservationId=${phienGiu.id}`
                                                        )
                                                    }
                                                >
                                                    Thanh toán ngay
                                                </NutBam>
                                                <button
                                                    type="button"
                                                    disabled={maDonDangHuy === donHang.id}
                                                    onClick={() => xuLyHuyDonHang(donHang.id)}
                                                    className="w-full inline-flex items-center justify-center gap-1 py-1.5 rounded-lg border border-gray-200 hover:border-red-200 hover:bg-red-50 text-xs font-semibold text-gray-600 hover:text-[#d70018] cursor-pointer"
                                                >
                                                    <XCircle className="w-3.5 h-3.5" />
                                                    Hủy đơn &amp; Hoàn kho
                                                </button>
                                                <p className="text-sm text-[#d70018] font-extrabold">
                                                    {dinhDangTienTe(donHang.totalAmount)}
                                                </p>
                                            </>
                                        )}

                                        {donHang && donHang.status === 'PAID' && (
                                            <>
                                                <p className="text-sm text-emerald-700 font-extrabold">
                                                    {dinhDangTienTe(donHang.totalAmount)}
                                                </p>
                                                <NutBam
                                                    bienThe="vien"
                                                    className="w-full"
                                                    onClick={() =>
                                                        dieuHuong.push(
                                                            `/checkout?reservationId=${phienGiu.id}`
                                                        )
                                                    }
                                                >
                                                    Xem chi tiết đơn
                                                </NutBam>
                                            </>
                                        )}

                                        {!dangChoThanhToan && donHang?.status !== 'PAID' && (
                                            <span className="text-xs text-gray-400 italic">
                                                {trangThai === 'FAILED'
                                                    ? 'Thanh toán thất bại (đã hoàn kho)'
                                                    : trangThai === 'CANCELLED'
                                                      ? 'Đã hủy (đã hoàn kho)'
                                                      : 'Đã hết hạn 10 phút (đã hoàn kho)'}
                                            </span>
                                        )}
                                    </div>
                                </div>
                            </div>
                        );
                    })}
                </div>
            )}
        </div>
    );
}
