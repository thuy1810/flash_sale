'use client';

import {
    createContext,
    useContext,
    useState,
    useEffect,
    useCallback,
    ReactNode,
} from 'react';
import { KHOA_LUU_TRU } from '@/hang-so';
import type { SanPham, MucGioHang } from '@/kieu-du-lieu';

interface KieuNguCanhGioHang {
    danhSachMuc: MucGioHang[];
    tongSoLuong: number;
    tongTien: number;
    themSanPham: (sanPham: SanPham, soLuong: number) => void;
    xoaSanPham: (maSanPham: number) => void;
    capNhatSoLuong: (maSanPham: number, soLuong: number) => void;
    xoaTatCaGioHang: () => void;
}

const NguCanhGioHang = createContext<KieuNguCanhGioHang | null>(null);

interface ThuocTinhNhaCungCapGioHang {
    children: ReactNode;
}

/**
 * Nhà cung cấp trạng thái giỏ hàng lưu cục bộ trên trình duyệt (chưa trừ tồn kho cho đến khi đặt mua).
 */
export function NhaCungCapGioHang({ children }: ThuocTinhNhaCungCapGioHang) {
    const [danhSachMuc, datDanhSachMuc] = useState<MucGioHang[]>([]);
    const [daKhoiTao, datDaKhoiTao] = useState(false);

    // Đọc giỏ hàng từ localStorage khi khởi tạo
    useEffect(() => {
        const gioHangDaLuu = localStorage.getItem(KHOA_LUU_TRU.GIO_HANG);
        if (gioHangDaLuu) {
            try {
                datDanhSachMuc(JSON.parse(gioHangDaLuu));
            } catch {
                localStorage.removeItem(KHOA_LUU_TRU.GIO_HANG);
            }
        }
        datDaKhoiTao(true);
    }, []);

    // Đồng bộ giỏ hàng xuống localStorage mỗi khi thay đổi
    useEffect(() => {
        if (daKhoiTao) {
            localStorage.setItem(KHOA_LUU_TRU.GIO_HANG, JSON.stringify(danhSachMuc));
        }
    }, [danhSachMuc, daKhoiTao]);

    const themSanPham = useCallback((sanPham: SanPham, soLuong: number) => {
        datDanhSachMuc((truocDo) => {
            const viTriTonTai = truocDo.findIndex((muc) => muc.product.id === sanPham.id);

            if (viTriTonTai >= 0) {
                const danhSachMoi = [...truocDo];
                danhSachMoi[viTriTonTai] = {
                    ...danhSachMoi[viTriTonTai],
                    quantity: danhSachMoi[viTriTonTai].quantity + soLuong,
                };
                return danhSachMoi;
            }

            return [...truocDo, { product: sanPham, quantity: soLuong }];
        });
    }, []);

    const xoaSanPham = useCallback((maSanPham: number) => {
        datDanhSachMuc((truocDo) => truocDo.filter((muc) => muc.product.id !== maSanPham));
    }, []);

    const capNhatSoLuong = useCallback((maSanPham: number, soLuong: number) => {
        if (soLuong <= 0) {
            datDanhSachMuc((truocDo) => truocDo.filter((muc) => muc.product.id !== maSanPham));
            return;
        }

        datDanhSachMuc((truocDo) =>
            truocDo.map((muc) =>
                muc.product.id === maSanPham ? { ...muc, quantity: soLuong } : muc
            )
        );
    }, []);

    const xoaTatCaGioHang = useCallback(() => {
        datDanhSachMuc([]);
    }, []);

    const tongSoLuong = danhSachMuc.reduce((tong, muc) => tong + muc.quantity, 0);
    const tongTien = danhSachMuc.reduce(
        (tong, muc) => tong + muc.product.price * muc.quantity,
        0
    );

    return (
        <NguCanhGioHang.Provider
            value={{
                danhSachMuc,
                tongSoLuong,
                tongTien,
                themSanPham,
                xoaSanPham,
                capNhatSoLuong,
                xoaTatCaGioHang,
            }}
        >
            {children}
        </NguCanhGioHang.Provider>
    );
}

export function useGioHang(): KieuNguCanhGioHang {
    const nguCanh = useContext(NguCanhGioHang);
    if (!nguCanh) {
        throw new Error('useGioHang phải được sử dụng bên trong NhaCungCapGioHang');
    }
    return nguCanh;
}
