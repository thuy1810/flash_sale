'use client';

import { useState, useEffect, useCallback, FormEvent } from 'react';
import { toast } from 'sonner';
import { Flame, Plus, Clock, AlertOctagon, Upload, Layers } from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS } from '@/constants';
import { formatCurrency, formatDateTime } from '@/lib/utils';
import { PRODUCT_CATEGORIES } from '@/lib/product-helpers';
import { useAuth } from '@/contexts/AuthContext';
import { Button, Badge, PageSpinner } from '@/components/ui';
import type { Campaign, Product } from '@/types';

export default function AdminCampaignsPage() {
    const { user } = useAuth();
    const canEdit = user?.role === 'ADMIN' || user?.role === 'MERCHANDISER';
    const canAdjustAllocation = user?.role === 'ADMIN' || user?.role === 'MERCHANDISER' || user?.role === 'OPERATIONS';

    const [campaigns, setCampaigns] = useState<Campaign[]>([]);
    const [selectedCampaign, setSelectedCampaign] = useState<Campaign | null>(null);
    const [items, setItems] = useState<Product[]>([]);
    const [allProducts, setAllProducts] = useState<Product[]>([]);
    const [isLoading, setIsLoading] = useState(true);

    // Create campaign form
    const [showCreate, setShowCreate] = useState(false);
    const [campaignName, setCampaignName] = useState('');
    const [startAt, setStartAt] = useState(() => new Date(Date.now() + 10 * 60000).toISOString().slice(0, 16));
    const [endAt, setEndAt] = useState(() => new Date(Date.now() + 4 * 3600000).toISOString().slice(0, 16));

    // Add item form
    const [productId, setProductId] = useState('');
    const [salePrice, setSalePrice] = useState('');
    const [allocatedQty, setAllocatedQty] = useState('20');
    const [maxQtyPerUser, setMaxQtyPerUser] = useState('2');

    // Add by category form
    const [catName, setCatName] = useState(PRODUCT_CATEGORIES[0].name);
    const [catDiscount, setCatDiscount] = useState('15');

    const loadCampaigns = useCallback(async () => {
        try {
            const [cRes, pRes] = await Promise.all([
                api.get<Campaign[]>(API_ENDPOINTS.ADMIN_CAMPAIGNS),
                api.get<Product[]>(API_ENDPOINTS.ADMIN_PRODUCTS),
            ]);
            setCampaigns(cRes.data);
            setAllProducts(pRes.data);
            if (!selectedCampaign && cRes.data.length > 0) {
                setSelectedCampaign(cRes.data[0]);
            }
        } finally {
            setIsLoading(false);
        }
    }, [selectedCampaign]);

    useEffect(() => {
        loadCampaigns();
    }, [loadCampaigns]);

    const loadItems = useCallback(async (campId: number) => {
        const res = await api.get<Product[]>(API_ENDPOINTS.CAMPAIGN_ITEMS(campId));
        setItems(res.data);
    }, []);

    useEffect(() => {
        if (selectedCampaign) loadItems(selectedCampaign.id);
    }, [selectedCampaign, loadItems]);

    const handleCreateCampaign = async (e: FormEvent) => {
        e.preventDefault();
        try {
            const res = await api.post<Campaign>(API_ENDPOINTS.ADMIN_CAMPAIGNS, {
                campaignName,
                startAt: new Date(startAt).toISOString(),
                endAt: new Date(endAt).toISOString(),
            });
            toast.success(`Đã tạo chiến dịch "${res.data.campaignName}"`);
            setShowCreate(false);
            setCampaignName('');
            setSelectedCampaign(res.data);
            loadCampaigns();
        } catch {
            // toast shown by interceptor
        }
    };

    const handleExtend = async (c: Campaign) => {
        const newEnd = new Date(Math.max(Date.now(), new Date(c.endAt).getTime()) + 2 * 3600000).toISOString();
        try {
            const res = await api.post<Campaign>(API_ENDPOINTS.ADMIN_CAMPAIGN_EXTEND(c.id), {
                newEndAt: newEnd,
                reason: 'Gia hạn thêm 2 giờ phục vụ khách săn sale',
            });
            toast.success(`Đã gia hạn chiến dịch #${c.id} thêm 2 giờ`);
            setSelectedCampaign(res.data);
            loadCampaigns();
        } catch {
            // handled
        }
    };

    const handleEmergencyCancel = async (c: Campaign) => {
        if (!window.confirm(`HỦY KHẨN CẤP chiến dịch "${c.campaignName}"?`)) return;
        try {
            const res = await api.post<Campaign>(API_ENDPOINTS.ADMIN_CAMPAIGN_CANCEL(c.id), {
                reason: 'Hủy khẩn cấp bởi quản trị vận hành',
            });
            toast.success(`Đã hủy khẩn cấp chiến dịch #${c.id}`);
            setSelectedCampaign(res.data);
            loadCampaigns();
        } catch {
            // handled
        }
    };

    const handleAddItem = async (e: FormEvent) => {
        e.preventDefault();
        if (!selectedCampaign || !productId) return;
        try {
            await api.post(API_ENDPOINTS.ADMIN_CAMPAIGN_ITEMS(selectedCampaign.id), {
                productId: Number(productId),
                salePrice: Number(salePrice),
                allocatedQty: Number(allocatedQty),
                maxQtyPerUser: Number(maxQtyPerUser),
            });
            toast.success('Đã thêm sản phẩm vào chiến dịch');
            loadItems(selectedCampaign.id);
            loadCampaigns();
        } catch {
            // handled
        }
    };

    const handleAddByCategory = async () => {
        if (!selectedCampaign) return;
        try {
            const res = await api.post(API_ENDPOINTS.ADMIN_CAMPAIGN_ITEMS_BY_CATEGORY(selectedCampaign.id), {
                category: catName,
                discountPercent: Number(catDiscount),
                allocatedQty: 20,
                maxQtyPerUser: 2,
            });
            toast.success(`Đã thêm ${res.data.addedCount} sản phẩm từ danh mục "${catName}"`);
            loadItems(selectedCampaign.id);
            loadCampaigns();
        } catch {
            // handled
        }
    };

    const handleExcelUpload = async (file: File | null) => {
        if (!file || !selectedCampaign) return;
        const formData = new FormData();
        formData.append('file', file);
        try {
            const res = await api.post(API_ENDPOINTS.ADMIN_CAMPAIGN_ITEMS_IMPORT_EXCEL(selectedCampaign.id), formData, {
                headers: { 'Content-Type': 'multipart/form-data' },
            });
            toast.success(`Nhập Excel thành công: ${res.data.importedCount} sản phẩm`);
            loadItems(selectedCampaign.id);
            loadCampaigns();
        } catch {
            // handled
        }
    };

    const handleAdjustAllocation = async (item: Product) => {
        if (!selectedCampaign || !item.campaignItemId) return;
        const minAllowed = item.reservedStock + item.soldStock;
        const input = window.prompt(
            `Điều chỉnh tổng phân bổ kho Flash Sale cho "${item.name}"\n(Hiện tại: ${item.totalStock} · Tối thiểu: ${minAllowed} · Kho gốc: ${item.masterStock ?? '—'}):`,
            String(item.totalStock + 10)
        );
        if (!input) return;
        const newQty = parseInt(input.trim(), 10);
        if (!Number.isFinite(newQty) || newQty < minAllowed) {
            toast.error(`Số lượng phân bổ mới không được nhỏ hơn đang giữ + đã bán (${minAllowed})`);
            return;
        }
        try {
            await api.patch(API_ENDPOINTS.ADMIN_CAMPAIGN_ITEM_DETAIL(selectedCampaign.id, item.campaignItemId), {
                allocatedQty: newQty,
            });
            toast.success(`Đã điều chỉnh phân bổ kho "${item.name}" → ${newQty} suất`);
            loadItems(selectedCampaign.id);
        } catch {
            // handled by interceptor
        }
    };

    if (isLoading) return <PageSpinner />;

    return (
        <div className="space-y-6">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900 flex items-center gap-2">
                        <Flame className="w-6 h-6 text-[#d70018]" />
                        Quản lý Chiến dịch Flash Sale
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Lập lịch khung giờ, thiết lập giá khuyến mãi, phân bổ tồn kho và giới hạn mua mỗi tài khoản
                    </p>
                </div>
                {canEdit && (
                    <Button onClick={() => setShowCreate((v) => !v)} className="bg-[#d70018] hover:bg-[#b30014] text-white font-bold gap-1.5 self-start">
                        <Plus className="w-4 h-4" />
                        Tạo chiến dịch mới
                    </Button>
                )}
            </div>

            {showCreate && canEdit && (
                <form onSubmit={handleCreateCampaign} className="bg-red-50/40 border border-red-200 rounded-2xl p-4 grid grid-cols-1 md:grid-cols-4 gap-3 items-end text-sm">
                    <div className="md:col-span-2">
                        <label className="block text-xs font-bold text-gray-700 mb-1">Tên chiến dịch *</label>
                        <input
                            type="text"
                            required
                            value={campaignName}
                            onChange={(e) => setCampaignName(e.target.value)}
                            placeholder="VD: Siêu Sale Cuối Tuần 20H"
                            className="w-full h-9 px-3 rounded-lg border border-gray-300 bg-white"
                        />
                    </div>
                    <div>
                        <label className="block text-xs font-bold text-gray-700 mb-1">Bắt đầu *</label>
                        <input type="datetime-local" required value={startAt} onChange={(e) => setStartAt(e.target.value)} className="w-full h-9 px-2 rounded-lg border border-gray-300 bg-white text-xs" />
                    </div>
                    <div>
                        <label className="block text-xs font-bold text-gray-700 mb-1">Kết thúc *</label>
                        <input type="datetime-local" required value={endAt} onChange={(e) => setEndAt(e.target.value)} className="w-full h-9 px-2 rounded-lg border border-gray-300 bg-white text-xs" />
                    </div>
                    <div className="md:col-span-4 flex justify-end gap-2">
                        <Button type="button" variant="outline" size="sm" onClick={() => setShowCreate(false)}>Hủy</Button>
                        <Button type="submit" size="sm" className="bg-[#d70018] text-white">Lưu chiến dịch</Button>
                    </div>
                </form>
            )}

            {/* Campaign Cards */}
            <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
                {campaigns.map((c) => (
                    <div
                        key={c.id}
                        onClick={() => setSelectedCampaign(c)}
                        className={`p-4 rounded-2xl border cursor-pointer transition-all space-y-2 ${
                            selectedCampaign?.id === c.id ? 'border-[#d70018] bg-red-50/40 shadow-sm' : 'border-gray-200 hover:border-red-200'
                        }`}
                    >
                        <div className="flex items-center justify-between gap-2">
                            <span className="font-mono text-xs text-gray-400">#{c.id}</span>
                            <Badge variant={c.status === 'ACTIVE' ? 'success' : c.status === 'UPCOMING' ? 'warning' : 'danger'}>
                                {c.status}
                            </Badge>
                        </div>
                        <div className="font-extrabold text-sm text-gray-900 line-clamp-2">{c.campaignName}</div>
                        <div className="text-[11px] text-gray-500 space-y-0.5">
                            <div>Bắt đầu: {formatDateTime(c.startAt)}</div>
                            <div>Kết thúc: {formatDateTime(c.endAt)}</div>
                            <div className="font-semibold text-[#d70018]">{c.itemCount} sản phẩm tham gia</div>
                        </div>
                        {canEdit && (c.status === 'ACTIVE' || c.status === 'UPCOMING') && (
                            <div className="flex gap-1.5 pt-1" onClick={(e) => e.stopPropagation()}>
                                <button
                                    type="button"
                                    onClick={() => handleExtend(c)}
                                    className="flex-1 inline-flex items-center justify-center gap-1 py-1 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-700 text-[11px] font-bold cursor-pointer"
                                >
                                    <Clock className="w-3 h-3" /> +2 giờ
                                </button>
                                <button
                                    type="button"
                                    onClick={() => handleEmergencyCancel(c)}
                                    className="flex-1 inline-flex items-center justify-center gap-1 py-1 rounded-lg bg-red-50 hover:bg-red-100 text-[#d70018] text-[11px] font-bold cursor-pointer"
                                >
                                    <AlertOctagon className="w-3 h-3" /> Hủy khẩn
                                </button>
                            </div>
                        )}
                    </div>
                ))}
            </div>

            {/* Selected Campaign Items + Add Tools */}
            {selectedCampaign && (
                <div className="space-y-4 pt-2 border-t border-gray-100">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                        <h2 className="text-lg font-extrabold text-gray-900">
                            Sản phẩm trong: <span className="text-[#d70018]">{selectedCampaign.campaignName}</span> ({items.length})
                        </h2>
                        {canEdit && (
                            <div className="flex flex-wrap items-center gap-2">
                                <select value={catName} onChange={(e) => setCatName(e.target.value)} className="h-8 px-2 rounded-lg border border-gray-200 text-xs">
                                    {PRODUCT_CATEGORIES.map((c) => <option key={c.name} value={c.name}>{c.name}</option>)}
                                </select>
                                <input type="number" min={1} max={70} value={catDiscount} onChange={(e) => setCatDiscount(e.target.value)} className="w-16 h-8 px-2 rounded-lg border border-gray-200 text-xs" title="% giảm" />
                                <Button size="sm" variant="outline" onClick={handleAddByCategory} className="gap-1 text-xs">
                                    <Layers className="w-3.5 h-3.5" /> Thêm theo danh mục
                                </Button>
                                <label className="inline-flex items-center gap-1 px-3 h-8 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-700 text-xs font-bold cursor-pointer">
                                    <Upload className="w-3.5 h-3.5" />
                                    Nhập Excel (.xlsx)
                                    <input type="file" accept=".xlsx" className="hidden" onChange={(e) => handleExcelUpload(e.target.files?.[0] || null)} />
                                </label>
                            </div>
                        )}
                    </div>

                    {canEdit && (
                        <form onSubmit={handleAddItem} className="bg-gray-50 rounded-xl border border-gray-200 p-3.5 grid grid-cols-1 sm:grid-cols-5 gap-2.5 items-end text-xs">
                            <div className="sm:col-span-2">
                                <label className="block font-bold text-gray-700 mb-1">Thêm sản phẩm lẻ</label>
                                <select required value={productId} onChange={(e) => setProductId(e.target.value)} className="w-full h-9 px-2 rounded-lg border border-gray-200 bg-white">
                                    <option value="">-- Chọn sản phẩm --</option>
                                    {allProducts.map((p) => (
                                        <option key={p.id} value={p.id}>#{p.id} {p.name} (Gốc: {formatCurrency(p.originalPrice || p.price)})</option>
                                    ))}
                                </select>
                            </div>
                            <div>
                                <label className="block font-bold text-gray-700 mb-1">Giá KM (VNĐ)</label>
                                <input type="number" required min={1000} value={salePrice} onChange={(e) => setSalePrice(e.target.value)} placeholder="VD: 19900000" className="w-full h-9 px-2 rounded-lg border border-gray-200 bg-white" />
                            </div>
                            <div className="grid grid-cols-2 gap-1.5">
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Phân bổ</label>
                                    <input type="number" required min={1} value={allocatedQty} onChange={(e) => setAllocatedQty(e.target.value)} className="w-full h-9 px-2 rounded-lg border border-gray-200 bg-white" />
                                </div>
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Max/TK</label>
                                    <input type="number" required min={1} value={maxQtyPerUser} onChange={(e) => setMaxQtyPerUser(e.target.value)} className="w-full h-9 px-2 rounded-lg border border-gray-200 bg-white" />
                                </div>
                            </div>
                            <Button type="submit" size="sm" className="h-9 bg-[#d70018] text-white font-bold">Thêm vào đợt</Button>
                        </form>
                    )}

                    <div className="rounded-xl border border-gray-200 overflow-x-auto">
                        <table className="w-full text-left border-collapse text-xs">
                            <thead className="bg-gray-50 border-b border-gray-200 text-[11px] font-bold uppercase text-gray-500">
                                <tr>
                                    <th className="px-3 py-2.5">Sản phẩm / SKU</th>
                                    <th className="px-3 py-2.5">Giá gốc / Giá sàn</th>
                                    <th className="px-3 py-2.5">Giá Flash Sale</th>
                                    <th className="px-3 py-2.5 text-center">Max/TK</th>
                                    <th className="px-3 py-2.5 text-center">Phân bổ</th>
                                    <th className="px-3 py-2.5 text-center">Còn lại</th>
                                    <th className="px-3 py-2.5 text-center">Đang giữ</th>
                                    <th className="px-3 py-2.5 text-center">Đã bán</th>
                                    {canAdjustAllocation && <th className="px-3 py-2.5 text-right">Kho chiến dịch</th>}
                                </tr>
                            </thead>
                            <tbody className="divide-y divide-gray-100">
                                {items.map((it) => (
                                    <tr key={it.campaignItemId || it.id} className="hover:bg-red-50/20">
                                        <td className="px-3 py-2.5">
                                            <div className="font-bold text-gray-900">{it.name}</div>
                                            <div className="text-[11px] text-gray-400 font-mono">{it.skuCode} · {it.supplierCode}</div>
                                        </td>
                                        <td className="px-3 py-2.5 whitespace-nowrap">
                                            <div className="text-gray-500 line-through">{formatCurrency(it.originalPrice || it.price)}</div>
                                            {it.safetyFloorPrice && (
                                                <div className="text-[10px] text-amber-700 font-semibold">Sàn: {formatCurrency(it.safetyFloorPrice)}</div>
                                            )}
                                        </td>
                                        <td className="px-3 py-2.5 font-extrabold text-[#d70018] whitespace-nowrap">{formatCurrency(it.price)}</td>
                                        <td className="px-3 py-2.5 text-center font-mono font-bold">{it.maxQtyPerUser}</td>
                                        <td className="px-3 py-2.5 text-center font-mono">{it.totalStock}</td>
                                        <td className="px-3 py-2.5 text-center font-mono font-bold text-emerald-700">{it.availableStock}</td>
                                        <td className="px-3 py-2.5 text-center font-mono font-bold text-amber-700">{it.reservedStock}</td>
                                        <td className="px-3 py-2.5 text-center font-mono font-bold text-gray-800">{it.soldStock}</td>
                                        {canAdjustAllocation && (
                                            <td className="px-3 py-2.5 text-right whitespace-nowrap">
                                                <button
                                                    type="button"
                                                    onClick={() => handleAdjustAllocation(it)}
                                                    className="px-2.5 py-1 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-800 font-bold text-[11px] cursor-pointer"
                                                >
                                                    Chỉnh phân bổ
                                                </button>
                                            </td>
                                        )}
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                </div>
            )}
        </div>
    );
}
