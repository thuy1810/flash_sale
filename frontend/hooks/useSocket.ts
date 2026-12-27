'use client';

import { useEffect, useRef } from 'react';
import { useSocketContext } from '@/contexts/SocketContext';

/**
 * Hook subscribe vào một sự kiện WebSocket từ Spring Boot /ws/events
 */
export function useSocketEvent<T>(
    eventName: string,
    callback: (data: T) => void,
    deps: React.DependencyList = []
) {
    const { subscribe } = useSocketContext();
    const callbackRef = useRef(callback);

    useEffect(() => {
        callbackRef.current = callback;
    }, [callback]);

    useEffect(() => {
        return subscribe(eventName, (data: T) => {
            callbackRef.current(data);
        });
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [subscribe, eventName, ...deps]);
}
