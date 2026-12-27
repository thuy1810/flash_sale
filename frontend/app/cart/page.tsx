'use client';

import { useState } from 'react';
import { useRouter } from 'next/navigation';
import Link from 'next/link';
import Image from 'next/image';
import { ShoppingBag, Trash2, Lock, ShieldCheck, ArrowLeft, Minus, Plus } from 'lucide-react';
import { useCart } from '@/contexts/CartContext';
import { useAuth } from '@/contexts/AuthContext';
import { api } from '@/lib/api';
import { API_ENDPOINTS } from '@/constants';
import { formatCurrency } from '@/lib/utils';
import { getProductImage } from '@/lib/product-helpers';
import { Button } from '@/components/ui';
import { CaptchaModal } from '@/components/security/CaptchaModal';
import type { Reservation } from '@/types';

export default function CartPage() {
    const router = useRouter();
    const { items, itemCount, totalAmount, updateQuantity, removeItem, clearCart } = useCart();
    const { isAuthenticated } = useAuth();

    const [isReserving, setIsReserving] = useState(false);
    const [captchaOpen, setCaptchaOpen] = useState(false);
    const [error, setError] = useState<string | null>(null);

    const totalSavings = items.reduce((sum, item) => {
        const orig = Number(item.product.originalPrice || item.product.price);
        const diff = Math.max(0, orig - Number(item.product.price));
        return sum + diff * item.quantity;
    }, 0);

    const executeCheckoutCart = async (captchaHeaders?: Record<string, string>) => {
        if (!isAuthenticated) {
            router.push('/login?redirect=/cart');
            return;
        }
        if (items.length === 0) return;

        setError(null);
        setIsReserving(true);
        try {
            const response = await api.post<Reservation>(
                API_ENDPOINTS.CHECKOUT_CART,
                {
                    items: items.map((item) => ({
                        productId: item.product.id,
                        campaignItemId: item.product.campaignItemId ?? undefined,
                        quantity: item.quantity,
                    })),
                    idempotencyKey: self.crypto.randomUUID(),
                    sourceType: 'CART',
                },
                captchaHeaders ? { headers: captchaHeaders } : undefined
            );

            clearCart();
            router.push(`/checkout?reservationId=${response.data.id}`);
        } catch (err: any) {
            if (err.response?.status === 429 && err.response?.data?.requireCaptcha) {
                setCaptchaOpen(true);
            } else {
                setError(err.response?.data?.message || 'Không thể giữ hàng. Vui lòng kiểm tra lại số lượng tồn kho.');
            }
        } finally {
            setIsReserving(false);
        }
    };

    if (items.length === 0) {
        return (
            <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-12">
                <div className="bg-white rounded-2xl border border-gray-100 shadow-xs text-center py-16 px-6 space-y-4">
                    <div className="w-16 h-16 rounded-full bg-red-50 text-[#d70018] flex items-center justify-center mx-auto">
                        <ShoppingBag className="w-8 h-8" />
                    </div>
                    <h1 className="text-xl font-extrabold text-gray-900">Giỏ hàng của bạn đang trống</h1>
                    <p className="text-sm text-gray-500 max-w-md mx-auto">
                        Thêm sản phẩm vào giỏ chưa giữ tồn kho. Bấm đặt mua để khóa suất ưu tiên trong 10 phút!
                    </p>
                    <Button onClick={() => router.push('/')} className="bg-[#d70018] hover:bg-[#b30014] text-white">
                        Khám phá Flash Sale ngay
                    </Button>
                </div>
            </div>
        );
    }

    return (
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 space-y-5">
            <div className="flex items-center justify-between">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        Giỏ hàng của bạn <span className="text-[#d70018]">({itemCount})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Hệ thống sẽ kiểm tra tồn kho, giới hạn mua và giữ suất ưu tiên 10 phút khi bạn bấm đặt mua
                    </p>
                </div>
                <Link href="/" className="inline-flex items-center gap-1.5 text-sm font-semibold text-gray-600 hover:text-[#d70018]">
                    <ArrowLeft className="w-4 h-4" />
                    Tiếp tục mua sắm
                </Link>
            </div>

            {error && (
                <div className="p-3.5 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm font-medium">
                    {error}
                </div>
            )}

            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                <div className="lg:col-span-8 space-y-3">
                    {items.map((item) => (
                        <div key={item.product.id} className="bg-white rounded-2xl border border-gray-100 shadow-xs p-4 flex gap-4 items-center relative">
                            <Link href={`/products/${item.product.id}`} className="relative w-24 h-24 shrink-0 rounded-xl overflow-hidden bg-white border border-gray-100 p-2">
                                <Image src={getProductImage(item.product)} alt={item.product.name} fill className="object-contain p-1" sizes="96px" />
                            </Link>

                            <div className="flex-1 min-w-0 flex flex-col sm:flex-row sm:items-center justify-between gap-4 pr-6">
                                <div className="space-y-1">
                                    <span className="text-[11px] font-semibold text-gray-400">
                                        {item.product.brand} · {item.product.category}
                                    </span>
                                    <Link href={`/products/${item.product.id}`} className="block font-bold text-gray-900 hover:text-[#d70018] line-clamp-2 text-sm sm:text-base">
                                        {item.product.name}
                                    </Link>
                                    <div className="flex items-baseline gap-2">
                                        <span className="text-base font-extrabold text-[#d70018]">
                                            {formatCurrency(item.product.price)}
                                        </span>
                                        {item.product.originalPrice && Number(item.product.originalPrice) > Number(item.product.price) && (
                                            <span className="text-xs text-gray-400 line-through">
                                                {formatCurrency(item.product.originalPrice)}
                                            </span>
                                        )}
                                    </div>
                                    <p className="text-xs text-emerald-600 font-medium">
                                        Kho còn {item.product.availableStock} suất
                                        {item.product.maxQtyPerUser ? ` · Tối đa ${item.product.maxQtyPerUser}/TK` : ''}
                                    </p>
                                </div>

                                <div className="inline-flex items-center rounded-lg border border-gray-200 bg-gray-50 self-start sm:self-center">
                                    <button
                                        type="button"
                                        onClick={() => updateQuantity(item.product.id, item.quantity - 1)}
                                        disabled={item.quantity <= 1}
                                        className="w-8 h-8 flex items-center justify-center hover:bg-gray-200 disabled:opacity-40 rounded-l-lg cursor-pointer"
                                    >
                                        <Minus className="w-3.5 h-3.5" />
                                    </button>
                                    <span className="w-9 text-center font-bold text-sm font-mono">{item.quantity}</span>
                                    <button
                                        type="button"
                                        onClick={() => updateQuantity(item.product.id, item.quantity + 1)}
                                        disabled={item.quantity >= Math.min(item.product.availableStock, item.product.maxQtyPerUser || 999)}
                                        className="w-8 h-8 flex items-center justify-center hover:bg-gray-200 disabled:opacity-40 rounded-r-lg cursor-pointer"
                                    >
                                        <Plus className="w-3.5 h-3.5" />
                                    </button>
                                </div>
                            </div>

                            <button
                                type="button"
                                onClick={() => removeItem(item.product.id)}
                                className="absolute top-3 right-3 p-1.5 rounded-lg text-gray-400 hover:text-[#d70018] hover:bg-red-50 transition-colors cursor-pointer"
                                aria-label="Xóa sản phẩm"
                            >
                                <Trash2 className="w-4 h-4" />
                            </button>
                        </div>
                    ))}
                </div>

                <div className="lg:col-span-4">
                    <div className="bg-white rounded-2xl border border-gray-100 shadow-sm p-5 sticky top-32 space-y-4">
                        <h2 className="text-base font-extrabold text-gray-900 border-b border-gray-100 pb-3">
                            Tóm tắt đơn hàng
                        </h2>

                        <div className="space-y-2.5 text-sm">
                            <div className="flex justify-between text-gray-600">
                                <span>Tổng số lượng</span>
                                <span className="font-semibold text-gray-900">{itemCount} sản phẩm</span>
                            </div>
                            {totalSavings > 0 && (
                                <div className="flex justify-between text-emerald-600">
                                    <span>Tiết kiệm Flash Sale</span>
                                    <span className="font-bold">-{formatCurrency(totalSavings)}</span>
                                </div>
                            )}
                            <div className="flex justify-between text-gray-600">
                                <span>Phí vận chuyển</span>
                                <span className="font-semibold text-emerald-600">Miễn phí</span>
                            </div>
                            <div className="pt-3 border-t border-gray-100 flex justify-between items-baseline">
                                <span className="font-bold text-gray-900">Tổng thanh toán</span>
                                <span className="text-2xl font-extrabold text-[#d70018]">
                                    {formatCurrency(totalAmount)}
                                </span>
                            </div>
                        </div>

                        <Button
                            className="w-full h-12 bg-[#d70018] hover:bg-[#b30014] text-white font-extrabold text-sm rounded-xl shadow-md"
                            size="lg"
                            onClick={() => executeCheckoutCart()}
                            isLoading={isReserving}
                            disabled={isReserving}
                        >
                            <Lock className="w-4 h-4 mr-2" />
                            Giữ hàng &amp; Tạo đơn (10 phút)
                        </Button>

                        <div className="rounded-xl bg-amber-50 border border-amber-100 p-3 text-xs text-amber-900 flex items-start gap-2">
                            <ShieldCheck className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
                            <span>
                                Giữ tồn kho ưu tiên trong 10 phút và chốt cố định đơn giá khuyến mãi cho đơn hàng của bạn.
                            </span>
                        </div>
                    </div>
                </div>
            </div>

            <CaptchaModal
                open={captchaOpen}
                onClose={() => setCaptchaOpen(false)}
                onSolved={(token, answer) => {
                    setCaptchaOpen(false);
                    executeCheckoutCart({ 'X-Captcha-Token': token, 'X-Captcha-Answer': answer });
                }}
            />
        </div>
    );
}
