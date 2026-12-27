'use client';

import { toast } from 'sonner';
import Link from 'next/link';
import Image from 'next/image';
import { useState, useEffect, useCallback } from 'react';
import { useParams, useRouter } from 'next/navigation';
import {
    ShoppingCart,
    Zap,
    Star,
    ShieldCheck,
    Truck,
    RotateCcw,
    ChevronRight,
    CheckCircle2,
    Radio,
    Minus,
    Plus,
    ShieldAlert,
} from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS, SOCKET_EVENTS } from '@/constants';
import { formatCurrency } from '@/lib/utils';
import { getDiscountPercent, getProductImage } from '@/lib/product-helpers';
import { useCart } from '@/contexts/CartContext';
import { useAuth } from '@/contexts/AuthContext';
import { useSocketEvent } from '@/hooks/useSocket';
import { StockBadge } from '@/components/products/StockBadge';
import { FlashSaleCountdown } from '@/components/home/FlashSaleCountdown';
import { CaptchaModal } from '@/components/security/CaptchaModal';
import { Button, PageSpinner } from '@/components/ui';
import type { Product, StockUpdatedEvent } from '@/types';

export default function ProductDetailPage() {
    const params = useParams();
    const router = useRouter();
    const { addItem } = useCart();
    const { isAuthenticated } = useAuth();
    const productId = Number(params.id);

    const [product, setProduct] = useState<Product | null>(null);
    const [quantity, setQuantity] = useState(1);
    const [isLoading, setIsLoading] = useState(true);
    const [isBuying, setIsBuying] = useState(false);
    const [captchaOpen, setCaptchaOpen] = useState(false);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        const fetchProduct = async () => {
            try {
                const response = await api.get<Product>(API_ENDPOINTS.PRODUCT_DETAIL(productId));
                setProduct(response.data);
            } catch (err) {
                setError('Không tìm thấy sản phẩm');
                console.error(err);
            } finally {
                setIsLoading(false);
            }
        };
        if (productId) fetchProduct();
    }, [productId]);

    useSocketEvent<StockUpdatedEvent>(
        SOCKET_EVENTS.STOCK_UPDATED,
        (event) => {
            if (event.productId === productId) {
                setProduct((prev) =>
                    prev
                        ? {
                            ...prev,
                            availableStock: event.availableStock,
                            reservedStock: event.reservedStock,
                            soldStock: event.soldStock,
                        }
                        : null
                );
            }
        },
        [productId]
    );

    const handleAddToCart = useCallback(() => {
        if (!product) return;
        addItem(product, quantity);
        toast.success(`Đã thêm ${quantity} × "${product.name}" vào giỏ hàng`);
    }, [product, quantity, addItem]);

    const executeBuyNow = useCallback(
        async (captchaHeaders?: Record<string, string>) => {
            if (!product) return;
            if (!isAuthenticated) {
                router.push(`/login?redirect=/products/${product.id}`);
                return;
            }
            setIsBuying(true);
            try {
                const res = await api.post(
                    API_ENDPOINTS.BUY_NOW,
                    {
                        items: [
                            {
                                productId: product.id,
                                campaignItemId: product.campaignItemId ?? undefined,
                                quantity,
                            },
                        ],
                        idempotencyKey: self.crypto.randomUUID(),
                        sourceType: 'BUY_NOW',
                    },
                    captchaHeaders ? { headers: captchaHeaders } : undefined
                );
                toast.success('Đã giữ hàng 10 phút & khởi tạo đơn hàng thành công!');
                router.push(`/checkout?reservationId=${res.data.id}`);
            } catch (err: any) {
                if (err.response?.status === 429 && err.response?.data?.requireCaptcha) {
                    setCaptchaOpen(true);
                }
            } finally {
                setIsBuying(false);
            }
        },
        [product, quantity, isAuthenticated, router]
    );

    if (isLoading) return <PageSpinner />;

    if (error || !product) {
        return (
            <div className="max-w-7xl mx-auto px-4 py-12">
                <div className="bg-white rounded-2xl border border-gray-100 text-center py-14 space-y-4">
                    <p className="text-[#d70018] font-semibold">{error || 'Sản phẩm không tồn tại'}</p>
                    <Button onClick={() => router.push('/')}>Về trang chủ</Button>
                </div>
            </div>
        );
    }

    const imageUrl = getProductImage(product);
    const discount = getDiscountPercent(product.price, product.originalPrice);
    const perUserCap = product.maxQtyPerUser || product.availableStock;
    const maxQuantity = Math.max(0, Math.min(product.availableStock, perUserCap));
    const canBuy = product.availableStock > 0 && quantity <= maxQuantity && !isBuying;
    const specEntries = product.specs ? Object.entries(product.specs) : [];

    return (
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 space-y-6">
            <nav className="flex items-center gap-1.5 text-xs sm:text-sm text-gray-500 flex-wrap">
                <Link href="/" className="hover:text-[#d70018] font-medium">Trang chủ</Link>
                <ChevronRight className="w-4 h-4 text-gray-300" />
                <Link href={`/?category=${encodeURIComponent(product.category)}`} className="hover:text-[#d70018] font-medium">
                    {product.category}
                </Link>
                <ChevronRight className="w-4 h-4 text-gray-300" />
                <span className="text-gray-900 font-semibold truncate max-w-md">{product.name}</span>
            </nav>

            <div className="bg-white rounded-2xl border border-gray-100 shadow-xs p-5 sm:p-8">
                <div className="grid grid-cols-1 lg:grid-cols-12 gap-8">
                    <div className="lg:col-span-5 space-y-4">
                        <div className="relative aspect-square rounded-2xl overflow-hidden bg-white border border-gray-100 p-6">
                            {discount > 0 && (
                                <span className="absolute top-4 left-4 z-10 px-3 py-1 rounded-lg bg-[#d70018] text-white text-sm font-extrabold shadow">
                                    Giảm {discount}%
                                </span>
                            )}
                            {product.brand && (
                                <span className="absolute top-4 right-4 z-10 px-3 py-1 rounded-full bg-gray-100 text-gray-700 text-xs font-bold">
                                    {product.brand}
                                </span>
                            )}
                            <Image src={imageUrl} alt={product.name} fill className="object-contain p-4" priority sizes="(max-width: 1024px) 100vw, 45vw" />
                        </div>

                        <div className="grid grid-cols-3 gap-2.5 text-center">
                            <div className="rounded-xl bg-gray-50 p-3 border border-gray-100">
                                <ShieldCheck className="w-5 h-5 text-[#d70018] mx-auto mb-1" />
                                <div className="text-[11px] font-bold text-gray-800">Chính hãng</div>
                                <div className="text-[10px] text-gray-500">100% nguyên seal</div>
                            </div>
                            <div className="rounded-xl bg-gray-50 p-3 border border-gray-100">
                                <Truck className="w-5 h-5 text-orange-500 mx-auto mb-1" />
                                <div className="text-[11px] font-bold text-gray-800">Giao 2H</div>
                                <div className="text-[10px] text-gray-500">Freeship toàn quốc</div>
                            </div>
                            <div className="rounded-xl bg-gray-50 p-3 border border-gray-100">
                                <RotateCcw className="w-5 h-5 text-emerald-600 mx-auto mb-1" />
                                <div className="text-[11px] font-bold text-gray-800">1 đổi 1</div>
                                <div className="text-[10px] text-gray-500">Trong 30 ngày</div>
                            </div>
                        </div>
                    </div>

                    <div className="lg:col-span-7 flex flex-col gap-5">
                        <div className="space-y-2">
                            <div className="flex flex-wrap items-center gap-2">
                                {product.badge && (
                                    <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full bg-red-50 text-[#d70018] border border-red-200 text-xs font-extrabold">
                                        <Zap className="w-3 h-3 fill-[#d70018]" />
                                        {product.badge}
                                    </span>
                                )}
                                {product.skuCode && (
                                    <span className="text-xs font-mono text-gray-400">SKU: {product.skuCode}</span>
                                )}
                                <span className="text-gray-300">|</span>
                                <span className="inline-flex items-center gap-1 text-xs">
                                    <Star className="w-3.5 h-3.5 fill-amber-400 text-amber-400" />
                                    <strong className="text-gray-900">{Number(product.rating || 4.8).toFixed(1)}</strong>
                                    <span className="text-gray-500">({product.reviewCount || 0} đánh giá)</span>
                                </span>
                            </div>

                            <h1 className="text-2xl sm:text-3xl font-extrabold text-gray-900 leading-tight">
                                {product.name}
                            </h1>
                        </div>

                        <div className="rounded-2xl overflow-hidden border border-red-200">
                            <div className="bg-gradient-to-r from-[#d70018] to-[#ff6b00] px-4 py-2.5 flex flex-wrap items-center justify-between gap-2">
                                <div className="flex items-center gap-1.5 text-white font-extrabold text-xs sm:text-sm uppercase italic">
                                    <Zap className="w-4 h-4 fill-amber-300 text-amber-300" />
                                    <span>{product.campaignName || 'Giá Flash Sale Đặc Biệt'}</span>
                                </div>
                                <div className="flex items-center gap-2">
                                    <span className="text-[11px] text-white/90 font-medium">Kết thúc sau:</span>
                                    <FlashSaleCountdown targetIso={product.campaignEndAt} />
                                </div>
                            </div>
                            <div className="bg-red-50/50 p-4 flex flex-wrap items-baseline gap-3">
                                <span className="text-3xl sm:text-4xl font-extrabold text-[#d70018]">
                                    {formatCurrency(product.price)}
                                </span>
                                {product.originalPrice && Number(product.originalPrice) > Number(product.price) && (
                                    <>
                                        <span className="text-base text-gray-400 line-through">
                                            {formatCurrency(product.originalPrice)}
                                        </span>
                                        <span className="px-2 py-0.5 rounded-md bg-emerald-100 text-emerald-700 text-xs font-bold">
                                            Tiết kiệm {formatCurrency(Number(product.originalPrice) - Number(product.price))}
                                        </span>
                                    </>
                                )}
                            </div>
                        </div>

                        <div className="p-4 bg-gray-50 rounded-2xl border border-gray-200/80 space-y-2">
                            <div className="flex items-center justify-between">
                                <h3 className="text-xs font-extrabold uppercase tracking-wider text-gray-700 flex items-center gap-1.5">
                                    <Radio className="w-3.5 h-3.5 text-emerald-500 animate-pulse" />
                                    Tình trạng tồn kho Realtime
                                </h3>
                                {product.maxQtyPerUser && (
                                    <span className="inline-flex items-center gap-1 text-[11px] font-bold text-amber-700 bg-amber-50 border border-amber-200 px-2 py-0.5 rounded-full">
                                        <ShieldAlert className="w-3 h-3" />
                                        Giới hạn mua: tối đa {product.maxQtyPerUser} suất/TK
                                    </span>
                                )}
                            </div>
                            <StockBadge
                                totalStock={product.totalStock}
                                availableStock={product.availableStock}
                                reservedStock={product.reservedStock}
                                soldStock={product.soldStock}
                                showDetails
                            />
                        </div>

                        <div className="flex flex-wrap items-center gap-4">
                            <span className="text-sm font-bold text-gray-700">Số lượng mua:</span>
                            <div className="inline-flex items-center rounded-xl border border-gray-200 bg-white overflow-hidden">
                                <button
                                    type="button"
                                    onClick={() => setQuantity((q) => Math.max(1, q - 1))}
                                    disabled={quantity <= 1}
                                    className="w-10 h-10 flex items-center justify-center hover:bg-gray-100 disabled:opacity-40 cursor-pointer"
                                >
                                    <Minus className="w-4 h-4" />
                                </button>
                                <span className="w-12 text-center font-extrabold text-gray-900 font-mono">{quantity}</span>
                                <button
                                    type="button"
                                    onClick={() => setQuantity((q) => Math.min(maxQuantity, q + 1))}
                                    disabled={quantity >= maxQuantity}
                                    className="w-10 h-10 flex items-center justify-center hover:bg-gray-100 disabled:opacity-40 cursor-pointer"
                                >
                                    <Plus className="w-4 h-4" />
                                </button>
                            </div>
                            <span className="text-xs text-gray-500">
                                (Tối đa <strong>{maxQuantity}</strong> suất có thể chọn)
                            </span>
                        </div>

                        <div className="flex flex-col sm:flex-row gap-3 pt-1">
                            <button
                                type="button"
                                disabled={!canBuy}
                                onClick={handleAddToCart}
                                className="flex-1 h-12 px-5 rounded-xl border-2 border-[#d70018] text-[#d70018] bg-red-50/40 hover:bg-red-50 font-bold text-sm inline-flex items-center justify-center gap-2 transition-colors disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
                            >
                                <ShoppingCart className="w-4 h-4" />
                                <span>Thêm vào giỏ hàng</span>
                            </button>
                            <button
                                type="button"
                                disabled={!canBuy}
                                onClick={() => executeBuyNow()}
                                className="flex-[1.3] h-12 px-6 rounded-xl bg-gradient-to-r from-[#d70018] to-[#f03813] hover:from-[#b30014] hover:to-[#d70018] text-white font-extrabold text-sm shadow-md inline-flex items-center justify-center gap-2 transition-all disabled:from-gray-400 disabled:to-gray-400 disabled:cursor-not-allowed cursor-pointer"
                            >
                                <Zap className="w-4 h-4 fill-amber-300 text-amber-300" />
                                <span>
                                    {isBuying
                                        ? 'Đang giữ hàng & tạo đơn...'
                                        : product.availableStock <= 0
                                            ? 'Đã hết hàng'
                                            : 'Mua ngay · Giữ chỗ 10 phút'}
                                </span>
                            </button>
                        </div>

                        <div className="rounded-xl bg-emerald-50/70 border border-emerald-100 p-3.5 text-xs text-emerald-900 space-y-1.5">
                            <div className="flex items-center gap-2">
                                <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                                <span>Đơn giá khuyến mãi được <strong>chốt cố định</strong> ngay khi giữ chỗ thành công.</span>
                            </div>
                            <div className="flex items-center gap-2">
                                <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                                <span>Tự động hoàn kho ngay lập tức nếu hủy hoặc hết 10 phút giữ hàng.</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                <div className="lg:col-span-7 bg-white rounded-2xl border border-gray-100 shadow-xs p-6 space-y-3">
                    <h2 className="text-lg font-extrabold text-gray-900 border-b border-gray-100 pb-3">Đặc điểm nổi bật</h2>
                    <p className="text-sm text-gray-700 leading-relaxed">
                        {product.description || 'Sản phẩm chính hãng phân phối tại EFSS với chính sách bảo hành đầy đủ.'}
                    </p>
                </div>

                <div className="lg:col-span-5 bg-white rounded-2xl border border-gray-100 shadow-xs p-6 space-y-3">
                    <h2 className="text-lg font-extrabold text-gray-900 border-b border-gray-100 pb-3">Thông số kỹ thuật</h2>
                    {specEntries.length > 0 ? (
                        <div className="divide-y divide-gray-100 text-sm">
                            {specEntries.map(([key, val], idx) => (
                                <div key={key} className={`py-2.5 px-2 grid grid-cols-5 gap-2 rounded ${idx % 2 === 0 ? 'bg-gray-50/70' : ''}`}>
                                    <span className="col-span-2 text-gray-500 font-medium">{key}</span>
                                    <span className="col-span-3 text-gray-900 font-semibold">{val}</span>
                                </div>
                            ))}
                        </div>
                    ) : (
                        <p className="text-sm text-gray-500">Đang cập nhật thông số chi tiết.</p>
                    )}
                </div>
            </div>

            <CaptchaModal
                open={captchaOpen}
                onClose={() => setCaptchaOpen(false)}
                onSolved={(token, answer) => {
                    setCaptchaOpen(false);
                    executeBuyNow({ 'X-Captcha-Token': token, 'X-Captcha-Answer': answer });
                }}
            />
        </div>
    );
}
