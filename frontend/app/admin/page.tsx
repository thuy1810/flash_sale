'use client';

import { useState, useEffect, useCallback } from 'react';
import Link from 'next/link';
import { toast } from 'sonner';
import {
    Banknote,
    Package,
    Clock,
    AlertTriangle,
    Users,
    ArrowRight,
    RefreshCw,
    TrendingUp,
    Lock,
    Activity,
    Cpu,
    ShieldAlert,
    Flame,
    BarChart3,
} from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS, SOCKET_EVENTS } from '@/constants';
import { formatCurrency } from '@/lib/utils';
import { useSocketEvent } from '@/hooks/useSocket';
import { useAuth } from '@/contexts/AuthContext';
import { Button, PageSpinner } from '@/components/ui';
import type { AdminDashboardSummary } from '@/types';

export default function AdminDashboardPage() {
    const { user } = useAuth();
    const [summary, setSummary] = useState<AdminDashboardSummary | null>(null);
    const [monitoring, setMonitoring] = useState<any>(null);
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [isRunningOp, setIsRunningOp] = useState(false);

    const isAdmin = user?.role === 'ADMIN';
    const isOps = user?.role === 'OPERATIONS';
    const isOpsOrAdmin = isAdmin || isOps;

    const fetchAll = useCallback(async () => {
        try {
            const [sumRes, monRes] = await Promise.all([
                api.get<AdminDashboardSummary>(API_ENDPOINTS.ADMIN_DASHBOARD),
                api.get(API_ENDPOINTS.ADMIN_MONITORING),
            ]);
            setSummary(sumRes.data);
            setMonitoring(monRes.data);
            setError(null);
        } catch (err: any) {
            setError(err.response?.data?.message || 'Không thể tải dữ liệu tổng quan');
        } finally {
            setIsLoading(false);
        }
    }, []);

    useEffect(() => {
        fetchAll();
    }, [fetchAll]);

    useSocketEvent(SOCKET_EVENTS.STOCK_UPDATED, () => fetchAll(), [fetchAll]);
    useSocketEvent(SOCKET_EVENTS.ORDER_CREATED, () => fetchAll(), [fetchAll]);
    useSocketEvent(SOCKET_EVENTS.ORDER_PAID, () => fetchAll(), [fetchAll]);
    useSocketEvent(SOCKET_EVENTS.ORDER_CANCELLED, () => fetchAll(), [fetchAll]);

    const toggleOutage = async () => {
        const currentOutage = Boolean(summary?.paymentCircuitBreaker?.forceGatewayOutage);
        try {
            await api.post(API_ENDPOINTS.PAYMENT_MOCK_CONFIG, { forceGatewayOutage: !currentOutage });
            toast.success(!currentOutage
                ? 'Đã bật chế độ tạm ngắt cổng thanh toán giả lập'
                : 'Đã khôi phục cổng thanh toán giả lập bình thường');
            fetchAll();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể đổi cấu hình cổng thanh toán');
        }
    };

    const setGatewayDelay = async (delayMs: number) => {
        try {
            await api.post(API_ENDPOINTS.PAYMENT_MOCK_CONFIG, { artificialDelayMs: delayMs });
            toast.success(delayMs === 0 ? 'Đã đặt độ trễ cổng thanh toán về 0ms (bình thường)' : `Đã giả lập độ trễ cổng thanh toán ${delayMs}ms`);
            fetchAll();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể cập nhật độ trễ');
        }
    };

    const handleSweepExpired = async () => {
        setIsRunningOp(true);
        try {
            const res = await api.post(API_ENDPOINTS.ADMIN_SWEEP_EXPIRED);
            toast.success(res.data?.message || 'Đã hoàn tất quét đơn quá hạn');
            fetchAll();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể quét đơn quá hạn');
        } finally {
            setIsRunningOp(false);
        }
    };

    const handleQuickReconcile = async () => {
        setIsRunningOp(true);
        try {
            const res = await api.get(API_ENDPOINTS.REPORTING_RECONCILE);
            if (res.data?.healthy) {
                toast.success(`Đối soát thành công ${res.data.totalInventoriesChecked} kho — Sai lệch = 0`);
            } else {
                toast.error(`Phát hiện ${res.data?.invariantDiscrepancies} sai lệch tồn kho!`);
            }
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể chạy đối soát');
        } finally {
            setIsRunningOp(false);
        }
    };

    if (isLoading) return <PageSpinner />;

    if (error || !summary) {
        return (
            <div className="text-center py-10 space-y-3">
                <p className="text-[#d70018] font-semibold">{error || 'Không có dữ liệu'}</p>
                <Button onClick={fetchAll} className="bg-[#d70018] hover:bg-[#b30014] text-white">Thử lại</Button>
            </div>
        );
    }

    const cb = summary.paymentCircuitBreaker;
    const cache = summary.cache || monitoring?.cache;
    const outbox = monitoring?.outbox;

    return (
        <div className="space-y-6">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        {isOps
                            ? 'Trung tâm Vận hành Kho & Xử lý Đơn hàng'
                            : isAdmin
                                ? 'Bảng điều khiển Quản trị viên Hệ thống'
                                : 'Tổng quan Hoạt động Flash Sale'}
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        {isOps
                            ? 'Tập trung điều phối tồn kho thực tế, xử lý đơn chờ thanh toán, nhả giữ chỗ 10 phút và đối soát sai lệch'
                            : isAdmin
                                ? 'Quản trị toàn hệ thống: phân quyền 5 vai trò, chính sách giá sàn, kiểm toán bảo mật và giám sát hạ tầng'
                                : 'Theo dõi doanh thu, tồn kho và tiến độ các chiến dịch Flash Sale theo thời gian thực'}
                    </p>
                </div>
                <Button variant="outline" size="sm" onClick={fetchAll} className="gap-1.5 self-start">
                    <RefreshCw className="w-3.5 h-3.5" />
                    Làm mới
                </Button>
            </div>

            {/* 4 KPI Cards — tailored specifically for OPERATIONS vs ADMIN/MERCHANDISER */}
            {isOps ? (
                <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
                    <div className="rounded-2xl bg-gradient-to-br from-sky-700 to-teal-600 text-white p-5 shadow-md space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-white/85">Tồn kho khả dụng</span>
                            <Package className="w-5 h-5 text-sky-200" />
                        </div>
                        <div className="text-2xl font-extrabold font-mono">{summary.totalAvailableStock} suất</div>
                        <div className="text-xs text-white/90">
                            Đã bán: {summary.totalSoldStock} · Tổng {summary.totalProducts} mã SP
                        </div>
                    </div>

                    <div className="rounded-2xl bg-amber-50 border border-amber-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-amber-800">Đang giữ chỗ (TTL 10p)</span>
                            <Lock className="w-5 h-5 text-amber-600" />
                        </div>
                        <div className="text-2xl font-extrabold text-amber-900 font-mono">
                            {summary.totalReservedStock} suất
                        </div>
                        <div className="text-xs text-amber-900">
                            {summary.activeReservationsCount} phiên đang khóa · Hoàn kho tự động ≤ 30s
                        </div>
                    </div>

                    <div className="rounded-2xl bg-red-50 border border-red-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-[#d70018]">Cảnh báo nhập kho</span>
                            <AlertTriangle className="w-5 h-5 text-[#d70018]" />
                        </div>
                        <div className="text-2xl font-extrabold text-[#d70018] font-mono">
                            {summary.lowStockCount} sắp hết · {summary.outOfStockCount} hết
                        </div>
                        <div className="text-xs text-red-900">Cần ưu tiên bổ sung tồn kho Realtime</div>
                    </div>

                    <div className="rounded-2xl bg-emerald-50 border border-emerald-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-emerald-800">Đơn chờ xử lý</span>
                            <Clock className="w-5 h-5 text-emerald-600" />
                        </div>
                        <div className="text-2xl font-extrabold text-emerald-900 font-mono">
                            {summary.pendingOrdersCount} đơn chờ
                        </div>
                        <div className="text-xs text-emerald-900">
                            {summary.paidOrdersCount} đã thanh toán / {summary.totalOrders} tổng đơn
                        </div>
                    </div>
                </div>
            ) : (
                <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
                    <div className="rounded-2xl bg-gradient-to-br from-[#d70018] to-[#ff5e00] text-white p-5 shadow-md space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-white/85">Doanh thu đã thu</span>
                            <Banknote className="w-5 h-5 text-amber-300" />
                        </div>
                        <div className="text-2xl font-extrabold">{formatCurrency(summary.totalRevenue)}</div>
                        <div className="text-xs text-white/90">
                            {summary.paidOrdersCount} đơn PAID / {summary.totalOrders} tổng đơn
                        </div>
                    </div>

                    <div className="rounded-2xl bg-amber-50 border border-amber-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-amber-800">Đang xử lý</span>
                            <Clock className="w-5 h-5 text-amber-600" />
                        </div>
                        <div className="text-2xl font-extrabold text-gray-900 font-mono">
                            {summary.pendingOrdersCount} đơn · {summary.activeReservationsCount} lượt giữ
                        </div>
                        <div className="text-xs text-amber-900">Tự động thu hồi sau 10p (≤ 30s)</div>
                    </div>

                    <div className="rounded-2xl bg-emerald-50 border border-emerald-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-emerald-800">Tồn kho chiến dịch</span>
                            <Package className="w-5 h-5 text-emerald-600" />
                        </div>
                        <div className="text-2xl font-extrabold text-emerald-700 font-mono">
                            {summary.totalAvailableStock}
                        </div>
                        <div className="text-xs text-emerald-900 flex items-center gap-2">
                            <span className="inline-flex items-center gap-0.5"><Lock className="w-3 h-3" /> Giữ: {summary.totalReservedStock}</span>
                            <span>·</span>
                            <span className="inline-flex items-center gap-0.5"><TrendingUp className="w-3 h-3" /> Bán: {summary.totalSoldStock}</span>
                        </div>
                    </div>

                    <div className="rounded-2xl bg-gray-50 border border-gray-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-gray-600">Sản phẩm &amp; User</span>
                            <Users className="w-5 h-5 text-[#d70018]" />
                        </div>
                        <div className="text-2xl font-extrabold text-gray-900 font-mono">
                            {summary.totalProducts} SP · {summary.totalUsers} User
                        </div>
                        <div className="text-xs text-gray-600 flex items-center gap-1.5">
                            <AlertTriangle className="w-3.5 h-3.5 text-amber-500" />
                            <span>{summary.lowStockCount} sắp hết · {summary.outOfStockCount} hết hàng</span>
                        </div>
                    </div>
                </div>
            )}

            {/* Architecture Telemetry Panel (Cache, Outbox/DLQ, Circuit Breaker, Anti-Bot) */}
            <div className="rounded-2xl border border-gray-200 bg-gray-50/70 p-5 space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                    <h2 className="text-sm font-extrabold uppercase tracking-wider text-gray-800 flex items-center gap-2">
                        <Activity className="w-4 h-4 text-[#d70018]" />
                        Giám sát Hiệu năng &amp; Điều hành Vận hành
                    </h2>
                    {isOpsOrAdmin && (
                        <div className="flex flex-wrap items-center gap-2">
                            <Button
                                size="sm"
                                variant="outline"
                                disabled={isRunningOp}
                                onClick={handleSweepExpired}
                            >
                                Thu hồi đơn quá hạn ngay
                            </Button>
                            <Button
                                size="sm"
                                variant="outline"
                                disabled={isRunningOp}
                                onClick={handleQuickReconcile}
                            >
                                Chạy Đối soát Kho ngay
                            </Button>
                            <Button
                                size="sm"
                                variant={cb?.forceGatewayOutage ? 'default' : 'outline'}
                                onClick={toggleOutage}
                                className={cb?.forceGatewayOutage ? 'bg-[#d70018] text-white' : ''}
                            >
                                {cb?.forceGatewayOutage ? 'Khôi phục Cổng thanh toán' : 'Giả lập Ngắt Cổng Thanh toán'}
                            </Button>
                        </div>
                    )}
                </div>

                {isOpsOrAdmin && (
                    <div className="flex flex-wrap items-center gap-2 text-xs bg-white rounded-xl border border-gray-200 px-3.5 py-2.5">
                        <span className="font-bold text-gray-700">Độ trễ cổng thanh toán giả lập:</span>
                        {[
                            { label: '0ms (Bình thường)', ms: 0 },
                            { label: '1.500ms (Chậm)', ms: 1500 },
                            { label: '3.500ms (Timeout)', ms: 3500 },
                        ].map((opt) => (
                            <button
                                key={opt.ms}
                                type="button"
                                onClick={() => setGatewayDelay(opt.ms)}
                                className={`px-2.5 py-1 rounded-lg font-bold transition-colors cursor-pointer ${
                                    (cb?.artificialDelayMs ?? 0) === opt.ms
                                        ? 'bg-[#d70018] text-white'
                                        : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                                }`}
                            >
                                {opt.label}
                            </button>
                        ))}
                    </div>
                )}

                <div className="grid grid-cols-1 md:grid-cols-3 gap-4 text-xs">
                    <div className="bg-white rounded-xl border border-gray-200 p-4 space-y-1.5">
                        <div className="font-extrabold text-gray-700 flex items-center gap-1.5">
                            <Cpu className="w-4 h-4 text-emerald-600" /> Read-Cache ({cache?.backend || 'FALLBACK'})
                        </div>
                        <div className="text-xl font-extrabold font-mono text-emerald-700">
                            {cache?.hitRatePercent ?? 0}% Hit Rate
                        </div>
                        <div className="text-gray-500">
                            Hits: <strong>{cache?.hits ?? 0}</strong> · Misses: <strong>{cache?.misses ?? 0}</strong>
                        </div>
                    </div>

                    <div className="bg-white rounded-xl border border-gray-200 p-4 space-y-1.5">
                        <div className="font-extrabold text-gray-700 flex items-center gap-1.5">
                            <ShieldAlert className="w-4 h-4 text-amber-600" /> Payment Circuit Breaker
                        </div>
                        <div className={`text-xl font-extrabold font-mono ${cb?.state === 'OPEN' ? 'text-[#d70018]' : 'text-emerald-700'}`}>
                            {cb?.state || 'CLOSED'}
                        </div>
                        <div className="text-gray-500">
                            Outage Sim: <strong>{cb?.forceGatewayOutage ? 'ON' : 'OFF'}</strong> · Rate Limit Blocked: <strong>{monitoring?.rateLimitBlockedCount ?? 0}</strong>
                        </div>
                    </div>

                    <div className="bg-white rounded-xl border border-gray-200 p-4 space-y-1.5">
                        <div className="font-extrabold text-gray-700 flex items-center gap-1.5">
                            <TrendingUp className="w-4 h-4 text-blue-600" /> Transactional Outbox &amp; DLQ
                        </div>
                        <div className="text-xl font-extrabold font-mono text-gray-900">
                            {outbox?.published ?? 0} Published
                        </div>
                        <div className="text-gray-500">
                            Pending: <strong>{outbox?.pending ?? 0}</strong> · DLQ: <strong className="text-[#d70018]">{outbox?.dlq ?? 0}</strong> · WS Clients: <strong>{monitoring?.realtimeConnectedClients ?? 0}</strong>
                        </div>
                    </div>
                </div>
            </div>

            {/* Quick Links tailored by role */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {(isOps
                    ? [
                          {
                              href: '/admin/products',
                              title: 'Kho hàng & Nhập xuất Tồn kho',
                              desc: 'Lọc hàng sắp hết / hết hàng / đang giữ chỗ, nhập kho nhanh +20 hoặc nhập số lượng tùy chỉnh đồng bộ Realtime.',
                              icon: Package,
                          },
                          {
                              href: '/admin/orders',
                              title: 'Xử lý Đơn chờ thanh toán',
                              desc: 'Tra cứu đơn hàng theo mã/email, hủy đơn quá hạn và hoàn trả tồn kho ngay lập tức.',
                              icon: Clock,
                          },
                          {
                              href: '/admin/reservations',
                              title: 'Giám sát Phiên giữ chỗ (10 phút)',
                              desc: 'Theo dõi tổng số suất đang bị khách khóa tạm thời, nhả kho thủ công hoặc quét thu hồi quá hạn.',
                              icon: Lock,
                          },
                          {
                              href: '/admin/reports',
                              title: 'Đối soát Tồn kho & Xuất Excel',
                              desc: 'Kiểm tra toàn vẹn số liệu tồn kho (Còn lại + Đang giữ + Đã bán = Phân bổ) và xuất báo cáo vận hành.',
                              icon: BarChart3,
                          },
                      ]
                    : isAdmin
                        ? [
                              {
                                  href: '/admin/users',
                                  title: 'Quản lý Tài khoản & Phân quyền (Độc quyền ADMIN)',
                                  desc: 'Tạo tài khoản, cấp/thu hồi vai trò trong 5 nhóm quyền, khóa hoặc mở khóa tài khoản bị tạm khóa 15p.',
                                  icon: Users,
                              },
                              {
                                  href: '/admin/products',
                                  title: 'Danh mục Sản phẩm & Giá sàn an toàn (ADMIN)',
                                  desc: 'Thiết lập mức giá sàn bảo vệ lợi nhuận (chỉ ADMIN được sửa), quản lý sản phẩm và ngừng kinh doanh.',
                                  icon: ShieldAlert,
                              },
                              {
                                  href: '/admin/campaigns',
                                  title: 'Quản lý Chiến dịch Flash Sale',
                                  desc: 'Lập lịch mở/đóng tự động, gia hạn, hủy khẩn cấp, thêm SP lẻ/theo danh mục hoặc nhập từ tệp Excel (.xlsx).',
                                  icon: Flame,
                              },
                              {
                                  href: '/admin/audit-logs',
                                  title: 'Nhật ký Kiểm toán Hệ thống (Độc quyền ADMIN)',
                                  desc: 'Truy vết toàn bộ thay đổi nhạy cảm (phân quyền, sửa giá, tồn kho, giao dịch) kèm dữ liệu trước & sau.',
                                  icon: Activity,
                              },
                          ]
                        : [
                              {
                                  href: '/admin/campaigns',
                                  title: 'Quản lý Chiến dịch Flash Sale',
                                  desc: 'Lập lịch mở/đóng tự động, gia hạn, hủy khẩn cấp, thêm SP lẻ/theo danh mục hoặc nhập từ tệp Excel (.xlsx).',
                                  icon: Flame,
                              },
                              {
                                  href: '/admin/reports',
                                  title: 'Báo cáo Doanh thu & Xuất Excel',
                                  desc: 'Lọc thống kê theo nhà cung cấp và tải báo cáo doanh thu định dạng .xlsx / .csv.',
                                  icon: BarChart3,
                              },
                          ]
                ).map((item) => {
                    const Icon = item.icon;
                    return (
                        <Link
                            key={item.href}
                            href={item.href}
                            className="group rounded-2xl border border-gray-100 hover:border-red-200 bg-gray-50/50 hover:bg-red-50/30 p-5 transition-all flex flex-col justify-between gap-3"
                        >
                            <div className="w-10 h-10 rounded-xl bg-red-50 text-[#d70018] group-hover:bg-[#d70018] group-hover:text-white flex items-center justify-center transition-colors">
                                <Icon className="w-5 h-5" />
                            </div>
                            <div>
                                <h3 className="font-extrabold text-gray-900 group-hover:text-[#d70018] flex items-center gap-1.5">
                                    {item.title}
                                    <ArrowRight className="w-4 h-4 opacity-60 group-hover:translate-x-1 transition-transform" />
                                </h3>
                                <p className="text-xs text-gray-500 mt-1">{item.desc}</p>
                            </div>
                        </Link>
                    );
                })}
            </div>
        </div>
    );
}
