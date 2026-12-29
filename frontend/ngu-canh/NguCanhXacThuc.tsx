'use client';

import {
    createContext,
    useContext,
    useState,
    useEffect,
    useCallback,
    ReactNode,
} from 'react';
import { goiApi, luuMaTruyCap, xoaMaTruyCap } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API, KHOA_LUU_TRU } from '@/hang-so';
import type { NguoiDung, PhanHoiXacThuc, ThongTinDangNhap, DuLieuDangKy } from '@/kieu-du-lieu';

interface KieuNguCanhXacThuc {
    nguoiDung: NguoiDung | null;
    dangTai: boolean;
    daDangNhap: boolean;
    laNhanVien: boolean;
    dangNhap: (thongTin: ThongTinDangNhap) => Promise<PhanHoiXacThuc>;
    xacMinhHaiLop: (maThuThach: string, maOtp: string) => Promise<PhanHoiXacThuc>;
    dangKy: (duLieu: DuLieuDangKy) => Promise<PhanHoiXacThuc>;
    dangXuat: () => Promise<void>;
}

const NguCanhXacThuc = createContext<KieuNguCanhXacThuc | null>(null);

/**
 * Nhà cung cấp trạng thái đăng nhập, xác thực 2FA OTP và phân quyền người dùng trên toàn ứng dụng.
 */
export function NhaCungCapXacThuc({ children }: { children: ReactNode }) {
    const [nguoiDung, datNguoiDung] = useState<NguoiDung | null>(null);
    const [dangTai, datDangTai] = useState(true);

    useEffect(() => {
        const taiHoSo = async () => {
            const maToken = localStorage.getItem(KHOA_LUU_TRU.MA_TRUY_CAP);
            if (!maToken) {
                datDangTai(false);
                return;
            }
            try {
                const phanHoi = await goiApi.get<NguoiDung>(DIEM_CUOI_API.HO_SO_CA_NHAN);
                datNguoiDung(phanHoi.data);
            } catch {
                xoaMaTruyCap();
            } finally {
                datDangTai(false);
            }
        };
        taiHoSo();
    }, []);

    const dangNhap = useCallback(async (thongTin: ThongTinDangNhap) => {
        const phanHoi = await goiApi.post<PhanHoiXacThuc>(DIEM_CUOI_API.DANG_NHAP, thongTin);
        const duLieu = phanHoi.data;
        if (!duLieu.requiresTwoFactor && duLieu.accessToken) {
            luuMaTruyCap(duLieu.accessToken);
            datNguoiDung(duLieu.user);
        }
        return duLieu;
    }, []);

    const xacMinhHaiLop = useCallback(async (maThuThach: string, maOtp: string) => {
        const phanHoi = await goiApi.post<PhanHoiXacThuc>(DIEM_CUOI_API.XAC_MINH_HAI_LOP, {
            challengeToken: maThuThach,
            otpCode: maOtp,
        });
        const duLieu = phanHoi.data;
        if (duLieu.accessToken) {
            luuMaTruyCap(duLieu.accessToken);
            datNguoiDung(duLieu.user);
        }
        return duLieu;
    }, []);

    const dangKy = useCallback(async (duLieu: DuLieuDangKy) => {
        const phanHoi = await goiApi.post<PhanHoiXacThuc>(DIEM_CUOI_API.DANG_KY, duLieu);
        const ketQua = phanHoi.data;
        if (!ketQua.requiresTwoFactor && ketQua.accessToken) {
            luuMaTruyCap(ketQua.accessToken);
            datNguoiDung(ketQua.user);
        }
        return ketQua;
    }, []);

    const dangXuat = useCallback(async () => {
        try {
            await goiApi.post(DIEM_CUOI_API.DANG_XUAT);
        } catch {
            // Bỏ qua lỗi mạng khi đăng xuất
        }
        xoaMaTruyCap();
        datNguoiDung(null);
    }, []);

    const laNhanVien = Boolean(nguoiDung && nguoiDung.role !== 'BUYER');

    return (
        <NguCanhXacThuc.Provider
            value={{
                nguoiDung,
                dangTai,
                daDangNhap: !!nguoiDung,
                laNhanVien,
                dangNhap,
                xacMinhHaiLop,
                dangKy,
                dangXuat,
            }}
        >
            {children}
        </NguCanhXacThuc.Provider>
    );
}

export function useXacThuc(): KieuNguCanhXacThuc {
    const nguCanh = useContext(NguCanhXacThuc);
    if (!nguCanh) {
        throw new Error('useXacThuc phải được sử dụng bên trong NhaCungCapXacThuc');
    }
    return nguCanh;
}
