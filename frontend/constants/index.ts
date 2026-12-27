/**
 * Constants cho EFSS Flash Sale Frontend (Spring Boot 3 + Spring Modulith Backend)
 */

const ENV_API_URL = process.env.NEXT_PUBLIC_API_URL || '';
const ENV_WS_URL = process.env.NEXT_PUBLIC_WS_URL || '';

/**
 * Resolves Backend API base URL:
 * - On direct local dev (localhost:3000 / 127.0.0.1:3000): uses http://localhost:3001 (or NEXT_PUBLIC_API_URL)
 * - On Unified Gateway (:8080) or ANY public HTTPS tunnel / domain: uses same-origin ('') so zero CORS / Mixed Content!
 */
export function getApiBaseUrl(): string {
    if (typeof window !== 'undefined') {
        const { hostname, port } = window.location;
        const isDirectLocalDev = (hostname === 'localhost' || hostname === '127.0.0.1') && port === '3000';
        if (!isDirectLocalDev) {
            return '';
        }
        return ENV_API_URL || 'http://localhost:3001';
    }
    return ENV_API_URL || 'http://localhost:3001';
}

export function getWsEventsUrl(): string {
    if (typeof window !== 'undefined') {
        const { protocol, host, hostname, port } = window.location;
        const isDirectLocalDev = (hostname === 'localhost' || hostname === '127.0.0.1') && port === '3000';
        if (!isDirectLocalDev) {
            const wsProto = protocol === 'https:' ? 'wss:' : 'ws:';
            return `${wsProto}//${host}/ws/events`;
        }
        return ENV_WS_URL || 'ws://localhost:3001/ws/events';
    }
    return ENV_WS_URL || 'ws://localhost:3001/ws/events';
}

export const API_BASE_URL = ENV_API_URL || 'http://localhost:3001';

export const WS_EVENTS_URL =
    ENV_WS_URL || `${API_BASE_URL.replace(/^http/, 'ws')}/ws/events`;

export const API_ENDPOINTS = {
    // System & Security
    SERVER_TIME: '/api/system/server-time',
    CAPTCHA: '/api/auth/captcha',

    // Auth & 2FA
    LOGIN: '/api/auth/login',
    VERIFY_2FA: '/api/auth/verify-2fa',
    REGISTER: '/api/auth/register',
    REFRESH: '/api/auth/refresh',
    LOGOUT: '/api/auth/logout',
    PROFILE: '/api/auth/profile',

    // Storefront Products & Campaigns
    PRODUCTS: '/api/products',
    PRODUCT_CATEGORIES: '/api/products/categories',
    PRODUCT_STATS: '/api/products/stats',
    PRODUCT_DETAIL: (id: number) => `/api/products/${id}`,
    CAMPAIGNS: '/api/campaigns',
    CAMPAIGN_ITEMS: (id: number) => `/api/campaigns/${id}/items`,

    // Unified Purchase, Reservations & Orders
    BUY_NOW: '/api/purchase/buy-now',
    CHECKOUT_CART: '/api/purchase/checkout-cart',
    RESERVATIONS: '/api/reservations',
    RESERVATION_DETAIL: (id: number) => `/api/reservations/${id}`,
    CANCEL_RESERVATION: (id: number) => `/api/reservations/${id}/cancel`,
    ORDERS: '/api/orders',
    PAY_ORDER: (id: number) => `/api/orders/${id}/pay`,
    CANCEL_ORDER: (id: number) => `/api/orders/${id}/cancel`,

    // Payment Mock / Circuit Breaker
    PAYMENT_CIRCUIT_STATUS: '/api/payments/circuit-breaker/status',
    PAYMENT_MOCK_CONFIG: '/api/payments/mock-config',

    // Admin & Internal Portals (5-Role RBAC)
    ADMIN_DASHBOARD: '/api/admin/dashboard',
    ADMIN_MONITORING: '/api/admin/monitoring',
    ADMIN_ORDERS: '/api/admin/orders',
    ADMIN_RESERVATIONS: '/api/admin/reservations',
    ADMIN_AUDIT_LOGS: '/api/admin/audit-logs',
    ADMIN_PRODUCTS: '/api/admin/products',
    ADMIN_MASTER_PRODUCTS: '/api/admin/master-products',
    ADMIN_MASTER_PRODUCT_DETAIL: (id: number) => `/api/admin/master-products/${id}`,
    ADMIN_PRODUCT_RESTOCK: (id: number) => `/api/admin/products/${id}/restock`,
    ADMIN_CAMPAIGNS: '/api/admin/campaigns',
    ADMIN_CAMPAIGN_DETAIL: (id: number) => `/api/admin/campaigns/${id}`,
    ADMIN_CAMPAIGN_EXTEND: (id: number) => `/api/admin/campaigns/${id}/extend`,
    ADMIN_CAMPAIGN_CANCEL: (id: number) => `/api/admin/campaigns/${id}/emergency-cancel`,
    ADMIN_CAMPAIGN_ITEMS: (id: number) => `/api/admin/campaigns/${id}/items`,
    ADMIN_CAMPAIGN_ITEMS_BY_CATEGORY: (id: number) => `/api/admin/campaigns/${id}/items/by-category`,
    ADMIN_CAMPAIGN_ITEMS_IMPORT_EXCEL: (id: number) => `/api/admin/campaigns/${id}/items/import-excel`,
    ADMIN_CAMPAIGN_ITEM_DETAIL: (campaignId: number, itemId: number) => `/api/admin/campaigns/${campaignId}/items/${itemId}`,
    ADMIN_USERS: '/api/admin/users',
    ADMIN_USER_DETAIL: (id: number) => `/api/admin/users/${id}`,
    ADMIN_USER_UNLOCK: (id: number) => `/api/admin/users/${id}/unlock`,
    ADMIN_SWEEP_EXPIRED: '/api/admin/operations/sweep-expired',

    // Reporting & Reconciliation
    REPORTING_SUMMARY: '/api/reporting/summary',
    REPORTING_RECONCILE: '/api/reporting/reconcile',
    REPORTING_EXPORT: '/api/reporting/export',
} as const;

export const SOCKET_EVENTS = {
    STOCK_UPDATED: 'stock_updated',
    CAMPAIGN_UPDATED: 'campaign_updated',
    RESERVATION_CREATED: 'reservation_created',
    RESERVATION_EXPIRED: 'reservation_expired',
    RESERVATION_RELEASED: 'reservation_released',
    ORDER_CREATED: 'order_created',
    ORDER_PAID: 'order_paid',
    ORDER_EXPIRED: 'order_expired',
    ORDER_CANCELLED: 'order_cancelled',
} as const;

export const RESERVATION_TTL_MINUTES = 10;

export const STORAGE_KEYS = {
    ACCESS_TOKEN: 'flash_sale_token',
    CART: 'flash_sale_cart',
} as const;

export const ROLE_LABELS: Record<string, string> = {
    BUYER: 'Khách hàng',
    MERCHANDISER: 'KD Flash Sale',
    SALES_SUPPORT: 'Hỗ trợ bán hàng',
    OPERATIONS: 'Vận hành Kho & Đơn',
    ADMIN: 'Quản trị viên',
};
