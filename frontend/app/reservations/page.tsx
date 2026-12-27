'use client';

import { useState, useEffect, useCallback } from 'react';
import { useRouter } from 'next/navigation';
import { ClipboardList, Clock, ShoppingBag, XCircle } from 'lucide-react';
import { toast } from 'sonner';
import { api } from '@/lib/api';
import { API_ENDPOINTS, SOCKET_EVENTS } from '@/constants';
import { useSocketEvent } from '@/hooks/useSocket';
import { formatCurrency, formatRemainingTime } from '@/lib/utils';
import { useAuth } from '@/contexts/AuthContext';
import { Button, Badge, PageSpinner } from '@/components/ui';
import type { Reservation, OrderStatus, ReservationStatus } from '@/types';

function CountdownTimer({ deadline }: { deadline: string }) {
    const [timeLeft, setTimeLeft] = useState(formatRemainingTime(deadline));
    useEffect(() => {
        const interval = setInterval(() => setTimeLeft(formatRemainingTime(deadline)), 1000);
        return () => clearInterval(interval);
    }, [deadline]);
    return (
        <span className={`font-mono text-sm font-extrabold ${timeLeft === 'Hết hạn' ? 'text-red-600' : 'text-[#d70018]'}`}>
            {timeLeft}
        </span>
    );
}

function StatusBadge({ status }: { status: string }) {
    const variants: Record<string, 'warning' | 'success' | 'danger' | 'default'> = {
        ACTIVE: 'warning',
        PENDING_PAYMENT: 'warning',
        PAID: 'success',
        COMPLETED: 'success',
        CANCELLED: 'danger',
        FAILED: 'danger',
        EXPIRED: 'default',
    };
    const labels: Record<string, string> = {
        ACTIVE: 'Đang giữ chỗ',
        PENDING_PAYMENT: 'Chờ thanh toán',
        PAID: 'Đã thanh toán',
        COMPLETED: 'Hoàn tất',
        CANCELLED: 'Đã hủy',
        FAILED: 'Thanh toán thất bại',
        EXPIRED: 'Hết hạn',
    };
    return <Badge variant={variants[status] || 'default'}>{labels[status] || status}</Badge>;
}

