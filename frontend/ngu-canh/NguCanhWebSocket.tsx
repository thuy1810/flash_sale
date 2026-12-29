'use client';

import {
    createContext,
    useContext,
    useEffect,
    useRef,
    useState,
    useCallback,
    ReactNode,
} from 'react';
import { layDiaChiWebSocket } from '@/hang-so';

type HamXuLySuKien = (duLieu: any) => void;

interface KieuNguCanhWebSocket {
    daKetNoi: boolean;
    mocSuKienGanNhat: string | null;
    dangKySuKien: (tenSuKien: string, hamXuLy: HamXuLySuKien) => () => void;
}

const NguCanhWebSocket = createContext<KieuNguCanhWebSocket>({
    daKetNoi: false,
    mocSuKienGanNhat: null,
    dangKySuKien: () => () => {},
});

/**
 * Nhà cung cấp kết nối Native WebSocket duy nhất tới máy chủ Spring Boot (/ws/events).
 * Tự động kết nối lại khi mất mạng và phân phát sự kiện tới các thành phần đã đăng ký.
 */
export function NhaCungCapWebSocket({ children }: { children: ReactNode }) {
    const [daKetNoi, datDaKetNoi] = useState(false);
    const [mocSuKienGanNhat, datMocSuKienGanNhat] = useState<string | null>(null);
    const danhSachLangNgheRef = useRef<Map<string, Set<HamXuLySuKien>>>(new Map());

    const dangKySuKien = useCallback((tenSuKien: string, hamXuLy: HamXuLySuKien) => {
        const banDo = danhSachLangNgheRef.current;
        if (!banDo.has(tenSuKien)) {
            banDo.set(tenSuKien, new Set());
        }
        banDo.get(tenSuKien)!.add(hamXuLy);
        return () => {
            banDo.get(tenSuKien)?.delete(hamXuLy);
        };
    }, []);

    useEffect(() => {
        let ketNoiWs: WebSocket | null = null;
        let boHenKetNoiLai: ReturnType<typeof setTimeout> | null = null;
        let daHuy = false;

        const ketNoi = () => {
            if (daHuy) return;
            try {
                ketNoiWs = new WebSocket(layDiaChiWebSocket());

                ketNoiWs.onopen = () => {
                    if (!daHuy) datDaKetNoi(true);
                };

                ketNoiWs.onmessage = (suKienTinNhan) => {
                    try {
                        const daPhanTich = JSON.parse(suKienTinNhan.data);
                        const tenSuKien = daPhanTich?.event as string;
                        const duLieu = daPhanTich?.data;
                        if (daPhanTich?.timestamp) {
                            datMocSuKienGanNhat(daPhanTich.timestamp);
                        }
                        if (tenSuKien && danhSachLangNgheRef.current.has(tenSuKien)) {
                            danhSachLangNgheRef.current.get(tenSuKien)!.forEach((hamGoi) => hamGoi(duLieu));
                        }
                    } catch {
                        // Bỏ qua khung tin nhắn không hợp lệ
                    }
                };

                ketNoiWs.onclose = () => {
                    if (!daHuy) {
                        datDaKetNoi(false);
                        boHenKetNoiLai = setTimeout(ketNoi, 2500);
                    }
                };

                ketNoiWs.onerror = () => {
                    ketNoiWs?.close();
                };
            } catch {
                if (!daHuy) {
                    boHenKetNoiLai = setTimeout(ketNoi, 3000);
                }
            }
        };

        ketNoi();

        return () => {
            daHuy = true;
            if (boHenKetNoiLai) clearTimeout(boHenKetNoiLai);
            ketNoiWs?.close();
        };
    }, []);

    return (
        <NguCanhWebSocket.Provider value={{ daKetNoi, mocSuKienGanNhat, dangKySuKien }}>
            {children}
        </NguCanhWebSocket.Provider>
    );
}

export function useNguCanhWebSocket(): KieuNguCanhWebSocket {
    return useContext(NguCanhWebSocket);
}
