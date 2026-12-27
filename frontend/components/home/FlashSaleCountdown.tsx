'use client';

import { useEffect, useState } from 'react';
import { api } from '@/lib/api';
import { API_ENDPOINTS } from '@/constants';

interface TimeLeft {
    hours: string;
    minutes: string;
    seconds: string;
}

interface FlashSaleCountdownProps {
    targetIso?: string | null;
}

let cachedServerOffsetMs: number | null = null;

function computeRemaining(targetIso: string | null | undefined, serverOffsetMs: number): TimeLeft {
    const serverNow = Date.now() + serverOffsetMs;
    let targetMs: number;

    if (targetIso) {
        targetMs = new Date(targetIso).getTime();
    } else {
        const nowDate = new Date(serverNow);
        const nextSlot = new Date(serverNow);
        const nextHour = Math.ceil((nowDate.getHours() + 0.001) / 3) * 3;
        nextSlot.setHours(nextHour, 0, 0, 0);
        targetMs = nextSlot.getTime();
    }

    const diff = Math.max(0, targetMs - serverNow);
    const totalSeconds = Math.floor(diff / 1000);
    const hours = String(Math.floor(totalSeconds / 3600)).padStart(2, '0');
    const minutes = String(Math.floor((totalSeconds % 3600) / 60)).padStart(2, '0');
    const seconds = String(totalSeconds % 60).padStart(2, '0');
    return { hours, minutes, seconds };
}

/**
 * BR-01 & NFR-05: Đồng hồ đếm ngược đồng bộ theo giờ máy chủ (độ lệch <= 1 giây).
 */
export function FlashSaleCountdown({ targetIso }: FlashSaleCountdownProps) {
    const [offsetMs, setOffsetMs] = useState<number>(cachedServerOffsetMs ?? 0);
    const [time, setTime] = useState<TimeLeft>({ hours: '00', minutes: '00', seconds: '00' });

    useEffect(() => {
        if (cachedServerOffsetMs !== null) {
            setOffsetMs(cachedServerOffsetMs);
            return;
        }
        api.get<{ epochMillis: number }>(API_ENDPOINTS.SERVER_TIME)
            .then((res) => {
                const offset = res.data.epochMillis - Date.now();
                cachedServerOffsetMs = offset;
                setOffsetMs(offset);
            })
            .catch(() => {
                // fallback 0 offset
            });
    }, []);

    useEffect(() => {
        setTime(computeRemaining(targetIso, offsetMs));
        const timer = setInterval(() => {
            setTime(computeRemaining(targetIso, offsetMs));
        }, 1000);
        return () => clearInterval(timer);
    }, [targetIso, offsetMs]);

    return (
        <div className="inline-flex items-center gap-1.5 font-mono" title="Đồng bộ theo giờ máy chủ EFSS">
            <span className="inline-flex items-center justify-center min-w-[34px] h-8 px-1.5 rounded-md bg-gray-950 text-white text-sm font-extrabold shadow-inner">
                {time.hours}
            </span>
            <span className="text-white font-black text-base animate-pulse">:</span>
            <span className="inline-flex items-center justify-center min-w-[34px] h-8 px-1.5 rounded-md bg-gray-950 text-white text-sm font-extrabold shadow-inner">
                {time.minutes}
            </span>
            <span className="text-white font-black text-base animate-pulse">:</span>
            <span className="inline-flex items-center justify-center min-w-[34px] h-8 px-1.5 rounded-md bg-gray-950 text-amber-300 text-sm font-extrabold shadow-inner">
                {time.seconds}
            </span>
        </div>
    );
}
