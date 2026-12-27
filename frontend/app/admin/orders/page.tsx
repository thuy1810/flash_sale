'use client';

import { useState, useEffect, useCallback } from 'react';
import { toast } from 'sonner';
import { RefreshCw, XCircle, RotateCcw, Search } from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS, SOCKET_EVENTS } from '@/constants';
import { formatCurrency, formatDateTime } from '@/lib/utils';
import { useSocketEvent } from '@/hooks/useSocket';
import { useAuth } from '@/contexts/AuthContext';
import { Badge, PageSpinner, Button } from '@/components/ui';
import type { Order, OrderStatus } from '@/types';

const ORDER_STATUSES = [
    { value: 'ALL', label: 'Tất cả' },
    { value: 'PENDING_PAYMENT', label: 'Chờ thanh toán' },
    { value: 'PAID', label: 'Đã thanh toán' },
    { value: 'FAILED', label: 'Thanh toán lỗi' },
    { value: 'EXPIRED', label: 'Hết hạn' },
    { value: 'CANCELLED', label: 'Đã hủy' },
] as const;

const STATUS_LABELS: Record<string, string> = {
    PENDING_PAYMENT: 'Chờ thanh toán',
    PAID: 'Đã thanh toán',
    FAILED: 'Thanh toán lỗi',
    CANCELLED: 'Đã hủy',
    EXPIRED: 'Hết hạn',
};

function OrderStatusBadge({ status }: { status: OrderStatus }) {
    const variants: Record<string, 'warning' | 'success' | 'danger' | 'default'> = {
        PENDING_PAYMENT: 'warning',
        PAID: 'success',
        FAILED: 'danger',
        CANCELLED: 'danger',
        EXPIRED: 'default',
    };

    return <Badge variant={variants[status] || 'default'}>{STATUS_LABELS[status] || status}</Badge>;
}

