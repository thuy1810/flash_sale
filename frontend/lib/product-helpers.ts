import type { Product } from '@/types';

export const PRODUCT_CATEGORIES = [
    {
        name: 'Điện thoại & Tablet',
        shortName: 'Điện thoại',
        tagline: 'iPhone, Samsung, iPad chính hãng',
        iconKey: 'smartphone' as const,
    },
    {
        name: 'Điện máy & Tivi',
        shortName: 'Điện máy',
        tagline: 'Tivi OLED, Máy giặt, Điều hòa',
        iconKey: 'tv' as const,
    },
    {
        name: 'Gia dụng nhà bếp',
        shortName: 'Gia dụng',
        tagline: 'Nồi chiên, Máy pha cà phê',
        iconKey: 'chef' as const,
    },
    {
        name: 'Laptop & Công nghệ',
        shortName: 'Laptop',
        tagline: 'MacBook, Ultrabook OLED AI',
        iconKey: 'laptop' as const,
    },
    {
        name: 'Chăm sóc sức khỏe',
        shortName: 'Sức khỏe',
        tagline: 'Máy lọc khí, Robot hút bụi',
        iconKey: 'wind' as const,
    },
    {
        name: 'Âm thanh & Phụ kiện',
        shortName: 'Âm thanh',
        tagline: 'Tai nghe ANC, Loa Marshall',
        iconKey: 'headphones' as const,
    },
];

export function getProductImage(product?: Partial<Product> | null): string {
    if (product?.imageUrl) {
        return product.imageUrl;
    }
    return '/images/products/phone-iphone.jpg';
}

export function getDiscountPercent(price: number, originalPrice?: number | null): number {
    const p = Number(price);
    const orig = Number(originalPrice);
    if (!orig || orig <= p) return 0;
    return Math.round(((orig - p) / orig) * 100);
}

export function getSoldPercent(product: Pick<Product, 'totalStock' | 'soldStock' | 'reservedStock'>): number {
    if (!product.totalStock || product.totalStock <= 0) return 0;
    const claimed = product.soldStock + product.reservedStock;
    return Math.min(100, Math.round((claimed / product.totalStock) * 100));
}
