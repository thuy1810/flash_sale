'use client';

import { useState, useEffect, useCallback } from 'react';
import { toast } from 'sonner';
import { BarChart3, Download, CheckCircle2, AlertTriangle, RefreshCw } from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API } from '@/hang-so';
import { dinhDangTienTe } from '@/thu-vien/tienIch';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NutBam, VongXoayTrang } from '@/thanh-phan/giao-dien';

interface KetQuaDoiSoatKho {
    healthy: boolean;
    invariantDiscrepancies: number;
    totalInventoriesChecked: number;
    activeHoldMismatches: number;
}

interface DongSanPhamBaoCao {
    productId: number;
    name: string;
    skuCode: string;
    supplierName: string;
    supplierCode: string;
    salePrice: number;
    allocatedQty: number;
    remainingQty: number;
    heldQty: number;
    soldQty: number;
    estimatedRevenue: number;
}

interface DuLieuBaoCaoTongHop {
    totalPurchaseRequests: number;
    succeededRequests: number;
    paidRevenue?: number;
    totalDiscountGiven?: number;
    ordersByStatus?: Record<string, number>;
    suppliers?: { supplierCode: string; supplierName: string }[];
    products?: DongSanPhamBaoCao[];
}

/** Trang báo cáo thống kê doanh thu, đối soát bất biến tồn kho và xuất tệp Excel/CSV. */
export default function TrangBaoCaoThongKe() {
    const { nguoiDung } = useXacThuc();
    const coQuyenDoiSoat = nguoiDung?.role === 'ADMIN' || nguoiDung?.role === 'OPERATIONS';
    const coQuyenXuatTep =
        nguoiDung?.role === 'ADMIN' ||
        nguoiDung?.role === 'MERCHANDISER' ||
        nguoiDung?.role === 'OPERATIONS';

    const [maNhaCungCap, setMaNhaCungCap] = useState('ALL');
    const [duLieuBaoCao, setDuLieuBaoCao] = useState<DuLieuBaoCaoTongHop | null>(null);
    const [duLieuDoiSoat, setDuLieuDoiSoat] = useState<KetQuaDoiSoatKho | null>(null);
    const [dangTai, setDangTai] = useState(true);

    const taiBaoCao = useCallback(async () => {
        setDangTai(true);
        try {
            const thamSo: Record<string, string> = {};
            if (maNhaCungCap !== 'ALL') thamSo.supplierCode = maNhaCungCap;
            const phanHoiBaoCao = await goiApi.get<DuLieuBaoCaoTongHop>(
                DIEM_CUOI_API.TONG_HOP_BAO_CAO,
                { params: thamSo }
            );
            setDuLieuBaoCao(phanHoiBaoCao.data);

            if (coQuyenDoiSoat) {
                const phanHoiDoiSoat = await goiApi.get<KetQuaDoiSoatKho>(
                    DIEM_CUOI_API.DOI_SOAT_TON_KHO
                );
                setDuLieuDoiSoat(phanHoiDoiSoat.data);
            }
        } finally {
            setDangTai(false);
        }
    }, [maNhaCungCap, coQuyenDoiSoat]);

    useEffect(() => {
        taiBaoCao();
    }, [taiBaoCao]);

    const xuLyTaiBaoCao = async (dinhDang: 'xlsx' | 'csv') => {
        try {
            const thamSo: Record<string, string> = { format: dinhDang };
            if (maNhaCungCap !== 'ALL') thamSo.supplierCode = maNhaCungCap;
            const phanHoi = await goiApi.get(DIEM_CUOI_API.XUAT_BAO_CAO, {
                params: thamSo,
                responseType: 'blob',
            });
            const duongDanTam = window.URL.createObjectURL(new Blob([phanHoi.data]));
            const theTaiXuong = document.createElement('a');
            theTaiXuong.href = duongDanTam;
            theTaiXuong.download = `efss-flash-sale-report.${dinhDang}`;
            document.body.appendChild(theTaiXuong);
            theTaiXuong.click();
            theTaiXuong.remove();
            toast.success(`Đã tải xuống báo cáo .${dinhDang.toUpperCase()}`);
        } catch {
            toast.error('Không thể xuất báo cáo');
        }
    };

    if (dangTai) return <VongXoayTrang />;

    return (
        <div className="space-y-6">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900 flex items-center gap-2">
                        <BarChart3 className="w-6 h-6 text-[#d70018]" />
                        Thống kê, Đối soát Tồn kho &amp; Xuất Excel
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Lọc theo nhà cung cấp · Đối soát số liệu tồn kho · Xuất tệp Excel (.xlsx) &amp; CSV
                    </p>
                </div>
                <div className="flex flex-wrap gap-2">
                    {coQuyenXuatTep && (
                        <>
                            <NutBam
                                kichThuoc="nho"
                                onClick={() => xuLyTaiBaoCao('xlsx')}
                                className="bg-emerald-600 hover:bg-emerald-700 text-white gap-1.5"
                            >
                                <Download className="w-3.5 h-3.5" /> Xuất Excel (.xlsx)
                            </NutBam>
                            <NutBam
                                kichThuoc="nho"
                                bienThe="vien"
                                onClick={() => xuLyTaiBaoCao('csv')}
                                className="gap-1.5"
                            >
                                <Download className="w-3.5 h-3.5" /> CSV
                            </NutBam>
                        </>
                    )}
                    <NutBam kichThuoc="nho" bienThe="vien" onClick={taiBaoCao} className="gap-1.5">
                        <RefreshCw className="w-3.5 h-3.5" /> Làm mới
                    </NutBam>
                </div>
            </div>

            {/* Biểu ngữ kết quả đối soát bất biến tồn kho */}
            {duLieuDoiSoat && (
                <div
                    className={`rounded-2xl p-4 border flex flex-wrap items-center justify-between gap-3 ${
                        duLieuDoiSoat.healthy
                            ? 'bg-emerald-50 border-emerald-200 text-emerald-900'
                            : 'bg-red-50 border-red-200 text-[#d70018]'
                    }`}
                >
                    <div className="flex items-center gap-3">
                        {duLieuDoiSoat.healthy ? (
                            <CheckCircle2 className="w-6 h-6 text-emerald-600 shrink-0" />
                        ) : (
                            <AlertTriangle className="w-6 h-6 text-[#d70018] shrink-0" />
                        )}
                        <div>
                            <div className="font-extrabold text-sm">
                                {duLieuDoiSoat.healthy
                                    ? 'Đối soát bất biến tồn kho ĐẠT 100% (Lệch = 0)'
                                    : `Phát hiện ${duLieuDoiSoat.invariantDiscrepancies} sai lệch tồn kho!`}
                            </div>
                            <div className="text-xs opacity-85">
                                Đã kiểm tra {duLieuDoiSoat.totalInventoriesChecked} bản ghi `campaign_inventories`: Còn lại + Đang giữ + Đã bán = Phân bổ · Active Hold Mismatches: {duLieuDoiSoat.activeHoldMismatches}
                            </div>
                        </div>
                    </div>
                </div>
            )}

            {/* Thẻ chỉ số tổng hợp và bảng chi tiết theo sản phẩm */}
            {duLieuBaoCao && (
                <>
                    <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 text-xs">
                        <div className="rounded-xl bg-gray-50 border border-gray-200 p-4">
                            <div className="text-gray-500 font-bold uppercase">Yêu cầu mua</div>
                            <div className="text-2xl font-extrabold font-mono text-gray-900 mt-1">
                                {duLieuBaoCao.totalPurchaseRequests}
                            </div>
                            <div className="text-emerald-700 font-semibold">
                                Thành công: {duLieuBaoCao.succeededRequests}
                            </div>
                        </div>
                        <div className="rounded-xl bg-gray-50 border border-gray-200 p-4">
                            <div className="text-gray-500 font-bold uppercase">Doanh thu PAID</div>
                            <div className="text-xl font-extrabold text-[#d70018] mt-1">
                                {dinhDangTienTe(duLieuBaoCao.paidRevenue || 0)}
                            </div>
                            <div className="text-gray-500">
                                Ưu đãi giảm: {dinhDangTienTe(duLieuBaoCao.totalDiscountGiven || 0)}
                            </div>
                        </div>
                        <div className="rounded-xl bg-gray-50 border border-gray-200 p-4">
                            <div className="text-gray-500 font-bold uppercase">Đơn thành công / Chờ</div>
                            <div className="text-2xl font-extrabold font-mono text-emerald-700 mt-1">
                                {duLieuBaoCao.ordersByStatus?.PAID || 0} /{' '}
                                {duLieuBaoCao.ordersByStatus?.PENDING_PAYMENT || 0}
                            </div>
                        </div>
                        <div className="rounded-xl bg-gray-50 border border-gray-200 p-4">
                            <div className="text-gray-500 font-bold uppercase">Đơn Hủy / Hết hạn / Lỗi</div>
                            <div className="text-2xl font-extrabold font-mono text-amber-700 mt-1">
                                {(duLieuBaoCao.ordersByStatus?.CANCELLED || 0) +
                                    (duLieuBaoCao.ordersByStatus?.EXPIRED || 0) +
                                    (duLieuBaoCao.ordersByStatus?.FAILED || 0)}
                            </div>
                        </div>
                    </div>

                    {/* Bộ lọc theo nhà cung cấp */}
                    <div className="flex items-center gap-3">
                        <span className="text-xs font-bold text-gray-600">Lọc theo Nhà cung cấp:</span>
                        <select
                            value={maNhaCungCap}
                            onChange={(e) => setMaNhaCungCap(e.target.value)}
                            className="h-9 px-3 rounded-xl border border-gray-200 bg-white text-xs font-semibold"
                        >
                            <option value="ALL">
                                Tất cả nhà cung cấp ({duLieuBaoCao.suppliers?.length || 0})
                            </option>
                            {duLieuBaoCao.suppliers?.map((ncc) => (
                                <option key={ncc.supplierCode} value={ncc.supplierCode}>
                                    {ncc.supplierCode} — {ncc.supplierName}
                                </option>
                            ))}
                        </select>
                    </div>

                    {/* Bảng thống kê doanh số từng sản phẩm */}
                    <div className="rounded-xl border border-gray-200 overflow-x-auto">
                        <table className="w-full text-left border-collapse text-xs">
                            <thead className="bg-gray-50 border-b border-gray-200 text-[11px] font-bold uppercase text-gray-500">
                                <tr>
                                    <th className="px-3 py-2.5">SKU / Sản phẩm</th>
                                    <th className="px-3 py-2.5">Nhà cung cấp</th>
                                    <th className="px-3 py-2.5">Giá KM</th>
                                    <th className="px-3 py-2.5 text-center">Phân bổ</th>
                                    <th className="px-3 py-2.5 text-center">Còn lại</th>
                                    <th className="px-3 py-2.5 text-center">Đang giữ</th>
                                    <th className="px-3 py-2.5 text-center">Đã bán</th>
                                    <th className="px-3 py-2.5 text-right">Doanh thu ước tính</th>
                                </tr>
                            </thead>
                            <tbody className="divide-y divide-gray-100">
                                {duLieuBaoCao.products?.map((dong) => (
                                    <tr key={dong.productId} className="hover:bg-red-50/20">
                                        <td className="px-3 py-2.5">
                                            <div className="font-bold text-gray-900">{dong.name}</div>
                                            <div className="text-[11px] font-mono text-gray-400">
                                                {dong.skuCode}
                                            </div>
                                        </td>
                                        <td className="px-3 py-2.5">
                                            <div className="font-semibold text-gray-700">{dong.supplierName}</div>
                                            <div className="text-[10px] font-mono text-gray-400">
                                                {dong.supplierCode}
                                            </div>
                                        </td>
                                        <td className="px-3 py-2.5 font-bold text-[#d70018] whitespace-nowrap">
                                            {dinhDangTienTe(dong.salePrice)}
                                        </td>
                                        <td className="px-3 py-2.5 text-center font-mono">{dong.allocatedQty}</td>
                                        <td className="px-3 py-2.5 text-center font-mono text-emerald-700 font-bold">
                                            {dong.remainingQty}
                                        </td>
                                        <td className="px-3 py-2.5 text-center font-mono text-amber-700 font-bold">
                                            {dong.heldQty}
                                        </td>
                                        <td className="px-3 py-2.5 text-center font-mono font-extrabold text-gray-900">
                                            {dong.soldQty}
                                        </td>
                                        <td className="px-3 py-2.5 text-right font-extrabold text-gray-900 whitespace-nowrap">
                                            {dinhDangTienTe(dong.estimatedRevenue)}
                                        </td>
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                </>
            )}
        </div>
    );
}
