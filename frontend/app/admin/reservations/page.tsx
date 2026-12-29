'use client';

import { useState, useEffect, useCallback } from 'react';
import { toast } from 'sonner';
import { RefreshCw, XCircle, RotateCcw } from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, SU_KIEN_WEBSOCKET } from '@/hang-so';
import { dinhDangNgayGio } from '@/thu-vien/tienIch';
import { useSuKienWebSocket } from '@/moc-xu-ly/useSuKienWebSocket';
import { NhanTrangThai, VongXoayTrang, NutBam } from '@/thanh-phan/giao-dien';
import type { PhienGiuHang, TrangThaiGiuHang } from '@/kieu-du-lieu';

const DANH_SACH_TRANG_THAI_GIU_CHO = [
    { giaTri: 'ALL', nhan: 'Tất cả' },
    { giaTri: 'ACTIVE', nhan: 'Đang giữ chỗ' },
    { giaTri: 'COMPLETED', nhan: 'Đã tạo đơn' },
    { giaTri: 'EXPIRED', nhan: 'Hết hạn' },
    { giaTri: 'CANCELLED', nhan: 'Đã hủy' },
] as const;

const NHAN_TRANG_THAI_GIU_CHO: Record<TrangThaiGiuHang, string> = {
    ACTIVE: 'Đang giữ chỗ',
    COMPLETED: 'Đã tạo đơn',
    CANCELLED: 'Đã hủy',
    EXPIRED: 'Hết hạn',
};

/** Nhãn hiển thị trạng thái phiên giữ hàng 10 phút. */
function NhanTrangThaiGiuCho({ trangThai }: { trangThai: TrangThaiGiuHang }) {
    const bangBienThe: Record<TrangThaiGiuHang, 'canhBao' | 'thanhCong' | 'nguyHiem' | 'macDinh'> = {
        ACTIVE: 'canhBao',
        COMPLETED: 'thanhCong',
        CANCELLED: 'nguyHiem',
        EXPIRED: 'macDinh',
    };

    return (
        <NhanTrangThai bienThe={bangBienThe[trangThai]}>
            {NHAN_TRANG_THAI_GIU_CHO[trangThai] || trangThai}
        </NhanTrangThai>
    );
}

