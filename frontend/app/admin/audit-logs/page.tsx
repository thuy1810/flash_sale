'use client';

import { useState, useEffect, useCallback } from 'react';
import { RefreshCw } from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS } from '@/constants';
import { formatDateTime } from '@/lib/utils';
import { PageSpinner, Badge, Button } from '@/components/ui';
import type { AuditLog } from '@/types';

const ACTION_FILTERS = [
    { value: 'ALL', label: 'Tất cả' },
    { value: 'CREATE_RESERVATION', label: 'Giữ hàng/Tạo đơn' },
    { value: 'PAY_ORDER', label: 'Thanh toán' },
    { value: 'PAY_ORDER_FAILED', label: 'Thanh toán lỗi' },
    { value: 'CANCEL_ORDER', label: 'Hủy đơn' },
    { value: 'ORDER_EXPIRED', label: 'Hết hạn tự động' },
    { value: 'CAMPAIGN_CREATE', label: 'Tạo chiến dịch' },
    { value: 'CAMPAIGN_UPDATE_ITEM', label: 'Sửa giá/kho' },
    { value: 'ADMIN_RESTOCK', label: 'Nhập kho' },
    { value: 'ADMIN_UPDATE_USER', label: 'Phân quyền User' },
];

function getActionVariant(action: string): 'success' | 'warning' | 'danger' | 'info' | 'default' {
    if (action.includes('PAY_ORDER') && !action.includes('FAILED')) return 'success';
    if (action.includes('RESTOCK') || action.includes('CREATE')) return 'success';
    if (action.includes('CANCEL') || action.includes('DELETE') || action.includes('EXPIRE') || action.includes('FAILED') || action.includes('LOCKED')) return 'danger';
    if (action.includes('RESERVATION') || action.includes('LATE')) return 'warning';
    return 'info';
}

export default function AdminAuditLogsPage() {
    const [logs, setLogs] = useState<AuditLog[]>([]);
    const [actionFilter, setActionFilter] = useState<string>('ALL');
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    const fetchLogs = useCallback(async () => {
        try {
            const url =
                actionFilter === 'ALL'
                    ? API_ENDPOINTS.ADMIN_AUDIT_LOGS
                    : `${API_ENDPOINTS.ADMIN_AUDIT_LOGS}?action=${encodeURIComponent(actionFilter)}`;
            const response = await api.get<AuditLog[]>(url);
            setLogs(response.data);
            setError(null);
        } catch (err: any) {
            setError(err.response?.data?.message || 'Không thể tải nhật ký Audit Logs');
        } finally {
            setIsLoading(false);
        }
    }, [actionFilter]);

    useEffect(() => {
        fetchLogs();
        const interval = setInterval(fetchLogs, 30000);
        return () => clearInterval(interval);
    }, [fetchLogs]);

    if (isLoading) return <PageSpinner />;

    if (error) {
        return (
            <div className="text-center py-8 space-y-3">
                <p className="text-[#d70018] font-semibold">{error}</p>
                <Button onClick={fetchLogs} variant="outline">Thử lại</Button>
            </div>
        );
    }

    return (
        <div className="space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        Nhật ký Hoạt động Hệ thống <span className="text-[#d70018]">({logs.length})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Theo dõi lịch sử giao dịch mua, thanh toán và các thay đổi giá/tồn kho trước &amp; sau khi cập nhật
                    </p>
                </div>
                <Button variant="outline" size="sm" onClick={fetchLogs} className="gap-1.5 self-start">
                    <RefreshCw className="w-3.5 h-3.5" />
                    Làm mới
                </Button>
            </div>

            <div className="flex flex-wrap gap-2">
                {ACTION_FILTERS.map((f) => (
                    <button
                        key={f.value}
                        type="button"
                        onClick={() => setActionFilter(f.value)}
                        className={`px-3 py-1.5 rounded-full text-xs font-bold transition-colors cursor-pointer ${
                            actionFilter === f.value ? 'bg-[#d70018] text-white shadow-xs' : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                        }`}
                    >
                        {f.label}
                    </button>
                ))}
            </div>

            {logs.length === 0 ? (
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
                            {logs.map((log) => (
                                <tr key={log.id} className="hover:bg-red-50/20 transition-colors">
                                    <td className="px-4 py-3 text-gray-500 whitespace-nowrap font-mono">
                                        {formatDateTime(log.createdAt)}
                                    </td>
                                    <td className="px-4 py-3 whitespace-nowrap">
                                        <Badge variant={getActionVariant(log.action)}>{log.action}</Badge>
                                    </td>
                                    <td className="px-4 py-3 whitespace-nowrap">
                                        <span className="font-bold text-gray-800">{log.resourceType}</span>
                                        <span className="text-gray-400 font-mono"> #{log.resourceId}</span>
                                    </td>
                                    <td className="px-4 py-3 whitespace-nowrap">
                                        <div className="font-semibold text-gray-900">
                                            {log.user?.name || (log.userId ? `User #${log.userId}` : 'System Worker')}
                                        </div>
                                        {log.user?.email && <div className="text-[11px] text-gray-400">{log.user.email}</div>}
                                    </td>
                                    <td className="px-4 py-3 space-y-1 max-w-md">
                                        <div className="text-gray-800 font-medium">{log.note || '-'}</div>
                                        {(log.oldData || log.newData) && (
                                            <div className="text-[10px] font-mono bg-gray-50 border border-gray-200 rounded p-1.5 text-gray-600 break-all">
                                                {log.oldData && <div>OLD: {log.oldData}</div>}
                                                {log.newData && <div className="text-emerald-700">NEW: {log.newData}</div>}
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
