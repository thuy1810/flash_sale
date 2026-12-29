/**
 * Các hằng số và cấu hình địa chỉ API / WebSocket cho giao diện EFSS Flash Sale.
 */

const DIA_CHI_API_MOI_TRUONG = process.env.NEXT_PUBLIC_API_URL || '';
const DIA_CHI_WS_MOI_TRUONG = process.env.NEXT_PUBLIC_WS_URL || '';

/**
 * Xác định địa chỉ máy chủ API gốc:
 * - Chạy phát triển cục bộ (localhost:3000): gọi trực tiếp http://localhost:3001
 * - Chạy qua cổng hợp nhất hoặc tên miền HTTPS: dùng cùng nguồn ('') để tránh lỗi CORS.
 */
export function layDiaChiApiGoc(): string {
    if (typeof window !== 'undefined') {
        const { hostname, port } = window.location;
        const laMayCucBo = (hostname === 'localhost' || hostname === '127.0.0.1') && port === '3000';
        if (!laMayCucBo) {
            return '';
        }
        return DIA_CHI_API_MOI_TRUONG || 'http://localhost:3001';
    }
    return DIA_CHI_API_MOI_TRUONG || 'http://localhost:3001';
}

/** Xác định địa chỉ kết nối WebSocket thời gian thực (/ws/events). */
export function layDiaChiWebSocket(): string {
    if (typeof window !== 'undefined') {
        const { protocol, host, hostname, port } = window.location;
        const laMayCucBo = (hostname === 'localhost' || hostname === '127.0.0.1') && port === '3000';
        if (!laMayCucBo) {
            const giaoThucWs = protocol === 'https:' ? 'wss:' : 'ws:';
            return `${giaoThucWs}//${host}/ws/events`;
        }
        return DIA_CHI_WS_MOI_TRUONG || 'ws://localhost:3001/ws/events';
    }
    return DIA_CHI_WS_MOI_TRUONG || 'ws://localhost:3001/ws/events';
}

export const DIA_CHI_API_GOC = DIA_CHI_API_MOI_TRUONG || 'http://localhost:3001';

export const DIA_CHI_WEBSOCKET =
    DIA_CHI_WS_MOI_TRUONG || `${DIA_CHI_API_GOC.replace(/^http/, 'ws')}/ws/events`;

