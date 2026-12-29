/**
 * Trình gọi HTTP API dùng Axios: tự động gắn JWT, tự làm mới token khi hết hạn và hiển thị thông báo lỗi tiếng Việt.
 */

import axios from 'axios';
import { toast } from 'sonner';
import { layDiaChiApiGoc, DIEM_CUOI_API, KHOA_LUU_TRU } from '@/hang-so';

const goiApi = axios.create({
    withCredentials: true,
    headers: {
        'Content-Type': 'application/json',
    },
});

goiApi.interceptors.request.use((cauHinh) => {
    cauHinh.baseURL = layDiaChiApiGoc();
    if (typeof window !== 'undefined') {
        const maTruyCap = localStorage.getItem(KHOA_LUU_TRU.MA_TRUY_CAP);
        if (maTruyCap) {
            cauHinh.headers.Authorization = `Bearer ${maTruyCap}`;
        }
    }
    return cauHinh;
});

let tienTrinhLamMoi: Promise<string | null> | null = null;

goiApi.interceptors.response.use(
    (phanHoi) => phanHoi,
    async (loi) => {
        const cauHinhGoc = loi.config || {};
        const duongDan: string = cauHinhGoc.url || '';
        const laApiXacThuc =
            duongDan.includes('/auth/login') ||
            duongDan.includes('/auth/register') ||
            duongDan.includes('/auth/verify-2fa') ||
            duongDan.includes('/auth/refresh');

        // Tự động làm mới Access Token một lần khi nhận HTTP 401
        if (loi.response?.status === 401 && !laApiXacThuc && !cauHinhGoc._daThuLai && typeof window !== 'undefined') {
            cauHinhGoc._daThuLai = true;
            try {
                if (!tienTrinhLamMoi) {
                    tienTrinhLamMoi = axios
                        .post(`${layDiaChiApiGoc()}${DIEM_CUOI_API.LAM_MOI_TOKEN}`, {}, { withCredentials: true })
                        .then((ketQua) => {
                            const maMoi = ketQua.data?.accessToken || null;
                            if (maMoi) luuMaTruyCap(maMoi);
                            return maMoi;
                        })
                        .catch(() => null)
                        .finally(() => {
                            tienTrinhLamMoi = null;
                        });
                }
                const maMoi = await tienTrinhLamMoi;
                if (maMoi) {
                    cauHinhGoc.headers = cauHinhGoc.headers || {};
                    cauHinhGoc.headers.Authorization = `Bearer ${maMoi}`;
                    return goiApi(cauHinhGoc);
                }
            } catch {
                // Chuyển về trang đăng nhập nếu làm mới thất bại
            }
            localStorage.removeItem(KHOA_LUU_TRU.MA_TRUY_CAP);
            window.location.href = '/login';
            return Promise.reject(loi);
        }

        // Hiển thị thông báo lỗi từ máy chủ (trừ màn hình đăng nhập và hộp thoại CAPTCHA 429)
        const laThuThachCaptcha = loi.response?.status === 429 && loi.response?.data?.requireCaptcha;
        if (!laApiXacThuc && !laThuThachCaptcha && loi.response) {
            const thongDiep = loi.response.data?.message || 'Đã xảy ra lỗi hệ thống';
            toast.error(thongDiep);
        }

        return Promise.reject(loi);
    }
);

export function luuMaTruyCap(maToken: string): void {
    if (typeof window !== 'undefined') {
        localStorage.setItem(KHOA_LUU_TRU.MA_TRUY_CAP, maToken);
    }
}

export function xoaMaTruyCap(): void {
    if (typeof window !== 'undefined') {
        localStorage.removeItem(KHOA_LUU_TRU.MA_TRUY_CAP);
    }
}

export { goiApi };
