'use client';

import { useState, useEffect, useCallback } from 'react';
import { toast } from 'sonner';
import { RefreshCw, XCircle, RotateCcw, Search } from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, SU_KIEN_WEBSOCKET } from '@/hang-so';
import { dinhDangTienTe, dinhDangNgayGio } from '@/thu-vien/tienIch';
import { useSuKienWebSocket } from '@/moc-xu-ly/useSuKienWebSocket';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NhanTrangThai, VongXoayTrang, NutBam } from '@/thanh-phan/giao-dien';
import type { DonHang, TrangThaiDonHang } from '@/kieu-du-lieu';

const DANH_SACH_TRANG_THAI_DON = [
    { giaTri: 'ALL', nhan: 'Tất cả' },
    { giaTri: 'PENDING_PAYMENT', nhan: 'Chờ thanh toán' },
    { giaTri: 'PAID', nhan: 'Đã thanh toán' },
    { giaTri: 'FAILED', nhan: 'Thanh toán lỗi' },
    { giaTri: 'EXPIRED', nhan: 'Hết hạn' },
    { giaTri: 'CANCELLED', nhan: 'Đã hủy' },
] as const;

const NHAN_TRANG_THAI_DON: Record<string, string> = {
    PENDING_PAYMENT: 'Chờ thanh toán',
    PAID: 'Đã thanh toán',
    FAILED: 'Thanh toán lỗi',
    CANCELLED: 'Đã hủy',
    EXPIRED: 'Hết hạn',
};

/** Nhãn hiển thị trạng thái thanh toán của từng đơn hàng. */
function NhanTrangThaiDonHang({ trangThai }: { trangThai: TrangThaiDonHang }) {
    const bangBienThe: Record<string, 'canhBao' | 'thanhCong' | 'nguyHiem' | 'macDinh'> = {
        PENDING_PAYMENT: 'canhBao',
        PAID: 'thanhCong',
        FAILED: 'nguyHiem',
        CANCELLED: 'nguyHiem',
        EXPIRED: 'macDinh',
    };

    return (
        <NhanTrangThai bienThe={bangBienThe[trangThai] || 'macDinh'}>
            {NHAN_TRANG_THAI_DON[trangThai] || trangThai}
        </NhanTrangThai>
    );
}

