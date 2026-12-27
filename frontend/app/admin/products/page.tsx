'use client';

import { useState, useEffect, useCallback, FormEvent } from 'react';
import Image from 'next/image';
import { toast } from 'sonner';
import { Plus, PackagePlus, Pencil, Trash2, Zap, X, Search } from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS, SOCKET_EVENTS } from '@/constants';
import { formatCurrency } from '@/lib/utils';
import { getProductImage, PRODUCT_CATEGORIES } from '@/lib/product-helpers';
import { useSocketEvent } from '@/hooks/useSocket';
import { useAuth } from '@/contexts/AuthContext';
import { Button, PageSpinner } from '@/components/ui';
import type { Product, StockUpdatedEvent } from '@/types';

const PRESET_IMAGES = [
    { label: 'Điện thoại iPhone', url: '/images/products/phone-iphone.jpg' },
    { label: 'Điện thoại Samsung', url: '/images/products/phone-samsung.jpg' },
    { label: 'Tivi OLED 4K', url: '/images/products/tv-oled.jpg' },
    { label: 'Nồi chiên không dầu', url: '/images/products/kitchen-airfryer.jpg' },
    { label: 'Máy pha cà phê', url: '/images/products/kitchen-coffee.jpg' },
    { label: 'Laptop / MacBook', url: '/images/products/laptop-macbook.jpg' },
    { label: 'Máy giặt Inverter', url: '/images/products/appliance-washer.jpg' },
    { label: 'Điều hòa Inverter', url: '/images/products/appliance-ac.jpg' },
    { label: 'Máy lọc không khí', url: '/images/products/health-purifier.svg' },
    { label: 'Robot hút bụi', url: '/images/products/health-robot.svg' },
    { label: 'Tai nghe chống ồn', url: '/images/products/audio-headphone.svg' },
    { label: 'Loa Bluetooth', url: '/images/products/audio-speaker.svg' },
];

