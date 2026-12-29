'use client';

import { useEffect, useState } from 'react';
import { goiApi } from '@/thu-vien/goiApi';
import { DIEM_CUOI_API } from '@/hang-so';

interface ThoiGianConLai {
    gio: string;
    phut: string;
    giay: string;
}

export interface ThuocTinhDemNguocFlashSale {
    thoiDiemDichIso?: string | null;
}

let doLechGioMayChuLuuTamMs: number | null = null;

/** Tính số giờ, phút, giây còn lại tính theo thời gian đồng bộ từ máy chủ. */
function tinhThoiGianConLai(
    thoiDiemDichIso: string | null | undefined,
    doLechGioMayChuMs: number
): ThoiGianConLai {
    const gioMayChuHienTai = Date.now() + doLechGioMayChuMs;
    let mocDichMs: number;

    if (thoiDiemDichIso) {
        mocDichMs = new Date(thoiDiemDichIso).getTime();
    } else {
        const ngayHienTai = new Date(gioMayChuHienTai);
        const khungGioTiepTheo = new Date(gioMayChuHienTai);
        const gioTiepTheo = Math.ceil((ngayHienTai.getHours() + 0.001) / 3) * 3;
        khungGioTiepTheo.setHours(gioTiepTheo, 0, 0, 0);
        mocDichMs = khungGioTiepTheo.getTime();
    }

    const chenhLech = Math.max(0, mocDichMs - gioMayChuHienTai);
    const tongSoGiay = Math.floor(chenhLech / 1000);
    const gio = String(Math.floor(tongSoGiay / 3600)).padStart(2, '0');
    const phut = String(Math.floor((tongSoGiay % 3600) / 60)).padStart(2, '0');
    const giay = String(tongSoGiay % 60).padStart(2, '0');
    return { gio, phut, giay };
}

/**
 * BR-01 & NFR-05: Đồng hồ đếm ngược đồng bộ theo giờ máy chủ (độ lệch <= 1 giây).
 */
export function DemNguocFlashSale({ thoiDiemDichIso }: ThuocTinhDemNguocFlashSale) {
    const [doLechMs, datDoLechMs] = useState<number>(doLechGioMayChuLuuTamMs ?? 0);
    const [thoiGian, datThoiGian] = useState<ThoiGianConLai>({
        gio: '00',
        phut: '00',
        giay: '00',
    });

    useEffect(() => {
        if (doLechGioMayChuLuuTamMs !== null) {
            datDoLechMs(doLechGioMayChuLuuTamMs);
            return;
        }
        goiApi
            .get<{ epochMillis: number }>(DIEM_CUOI_API.GIO_MAY_CHU)
            .then((phanHoi) => {
                const doLech = phanHoi.data.epochMillis - Date.now();
                doLechGioMayChuLuuTamMs = doLech;
                datDoLechMs(doLech);
            })
            .catch(() => {
                // Dự phòng độ lệch bằng 0 khi không lấy được giờ máy chủ
            });
    }, []);

    useEffect(() => {
        datThoiGian(tinhThoiGianConLai(thoiDiemDichIso, doLechMs));
        const boDem = setInterval(() => {
            datThoiGian(tinhThoiGianConLai(thoiDiemDichIso, doLechMs));
        }, 1000);
        return () => clearInterval(boDem);
    }, [thoiDiemDichIso, doLechMs]);

    return (
        <div className="inline-flex items-center gap-1.5 font-mono" title="Đồng bộ theo giờ máy chủ EFSS">
            <span className="inline-flex items-center justify-center min-w-[34px] h-8 px-1.5 rounded-md bg-gray-950 text-white text-sm font-extrabold shadow-inner">
                {thoiGian.gio}
            </span>
            <span className="text-white font-black text-base animate-pulse">:</span>
            <span className="inline-flex items-center justify-center min-w-[34px] h-8 px-1.5 rounded-md bg-gray-950 text-white text-sm font-extrabold shadow-inner">
                {thoiGian.phut}
            </span>
            <span className="text-white font-black text-base animate-pulse">:</span>
            <span className="inline-flex items-center justify-center min-w-[34px] h-8 px-1.5 rounded-md bg-gray-950 text-amber-300 text-sm font-extrabold shadow-inner">
                {thoiGian.giay}
            </span>
        </div>
    );
}
