'use client';

import { Suspense, useState, useEffect } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import { CheckCircle2, Clock, CreditCard, Lock, ShieldCheck, XCircle, AlertTriangle } from 'lucide-react';
import { toast } from 'sonner';
import { api } from '@/lib/api';
import { API_ENDPOINTS, SOCKET_EVENTS } from '@/constants';
import { useSocketEvent } from '@/hooks/useSocket';
import { formatCurrency, formatRemainingTime } from '@/lib/utils';
import { useAuth } from '@/contexts/AuthContext';
import { Button, Badge, PageSpinner } from '@/components/ui';
import type { Reservation, Order, OrderStatus, ReservationStatus } from '@/types';

const SIMULATE_MODES = [
    { value: 'SUCCESS', label: 'Thanh toán thành công (Chuẩn)', desc: 'Xác thực giao dịch hợp lệ → Chốt đơn thành công' },
    { value: 'FAILED', label: 'Giả lập Thanh toán thất bại', desc: 'Từ chối thẻ → Tự động hoàn kho ngay' },
    { value: 'TIMEOUT_ERROR', label: 'Giả lập Cổng thanh toán lỗi / Timeout', desc: 'Tạm ngắt kết nối cổng thanh toán, vẫn giữ đơn trong 10p' },
    { value: 'DUPLICATE_WEBHOOK', label: 'Giả lập Webhook gửi lặp 2 lần', desc: 'Kiểm tra chống trừ tiền / xử lý trùng lặp' },
];

function CountdownTimer({ deadline, onExpire }: { deadline: string; onExpire?: () => void }) {
    const [timeLeft, setTimeLeft] = useState(formatRemainingTime(deadline));

    useEffect(() => {
        const interval = setInterval(() => {
            const remaining = formatRemainingTime(deadline);
            setTimeLeft(remaining);
            if (remaining === 'Hết hạn' && onExpire) {
                onExpire();
                clearInterval(interval);
            }
        }, 1000);
        return () => clearInterval(interval);
    }, [deadline, onExpire]);

    const isExpiredNow = timeLeft === 'Hết hạn';
    return (
        <span className={`font-mono text-base font-extrabold ${isExpiredNow ? 'text-red-600' : 'text-[#d70018]'}`}>
            {timeLeft}
        </span>
    );
}

function OrderStatusBadge({ status }: { status: OrderStatus }) {
    const variants: Record<string, 'warning' | 'success' | 'danger' | 'default'> = {
        PENDING_PAYMENT: 'warning',
        PAID: 'success',
        CANCELLED: 'danger',
        FAILED: 'danger',
        EXPIRED: 'default',
    };
    const labels: Record<string, string> = {
        PENDING_PAYMENT: 'Chờ thanh toán',
        PAID: 'Đã thanh toán',
        CANCELLED: 'Đã hủy',
        FAILED: 'Thanh toán thất bại',
        EXPIRED: 'Hết hạn',
    };
    return <Badge variant={variants[status] || 'default'}>{labels[status] || status}</Badge>;
}

