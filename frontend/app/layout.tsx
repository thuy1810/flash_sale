import type { Metadata } from "next";
import { Suspense } from "react";
import "./globals.css";
import { AuthProvider } from "@/contexts/AuthContext";
import { CartProvider } from "@/contexts/CartContext";
import { SocketProvider } from "@/contexts/SocketContext";
import { Header } from "@/components/layout/Header";
import { Footer } from "@/components/layout/Footer";
import { Toaster } from "@/components/ui";

export const metadata: Metadata = {
  title: "EFSS — Hệ thống Flash Sale Điện máy & Công nghệ Chính hãng",
  description:
    "Sàn thương mại điện tử Flash Sale giá sốc chịu tải cao: Chống Oversell Pessimistic Locking, Giữ chỗ 10 phút, Cập nhật tồn kho Realtime WebSocket.",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="vi">
      <body className="font-sans antialiased min-h-screen flex flex-col bg-[#f4f6f8] text-gray-900">
        <SocketProvider>
          <AuthProvider>
            <CartProvider>
              <Suspense fallback={<div className="h-[108px] bg-[#d70018]" />}>
                <Header />
              </Suspense>
              <main className="flex-1">{children}</main>
              <Footer />
              <Toaster position="top-right" richColors />
            </CartProvider>
          </AuthProvider>
        </SocketProvider>
      </body>
    </html>
  );
}
