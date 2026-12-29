'use client';

import { useEffect, useRef } from 'react';
import { useNguCanhWebSocket } from '@/ngu-canh/NguCanhWebSocket';

/**
 * Hook đăng ký lắng nghe một sự kiện WebSocket từ máy chủ Spring Boot (/ws/events).
 */
export function useSuKienWebSocket<T>(
    tenSuKien: string,
    hamXuLy: (duLieu: T) => void,
    phuThuoc: React.DependencyList = []
) {
    const { dangKySuKien } = useNguCanhWebSocket();
    const thamChieuHam = useRef(hamXuLy);

    useEffect(() => {
        thamChieuHam.current = hamXuLy;
    }, [hamXuLy]);

    useEffect(() => {
        return dangKySuKien(tenSuKien, (duLieu: T) => {
            thamChieuHam.current(duLieu);
        });
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [dangKySuKien, tenSuKien, ...phuThuoc]);
}
