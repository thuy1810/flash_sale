'use client';

import { useState, useEffect, useCallback, FormEvent } from 'react';
import Image from 'next/image';
import { toast } from 'sonner';
import { Plus, PackagePlus, Pencil, Trash2, Zap, X, Search } from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, SU_KIEN_WEBSOCKET } from '@/hang-so';
import { dinhDangTienTe } from '@/thu-vien/tienIch';
import { layAnhSanPham, DANH_MUC_SAN_PHAM } from '@/thu-vien/troGiupSanPham';
import { useSuKienWebSocket } from '@/moc-xu-ly/useSuKienWebSocket';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NutBam, VongXoayTrang } from '@/thanh-phan/giao-dien';
import type { SanPham, SuKienCapNhatTonKho } from '@/kieu-du-lieu';

/** Bộ ảnh mẫu có sẵn để chọn nhanh khi thêm hoặc cập nhật sản phẩm. */
const ANH_SAN_PHAM_CO_SAN = [
    { nhan: 'Điện thoại iPhone', duongDan: '/images/products/phone-iphone.jpg' },
    { nhan: 'Điện thoại Samsung', duongDan: '/images/products/phone-samsung.jpg' },
    { nhan: 'Tivi OLED 4K', duongDan: '/images/products/tv-oled.jpg' },
    { nhan: 'Nồi chiên không dầu', duongDan: '/images/products/kitchen-airfryer.jpg' },
    { nhan: 'Máy pha cà phê', duongDan: '/images/products/kitchen-coffee.jpg' },
    { nhan: 'Laptop / MacBook', duongDan: '/images/products/laptop-macbook.jpg' },
    { nhan: 'Máy giặt Inverter', duongDan: '/images/products/appliance-washer.jpg' },
    { nhan: 'Điều hòa Inverter', duongDan: '/images/products/appliance-ac.jpg' },
    { nhan: 'Máy lọc không khí', duongDan: '/images/products/health-purifier.svg' },
    { nhan: 'Robot hút bụi', duongDan: '/images/products/health-robot.svg' },
    { nhan: 'Tai nghe chống ồn', duongDan: '/images/products/audio-headphone.svg' },
    { nhan: 'Loa Bluetooth', duongDan: '/images/products/audio-speaker.svg' },
];

type BoLocTonKho = 'ALL' | 'LOW' | 'OUT' | 'HELD';

