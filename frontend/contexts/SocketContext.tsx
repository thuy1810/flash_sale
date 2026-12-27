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
import { getWsEventsUrl } from '@/constants';

type EventHandler = (data: any) => void;

interface SocketContextType {
    isConnected: boolean;
    lastEventTimestamp: string | null;
    subscribe: (eventName: string, handler: EventHandler) => () => void;
}

const SocketContext = createContext<SocketContextType>({
    isConnected: false,
    lastEventTimestamp: null,
    subscribe: () => () => {},
});

/**
 * Single unified Native WebSocket context connecting to Spring Boot /ws/events.
 * Automatically reconnects with backoff and fans out typed events to subscribed components.
 */
export function SocketProvider({ children }: { children: ReactNode }) {
    const [isConnected, setIsConnected] = useState(false);
    const [lastEventTimestamp, setLastEventTimestamp] = useState<string | null>(null);
    const listenersRef = useRef<Map<string, Set<EventHandler>>>(new Map());

    const subscribe = useCallback((eventName: string, handler: EventHandler) => {
        const map = listenersRef.current;
        if (!map.has(eventName)) {
            map.set(eventName, new Set());
        }
        map.get(eventName)!.add(handler);
        return () => {
            map.get(eventName)?.delete(handler);
        };
    }, []);

    useEffect(() => {
        let ws: WebSocket | null = null;
        let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
        let disposed = false;

        const connect = () => {
            if (disposed) return;
            try {
                ws = new WebSocket(getWsEventsUrl());

                ws.onopen = () => {
                    if (!disposed) setIsConnected(true);
                };

                ws.onmessage = (msgEvent) => {
                    try {
                        const parsed = JSON.parse(msgEvent.data);
                        const eventName = parsed?.event as string;
                        const data = parsed?.data;
                        if (parsed?.timestamp) {
                            setLastEventTimestamp(parsed.timestamp);
                        }
                        if (eventName && listenersRef.current.has(eventName)) {
                            listenersRef.current.get(eventName)!.forEach((cb) => cb(data));
                        }
                    } catch {
                        // ignore malformed frame
                    }
                };

                ws.onclose = () => {
                    if (!disposed) {
                        setIsConnected(false);
                        reconnectTimer = setTimeout(connect, 2500);
                    }
                };

                ws.onerror = () => {
                    ws?.close();
                };
            } catch {
                if (!disposed) {
                    reconnectTimer = setTimeout(connect, 3000);
                }
            }
        };

        connect();

        return () => {
            disposed = true;
            if (reconnectTimer) clearTimeout(reconnectTimer);
            ws?.close();
        };
    }, []);

    return (
        <SocketContext.Provider value={{ isConnected, lastEventTimestamp, subscribe }}>
            {children}
        </SocketContext.Provider>
    );
}

export function useSocketContext(): SocketContextType {
    return useContext(SocketContext);
}