/** Trang giám sát các phiên giữ chỗ 10 phút và hỗ trợ nhả kho / thu hồi quá hạn. */
export default function TrangQuanLyGiuCho() {
    const [danhSachGiuCho, setDanhSachGiuCho] = useState<PhienGiuHang[]>([]);
    const [dangTai, setDangTai] = useState(true);
    const [loi, setLoi] = useState<string | null>(null);
    const [boLocTrangThai, setBoLocTrangThai] = useState<TrangThaiGiuHang | 'ALL'>('ALL');
    const [maPhienDangHuy, setMaPhienDangHuy] = useState<number | null>(null);
    const [dangQuetQuaHan, setDangQuetQuaHan] = useState(false);

    const taiDanhSachGiuCho = useCallback(async () => {
        try {
            const duongDanApi =
                boLocTrangThai === 'ALL'
                    ? DIEM_CUOI_API.QUAN_TRI_GIU_HANG
                    : `${DIEM_CUOI_API.QUAN_TRI_GIU_HANG}?status=${boLocTrangThai}`;
            const phanHoi = await goiApi.get<PhienGiuHang[]>(duongDanApi);
            setDanhSachGiuCho(phanHoi.data);
            setLoi(null);
        } catch (err: any) {
            setLoi(err.response?.data?.message || 'Không thể tải danh sách giữ chỗ');
        } finally {
            setDangTai(false);
        }
    }, [boLocTrangThai]);

    useEffect(() => {
        taiDanhSachGiuCho();
    }, [taiDanhSachGiuCho]);

    useSuKienWebSocket(SU_KIEN_WEBSOCKET.TAO_GIU_HANG, () => taiDanhSachGiuCho(), [taiDanhSachGiuCho]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.GIU_HANG_HET_HAN, () => taiDanhSachGiuCho(), [taiDanhSachGiuCho]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.NHA_GIU_HANG, () => taiDanhSachGiuCho(), [taiDanhSachGiuCho]);

    const xuLyHuyGiuCho = async (maPhienGiu: number) => {
        if (!window.confirm(`Hủy phiên giữ chỗ #${maPhienGiu} và nhả tồn kho ngay lập tức?`)) return;
        setMaPhienDangHuy(maPhienGiu);
        try {
            await goiApi.post(DIEM_CUOI_API.HUY_GIU_HANG(maPhienGiu));
            toast.success(`Đã hủy giữ chỗ #${maPhienGiu} và hoàn trả tồn kho`);
            taiDanhSachGiuCho();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể hủy giữ chỗ');
        } finally {
            setMaPhienDangHuy(null);
        }
    };

    const xuLyQuetQuaHan = async () => {
        setDangQuetQuaHan(true);
        try {
            const phanHoi = await goiApi.post(DIEM_CUOI_API.QUET_DON_QUA_HAN);
            toast.success(phanHoi.data?.message || 'Đã quét phiên giữ chỗ quá hạn');
            taiDanhSachGiuCho();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể thu hồi phiên quá hạn');
        } finally {
            setDangQuetQuaHan(false);
        }
    };

    if (dangTai) return <VongXoayTrang />;

    if (loi) {
        return (
            <div className="text-center py-8 space-y-3">
                <p className="text-[#d70018] font-semibold">{loi}</p>
                <NutBam onClick={taiDanhSachGiuCho} bienThe="vien">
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
                        Phiên giữ chỗ (TTL) <span className="text-[#d70018]">({danhSachGiuCho.length})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Giám sát các suất tồn kho đang được khách khóa tạm thời trong 10 phút
                    </p>
                </div>
                <div className="flex flex-wrap gap-2 self-start">
                    <NutBam
                        kichThuoc="nho"
                        onClick={xuLyQuetQuaHan}
                        disabled={dangQuetQuaHan}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white gap-1.5"
                    >
                        <RotateCcw className="w-3.5 h-3.5" />
                        Quét &amp; Thu hồi quá hạn ngay
                    </NutBam>
                    <NutBam bienThe="vien" kichThuoc="nho" onClick={taiDanhSachGiuCho} className="gap-1.5">
                        <RefreshCw className="w-3.5 h-3.5" />
                        Làm mới
                    </NutBam>
                </div>
            </div>

            {/* Thống kê trực tiếp các phiên giữ chỗ */}
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                <div className="rounded-xl bg-amber-50 border border-amber-200 p-3.5">
                    <div className="text-amber-800 font-bold uppercase">Đang giữ chỗ</div>
                    <div className="text-xl font-extrabold font-mono text-amber-900 mt-1">
                        {danhSachGiuCho.filter((phien) => phien.status === 'ACTIVE').length}
                    </div>
                </div>
                <div className="rounded-xl bg-red-50 border border-red-200 p-3.5">
                    <div className="text-[#d70018] font-bold uppercase">Tổng suất đang khóa</div>
                    <div className="text-xl font-extrabold font-mono text-[#d70018] mt-1">
                        {danhSachGiuCho
                            .filter((phien) => phien.status === 'ACTIVE')
                            .reduce(
                                (tong, phien) =>
                                    tong + (phien.items?.reduce((dem, muc) => dem + muc.quantity, 0) || 0),
                                0
                            )}
                    </div>
                </div>
                <div className="rounded-xl bg-emerald-50 border border-emerald-200 p-3.5">
                    <div className="text-emerald-800 font-bold uppercase">Đã thanh toán</div>
                    <div className="text-xl font-extrabold font-mono text-emerald-800 mt-1">
                        {danhSachGiuCho.filter((phien) => phien.status === 'COMPLETED').length}
                    </div>
                </div>
                <div className="rounded-xl bg-gray-50 border border-gray-200 p-3.5">
                    <div className="text-gray-600 font-bold uppercase">Hết hạn / Đã hủy</div>
                    <div className="text-xl font-extrabold font-mono text-gray-800 mt-1">
                        {
                            danhSachGiuCho.filter(
                                (phien) => phien.status === 'EXPIRED' || phien.status === 'CANCELLED'
                            ).length
                        }
                    </div>
                </div>
            </div>

            <div className="flex flex-wrap gap-2">
                {DANH_SACH_TRANG_THAI_GIU_CHO.map((trangThai) => (
                    <button
                        key={trangThai.giaTri}
                        type="button"
                        onClick={() => setBoLocTrangThai(trangThai.giaTri as TrangThaiGiuHang | 'ALL')}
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

            {danhSachGiuCho.length === 0 ? (
                <div className="text-center py-12 text-gray-500 bg-gray-50 rounded-xl border border-gray-100">
                    Không có phiên giữ chỗ nào phù hợp bộ lọc.
                </div>
            ) : (
                <div className="rounded-xl border border-gray-200 overflow-x-auto">
                    <table className="w-full text-left border-collapse">
                        <thead className="bg-gray-50 border-b border-gray-200 text-[11px] font-bold uppercase text-gray-500">
                            <tr>
                                <th className="px-4 py-3">Mã</th>
                                <th className="px-4 py-3">Khách hàng</th>
                                <th className="px-4 py-3">Sản phẩm giữ chỗ</th>
                                <th className="px-4 py-3">Trạng thái</th>
                                <th className="px-4 py-3">Hết hạn</th>
                                <th className="px-4 py-3 text-right">Thao tác</th>
                            </tr>
                        </thead>
                        <tbody className="divide-y divide-gray-100 text-sm">
                            {danhSachGiuCho.map((phien) => (
                                <tr key={phien.id} className="hover:bg-red-50/20 transition-colors">
                                    <td className="px-4 py-3 font-extrabold text-gray-900 font-mono">
                                        #{phien.id}
                                    </td>
                                    <td className="px-4 py-3">
                                        <div className="font-semibold text-gray-900">
                                            {phien.user?.name || `User #${phien.userId}`}
                                        </div>
                                        {phien.user?.email && (
                                            <div className="text-xs text-gray-400">{phien.user.email}</div>
                                        )}
                                    </td>
                                    <td className="px-4 py-3">
                                        <div className="flex flex-col gap-1">
                                            {phien.items?.map((muc) => (
                                                <div key={muc.id} className="text-xs">
                                                    <span className="font-semibold text-gray-800">
                                                        {muc.product?.name || `Sản phẩm #${muc.productId}`}
                                                    </span>
                                                    <span className="text-[#d70018] font-mono font-bold ml-1.5">
                                                        x{muc.quantity}
                                                    </span>
                                                </div>
                                            )) || 'Không có sản phẩm'}
                                        </div>
                                    </td>
                                    <td className="px-4 py-3">
                                        <NhanTrangThaiGiuCho trangThai={phien.status} />
                                    </td>
                                    <td className="px-4 py-3 text-xs text-gray-500 whitespace-nowrap">
                                        {dinhDangNgayGio(phien.expiresAt)}
                                    </td>
                                    <td className="px-4 py-3 text-right">
                                        {phien.status === 'ACTIVE' ? (
                                            <button
                                                type="button"
                                                disabled={maPhienDangHuy === phien.id}
                                                onClick={() => xuLyHuyGiuCho(phien.id)}
                                                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-red-50 hover:bg-red-100 text-[#d70018] text-xs font-bold disabled:opacity-50 cursor-pointer"
                                            >
                                                <XCircle className="w-3.5 h-3.5" />
                                                Nhả kho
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
