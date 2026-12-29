'use client';

import { Suspense, useState, useEffect } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import {
    CheckCircle2,
    Clock,
    CreditCard,
    Lock,
    ShieldCheck,
    XCircle,
    AlertTriangle,
} from 'lucide-react';
import { toast } from 'sonner';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, SU_KIEN_WEBSOCKET } from '@/hang-so';
import { useSuKienWebSocket } from '@/moc-xu-ly/useSuKienWebSocket';
import { dinhDangTienTe, dinhDangThoiGianConLai } from '@/thu-vien/tienIch';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NutBam, NhanTrangThai, VongXoayTrang } from '@/thanh-phan/giao-dien';
import type {
    PhienGiuHang,
    DonHang,
    TrangThaiDonHang,
    TrangThaiGiuHang,
} from '@/kieu-du-lieu';

const CHE_DO_GIA_LAP_THANH_TOAN = [
    {
        giaTri: 'SUCCESS',
        nhan: 'Thanh toán thành công (Chuẩn)',
        moTa: 'Xác thực giao dịch hợp lệ → Chốt đơn thành công',
    },
    {
        giaTri: 'FAILED',
        nhan: 'Giả lập Thanh toán thất bại',
        moTa: 'Từ chối thẻ → Tự động hoàn kho ngay',
    },
    {
        giaTri: 'TIMEOUT_ERROR',
        nhan: 'Giả lập Cổng thanh toán lỗi / Timeout',
        moTa: 'Tạm ngắt kết nối cổng thanh toán, vẫn giữ đơn trong 10p',
    },
    {
        giaTri: 'DUPLICATE_WEBHOOK',
        nhan: 'Giả lập Webhook gửi lặp 2 lần',
        moTa: 'Kiểm tra chống trừ tiền / xử lý trùng lặp',
    },
];

/** Bộ đếm ngược thời hạn giữ hàng còn lại cho đơn hàng đang chờ thanh toán. */
function DongHoDemNguoc({
    hanChot,
    khiHetHan,
}: {
    hanChot: string;
    khiHetHan?: () => void;
}) {
    const [thoiGianConLai, datThoiGianConLai] = useState(dinhDangThoiGianConLai(hanChot));

    useEffect(() => {
        const boDem = setInterval(() => {
            const conLai = dinhDangThoiGianConLai(hanChot);
            datThoiGianConLai(conLai);
            if (conLai === 'Hết hạn' && khiHetHan) {
                khiHetHan();
                clearInterval(boDem);
            }
        }, 1000);
        return () => clearInterval(boDem);
    }, [hanChot, khiHetHan]);

    const daHetHan = thoiGianConLai === 'Hết hạn';
    return (
        <span
            className={`font-mono text-base font-extrabold ${daHetHan ? 'text-red-600' : 'text-[#d70018]'}`}
        >
            {thoiGianConLai}
        </span>
    );
}

