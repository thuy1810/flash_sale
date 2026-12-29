'use client';

import { useState, useEffect, useCallback } from 'react';
import { RefreshCw } from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API } from '@/hang-so';
import { dinhDangNgayGio } from '@/thu-vien/tienIch';
import { VongXoayTrang, NhanTrangThai, NutBam } from '@/thanh-phan/giao-dien';
import type { NhatKyKiemToan } from '@/kieu-du-lieu';

const BO_LOC_HANH_DONG = [
    { giaTri: 'ALL', nhan: 'Tất cả' },
    { giaTri: 'CREATE_RESERVATION', nhan: 'Giữ hàng/Tạo đơn' },
    { giaTri: 'PAY_ORDER', nhan: 'Thanh toán' },
    { giaTri: 'PAY_ORDER_FAILED', nhan: 'Thanh toán lỗi' },
    { giaTri: 'CANCEL_ORDER', nhan: 'Hủy đơn' },
    { giaTri: 'ORDER_EXPIRED', nhan: 'Hết hạn tự động' },
    { giaTri: 'CAMPAIGN_CREATE', nhan: 'Tạo chiến dịch' },
    { giaTri: 'CAMPAIGN_UPDATE_ITEM', nhan: 'Sửa giá/kho' },
    { giaTri: 'ADMIN_RESTOCK', nhan: 'Nhập kho' },
    { giaTri: 'ADMIN_UPDATE_USER', nhan: 'Phân quyền User' },
];

/** Chọn biến thể màu nhãn tương ứng với nhóm hành động kiểm toán. */
function layBienTheHanhDong(
    hanhDong: string
): 'thanhCong' | 'canhBao' | 'nguyHiem' | 'thongTin' | 'macDinh' {
    if (hanhDong.includes('PAY_ORDER') && !hanhDong.includes('FAILED')) return 'thanhCong';
    if (hanhDong.includes('RESTOCK') || hanhDong.includes('CREATE')) return 'thanhCong';
    if (
        hanhDong.includes('CANCEL') ||
        hanhDong.includes('DELETE') ||
        hanhDong.includes('EXPIRE') ||
        hanhDong.includes('FAILED') ||
        hanhDong.includes('LOCKED')
    ) {
        return 'nguyHiem';
    }
    if (hanhDong.includes('RESERVATION') || hanhDong.includes('LATE')) return 'canhBao';
    return 'thongTin';
}

