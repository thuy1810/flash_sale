'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import {
    ShieldCheck,
    ShoppingBag,
    Clock,
    ScrollText,
    LayoutDashboard,
    Package,
    Flame,
    Users,
    BarChart3,
    ShieldBan,
    ExternalLink,
    Warehouse,
    Briefcase,
    Headphones,
} from 'lucide-react';
import { cn } from '@/lib/utils';
import { useAuth } from '@/contexts/AuthContext';
import { useSocketContext } from '@/contexts/SocketContext';
import { getApiBaseUrl, ROLE_LABELS } from '@/constants';
import type { UserRole } from '@/types';

interface NavItem {
    href: string;
    label: string;
    opsLabel?: string;
    shortLabel: string;
    icon: React.ComponentType<{ className?: string }>;
    roles: UserRole[];
}

const ADMIN_NAV_ITEMS: NavItem[] = [
    { href: '/admin', label: 'Tổng quan Hệ thống', opsLabel: 'Trung tâm Vận hành', shortLabel: 'Tổng quan', icon: LayoutDashboard, roles: ['ADMIN', 'MERCHANDISER', 'SALES_SUPPORT', 'OPERATIONS'] },
    { href: '/admin/campaigns', label: 'Chiến dịch Flash Sale', shortLabel: 'Chiến dịch', icon: Flame, roles: ['ADMIN', 'MERCHANDISER', 'SALES_SUPPORT'] },
    { href: '/admin/products', label: 'Sản phẩm & Giá sàn', opsLabel: 'Kho hàng & Nhập xuất', shortLabel: 'Kho / SP', icon: Package, roles: ['ADMIN', 'MERCHANDISER', 'SALES_SUPPORT', 'OPERATIONS'] },
    { href: '/admin/orders', label: 'Quản lý Đơn hàng', opsLabel: 'Xử lý Đơn hàng', shortLabel: 'Đơn hàng', icon: ShoppingBag, roles: ['ADMIN', 'OPERATIONS', 'MERCHANDISER', 'SALES_SUPPORT'] },
    { href: '/admin/reservations', label: 'Phiên giữ chỗ (10p)', shortLabel: 'Giữ chỗ', icon: Clock, roles: ['ADMIN', 'OPERATIONS'] },
    { href: '/admin/reports', label: 'Báo cáo & Đối soát', opsLabel: 'Đối soát Tồn kho', shortLabel: 'Đối soát', icon: BarChart3, roles: ['ADMIN', 'MERCHANDISER', 'SALES_SUPPORT', 'OPERATIONS'] },
    { href: '/admin/users', label: 'Tài khoản & Phân quyền', shortLabel: 'Tài khoản', icon: Users, roles: ['ADMIN'] },
    { href: '/admin/audit-logs', label: 'Nhật ký Kiểm toán', shortLabel: 'Kiểm toán', icon: ScrollText, roles: ['ADMIN'] },
];

const ROLE_PORTAL_THEME: Record<
    Exclude<UserRole, 'BUYER'>,
    {
        title: string;
        subtitle: string;
        badgeClass: string;
        activeNavClass: string;
        hoverNavClass: string;
        iconColor: string;
        Icon: React.ComponentType<{ className?: string }>;
    }
> = {
    ADMIN: {
        title: 'Quản trị Hệ thống',
        subtitle: 'Toàn quyền · Phân quyền · Giá sàn · Kiểm toán',
        badgeClass: 'bg-red-50 text-[#d70018] border-red-200',
        activeNavClass: 'bg-[#d70018] text-white shadow-xs',
        hoverNavClass: 'hover:bg-red-50 hover:text-[#d70018]',
        iconColor: 'text-[#d70018]',
        Icon: ShieldCheck,
    },
    OPERATIONS: {
        title: 'Vận hành Kho & Đơn',
        subtitle: 'Nhập kho · Nhả giữ chỗ · Thu hồi đơn · Đối soát',
        badgeClass: 'bg-sky-50 text-sky-800 border-sky-200',
        activeNavClass: 'bg-sky-700 text-white shadow-xs',
        hoverNavClass: 'hover:bg-sky-50 hover:text-sky-800',
        iconColor: 'text-sky-700',
        Icon: Warehouse,
    },
    MERCHANDISER: {
        title: 'Kinh doanh Flash Sale',
        subtitle: 'Chiến dịch · Giá khuyến mãi · Doanh thu',
        badgeClass: 'bg-amber-50 text-amber-800 border-amber-200',
        activeNavClass: 'bg-amber-600 text-white shadow-xs',
        hoverNavClass: 'hover:bg-amber-50 hover:text-amber-800',
        iconColor: 'text-amber-600',
        Icon: Briefcase,
    },
    SALES_SUPPORT: {
        title: 'Hỗ trợ Bán hàng',
        subtitle: 'Tra cứu chiến dịch, sản phẩm & đơn hàng (chỉ đọc)',
        badgeClass: 'bg-indigo-50 text-indigo-800 border-indigo-200',
        activeNavClass: 'bg-indigo-600 text-white shadow-xs',
        hoverNavClass: 'hover:bg-indigo-50 hover:text-indigo-800',
        iconColor: 'text-indigo-600',
        Icon: Headphones,
    },
};

