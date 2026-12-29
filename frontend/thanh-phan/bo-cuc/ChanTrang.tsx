import Link from 'next/link';
import {
    ShieldCheck,
    Truck,
    RotateCcw,
    Headphones,
    Zap,
    Lock,
    Radio,
    Clock,
} from 'lucide-react';
import { DANH_MUC_SAN_PHAM } from '@/thu-vien/troGiupSanPham';

/**
 * Chân trang gian hàng EFSS Flash Sale gồm dải cam kết chất lượng,
 * liên kết danh mục, tiện ích mua sắm và công nghệ bảo vệ giao dịch.
 */
export function ChanTrang() {
    return (
        <footer className="mt-14 bg-white border-t border-gray-200">
            {/* Dải cam kết dịch vụ */}
            <div className="border-b border-gray-100 bg-gradient-to-r from-red-50/70 via-white to-orange-50/70">
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 grid grid-cols-2 lg:grid-cols-4 gap-4">
                    <div className="flex items-center gap-3 p-3 rounded-xl bg-white border border-gray-100 shadow-xs">
                        <div className="w-10 h-10 rounded-full bg-red-50 text-[#d70018] flex items-center justify-center shrink-0">
                            <ShieldCheck className="w-5 h-5" />
                        </div>
                        <div>
                            <div className="text-sm font-bold text-gray-900">100% Chính hãng</div>
                            <div className="text-xs text-gray-500">Bảo hành điện tử toàn quốc</div>
                        </div>
                    </div>
                    <div className="flex items-center gap-3 p-3 rounded-xl bg-white border border-gray-100 shadow-xs">
                        <div className="w-10 h-10 rounded-full bg-orange-50 text-orange-600 flex items-center justify-center shrink-0">
                            <Truck className="w-5 h-5" />
                        </div>
                        <div>
                            <div className="text-sm font-bold text-gray-900">Giao siêu tốc 2H</div>
                            <div className="text-xs text-gray-500">Miễn phí nội thành đơn từ 1TR</div>
                        </div>
                    </div>
                    <div className="flex items-center gap-3 p-3 rounded-xl bg-white border border-gray-100 shadow-xs">
                        <div className="w-10 h-10 rounded-full bg-emerald-50 text-emerald-600 flex items-center justify-center shrink-0">
                            <RotateCcw className="w-5 h-5" />
                        </div>
                        <div>
                            <div className="text-sm font-bold text-gray-900">Đổi trả 30 ngày</div>
                            <div className="text-xs text-gray-500">Lỗi 1 đổi 1 nhanh chóng</div>
                        </div>
                    </div>
                    <div className="flex items-center gap-3 p-3 rounded-xl bg-white border border-gray-100 shadow-xs">
                        <div className="w-10 h-10 rounded-full bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
                            <Headphones className="w-5 h-5" />
                        </div>
                        <div>
                            <div className="text-sm font-bold text-gray-900">Hỗ trợ 24/7</div>
                            <div className="text-xs text-gray-500">Tổng đài 1900 6868</div>
                        </div>
                    </div>
                </div>
            </div>

            {/* Các cột thông tin chính */}
            <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10 grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8">
                {/* Giới thiệu thương hiệu */}
                <div className="space-y-3">
                    <Link href="/" className="inline-flex items-center gap-2">
                        <div className="w-8 h-8 rounded-lg bg-[#d70018] text-white flex items-center justify-center">
                            <Zap className="w-4 h-4 fill-white" />
                        </div>
                        <span className="text-lg font-extrabold text-gray-900">
                            EF<span className="text-[#d70018]">SS</span>
                        </span>
                    </Link>
                    <p className="text-sm text-gray-500 leading-relaxed">
                        Hệ thống thương mại điện tử Flash Sale chịu tải cao: đảm bảo chống bán vượt tồn kho, giữ chỗ minh bạch và cập nhật số lượng tức thì.
                    </p>
                </div>

                {/* Danh mục nổi bật */}
                <div>
                    <h4 className="text-sm font-bold text-gray-900 uppercase tracking-wide mb-3">
                        Danh mục nổi bật
                    </h4>
                    <ul className="space-y-2 text-sm text-gray-600">
                        {DANH_MUC_SAN_PHAM.map((danhMuc) => (
                            <li key={danhMuc.ten}>
                                <Link
                                    href={`/?category=${encodeURIComponent(danhMuc.ten)}`}
                                    className="hover:text-[#d70018] transition-colors"
                                >
                                    {danhMuc.ten}
                                </Link>
                            </li>
                        ))}
                    </ul>
                </div>

                {/* Liên kết nhanh */}
                <div>
                    <h4 className="text-sm font-bold text-gray-900 uppercase tracking-wide mb-3">
                        Tiện ích mua sắm
                    </h4>
                    <ul className="space-y-2 text-sm text-gray-600">
                        <li>
                            <Link href="/?flashSale=true" className="hover:text-[#d70018] transition-colors">
                                Săn Deal Flash Sale hôm nay
                            </Link>
                        </li>
                        <li>
                            <Link href="/cart" className="hover:text-[#d70018] transition-colors">
                                Giỏ hàng của bạn
                            </Link>
                        </li>
                        <li>
                            <Link href="/reservations" className="hover:text-[#d70018] transition-colors">
                                Theo dõi giữ chỗ &amp; đơn hàng
                            </Link>
                        </li>
                        <li>
                            <Link href="/admin" className="hover:text-[#d70018] transition-colors">
                                Bảng điều khiển Quản trị
                            </Link>
                        </li>
                    </ul>
                </div>

                {/* Công nghệ bảo vệ giao dịch */}
                <div>
                    <h4 className="text-sm font-bold text-gray-900 uppercase tracking-wide mb-3">
                        Công nghệ bảo vệ giao dịch
                    </h4>
                    <ul className="space-y-2.5 text-xs text-gray-600">
                        <li className="flex items-start gap-2">
                            <Lock className="w-4 h-4 text-[#d70018] shrink-0 mt-0.5" />
                            <span>
                                <strong>Cam kết đủ hàng:</strong> Khóa tồn kho tức thì, không bao giờ bán vượt số lượng
                            </span>
                        </li>
                        <li className="flex items-start gap-2">
                            <Clock className="w-4 h-4 text-orange-500 shrink-0 mt-0.5" />
                            <span>
                                <strong>Giữ chỗ thông minh:</strong> Giữ suất ưu tiên 10 phút, tự động hoàn kho khi hết hạn
                            </span>
                        </li>
                        <li className="flex items-start gap-2">
                            <Radio className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
                            <span>
                                <strong>Cập nhật thời gian thực:</strong> Đồng bộ số lượng tồn kho tức thì đa thiết bị
                            </span>
                        </li>
                    </ul>
                </div>
            </div>

            {/* Bản quyền cuối trang */}
            <div className="border-t border-gray-100 bg-gray-50">
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-4 flex flex-col sm:flex-row justify-between items-center gap-2 text-xs text-gray-500">
                    <p>© 2026 EFSS — Hệ thống Thương mại điện tử Flash Sale Realtime.</p>
                    <p>EFSS Flash Sale · Hệ thống Thương mại Điện tử Chính hãng</p>
                </div>
            </div>
        </footer>
    );
}
