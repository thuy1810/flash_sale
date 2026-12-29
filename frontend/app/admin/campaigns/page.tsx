'use client';

import { useState, useEffect, useCallback, FormEvent } from 'react';
import { toast } from 'sonner';
import { Flame, Plus, Clock, AlertOctagon, Upload, Layers } from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API } from '@/hang-so';
import { dinhDangTienTe, dinhDangNgayGio } from '@/thu-vien/tienIch';
import { DANH_MUC_SAN_PHAM } from '@/thu-vien/troGiupSanPham';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NutBam, NhanTrangThai, VongXoayTrang } from '@/thanh-phan/giao-dien';
import type { ChienDich, SanPham } from '@/kieu-du-lieu';

/** Trang quản lý chiến dịch Flash Sale, phân bổ tồn kho và danh sách sản phẩm khuyến mãi. */
export default function TrangQuanLyChienDich() {
    const { nguoiDung } = useXacThuc();
    const coQuyenChinhSua = nguoiDung?.role === 'ADMIN' || nguoiDung?.role === 'MERCHANDISER';
    const coQuyenDieuChinhPhanBo =
        nguoiDung?.role === 'ADMIN' ||
        nguoiDung?.role === 'MERCHANDISER' ||
        nguoiDung?.role === 'OPERATIONS';

    const [danhSachChienDich, setDanhSachChienDich] = useState<ChienDich[]>([]);
    const [chienDichDangChon, setChienDichDangChon] = useState<ChienDich | null>(null);
    const [danhSachMuc, setDanhSachMuc] = useState<SanPham[]>([]);
    const [tatCaSanPham, setTatCaSanPham] = useState<SanPham[]>([]);
    const [dangTai, setDangTai] = useState(true);

    // Biểu mẫu tạo chiến dịch mới
    const [hienBieuMauTao, setHienBieuMauTao] = useState(false);
    const [tenChienDich, setTenChienDich] = useState('');
    const [thoiGianBatDau, setThoiGianBatDau] = useState(() =>
        new Date(Date.now() + 10 * 60000).toISOString().slice(0, 16)
    );
    const [thoiGianKetThuc, setThoiGianKetThuc] = useState(() =>
        new Date(Date.now() + 4 * 3600000).toISOString().slice(0, 16)
    );

    // Biểu mẫu thêm sản phẩm lẻ vào chiến dịch
    const [maSanPhamChon, setMaSanPhamChon] = useState('');
    const [giaKhuyenMai, setGiaKhuyenMai] = useState('');
    const [soLuongPhanBo, setSoLuongPhanBo] = useState('20');
    const [gioiHanMoiTaiKhoan, setGioiHanMoiTaiKhoan] = useState('2');

    // Biểu mẫu thêm hàng loạt theo danh mục
    const [tenDanhMuc, setTenDanhMuc] = useState(DANH_MUC_SAN_PHAM[0].ten);
    const [phanTramGiamDanhMuc, setPhanTramGiamDanhMuc] = useState('15');

    const taiChienDich = useCallback(async () => {
        try {
            const [phanHoiChienDich, phanHoiSanPham] = await Promise.all([
                goiApi.get<ChienDich[]>(DIEM_CUOI_API.QUAN_TRI_CHIEN_DICH),
                goiApi.get<SanPham[]>(DIEM_CUOI_API.QUAN_TRI_SAN_PHAM),
            ]);
            setDanhSachChienDich(phanHoiChienDich.data);
            setTatCaSanPham(phanHoiSanPham.data);
            if (!chienDichDangChon && phanHoiChienDich.data.length > 0) {
                setChienDichDangChon(phanHoiChienDich.data[0]);
            }
        } finally {
            setDangTai(false);
        }
    }, [chienDichDangChon]);

    useEffect(() => {
        taiChienDich();
    }, [taiChienDich]);

    const taiDanhSachMuc = useCallback(async (maChienDich: number) => {
        const phanHoi = await goiApi.get<SanPham[]>(DIEM_CUOI_API.SAN_PHAM_CHIEN_DICH(maChienDich));
        setDanhSachMuc(phanHoi.data);
    }, []);

    useEffect(() => {
        if (chienDichDangChon) taiDanhSachMuc(chienDichDangChon.id);
    }, [chienDichDangChon, taiDanhSachMuc]);

    const xuLyTaoChienDich = async (suKien: FormEvent) => {
        suKien.preventDefault();
        try {
            const phanHoi = await goiApi.post<ChienDich>(DIEM_CUOI_API.QUAN_TRI_CHIEN_DICH, {
                campaignName: tenChienDich,
                startAt: new Date(thoiGianBatDau).toISOString(),
                endAt: new Date(thoiGianKetThuc).toISOString(),
            });
            toast.success(`Đã tạo chiến dịch "${phanHoi.data.campaignName}"`);
            setHienBieuMauTao(false);
            setTenChienDich('');
            setChienDichDangChon(phanHoi.data);
            taiChienDich();
        } catch {
            // Thông báo lỗi đã được bộ chặn HTTP hiển thị
        }
    };

    const xuLyGiaHan = async (chienDich: ChienDich) => {
        const thoiGianKetThucMoi = new Date(
            Math.max(Date.now(), new Date(chienDich.endAt).getTime()) + 2 * 3600000
        ).toISOString();
        try {
            const phanHoi = await goiApi.post<ChienDich>(
                DIEM_CUOI_API.GIA_HAN_CHIEN_DICH(chienDich.id),
                {
                    newEndAt: thoiGianKetThucMoi,
                    reason: 'Gia hạn thêm 2 giờ phục vụ khách săn sale',
                }
            );
            toast.success(`Đã gia hạn chiến dịch #${chienDich.id} thêm 2 giờ`);
            setChienDichDangChon(phanHoi.data);
            taiChienDich();
        } catch {
            // Đã xử lý qua bộ chặn HTTP
        }
    };

    const xuLyHuyKhanCap = async (chienDich: ChienDich) => {
        if (!window.confirm(`HỦY KHẨN CẤP chiến dịch "${chienDich.campaignName}"?`)) return;
        try {
            const phanHoi = await goiApi.post<ChienDich>(
                DIEM_CUOI_API.HUY_KHAN_CAP_CHIEN_DICH(chienDich.id),
                {
                    reason: 'Hủy khẩn cấp bởi quản trị vận hành',
                }
            );
            toast.success(`Đã hủy khẩn cấp chiến dịch #${chienDich.id}`);
            setChienDichDangChon(phanHoi.data);
            taiChienDich();
        } catch {
            // Đã xử lý qua bộ chặn HTTP
        }
    };

    const xuLyThemSanPhamLe = async (suKien: FormEvent) => {
        suKien.preventDefault();
        if (!chienDichDangChon || !maSanPhamChon) return;
        try {
            await goiApi.post(DIEM_CUOI_API.MUC_CHIEN_DICH(chienDichDangChon.id), {
                productId: Number(maSanPhamChon),
                salePrice: Number(giaKhuyenMai),
                allocatedQty: Number(soLuongPhanBo),
                maxQtyPerUser: Number(gioiHanMoiTaiKhoan),
            });
            toast.success('Đã thêm sản phẩm vào chiến dịch');
            taiDanhSachMuc(chienDichDangChon.id);
            taiChienDich();
        } catch {
            // Đã xử lý qua bộ chặn HTTP
        }
    };

    const xuLyThemTheoDanhMuc = async () => {
        if (!chienDichDangChon) return;
        try {
            const phanHoi = await goiApi.post(
                DIEM_CUOI_API.THEM_MUC_THEO_DANH_MUC(chienDichDangChon.id),
                {
                    category: tenDanhMuc,
                    discountPercent: Number(phanTramGiamDanhMuc),
                    allocatedQty: 20,
                    maxQtyPerUser: 2,
                }
            );
            toast.success(`Đã thêm ${phanHoi.data.addedCount} sản phẩm từ danh mục "${tenDanhMuc}"`);
            taiDanhSachMuc(chienDichDangChon.id);
            taiChienDich();
        } catch {
            // Đã xử lý qua bộ chặn HTTP
        }
    };

    const xuLyNhapExcel = async (tepTaiLen: File | null) => {
        if (!tepTaiLen || !chienDichDangChon) return;
        const duLieuForm = new FormData();
        duLieuForm.append('file', tepTaiLen);
        try {
            const phanHoi = await goiApi.post(
                DIEM_CUOI_API.NHAP_EXCEL_MUC_CHIEN_DICH(chienDichDangChon.id),
                duLieuForm,
                {
                    headers: { 'Content-Type': 'multipart/form-data' },
                }
            );
            toast.success(`Nhập Excel thành công: ${phanHoi.data.importedCount} sản phẩm`);
            taiDanhSachMuc(chienDichDangChon.id);
            taiChienDich();
        } catch {
            // Đã xử lý qua bộ chặn HTTP
        }
    };

    const xuLyDieuChinhPhanBo = async (mucSanPham: SanPham) => {
        if (!chienDichDangChon || !mucSanPham.campaignItemId) return;
        const toiThieuChoPhep = mucSanPham.reservedStock + mucSanPham.soldStock;
        const giaTriNhap = window.prompt(
            `Điều chỉnh tổng phân bổ kho Flash Sale cho "${mucSanPham.name}"\n(Hiện tại: ${mucSanPham.totalStock} · Tối thiểu: ${toiThieuChoPhep} · Kho gốc: ${mucSanPham.masterStock ?? '—'}):`,
            String(mucSanPham.totalStock + 10)
        );
        if (!giaTriNhap) return;
        const soLuongMoi = parseInt(giaTriNhap.trim(), 10);
        if (!Number.isFinite(soLuongMoi) || soLuongMoi < toiThieuChoPhep) {
            toast.error(`Số lượng phân bổ mới không được nhỏ hơn đang giữ + đã bán (${toiThieuChoPhep})`);
            return;
        }
        try {
            await goiApi.patch(
                DIEM_CUOI_API.CHI_TIET_MUC_CHIEN_DICH(chienDichDangChon.id, mucSanPham.campaignItemId),
                {
                    allocatedQty: soLuongMoi,
                }
            );
            toast.success(`Đã điều chỉnh phân bổ kho "${mucSanPham.name}" → ${soLuongMoi} suất`);
            taiDanhSachMuc(chienDichDangChon.id);
        } catch {
            // Đã xử lý qua bộ chặn HTTP
        }
    };

    if (dangTai) return <VongXoayTrang />;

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
                {coQuyenChinhSua && (
                    <NutBam
                        onClick={() => setHienBieuMauTao((hien) => !hien)}
                        className="bg-[#d70018] hover:bg-[#b30014] text-white font-bold gap-1.5 self-start"
                    >
                        <Plus className="w-4 h-4" />
                        Tạo chiến dịch mới
                    </NutBam>
                )}
            </div>

            {hienBieuMauTao && coQuyenChinhSua && (
                <form
                    onSubmit={xuLyTaoChienDich}
                    className="bg-red-50/40 border border-red-200 rounded-2xl p-4 grid grid-cols-1 md:grid-cols-4 gap-3 items-end text-sm"
                >
                    <div className="md:col-span-2">
                        <label className="block text-xs font-bold text-gray-700 mb-1">Tên chiến dịch *</label>
                        <input
                            type="text"
                            required
                            value={tenChienDich}
                            onChange={(e) => setTenChienDich(e.target.value)}
                            placeholder="VD: Siêu Sale Cuối Tuần 20H"
                            className="w-full h-9 px-3 rounded-lg border border-gray-300 bg-white"
                        />
                    </div>
                    <div>
                        <label className="block text-xs font-bold text-gray-700 mb-1">Bắt đầu *</label>
                        <input
                            type="datetime-local"
                            required
                            value={thoiGianBatDau}
                            onChange={(e) => setThoiGianBatDau(e.target.value)}
                            className="w-full h-9 px-2 rounded-lg border border-gray-300 bg-white text-xs"
                        />
                    </div>
                    <div>
                        <label className="block text-xs font-bold text-gray-700 mb-1">Kết thúc *</label>
                        <input
                            type="datetime-local"
                            required
                            value={thoiGianKetThuc}
                            onChange={(e) => setThoiGianKetThuc(e.target.value)}
                            className="w-full h-9 px-2 rounded-lg border border-gray-300 bg-white text-xs"
                        />
                    </div>
                    <div className="md:col-span-4 flex justify-end gap-2">
                        <NutBam type="button" bienThe="vien" kichThuoc="nho" onClick={() => setHienBieuMauTao(false)}>
                            Hủy
                        </NutBam>
                        <NutBam type="submit" kichThuoc="nho" className="bg-[#d70018] text-white">
                            Lưu chiến dịch
                        </NutBam>
                    </div>
                </form>
            )}

            {/* Danh sách thẻ chiến dịch */}
            <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
                {danhSachChienDich.map((chienDich) => (
                    <div
                        key={chienDich.id}
                        onClick={() => setChienDichDangChon(chienDich)}
                        className={`p-4 rounded-2xl border cursor-pointer transition-all space-y-2 ${
                            chienDichDangChon?.id === chienDich.id
                                ? 'border-[#d70018] bg-red-50/40 shadow-sm'
                                : 'border-gray-200 hover:border-red-200'
                        }`}
                    >
                        <div className="flex items-center justify-between gap-2">
                            <span className="font-mono text-xs text-gray-400">#{chienDich.id}</span>
                            <NhanTrangThai
                                bienThe={
                                    chienDich.status === 'ACTIVE'
                                        ? 'thanhCong'
                                        : chienDich.status === 'UPCOMING'
                                            ? 'canhBao'
                                            : 'nguyHiem'
                                }
                            >
                                {chienDich.status}
                            </NhanTrangThai>
                        </div>
                        <div className="font-extrabold text-sm text-gray-900 line-clamp-2">
                            {chienDich.campaignName}
                        </div>
                        <div className="text-[11px] text-gray-500 space-y-0.5">
                            <div>Bắt đầu: {dinhDangNgayGio(chienDich.startAt)}</div>
                            <div>Kết thúc: {dinhDangNgayGio(chienDich.endAt)}</div>
                            <div className="font-semibold text-[#d70018]">
                                {chienDich.itemCount} sản phẩm tham gia
                            </div>
                        </div>
                        {coQuyenChinhSua &&
                            (chienDich.status === 'ACTIVE' || chienDich.status === 'UPCOMING') && (
                                <div className="flex gap-1.5 pt-1" onClick={(e) => e.stopPropagation()}>
                                    <button
                                        type="button"
                                        onClick={() => xuLyGiaHan(chienDich)}
                                        className="flex-1 inline-flex items-center justify-center gap-1 py-1 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-700 text-[11px] font-bold cursor-pointer"
                                    >
                                        <Clock className="w-3 h-3" /> +2 giờ
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => xuLyHuyKhanCap(chienDich)}
                                        className="flex-1 inline-flex items-center justify-center gap-1 py-1 rounded-lg bg-red-50 hover:bg-red-100 text-[#d70018] text-[11px] font-bold cursor-pointer"
                                    >
                                        <AlertOctagon className="w-3 h-3" /> Hủy khẩn
                                    </button>
                                </div>
                            )}
                    </div>
                ))}
            </div>

            {/* Danh sách sản phẩm trong chiến dịch đang chọn và công cụ bổ sung */}
            {chienDichDangChon && (
                <div className="space-y-4 pt-2 border-t border-gray-100">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                        <h2 className="text-lg font-extrabold text-gray-900">
                            Sản phẩm trong:{' '}
                            <span className="text-[#d70018]">{chienDichDangChon.campaignName}</span> (
                            {danhSachMuc.length})
                        </h2>
                        {coQuyenChinhSua && (
                            <div className="flex flex-wrap items-center gap-2">
                                <select
                                    value={tenDanhMuc}
                                    onChange={(e) => setTenDanhMuc(e.target.value)}
                                    className="h-8 px-2 rounded-lg border border-gray-200 text-xs"
                                >
                                    {DANH_MUC_SAN_PHAM.map((dm) => (
                                        <option key={dm.ten} value={dm.ten}>
                                            {dm.ten}
                                        </option>
                                    ))}
                                </select>
                                <input
                                    type="number"
                                    min={1}
                                    max={70}
                                    value={phanTramGiamDanhMuc}
                                    onChange={(e) => setPhanTramGiamDanhMuc(e.target.value)}
                                    className="w-16 h-8 px-2 rounded-lg border border-gray-200 text-xs"
                                    title="% giảm"
                                />
                                <NutBam
                                    kichThuoc="nho"
                                    bienThe="vien"
                                    onClick={xuLyThemTheoDanhMuc}
                                    className="gap-1 text-xs"
                                >
                                    <Layers className="w-3.5 h-3.5" /> Thêm theo danh mục
                                </NutBam>
                                <label className="inline-flex items-center gap-1 px-3 h-8 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-700 text-xs font-bold cursor-pointer">
                                    <Upload className="w-3.5 h-3.5" />
                                    Nhập Excel (.xlsx)
                                    <input
                                        type="file"
                                        accept=".xlsx"
                                        className="hidden"
                                        onChange={(e) => xuLyNhapExcel(e.target.files?.[0] || null)}
                                    />
                                </label>
                            </div>
                        )}
                    </div>

                    {coQuyenChinhSua && (
                        <form
                            onSubmit={xuLyThemSanPhamLe}
                            className="bg-gray-50 rounded-xl border border-gray-200 p-3.5 grid grid-cols-1 sm:grid-cols-5 gap-2.5 items-end text-xs"
                        >
                            <div className="sm:col-span-2">
                                <label className="block font-bold text-gray-700 mb-1">Thêm sản phẩm lẻ</label>
                                <select
                                    required
                                    value={maSanPhamChon}
                                    onChange={(e) => setMaSanPhamChon(e.target.value)}
                                    className="w-full h-9 px-2 rounded-lg border border-gray-200 bg-white"
                                >
                                    <option value="">-- Chọn sản phẩm --</option>
                                    {tatCaSanPham.map((sp) => (
                                        <option key={sp.id} value={sp.id}>
                                            #{sp.id} {sp.name} (Gốc: {dinhDangTienTe(sp.originalPrice || sp.price)})
                                        </option>
                                    ))}
                                </select>
                            </div>
                            <div>
                                <label className="block font-bold text-gray-700 mb-1">Giá KM (VNĐ)</label>
                                <input
                                    type="number"
                                    required
                                    min={1000}
                                    value={giaKhuyenMai}
                                    onChange={(e) => setGiaKhuyenMai(e.target.value)}
                                    placeholder="VD: 19900000"
                                    className="w-full h-9 px-2 rounded-lg border border-gray-200 bg-white"
                                />
                            </div>
                            <div className="grid grid-cols-2 gap-1.5">
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Phân bổ</label>
                                    <input
                                        type="number"
                                        required
                                        min={1}
                                        value={soLuongPhanBo}
                                        onChange={(e) => setSoLuongPhanBo(e.target.value)}
                                        className="w-full h-9 px-2 rounded-lg border border-gray-200 bg-white"
                                    />
                                </div>
                                <div>
                                    <label className="block font-bold text-gray-700 mb-1">Max/TK</label>
                                    <input
                                        type="number"
                                        required
                                        min={1}
                                        value={gioiHanMoiTaiKhoan}
                                        onChange={(e) => setGioiHanMoiTaiKhoan(e.target.value)}
                                        className="w-full h-9 px-2 rounded-lg border border-gray-200 bg-white"
                                    />
                                </div>
                            </div>
                            <NutBam type="submit" kichThuoc="nho" className="h-9 bg-[#d70018] text-white font-bold">
                                Thêm vào đợt
                            </NutBam>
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
                                    {coQuyenDieuChinhPhanBo && (
                                        <th className="px-3 py-2.5 text-right">Kho chiến dịch</th>
                                    )}
                                </tr>
                            </thead>
                            <tbody className="divide-y divide-gray-100">
                                {danhSachMuc.map((muc) => (
                                    <tr key={muc.campaignItemId || muc.id} className="hover:bg-red-50/20">
                                        <td className="px-3 py-2.5">
                                            <div className="font-bold text-gray-900">{muc.name}</div>
                                            <div className="text-[11px] text-gray-400 font-mono">
                                                {muc.skuCode} · {muc.supplierCode}
                                            </div>
                                        </td>
                                        <td className="px-3 py-2.5 whitespace-nowrap">
                                            <div className="text-gray-500 line-through">
                                                {dinhDangTienTe(muc.originalPrice || muc.price)}
                                            </div>
                                            {muc.safetyFloorPrice && (
                                                <div className="text-[10px] text-amber-700 font-semibold">
                                                    Sàn: {dinhDangTienTe(muc.safetyFloorPrice)}
                                                </div>
                                            )}
                                        </td>
                                        <td className="px-3 py-2.5 font-extrabold text-[#d70018] whitespace-nowrap">
                                            {dinhDangTienTe(muc.price)}
                                        </td>
                                        <td className="px-3 py-2.5 text-center font-mono font-bold">
                                            {muc.maxQtyPerUser}
                                        </td>
                                        <td className="px-3 py-2.5 text-center font-mono">{muc.totalStock}</td>
                                        <td className="px-3 py-2.5 text-center font-mono font-bold text-emerald-700">
                                            {muc.availableStock}
                                        </td>
                                        <td className="px-3 py-2.5 text-center font-mono font-bold text-amber-700">
                                            {muc.reservedStock}
                                        </td>
                                        <td className="px-3 py-2.5 text-center font-mono font-bold text-gray-800">
                                            {muc.soldStock}
                                        </td>
                                        {coQuyenDieuChinhPhanBo && (
                                            <td className="px-3 py-2.5 text-right whitespace-nowrap">
                                                <button
                                                    type="button"
                                                    onClick={() => xuLyDieuChinhPhanBo(muc)}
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
