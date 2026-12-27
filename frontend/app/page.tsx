'use client';

import { Suspense, useState, useEffect, useMemo } from 'react';
import Image from 'next/image';
import { useRouter, useSearchParams } from 'next/navigation';
import {
    Smartphone,
    Tv,
    Utensils,
    Laptop,
    Wind,
    Headphones,
    Zap,
    ChevronRight,
    SlidersHorizontal,
    Sparkles,
    Flame,
    RotateCcw,
    ShieldCheck,
    Clock,
    TrendingUp,
} from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS, SOCKET_EVENTS } from '@/constants';
import { useSocketEvent } from '@/hooks/useSocket';
import { PRODUCT_CATEGORIES } from '@/lib/product-helpers';
import { ProductCard } from '@/components/products/ProductCard';
import { ProductGridSkeleton } from '@/components/products/ProductSkeleton';
import { FlashSaleCountdown } from '@/components/home/FlashSaleCountdown';
import { cn } from '@/lib/utils';
import type { Campaign, CategorySummary, Product, StockUpdatedEvent, StoreStats } from '@/types';

const CATEGORY_ICONS = {
    smartphone: Smartphone,
    tv: Tv,
    chef: Utensils,
    laptop: Laptop,
    wind: Wind,
    headphones: Headphones,
};

const SORT_OPTIONS = [
    { value: 'popular', label: 'Nổi bật' },
    { value: 'discount', label: 'Giảm sâu nhất' },
    { value: 'bestseller', label: 'Bán chạy nhất' },
    { value: 'price_asc', label: 'Giá thấp → cao' },
    { value: 'price_desc', label: 'Giá cao → thấp' },
    { value: 'stock_asc', label: 'Sắp hết hàng' },
];

const CAMPAIGN_STATUS_LABEL: Record<string, string> = {
    ACTIVE: 'Đang diễn ra',
    UPCOMING: 'Sắp mở bán',
    ENDED: 'Đã kết thúc',
    CANCELLED: 'Đã hủy',
};

