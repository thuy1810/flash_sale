import type { SanPham } from '@/kieu-du-lieu';

/** Danh sách 6 ngành hàng tiêu biểu trên gian hàng EFSS Flash Sale. */
export const DANH_MUC_SAN_PHAM = [
    {
        ten: 'Điện thoại & Tablet',
        tenNgan: 'Điện thoại',
        moTaNgan: 'iPhone, Samsung, iPad chính hãng',
        khoaBieuTuong: 'smartphone' as const,
    },
    {
        ten: 'Điện máy & Tivi',
        tenNgan: 'Điện máy',
        moTaNgan: 'Tivi OLED, Máy giặt, Điều hòa',
        khoaBieuTuong: 'tv' as const,
    },
    {
        ten: 'Gia dụng nhà bếp',
        tenNgan: 'Gia dụng',
        moTaNgan: 'Nồi chiên, Máy pha cà phê',
        khoaBieuTuong: 'chef' as const,
    },
    {
        ten: 'Laptop & Công nghệ',
        tenNgan: 'Laptop',
        moTaNgan: 'MacBook, Ultrabook OLED AI',
        khoaBieuTuong: 'laptop' as const,
    },
    {
        ten: 'Chăm sóc sức khỏe',
        tenNgan: 'Sức khỏe',
        moTaNgan: 'Máy lọc khí, Robot hút bụi',
        khoaBieuTuong: 'wind' as const,
    },
    {
        ten: 'Âm thanh & Phụ kiện',
        tenNgan: 'Âm thanh',
        moTaNgan: 'Tai nghe ANC, Loa Marshall',
        khoaBieuTuong: 'headphones' as const,
    },
];

/** Lấy đường dẫn ảnh sản phẩm (dùng ảnh mặc định nếu chưa có). */
export function layAnhSanPham(sanPham?: Partial<SanPham> | null): string {
    if (sanPham?.imageUrl) {
        return sanPham.imageUrl;
    }
    return '/images/products/phone-iphone.jpg';
}

/** Tính phần trăm giảm giá so với giá gốc. */
export function tinhPhanTramGiam(giaBan: number, giaGoc?: number | null): number {
    const gia = Number(giaBan);
    const goc = Number(giaGoc);
    if (!goc || goc <= gia) return 0;
    return Math.round(((goc - gia) / goc) * 100);
}

/** Tính tỷ lệ phần trăm số lượng đã bán hoặc đang được giữ trên tổng tồn kho phân bổ. */
export function tinhPhanTramDaBan(sanPham: Pick<SanPham, 'totalStock' | 'soldStock' | 'reservedStock'>): number {
    if (!sanPham.totalStock || sanPham.totalStock <= 0) return 0;
    const daChiemCho = sanPham.soldStock + sanPham.reservedStock;
    return Math.min(100, Math.round((daChiemCho / sanPham.totalStock) * 100));
}
