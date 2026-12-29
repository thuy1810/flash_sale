/**
 * Định nghĩa toàn bộ kiểu dữ liệu TypeScript cho giao diện EFSS Flash Sale.
 * Tên trường JSON khớp 100% với hợp đồng REST API của máy chủ Spring Boot.
 */

export type VaiTroNguoiDung = 'BUYER' | 'MERCHANDISER' | 'SALES_SUPPORT' | 'OPERATIONS' | 'ADMIN';

export interface NguoiDung {
    id: number;
    email: string;
    name: string;
    fullName?: string;
    role: VaiTroNguoiDung;
    twoFactorEnabled?: boolean;
    isActive?: boolean;
    failedLoginAttempts?: number;
    lockedUntil?: string | null;
    createdAt: string;
}

export interface PhanHoiXacThuc {
    requiresTwoFactor?: boolean;
    challengeToken?: string;
    devOtpHint?: string;
    message?: string;
    accessToken?: string;
    refreshToken?: string;
    user: NguoiDung;
}

export interface ThongTinDangNhap {
    email: string;
    password: string;
    otpCode?: string;
}

export interface DuLieuDangKy {
    email: string;
    password: string;
    name: string;
    twoFactorEnabled?: boolean;
}

export interface ThuThachCaptcha {
    captchaToken: string;
    question: string;
    expiresInSeconds: number;
}

export interface ChienDich {
    id: number;
    campaignName: string;
    slug: string;
    startAt: string;
    endAt: string;
    status: 'UPCOMING' | 'ACTIVE' | 'ENDED' | 'CANCELLED';
    isCombinable: boolean;
    bannerDesktopUrl?: string | null;
    bannerMobileUrl?: string | null;
    createdBy: number;
    createdAt: string;
    itemCount: number;
}

export interface SanPham {
    id: number;
    campaignItemId?: number | null;
    campaignId?: number | null;
    campaignName?: string | null;
    campaignStatus?: string | null;
    campaignStartAt?: string | null;
    campaignEndAt?: string | null;
    skuCode?: string;
    name: string;
    category: string;
    brand: string;
    supplierCode?: string;
    supplierName?: string;
    price: number;
    originalPrice?: number | null;
    safetyFloorPrice?: number | null;
    maxQtyPerUser?: number;
    imageUrl?: string | null;
    description?: string | null;
    specs?: Record<string, string> | null;
    rating?: number;
    reviewCount?: number;
    badge?: string | null;
    isFlashSale?: boolean;
    totalStock: number;
    availableStock: number;
    reservedStock: number;
    soldStock: number;
    masterStock?: number;
    createdAt: string;
    updatedAt: string;
}

export interface TongHopDanhMuc {
    category: string;
    count: number;
    minPrice: number;
}

export interface ThongKeCuaHang {
    totalProducts: number;
    flashSaleCount: number;
    totalAvailableStock: number;
    totalReservedStock: number;
    totalSoldStock: number;
}

export interface ThongKeBoDem {
    backend: string;
    redisEnabled: boolean;
    redisHealthy: boolean;
    hits: number;
    misses: number;
    hitRatePercent: number;
}

export interface TrangThaiNgatMach {
    name?: string;
    state: string;
    failureRate: number;
    failedCalls?: number;
    successfulCalls?: number;
    forceGatewayOutage?: boolean;
    artificialDelayMs?: number;
}

export interface TongQuanQuanTri {
    totalRevenue: number;
    totalOrders: number;
    paidOrdersCount: number;
    pendingOrdersCount: number;
    activeReservationsCount: number;
    totalReservations: number;
    totalProducts: number;
    lowStockCount: number;
    outOfStockCount: number;
    totalAvailableStock: number;
    totalReservedStock: number;
    totalSoldStock: number;
    totalUsers: number;
    cache?: ThongKeBoDem;
    paymentCircuitBreaker?: TrangThaiNgatMach;
}

export interface MucGioHang {
    product: SanPham;
    quantity: number;
}

export enum TrangThaiGiuHang {
    ACTIVE = 'ACTIVE',
    COMPLETED = 'COMPLETED',
    EXPIRED = 'EXPIRED',
    CANCELLED = 'CANCELLED',
}

export interface MucGiuHang {
    id: number;
    productId: number;
    campaignItemId?: number;
    quantity: number;
    lockedUnitPrice?: number;
    originalUnitPrice?: number;
    product?: SanPham;
}

export interface PhienGiuHang {
    id: number;
    orderId?: number;
    userId: number;
    user?: {
        id: number;
        name: string;
        email: string;
    } | null;
    status: TrangThaiGiuHang;
    expiresAt: string;
    items: MucGiuHang[];
    order?: DonHang | null;
    createdAt: string;
}

export enum TrangThaiDonHang {
    PENDING_PAYMENT = 'PENDING_PAYMENT',
    PAID = 'PAID',
    CANCELLED = 'CANCELLED',
    EXPIRED = 'EXPIRED',
    FAILED = 'FAILED',
}

export interface MucDonHang {
    id: number;
    productId: number;
    campaignItemId?: number;
    skuCode?: string;
    productName?: string;
    quantity: number;
    originalUnitPrice?: number;
    lockedUnitPrice?: number;
    product?: SanPham;
}

export interface DonHang {
    id: number;
    orderCode?: string;
    userId: number;
    user?: {
        id: number;
        name: string;
        email: string;
        role?: string;
    } | null;
    reservationId?: number;
    purchaseRequestId?: number;
    status: TrangThaiDonHang;
    totalAmount: number;
    discountAmount?: number;
    paymentExpiresAt?: string;
    paymentDeadline?: string;
    items: MucDonHang[];
    createdAt: string;
    paidAt?: string;
}

export interface NhatKyKiemToan {
    id: number;
    campaignId?: number | null;
    action: string;
    resourceType: string;
    resourceId: string;
    userId: number;
    user?: {
        id: number;
        name: string;
        email: string;
        role?: string;
    };
    oldData?: string | null;
    newData?: string | null;
    note?: string;
    createdAt: string;
}

export interface SuKienCapNhatTonKho {
    productId: number;
    campaignItemId?: number;
    availableStock: number;
    reservedStock: number;
    soldStock: number;
    timestamp: string;
}