function HomePageContent() {
    const router = useRouter();
    const searchParams = useSearchParams();

    const searchQuery = searchParams.get('search') || '';
    const categoryQuery = searchParams.get('category') || 'ALL';
    const flashOnlyQuery = searchParams.get('flashSale') === 'true';

    const [products, setProducts] = useState<Product[]>([]);
    const [campaigns, setCampaigns] = useState<Campaign[]>([]);
    const [selectedCampaignId, setSelectedCampaignId] = useState<number | null>(null);
    const [campaignItems, setCampaignItems] = useState<Product[]>([]);
    const [categories, setCategories] = useState<CategorySummary[]>([]);
    const [stats, setStats] = useState<StoreStats | null>(null);
    const [selectedBrand, setSelectedBrand] = useState<string>('ALL');
    const [sortBy, setSortBy] = useState<string>('popular');
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        const fetchMeta = async () => {
            try {
                const [catRes, statsRes, campRes] = await Promise.all([
                    api.get<CategorySummary[]>(API_ENDPOINTS.PRODUCT_CATEGORIES),
                    api.get<StoreStats>(API_ENDPOINTS.PRODUCT_STATS),
                    api.get<Campaign[]>(API_ENDPOINTS.CAMPAIGNS),
                ]);
                setCategories(catRes.data);
                setStats(statsRes.data);
                setCampaigns(campRes.data);
                const active = campRes.data.find((c) => c.status === 'ACTIVE') || campRes.data[0];
                if (active) setSelectedCampaignId(active.id);
            } catch (err) {
                console.error('Failed to fetch catalog metadata:', err);
            }
        };
        fetchMeta();
    }, []);

    useEffect(() => {
        if (!selectedCampaignId) return;
        api.get<Product[]>(API_ENDPOINTS.CAMPAIGN_ITEMS(selectedCampaignId))
            .then((res) => setCampaignItems(res.data))
            .catch(() => setCampaignItems([]));
    }, [selectedCampaignId]);

    useEffect(() => {
        const fetchProducts = async () => {
            setIsLoading(true);
            setError(null);
            try {
                const params: Record<string, string> = {};
                if (searchQuery) params.search = searchQuery;
                if (categoryQuery && categoryQuery !== 'ALL') params.category = categoryQuery;
                if (selectedBrand !== 'ALL') params.brand = selectedBrand;
                if (flashOnlyQuery) params.flashSale = 'true';
                if (sortBy !== 'popular') params.sort = sortBy;

                const response = await api.get<Product[]>(API_ENDPOINTS.PRODUCTS, { params });
                setProducts(response.data);
            } catch (err) {
                setError('Không thể tải danh sách sản phẩm. Hãy đảm bảo Backend Spring Boot đang chạy ở cổng 3001.');
                console.error(err);
            } finally {
                setIsLoading(false);
            }
        };

        fetchProducts();
    }, [searchQuery, categoryQuery, selectedBrand, flashOnlyQuery, sortBy]);

    useSocketEvent<StockUpdatedEvent>(
        SOCKET_EVENTS.STOCK_UPDATED,
        (event) => {
            const patch = (list: Product[]) =>
                list.map((item) =>
                    item.id === event.productId
                        ? {
                            ...item,
                            availableStock: event.availableStock,
                            reservedStock: event.reservedStock,
                            soldStock: event.soldStock,
                        }
                        : item
                );
            setProducts(patch);
            setCampaignItems(patch);
        },
        []
    );

    const selectedCampaign = useMemo(
        () => campaigns.find((c) => c.id === selectedCampaignId) || null,
        [campaigns, selectedCampaignId]
    );

    const categoryCountMap = useMemo(() => {
        const map: Record<string, number> = {};
        categories.forEach((c) => {
            map[c.category] = c.count;
        });
        return map;
    }, [categories]);

    const availableBrands = useMemo(() => {
        const set = new Set<string>();
        products.forEach((p) => {
            if (p.brand) set.add(p.brand);
        });
        return Array.from(set).sort();
    }, [products]);

    const isFilteredView = Boolean(searchQuery || categoryQuery !== 'ALL' || flashOnlyQuery || selectedBrand !== 'ALL');

    const handleSelectCategory = (cat: string) => {
        setSelectedBrand('ALL');
        if (cat === 'ALL') router.push('/');
        else router.push(`/?category=${encodeURIComponent(cat)}`);
    };

    const handleClearAllFilters = () => {
        setSelectedBrand('ALL');
        setSortBy('popular');
        router.push('/');
    };

    return (
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-5 space-y-6">
            {/* 1. HERO SECTION */}
            {!isFilteredView && (
                <section className="grid grid-cols-1 lg:grid-cols-12 gap-4 items-stretch">
                    <aside className="hidden lg:flex lg:col-span-3 flex-col bg-white rounded-2xl border border-gray-100 shadow-xs overflow-hidden">
                        <div className="px-4 py-3 bg-gradient-to-r from-red-50 to-white border-b border-gray-100 flex items-center justify-between">
                            <span className="text-xs font-extrabold uppercase tracking-wider text-[#d70018]">
                                Danh mục sản phẩm
                            </span>
                            <span className="text-[11px] font-semibold text-gray-400">
                                {stats?.totalProducts ?? 20} SP
                            </span>
                        </div>
                        <div className="flex-1 divide-y divide-gray-50">
                            {PRODUCT_CATEGORIES.map((cat) => {
                                const Icon = CATEGORY_ICONS[cat.iconKey];
                                return (
                                    <button
                                        key={cat.name}
                                        type="button"
                                        onClick={() => handleSelectCategory(cat.name)}
                                        className="w-full px-4 py-3 flex items-center justify-between gap-2 hover:bg-red-50/70 transition-colors group text-left cursor-pointer"
                                    >
                                        <div className="flex items-center gap-3 min-w-0">
                                            <div className="w-8 h-8 rounded-lg bg-red-50 text-[#d70018] group-hover:bg-[#d70018] group-hover:text-white flex items-center justify-center transition-colors shrink-0">
                                                <Icon className="w-4 h-4" />
                                            </div>
                                            <div className="min-w-0">
                                                <div className="text-sm font-semibold text-gray-800 group-hover:text-[#d70018] truncate">
                                                    {cat.name}
                                                </div>
                                                <div className="text-[11px] text-gray-400 truncate">
                                                    {cat.tagline}
                                                </div>
                                            </div>
                                        </div>
                                        <div className="flex items-center gap-1 shrink-0">
                                            {categoryCountMap[cat.name] !== undefined && (
                                                <span className="text-[11px] font-semibold text-gray-400">
                                                    {categoryCountMap[cat.name]}
                                                </span>
                                            )}
                                            <ChevronRight className="w-4 h-4 text-gray-300 group-hover:text-[#d70018] group-hover:translate-x-0.5 transition-all" />
                                        </div>
                                    </button>
                                );
                            })}
                        </div>
                    </aside>

                    <div className="lg:col-span-6 relative rounded-2xl overflow-hidden shadow-md min-h-[270px] sm:min-h-[340px] flex flex-col justify-between bg-gradient-to-br from-[#9e0012] via-[#d70018] to-[#ff6b00]">
                        <Image src="/images/hero-banner-1.jpg" alt="Siêu Sale Công Nghệ EFSS" fill priority className="object-cover opacity-90" />
                        <div className="absolute inset-0 bg-gradient-to-r from-black/75 via-black/35 to-transparent" />

                        <div className="relative z-10 p-6 sm:p-7 flex flex-col justify-between h-full">
                            <div className="flex items-center gap-2">
                                <span className="inline-flex items-center gap-1 px-3 py-1 rounded-full bg-amber-300 text-[#990011] text-xs font-extrabold uppercase tracking-wide shadow-sm">
                                    <Zap className="w-3.5 h-3.5 fill-[#990011]" />
                                    EFSS Modular Monolith · Java 21
                                </span>
                                <span className="hidden sm:inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-white/15 backdrop-blur-sm text-white text-[11px] font-semibold">
                                    <ShieldCheck className="w-3.5 h-3.5 text-emerald-300" />
                                    Chống Oversell 100%
                                </span>
                            </div>

                            <div className="max-w-md space-y-2.5 my-4">
                                <h1 className="text-2xl sm:text-4xl font-extrabold text-white leading-tight drop-shadow">
                                    Săn Deal Giá Sốc
                                    <span className="block text-amber-300">Giảm Tới 38% Hôm Nay</span>
                                </h1>
                                <p className="text-xs sm:text-sm text-white/90 leading-relaxed">
                                    Hàng chính hãng 100% · Chốt giá Flash Sale tức thì · Giữ hàng ưu tiên 10 phút thanh toán an toàn.
                                </p>
                            </div>

                            <div className="flex flex-wrap items-center gap-3">
                                <button
                                    type="button"
                                    onClick={() => router.push('/?flashSale=true')}
                                    className="inline-flex items-center gap-2 px-5 py-2.5 rounded-full bg-amber-300 hover:bg-amber-200 text-[#990011] font-extrabold text-sm shadow-lg transition-all cursor-pointer"
                                >
                                    <Flame className="w-4 h-4 fill-[#d70018] text-[#d70018]" />
                                    <span>Săn Flash Sale Ngay</span>
                                </button>
                                <div className="flex items-center gap-3 text-white/90 text-xs bg-black/30 backdrop-blur-sm px-3.5 py-2 rounded-full">
                                    <span className="flex items-center gap-1">
                                        <TrendingUp className="w-3.5 h-3.5 text-emerald-300" />
                                        <strong>{stats?.totalSoldStock ?? 600}+</strong> đã bán
                                    </span>
                                    <span className="text-white/40">|</span>
                                    <span className="flex items-center gap-1">
                                        <Clock className="w-3.5 h-3.5 text-amber-300" />
                                        Giữ chỗ <strong>10 phút</strong>
                                    </span>
                                </div>
                            </div>
                        </div>
                    </div>

                    <div className="lg:col-span-3 grid grid-cols-2 lg:grid-cols-1 gap-4">
                        <button
                            type="button"
                            onClick={() => handleSelectCategory('Gia dụng nhà bếp')}
                            className="relative rounded-2xl overflow-hidden shadow-sm hover:shadow-lg transition-all group min-h-[150px] text-left cursor-pointer"
                        >
                            <Image src="/images/promo-side-1.jpg" alt="Gia dụng nhà bếp" fill className="object-cover group-hover:scale-105 transition-transform duration-300" />
                            <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/30 to-transparent" />
                            <div className="relative z-10 p-4 h-full flex flex-col justify-end">
                                <span className="inline-block w-fit px-2 py-0.5 rounded bg-[#d70018] text-white text-[10px] font-bold uppercase mb-1">
                                    Giảm đến 38%
                                </span>
                                <h3 className="text-sm sm:text-base font-extrabold text-white leading-snug">
                                    Gia Dụng Nhà Bếp Philips &amp; DeLonghi
                                </h3>
                                <span className="text-[11px] text-amber-300 font-semibold mt-0.5 inline-flex items-center gap-0.5">
                                    Xem ngay <ChevronRight className="w-3 h-3" />
                                </span>
                            </div>
                        </button>

                        <button
                            type="button"
                            onClick={() => handleSelectCategory('Chăm sóc sức khỏe')}
                            className="relative rounded-2xl overflow-hidden shadow-sm hover:shadow-lg transition-all group min-h-[150px] text-left cursor-pointer"
                        >
                            <Image src="/images/promo-side-2.jpg" alt="Sức khỏe & Âm thanh" fill className="object-cover group-hover:scale-105 transition-transform duration-300" />
                            <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/30 to-transparent" />
                            <div className="relative z-10 p-4 h-full flex flex-col justify-end">
                                <span className="inline-block w-fit px-2 py-0.5 rounded bg-amber-400 text-gray-950 text-[10px] font-extrabold uppercase mb-1">
                                    Chính hãng 100%
                                </span>
                                <h3 className="text-sm sm:text-base font-extrabold text-white leading-snug">
                                    Dyson &amp; Roborock Làm Sạch Thông Minh
                                </h3>
                                <span className="text-[11px] text-amber-300 font-semibold mt-0.5 inline-flex items-center gap-0.5">
                                    Khám phá <ChevronRight className="w-3 h-3" />
                                </span>
                            </div>
                        </button>
                    </div>
                </section>
            )}

            {/* 2. REAL FLASH SALE CAMPAIGN SPOTLIGHT (Server-Synced Countdown BR-01) */}
            {!isFilteredView && campaigns.length > 0 && (
                <section className="rounded-2xl bg-gradient-to-r from-[#c80015] via-[#df1b1b] to-[#ff6b00] p-4 sm:p-5 shadow-lg">
                    <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 mb-4">
                        <div className="flex flex-wrap items-center gap-3">
                            <div className="inline-flex items-center gap-2">
                                <span className="w-9 h-9 rounded-xl bg-amber-300 text-[#b30014] flex items-center justify-center shadow">
                                    <Zap className="w-5 h-5 fill-[#b30014]" />
                                </span>
                                <div>
                                    <h2 className="text-xl sm:text-2xl font-extrabold text-white tracking-tight uppercase italic">
                                        {selectedCampaign?.campaignName || 'Flash Sale Giá Sốc'}
                                    </h2>
                                    <p className="text-xs text-white/85">
                                        Đồng bộ giờ máy chủ (lệch ≤ 1s) · Hết suất tự động đóng deal
                                    </p>
                                </div>
                            </div>

                            {selectedCampaign && (selectedCampaign.status === 'ACTIVE' || selectedCampaign.status === 'UPCOMING') && (
                                <div className="flex items-center gap-2 bg-black/20 px-3 py-1.5 rounded-xl">
                                    <span className="text-xs font-semibold text-white/90">
                                        {selectedCampaign.status === 'UPCOMING' ? 'Mở bán sau:' : 'Kết thúc sau:'}
                                    </span>
                                    <FlashSaleCountdown
                                        targetIso={selectedCampaign.status === 'UPCOMING' ? selectedCampaign.startAt : selectedCampaign.endAt}
                                    />
                                </div>
                            )}
                        </div>

                        {/* Campaign Tabs from Database */}
                        <div className="flex items-center gap-2 overflow-x-auto">
                            {campaigns.slice(0, 3).map((camp) => (
                                <button
                                    key={camp.id}
                                    type="button"
                                    onClick={() => setSelectedCampaignId(camp.id)}
                                    className={cn(
                                        'px-3.5 py-1.5 rounded-xl text-center transition-all whitespace-nowrap cursor-pointer',
                                        selectedCampaignId === camp.id
                                            ? 'bg-white text-[#d70018] shadow-sm'
                                            : 'bg-white/15 text-white hover:bg-white/25'
                                    )}
                                >
                                    <div className="text-xs font-extrabold">{CAMPAIGN_STATUS_LABEL[camp.status] || camp.status}</div>
                                    <div className="text-[10px] opacity-80">{camp.itemCount} sản phẩm</div>
                                </button>
                            ))}
                        </div>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                        {campaignItems.slice(0, 4).map((product) => (
                            <ProductCard key={`camp-${selectedCampaignId}-${product.id}`} product={product} />
                        ))}
                    </div>
                </section>
            )}

            {/* 3. FILTER & SORT BAR + CATALOG */}
            <section className="space-y-4">
                <div className="bg-white rounded-2xl border border-gray-100 shadow-xs p-4 space-y-3">
                    <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
                        <div className="flex items-center gap-2 flex-wrap">
                            <Sparkles className="w-5 h-5 text-[#d70018]" />
                            <h2 className="text-lg sm:text-xl font-extrabold text-gray-900">
                                {searchQuery
                                    ? `Kết quả tìm kiếm "${searchQuery}"`
                                    : flashOnlyQuery
                                        ? 'Tất cả Deal Flash Sale Đang Mở'
                                        : categoryQuery !== 'ALL'
                                            ? categoryQuery
                                            : 'Gợi Ý Hôm Nay — Tất Cả Sản Phẩm'}
                            </h2>
                            <span className="px-2.5 py-0.5 rounded-full bg-red-50 text-[#d70018] text-xs font-bold">
                                {products.length} sản phẩm
                            </span>
                            {isFilteredView && (
                                <button
                                    type="button"
                                    onClick={handleClearAllFilters}
                                    className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-gray-100 hover:bg-gray-200 text-gray-700 text-xs font-semibold transition-colors cursor-pointer"
                                >
                                    <RotateCcw className="w-3 h-3" />
                                    Xóa bộ lọc
                                </button>
                            )}
                        </div>

                        <div className="flex items-center gap-2 overflow-x-auto pb-0.5">
                            <span className="inline-flex items-center gap-1 text-xs font-semibold text-gray-500 shrink-0">
                                <SlidersHorizontal className="w-3.5 h-3.5" />
                                Sắp xếp:
                            </span>
                            {SORT_OPTIONS.map((opt) => (
                                <button
                                    key={opt.value}
                                    type="button"
                                    onClick={() => setSortBy(opt.value)}
                                    className={cn(
                                        'px-3 py-1.5 rounded-lg text-xs font-semibold whitespace-nowrap transition-colors cursor-pointer',
                                        sortBy === opt.value
                                            ? 'bg-[#d70018] text-white shadow-xs'
                                            : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                                    )}
                                >
                                    {opt.label}
                                </button>
                            ))}
                        </div>
                    </div>

                    {availableBrands.length > 1 && (
                        <div className="flex items-center gap-1.5 flex-wrap pt-2 border-t border-gray-100">
                            <span className="text-xs font-semibold text-gray-400 mr-1">Thương hiệu:</span>
                            <button
                                type="button"
                                onClick={() => setSelectedBrand('ALL')}
                                className={cn(
                                    'px-3 py-1 rounded-full text-xs font-semibold border transition-colors cursor-pointer',
                                    selectedBrand === 'ALL'
                                        ? 'border-[#d70018] bg-red-50 text-[#d70018]'
                                        : 'border-gray-200 bg-white text-gray-600 hover:border-red-200'
                                )}
                            >
                                Tất cả
                            </button>
                            {availableBrands.map((brand) => (
                                <button
                                    key={brand}
                                    type="button"
                                    onClick={() => setSelectedBrand(brand)}
                                    className={cn(
                                        'px-3 py-1 rounded-full text-xs font-semibold border transition-colors cursor-pointer',
                                        selectedBrand === brand
                                            ? 'border-[#d70018] bg-red-50 text-[#d70018]'
                                            : 'border-gray-200 bg-white text-gray-600 hover:border-red-200'
                                    )}
                                >
                                    {brand}
                                </button>
                            ))}
                        </div>
                    )}
                </div>

                {isLoading ? (
                    <ProductGridSkeleton count={8} />
                ) : error ? (
                    <div className="bg-white rounded-2xl border border-red-100 p-10 text-center space-y-3">
                        <p className="text-[#d70018] font-semibold">{error}</p>
                        <button
                            type="button"
                            onClick={() => window.location.reload()}
                            className="px-4 py-2 rounded-lg bg-[#d70018] text-white text-sm font-bold cursor-pointer"
                        >
                            Thử tải lại
                        </button>
                    </div>
                ) : products.length === 0 ? (
                    <div className="bg-white rounded-2xl border border-gray-100 p-12 text-center space-y-3">
                        <p className="text-gray-600 font-medium">Không tìm thấy sản phẩm phù hợp với bộ lọc hiện tại.</p>
                        <button
                            type="button"
                            onClick={handleClearAllFilters}
                            className="px-4 py-2 rounded-lg bg-[#d70018] text-white text-sm font-bold cursor-pointer"
                        >
                            Xem tất cả sản phẩm
                        </button>
                    </div>
                ) : (
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-4">
                        {products.map((product) => (
                            <ProductCard key={product.id} product={product} />
                        ))}
                    </div>
                )}
            </section>
        </div>
    );
}

export default function HomePage() {
    return (
        <Suspense
            fallback={
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
                    <ProductGridSkeleton count={8} />
                </div>
            }
        >
            <HomePageContent />
        </Suspense>
    );
}