export default function AdminOrdersPage() {
    const { user } = useAuth();
    const canOperate = user?.role === 'ADMIN' || user?.role === 'OPERATIONS';
    const [orders, setOrders] = useState<Order[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [statusFilter, setStatusFilter] = useState<OrderStatus | 'ALL'>('ALL');
    const [search, setSearch] = useState('');
    const [cancellingId, setCancellingId] = useState<number | null>(null);
    const [sweeping, setSweeping] = useState(false);

    const fetchOrders = useCallback(async () => {
        try {
            const endpoint =
                statusFilter === 'ALL'
                    ? API_ENDPOINTS.ADMIN_ORDERS
                    : `${API_ENDPOINTS.ADMIN_ORDERS}?status=${statusFilter}`;
            const response = await api.get<Order[]>(endpoint);
            setOrders(response.data);
            setError(null);
        } catch (err: any) {
            setError(err.response?.data?.message || 'Không thể tải danh sách đơn hàng');
        } finally {
            setIsLoading(false);
        }
    }, [statusFilter]);

    useEffect(() => {
        fetchOrders();
    }, [fetchOrders]);

    useSocketEvent(SOCKET_EVENTS.ORDER_CREATED, () => fetchOrders(), [fetchOrders]);
    useSocketEvent(SOCKET_EVENTS.ORDER_PAID, () => fetchOrders(), [fetchOrders]);
    useSocketEvent(SOCKET_EVENTS.ORDER_EXPIRED, () => fetchOrders(), [fetchOrders]);
    useSocketEvent(SOCKET_EVENTS.ORDER_CANCELLED, () => fetchOrders(), [fetchOrders]);

    const handleCancelOrder = async (orderId: number) => {
        if (!window.confirm(`Hủy đơn hàng #${orderId} và hoàn trả tồn kho ngay lập tức?`)) return;
        setCancellingId(orderId);
        try {
            await api.post(API_ENDPOINTS.CANCEL_ORDER(orderId));
            toast.success(`Đã hủy đơn hàng #${orderId} và hoàn trả tồn kho`);
            fetchOrders();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể hủy đơn hàng');
        } finally {
            setCancellingId(null);
        }
    };

    const handleSweepExpired = async () => {
        setSweeping(true);
        try {
            const res = await api.post(API_ENDPOINTS.ADMIN_SWEEP_EXPIRED);
            toast.success(res.data?.message || 'Đã quét đơn hàng quá hạn');
            fetchOrders();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể thu hồi đơn quá hạn');
        } finally {
            setSweeping(false);
        }
    };

    const filteredOrders = orders.filter((o) => {
        if (!search.trim()) return true;
        const q = search.toLowerCase();
        return (
            String(o.id).includes(q) ||
            (o.orderCode || '').toLowerCase().includes(q) ||
            (o.user?.name || '').toLowerCase().includes(q) ||
            (o.user?.email || '').toLowerCase().includes(q)
        );
    });

    if (isLoading) return <PageSpinner />;

    if (error) {
        return (
            <div className="text-center py-8 space-y-3">
                <p className="text-[#d70018] font-semibold">{error}</p>
                <Button onClick={fetchOrders} variant="outline">Thử lại</Button>
            </div>
        );
    }

    return (
        <div className="space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        Quản lý Đơn hàng <span className="text-[#d70018]">({orders.length})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Theo dõi &amp; xử lý trạng thái thanh toán theo thời gian thực
                    </p>
                </div>
                <div className="flex flex-wrap gap-2 self-start">
                    {canOperate && (
                        <Button
                            size="sm"
                            onClick={handleSweepExpired}
                            disabled={sweeping}
                            className="bg-[#d70018] hover:bg-[#b30014] text-white gap-1.5"
                        >
                            <RotateCcw className="w-3.5 h-3.5" />
                            Thu hồi đơn quá hạn
                        </Button>
                    )}
                    <Button variant="outline" size="sm" onClick={fetchOrders} className="gap-1.5">
                        <RefreshCw className="w-3.5 h-3.5" />
                        Làm mới
                    </Button>
                </div>
            </div>

            {/* Search & Filter Pills */}
            <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="relative flex-1 min-w-[220px] max-w-sm">
                    <Search className="w-4 h-4 text-gray-400 absolute left-3 top-1/2 -translate-y-1/2" />
                    <input
                        type="text"
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                        placeholder="Tìm mã đơn, tên hoặc email khách hàng..."
                        className="w-full h-9 pl-9 pr-3 rounded-xl border border-gray-200 text-sm focus:outline-none focus:ring-2 focus:ring-red-200 focus:border-[#d70018]"
                    />
                </div>
                <div className="flex flex-wrap gap-2">
                    {ORDER_STATUSES.map((st) => (
                        <button
                            key={st.value}
                            type="button"
                            onClick={() => setStatusFilter(st.value as OrderStatus | 'ALL')}
                            className={`px-3.5 py-1.5 rounded-full text-xs font-bold transition-colors cursor-pointer ${
                                statusFilter === st.value
                                    ? 'bg-[#d70018] text-white shadow-xs'
                                    : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                            }`}
                        >
                            {st.label}
                        </button>
                    ))}
                </div>
            </div>

            {filteredOrders.length === 0 ? (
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
                            {filteredOrders.map((order) => (
                                <tr key={order.id} className="hover:bg-red-50/20 transition-colors">
                                    <td className="px-4 py-3 font-extrabold text-gray-900 font-mono">
                                        <div>{order.orderCode || `#${order.id}`}</div>
                                        {order.items && order.items.length > 0 && (
                                            <div className="text-[11px] font-sans font-normal text-gray-500 mt-0.5 line-clamp-1">
                                                {order.items.map((it: any) => `${it.productName || `SP #${it.productId}`} x${it.quantity}`).join(', ')}
                                            </div>
                                        )}
                                    </td>
                                    <td className="px-4 py-3">
                                        <div className="font-semibold text-gray-900">
                                            {order.user?.name || `User #${order.userId}`}
                                        </div>
                                        {order.user?.email && (
                                            <div className="text-xs text-gray-400">{order.user.email}</div>
                                        )}
                                    </td>
                                    <td className="px-4 py-3 font-extrabold text-[#d70018] whitespace-nowrap">
                                        {formatCurrency(order.totalAmount)}
                                    </td>
                                    <td className="px-4 py-3">
                                        <OrderStatusBadge status={order.status} />
                                    </td>
                                    <td className="px-4 py-3 text-xs text-gray-500 whitespace-nowrap">
                                        {formatDateTime(order.createdAt)}
                                    </td>
                                    <td className="px-4 py-3 text-right">
                                        {canOperate && order.status === 'PENDING_PAYMENT' ? (
                                            <button
                                                type="button"
                                                disabled={cancellingId === order.id}
                                                onClick={() => handleCancelOrder(order.id)}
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
