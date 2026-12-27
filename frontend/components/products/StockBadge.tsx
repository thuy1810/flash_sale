import { Flame, Lock, CheckCircle2, Package } from 'lucide-react';
import { cn } from '@/lib/utils';

interface StockBadgeProps {
    totalStock?: number;
    availableStock: number;
    reservedStock: number;
    soldStock: number;
    showDetails?: boolean;
    className?: string;
}

/**
 * Hiển thị thanh tiến độ Flash Sale & tình trạng tồn kho Realtime
 */
export function StockBadge({
    totalStock,
    availableStock,
    reservedStock,
    soldStock,
    showDetails = false,
    className,
}: StockBadgeProps) {
    const computedTotal = totalStock && totalStock > 0
        ? totalStock
        : availableStock + reservedStock + soldStock;

    const claimed = soldStock + reservedStock;
    const claimedPercent = computedTotal > 0
        ? Math.min(100, Math.round((claimed / computedTotal) * 100))
        : 0;

    const isOutOfStock = availableStock <= 0;
    const isLowStock = availableStock > 0 && availableStock <= 15;

    if (showDetails) {
        return (
            <div className={cn('space-y-3', className)}>
                {/* Thanh tiến độ tổng */}
                <div>
                    <div className="flex justify-between text-xs font-semibold mb-1.5">
                        <span className="text-[#d70018] flex items-center gap-1">
                            <Flame className="w-3.5 h-3.5 fill-[#ff6b00] text-[#d70018]" />
                            {isOutOfStock
                                ? 'Đã cháy hàng'
                                : isLowStock
                                    ? `Sắp hết! Chỉ còn ${availableStock} suất`
                                    : `Đã bán ${soldStock}/${computedTotal} suất`}
                        </span>
                        <span className="text-gray-500">{claimedPercent}%</span>
                    </div>
                    <div className="h-2.5 w-full rounded-full bg-red-100 overflow-hidden">
                        <div
                            className="h-full rounded-full bg-gradient-to-r from-[#d70018] to-[#ff7a00] transition-all duration-500"
                            style={{ width: `${Math.max(claimedPercent, isOutOfStock ? 100 : 8)}%` }}
                        />
                    </div>
                </div>

                {/* 3 ô thông số Realtime */}
                <div className="grid grid-cols-3 gap-2 text-center">
                    <div className="rounded-lg bg-emerald-50 border border-emerald-100 p-2.5">
                        <div className="flex items-center justify-center gap-1 text-[11px] text-emerald-700 font-medium">
                            <Package className="w-3 h-3" />
                            <span>Có sẵn</span>
                        </div>
                        <div className="text-lg font-extrabold text-emerald-700 font-mono mt-0.5">
                            {availableStock}
                        </div>
                    </div>
                    <div className="rounded-lg bg-amber-50 border border-amber-100 p-2.5">
                        <div className="flex items-center justify-center gap-1 text-[11px] text-amber-700 font-medium">
                            <Lock className="w-3 h-3" />
                            <span>Đang giữ</span>
                        </div>
                        <div className="text-lg font-extrabold text-amber-700 font-mono mt-0.5">
                            {reservedStock}
                        </div>
                    </div>
                    <div className="rounded-lg bg-red-50 border border-red-100 p-2.5">
                        <div className="flex items-center justify-center gap-1 text-[11px] text-[#d70018] font-medium">
                            <CheckCircle2 className="w-3 h-3" />
                            <span>Đã bán</span>
                        </div>
                        <div className="text-lg font-extrabold text-[#d70018] font-mono mt-0.5">
                            {soldStock}
                        </div>
                    </div>
                </div>
            </div>
        );
    }

    // Compact Flash Sale flame progress bar cho ProductCard
    return (
        <div className={cn('space-y-1', className)}>
            <div className="relative h-5 w-full rounded-full bg-red-300/80 overflow-hidden border border-red-300">
                <div
                    className={cn(
                        'h-full rounded-full transition-all duration-500',
                        isOutOfStock
                            ? 'bg-gray-500'
                            : 'bg-gradient-to-r from-[#d70018] via-[#ef3324] to-[#ff7a00]'
                    )}
                    style={{ width: `${isOutOfStock ? 100 : Math.max(claimedPercent, 14)}%` }}
                />
                <div className="absolute inset-0 flex items-center justify-center gap-1 text-[11px] font-bold text-white drop-shadow-[0_1px_1.5px_rgba(0,0,0,0.55)] px-2">
                    {!isOutOfStock && <Flame className="w-3 h-3 fill-amber-300 text-amber-200 shrink-0" />}
                    <span className="truncate">
                        {isOutOfStock
                            ? 'Hết hàng'
                            : isLowStock
                                ? `Sắp hết · Còn ${availableStock}`
                                : `Còn ${availableStock} · Đã bán ${soldStock}`}
                    </span>
                </div>
            </div>
            {reservedStock > 0 && !isOutOfStock && (
                <div className="flex items-center justify-between text-[11px] text-amber-700 font-medium px-0.5">
                    <span className="inline-flex items-center gap-1">
                        <Lock className="w-3 h-3" />
                        Đang giữ chỗ: {reservedStock}
                    </span>
                    <span className="text-gray-400">Kho: {computedTotal}</span>
                </div>
            )}
        </div>
    );
}