export default function AdminLayout({ children }: { children: React.ReactNode }) {
    const pathname = usePathname();
    const { user, isAuthenticated, isStaff, isLoading } = useAuth();
    const { isConnected } = useSocketContext();

    if (isLoading) {
        return (
            <div className="flex items-center justify-center min-h-[400px]">
                <span className="text-gray-500">Đang kiểm tra phiên đăng nhập...</span>
            </div>
        );
    }

    if (!isAuthenticated) {
        return (
            <div className="max-w-xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-gray-100 p-8 text-center space-y-4 shadow-sm">
                    <ShieldCheck className="w-10 h-10 text-[#d70018] mx-auto" />
                    <h1 className="text-xl font-extrabold text-gray-900">Yêu cầu đăng nhập Cổng Nội bộ</h1>
                    <p className="text-sm text-gray-500">
                        Vui lòng đăng nhập bằng tài khoản nhân sự nội bộ được cấp quyền kèm xác thực 2 lớp (2FA OTP).
                    </p>
                    <Link
                        href="/login?redirect=/admin"
                        className="inline-flex items-center justify-center px-5 py-2.5 rounded-xl bg-[#d70018] text-white font-bold text-sm hover:bg-[#b30014]"
                    >
                        Đăng nhập ngay
                    </Link>
                </div>
            </div>
        );
    }

    if (!isStaff || !user) {
        return (
            <div className="max-w-xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-red-200 p-8 text-center space-y-4 shadow-sm">
                    <ShieldBan className="w-12 h-12 text-[#d70018] mx-auto" />
                    <h1 className="text-xl font-extrabold text-gray-900">403 — Không có quyền truy cập</h1>
                    <p className="text-sm text-gray-600">
                        Tài khoản của bạn thuộc vai trò <strong>Khách hàng</strong>. Cổng quản trị &amp; vận hành chỉ dành cho nhân sự nội bộ được cấp quyền.
                    </p>
                    <Link
                        href="/"
                        className="inline-flex items-center justify-center px-5 py-2.5 rounded-xl bg-[#d70018] text-white font-bold text-sm hover:bg-[#b30014]"
                    >
                        Quay lại trang mua sắm
                    </Link>
                </div>
            </div>
        );
    }

    const theme = ROLE_PORTAL_THEME[user.role as Exclude<UserRole, 'BUYER'>] || ROLE_PORTAL_THEME.ADMIN;
    const PortalIcon = theme.Icon;
    const visibleItems = ADMIN_NAV_ITEMS.filter((item) => item.roles.includes(user.role));
    const currentNavRule = ADMIN_NAV_ITEMS.find((item) => item.href === pathname);
    const isRouteAllowed = !currentNavRule || currentNavRule.roles.includes(user.role);

    return (
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6">
            {/* Mobile Nav */}
            <div className="lg:hidden mb-5 bg-white rounded-2xl border border-gray-100 p-4">
                <div className="flex items-center justify-between mb-3">
                    <h2 className="text-base font-extrabold text-gray-900 flex items-center gap-2">
                        <PortalIcon className={cn('w-5 h-5', theme.iconColor)} />
                        {theme.title}
                    </h2>
                    <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-gray-600">
                        <span className={cn('w-2 h-2 rounded-full', isConnected ? 'bg-emerald-500 animate-pulse' : 'bg-red-500')} />
                        {isConnected ? 'Realtime ON' : 'Offline'}
                    </span>
                </div>
                <nav className="flex gap-2 overflow-x-auto pb-1">
                    {visibleItems.map((item) => {
                        const Icon = item.icon;
                        const active = pathname === item.href;
                        return (
                            <Link
                                key={item.href}
                                href={item.href}
                                className={cn(
                                    'flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold whitespace-nowrap',
                                    active ? theme.activeNavClass : 'bg-gray-100 text-gray-700'
                                )}
                            >
                                <Icon className="w-3.5 h-3.5" />
                                {item.shortLabel}
                            </Link>
                        );
                    })}
                </nav>
            </div>

            <div className="flex gap-6">
                <aside className="hidden lg:block w-64 shrink-0">
                    <div className="sticky top-32 bg-white rounded-2xl border border-gray-100 shadow-xs p-4 space-y-4">
                        <div className="border-b border-gray-100 pb-3 space-y-2">
                            <h2 className="text-base font-extrabold text-gray-900 flex items-center gap-2">
                                <PortalIcon className={cn('w-5 h-5 shrink-0', theme.iconColor)} />
                                <span>{theme.title}</span>
                            </h2>
                            <div className={cn('inline-block px-2.5 py-0.5 rounded-full border text-[11px] font-extrabold', theme.badgeClass)}>
                                {ROLE_LABELS[user.role]}
                            </div>
                            <p className="text-[11px] text-gray-500 leading-snug">{theme.subtitle}</p>
                            <div className="flex items-center gap-1.5 text-xs font-semibold text-gray-600">
                                <span className={cn('w-2 h-2 rounded-full', isConnected ? 'bg-emerald-500 animate-pulse' : 'bg-red-500')} />
                                <span>{isConnected ? 'Đồng bộ Realtime' : 'Đang kết nối lại...'}</span>
                            </div>
                        </div>

                        <nav className="space-y-1">
                            {visibleItems.map((item) => {
                                const Icon = item.icon;
                                const isActive = pathname === item.href;
                                const displayLabel = user.role === 'OPERATIONS' && item.opsLabel ? item.opsLabel : item.label;
                                return (
                                    <Link
                                        key={item.href}
                                        href={item.href}
                                        className={cn(
                                            'flex items-center gap-2.5 px-3.5 py-2.5 rounded-xl text-sm font-semibold transition-colors whitespace-nowrap',
                                            isActive ? theme.activeNavClass : cn('text-gray-700', theme.hoverNavClass)
                                        )}
                                    >
                                        <Icon className="w-4 h-4 shrink-0" />
                                        <span>{displayLabel}</span>
                                    </Link>
                                );
                            })}
                        </nav>

                        {user.role === 'ADMIN' && (
                            <div className="pt-3 border-t border-gray-100 space-y-1.5">
                                <div className="text-[10px] font-bold uppercase tracking-wider text-gray-400 px-1">
                                    Công cụ Quản trị viên
                                </div>
                                <a
                                    href="/api/docs"
                                    onClick={(e) => {
                                        const base = getApiBaseUrl();
                                        if (base) {
                                            e.preventDefault();
                                            window.open(`${base}/api/docs`, '_blank', 'noopener,noreferrer');
                                        }
                                    }}
                                    target="_blank"
                                    rel="noreferrer"
                                    className="flex items-center justify-between px-3 py-2 rounded-xl bg-gray-50 hover:bg-gray-100 text-xs font-bold text-gray-700"
                                >
                                    <span>Swagger OpenAPI Docs</span>
                                    <ExternalLink className="w-3.5 h-3.5" />
                                </a>
                            </div>
                        )}
                    </div>
                </aside>

                <main className="flex-1 min-w-0 bg-white rounded-2xl border border-gray-100 shadow-xs p-5 sm:p-6">
                    {isRouteAllowed ? (
                        children
                    ) : (
                        <div className="py-12 text-center space-y-3">
                            <ShieldBan className="w-10 h-10 text-[#d70018] mx-auto" />
                            <h2 className="text-lg font-extrabold text-gray-900">Phân hệ không thuộc phạm vi vai trò của bạn</h2>
                            <p className="text-sm text-gray-500 max-w-md mx-auto">
                                Vai trò <strong>{ROLE_LABELS[user.role]}</strong> không được cấp quyền thao tác tại mục này. Vui lòng quay lại trang làm việc chính.
                            </p>
                            <Link
                                href="/admin"
                                className="inline-flex items-center justify-center px-4 py-2 rounded-xl bg-[#d70018] text-white text-sm font-bold hover:bg-[#b30014]"
                            >
                                Về trang chính ({theme.title})
                            </Link>
                        </div>
                    )}
                </main>
            </div>
        </div>
    );
}