export default function AdminProductsPage() {
    const { user } = useAuth();
    const canManageCatalog = user?.role === 'ADMIN' || user?.role === 'MERCHANDISER';
    const canRestock = user?.role === 'ADMIN' || user?.role === 'OPERATIONS' || user?.role === 'MERCHANDISER';
    const isAdmin = user?.role === 'ADMIN';
    const isOps = user?.role === 'OPERATIONS';

    const [products, setProducts] = useState<Product[]>([]);
    const [search, setSearch] = useState('');
    const [stockFilter, setStockFilter] = useState<'ALL' | 'LOW' | 'OUT' | 'HELD'>('ALL');
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    // Modal state
    const [modalOpen, setModalOpen] = useState(false);
    const [editingProduct, setEditingProduct] = useState<Product | null>(null);
    const [isSaving, setIsSaving] = useState(false);

    // Form fields
    const [name, setName] = useState('');
    const [category, setCategory] = useState(PRODUCT_CATEGORIES[0].name);
    const [brand, setBrand] = useState('Apple');
    const [price, setPrice] = useState('9990000');
    const [originalPrice, setOriginalPrice] = useState('12990000');
    const [safetyFloorPrice, setSafetyFloorPrice] = useState('8000000');
    const [totalStock, setTotalStock] = useState('50');
    const [imageUrl, setImageUrl] = useState(PRESET_IMAGES[0].url);
    const [badge, setBadge] = useState('FLASH SALE');
    const [isFlashSale, setIsFlashSale] = useState(true);
    const [description, setDescription] = useState('');

    const fetchProducts = useCallback(async () => {
        try {
            const res = await api.get<Product[]>(API_ENDPOINTS.ADMIN_PRODUCTS);
            setProducts(res.data);
            setError(null);
        } catch (err: any) {
            setError(err.response?.data?.message || 'Không thể tải danh sách sản phẩm');
        } finally {
            setIsLoading(false);
        }
    }, []);

    useEffect(() => {
        fetchProducts();
    }, [fetchProducts]);

    useSocketEvent<StockUpdatedEvent>(
        SOCKET_EVENTS.STOCK_UPDATED,
        (event) => {
            setProducts((prev) =>
                prev.map((p) =>
                    p.id === event.productId
                        ? {
                            ...p,
                            availableStock: event.availableStock,
                            reservedStock: event.reservedStock,
                            soldStock: event.soldStock,
                        }
                        : p
                )
            );
        },
        []
    );

    const openCreateModal = () => {
        setEditingProduct(null);
        setName('');
        setCategory(PRODUCT_CATEGORIES[0].name);
        setBrand('Apple');
        setPrice('9990000');
        setOriginalPrice('12990000');
        setSafetyFloorPrice('8000000');
        setTotalStock('50');
        setImageUrl(PRESET_IMAGES[0].url);
        setBadge('FLASH SALE');
        setIsFlashSale(true);
        setDescription('');
        setModalOpen(true);
    };

    const openEditModal = (p: Product) => {
        setEditingProduct(p);
        setName(p.name);
        setCategory(p.category || PRODUCT_CATEGORIES[0].name);
        setBrand(p.brand || '');
        setPrice(String(Number(p.price)));
        setOriginalPrice(p.originalPrice ? String(Number(p.originalPrice)) : '');
        setSafetyFloorPrice(p.safetyFloorPrice ? String(Number(p.safetyFloorPrice)) : '');
        setTotalStock(String(p.totalStock));
        setImageUrl(p.imageUrl || PRESET_IMAGES[0].url);
        setBadge(p.badge || '');
        setIsFlashSale(Boolean(p.isFlashSale));
        setDescription(p.description || '');
        setModalOpen(true);
    };

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setIsSaving(true);
        try {
            if (editingProduct) {
                const payload: Record<string, any> = {
                    name,
                    category,
                    brand,
                    originalPrice: originalPrice ? Number(originalPrice) : Number(price),
                    imageUrl,
                    badge,
                    description,
                };
                if (isAdmin && safetyFloorPrice) {
                    payload.safetyFloorPrice = Number(safetyFloorPrice);
                }
                const res = await api.patch<Product>(API_ENDPOINTS.ADMIN_MASTER_PRODUCT_DETAIL(editingProduct.id), payload);
                setProducts((prev) => prev.map((p) => (p.id === editingProduct.id ? { ...p, ...res.data } : p)));
                toast.success(`Đã cập nhật "${res.data.name}"`);
            } else {
                const res = await api.post<Product>(API_ENDPOINTS.ADMIN_MASTER_PRODUCTS, {
                    name,
                    category,
                    brand,
                    originalPrice: originalPrice ? Number(originalPrice) : Number(price),
                    safetyFloorPrice: safetyFloorPrice ? Number(safetyFloorPrice) : undefined,
                    price: Number(price),
                    totalStock: Number(totalStock),
                    imageUrl,
                    badge,
                    description,
                });
                fetchProducts();
                toast.success(`Đã thêm sản phẩm gốc "${res.data.name}"`);
            }
            setModalOpen(false);
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Lưu sản phẩm thất bại');
        } finally {
            setIsSaving(false);
        }
    };

    const handleRestock = async (product: Product, amount: number) => {
        if (!Number.isFinite(amount) || amount <= 0) {
            toast.error('Số lượng nhập kho phải lớn hơn 0');
            return;
        }
        try {
            const res = await api.patch<Product>(API_ENDPOINTS.ADMIN_PRODUCT_RESTOCK(product.id), { amount });
            setProducts((prev) => prev.map((p) => (p.id === product.id ? res.data : p)));
            toast.success(`Đã nhập thêm +${amount} tồn kho cho "${product.name}" (Realtime)`);
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Nhập kho thất bại');
        }
    };

    const handleCustomRestock = async (product: Product) => {
        const input = window.prompt(`Nhập số lượng tồn kho muốn bổ sung cho "${product.name}":`, '50');
        if (!input) return;
        const amount = parseInt(input.trim(), 10);
        await handleRestock(product, amount);
    };

    const handleDelete = async (product: Product) => {
        if (!window.confirm(`Bạn chắc chắn muốn xóa "${product.name}"?`)) return;
        try {
            await api.delete(API_ENDPOINTS.ADMIN_MASTER_PRODUCT_DETAIL(product.id));
            setProducts((prev) => prev.filter((p) => p.id !== product.id));
            toast.success(`Đã ngừng kinh doanh sản phẩm #${product.id}`);
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể xóa sản phẩm');
        }
    };

    const filtered = products.filter((p) => {
        if (stockFilter === 'LOW' && !(p.availableStock > 0 && p.availableStock <= 15)) return false;
        if (stockFilter === 'OUT' && p.availableStock > 0) return false;
        if (stockFilter === 'HELD' && p.reservedStock <= 0) return false;
        if (!search.trim()) return true;
        const q = search.toLowerCase();
        return (
            p.name.toLowerCase().includes(q) ||
            (p.brand || '').toLowerCase().includes(q) ||
            (p.category || '').toLowerCase().includes(q)
        );
    });

    if (isLoading) return <PageSpinner />;

    return (
        <div className="space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        {isOps ? 'Kho hàng & Nhập xuất Tồn kho' : isAdmin ? 'Sản phẩm, Giá sàn & Tồn kho' : 'Danh mục Sản phẩm & Tồn kho'}{' '}
                        <span className="text-[#d70018]">({products.length})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        {isOps
                            ? 'Theo dõi tồn kho gốc, phân bổ Flash Sale, suất đang giữ chỗ và bổ sung hàng vào kho thời gian thực'
                            : isAdmin
                                ? 'Quản trị toàn bộ danh mục sản phẩm, thiết lập giá sàn an toàn (độc quyền ADMIN) và ngừng kinh doanh'
                                : 'Thêm mới, chỉnh thông tin sản phẩm và theo dõi tồn kho đồng bộ thời gian thực'}
                    </p>
                </div>
                {canManageCatalog && (
                    <Button
                        onClick={openCreateModal}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white font-bold gap-1.5 self-start"
                    >
                        <Plus className="w-4 h-4" />
                        Thêm sản phẩm
                    </Button>
                )}
            </div>

            {error && (
                <div className="p-3 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm">
                    {error}
                </div>
            )}

            {/* Quick Search & Inventory Filters */}
            <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="relative flex-1 min-w-[220px] max-w-sm">
                    <Search className="w-4 h-4 text-gray-400 absolute left-3 top-1/2 -translate-y-1/2" />
                    <input
                        type="text"
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                        placeholder="Tìm tên sản phẩm, hãng, danh mục..."
                        className="w-full h-9 pl-9 pr-3 rounded-xl border border-gray-200 text-sm focus:outline-none focus:ring-2 focus:ring-red-200 focus:border-[#d70018]"
                    />
                </div>
                <div className="flex flex-wrap gap-1.5 text-xs">
                    {[
                        { key: 'ALL', label: `Tất cả (${products.length})` },
                        { key: 'LOW', label: `Sắp hết (${products.filter((p) => p.availableStock > 0 && p.availableStock <= 15).length})` },
                        { key: 'OUT', label: `Hết hàng (${products.filter((p) => p.availableStock <= 0).length})` },
                        { key: 'HELD', label: `Đang giữ chỗ (${products.filter((p) => p.reservedStock > 0).length})` },
                    ].map((tab) => (
                        <button
                            key={tab.key}
                            type="button"
                            onClick={() => setStockFilter(tab.key as any)}
                            className={`px-3 py-1.5 rounded-full font-bold transition-colors cursor-pointer ${
                                stockFilter === tab.key
                                    ? 'bg-[#d70018] text-white'
                                    : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                            }`}
                        >
                            {tab.label}
                        </button>
                    ))}
                </div>
            </div>

            {/* Products Table */}
            <div className="rounded-xl border border-gray-200 overflow-x-auto">
                <table className="w-full text-left border-collapse">
                    <thead className="bg-gray-50 border-b border-gray-200 text-[11px] font-bold uppercase text-gray-500">
                        <tr>
                            <th className="px-4 py-3">Sản phẩm</th>
                            {isOps ? (
                                <th className="px-3 py-3 text-center">Kho gốc</th>
                            ) : (
                                <th className="px-3 py-3">Giá bán / Giá sàn</th>
                            )}
                            <th className="px-3 py-3 text-center">Có sẵn</th>
                            <th className="px-3 py-3 text-center">Đang giữ</th>
                            <th className="px-3 py-3 text-center">Đã bán</th>
                            <th className="px-3 py-3 text-right">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100 text-sm">
                        {filtered.map((p) => (
                            <tr key={p.id} className="hover:bg-red-50/20 transition-colors">
                                <td className="px-4 py-3">
                                    <div className="flex items-center gap-3 min-w-[240px]">
                                        <div className="relative w-11 h-11 rounded-lg border border-gray-100 bg-white shrink-0 overflow-hidden p-1">
                                            <Image
                                                src={getProductImage(p)}
                                                alt={p.name}
                                                fill
                                                className="object-contain p-0.5"
                                                sizes="44px"
                                            />
                                        </div>
                                        <div className="min-w-0">
                                            <div className="font-bold text-gray-900 line-clamp-1 flex items-center gap-1.5">
                                                <span>#{p.id} {p.name}</span>
                                                {p.isFlashSale && (
                                                    <span className="inline-flex items-center px-1.5 py-0.5 rounded bg-red-50 text-[#d70018] text-[10px] font-extrabold shrink-0">
                                                        <Zap className="w-2.5 h-2.5 fill-[#d70018] mr-0.5" />
                                                        SALE
                                                    </span>
                                                )}
                                            </div>
                                            <div className="text-xs text-gray-400">
                                                {p.brand} · {p.category}
                                            </div>
                                        </div>
                                    </div>
                                </td>
                                {isOps ? (
                                    <td className="px-3 py-3 text-center font-mono font-bold text-sky-800 whitespace-nowrap">
                                        {p.masterStock ?? p.totalStock}
                                    </td>
                                ) : (
                                    <td className="px-3 py-3 whitespace-nowrap">
                                        <div className="font-extrabold text-[#d70018]">{formatCurrency(p.price)}</div>
                                        {p.originalPrice && Number(p.originalPrice) > Number(p.price) && (
                                            <div className="text-[11px] text-gray-400 line-through">
                                                {formatCurrency(p.originalPrice)}
                                            </div>
                                        )}
                                        {p.safetyFloorPrice && (
                                            <div className="text-[10px] font-bold text-amber-700">
                                                Giá sàn: {formatCurrency(p.safetyFloorPrice)}
                                            </div>
                                        )}
                                    </td>
                                )}
                                <td className="px-3 py-3 text-center">
                                    <span
                                        className={`inline-block px-2 py-0.5 rounded-full font-mono font-bold text-xs ${
                                            p.availableStock <= 0
                                                ? 'bg-red-100 text-[#d70018]'
                                                : p.availableStock <= 15
                                                    ? 'bg-amber-100 text-amber-800'
                                                    : 'bg-emerald-100 text-emerald-700'
                                        }`}
                                    >
                                        {p.availableStock}
                                    </span>
                                </td>
                                <td className="px-3 py-3 text-center font-mono font-semibold text-amber-700">
                                    {p.reservedStock}
                                </td>
                                <td className="px-3 py-3 text-center font-mono font-semibold text-gray-700">
                                    {p.soldStock}
                                </td>
                                <td className="px-3 py-3">
                                    <div className="flex items-center justify-end gap-1.5 whitespace-nowrap">
                                        {canRestock && (
                                            <>
                                                <button
                                                    type="button"
                                                    onClick={() => handleRestock(p, 20)}
                                                    title="Nhập nhanh 20 sản phẩm vào kho"
                                                    className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-700 text-xs font-bold cursor-pointer"
                                                >
                                                    <PackagePlus className="w-3.5 h-3.5" />
                                                    +20
                                                </button>
                                                <button
                                                    type="button"
                                                    onClick={() => handleCustomRestock(p)}
                                                    title="Nhập số lượng tồn kho tùy chỉnh"
                                                    className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-emerald-200 hover:bg-emerald-50 text-emerald-800 text-xs font-bold cursor-pointer"
                                                >
                                                    Nhập SL...
                                                </button>
                                            </>
                                        )}
                                        {canManageCatalog && (
                                            <button
                                                type="button"
                                                onClick={() => openEditModal(p)}
                                                title="Chỉnh sửa"
                                                className="p-1.5 rounded-lg hover:bg-gray-100 text-gray-600 cursor-pointer"
                                            >
                                                <Pencil className="w-4 h-4" />
                                            </button>
                                        )}
                                        {isAdmin && (
                                            <button
                                                type="button"
                                                onClick={() => handleDelete(p)}
                                                title="Ngừng kinh doanh"
                                                className="p-1.5 rounded-lg hover:bg-red-50 text-gray-400 hover:text-[#d70018] cursor-pointer"
                                            >
                                                <Trash2 className="w-4 h-4" />
                                            </button>
                                        )}
                                    </div>
                                </td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>

            {/* Modal Create / Edit Product */}
            {modalOpen && (
                <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-2xl w-full max-w-lg max-h-[90vh] overflow-y-auto">
                        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-100">
                            <h2 className="text-lg font-extrabold text-gray-900">
                                {editingProduct ? `Chỉnh sửa #${editingProduct.id}` : 'Thêm sản phẩm Flash Sale mới'}
                            </h2>
                            <button
                                type="button"
                                onClick={() => setModalOpen(false)}
                                className="p-1 rounded-lg hover:bg-gray-100 cursor-pointer"
                            >
                                <X className="w-5 h-5" />
                            </button>
                        </div>

                        <form onSubmit={handleSubmit} className="p-6 space-y-4 text-sm">
                            <div>
                                <label className="block font-bold text-gray-700 mb-1">Tên sản phẩm *</label>
                                <input
                                    type="text"
                                    required
                                    value={name}
                                    onChange={(e) => setName(e.target.value)}
                                    placeholder="VD: iPhone 16 Pro 256GB Chính Hãng"
                                    className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                />
                            </div>

                            <div>
                                <label className="block font-bold text-gray-700 mb-1">
                                    Giá sàn an toàn (VNĐ){' '}
                                    <span className="text-[11px] font-semibold text-[#d70018]">
                                        {isAdmin ? '(Độc quyền ADMIN)' : '(Chỉ ADMIN được thay đổi)'}
                                    </span>
                                </label>
                                <input
                                    type="number"
                                    min={0}
                                    value={safetyFloorPrice}
                                    onChange={(e) => setSafetyFloorPrice(e.target.value)}
                                    disabled={!isAdmin && Boolean(editingProduct)}
                                    className="w-full h-10 px-3 rounded-xl border border-amber-300 bg-amber-50/40 focus:outline-none focus:border-[#d70018] disabled:bg-gray-100 disabled:text-gray-400"
                                />
                            </div>

                            <div className="grid grid-cols-2 gap-3">
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Danh mục *</label>
                                    <select
                                        value={category}
                                        onChange={(e) => setCategory(e.target.value)}
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 bg-white focus:outline-none focus:border-[#d70018]"
                                    >
                                        {PRODUCT_CATEGORIES.map((c) => (
                                            <option key={c.name} value={c.name}>{c.name}</option>
                                        ))}
                                    </select>
                                </div>
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Thương hiệu *</label>
                                    <input
                                        type="text"
                                        required
                                        value={brand}
                                        onChange={(e) => setBrand(e.target.value)}
                                        placeholder="Apple, Samsung, LG..."
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                    />
                                </div>
                            </div>

                            <div>
                                <label className="block font-bold text-gray-700 mb-1">
                                    Giá sàn an toàn (VNĐ){' '}
                                    <span className="text-[11px] font-semibold text-[#d70018]">
                                        {isAdmin ? '(Độc quyền ADMIN)' : '(Chỉ ADMIN được thay đổi)'}
                                    </span>
                                </label>
                                <input
                                    type="number"
                                    min={0}
                                    value={safetyFloorPrice}
                                    onChange={(e) => setSafetyFloorPrice(e.target.value)}
                                    disabled={!isAdmin && Boolean(editingProduct)}
                                    className="w-full h-10 px-3 rounded-xl border border-amber-300 bg-amber-50/40 focus:outline-none focus:border-[#d70018] disabled:bg-gray-100 disabled:text-gray-400"
                                />
                            </div>

                            <div className="grid grid-cols-2 gap-3">
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Giá bán (VNĐ) *</label>
                                    <input
                                        type="number"
                                        required
                                        min={1000}
                                        value={price}
                                        onChange={(e) => setPrice(e.target.value)}
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                    />
                                </div>
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Giá gốc (VNĐ)</label>
                                    <input
                                        type="number"
                                        min={0}
                                        value={originalPrice}
                                        onChange={(e) => setOriginalPrice(e.target.value)}
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                    />
                                </div>
                            </div>

                            <div>
                                <label className="block font-bold text-gray-700 mb-1">
                                    Giá sàn an toàn (VNĐ){' '}
                                    <span className="text-[11px] font-semibold text-[#d70018]">
                                        {isAdmin ? '(Độc quyền ADMIN)' : '(Chỉ ADMIN được thay đổi)'}
                                    </span>
                                </label>
                                <input
                                    type="number"
                                    min={0}
                                    value={safetyFloorPrice}
                                    onChange={(e) => setSafetyFloorPrice(e.target.value)}
                                    disabled={!isAdmin && Boolean(editingProduct)}
                                    className="w-full h-10 px-3 rounded-xl border border-amber-300 bg-amber-50/40 focus:outline-none focus:border-[#d70018] disabled:bg-gray-100 disabled:text-gray-400"
                                />
                            </div>

                            <div className="grid grid-cols-2 gap-3">
                                {!editingProduct && (
                                    <div>
                                        <label className="block font-bold text-gray-700 mb-1">Tồn kho ban đầu *</label>
                                        <input
                                            type="number"
                                            required
                                            min={1}
                                            value={totalStock}
                                            onChange={(e) => setTotalStock(e.target.value)}
                                            className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                        />
                                    </div>
                                )}
                                <div className={editingProduct ? 'col-span-2' : ''}>
                                    <label className="block font-bold text-gray-700 mb-1">Nhãn nổi bật</label>
                                    <input
                                        type="text"
                                        value={badge}
                                        onChange={(e) => setBadge(e.target.value)}
                                        placeholder="FLASH SALE, BÁN CHẠY, MỚI..."
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                    />
                                </div>
                            </div>

                            <div>
                                <label className="block font-bold text-gray-700 mb-1">Hình ảnh sản phẩm</label>
                                <select
                                    value={imageUrl}
                                    onChange={(e) => setImageUrl(e.target.value)}
                                    className="w-full h-10 px-3 rounded-xl border border-gray-200 bg-white focus:outline-none focus:border-[#d70018]"
                                >
                                    {PRESET_IMAGES.map((img) => (
                                        <option key={img.url} value={img.url}>{img.label}</option>
                                    ))}
                                </select>
                            </div>

                            <div>
                                <label className="block font-bold text-gray-700 mb-1">Mô tả sản phẩm</label>
                                <textarea
                                    rows={3}
                                    value={description}
                                    onChange={(e) => setDescription(e.target.value)}
                                    placeholder="Mô tả ngắn tính năng nổi bật..."
                                    className="w-full p-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                />
                            </div>

                            <label className="flex items-center gap-2 font-semibold text-gray-800 cursor-pointer">
                                <input
                                    type="checkbox"
                                    checked={isFlashSale}
                                    onChange={(e) => setIsFlashSale(e.target.checked)}
                                    className="w-4 h-4 accent-[#d70018]"
                                />
                                <span>Hiển thị trong khu vực Flash Sale Giá Sốc</span>
                            </label>

                            <div className="flex justify-end gap-2 pt-2 border-t border-gray-100">
                                <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>
                                    Hủy
                                </Button>
                                <Button
                                    type="submit"
                                    isLoading={isSaving}
                                    disabled={isSaving}
                                    className="bg-[#d70018] hover:bg-[#b30014] text-white font-bold"
                                >
                                    {editingProduct ? 'Lưu thay đổi' : 'Tạo sản phẩm'}
                                </Button>
                            </div>
                        </form>
                    </div>
                </div>
            )}
        </div>
    );
}