export default function MyReservationsPage() {
    const router = useRouter();
    const { isAuthenticated, isLoading: authLoading } = useAuth();
    const [reservations, setReservations] = useState<Reservation[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [cancellingId, setCancellingId] = useState<number | null>(null);

    const fetchReservations = useCallback(async () => {
        try {
            const res = await api.get<Reservation[]>(API_ENDPOINTS.RESERVATIONS);
            setReservations(res.data);
        } catch (err) {
            console.error('Failed to fetch reservations', err);
        } finally {
            setIsLoading(false);
        }
    }, []);

    useEffect(() => {
        if (!authLoading && !isAuthenticated) {
            router.push('/login?redirect=/reservations');
        }
    }, [authLoading, isAuthenticated, router]);

    useEffect(() => {
        if (isAuthenticated && !authLoading) {
            fetchReservations();
        }
    }, [isAuthenticated, authLoading, fetchReservations]);

    // Unified single WebSocket events
    useSocketEvent(SOCKET_EVENTS.ORDER_PAID, () => fetchReservations(), [fetchReservations]);
    useSocketEvent(SOCKET_EVENTS.ORDER_EXPIRED, () => fetchReservations(), [fetchReservations]);
    useSocketEvent(SOCKET_EVENTS.ORDER_CANCELLED, () => fetchReservations(), [fetchReservations]);
    useSocketEvent(SOCKET_EVENTS.RESERVATION_EXPIRED, () => fetchReservations(), [fetchReservations]);

    const handleCancelOrder = async (orderId: number) => {
        if (!window.confirm(`Hủy đơn hàng #${orderId} và hoàn trả tồn kho ngay lập tức?`)) return;
        setCancellingId(orderId);
        try {
            await api.post(API_ENDPOINTS.CANCEL_ORDER(orderId));
            toast.success(`Đã hủy đơn hàng #${orderId} và hoàn trả tồn kho`);
            fetchReservations();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể hủy đơn hàng');
        } finally {
            setCancellingId(null);
        }
    };

    if (authLoading || isLoading) return <PageSpinner />;

    return (
        <div className="max-w-4xl mx-auto px-4 py-8 space-y-6">
            <div className="flex justify-between items-center">
                <div className="flex items-center gap-2.5">
                    <div className="w-10 h-10 rounded-xl bg-red-50 text-[#d70018] flex items-center justify-center">
                        <ClipboardList className="w-5 h-5" />
                    </div>
                    <div>
                        <h1 className="text-2xl font-extrabold text-gray-900">Đơn hàng &amp; Giữ chỗ của tôi</h1>
                        <p className="text-xs text-gray-500">Cập nhật trạng thái realtime qua WebSocket · Hoàn kho tự động ≤ 30s</p>
                    </div>
                </div>
                <Button variant="outline" onClick={() => router.push('/')}>Tiếp tục mua sắm</Button>
            </div>

            {reservations.length === 0 ? (
                <div className="text-center py-14 bg-white rounded-2xl border border-gray-100 space-y-4">
                    <ShoppingBag className="w-10 h-10 text-gray-300 mx-auto" />
                    <p className="text-gray-500">Bạn chưa có phiên giữ chỗ hoặc đơn hàng nào.</p>
                    <Button onClick={() => router.push('/')} className="bg-[#d70018] hover:bg-[#b30014] text-white">
                        Săn Flash Sale ngay
                    </Button>
                </div>
            ) : (
                <div className="space-y-4">
                    {reservations.map((res) => {
                        const order = res.order;
                        const status = order?.status || res.status;
                        const isPending = order?.status === ('PENDING_PAYMENT' as OrderStatus);
                        const deadline = order?.paymentExpiresAt || res.expiresAt;

                        return (
                            <div
                                key={res.id}
                                className={`bg-white rounded-2xl p-5 border transition-all hover:shadow-md ${
                                    isPending ? 'border-red-200 shadow-sm' : 'border-gray-100'
                                }`}
                            >
                                <div className="flex flex-col md:flex-row justify-between gap-6">
                                    <div className="flex-1 space-y-3">
                                        <div className="flex items-center gap-3 flex-wrap">
                                            <span className="font-extrabold text-base text-gray-900 font-mono">
                                                {order?.orderCode || `Yêu cầu #${res.id}`}
                                            </span>
                                            <StatusBadge status={status} />
                                        </div>

                                        <p className="text-xs text-gray-500">
                                            Thời gian tạo: {new Date(res.createdAt).toLocaleString('vi-VN')}
                                        </p>

                                        <div className="bg-gray-50 rounded-xl p-3 space-y-1.5">
                                            {res.items?.map((item, idx) => (
                                                <div key={idx} className="flex justify-between text-sm">
                                                    <span className="font-semibold text-gray-800">
                                                        {item.product?.name || `Sản phẩm #${item.productId}`}
                                                    </span>
                                                    <span className="font-mono font-bold text-[#d70018]">x{item.quantity}</span>
                                                </div>
                                            ))}
                                        </div>
                                    </div>

                                    <div className="flex flex-col items-end justify-center gap-2.5 min-w-[210px]">
                                        {isPending && order && (
                                            <>
                                                <div className="text-xs text-[#d70018] flex items-center gap-1.5 bg-red-50 border border-red-200 px-2.5 py-1 rounded-lg">
                                                    <Clock className="w-3.5 h-3.5" />
                                                    <span>Giữ hàng:</span>
                                                    <CountdownTimer deadline={deadline} />
                                                </div>
                                                <Button
                                                    className="w-full bg-[#d70018] hover:bg-[#b30014] text-white font-bold"
                                                    onClick={() => router.push(`/checkout?reservationId=${res.id}`)}
                                                >
                                                    Thanh toán ngay
                                                </Button>
                                                <button
                                                    type="button"
                                                    disabled={cancellingId === order.id}
                                                    onClick={() => handleCancelOrder(order.id)}
                                                    className="w-full inline-flex items-center justify-center gap-1 py-1.5 rounded-lg border border-gray-200 hover:border-red-200 hover:bg-red-50 text-xs font-semibold text-gray-600 hover:text-[#d70018] cursor-pointer"
                                                >
                                                    <XCircle className="w-3.5 h-3.5" />
                                                    Hủy đơn &amp; Hoàn kho
                                                </button>
                                                <p className="text-sm text-[#d70018] font-extrabold">
                                                    {formatCurrency(order.totalAmount)}
                                                </p>
                                            </>
                                        )}

                                        {order && order.status === 'PAID' && (
                                            <>
                                                <p className="text-sm text-emerald-700 font-extrabold">
                                                    {formatCurrency(order.totalAmount)}
                                                </p>
                                                <Button
                                                    variant="outline"
                                                    className="w-full"
                                                    onClick={() => router.push(`/checkout?reservationId=${res.id}`)}
                                                >
                                                    Xem chi tiết đơn
                                                </Button>
                                            </>
                                        )}

                                        {!isPending && order?.status !== 'PAID' && (
                                            <span className="text-xs text-gray-400 italic">
                                                {status === 'FAILED'
                                                    ? 'Thanh toán thất bại (đã hoàn kho)'
                                                    : status === 'CANCELLED'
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