/** Trang tra cứu nhật ký kiểm toán hệ thống (dành riêng cho Quản trị viên). */
export default function TrangNhatKyKiemToan() {
    const [danhSachNhatKy, setDanhSachNhatKy] = useState<NhatKyKiemToan[]>([]);
    const [boLocHanhDong, setBoLocHanhDong] = useState<string>('ALL');
    const [dangTai, setDangTai] = useState(true);
    const [loi, setLoi] = useState<string | null>(null);

    const taiNhatKy = useCallback(async () => {
        try {
            const duongDanApi =
                boLocHanhDong === 'ALL'
                    ? DIEM_CUOI_API.NHAT_KY_KIEM_TOAN
                    : `${DIEM_CUOI_API.NHAT_KY_KIEM_TOAN}?action=${encodeURIComponent(boLocHanhDong)}`;
            const phanHoi = await goiApi.get<NhatKyKiemToan[]>(duongDanApi);
            setDanhSachNhatKy(phanHoi.data);
            setLoi(null);
        } catch (err: any) {
            setLoi(err.response?.data?.message || 'Không thể tải nhật ký Audit Logs');
        } finally {
            setDangTai(false);
        }
    }, [boLocHanhDong]);

    useEffect(() => {
        taiNhatKy();
        const boDemTuDong = setInterval(taiNhatKy, 30000);
        return () => clearInterval(boDemTuDong);
    }, [taiNhatKy]);

    if (dangTai) return <VongXoayTrang />;

    if (loi) {
        return (
            <div className="text-center py-8 space-y-3">
                <p className="text-[#d70018] font-semibold">{loi}</p>
                <NutBam onClick={taiNhatKy} bienThe="vien">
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
                        Nhật ký Hoạt động Hệ thống{' '}
                        <span className="text-[#d70018]">({danhSachNhatKy.length})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Theo dõi lịch sử giao dịch mua, thanh toán và các thay đổi giá/tồn kho trước &amp; sau khi cập nhật
                    </p>
                </div>
                <NutBam bienThe="vien" kichThuoc="nho" onClick={taiNhatKy} className="gap-1.5 self-start">
                    <RefreshCw className="w-3.5 h-3.5" />
                    Làm mới
                </NutBam>
            </div>

            <div className="flex flex-wrap gap-2">
                {BO_LOC_HANH_DONG.map((mucLoc) => (
                    <button
                        key={mucLoc.giaTri}
                        type="button"
                        onClick={() => setBoLocHanhDong(mucLoc.giaTri)}
                        className={`px-3 py-1.5 rounded-full text-xs font-bold transition-colors cursor-pointer ${
                            boLocHanhDong === mucLoc.giaTri
                                ? 'bg-[#d70018] text-white shadow-xs'
                                : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                        }`}
                    >
                        {mucLoc.nhan}
                    </button>
                ))}
            </div>

            {danhSachNhatKy.length === 0 ? (
                <div className="text-center py-12 text-gray-500 bg-gray-50 rounded-xl border border-gray-100">
                    Chưa có nhật ký nào phù hợp bộ lọc.
                </div>
            ) : (
                <div className="rounded-xl border border-gray-200 overflow-x-auto">
                    <table className="w-full text-left border-collapse">
                        <thead className="bg-gray-50 border-b border-gray-200 text-[11px] font-bold uppercase text-gray-500">
                            <tr>
                                <th className="px-4 py-3">Thời gian</th>
                                <th className="px-4 py-3">Hành động</th>
                                <th className="px-4 py-3">Đối tượng</th>
                                <th className="px-4 py-3">Người thực hiện</th>
                                <th className="px-4 py-3">Chi tiết &amp; Thay đổi (Before → After)</th>
                            </tr>
                        </thead>
                        <tbody className="divide-y divide-gray-100 text-xs">
                            {danhSachNhatKy.map((banGhi) => (
                                <tr key={banGhi.id} className="hover:bg-red-50/20 transition-colors">
                                    <td className="px-4 py-3 text-gray-500 whitespace-nowrap font-mono">
                                        {dinhDangNgayGio(banGhi.createdAt)}
                                    </td>
                                    <td className="px-4 py-3 whitespace-nowrap">
                                        <NhanTrangThai bienThe={layBienTheHanhDong(banGhi.action)}>
                                            {banGhi.action}
                                        </NhanTrangThai>
                                    </td>
                                    <td className="px-4 py-3 whitespace-nowrap">
                                        <span className="font-bold text-gray-800">{banGhi.resourceType}</span>
                                        <span className="text-gray-400 font-mono"> #{banGhi.resourceId}</span>
                                    </td>
                                    <td className="px-4 py-3 whitespace-nowrap">
                                        <div className="font-semibold text-gray-900">
                                            {banGhi.user?.name ||
                                                (banGhi.userId ? `User #${banGhi.userId}` : 'System Worker')}
                                        </div>
                                        {banGhi.user?.email && (
                                            <div className="text-[11px] text-gray-400">{banGhi.user.email}</div>
                                        )}
                                    </td>
                                    <td className="px-4 py-3 space-y-1 max-w-md">
                                        <div className="text-gray-800 font-medium">{banGhi.note || '-'}</div>
                                        {(banGhi.oldData || banGhi.newData) && (
                                            <div className="text-[10px] font-mono bg-gray-50 border border-gray-200 rounded p-1.5 text-gray-600 break-all">
                                                {banGhi.oldData && <div>OLD: {banGhi.oldData}</div>}
                                                {banGhi.newData && (
                                                    <div className="text-emerald-700">NEW: {banGhi.newData}</div>
                                                )}
                                            </div>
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