/** Trang quản lý và xử lý đơn hàng theo thời gian thực dành cho nhân sự nội bộ. */
export default function TrangQuanLyDonHang() {
    const { nguoiDung } = useXacThuc();
    const coQuyenVanHanh = nguoiDung?.role === 'ADMIN' || nguoiDung?.role === 'OPERATIONS';
    const [danhSachDonHang, setDanhSachDonHang] = useState<DonHang[]>([]);
    const [dangTai, setDangTai] = useState(true);
    const [loi, setLoi] = useState<string | null>(null);
    const [boLocTrangThai, setBoLocTrangThai] = useState<TrangThaiDonHang | 'ALL'>('ALL');
    const [tuKhoaTimKiem, setTuKhoaTimKiem] = useState('');
    const [maDonDangHuy, setMaDonDangHuy] = useState<number | null>(null);
    const [dangQuetQuaHan, setDangQuetQuaHan] = useState(false);

    const taiDanhSachDonHang = useCallback(async () => {
        try {
            const duongDanApi =
                boLocTrangThai === 'ALL'
                    ? DIEM_CUOI_API.QUAN_TRI_DON_HANG
                    : `${DIEM_CUOI_API.QUAN_TRI_DON_HANG}?status=${boLocTrangThai}`;
            const phanHoi = await goiApi.get<DonHang[]>(duongDanApi);
            setDanhSachDonHang(phanHoi.data);
            setLoi(null);
        } catch (err: any) {
            setLoi(err.response?.data?.message || 'Không thể tải danh sách đơn hàng');
        } finally {
            setDangTai(false);
        }
    }, [boLocTrangThai]);

    useEffect(() => {
        taiDanhSachDonHang();
    }, [taiDanhSachDonHang]);

    useSuKienWebSocket(SU_KIEN_WEBSOCKET.TAO_DON_HANG, () => taiDanhSachDonHang(), [taiDanhSachDonHang]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.DON_DA_THANH_TOAN, () => taiDanhSachDonHang(), [taiDanhSachDonHang]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.DON_HET_HAN, () => taiDanhSachDonHang(), [taiDanhSachDonHang]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.DON_DA_HUY, () => taiDanhSachDonHang(), [taiDanhSachDonHang]);

    const xuLyHuyDonHang = async (maDonHang: number) => {
        if (!window.confirm(`Hủy đơn hàng #${maDonHang} và hoàn trả tồn kho ngay lập tức?`)) return;
        setMaDonDangHuy(maDonHang);
        try {
            await goiApi.post(DIEM_CUOI_API.HUY_DON_HANG(maDonHang));
            toast.success(`Đã hủy đơn hàng #${maDonHang} và hoàn trả tồn kho`);
            taiDanhSachDonHang();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể hủy đơn hàng');
        } finally {
            setMaDonDangHuy(null);
        }
    };

    const xuLyQuetDonQuaHan = async () => {
        setDangQuetQuaHan(true);
        try {
            const phanHoi = await goiApi.post(DIEM_CUOI_API.QUET_DON_QUA_HAN);
            toast.success(phanHoi.data?.message || 'Đã quét đơn hàng quá hạn');
            taiDanhSachDonHang();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể thu hồi đơn quá hạn');
        } finally {
            setDangQuetQuaHan(false);
        }
    };

    const donHangDaLoc = danhSachDonHang.filter((donHang) => {
        if (!tuKhoaTimKiem.trim()) return true;
        const tuKhoa = tuKhoaTimKiem.toLowerCase();
        return (
            String(donHang.id).includes(tuKhoa) ||
            (donHang.orderCode || '').toLowerCase().includes(tuKhoa) ||
            (donHang.user?.name || '').toLowerCase().includes(tuKhoa) ||
            (donHang.user?.email || '').toLowerCase().includes(tuKhoa)
        );
    });

    if (dangTai) return <VongXoayTrang />;

    if (loi) {
        return (
            <div className="text-center py-8 space-y-3">
                <p className="text-[#d70018] font-semibold">{loi}</p>
                <NutBam onClick={taiDanhSachDonHang} bienThe="vien">
                    Thử lại
                </NutBam>
            </div>
        );
    }

    return (
        <div className="space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        Quản lý Đơn hàng <span className="text-[#d70018]">({danhSachDonHang.length})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Theo dõi &amp; xử lý trạng thái thanh toán theo thời gian thực
                    </p>
                </div>
                <div className="flex flex-wrap gap-2 self-start">
                    {coQuyenVanHanh && (
                        <NutBam
                            kichThuoc="nho"
                            onClick={xuLyQuetDonQuaHan}
                            disabled={dangQuetQuaHan}
                            className="bg-[#d70018] hover:bg-[#b30014] text-white gap-1.5"
                        >
                            <RotateCcw className="w-3.5 h-3.5" />
                            Thu hồi đơn quá hạn
                        </NutBam>
                    )}
                    <NutBam bienThe="vien" kichThuoc="nho" onClick={taiDanhSachDonHang} className="gap-1.5">
                        <RefreshCw className="w-3.5 h-3.5" />
                        Làm mới
                    </NutBam>
                </div>
            </div>

            {/* Ô tìm kiếm và nhóm nút lọc trạng thái */}
            <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="relative flex-1 min-w-[220px] max-w-sm">
                    <Search className="w-4 h-4 text-gray-400 absolute left-3 top-1/2 -translate-y-1/2" />
                    <input
                        type="text"
                        value={tuKhoaTimKiem}
                        onChange={(e) => setTuKhoaTimKiem(e.target.value)}
                        placeholder="Tìm mã đơn, tên hoặc email khách hàng..."
                        className="w-full h-9 pl-9 pr-3 rounded-xl border border-gray-200 text-sm focus:outline-none focus:ring-2 focus:ring-red-200 focus:border-[#d70018]"
                    />
                </div>
                <div className="flex flex-wrap gap-2">
                    {DANH_SACH_TRANG_THAI_DON.map((trangThai) => (
                        <button
                            key={trangThai.giaTri}
                            type="button"
                            onClick={() => setBoLocTrangThai(trangThai.giaTri as TrangThaiDonHang | 'ALL')}
                            className={`px-3.5 py-1.5 rounded-full text-xs font-bold transition-colors cursor-pointer ${
                                boLocTrangThai === trangThai.giaTri
                                    ? 'bg-[#d70018] text-white shadow-xs'
                                    : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                            }`}
                        >
                            {trangThai.nhan}
                        </button>
                    ))}
                </div>
            </div>

            {donHangDaLoc.length === 0 ? (
                <div className="text-center py-12 text-gray-500 bg-gray-50 rounded-xl border border-gray-100">
                    Không có đơn hàng nào phù hợp bộ lọc.
                </div>
            ) : (
                <div className="rounded-xl border border-gray-200 overflow-x-auto">
                    <table className="w-full text-left border-collapse">
                        <thead className="bg-gray-50 border-b border-gray-200 text-[11px] font-bold uppercase text-gray-500">
                            <tr>
                                <th className="px-4 py-3">Mã đơn</th>
                                <th className="px-4 py-3">Khách hàng</th>
                                <th className="px-4 py-3">Tổng tiền</th>
                                <th className="px-4 py-3">Trạng thái</th>
                                <th className="px-4 py-3">Ngày tạo</th>
                                <th className="px-4 py-3 text-right">Thao tác</th>
                            </tr>
                        </thead>
                        <tbody className="divide-y divide-gray-100 text-sm">
                            {donHangDaLoc.map((donHang) => (
                                <tr key={donHang.id} className="hover:bg-red-50/20 transition-colors">
                                    <td className="px-4 py-3 font-extrabold text-gray-900 font-mono">
                                        <div>{donHang.orderCode || `#${donHang.id}`}</div>
                                        {donHang.items && donHang.items.length > 0 && (
                                            <div className="text-[11px] font-sans font-normal text-gray-500 mt-0.5 line-clamp-1">
                                                {donHang.items
                                                    .map(
                                                        (dong) =>
                                                            `${dong.productName || `SP #${dong.productId}`} x${dong.quantity}`
                                                    )
                                                    .join(', ')}
                                            </div>
                                        )}
                                    </td>
                                    <td className="px-4 py-3">
                                        <div className="font-semibold text-gray-900">
                                            {donHang.user?.name || `User #${donHang.userId}`}
                                        </div>
                                        {donHang.user?.email && (
                                            <div className="text-xs text-gray-400">{donHang.user.email}</div>
                                        )}
                                    </td>
                                    <td className="px-4 py-3 font-extrabold text-[#d70018] whitespace-nowrap">
                                        {dinhDangTienTe(donHang.totalAmount)}
                                    </td>
                                    <td className="px-4 py-3">
                                        <NhanTrangThaiDonHang trangThai={donHang.status} />
                                    </td>
                                    <td className="px-4 py-3 text-xs text-gray-500 whitespace-nowrap">
                                        {dinhDangNgayGio(donHang.createdAt)}
                                    </td>
                                    <td className="px-4 py-3 text-right">
                                        {coQuyenVanHanh && donHang.status === 'PENDING_PAYMENT' ? (
                                            <button
                                                type="button"
                                                disabled={maDonDangHuy === donHang.id}
                                                onClick={() => xuLyHuyDonHang(donHang.id)}
                                                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-red-50 hover:bg-red-100 text-[#d70018] text-xs font-bold disabled:opacity-50 cursor-pointer"
                                            >
                                                <XCircle className="w-3.5 h-3.5" />
                                                Hủy &amp; Hoàn kho
                                            </button>
                                        ) : (
                                            <span className="text-xs text-gray-300">—</span>
                                        )}
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            )}
        </div>
    );
}
