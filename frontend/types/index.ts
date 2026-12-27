/**
 * TypeScript Types cho EFSS Flash Sale Frontend
 */

export type UserRole = 'BUYER' | 'MERCHANDISER' | 'SALES_SUPPORT' | 'OPERATIONS' | 'ADMIN';

export interface User {
    id: number;
    email: string;
    name: string;
    fullName?: string;
    role: UserRole;
    twoFactorEnabled?: boolean;
    isActive?: boolean;
    failedLoginAttempts?: number;
    lockedUntil?: string | null;
    createdAt: string;
}

export interface AuthResponse {
    requiresTwoFactor?: boolean;
    challengeToken?: string;
    devOtpHint?: string;
    message?: string;
    accessToken?: string;
    refreshToken?: string;
    user: User;
}

export interface LoginCredentials {
    email: string;
    password: string;
    otpCode?: string;
}

export interface RegisterData {
    email: string;
    password: string;
    name: string;
    twoFactorEnabled?: boolean;
}

export interface CaptchaChallenge {
    captchaToken: string;
    question: string;
    expiresInSeconds: number;
}

export interface Campaign {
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

export interface Product {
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

export interface CategorySummary {
    category: string;
    count: number;
    minPrice: number;
}

export interface StoreStats {
    totalProducts: number;
    flashSaleCount: number;
    totalAvailableStock: number;
    totalReservedStock: number;
    totalSoldStock: number;
}

export interface CacheStats {
    backend: string;
    redisEnabled: boolean;
    redisHealthy: boolean;
    hits: number;
    misses: number;
    hitRatePercent: number;
}

export interface CircuitBreakerStatus {
    name?: string;
    state: string;
    failureRate: number;
    failedCalls?: number;
    successfulCalls?: number;
    forceGatewayOutage?: boolean;
    artificialDelayMs?: number;
}

export interface AdminDashboardSummary {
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
    cache?: CacheStats;
    paymentCircuitBreaker?: CircuitBreakerStatus;
}

export interface CartItem {
    product: Product;
    quantity: number;
}

export enum ReservationStatus {
    ACTIVE = 'ACTIVE',
    COMPLETED = 'COMPLETED',
    EXPIRED = 'EXPIRED',
    CANCELLED = 'CANCELLED',
}

export interface ReservationItem {
    id: number;
    productId: number;
    campaignItemId?: number;
    quantity: number;
    lockedUnitPrice?: number;
    originalUnitPrice?: number;
    product?: Product;
}

export interface Reservation {
    id: number;
    orderId?: number;
    userId: number;
    user?: {
        id: number;
        name: string;
        email: string;
    } | null;
    status: ReservationStatus;
    expiresAt: string;
    items: ReservationItem[];
    order?: Order | null;
    createdAt: string;
}

export enum OrderStatus {
    PENDING_PAYMENT = 'PENDING_PAYMENT',
    PAID = 'PAID',
    CANCELLED = 'CANCELLED',
    EXPIRED = 'EXPIRED',
    FAILED = 'FAILED',
}

export interface OrderItem {
    id: number;
    productId: number;
    campaignItemId?: number;
    skuCode?: string;
    productName?: string;
    quantity: number;
    originalUnitPrice?: number;
    lockedUnitPrice?: number;
    product?: Product;
}

export interface Order {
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
    status: OrderStatus;
    totalAmount: number;
    discountAmount?: number;
    paymentExpiresAt?: string;
    paymentDeadline?: string;
    items: OrderItem[];
    createdAt: string;
    paidAt?: string;
}

export interface AuditLog {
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

export interface StockUpdatedEvent {
    productId: number;
    campaignItemId?: number;
    availableStock: number;
    reservedStock: number;
    soldStock: number;
    timestamp: string;
}
