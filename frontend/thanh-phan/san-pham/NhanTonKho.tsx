import { Flame, Lock, CheckCircle2, Package } from 'lucide-react';
import { gopLopCss } from '@/thu-vien/tienIch';

export interface ThuocTinhNhanTonKho {
    tongTonKho?: number;
    tonKhoKhaDung: number;
    tonKhoDangGiu: number;
    tonKhoDaBan: number;
    hienChiTiet?: boolean;
    className?: string;
}

/**
 * Hiển thị thanh tiến độ Flash Sale & tình trạng tồn kho thời gian thực.
 */
export function NhanTonKho({
    tongTonKho,
    tonKhoKhaDung,
    tonKhoDangGiu,
    tonKhoDaBan,
    hienChiTiet = false,
    className,
}: ThuocTinhNhanTonKho) {
    const tongTinhToan =
        tongTonKho && tongTonKho > 0
            ? tongTonKho
            : tonKhoKhaDung + tonKhoDangGiu + tonKhoDaBan;

    const daChiemCho = tonKhoDaBan + tonKhoDangGiu;
    const phanTramDaChiem =
        tongTinhToan > 0
            ? Math.min(100, Math.round((daChiemCho / tongTinhToan) * 100))
            : 0;

    const daHetHang = tonKhoKhaDung <= 0;
    const sapHetHang = tonKhoKhaDung > 0 && tonKhoKhaDung <= 15;

    if (hienChiTiet) {
        return (
            <div className={gopLopCss('space-y-3', className)}>
                {/* Thanh tiến độ tổng */}
                <div>
                    <div className="flex justify-between text-xs font-semibold mb-1.5">
                        <span className="text-[#d70018] flex items-center gap-1">
                            <Flame className="w-3.5 h-3.5 fill-[#ff6b00] text-[#d70018]" />
                            {daHetHang
                                ? 'Đã cháy hàng'
                                : sapHetHang
                                    ? `Sắp hết! Chỉ còn ${tonKhoKhaDung} suất`
                                    : `Đã bán ${tonKhoDaBan}/${tongTinhToan} suất`}
                        </span>
                        <span className="text-gray-500">{phanTramDaChiem}%</span>
                    </div>
                    <div className="h-2.5 w-full rounded-full bg-red-100 overflow-hidden">
                        <div
                            className="h-full rounded-full bg-gradient-to-r from-[#d70018] to-[#ff7a00] transition-all duration-500"
                            style={{ width: `${Math.max(phanTramDaChiem, daHetHang ? 100 : 8)}%` }}
                        />
                    </div>
                </div>

                {/* 3 ô thông số tồn kho thời gian thực */}
                <div className="grid grid-cols-3 gap-2 text-center">
                    <div className="rounded-lg bg-emerald-50 border border-emerald-100 p-2.5">
                        <div className="flex items-center justify-center gap-1 text-[11px] text-emerald-700 font-medium">
                            <Package className="w-3 h-3" />
                            <span>Có sẵn</span>
                        </div>
                        <div className="text-lg font-extrabold text-emerald-700 font-mono mt-0.5">
                            {tonKhoKhaDung}
                        </div>
                    </div>
                    <div className="rounded-lg bg-amber-50 border border-amber-100 p-2.5">
                        <div className="flex items-center justify-center gap-1 text-[11px] text-amber-700 font-medium">
                            <Lock className="w-3 h-3" />
                            <span>Đang giữ</span>
                        </div>
                        <div className="text-lg font-extrabold text-amber-700 font-mono mt-0.5">
                            {tonKhoDangGiu}
                        </div>
                    </div>
                    <div className="rounded-lg bg-red-50 border border-red-100 p-2.5">
                        <div className="flex items-center justify-center gap-1 text-[11px] text-[#d70018] font-medium">
                            <CheckCircle2 className="w-3 h-3" />
                            <span>Đã bán</span>
                        </div>
                        <div className="text-lg font-extrabold text-[#d70018] font-mono mt-0.5">
                            {tonKhoDaBan}
                        </div>
                    </div>
                </div>
            </div>
        );
    }

    // Thanh tiến độ Flash Sale thu gọn dùng trên thẻ sản phẩm
    return (
        <div className={gopLopCss('space-y-1', className)}>
            <div className="relative h-5 w-full rounded-full bg-red-300/80 overflow-hidden border border-red-300">
                <div
                    className={gopLopCss(
                        'h-full rounded-full transition-all duration-500',
                        daHetHang
                            ? 'bg-gray-500'
                            : 'bg-gradient-to-r from-[#d70018] via-[#ef3324] to-[#ff7a00]'
                    )}
                    style={{ width: `${daHetHang ? 100 : Math.max(phanTramDaChiem, 14)}%` }}
                />
                <div className="absolute inset-0 flex items-center justify-center gap-1 text-[11px] font-bold text-white drop-shadow-[0_1px_1.5px_rgba(0,0,0,0.55)] px-2">
                    {!daHetHang && <Flame className="w-3 h-3 fill-amber-300 text-amber-200 shrink-0" />}
                    <span className="truncate">
                        {daHetHang
                            ? 'Hết hàng'
                            : sapHetHang
                                ? `Sắp hết · Còn ${tonKhoKhaDung}`
                                : `Còn ${tonKhoKhaDung} · Đã bán ${tonKhoDaBan}`}
                    </span>
                </div>
            </div>
            {tonKhoDangGiu > 0 && !daHetHang && (
                <div className="flex items-center justify-between text-[11px] text-amber-700 font-medium px-0.5">
                    <span className="inline-flex items-center gap-1">
                        <Lock className="w-3 h-3" />
                        Đang giữ chỗ: {tonKhoDangGiu}
                    </span>
                    <span className="text-gray-400">Kho: {tongTinhToan}</span>
                </div>
            )}
        </div>
    );
}