function CheckoutContent() {
    const router = useRouter();
    const searchParams = useSearchParams();
    const { isAuthenticated, isLoading: authLoading } = useAuth();
    const reservationId = searchParams.get('reservationId');

    const [reservation, setReservation] = useState<Reservation | null>(null);
    const [order, setOrder] = useState<Order | null>(null);
    const [simulateMode, setSimulateMode] = useState<string>('SUCCESS');
    const [isLoading, setIsLoading] = useState(true);
    const [isPaying, setIsPaying] = useState(false);
    const [isCancelling, setIsCancelling] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [notice, setNotice] = useState<string | null>(null);

    useEffect(() => {
        if (!authLoading && !isAuthenticated) {
            router.push('/login?redirect=/checkout');
        }
    }, [authLoading, isAuthenticated, router]);

    useEffect(() => {
        if (!reservationId || !isAuthenticated) return;
        api.get<Reservation>(API_ENDPOINTS.RESERVATION_DETAIL(Number(reservationId)))
            .then((res) => {
                setReservation(res.data);
                if (res.data.order) setOrder(res.data.order);
            })
            .catch((err: any) => {
                setError(err.response?.data?.message || 'Không thể tải thông tin đơn hàng/giữ chỗ');
            })
            .finally(() => setIsLoading(false));
    }, [reservationId, isAuthenticated]);

    // Unified single WebSocket subscription
    useSocketEvent<{ orderId: number }>(
        SOCKET_EVENTS.ORDER_PAID,
        (ev) => {
            if (order && ev.orderId === order.id) {
                setOrder((prev) => (prev ? { ...prev, status: 'PAID' as OrderStatus } : null));
            }
        },
        [order]
    );
    useSocketEvent<{ orderId: number }>(
        SOCKET_EVENTS.ORDER_EXPIRED,
        (ev) => {
            if (order && ev.orderId === order.id) {
                setOrder((prev) => (prev ? { ...prev, status: 'EXPIRED' as OrderStatus } : null));
            }
        },
        [order]
    );
    useSocketEvent<{ orderId: number }>(
        SOCKET_EVENTS.ORDER_CANCELLED,
        (ev) => {
            if (order && ev.orderId === order.id) {
                setOrder((prev) => (prev ? { ...prev, status: 'CANCELLED' as OrderStatus } : null));
            }
        },
        [order]
    );

    const handlePay = async () => {
        if (!order) return;
        setError(null);
        setNotice(null);
        setIsPaying(true);

        try {
            const response = await api.post(API_ENDPOINTS.PAY_ORDER(order.id), {
                paymentIdempotencyKey: `PAY-${self.crypto.randomUUID()}`,
                provider: 'MOCK_PAY',
                simulateMode,
            });
            setOrder(response.data);
            if (response.data.status === 'PAID') {
                toast.success(
                    response.data.duplicateReplayHandledSafely
                        ? 'Thanh toán thành công! Giao dịch gửi lặp lần 2 đã được chặn an toàn.'
                        : 'Thanh toán thành công!'
                );
            } else if (response.data.status === 'FAILED') {
                toast.error('Thanh toán thất bại — tồn kho đã được hoàn trả về hệ thống!');
            }
        } catch (err: any) {
            const msg = err.response?.data?.message || 'Thanh toán thất bại';
            if (err.response?.status === 503) {
                setNotice(msg);
            } else {
                setError(msg);
            }
        } finally {
            setIsPaying(false);
        }
    };

    const handleCancelOrder = async () => {
        if (!order) return;
        if (!window.confirm('Bạn muốn hủy đơn hàng đang chờ thanh toán này và hoàn trả tồn kho?')) return;
        setError(null);
        setIsCancelling(true);
        try {
            const res = await api.post<Order>(API_ENDPOINTS.CANCEL_ORDER(order.id));
            setOrder(res.data);
            setReservation((prev) => (prev ? { ...prev, status: 'CANCELLED' as ReservationStatus } : null));
            toast.success('Đã hủy đơn hàng và hoàn trả tồn kho ngay lập tức');
        } catch (err: any) {
            setError(err.response?.data?.message || 'Không thể hủy đơn hàng');
        } finally {
            setIsCancelling(false);
        }
    };

    if (authLoading || isLoading) return <PageSpinner />;

    if (!reservationId || !order) {
        return (
            <div className="max-w-2xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-gray-100 text-center py-12 space-y-4">
                    <p className="text-gray-500">{error || 'Không tìm thấy thông tin giữ hàng / đơn hàng'}</p>
                    <Button onClick={() => router.push('/')} className="bg-[#d70018] hover:bg-[#b30014] text-white">
                        Về trang chủ
                    </Button>
                </div>
            </div>
        );
    }

    const deadlineIso = order.paymentExpiresAt || reservation?.expiresAt || new Date(Date.now() + 10 * 60000).toISOString();
    const currentStep = order.status === 'PAID' ? 3 : 2;

    return (
        <div className="max-w-2xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
            <div>
                <h1 className="text-2xl font-extrabold text-gray-900">
                    Thanh toán đơn hàng <span className="font-mono text-[#d70018]">{order.orderCode || `#${order.id}`}</span>
                </h1>
                <p className="text-xs text-gray-500 mt-1">
                    Giữ hàng ưu tiên 10 phút · Đơn giá đã được chốt cố định · Thanh toán an toàn
                </p>
            </div>

            <div className="bg-white rounded-2xl border border-gray-100 p-4 grid grid-cols-3 gap-2 text-center text-xs font-bold">
                {[
                    { step: 1, label: '1. Giữ hàng (10p)', icon: Lock },
                    { step: 2, label: '2. Thanh toán', icon: CreditCard },
                    { step: 3, label: '3. Hoàn tất', icon: CheckCircle2 },
                ].map(({ step, label, icon: Icon }) => (
                    <div
                        key={step}
                        className={`flex items-center justify-center gap-1.5 py-2 px-2 rounded-xl ${
                            currentStep >= step ? 'bg-red-50 text-[#d70018] border border-red-200' : 'bg-gray-50 text-gray-400'
                        }`}
                    >
                        <Icon className="w-3.5 h-3.5 shrink-0" />
                        <span className="truncate">{label}</span>
                    </div>
                ))}
            </div>

            {error && (
                <div className="p-3.5 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm font-medium">
                    {error}
                </div>
            )}

            {notice && (
                <div className="p-4 bg-amber-50 border border-amber-300 text-amber-900 rounded-xl text-sm flex items-start gap-2.5">
                    <AlertTriangle className="w-5 h-5 text-amber-600 shrink-0 mt-0.5" />
                    <div>
                        <div className="font-extrabold">Cổng thanh toán đang tạm gián đoạn</div>
                        <p className="text-xs mt-1">{notice}</p>
                    </div>
                </div>
            )}

            {/* Order Items with Locked Prices */}
            <div className="bg-white rounded-2xl border border-gray-100 shadow-xs p-6 space-y-4">
                <div className="flex items-center justify-between border-b border-gray-100 pb-3">
                    <h2 className="text-base font-extrabold text-gray-900">Chi tiết đơn hàng đã chốt giá</h2>
                    <OrderStatusBadge status={order.status} />
                </div>

                {order.status === 'PENDING_PAYMENT' && (
                    <div className="flex items-center justify-between rounded-xl bg-amber-50 border border-amber-200 px-4 py-2.5 text-sm">
                        <span className="inline-flex items-center gap-1.5 font-semibold text-amber-800">
                            <Clock className="w-4 h-4 text-amber-600" />
                            Thời hạn giữ hàng còn lại:
                        </span>
                        <CountdownTimer
                            deadline={deadlineIso}
                            onExpire={() => setOrder((prev) => (prev ? { ...prev, status: 'EXPIRED' as OrderStatus } : null))}
                        />
                    </div>
                )}

                <div className="divide-y divide-gray-100 text-sm">
                    {(order.items || reservation?.items || []).map((item: any) => (
                        <div key={item.id} className="flex justify-between py-2.5 gap-3">
                            <div>
                                <div className="font-semibold text-gray-900">
                                    {item.productName || item.product?.name || `Sản phẩm #${item.productId}`}
                                </div>
                                <div className="text-xs text-gray-400">
                                    Đơn giá đã chốt: <strong className="text-[#d70018]">{formatCurrency(item.lockedUnitPrice ?? item.product?.price ?? 0)}</strong>
                                </div>
                            </div>
                            <span className="font-mono font-bold text-[#d70018]">x{item.quantity}</span>
                        </div>
                    ))}
                </div>

                <div className="pt-3 border-t border-gray-100 flex justify-between items-baseline">
                    <span className="font-bold text-gray-700">Tổng thanh toán:</span>
                    <span className="text-2xl font-extrabold text-[#d70018]">{formatCurrency(order.totalAmount)}</span>
                </div>
            </div>

            {/* Mock Payment Gateway Simulator */}
            {order.status === 'PENDING_PAYMENT' && (
                <div className="bg-white rounded-2xl border border-gray-100 shadow-sm p-6 space-y-4">
                    <h2 className="text-base font-extrabold text-gray-900">
                        Chọn phương thức / Chế độ thanh toán
                    </h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                        {SIMULATE_MODES.map((m) => (
                            <button
                                key={m.value}
                                type="button"
                                onClick={() => setSimulateMode(m.value)}
                                className={`text-left p-3 rounded-xl border transition-all cursor-pointer ${
                                    simulateMode === m.value
                                        ? 'border-[#d70018] bg-red-50/70 ring-1 ring-[#d70018]'
                                        : 'border-gray-200 hover:border-red-200'
                                }`}
                            >
                                <div className="text-xs font-extrabold text-gray-900">{m.label}</div>
                                <div className="text-[11px] text-gray-500 mt-0.5">{m.desc}</div>
                            </button>
                        ))}
                    </div>

                    <div className="flex flex-col sm:flex-row gap-3 pt-1">
                        <Button
                            className="flex-1 h-12 bg-gradient-to-r from-[#d70018] to-[#f03813] hover:from-[#b30014] hover:to-[#d70018] text-white font-extrabold rounded-xl shadow-md"
                            size="lg"
                            onClick={handlePay}
                            isLoading={isPaying}
                            disabled={isPaying || isCancelling}
                        >
                            <ShieldCheck className="w-4 h-4 mr-2" />
                            Thực hiện thanh toán
                        </Button>
                        <Button
                            variant="outline"
                            className="h-12 px-5 rounded-xl text-gray-600 hover:text-[#d70018] hover:border-red-200"
                            onClick={handleCancelOrder}
                            disabled={isPaying || isCancelling}
                        >
                            <XCircle className="w-4 h-4 mr-1.5" />
                            Hủy đơn &amp; Hoàn kho
                        </Button>
                    </div>
                </div>
            )}

            {order.status === 'PAID' && (
                <div className="text-center py-6 space-y-3 bg-emerald-50 rounded-2xl border border-emerald-200 p-6">
                    <CheckCircle2 className="w-12 h-12 text-emerald-600 mx-auto" />
                    <p className="text-emerald-700 font-extrabold text-lg">Thanh toán thành công!</p>
                    <p className="text-xs text-emerald-800">
                        Đơn hàng đã được xác nhận qua Webhook ký HMAC-SHA256 và tồn kho đã chuyển Đang giữ → Đã bán.
                    </p>
                    <div className="flex justify-center gap-3 pt-2">
                        <Button variant="outline" onClick={() => router.push('/reservations')}>Xem đơn hàng của tôi</Button>
                        <Button onClick={() => router.push('/')} className="bg-[#d70018] hover:bg-[#b30014] text-white">Tiếp tục săn sale</Button>
                    </div>
                </div>
            )}

            {(order.status === 'CANCELLED' || order.status === 'EXPIRED' || order.status === 'FAILED') && (
                <div className="bg-white rounded-2xl border border-gray-100 p-6 text-center space-y-3">
                    <p className="text-[#d70018] font-bold text-base">
                        {order.status === 'EXPIRED'
                            ? 'Đơn hàng đã hết thời hạn giữ hàng 10 phút'
                            : order.status === 'FAILED'
                                ? 'Thanh toán thất bại — Tồn kho đã được hoàn trả ngay lập tức'
                                : 'Đơn hàng đã được hủy'}
                    </p>
                    <Button onClick={() => router.push('/')} className="bg-[#d70018] hover:bg-[#b30014] text-white">
                        Quay lại săn Flash Sale
                    </Button>
                </div>
            )}
        </div>
    );
}

export default function CheckoutPage() {
    return (
        <Suspense fallback={<PageSpinner />}>
            <CheckoutContent />
        </Suspense>
    );
}
