package com.efss.dungchung;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Cấu hình điểm cuối WebSocket (/ws/events) cho hệ thống EFSS.
 */
@Configuration
@EnableWebSocket
public class CauHinhWebSocket implements WebSocketConfigurer {
    private final BoXuLyWebSocketEfss boXuLyWebSocket;

    public CauHinhWebSocket(BoXuLyWebSocketEfss boXuLyWebSocket) {
        this.boXuLyWebSocket = boXuLyWebSocket;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry soDangKy) {
        soDangKy.addHandler(boXuLyWebSocket, "/ws/events").setAllowedOrigins("*");
    }
}
