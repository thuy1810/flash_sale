'use client';

import { useState } from 'react';
import Link from 'next/link';
import Image from 'next/image';
import { useRouter } from 'next/navigation';
import { toast } from 'sonner';
import { ShoppingCart, Zap, Star, ShieldAlert } from 'lucide-react';
import { formatCurrency } from '@/lib/utils';
import { getDiscountPercent, getProductImage } from '@/lib/product-helpers';
import { useCart } from '@/contexts/CartContext';
import { useAuth } from '@/contexts/AuthContext';
import { api } from '@/lib/api';
import { API_ENDPOINTS } from '@/constants';
import { StockBadge } from './StockBadge';
import { CaptchaModal } from '@/components/security/CaptchaModal';
import type { Product } from '@/types';

interface ProductCardProps {
    product: Product;
}

export function ProductCard({ product }: ProductCardProps) {
    const router = useRouter();
    const { addItem } = useCart();
    const { isAuthenticated } = useAuth();
    const [isBuying, setIsBuying] = useState(false);
    const [captchaOpen, setCaptchaOpen] = useState(false);

    const imageUrl = getProductImage(product);
    const discount = getDiscountPercent(product.price, product.originalPrice);
    const isOutOfStock = product.availableStock <= 0;
    const isNotOpenYet = product.campaignStatus === 'UPCOMING';
    const isEnded = product.campaignStatus === 'ENDED' || product.campaignStatus === 'CANCELLED';
    const canBuy = !isOutOfStock && !isNotOpenYet && !isEnded && !isBuying;
    const ratingValue = product.rating ? Number(product.rating).toFixed(1) : '4.8';

    const handleAddToCart = (e: React.MouseEvent) => {
        e.preventDefault();
        e.stopPropagation();
        addItem(product, 1);
        toast.success(`Đã thêm "${product.name}" vào giỏ hàng`);
    };

    /**
     * NFR-22 & NFR-23: 1-click "Mua ngay" (<= 3 thao tác) + khóa nút ngay lập tức (<= 0.1s) chống bấm trùng.
     */
    const executeBuyNow = async (captchaHeaders?: Record<string, string>) => {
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
                            quantity: 1,
                        },
                    ],
                    idempotencyKey: self.crypto.randomUUID(),
                    sourceType: 'BUY_NOW',
                },
                captchaHeaders ? { headers: captchaHeaders } : undefined
            );
            toast.success('Giữ hàng 10 phút & tạo đơn thành công! Chuyển sang thanh toán...');
            router.push(`/checkout?reservationId=${res.data.id}`);
        } catch (err: any) {
            if (err.response?.status === 429 && err.response?.data?.requireCaptcha) {
                setCaptchaOpen(true);
            }
        } finally {
            setIsBuying(false);
        }
    };

    const handleBuyNow = (e: React.MouseEvent) => {
        e.preventDefault();
        e.stopPropagation();
        if (!canBuy) return;
        executeBuyNow();
    };

    return (
        <>
            <div className="bg-white rounded-xl border border-gray-100 hover:border-red-200 shadow-xs hover:shadow-xl hover:-translate-y-0.5 transition-all duration-200 flex flex-col h-full group overflow-hidden">
                <Link
                    href={`/products/${product.id}`}
                    className="relative block aspect-square bg-white p-4 overflow-hidden border-b border-gray-50"
                >
                    <div className="absolute top-2.5 left-2.5 z-10 flex flex-col gap-1 items-start">
                        {discount > 0 && (
                            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-[#d70018] text-white text-xs font-extrabold shadow-xs">
                                -{discount}%
                            </span>
                        )}
                        {product.badge && (
                            <span className="inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 border border-amber-200 text-[10px] font-bold uppercase tracking-tight">
                                {product.isFlashSale && <Zap className="w-2.5 h-2.5 fill-amber-500 text-amber-600" />}
                                {product.badge}
                            </span>
                        )}
                    </div>

                    {product.brand && (
                        <span className="absolute top-2.5 right-2.5 z-10 px-2 py-0.5 rounded-full bg-gray-100/90 text-gray-600 text-[10px] font-semibold">
                            {product.brand}
                        </span>
                    )}

                    <div className="relative w-full h-full">
                        <Image
                            src={imageUrl}
                            alt={product.name}
                            fill
                            className="object-contain p-2 group-hover:scale-105 transition-transform duration-300"
                            sizes="(max-width: 768px) 50vw, (max-width: 1200px) 33vw, 25vw"
                        />
                    </div>

                    {(isOutOfStock || isEnded || isNotOpenYet) && (
                        <div className="absolute inset-0 bg-white/65 backdrop-blur-[1px] flex items-center justify-center z-20">
                            <span className="px-4 py-1.5 rounded-full bg-gray-900/85 text-white text-xs font-bold uppercase tracking-wider">
                                {isNotOpenYet ? 'Sắp mở bán' : isEnded ? 'Đã kết thúc' : 'Tạm hết hàng'}
                            </span>
                        </div>
                    )}
                </Link>

                <div className="p-3.5 flex flex-col flex-1 gap-2.5">
                    <div className="flex-1 space-y-1.5">
                        <div className="flex items-center justify-between gap-2 text-[11px] font-medium text-gray-400">
                            <span className="truncate">{product.category}</span>
                            {product.maxQtyPerUser && product.maxQtyPerUser <= 10 && (
                                <span className="inline-flex items-center gap-0.5 text-[10px] font-bold text-amber-700 bg-amber-50 px-1.5 py-0.2 rounded shrink-0">
                                    <ShieldAlert className="w-2.5 h-2.5" />
                                    Max {product.maxQtyPerUser}/TK
                                </span>
                            )}
                        </div>

                        <Link href={`/products/${product.id}`} className="block">
                            <h3 className="text-sm font-semibold text-gray-900 group-hover:text-[#d70018] transition-colors line-clamp-2 min-h-[2.5rem] leading-snug">
                                {product.name}
                            </h3>
                        </Link>

                        <div className="flex items-center gap-1.5 text-xs">
                            <div className="flex items-center gap-0.5 text-amber-400">
                                <Star className="w-3.5 h-3.5 fill-amber-400" />
                                <span className="font-bold text-gray-800">{ratingValue}</span>
                            </div>
                            <span className="text-gray-300">|</span>
                            <span className="text-gray-500 text-[11px]">{product.reviewCount || 0} đánh giá</span>
                        </div>

                        <div className="pt-1">
                            <div className="text-lg font-extrabold text-[#d70018] leading-tight">
                                {formatCurrency(product.price)}
                            </div>
                            {product.originalPrice && Number(product.originalPrice) > Number(product.price) && (
                                <div className="flex items-center gap-2 mt-0.5">
                                    <span className="text-xs text-gray-400 line-through">
                                        {formatCurrency(product.originalPrice)}
                                    </span>
                                    <span className="text-[11px] font-semibold text-emerald-600 bg-emerald-50 px-1.5 py-0.2 rounded">
                                        Tiết kiệm {formatCurrency(Number(product.originalPrice) - Number(product.price))}
                                    </span>
                                </div>
                            )}
                        </div>
                    </div>

                    <StockBadge
                        totalStock={product.totalStock}
                        availableStock={product.availableStock}
                        reservedStock={product.reservedStock}
                        soldStock={product.soldStock}
                    />

                    <div className="flex gap-2 pt-1">
                        <button
                            type="button"
                            onClick={handleAddToCart}
                            disabled={!canBuy}
                            title="Thêm vào giỏ hàng"
                            className="inline-flex items-center justify-center gap-1 px-2.5 h-9 rounded-lg border border-[#d70018] text-[#d70018] bg-red-50/40 hover:bg-red-50 text-xs font-bold transition-colors disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
                        >
                            <ShoppingCart className="w-3.5 h-3.5" />
                            <span className="hidden xl:inline">Giỏ</span>
                        </button>
                        <button
                            type="button"
                            onClick={handleBuyNow}
                            disabled={!canBuy}
                            className="flex-1 inline-flex items-center justify-center gap-1 h-9 px-3 rounded-lg bg-[#d70018] hover:bg-[#b30014] text-white text-xs font-bold shadow-xs transition-colors disabled:bg-gray-300 disabled:cursor-not-allowed cursor-pointer"
                        >
                            <Zap className="w-3.5 h-3.5 fill-amber-300 text-amber-300" />
                            <span>
                                {isBuying
                                    ? 'Đang giữ...'
                                    : isNotOpenYet
                                        ? 'Sắp mở'
                                        : isEnded
                                            ? 'Đã đóng'
                                            : isOutOfStock
                                                ? 'Hết hàng'
                                                : 'Mua ngay'}
                            </span>
                        </button>
                    </div>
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
        </>
    );
}