/** Nhãn màu sắc tương ứng với trạng thái đơn hàng. */
function NhanTrangThaiDonHang({ trangThai }: { trangThai: TrangThaiDonHang }) {
    const bienTheMap: Record<string, 'canhBao' | 'thanhCong' | 'nguyHiem' | 'macDinh'> = {
        PENDING_PAYMENT: 'canhBao',
        PAID: 'thanhCong',
        CANCELLED: 'nguyHiem',
        FAILED: 'nguyHiem',
        EXPIRED: 'macDinh',
    };
    const nhanMap: Record<string, string> = {
        PENDING_PAYMENT: 'Chờ thanh toán',
        PAID: 'Đã thanh toán',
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

/** Nội dung trang thanh toán đơn hàng với cổng thanh toán giả lập và cập nhật WebSocket. */
function NoiDungThanhToan() {
    const dieuHuong = useRouter();
    const thamSoTimKiem = useSearchParams();
    const { daDangNhap, dangTai: dangTaiXacThuc } = useXacThuc();
    const maPhienGiu = thamSoTimKiem.get('reservationId');

    const [phienGiuHang, datPhienGiuHang] = useState<PhienGiuHang | null>(null);
    const [donHang, datDonHang] = useState<DonHang | null>(null);
    const [cheDoGiaLap, datCheDoGiaLap] = useState<string>('SUCCESS');
    const [dangTai, datDangTai] = useState(true);
    const [dangThanhToan, datDangThanhToan] = useState(false);
    const [dangHuyDon, datDangHuyDon] = useState(false);
    const [loi, datLoi] = useState<string | null>(null);
    const [thongBaoCanhBao, datThongBaoCanhBao] = useState<string | null>(null);

    useEffect(() => {
        if (!dangTaiXacThuc && !daDangNhap) {
            dieuHuong.push('/login?redirect=/checkout');
        }
    }, [dangTaiXacThuc, daDangNhap, dieuHuong]);

    useEffect(() => {
        if (!maPhienGiu || !daDangNhap) return;
        goiApi
            .get<PhienGiuHang>(DIEM_CUOI_API.CHI_TIET_GIU_HANG(Number(maPhienGiu)))
            .then((phanHoi) => {
                datPhienGiuHang(phanHoi.data);
                if (phanHoi.data.order) datDonHang(phanHoi.data.order);
            })
            .catch((suCo: any) => {
                datLoi(
                    suCo.response?.data?.message ||
                        'Không thể tải thông tin đơn hàng/giữ chỗ'
                );
            })
            .finally(() => datDangTai(false));
    }, [maPhienGiu, daDangNhap]);

    // Lắng nghe sự kiện thay đổi trạng thái đơn hàng qua WebSocket
    useSuKienWebSocket<{ orderId: number }>(
        SU_KIEN_WEBSOCKET.DON_DA_THANH_TOAN,
        (suKien) => {
            if (donHang && suKien.orderId === donHang.id) {
                datDonHang((truocDo) =>
                    truocDo ? { ...truocDo, status: 'PAID' as TrangThaiDonHang } : null
                );
            }
        },
        [donHang]
    );
    useSuKienWebSocket<{ orderId: number }>(
        SU_KIEN_WEBSOCKET.DON_HET_HAN,
        (suKien) => {
            if (donHang && suKien.orderId === donHang.id) {
                datDonHang((truocDo) =>
                    truocDo ? { ...truocDo, status: 'EXPIRED' as TrangThaiDonHang } : null
                );
            }
        },
        [donHang]
    );
    useSuKienWebSocket<{ orderId: number }>(
        SU_KIEN_WEBSOCKET.DON_DA_HUY,
        (suKien) => {
            if (donHang && suKien.orderId === donHang.id) {
                datDonHang((truocDo) =>
                    truocDo ? { ...truocDo, status: 'CANCELLED' as TrangThaiDonHang } : null
                );
            }
        },
        [donHang]
    );

    const xuLyThanhToan = async () => {
        if (!donHang) return;
        datLoi(null);
        datThongBaoCanhBao(null);
        datDangThanhToan(true);

        try {
            const phanHoi = await goiApi.post(DIEM_CUOI_API.THANH_TOAN_DON_HANG(donHang.id), {
                paymentIdempotencyKey: `PAY-${self.crypto.randomUUID()}`,
                provider: 'MOCK_PAY',
                simulateMode: cheDoGiaLap,
            });
            datDonHang(phanHoi.data);
            if (phanHoi.data.status === 'PAID') {
                toast.success(
                    phanHoi.data.duplicateReplayHandledSafely
                        ? 'Thanh toán thành công! Giao dịch gửi lặp lần 2 đã được chặn an toàn.'
                        : 'Thanh toán thành công!'
                );
            } else if (phanHoi.data.status === 'FAILED') {
                toast.error('Thanh toán thất bại — tồn kho đã được hoàn trả về hệ thống!');
            }
        } catch (suCo: any) {
            const thongDiep = suCo.response?.data?.message || 'Thanh toán thất bại';
            if (suCo.response?.status === 503) {
                datThongBaoCanhBao(thongDiep);
            } else {
                datLoi(thongDiep);
            }
        } finally {
            datDangThanhToan(false);
        }
    };

    const xuLyHuyDonHang = async () => {
        if (!donHang) return;
        if (
            !window.confirm(
                'Bạn muốn hủy đơn hàng đang chờ thanh toán này và hoàn trả tồn kho?'
            )
        ) {
            return;
        }
        datLoi(null);
        datDangHuyDon(true);
        try {
            const phanHoi = await goiApi.post<DonHang>(
                DIEM_CUOI_API.HUY_DON_HANG(donHang.id)
            );
            datDonHang(phanHoi.data);
            datPhienGiuHang((truocDo) =>
                truocDo ? { ...truocDo, status: 'CANCELLED' as TrangThaiGiuHang } : null
            );
            toast.success('Đã hủy đơn hàng và hoàn trả tồn kho ngay lập tức');
        } catch (suCo: any) {
            datLoi(suCo.response?.data?.message || 'Không thể hủy đơn hàng');
        } finally {
            datDangHuyDon(false);
        }
    };

    if (dangTaiXacThuc || dangTai) return <VongXoayTrang />;

    if (!maPhienGiu || !donHang) {
        return (
            <div className="max-w-2xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-gray-100 text-center py-12 space-y-4">
                    <p className="text-gray-500">
                        {loi || 'Không tìm thấy thông tin giữ hàng / đơn hàng'}
                    </p>
                    <NutBam
                        onClick={() => dieuHuong.push('/')}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white"
                    >
                        Về trang chủ
                    </NutBam>
                </div>
            </div>
        );
    }

    const hanChotIso =
        donHang.paymentExpiresAt ||
        phienGiuHang?.expiresAt ||
        new Date(Date.now() + 10 * 60000).toISOString();
    const buocHienTai = donHang.status === 'PAID' ? 3 : 2;

    return (
        <div className="max-w-2xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
            <div>
                <h1 className="text-2xl font-extrabold text-gray-900">
                    Thanh toán đơn hàng{' '}
                    <span className="font-mono text-[#d70018]">
                        {donHang.orderCode || `#${donHang.id}`}
                    </span>
                </h1>
                <p className="text-xs text-gray-500 mt-1">
                    Giữ hàng ưu tiên 10 phút · Đơn giá đã được chốt cố định · Thanh toán an toàn
                </p>
            </div>

            <div className="bg-white rounded-2xl border border-gray-100 p-4 grid grid-cols-3 gap-2 text-center text-xs font-bold">
                {[
                    { buoc: 1, nhan: '1. Giữ hàng (10p)', BieuTuong: Lock },
                    { buoc: 2, nhan: '2. Thanh toán', BieuTuong: CreditCard },
                    { buoc: 3, nhan: '3. Hoàn tất', BieuTuong: CheckCircle2 },
                ].map(({ buoc, nhan, BieuTuong }) => (
                    <div
                        key={buoc}
                        className={`flex items-center justify-center gap-1.5 py-2 px-2 rounded-xl ${
                            buocHienTai >= buoc
                                ? 'bg-red-50 text-[#d70018] border border-red-200'
                                : 'bg-gray-50 text-gray-400'
                        }`}
                    >
                        <BieuTuong className="w-3.5 h-3.5 shrink-0" />
                        <span className="truncate">{nhan}</span>
                    </div>
                ))}
            </div>

            {loi && (
                <div className="p-3.5 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm font-medium">
                    {loi}
                </div>
            )}

            {thongBaoCanhBao && (
                <div className="p-4 bg-amber-50 border border-amber-300 text-amber-900 rounded-xl text-sm flex items-start gap-2.5">
                    <AlertTriangle className="w-5 h-5 text-amber-600 shrink-0 mt-0.5" />
                    <div>
                        <div className="font-extrabold">Cổng thanh toán đang tạm gián đoạn</div>
                        <p className="text-xs mt-1">{thongBaoCanhBao}</p>
                    </div>
                </div>
            )}

            {/* Danh sách sản phẩm trong đơn hàng với đơn giá đã chốt */}
            <div className="bg-white rounded-2xl border border-gray-100 shadow-xs p-6 space-y-4">
                <div className="flex items-center justify-between border-b border-gray-100 pb-3">
                    <h2 className="text-base font-extrabold text-gray-900">
                        Chi tiết đơn hàng đã chốt giá
                    </h2>
                    <NhanTrangThaiDonHang trangThai={donHang.status} />
                </div>

                {donHang.status === 'PENDING_PAYMENT' && (
                    <div className="flex items-center justify-between rounded-xl bg-amber-50 border border-amber-200 px-4 py-2.5 text-sm">
                        <span className="inline-flex items-center gap-1.5 font-semibold text-amber-800">
                            <Clock className="w-4 h-4 text-amber-600" />
                            Thời hạn giữ hàng còn lại:
                        </span>
                        <DongHoDemNguoc
                            hanChot={hanChotIso}
                            khiHetHan={() =>
                                datDonHang((truocDo) =>
                                    truocDo
                                        ? {
                                              ...truocDo,
                                              status: 'EXPIRED' as TrangThaiDonHang,
                                          }
                                        : null
                                )
                            }
                        />
                    </div>
                )}

                <div className="divide-y divide-gray-100 text-sm">
                    {(donHang.items || phienGiuHang?.items || []).map((muc: any) => (
                        <div key={muc.id} className="flex justify-between py-2.5 gap-3">
                            <div>
                                <div className="font-semibold text-gray-900">
                                    {muc.productName ||
                                        muc.product?.name ||
                                        `Sản phẩm #${muc.productId}`}
                                </div>
                                <div className="text-xs text-gray-400">
                                    Đơn giá đã chốt:{' '}
                                    <strong className="text-[#d70018]">
                                        {dinhDangTienTe(
                                            muc.lockedUnitPrice ?? muc.product?.price ?? 0
                                        )}
                                    </strong>
                                </div>
                            </div>
                            <span className="font-mono font-bold text-[#d70018]">
                                x{muc.quantity}
                            </span>
                        </div>
                    ))}
                </div>

                <div className="pt-3 border-t border-gray-100 flex justify-between items-baseline">
                    <span className="font-bold text-gray-700">Tổng thanh toán:</span>
                    <span className="text-2xl font-extrabold text-[#d70018]">
                        {dinhDangTienTe(donHang.totalAmount)}
                    </span>
                </div>
            </div>

            {/* Bộ chọn chế độ giả lập cổng thanh toán */}
            {donHang.status === 'PENDING_PAYMENT' && (
                <div className="bg-white rounded-2xl border border-gray-100 shadow-sm p-6 space-y-4">
                    <h2 className="text-base font-extrabold text-gray-900">
                        Chọn phương thức / Chế độ thanh toán
                    </h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                        {CHE_DO_GIA_LAP_THANH_TOAN.map((cheDo) => (
                            <button
                                key={cheDo.giaTri}
                                type="button"
                                onClick={() => datCheDoGiaLap(cheDo.giaTri)}
                                className={`text-left p-3 rounded-xl border transition-all cursor-pointer ${
                                    cheDoGiaLap === cheDo.giaTri
                                        ? 'border-[#d70018] bg-red-50/70 ring-1 ring-[#d70018]'
                                        : 'border-gray-200 hover:border-red-200'
                                }`}
                            >
                                <div className="text-xs font-extrabold text-gray-900">
                                    {cheDo.nhan}
                                </div>
                                <div className="text-[11px] text-gray-500 mt-0.5">
                                    {cheDo.moTa}
                                </div>
                            </button>
                        ))}
                    </div>

                    <div className="flex flex-col sm:flex-row gap-3 pt-1">
                        <NutBam
                            className="flex-1 h-12 bg-gradient-to-r from-[#d70018] to-[#f03813] hover:from-[#b30014] hover:to-[#d70018] text-white font-extrabold rounded-xl shadow-md"
                            kichThuoc="lon"
                            onClick={xuLyThanhToan}
                            dangTai={dangThanhToan}
                            disabled={dangThanhToan || dangHuyDon}
                        >
                            <ShieldCheck className="w-4 h-4 mr-2" />
                            Thực hiện thanh toán
                        </NutBam>
                        <NutBam
                            bienThe="vien"
                            className="h-12 px-5 rounded-xl text-gray-600 hover:text-[#d70018] hover:border-red-200"
                            onClick={xuLyHuyDonHang}
                            disabled={dangThanhToan || dangHuyDon}
                        >
                            <XCircle className="w-4 h-4 mr-1.5" />
                            Hủy đơn &amp; Hoàn kho
                        </NutBam>
                    </div>
                </div>
            )}

            {donHang.status === 'PAID' && (
                <div className="text-center py-6 space-y-3 bg-emerald-50 rounded-2xl border border-emerald-200 p-6">
                    <CheckCircle2 className="w-12 h-12 text-emerald-600 mx-auto" />
                    <p className="text-emerald-700 font-extrabold text-lg">
                        Thanh toán thành công!
                    </p>
                    <p className="text-xs text-emerald-800">
                        Đơn hàng đã được xác nhận qua Webhook ký HMAC-SHA256 và tồn kho đã chuyển Đang giữ → Đã bán.
                    </p>
                    <div className="flex justify-center gap-3 pt-2">
                        <NutBam
                            bienThe="vien"
                            onClick={() => dieuHuong.push('/reservations')}
                        >
                            Xem đơn hàng của tôi
                        </NutBam>
                        <NutBam
                            onClick={() => dieuHuong.push('/')}
                            className="bg-[#d70018] hover:bg-[#b30014] text-white"
                        >
                            Tiếp tục săn sale
                        </NutBam>
                    </div>
                </div>
            )}

            {(donHang.status === 'CANCELLED' ||
                donHang.status === 'EXPIRED' ||
                donHang.status === 'FAILED') && (
                <div className="bg-white rounded-2xl border border-gray-100 p-6 text-center space-y-3">
                    <p className="text-[#d70018] font-bold text-base">
                        {donHang.status === 'EXPIRED'
                            ? 'Đơn hàng đã hết thời hạn giữ hàng 10 phút'
                            : donHang.status === 'FAILED'
                              ? 'Thanh toán thất bại — Tồn kho đã được hoàn trả ngay lập tức'
                              : 'Đơn hàng đã được hủy'}
                    </p>
                    <NutBam
                        onClick={() => dieuHuong.push('/')}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white"
                    >
                        Quay lại săn Flash Sale
                    </NutBam>
                </div>
            )}
        </div>
    );
}

/** Trang thanh toán bọc trong Suspense để đọc tham số phiên giữ hàng. */
export default function TrangThanhToan() {
    return (
        <Suspense fallback={<VongXoayTrang />}>
            <NoiDungThanhToan />
        </Suspense>
    );
}
