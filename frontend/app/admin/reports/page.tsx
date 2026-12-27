'use client';

import { useState, useEffect, useCallback } from 'react';
import { toast } from 'sonner';
import { BarChart3, Download, CheckCircle2, AlertTriangle, RefreshCw } from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS } from '@/constants';
import { formatCurrency } from '@/lib/utils';
import { useAuth } from '@/contexts/AuthContext';
import { Button, PageSpinner } from '@/components/ui';

export default function AdminReportsPage() {
    const { user } = useAuth();
    const canReconcile = user?.role === 'ADMIN' || user?.role === 'OPERATIONS';
    const canExport = user?.role === 'ADMIN' || user?.role === 'MERCHANDISER' || user?.role === 'OPERATIONS';

    const [supplierCode, setSupplierCode] = useState('ALL');
    const [report, setReport] = useState<any>(null);
    const [reconcile, setReconcile] = useState<any>(null);
    const [isLoading, setIsLoading] = useState(true);

    const loadReport = useCallback(async () => {
        setIsLoading(true);
        try {
            const params: Record<string, string> = {};
            if (supplierCode !== 'ALL') params.supplierCode = supplierCode;
            const res = await api.get(API_ENDPOINTS.REPORTING_SUMMARY, { params });
            setReport(res.data);

            if (canReconcile) {
                const rec = await api.get(API_ENDPOINTS.REPORTING_RECONCILE);
                setReconcile(rec.data);
            }
        } finally {
            setIsLoading(false);
        }
    }, [supplierCode, canReconcile]);

    useEffect(() => {
        loadReport();
    }, [loadReport]);

    const handleDownload = async (format: 'xlsx' | 'csv') => {
        try {
            const params: Record<string, string> = { format };
            if (supplierCode !== 'ALL') params.supplierCode = supplierCode;
            const res = await api.get(API_ENDPOINTS.REPORTING_EXPORT, { params, responseType: 'blob' });
            const url = window.URL.createObjectURL(new Blob([res.data]));
            const a = document.createElement('a');
            a.href = url;
            a.download = `efss-flash-sale-report.${format}`;
            document.body.appendChild(a);
            a.click();
            a.remove();
            toast.success(`Đã tải xuống báo cáo .${format.toUpperCase()}`);
        } catch {
            toast.error('Không thể xuất báo cáo');
        }
    };

    if (isLoading) return <PageSpinner />;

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
                    {canExport && (
                        <>
                            <Button size="sm" onClick={() => handleDownload('xlsx')} className="bg-emerald-600 hover:bg-emerald-700 text-white gap-1.5">
                                <Download className="w-3.5 h-3.5" /> Xuất Excel (.xlsx)
                            </Button>
                            <Button size="sm" variant="outline" onClick={() => handleDownload('csv')} className="gap-1.5">
                                <Download className="w-3.5 h-3.5" /> CSV
                            </Button>
                        </>
                    )}
                    <Button size="sm" variant="outline" onClick={loadReport} className="gap-1.5">
                        <RefreshCw className="w-3.5 h-3.5" /> Làm mới
                    </Button>
                </div>
            </div>

            {/* Stock Invariant Reconciliation Banner */}
            {reconcile && (
                <div className={`rounded-2xl p-4 border flex flex-wrap items-center justify-between gap-3 ${
                    reconcile.healthy ? 'bg-emerald-50 border-emerald-200 text-emerald-900' : 'bg-red-50 border-red-200 text-[#d70018]'
                }`}>
                    <div className="flex items-center gap-3">
                        {reconcile.healthy
                            ? <CheckCircle2 className="w-6 h-6 text-emerald-600 shrink-0" />
                            : <AlertTriangle className="w-6 h-6 text-[#d70018] shrink-0" />}
                        <div>
                            <div className="font-extrabold text-sm">
                                {reconcile.healthy
                                    ? 'Đối soát bất biến tồn kho ĐẠT 100% (Lệch = 0)'
                                    : `Phát hiện ${reconcile.invariantDiscrepancies} sai lệch tồn kho!`}
                            </div>
                            <div className="text-xs opacity-85">
                                Đã kiểm tra {reconcile.totalInventoriesChecked} bản ghi `campaign_inventories`: Còn lại + Đang giữ + Đã bán = Phân bổ · Active Hold Mismatches: {reconcile.activeHoldMismatches}
                            </div>
                        </div>
                    </div>
                </div>
            )}

            {/* Summary KPIs */}
            {report && (
                <>
                    <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 text-xs">
                        <div className="rounded-xl bg-gray-50 border border-gray-200 p-4">
                            <div className="text-gray-500 font-bold uppercase">Yêu cầu mua</div>
                            <div className="text-2xl font-extrabold font-mono text-gray-900 mt-1">{report.totalPurchaseRequests}</div>
                            <div className="text-emerald-700 font-semibold">Thành công: {report.succeededRequests}</div>
                        </div>
                        <div className="rounded-xl bg-gray-50 border border-gray-200 p-4">
                            <div className="text-gray-500 font-bold uppercase">Doanh thu PAID</div>
                            <div className="text-xl font-extrabold text-[#d70018] mt-1">{formatCurrency(report.paidRevenue || 0)}</div>
                            <div className="text-gray-500">Ưu đãi giảm: {formatCurrency(report.totalDiscountGiven || 0)}</div>
                        </div>
                        <div className="rounded-xl bg-gray-50 border border-gray-200 p-4">
                            <div className="text-gray-500 font-bold uppercase">Đơn thành công / Chờ</div>
                            <div className="text-2xl font-extrabold font-mono text-emerald-700 mt-1">
                                {report.ordersByStatus?.PAID || 0} / {report.ordersByStatus?.PENDING_PAYMENT || 0}
                            </div>
                        </div>
                        <div className="rounded-xl bg-gray-50 border border-gray-200 p-4">
                            <div className="text-gray-500 font-bold uppercase">Đơn Hủy / Hết hạn / Lỗi</div>
                            <div className="text-2xl font-extrabold font-mono text-amber-700 mt-1">
                                {(report.ordersByStatus?.CANCELLED || 0) + (report.ordersByStatus?.EXPIRED || 0) + (report.ordersByStatus?.FAILED || 0)}
                            </div>
                        </div>
                    </div>

                    {/* Supplier Filter */}
                    <div className="flex items-center gap-3">
                        <span className="text-xs font-bold text-gray-600">Lọc theo Nhà cung cấp:</span>
                        <select
                            value={supplierCode}
                            onChange={(e) => setSupplierCode(e.target.value)}
                            className="h-9 px-3 rounded-xl border border-gray-200 bg-white text-xs font-semibold"
                        >
                            <option value="ALL">Tất cả nhà cung cấp ({report.suppliers?.length || 0})</option>
                            {report.suppliers?.map((s: any) => (
                                <option key={s.supplierCode} value={s.supplierCode}>
                                    {s.supplierCode} — {s.supplierName}
                                </option>
                            ))}
                        </select>
                    </div>

                    {/* Product Sales Table */}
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
                                {report.products?.map((p: any) => (
                                    <tr key={p.productId} className="hover:bg-red-50/20">
                                        <td className="px-3 py-2.5">
                                            <div className="font-bold text-gray-900">{p.name}</div>
                                            <div className="text-[11px] font-mono text-gray-400">{p.skuCode}</div>
                                        </td>
                                        <td className="px-3 py-2.5">
                                            <div className="font-semibold text-gray-700">{p.supplierName}</div>
                                            <div className="text-[10px] font-mono text-gray-400">{p.supplierCode}</div>
                                        </td>
                                        <td className="px-3 py-2.5 font-bold text-[#d70018] whitespace-nowrap">{formatCurrency(p.salePrice)}</td>
                                        <td className="px-3 py-2.5 text-center font-mono">{p.allocatedQty}</td>
                                        <td className="px-3 py-2.5 text-center font-mono text-emerald-700 font-bold">{p.remainingQty}</td>
                                        <td className="px-3 py-2.5 text-center font-mono text-amber-700 font-bold">{p.heldQty}</td>
                                        <td className="px-3 py-2.5 text-center font-mono font-extrabold text-gray-900">{p.soldQty}</td>
                                        <td className="px-3 py-2.5 text-right font-extrabold text-gray-900 whitespace-nowrap">
                                            {formatCurrency(p.estimatedRevenue)}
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
