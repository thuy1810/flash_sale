import type { Metadata } from 'next';
import { Suspense } from 'react';
import './globals.css';
import { NhaCungCapXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NhaCungCapGioHang } from '@/ngu-canh/NguCanhGioHang';
import { NhaCungCapWebSocket } from '@/ngu-canh/NguCanhWebSocket';
import { ThanhDauTrang } from '@/thanh-phan/bo-cuc/ThanhDauTrang';
import { ChanTrang } from '@/thanh-phan/bo-cuc/ChanTrang';
import { ThongBaoNoi } from '@/thanh-phan/giao-dien';

export const metadata: Metadata = {
    title: 'EFSS — Hệ thống Flash Sale Điện máy & Công nghệ Chính hãng',
    description:
        'Sàn thương mại điện tử Flash Sale giá sốc chịu tải cao: Chống Oversell Pessimistic Locking, Giữ chỗ 10 phút, Cập nhật tồn kho Realtime WebSocket.',
};

/** Bố cục gốc bọc toàn bộ ứng dụng với các nhà cung cấp WebSocket, Xác thực và Giỏ hàng. */
export default function BoCucGoc({
    children,
}: Readonly<{
    children: React.ReactNode;
}>) {
    return (
        <html lang="vi">
            <body className="font-sans antialiased min-h-screen flex flex-col bg-[#f4f6f8] text-gray-900">
                <NhaCungCapWebSocket>
                    <NhaCungCapXacThuc>
                        <NhaCungCapGioHang>
                            <Suspense fallback={<div className="h-[108px] bg-[#d70018]" />}>
                                <ThanhDauTrang />
                            </Suspense>
                            <main className="flex-1">{children}</main>
                            <ChanTrang />
                            <ThongBaoNoi position="top-right" richColors />
                        </NhaCungCapGioHang>
                    </NhaCungCapXacThuc>
                </NhaCungCapWebSocket>
            </body>
        </html>
    );
}
