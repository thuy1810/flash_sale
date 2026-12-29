'use client';

import { useState, useEffect, useCallback } from 'react';
import Link from 'next/link';
import { toast } from 'sonner';
import {
    Banknote,
    Package,
    Clock,
    AlertTriangle,
    Users,
    ArrowRight,
    RefreshCw,
    TrendingUp,
    Lock,
    Activity,
    Cpu,
    ShieldAlert,
    Flame,
    BarChart3,
} from 'lucide-react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, SU_KIEN_WEBSOCKET } from '@/hang-so';
import { dinhDangTienTe } from '@/thu-vien/tienIch';
import { useSuKienWebSocket } from '@/moc-xu-ly/useSuKienWebSocket';
import { useXacThuc } from '@/ngu-canh/NguCanhXacThuc';
import { NutBam, VongXoayTrang } from '@/thanh-phan/giao-dien';
import type { ThongKeBoDem, TongQuanQuanTri } from '@/kieu-du-lieu';

interface DuLieuGiamSatHeThong {
    cache?: ThongKeBoDem;
    outbox?: {
        published?: number;
        pending?: number;
        dlq?: number;
    };
    rateLimitBlockedCount?: number;
    realtimeConnectedClients?: number;
}

/** Trang tổng quan quản trị & điều hành vận hành theo thời gian thực. */
export default function TrangTongQuanQuanTri() {
    const { nguoiDung } = useXacThuc();
    const [tongQuan, setTongQuan] = useState<TongQuanQuanTri | null>(null);
    const [duLieuGiamSat, setDuLieuGiamSat] = useState<DuLieuGiamSatHeThong | null>(null);
    const [dangTai, setDangTai] = useState(true);
    const [loi, setLoi] = useState<string | null>(null);
    const [dangThucThiTacVu, setDangThucThiTacVu] = useState(false);

    const laQuanTri = nguoiDung?.role === 'ADMIN';
    const laVanHanh = nguoiDung?.role === 'OPERATIONS';
    const laVanHanhHoacQuanTri = laQuanTri || laVanHanh;

    const taiTatCaDuLieu = useCallback(async () => {
        try {
            const [phanHoiTongQuan, phanHoiGiamSat] = await Promise.all([
                goiApi.get<TongQuanQuanTri>(DIEM_CUOI_API.TONG_QUAN_QUAN_TRI),
                goiApi.get<DuLieuGiamSatHeThong>(DIEM_CUOI_API.GIAM_SAT_HE_THONG),
            ]);
            setTongQuan(phanHoiTongQuan.data);
            setDuLieuGiamSat(phanHoiGiamSat.data);
            setLoi(null);
        } catch (err: any) {
            setLoi(err.response?.data?.message || 'Không thể tải dữ liệu tổng quan');
        } finally {
            setDangTai(false);
        }
    }, []);

    useEffect(() => {
        taiTatCaDuLieu();
    }, [taiTatCaDuLieu]);

    useSuKienWebSocket(SU_KIEN_WEBSOCKET.CAP_NHAT_TON_KHO, () => taiTatCaDuLieu(), [taiTatCaDuLieu]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.TAO_DON_HANG, () => taiTatCaDuLieu(), [taiTatCaDuLieu]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.DON_DA_THANH_TOAN, () => taiTatCaDuLieu(), [taiTatCaDuLieu]);
    useSuKienWebSocket(SU_KIEN_WEBSOCKET.DON_DA_HUY, () => taiTatCaDuLieu(), [taiTatCaDuLieu]);

    const chuyenCheDoNgatCong = async () => {
        const dangNgatHienTai = Boolean(tongQuan?.paymentCircuitBreaker?.forceGatewayOutage);
        try {
            await goiApi.post(DIEM_CUOI_API.CAU_HINH_GIA_LAP_THANH_TOAN, {
                forceGatewayOutage: !dangNgatHienTai,
            });
            toast.success(
                !dangNgatHienTai
                    ? 'Đã bật chế độ tạm ngắt cổng thanh toán giả lập'
                    : 'Đã khôi phục cổng thanh toán giả lập bình thường'
            );
            taiTatCaDuLieu();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể đổi cấu hình cổng thanh toán');
        }
    };

    const datDoTreCongThanhToan = async (doTreMs: number) => {
        try {
            await goiApi.post(DIEM_CUOI_API.CAU_HINH_GIA_LAP_THANH_TOAN, {
                artificialDelayMs: doTreMs,
            });
            toast.success(
                doTreMs === 0
                    ? 'Đã đặt độ trễ cổng thanh toán về 0ms (bình thường)'
                    : `Đã giả lập độ trễ cổng thanh toán ${doTreMs}ms`
            );
            taiTatCaDuLieu();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể cập nhật độ trễ');
        }
    };

    const xuLyQuetDonQuaHan = async () => {
        setDangThucThiTacVu(true);
        try {
            const phanHoi = await goiApi.post(DIEM_CUOI_API.QUET_DON_QUA_HAN);
            toast.success(phanHoi.data?.message || 'Đã hoàn tất quét đơn quá hạn');
            taiTatCaDuLieu();
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể quét đơn quá hạn');
        } finally {
            setDangThucThiTacVu(false);
        }
    };

    const xuLyDoiSoatNhanh = async () => {
        setDangThucThiTacVu(true);
        try {
            const phanHoi = await goiApi.get(DIEM_CUOI_API.DOI_SOAT_TON_KHO);
            if (phanHoi.data?.healthy) {
                toast.success(`Đối soát thành công ${phanHoi.data.totalInventoriesChecked} kho — Sai lệch = 0`);
            } else {
                toast.error(`Phát hiện ${phanHoi.data?.invariantDiscrepancies} sai lệch tồn kho!`);
            }
        } catch (err: any) {
            toast.error(err.response?.data?.message || 'Không thể chạy đối soát');
        } finally {
            setDangThucThiTacVu(false);
        }
    };

    if (dangTai) return <VongXoayTrang />;

    if (loi || !tongQuan) {
        return (
            <div className="text-center py-10 space-y-3">
                <p className="text-[#d70018] font-semibold">{loi || 'Không có dữ liệu'}</p>
                <NutBam onClick={taiTatCaDuLieu} className="bg-[#d70018] hover:bg-[#b30014] text-white">
                    Thử lại
                </NutBam>
            </div>
        );
    }

    const ngatMach = tongQuan.paymentCircuitBreaker;
    const boDem = tongQuan.cache || duLieuGiamSat?.cache;
    const hangDoiOutbox = duLieuGiamSat?.outbox;

    const danhSachLienKetNhanh = laVanHanh
        ? [
              {
                  duongDan: '/admin/products',
                  tieuDe: 'Kho hàng & Nhập xuất Tồn kho',
                  moTa: 'Lọc hàng sắp hết / hết hàng / đang giữ chỗ, nhập kho nhanh +20 hoặc nhập số lượng tùy chỉnh đồng bộ Realtime.',
                  bieuTuong: Package,
              },
              {
                  duongDan: '/admin/orders',
                  tieuDe: 'Xử lý Đơn chờ thanh toán',
                  moTa: 'Tra cứu đơn hàng theo mã/email, hủy đơn quá hạn và hoàn trả tồn kho ngay lập tức.',
                  bieuTuong: Clock,
              },
              {
                  duongDan: '/admin/reservations',
                  tieuDe: 'Giám sát Phiên giữ chỗ (10 phút)',
                  moTa: 'Theo dõi tổng số suất đang bị khách khóa tạm thời, nhả kho thủ công hoặc quét thu hồi quá hạn.',
                  bieuTuong: Lock,
              },
              {
                  duongDan: '/admin/reports',
                  tieuDe: 'Đối soát Tồn kho & Xuất Excel',
                  moTa: 'Kiểm tra toàn vẹn số liệu tồn kho (Còn lại + Đang giữ + Đã bán = Phân bổ) và xuất báo cáo vận hành.',
                  bieuTuong: BarChart3,
              },
          ]
        : laQuanTri
            ? [
                  {
                      duongDan: '/admin/users',
                      tieuDe: 'Quản lý Tài khoản & Phân quyền (Độc quyền ADMIN)',
                      moTa: 'Tạo tài khoản, cấp/thu hồi vai trò trong 5 nhóm quyền, khóa hoặc mở khóa tài khoản bị tạm khóa 15p.',
                      bieuTuong: Users,
                  },
                  {
                      duongDan: '/admin/products',
                      tieuDe: 'Danh mục Sản phẩm & Giá sàn an toàn (ADMIN)',
                      moTa: 'Thiết lập mức giá sàn bảo vệ lợi nhuận (chỉ ADMIN được sửa), quản lý sản phẩm và ngừng kinh doanh.',
                      bieuTuong: ShieldAlert,
                  },
                  {
                      duongDan: '/admin/campaigns',
                      tieuDe: 'Quản lý Chiến dịch Flash Sale',
                      moTa: 'Lập lịch mở/đóng tự động, gia hạn, hủy khẩn cấp, thêm SP lẻ/theo danh mục hoặc nhập từ tệp Excel (.xlsx).',
                      bieuTuong: Flame,
                  },
                  {
                      duongDan: '/admin/audit-logs',
                      tieuDe: 'Nhật ký Kiểm toán Hệ thống (Độc quyền ADMIN)',
                      moTa: 'Truy vết toàn bộ thay đổi nhạy cảm (phân quyền, sửa giá, tồn kho, giao dịch) kèm dữ liệu trước & sau.',
                      bieuTuong: Activity,
                  },
              ]
            : [
                  {
                      duongDan: '/admin/campaigns',
                      tieuDe: 'Quản lý Chiến dịch Flash Sale',
                      moTa: 'Lập lịch mở/đóng tự động, gia hạn, hủy khẩn cấp, thêm SP lẻ/theo danh mục hoặc nhập từ tệp Excel (.xlsx).',
                      bieuTuong: Flame,
                  },
                  {
                      duongDan: '/admin/reports',
                      tieuDe: 'Báo cáo Doanh thu & Xuất Excel',
                      moTa: 'Lọc thống kê theo nhà cung cấp và tải báo cáo doanh thu định dạng .xlsx / .csv.',
                      bieuTuong: BarChart3,
                  },
              ];

    return (
        <div className="space-y-6">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900">
                        {laVanHanh
                            ? 'Trung tâm Vận hành Kho & Xử lý Đơn hàng'
                            : laQuanTri
                                ? 'Bảng điều khiển Quản trị viên Hệ thống'
                                : 'Tổng quan Hoạt động Flash Sale'}
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        {laVanHanh
                            ? 'Tập trung điều phối tồn kho thực tế, xử lý đơn chờ thanh toán, nhả giữ chỗ 10 phút và đối soát sai lệch'
                            : laQuanTri
                                ? 'Quản trị toàn hệ thống: phân quyền 5 vai trò, chính sách giá sàn, kiểm toán bảo mật và giám sát hạ tầng'
                                : 'Theo dõi doanh thu, tồn kho và tiến độ các chiến dịch Flash Sale theo thời gian thực'}
                    </p>
                </div>
                <NutBam bienThe="vien" kichThuoc="nho" onClick={taiTatCaDuLieu} className="gap-1.5 self-start">
                    <RefreshCw className="w-3.5 h-3.5" />
                    Làm mới
                </NutBam>
            </div>

            {/* 4 thẻ chỉ số KPI tùy biến theo vai trò Vận hành hoặc Quản trị/Kinh doanh */}
            {laVanHanh ? (
                <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
                    <div className="rounded-2xl bg-gradient-to-br from-sky-700 to-teal-600 text-white p-5 shadow-md space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-white/85">Tồn kho khả dụng</span>
                            <Package className="w-5 h-5 text-sky-200" />
                        </div>
                        <div className="text-2xl font-extrabold font-mono">{tongQuan.totalAvailableStock} suất</div>
                        <div className="text-xs text-white/90">
                            Đã bán: {tongQuan.totalSoldStock} · Tổng {tongQuan.totalProducts} mã SP
                        </div>
                    </div>

                    <div className="rounded-2xl bg-amber-50 border border-amber-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-amber-800">Đang giữ chỗ (TTL 10p)</span>
                            <Lock className="w-5 h-5 text-amber-600" />
                        </div>
                        <div className="text-2xl font-extrabold text-amber-900 font-mono">
                            {tongQuan.totalReservedStock} suất
                        </div>
                        <div className="text-xs text-amber-900">
                            {tongQuan.activeReservationsCount} phiên đang khóa · Hoàn kho tự động ≤ 30s
                        </div>
                    </div>

                    <div className="rounded-2xl bg-red-50 border border-red-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-[#d70018]">Cảnh báo nhập kho</span>
                            <AlertTriangle className="w-5 h-5 text-[#d70018]" />
                        </div>
                        <div className="text-2xl font-extrabold text-[#d70018] font-mono">
                            {tongQuan.lowStockCount} sắp hết · {tongQuan.outOfStockCount} hết
                        </div>
                        <div className="text-xs text-red-900">Cần ưu tiên bổ sung tồn kho Realtime</div>
                    </div>

                    <div className="rounded-2xl bg-emerald-50 border border-emerald-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-emerald-800">Đơn chờ xử lý</span>
                            <Clock className="w-5 h-5 text-emerald-600" />
                        </div>
                        <div className="text-2xl font-extrabold text-emerald-900 font-mono">
                            {tongQuan.pendingOrdersCount} đơn chờ
                        </div>
                        <div className="text-xs text-emerald-900">
                            {tongQuan.paidOrdersCount} đã thanh toán / {tongQuan.totalOrders} tổng đơn
                        </div>
                    </div>
                </div>
            ) : (
                <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
                    <div className="rounded-2xl bg-gradient-to-br from-[#d70018] to-[#ff5e00] text-white p-5 shadow-md space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-white/85">Doanh thu đã thu</span>
                            <Banknote className="w-5 h-5 text-amber-300" />
                        </div>
                        <div className="text-2xl font-extrabold">{dinhDangTienTe(tongQuan.totalRevenue)}</div>
                        <div className="text-xs text-white/90">
                            {tongQuan.paidOrdersCount} đơn PAID / {tongQuan.totalOrders} tổng đơn
                        </div>
                    </div>

                    <div className="rounded-2xl bg-amber-50 border border-amber-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-amber-800">Đang xử lý</span>
                            <Clock className="w-5 h-5 text-amber-600" />
                        </div>
                        <div className="text-2xl font-extrabold text-gray-900 font-mono">
                            {tongQuan.pendingOrdersCount} đơn · {tongQuan.activeReservationsCount} lượt giữ
                        </div>
                        <div className="text-xs text-amber-900">Tự động thu hồi sau 10p (≤ 30s)</div>
                    </div>

                    <div className="rounded-2xl bg-emerald-50 border border-emerald-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-emerald-800">Tồn kho chiến dịch</span>
                            <Package className="w-5 h-5 text-emerald-600" />
                        </div>
                        <div className="text-2xl font-extrabold text-emerald-700 font-mono">
                            {tongQuan.totalAvailableStock}
                        </div>
                        <div className="text-xs text-emerald-900 flex items-center gap-2">
                            <span className="inline-flex items-center gap-0.5">
                                <Lock className="w-3 h-3" /> Giữ: {tongQuan.totalReservedStock}
                            </span>
                            <span>·</span>
                            <span className="inline-flex items-center gap-0.5">
                                <TrendingUp className="w-3 h-3" /> Bán: {tongQuan.totalSoldStock}
                            </span>
                        </div>
                    </div>

                    <div className="rounded-2xl bg-gray-50 border border-gray-200 p-5 space-y-2">
                        <div className="flex items-center justify-between">
                            <span className="text-xs font-bold uppercase tracking-wider text-gray-600">Sản phẩm &amp; User</span>
                            <Users className="w-5 h-5 text-[#d70018]" />
                        </div>
                        <div className="text-2xl font-extrabold text-gray-900 font-mono">
                            {tongQuan.totalProducts} SP · {tongQuan.totalUsers} User
                        </div>
                        <div className="text-xs text-gray-600 flex items-center gap-1.5">
                            <AlertTriangle className="w-3.5 h-3.5 text-amber-500" />
                            <span>
                                {tongQuan.lowStockCount} sắp hết · {tongQuan.outOfStockCount} hết hàng
                            </span>
                        </div>
                    </div>
                </div>
            )}

            {/* Bảng giám sát hiệu năng hạ tầng (Bộ đệm, Outbox/DLQ, Ngắt mạch, Chống bot) */}
            <div className="rounded-2xl border border-gray-200 bg-gray-50/70 p-5 space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                    <h2 className="text-sm font-extrabold uppercase tracking-wider text-gray-800 flex items-center gap-2">
                        <Activity className="w-4 h-4 text-[#d70018]" />
                        Giám sát Hiệu năng &amp; Điều hành Vận hành
                    </h2>
                    {laVanHanhHoacQuanTri && (
                        <div className="flex flex-wrap items-center gap-2">
                            <NutBam
                                kichThuoc="nho"
                                bienThe="vien"
                                disabled={dangThucThiTacVu}
                                onClick={xuLyQuetDonQuaHan}
                            >
                                Thu hồi đơn quá hạn ngay
                            </NutBam>
                            <NutBam
                                kichThuoc="nho"
                                bienThe="vien"
                                disabled={dangThucThiTacVu}
                                onClick={xuLyDoiSoatNhanh}
                            >
                                Chạy Đối soát Kho ngay
                            </NutBam>
                            <NutBam
                                kichThuoc="nho"
                                bienThe={ngatMach?.forceGatewayOutage ? 'macDinh' : 'vien'}
                                onClick={chuyenCheDoNgatCong}
                                className={ngatMach?.forceGatewayOutage ? 'bg-[#d70018] text-white' : ''}
                            >
                                {ngatMach?.forceGatewayOutage
                                    ? 'Khôi phục Cổng thanh toán'
                                    : 'Giả lập Ngắt Cổng Thanh toán'}
                            </NutBam>
                        </div>
                    )}
                </div>

                {laVanHanhHoacQuanTri && (
                    <div className="flex flex-wrap items-center gap-2 text-xs bg-white rounded-xl border border-gray-200 px-3.5 py-2.5">
                        <span className="font-bold text-gray-700">Độ trễ cổng thanh toán giả lập:</span>
                        {[
                            { nhan: '0ms (Bình thường)', soMs: 0 },
                            { nhan: '1.500ms (Chậm)', soMs: 1500 },
                            { nhan: '3.500ms (Timeout)', soMs: 3500 },
                        ].map((tuyChon) => (
                            <button
                                key={tuyChon.soMs}
                                type="button"
                                onClick={() => datDoTreCongThanhToan(tuyChon.soMs)}
                                className={`px-2.5 py-1 rounded-lg font-bold transition-colors cursor-pointer ${
                                    (ngatMach?.artificialDelayMs ?? 0) === tuyChon.soMs
                                        ? 'bg-[#d70018] text-white'
                                        : 'bg-gray-100 text-gray-700 hover:bg-red-50 hover:text-[#d70018]'
                                }`}
                            >
                                {tuyChon.nhan}
                            </button>
                        ))}
                    </div>
                )}

                <div className="grid grid-cols-1 md:grid-cols-3 gap-4 text-xs">
                    <div className="bg-white rounded-xl border border-gray-200 p-4 space-y-1.5">
                        <div className="font-extrabold text-gray-700 flex items-center gap-1.5">
                            <Cpu className="w-4 h-4 text-emerald-600" /> Read-Cache ({boDem?.backend || 'FALLBACK'})
                        </div>
                        <div className="text-xl font-extrabold font-mono text-emerald-700">
                            {boDem?.hitRatePercent ?? 0}% Hit Rate
                        </div>
                        <div className="text-gray-500">
                            Hits: <strong>{boDem?.hits ?? 0}</strong> · Misses: <strong>{boDem?.misses ?? 0}</strong>
                        </div>
                    </div>

                    <div className="bg-white rounded-xl border border-gray-200 p-4 space-y-1.5">
                        <div className="font-extrabold text-gray-700 flex items-center gap-1.5">
                            <ShieldAlert className="w-4 h-4 text-amber-600" /> Payment Circuit Breaker
                        </div>
                        <div
                            className={`text-xl font-extrabold font-mono ${
                                ngatMach?.state === 'OPEN' ? 'text-[#d70018]' : 'text-emerald-700'
                            }`}
                        >
                            {ngatMach?.state || 'CLOSED'}
                        </div>
                        <div className="text-gray-500">
                            Outage Sim: <strong>{ngatMach?.forceGatewayOutage ? 'ON' : 'OFF'}</strong> · Rate Limit Blocked:{' '}
                            <strong>{duLieuGiamSat?.rateLimitBlockedCount ?? 0}</strong>
                        </div>
                    </div>

                    <div className="bg-white rounded-xl border border-gray-200 p-4 space-y-1.5">
                        <div className="font-extrabold text-gray-700 flex items-center gap-1.5">
                            <TrendingUp className="w-4 h-4 text-blue-600" /> Transactional Outbox &amp; DLQ
                        </div>
                        <div className="text-xl font-extrabold font-mono text-gray-900">
                            {hangDoiOutbox?.published ?? 0} Published
                        </div>
                        <div className="text-gray-500">
                            Pending: <strong>{hangDoiOutbox?.pending ?? 0}</strong> · DLQ:{' '}
                            <strong className="text-[#d70018]">{hangDoiOutbox?.dlq ?? 0}</strong> · WS Clients:{' '}
                            <strong>{duLieuGiamSat?.realtimeConnectedClients ?? 0}</strong>
                        </div>
                    </div>
                </div>
            </div>

            {/* Lối tắt chức năng chính theo từng vai trò */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {danhSachLienKetNhanh.map((muc) => {
                    const BieuTuong = muc.bieuTuong;
                    return (
                        <Link
                            key={muc.duongDan}
                            href={muc.duongDan}
                            className="group rounded-2xl border border-gray-100 hover:border-red-200 bg-gray-50/50 hover:bg-red-50/30 p-5 transition-all flex flex-col justify-between gap-3"
                        >
                            <div className="w-10 h-10 rounded-xl bg-red-50 text-[#d70018] group-hover:bg-[#d70018] group-hover:text-white flex items-center justify-center transition-colors">
                                <BieuTuong className="w-5 h-5" />
                            </div>
                            <div>
                                <h3 className="font-extrabold text-gray-900 group-hover:text-[#d70018] flex items-center gap-1.5">
                                    {muc.tieuDe}
                                    <ArrowRight className="w-4 h-4 opacity-60 group-hover:translate-x-1 transition-transform" />
                                </h3>
                                <p className="text-xs text-gray-500 mt-1">{muc.moTa}</p>
                            </div>
                        </Link>
                    );
                })}
            </div>
        </div>
    );
}
