'use client';

import { useState, useEffect, useCallback } from 'react';
import { toast } from 'sonner';
import { RefreshCw, XCircle, RotateCcw } from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS, SOCKET_EVENTS } from '@/constants';
import { formatDateTime } from '@/lib/utils';
import { useSocketEvent } from '@/hooks/useSocket';
import { Badge, PageSpinner, Button } from '@/components/ui';
import type { Reservation, ReservationStatus } from '@/types';

const RESERVATION_STATUSES = [
    { value: 'ALL', label: 'Tất cả' },
    { value: 'ACTIVE', label: 'Đang giữ chỗ' },
    { value: 'COMPLETED', label: 'Đã tạo đơn' },
    { value: 'EXPIRED', label: 'Hết hạn' },
    { value: 'CANCELLED', label: 'Đã hủy' },
] as const;

const STATUS_LABELS: Record<ReservationStatus, string> = {
    ACTIVE: 'Đang giữ chỗ',
    COMPLETED: 'Đã tạo đơn',
    CANCELLED: 'Đã hủy',
    EXPIRED: 'Hết hạn',
};

function ReservationStatusBadge({ status }: { status: ReservationStatus }) {
    const variants: Record<ReservationStatus, 'warning' | 'success' | 'danger' | 'default'> = {
        ACTIVE: 'warning',
        COMPLETED: 'success',
        CANCELLED: 'danger',
        EXPIRED: 'default',
    };

    return <Badge variant={variants[status]}>{STATUS_LABELS[status] || status}</Badge>;
}