/** Trang quản trị danh mục sản phẩm, thiết lập giá sàn an toàn và nhập xuất tồn kho. */
export default function TrangQuanLySanPham() {
    const { nguoiDung } = useXacThuc();
    const coQuyenQuanLyDanhMuc =
        nguoiDung?.role === 'ADMIN' || nguoiDung?.role === 'MERCHANDISER';
    const coQuyenNhapKho =
        nguoiDung?.role === 'ADMIN' ||
        nguoiDung?.role === 'OPERATIONS' ||
        nguoiDung?.role === 'MERCHANDISER';
    const laQuanTri = nguoiDung?.role === 'ADMIN';
    const laVanHanh = nguoiDung?.role === 'OPERATIONS';

    const [danhSachSanPham, setDanhSachSanPham] = useState<SanPham[]>([]);
    const [tuKhoaTimKiem, setTuKhoaTimKiem] = useState('');
    const [boLocTonKho, setBoLocTonKho] = useState<BoLocTonKho>('ALL');
    const [dangTai, setDangTai] = useState(true);
    const [loi, setLoi] = useState<string | null>(null);

    // Trạng thái hộp thoại thêm / sửa sản phẩm
    const [moHopThoai, setMoHopThoai] = useState(false);
    const [sanPhamDangSua, setSanPhamDangSua] = useState<SanPham | null>(null);
    const [dangLuu, setDangLuu] = useState(false);

    // Các trường biểu mẫu sản phẩm
    const [tenSanPham, setTenSanPham] = useState('');
    const [danhMuc, setDanhMuc] = useState(DANH_MUC_SAN_PHAM[0].ten);
    const [thuongHieu, setThuongHieu] = useState('Apple');
    const [giaBan, setGiaBan] = useState('9990000');
    const [giaGoc, setGiaGoc] = useState('12990000');
    const [giaSanAnToan, setGiaSanAnToan] = useState('8000000');
    const [tongTonKho, setTongTonKho] = useState('50');
    const [duongDanAnh, setDuongDanAnh] = useState(ANH_SAN_PHAM_CO_SAN[0].duongDan);
    const [nhanNoiBat, setNhanNoiBat] = useState('FLASH SALE');
    const [laFlashSale, setLaFlashSale] = useState(true);
    const [moTa, setMoTa] = useState('');

    const taiDanhSachSanPham = useCallback(async () => {
        try {
            const phanHoi = await goiApi.get<SanPham[]>(DIEM_CUOI_API.QUAN_TRI_SAN_PHAM);
            setDanhSachSanPham(phanHoi.data);
            setLoi(null);
        } catch (err: any) {
            setLoi(err.response?.data?.message || 'Không thể tải danh sách sản phẩm');
        } finally {
            setDangTai(false);
        }
    }, []);

    useEffect(() => {
        taiDanhSachSanPham();
    }, [taiDanhSachSanPham]);

    useSuKienWebSocket<SuKienCapNhatTonKho>(
        SU_KIEN_WEBSOCKET.CAP_NHAT_TON_KHO,
        (suKien) => {
            setDanhSachSanPham((truocDo) =>
                truocDo.map((sp) =>
                    sp.id === suKien.productId
                        ? {
                              ...sp,
                              availableStock: suKien.availableStock,
                              reservedStock: suKien.reservedStock,
                              soldStock: suKien.soldStock,
                          }
                        : sp
                )
            );
        },
        []
    );

    const moHopThoaiTaoMoi = () => {
        setSanPhamDangSua(null);
        setTenSanPham('');
        setDanhMuc(DANH_MUC_SAN_PHAM[0].ten);
        setThuongHieu('Apple');
        setGiaBan('9990000');
        setGiaGoc('12990000');
        setGiaSanAnToan('8000000');
        setTongTonKho('50');
        setDuongDanAnh(ANH_SAN_PHAM_CO_SAN[0].duongDan);
        setNhanNoiBat('FLASH SALE');
        setLaFlashSale(true);
        setMoTa('');
        setMoHopThoai(true);
    };

    const moHopThoaiChinhSua = (sanPham: SanPham) => {
        setSanPhamDangSua(sanPham);
        setTenSanPham(sanPham.name);
        setDanhMuc(sanPham.category || DANH_MUC_SAN_PHAM[0].ten);
        setThuongHieu(sanPham.brand || '');
        setGiaBan(String(Number(sanPham.price)));
        setGiaGoc(sanPham.originalPrice ? String(Number(sanPham.originalPrice)) : '');
        setGiaSanAnToan(sanPham.safetyFloorPrice ? String(Number(sanPham.safetyFloorPrice)) : '');
        setTongTonKho(String(sanPham.totalStock));
        setDuongDanAnh(sanPham.imageUrl || ANH_SAN_PHAM_CO_SAN[0].duongDan);
        setNhanNoiBat(sanPham.badge || '');
        setLaFlashSale(Boolean(sanPham.isFlashSale));
        setMoTa(sanPham.description || '');
        setMoHopThoai(true);
    };

    const xuLyLuuSanPham = async (suKien: FormEvent) => {
        suKien.preventDefault();
        setDangLuu(true);
        try {
            if (sanPhamDangSua) {
                const duLieuGui: Record<string, any> = {
                    name: tenSanPham,
                    category: danhMuc,
                    brand: thuongHieu,
                    originalPrice: giaGoc ? Number(giaGoc) : Number(giaBan),
                    imageUrl: duongDanAnh,
                    badge: nhanNoiBat,
                    description: moTa,
                };
                if (laQuanTri && giaSanAnToan) {
                    duLieuGui.safetyFloorPrice = Number(giaSanAnToan);
                }
                const phanHoi = await goiApi.patch<SanPham>(
                    DIEM_CUOI_API.CHI_TIET_SAN_PHAM_GOC(sanPhamDangSua.id),
                    duLieuGui
                );
                setDanhSachSanPham((truocDo) =>
                    truocDo.map((sp) => (sp.id === sanPhamDangSua.id ? { ...sp, ...phanHoi.data } : sp))
                );
                toast.success(`Đã cập nhật "${phanHoi.data.name}"`);
            } else {
                const phanHoi = await goiApi.post<SanPham>(DIEM_CUOI_API.QUAN_TRI_SAN_PHAM_GOC, {
                    name: tenSanPham,
                    category: danhMuc,
                    brand: thuongHieu,
                    originalPrice: giaGoc ? Number(giaGoc) : Number(giaBan),
                    safetyFloorPrice: giaSanAnToan ? Number(giaSanAnToan) : undefined,
                    price: Number(giaBan),
                    totalStock: Number(tongTonKho),
                    imageUrl: duongDanAnh,
                    badge: nhanNoiBat,
                    description: moTa,
                });
                taiDanhSachSanPham();
                toast.success(`Đã thêm sản phẩm gốc "${phanHoi.data.name}"`);
            }
            setMoHopThoai(false);
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Lưu sản phẩm thất bại');
        } finally {
            setDangLuu(false);
        }
    };

    const xuLyNhapKho = async (sanPham: SanPham, soLuongThem: number) => {
        if (!Number.isFinite(soLuongThem) || soLuongThem <= 0) {
            toast.error('Số lượng nhập kho phải lớn hơn 0');
            return;
        }
        try {
            const phanHoi = await goiApi.patch<SanPham>(
                DIEM_CUOI_API.NHAP_THEM_KHO_SAN_PHAM(sanPham.id),
                { amount: soLuongThem }
            );
            setDanhSachSanPham((truocDo) =>
                truocDo.map((sp) => (sp.id === sanPham.id ? phanHoi.data : sp))
            );
            toast.success(`Đã nhập thêm +${soLuongThem} tồn kho cho "${sanPham.name}" (Realtime)`);
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Nhập kho thất bại');
        }
    };

    const xuLyNhapKhoTuyChinh = async (sanPham: SanPham) => {
        const giaTriNhap = window.prompt(
            `Nhập số lượng tồn kho muốn bổ sung cho "${sanPham.name}":`,
            '50'
        );
        if (!giaTriNhap) return;
        const soLuongThem = parseInt(giaTriNhap.trim(), 10);
        await xuLyNhapKho(sanPham, soLuongThem);
    };

    const xuLyXoaSanPham = async (sanPham: SanPham) => {
        if (!window.confirm(`Bạn chắc chắn muốn xóa "${sanPham.name}"?`)) return;
        try {
            await goiApi.delete(DIEM_CUOI_API.CHI_TIET_SAN_PHAM_GOC(sanPham.id));
            setDanhSachSanPham((truocDo) => truocDo.filter((sp) => sp.id !== sanPham.id));
            toast.success(`Đã ngừng kinh doanh sản phẩm #${sanPham.id}`);
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể xóa sản phẩm');
        }
    };

    const sanPhamDaLoc = danhSachSanPham.filter((sp) => {
        if (boLocTonKho === 'LOW' && !(sp.availableStock > 0 && sp.availableStock <= 15)) return false;
        if (boLocTonKho === 'OUT' && sp.availableStock > 0) return false;
        if (boLocTonKho === 'HELD' && sp.reservedStock <= 0) return false;
        if (!tuKhoaTimKiem.trim()) return true;
        const tuKhoa = tuKhoaTimKiem.toLowerCase();
        return (
            sp.name.toLowerCase().includes(tuKhoa) ||
            (sp.brand || '').toLowerCase().includes(tuKhoa) ||
            (sp.category || '').toLowerCase().includes(tuKhoa)
        );
    });

    if (dangTai) return <VongXoayTrang />;

    return (
        <div className="space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        {laVanHanh
                            ? 'Kho hàng & Nhập xuất Tồn kho'
                            : laQuanTri
                                ? 'Sản phẩm, Giá sàn & Tồn kho'
                                : 'Danh mục Sản phẩm & Tồn kho'}{' '}
                        <span className="text-[#d70018]">({danhSachSanPham.length})</span>
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        {laVanHanh
                            ? 'Theo dõi tồn kho gốc, phân bổ Flash Sale, suất đang giữ chỗ và bổ sung hàng vào kho thời gian thực'
                            : laQuanTri
                                ? 'Quản trị toàn bộ danh mục sản phẩm, thiết lập giá sàn an toàn (độc quyền ADMIN) và ngừng kinh doanh'
                                : 'Thêm mới, chỉnh thông tin sản phẩm và theo dõi tồn kho đồng bộ thời gian thực'}
                    </p>
                </div>
                {coQuyenQuanLyDanhMuc && (
                    <NutBam
                        onClick={moHopThoaiTaoMoi}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white font-bold gap-1.5 self-start"
                    >
                        <Plus className="w-4 h-4" />
                        Thêm sản phẩm
                    </NutBam>
                )}
            </div>

            {loi && (
                <div className="p-3 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm">
                    {loi}
                </div>
            )}

            {/* Thanh tìm kiếm và lọc nhanh trạng thái tồn kho */}
            <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="relative flex-1 min-w-[220px] max-w-sm">
                    <Search className="w-4 h-4 text-gray-400 absolute left-3 top-1/2 -translate-y-1/2" />
                    <input
                        type="text"
                        value={tuKhoaTimKiem}
                        onChange={(e) => setTuKhoaTimKiem(e.target.value)}
                        placeholder="Tìm tên sản phẩm, hãng, danh mục..."
                        className="w-full h-9 pl-9 pr-3 rounded-xl border border-gray-200 text-sm focus:outline-none focus:ring-2 focus:ring-red-200 focus:border-[#d70018]"
                    />
                </div>
                <div className="flex flex-wrap gap-1.5 text-xs">
                    {(
                        [
                            { khoa: 'ALL', nhan: `Tất cả (${danhSachSanPham.length})` },
                            {
                                khoa: 'LOW',
                                nhan: `Sắp hết (${danhSachSanPham.filter((sp) => sp.availableStock > 0 && sp.availableStock <= 15).length})`,
                            },
                            {
                                khoa: 'OUT',
                                nhan: `Hết hàng (${danhSachSanPham.filter((sp) => sp.availableStock <= 0).length})`,
                            },
                            {
                                khoa: 'HELD',
                                nhan: `Đang giữ chỗ (${danhSachSanPham.filter((sp) => sp.reservedStock > 0).length})`,
                            },
                        ] as { khoa: BoLocTonKho; nhan: string }[]
                    ).map((the) => (
                        <button
                            key={the.khoa}
                            type="button"
                            onClick={() => setBoLocTonKho(the.khoa)}
                            className={`px-3 py-1.5 rounded-full font-bold transition-colors cursor-pointer ${
                                boLocTonKho === the.khoa
                                    ? 'bg-[#d70018] text-white'
                                    : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                            }`}
                        >
                            {the.nhan}
                        </button>
                    ))}
                </div>
            </div>

            {/* Bảng danh sách sản phẩm */}
            <div className="rounded-xl border border-gray-200 overflow-x-auto">
                <table className="w-full text-left border-collapse">
                    <thead className="bg-gray-50 border-b border-gray-200 text-[11px] font-bold uppercase text-gray-500">
                        <tr>
                            <th className="px-4 py-3">Sản phẩm</th>
                            {laVanHanh ? (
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
                        {sanPhamDaLoc.map((sp) => (
                            <tr key={sp.id} className="hover:bg-red-50/20 transition-colors">
                                <td className="px-4 py-3">
                                    <div className="flex items-center gap-3 min-w-[240px]">
                                        <div className="relative w-11 h-11 rounded-lg border border-gray-100 bg-white shrink-0 overflow-hidden p-1">
                                            <Image
                                                src={layAnhSanPham(sp)}
                                                alt={sp.name}
                                                fill
                                                className="object-contain p-0.5"
                                                sizes="44px"
                                            />
                                        </div>
                                        <div className="min-w-0">
                                            <div className="font-bold text-gray-900 line-clamp-1 flex items-center gap-1.5">
                                                <span>
                                                    #{sp.id} {sp.name}
                                                </span>
                                                {sp.isFlashSale && (
                                                    <span className="inline-flex items-center px-1.5 py-0.5 rounded bg-red-50 text-[#d70018] text-[10px] font-extrabold shrink-0">
                                                        <Zap className="w-2.5 h-2.5 fill-[#d70018] mr-0.5" />
                                                        SALE
                                                    </span>
                                                )}
                                            </div>
                                            <div className="text-xs text-gray-400">
                                                {sp.brand} · {sp.category}
                                            </div>
                                        </div>
                                    </div>
                                </td>
                                {laVanHanh ? (
                                    <td className="px-3 py-3 text-center font-mono font-bold text-sky-800 whitespace-nowrap">
                                        {sp.masterStock ?? sp.totalStock}
                                    </td>
                                ) : (
                                    <td className="px-3 py-3 whitespace-nowrap">
                                        <div className="font-extrabold text-[#d70018]">
                                            {dinhDangTienTe(sp.price)}
                                        </div>
                                        {sp.originalPrice && Number(sp.originalPrice) > Number(sp.price) && (
                                            <div className="text-[11px] text-gray-400 line-through">
                                                {dinhDangTienTe(sp.originalPrice)}
                                            </div>
                                        )}
                                        {sp.safetyFloorPrice && (
                                            <div className="text-[10px] font-bold text-amber-700">
                                                Giá sàn: {dinhDangTienTe(sp.safetyFloorPrice)}
                                            </div>
                                        )}
                                    </td>
                                )}
                                <td className="px-3 py-3 text-center">
                                    <span
                                        className={`inline-block px-2 py-0.5 rounded-full font-mono font-bold text-xs ${
                                            sp.availableStock <= 0
                                                ? 'bg-red-100 text-[#d70018]'
                                                : sp.availableStock <= 15
                                                    ? 'bg-amber-100 text-amber-800'
                                                    : 'bg-emerald-100 text-emerald-700'
                                        }`}
                                    >
                                        {sp.availableStock}
                                    </span>
                                </td>
                                <td className="px-3 py-3 text-center font-mono font-semibold text-amber-700">
                                    {sp.reservedStock}
                                </td>
                                <td className="px-3 py-3 text-center font-mono font-semibold text-gray-700">
                                    {sp.soldStock}
                                </td>
                                <td className="px-3 py-3">
                                    <div className="flex items-center justify-end gap-1.5 whitespace-nowrap">
                                        {coQuyenNhapKho && (
                                            <>
                                                <button
                                                    type="button"
                                                    onClick={() => xuLyNhapKho(sp, 20)}
                                                    title="Nhập nhanh 20 sản phẩm vào kho"
                                                    className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-700 text-xs font-bold cursor-pointer"
                                                >
                                                    <PackagePlus className="w-3.5 h-3.5" />
                                                    +20
                                                </button>
                                                <button
                                                    type="button"
                                                    onClick={() => xuLyNhapKhoTuyChinh(sp)}
                                                    title="Nhập số lượng tồn kho tùy chỉnh"
                                                    className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-emerald-200 hover:bg-emerald-50 text-emerald-800 text-xs font-bold cursor-pointer"
                                                >
                                                    Nhập SL...
                                                </button>
                                            </>
                                        )}
                                        {coQuyenQuanLyDanhMuc && (
                                            <button
                                                type="button"
                                                onClick={() => moHopThoaiChinhSua(sp)}
                                                title="Chỉnh sửa"
                                                className="p-1.5 rounded-lg hover:bg-gray-100 text-gray-600 cursor-pointer"
                                            >
                                                <Pencil className="w-4 h-4" />
                                            </button>
                                        )}
                                        {laQuanTri && (
                                            <button
                                                type="button"
                                                onClick={() => xuLyXoaSanPham(sp)}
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

            {/* Hộp thoại thêm mới / chỉnh sửa sản phẩm */}
            {moHopThoai && (
                <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-2xl w-full max-w-lg max-h-[90vh] overflow-y-auto">
                        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-100">
                            <h2 className="text-lg font-extrabold text-gray-900">
                                {sanPhamDangSua
                                    ? `Chỉnh sửa #${sanPhamDangSua.id}`
                                    : 'Thêm sản phẩm Flash Sale mới'}
                            </h2>
                            <button
                                type="button"
                                onClick={() => setMoHopThoai(false)}
                                className="p-1 rounded-lg hover:bg-gray-100 cursor-pointer"
                            >
                                <X className="w-5 h-5" />
                            </button>
                        </div>

                        <form onSubmit={xuLyLuuSanPham} className="p-6 space-y-4 text-sm">
                            <div>
                                <label className="block font-bold text-gray-700 mb-1">Tên sản phẩm *</label>
                                <input
                                    type="text"
                                    required
                                    value={tenSanPham}
                                    onChange={(e) => setTenSanPham(e.target.value)}
                                    placeholder="VD: iPhone 16 Pro 256GB Chính Hãng"
                                    className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                />
                            </div>

                            <div className="grid grid-cols-2 gap-3">
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Danh mục *</label>
                                    <select
                                        value={danhMuc}
                                        onChange={(e) => setDanhMuc(e.target.value)}
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 bg-white focus:outline-none focus:border-[#d70018]"
                                    >
                                        {DANH_MUC_SAN_PHAM.map((dm) => (
                                            <option key={dm.ten} value={dm.ten}>
                                                {dm.ten}
                                            </option>
                                        ))}
                                    </select>
                                </div>
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Thương hiệu *</label>
                                    <input
                                        type="text"
                                        required
                                        value={thuongHieu}
                                        onChange={(e) => setThuongHieu(e.target.value)}
                                        placeholder="Apple, Samsung, LG..."
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                    />
                                </div>
                            </div>

                            <div className="grid grid-cols-2 gap-3">
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Giá bán (VNĐ) *</label>
                                    <input
                                        type="number"
                                        required
                                        min={1000}
                                        value={giaBan}
                                        onChange={(e) => setGiaBan(e.target.value)}
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                    />
                                </div>
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Giá gốc (VNĐ)</label>
                                    <input
                                        type="number"
                                        min={0}
                                        value={giaGoc}
                                        onChange={(e) => setGiaGoc(e.target.value)}
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                    />
                                </div>
                            </div>

                            <div>
                                <label className="block font-bold text-gray-700 mb-1">
                                    Giá sàn an toàn (VNĐ){' '}
                                    <span className="text-[11px] font-semibold text-[#d70018]">
                                        {laQuanTri ? '(Độc quyền ADMIN)' : '(Chỉ ADMIN được thay đổi)'}
                                    </span>
                                </label>
                                <input
                                    type="number"
                                    min={0}
                                    value={giaSanAnToan}
                                    onChange={(e) => setGiaSanAnToan(e.target.value)}
                                    disabled={!laQuanTri && Boolean(sanPhamDangSua)}
                                    className="w-full h-10 px-3 rounded-xl border border-amber-300 bg-amber-50/40 focus:outline-none focus:border-[#d70018] disabled:bg-gray-100 disabled:text-gray-400"
                                />
                            </div>

                            <div className="grid grid-cols-2 gap-3">
                                {!sanPhamDangSua && (
                                    <div>
                                        <label className="block font-bold text-gray-700 mb-1">
                                            Tồn kho ban đầu *
                                        </label>
                                        <input
                                            type="number"
                                            required
                                            min={1}
                                            value={tongTonKho}
                                            onChange={(e) => setTongTonKho(e.target.value)}
                                            className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                        />
                                    </div>
                                )}
                                <div className={sanPhamDangSua ? 'col-span-2' : ''}>
                                    <label className="block font-bold text-gray-700 mb-1">Nhãn nổi bật</label>
                                    <input
                                        type="text"
                                        value={nhanNoiBat}
                                        onChange={(e) => setNhanNoiBat(e.target.value)}
                                        placeholder="FLASH SALE, BÁN CHẠY, MỚI..."
                                        className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                    />
                                </div>
                            </div>

                            <div>
                                <label className="block font-bold text-gray-700 mb-1">Hình ảnh sản phẩm</label>
                                <select
                                    value={duongDanAnh}
                                    onChange={(e) => setDuongDanAnh(e.target.value)}
                                    className="w-full h-10 px-3 rounded-xl border border-gray-200 bg-white focus:outline-none focus:border-[#d70018]"
                                >
                                    {ANH_SAN_PHAM_CO_SAN.map((anh) => (
                                        <option key={anh.duongDan} value={anh.duongDan}>
                                            {anh.nhan}
                                        </option>
                                    ))}
                                </select>
                            </div>

                            <div>
                                <label className="block font-bold text-gray-700 mb-1">Mô tả sản phẩm</label>
                                <textarea
                                    rows={3}
                                    value={moTa}
                                    onChange={(e) => setMoTa(e.target.value)}
                                    placeholder="Mô tả ngắn tính năng nổi bật..."
                                    className="w-full p-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018]"
                                />
                            </div>

                            <label className="flex items-center gap-2 font-semibold text-gray-800 cursor-pointer">
                                <input
                                    type="checkbox"
                                    checked={laFlashSale}
                                    onChange={(e) => setLaFlashSale(e.target.checked)}
                                    className="w-4 h-4 accent-[#d70018]"
                                />
                                <span>Hiển thị trong khu vực Flash Sale Giá Sốc</span>
                            </label>

                            <div className="flex justify-end gap-2 pt-2 border-t border-gray-100">
                                <NutBam type="button" bienThe="vien" onClick={() => setMoHopThoai(false)}>
                                    Hủy
                                </NutBam>
                                <NutBam
                                    type="submit"
                                    dangTai={dangLuu}
                                    disabled={dangLuu}
                                    className="bg-[#d70018] hover:bg-[#b30014] text-white font-bold"
                                >
                                    {sanPhamDangSua ? 'Lưu thay đổi' : 'Tạo sản phẩm'}
                                </NutBam>
                            </div>
                        </form>
                    </div>
                </div>
            )}
        </div>
    );
}
