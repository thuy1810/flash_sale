'use client';

import { useState, FormEvent, useEffect } from 'react';
import Link from 'next/link';
import { usePathname, useRouter, useSearchParams } from 'next/navigation';
import {
    Search,
    ShoppingCart,
    Zap,
    User as UserIcon,
    LogOut,
    ShieldCheck,
    ClipboardList,
    PhoneCall,
    Truck,
    BadgeCheck,
    Menu,
    ChevronDown,
    X,
} from 'lucide-react';
import { cn } from '@/lib/utils';
import { useAuth } from '@/contexts/AuthContext';
import { useCart } from '@/contexts/CartContext';
import { useSocketContext } from '@/contexts/SocketContext';
import { PRODUCT_CATEGORIES } from '@/lib/product-helpers';
import { ROLE_LABELS } from '@/constants';

export function Header() {
    const pathname = usePathname();
    const router = useRouter();
    const searchParams = useSearchParams();
    const { user, isAuthenticated, isStaff, isLoading, logout } = useAuth();
    const { itemCount } = useCart();
    const { isConnected } = useSocketContext();

    const [mounted, setMounted] = useState(false);
    const [searchText, setSearchText] = useState(searchParams.get('search') || '');
    const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
    const [categoryDropdownOpen, setCategoryDropdownOpen] = useState(false);

    useEffect(() => {
        setMounted(true);
    }, []);

    const liveConnected = mounted && isConnected;
    const liveItemCount = mounted ? itemCount : 0;
    const liveIsStaff = mounted && isStaff;
    const showAuthLoading = !mounted || isLoading;

    const activeCategory = searchParams.get('category') || 'ALL';
    const isFlashFilter = searchParams.get('flashSale') === 'true';

    useEffect(() => {
        setSearchText(searchParams.get('search') || '');
    }, [searchParams]);

    const handleSearch = (e: FormEvent) => {
        e.preventDefault();
        const params = new URLSearchParams();
        if (searchText.trim()) {
            params.set('search', searchText.trim());
        }
        const query = params.toString();
        router.push(query ? `/?${query}` : '/');
        setMobileMenuOpen(false);
    };

    const navigateCategory = (category: string) => {
        setCategoryDropdownOpen(false);
        setMobileMenuOpen(false);
        if (category === 'ALL') {
            router.push('/');
        } else if (category === 'FLASH') {
            router.push('/?flashSale=true');
        } else {
            router.push(`/?category=${encodeURIComponent(category)}`);
        }
    };

    return (
        <header className="sticky top-0 z-50 shadow-md">
            {/* Top Utility Strip */}
            <div className="bg-[#a80012] text-white/95 text-xs border-b border-white/10">
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-8 flex items-center justify-between gap-4">
                    <div className="flex items-center gap-4 overflow-hidden">
                        <span className="inline-flex items-center gap-1.5 whitespace-nowrap font-medium">
                            <BadgeCheck className="w-3.5 h-3.5 text-amber-300" />
                            100% Hàng chính hãng
                        </span>
                        <span className="hidden sm:inline-flex items-center gap-1.5 whitespace-nowrap text-white/85">
                            <Truck className="w-3.5 h-3.5 text-amber-300" />
                            Giao nhanh 2H · Đổi trả dễ dàng
                        </span>
                        <span className="hidden md:inline-flex items-center gap-1.5 whitespace-nowrap text-white/85">
                            <PhoneCall className="w-3.5 h-3.5 text-amber-300" />
                            Hotline: <strong className="text-white">1900 6868</strong>
                        </span>
                    </div>

                    <div className="flex items-center gap-3 shrink-0">
                        <div
                            className="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-full bg-black/20 text-[11px] font-medium"
                            title="Trạng thái kết nối tồn kho thời gian thực WebSocket"
                        >
                            <span
                                className={cn(
                                    'w-2 h-2 rounded-full',
                                    liveConnected ? 'bg-emerald-400 animate-pulse' : 'bg-amber-400'
                                )}
                            />
                            <span className="hidden sm:inline">
                                {liveConnected ? 'Kho Realtime' : 'Đang kết nối...'}
                            </span>
                        </div>

                        {liveIsStaff && (
                            <Link
                                href="/admin"
                                className={cn(
                                    'inline-flex items-center gap-1 hover:text-amber-300 transition-colors font-semibold',
                                    pathname.startsWith('/admin') && 'text-amber-300'
                                )}
                            >
                                <ShieldCheck className="w-3.5 h-3.5" />
                                <span>Cổng Nội bộ ({ROLE_LABELS[user!.role] || user!.role})</span>
                            </Link>
                        )}
                    </div>
                </div>
            </div>

            {/* Main Brand Header Bar */}
            <div className="bg-[#d70018] text-white">
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between gap-3 md:gap-5">
                    <Link href="/" className="flex items-center gap-2 shrink-0 group">
                        <div className="w-9 h-9 rounded-xl bg-white text-[#d70018] flex items-center justify-center shadow-sm group-hover:scale-105 transition-transform">
                            <Zap className="w-5 h-5 fill-[#d70018]" />
                        </div>
                        <div className="leading-tight">
                            <div className="text-lg sm:text-xl font-extrabold tracking-tight flex items-center">
                                EF<span className="text-amber-300">SS</span>
                            </div>
                            <div className="hidden sm:block text-[10px] text-white/80 font-medium tracking-wider uppercase">
                                Điện máy &amp; Công nghệ
                            </div>
                        </div>
                    </Link>

                    {/* Category Dropdown Button */}
                    <div className="relative hidden lg:block">
                        <button
                            type="button"
                            onClick={() => setCategoryDropdownOpen((v) => !v)}
                            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-white/15 hover:bg-white/25 transition-colors text-sm font-semibold cursor-pointer"
                        >
                            <Menu className="w-4 h-4" />
                            <span>Danh mục</span>
                            <ChevronDown className={cn('w-3.5 h-3.5 transition-transform', categoryDropdownOpen && 'rotate-180')} />
                        </button>

                        {categoryDropdownOpen && (
                            <>
                                <div className="fixed inset-0 z-40" onClick={() => setCategoryDropdownOpen(false)} />
                                <div className="absolute left-0 top-full mt-2 w-64 bg-white text-gray-800 rounded-xl shadow-xl border border-gray-100 py-2 z-50">
                                    <button
                                        type="button"
                                        onClick={() => navigateCategory('ALL')}
                                        className="w-full text-left px-4 py-2.5 text-sm hover:bg-red-50 hover:text-[#d70018] font-semibold flex items-center justify-between cursor-pointer"
                                    >
                                        <span>Tất cả sản phẩm</span>
                                        <span className="text-xs text-gray-400">20+</span>
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => navigateCategory('FLASH')}
                                        className="w-full text-left px-4 py-2.5 text-sm hover:bg-red-50 text-[#d70018] font-bold flex items-center gap-2 cursor-pointer"
                                    >
                                        <Zap className="w-4 h-4 fill-[#d70018]" />
                                        <span>Săn Deal Flash Sale</span>
                                    </button>
                                    <div className="my-1 border-t border-gray-100" />
                                    {PRODUCT_CATEGORIES.map((cat) => (
                                        <button
                                            key={cat.name}
                                            type="button"
                                            onClick={() => navigateCategory(cat.name)}
                                            className={cn(
                                                'w-full text-left px-4 py-2 text-sm hover:bg-red-50 hover:text-[#d70018] transition-colors cursor-pointer',
                                                activeCategory === cat.name && 'bg-red-50 text-[#d70018] font-semibold'
                                            )}
                                        >
                                            <div>{cat.name}</div>
                                            <div className="text-[11px] text-gray-400">{cat.tagline}</div>
                                        </button>
                                    ))}
                                </div>
                            </>
                        )}
                    </div>

                    {/* Search Bar */}
                    <form onSubmit={handleSearch} className="flex-1 max-w-xl">
                        <div className="relative flex items-center">
                            <input
                                type="text"
                                value={searchText}
                                onChange={(e) => setSearchText(e.target.value)}
                                placeholder="Bạn cần tìm gì? (iPhone 16, Tivi OLED, Nồi chiên, Dyson...)"
                                className="w-full h-10 pl-4 pr-20 rounded-full bg-white text-gray-900 placeholder:text-gray-400 text-sm focus:outline-none focus:ring-2 focus:ring-amber-300 shadow-inner"
                            />
                            {searchText && (
                                <button
                                    type="button"
                                    onClick={() => {
                                        setSearchText('');
                                        router.push('/');
                                    }}
                                    className="absolute right-12 p-1 text-gray-400 hover:text-gray-600 cursor-pointer"
                                    aria-label="Xóa từ khóa"
                                >
                                    <X className="w-4 h-4" />
                                </button>
                            )}
                            <button
                                type="submit"
                                className="absolute right-1 h-8 px-3.5 rounded-full bg-[#d70018] hover:bg-[#b30014] text-white flex items-center justify-center transition-colors cursor-pointer"
                                aria-label="Tìm kiếm"
                            >
                                <Search className="w-4 h-4" />
                            </button>
                        </div>
                    </form>

                    {/* Action Icons */}
                    <div className="flex items-center gap-1.5 sm:gap-2 shrink-0">
                        <Link
                            href="/reservations"
                            className={cn(
                                'hidden md:inline-flex items-center gap-1.5 px-3 py-2 rounded-lg text-sm font-medium hover:bg-white/15 transition-colors',
                                pathname === '/reservations' && 'bg-white/20'
                            )}
                        >
                            <ClipboardList className="w-4 h-4" />
                            <span>Đơn hàng</span>
                        </Link>

                        <Link
                            href="/cart"
                            className={cn(
                                'relative inline-flex items-center gap-1.5 px-3 py-2 rounded-lg text-sm font-semibold bg-white/15 hover:bg-white/25 transition-colors',
                                pathname === '/cart' && 'bg-white/25 ring-1 ring-white/40'
                            )}
                        >
                            <ShoppingCart className="w-4 h-4" />
                            <span className="hidden sm:inline">Giỏ hàng</span>
                            <span className="inline-flex items-center justify-center min-w-[20px] h-5 px-1.5 rounded-full bg-amber-300 text-[#990011] text-xs font-extrabold">
                                {liveItemCount}
                            </span>
                        </Link>

                        {showAuthLoading ? (
                            <span className="text-xs px-2 text-white/75">...</span>
                        ) : isAuthenticated ? (
                            <div className="hidden sm:flex items-center gap-1.5 pl-1">
                                <div className="flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-black/15 text-xs">
                                    <UserIcon className="w-3.5 h-3.5 text-amber-300" />
                                    <span className="max-w-[120px] truncate font-medium">
                                        {user?.name || user?.email}
                                    </span>
                                </div>
                                <button
                                    type="button"
                                    onClick={() => logout()}
                                    title="Đăng xuất"
                                    className="p-2 rounded-lg hover:bg-white/15 transition-colors cursor-pointer"
                                >
                                    <LogOut className="w-4 h-4" />
                                </button>
                            </div>
                        ) : (
                            <Link
                                href="/login"
                                className="hidden sm:inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-white text-[#d70018] hover:bg-amber-50 text-sm font-bold shadow-sm transition-colors"
                            >
                                <UserIcon className="w-4 h-4" />
                                <span>Đăng nhập</span>
                            </Link>
                        )}

                        <button
                            type="button"
                            onClick={() => setMobileMenuOpen((v) => !v)}
                            className="md:hidden p-2 rounded-lg hover:bg-white/15 cursor-pointer"
                            aria-label="Menu"
                        >
                            {mobileMenuOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
                        </button>
                    </div>
                </div>
            </div>

            {/* Category Quick Ribbon Bar */}
            <div className="bg-white border-b border-gray-200 hidden md:block">
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-10 flex items-center gap-1 overflow-x-auto text-xs font-semibold">
                    <button
                        type="button"
                        onClick={() => navigateCategory('ALL')}
                        className={cn(
                            'px-3 py-1.5 rounded-full whitespace-nowrap transition-colors cursor-pointer',
                            pathname === '/' && activeCategory === 'ALL' && !isFlashFilter
                                ? 'bg-[#d70018] text-white'
                                : 'text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                        )}
                    >
                        Tất cả
                    </button>
                    <button
                        type="button"
                        onClick={() => navigateCategory('FLASH')}
                        className={cn(
                            'inline-flex items-center gap-1 px-3 py-1.5 rounded-full whitespace-nowrap transition-colors cursor-pointer',
                            isFlashFilter
                                ? 'bg-gradient-to-r from-[#d70018] to-orange-500 text-white shadow-sm'
                                : 'text-[#d70018] bg-red-50 hover:bg-red-100'
                        )}
                    >
                        <Zap className="w-3.5 h-3.5 fill-current" />
                        <span>Flash Sale Hot</span>
                    </button>
                    {PRODUCT_CATEGORIES.map((cat) => (
                        <button
                            key={cat.name}
                            type="button"
                            onClick={() => navigateCategory(cat.name)}
                            className={cn(
                                'px-3 py-1.5 rounded-full whitespace-nowrap transition-colors cursor-pointer',
                                activeCategory === cat.name
                                    ? 'bg-[#d70018] text-white'
                                    : 'text-gray-600 hover:bg-gray-100 hover:text-[#d70018]'
                            )}
                        >
                            {cat.name}
                        </button>
                    ))}
                </div>
            </div>

            {/* Mobile Drawer */}
            {mobileMenuOpen && (
                <div className="md:hidden bg-white border-b border-gray-200 shadow-lg px-4 py-3 space-y-2">
                    <div className="flex flex-wrap gap-1.5 pb-2 border-b border-gray-100">
                        <button type="button" onClick={() => navigateCategory('ALL')} className="px-2.5 py-1 rounded-full text-xs font-semibold bg-gray-100 text-gray-800">
                            Tất cả
                        </button>
                        <button type="button" onClick={() => navigateCategory('FLASH')} className="px-2.5 py-1 rounded-full text-xs font-semibold bg-red-50 text-[#d70018]">
                            ⚡ Flash Sale
                        </button>
                        {PRODUCT_CATEGORIES.map((cat) => (
                            <button key={cat.name} type="button" onClick={() => navigateCategory(cat.name)} className="px-2.5 py-1 rounded-full text-xs font-medium bg-gray-100 text-gray-700">
                                {cat.shortName}
                            </button>
                        ))}
                    </div>
                    <div className="flex items-center justify-between pt-1">
                        <div className="flex gap-3 text-sm font-medium">
                            <Link href="/reservations" onClick={() => setMobileMenuOpen(false)} className="text-gray-700 hover:text-[#d70018]">
                                Đơn hàng của tôi
                            </Link>
                            {isStaff && (
                                <Link href="/admin" onClick={() => setMobileMenuOpen(false)} className="text-gray-700 hover:text-[#d70018]">
                                    Quản trị
                                </Link>
                            )}
                        </div>
                        {isAuthenticated ? (
                            <button
                                type="button"
                                onClick={() => {
                                    logout();
                                    setMobileMenuOpen(false);
                                }}
                                className="text-sm font-semibold text-[#d70018]"
                            >
                                Đăng xuất
                            </button>
                        ) : (
                            <Link href="/login" onClick={() => setMobileMenuOpen(false)} className="text-sm font-bold text-[#d70018]">
                                Đăng nhập
                            </Link>
                        )}
                    </div>
                </div>
            )}
        </header>
    );
}