export default function AdminReservationsPage() {
    const [reservations, setReservations] = useState<Reservation[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [statusFilter, setStatusFilter] = useState<ReservationStatus | 'ALL'>('ALL');
    const [cancellingId, setCancellingId] = useState<number | null>(null);
    const [sweeping, setSweeping] = useState(false);

    const fetchReservations = useCallback(async () => {
        try {
            const endpoint =
                statusFilter === 'ALL'
                    ? API_ENDPOINTS.ADMIN_RESERVATIONS
                    : `${API_ENDPOINTS.ADMIN_RESERVATIONS}?status=${statusFilter}`;
            const response = await api.get<Reservation[]>(endpoint);
            setReservations(response.data);
            setError(null);
        } catch (err: any) {
            setError(err.response?.data?.message || 'Không thể tải danh sách giữ chỗ');
        } finally {
            setIsLoading(false);
        }
    }, [statusFilter]);

    useEffect(() => {
        fetchReservations();
    }, [fetchReservations]);

    useSocketEvent(SOCKET_EVENTS.RESERVATION_CREATED, () => fetchReservations(), [fetchReservations]);
    useSocketEvent(SOCKET_EVENTS.RESERVATION_EXPIRED, () => fetchReservations(), [fetchReservations]);
    useSocketEvent(SOCKET_EVENTS.RESERVATION_RELEASED, () => fetchReservations(), [fetchReservations]);

    const handleCancel = async (reservationId: number) => {
        if (!window.confirm(`Hủy phiên giữ chỗ #${reservationId} và nhả tồn kho ngay lập tức?`)) return;
        setCancellingId(reservationId);
        try {
            await api.post(API_ENDPOINTS.CANCEL_RESERVATION(reservationId));
            toast.success(`Đã hủy giữ chỗ #${reservationId} và hoàn trả tồn kho`);
            fetchReservations();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể hủy giữ chỗ');
        } finally {
            setCancellingId(null);
        }
    };

    const handleSweepExpired = async () => {
        setSweeping(true);
        try {
            const res = await api.post(API_ENDPOINTS.ADMIN_SWEEP_EXPIRED);
            toast.success(res.data?.message || 'Đã quét phiên giữ chỗ quá hạn');
            fetchReservations();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể thu hồi phiên quá hạn');
        } finally {
            setSweeping(false);
        }
    };

    if (isLoading) return <PageSpinner />;

    if (error) {
        return (
            <div className="text-center py-8 space-y-3">
                <p className="text-[#d70018] font-semibold">{error}</p>
                <Button onClick={fetchReservations} variant="outline">Thử lại</Button>
            </div>
        );
    }

    return (
        <div className="space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        Phiên giữ chỗ (TTL) <span className="text-[#d70018]">({reservations.length})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Giám sát các suất tồn kho đang được khách khóa tạm thời trong 10 phút
                    </p>
                </div>
                <div className="flex flex-wrap gap-2 self-start">
                    <Button
                        size="sm"
                        onClick={handleSweepExpired}
                        disabled={sweeping}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white gap-1.5"
                    >
                        <RotateCcw className="w-3.5 h-3.5" />
                        Quét &amp; Thu hồi quá hạn ngay
                    </Button>
                    <Button variant="outline" size="sm" onClick={fetchReservations} className="gap-1.5">
                        <RefreshCw className="w-3.5 h-3.5" />
                        Làm mới
                    </Button>
                </div>
            </div>

            {/* Live Hold KPI Summary */}
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                <div className="rounded-xl bg-amber-50 border border-amber-200 p-3.5">
                    <div className="text-amber-800 font-bold uppercase">Đang giữ chỗ</div>
                    <div className="text-xl font-extrabold font-mono text-amber-900 mt-1">
                        {reservations.filter((r) => r.status === 'ACTIVE').length}
                    </div>
                </div>
                <div className="rounded-xl bg-red-50 border border-red-200 p-3.5">
                    <div className="text-[#d70018] font-bold uppercase">Tổng suất đang khóa</div>
                    <div className="text-xl font-extrabold font-mono text-[#d70018] mt-1">
                        {reservations
                            .filter((r) => r.status === 'ACTIVE')
                            .reduce((sum, r) => sum + (r.items?.reduce((s, i) => s + i.quantity, 0) || 0), 0)}
                    </div>
                </div>
                <div className="rounded-xl bg-emerald-50 border border-emerald-200 p-3.5">
                    <div className="text-emerald-800 font-bold uppercase">Đã thanh toán</div>
                    <div className="text-xl font-extrabold font-mono text-emerald-800 mt-1">
                        {reservations.filter((r) => r.status === 'COMPLETED').length}
                    </div>
                </div>
                <div className="rounded-xl bg-gray-50 border border-gray-200 p-3.5">
                    <div className="text-gray-600 font-bold uppercase">Hết hạn / Đã hủy</div>
                    <div className="text-xl font-extrabold font-mono text-gray-800 mt-1">
                        {reservations.filter((r) => r.status === 'EXPIRED' || r.status === 'CANCELLED').length}
                    </div>
                </div>
            </div>

            <div className="flex flex-wrap gap-2">
                {RESERVATION_STATUSES.map((st) => (
                    <button
                        key={st.value}
                        type="button"
                        onClick={() => setStatusFilter(st.value as ReservationStatus | 'ALL')}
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

            {reservations.length === 0 ? (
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
                            {reservations.map((reservation) => (
                                <tr key={reservation.id} className="hover:bg-red-50/20 transition-colors">
                                    <td className="px-4 py-3 font-extrabold text-gray-900 font-mono">
                                        #{reservation.id}
                                    </td>
                                    <td className="px-4 py-3">
                                        <div className="font-semibold text-gray-900">
                                            {reservation.user?.name || `User #${reservation.userId}`}
                                        </div>
                                        {reservation.user?.email && (
                                            <div className="text-xs text-gray-400">{reservation.user.email}</div>
                                        )}
                                    </td>
                                    <td className="px-4 py-3">
                                        <div className="flex flex-col gap-1">
                                            {reservation.items?.map((item) => (
                                                <div key={item.id} className="text-xs">
                                                    <span className="font-semibold text-gray-800">
                                                        {item.product?.name || `Sản phẩm #${item.productId}`}
                                                    </span>
                                                    <span className="text-[#d70018] font-mono font-bold ml-1.5">
                                                        x{item.quantity}
                                                    </span>
                                                </div>
                                            )) || 'Không có sản phẩm'}
                                        </div>
                                    </td>
                                    <td className="px-4 py-3">
                                        <ReservationStatusBadge status={reservation.status} />
                                    </td>
                                    <td className="px-4 py-3 text-xs text-gray-500 whitespace-nowrap">
                                        {formatDateTime(reservation.expiresAt)}
                                    </td>
                                    <td className="px-4 py-3 text-right">
                                        {reservation.status === 'ACTIVE' ? (
                                            <button
                                                type="button"
                                                disabled={cancellingId === reservation.id}
                                                onClick={() => handleCancel(reservation.id)}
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