/** Danh sách toàn bộ điểm cuối REST API của hệ thống EFSS. */
export const DIEM_CUOI_API = {
    // Hệ thống & Bảo mật
    GIO_MAY_CHU: '/api/system/server-time',
    CAPTCHA: '/api/auth/captcha',

    // Xác thực & 2FA OTP
    DANG_NHAP: '/api/auth/login',
    XAC_MINH_HAI_LOP: '/api/auth/verify-2fa',
    DANG_KY: '/api/auth/register',
    LAM_MOI_TOKEN: '/api/auth/refresh',
    DANG_XUAT: '/api/auth/logout',
    HO_SO_CA_NHAN: '/api/auth/profile',

    // Gian hàng Sản phẩm & Chiến dịch
    SAN_PHAM: '/api/products',
    DANH_MUC_SAN_PHAM: '/api/products/categories',
    THONG_KE_SAN_PHAM: '/api/products/stats',
    CHI_TIET_SAN_PHAM: (maSanPham: number) => `/api/products/${maSanPham}`,
    CHIEN_DICH: '/api/campaigns',
    SAN_PHAM_CHIEN_DICH: (maChienDich: number) => `/api/campaigns/${maChienDich}/items`,

    // Mua hàng, Giữ chỗ 10 phút & Đơn hàng
    MUA_NGAY: '/api/purchase/buy-now',
    THANH_TOAN_GIO_HANG: '/api/purchase/checkout-cart',
    PHIEN_GIU_HANG: '/api/reservations',
    CHI_TIET_GIU_HANG: (maPhienGiu: number) => `/api/reservations/${maPhienGiu}`,
    HUY_GIU_HANG: (maPhienGiu: number) => `/api/reservations/${maPhienGiu}/cancel`,
    DON_HANG: '/api/orders',
    THANH_TOAN_DON_HANG: (maDonHang: number) => `/api/orders/${maDonHang}/pay`,
    HUY_DON_HANG: (maDonHang: number) => `/api/orders/${maDonHang}/cancel`,

    // Giả lập Cổng thanh toán & Ngắt mạch (Circuit Breaker)
    TRANG_THAI_NGAT_MACH: '/api/payments/circuit-breaker/status',
    CAU_HINH_GIA_LAP_THANH_TOAN: '/api/payments/mock-config',

    // Cổng Quản trị & Vận hành nội bộ (RBAC 5 vai trò)
    TONG_QUAN_QUAN_TRI: '/api/admin/dashboard',
    GIAM_SAT_HE_THONG: '/api/admin/monitoring',
    QUAN_TRI_DON_HANG: '/api/admin/orders',
    QUAN_TRI_GIU_HANG: '/api/admin/reservations',
    NHAT_KY_KIEM_TOAN: '/api/admin/audit-logs',
    QUAN_TRI_SAN_PHAM: '/api/admin/products',
    QUAN_TRI_SAN_PHAM_GOC: '/api/admin/master-products',
    CHI_TIET_SAN_PHAM_GOC: (maSanPham: number) => `/api/admin/master-products/${maSanPham}`,
    NHAP_THEM_KHO_SAN_PHAM: (maSanPham: number) => `/api/admin/products/${maSanPham}/restock`,
    QUAN_TRI_CHIEN_DICH: '/api/admin/campaigns',
    CHI_TIET_CHIEN_DICH: (maChienDich: number) => `/api/admin/campaigns/${maChienDich}`,
    GIA_HAN_CHIEN_DICH: (maChienDich: number) => `/api/admin/campaigns/${maChienDich}/extend`,
    HUY_KHAN_CAP_CHIEN_DICH: (maChienDich: number) => `/api/admin/campaigns/${maChienDich}/emergency-cancel`,
    MUC_CHIEN_DICH: (maChienDich: number) => `/api/admin/campaigns/${maChienDich}/items`,
    THEM_MUC_THEO_DANH_MUC: (maChienDich: number) => `/api/admin/campaigns/${maChienDich}/items/by-category`,
    NHAP_EXCEL_MUC_CHIEN_DICH: (maChienDich: number) => `/api/admin/campaigns/${maChienDich}/items/import-excel`,
    CHI_TIET_MUC_CHIEN_DICH: (maChienDich: number, maMuc: number) => `/api/admin/campaigns/${maChienDich}/items/${maMuc}`,
    QUAN_TRI_NGUOI_DUNG: '/api/admin/users',
    CHI_TIET_NGUOI_DUNG: (maNguoiDung: number) => `/api/admin/users/${maNguoiDung}`,
    MO_KHOA_NGUOI_DUNG: (maNguoiDung: number) => `/api/admin/users/${maNguoiDung}/unlock`,
    QUET_DON_QUA_HAN: '/api/admin/operations/sweep-expired',

    // Báo cáo & Đối soát kho
    TONG_HOP_BAO_CAO: '/api/reporting/summary',
    DOI_SOAT_TON_KHO: '/api/reporting/reconcile',
    XUAT_BAO_CAO: '/api/reporting/export',
} as const;

/** Các tên sự kiện đẩy thời gian thực qua WebSocket. */
export const SU_KIEN_WEBSOCKET = {
    CAP_NHAT_TON_KHO: 'stock_updated',
    CAP_NHAT_CHIEN_DICH: 'campaign_updated',
    TAO_GIU_HANG: 'reservation_created',
    GIU_HANG_HET_HAN: 'reservation_expired',
    NHA_GIU_HANG: 'reservation_released',
    TAO_DON_HANG: 'order_created',
    DON_DA_THANH_TOAN: 'order_paid',
    DON_HET_HAN: 'order_expired',
    DON_DA_HUY: 'order_cancelled',
} as const;

export const THOI_HAN_GIU_HANG_PHUT = 10;

export const KHOA_LUU_TRU = {
    MA_TRUY_CAP: 'flash_sale_token',
    GIO_HANG: 'flash_sale_cart',
} as const;

export const NHAN_VAI_TRO: Record<string, string> = {
    BUYER: 'Khách hàng',
    MERCHANDISER: 'KD Flash Sale',
    SALES_SUPPORT: 'Hỗ trợ bán hàng',
    OPERATIONS: 'Vận hành Kho & Đơn',
    ADMIN: 'Quản trị viên',
};
