package com.efss.dungchung;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bộ xử lý kết nối Native WebSocket (/ws/events) để đẩy biến động tồn kho và đơn hàng theo thời gian thực.
 */
@Component
public class BoXuLyWebSocketEfss extends TextWebSocketHandler {
    private static final Logger nhatKy = LoggerFactory.getLogger(BoXuLyWebSocketEfss.class);
    private final Set<WebSocketSession> danhSachPhien = ConcurrentHashMap.newKeySet();
    private final ObjectMapper boChuyenDoiJson;

    public BoXuLyWebSocketEfss(ObjectMapper boChuyenDoiJson) {
        this.boChuyenDoiJson = boChuyenDoiJson;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession phien) {
        danhSachPhien.add(phien);
        nhatKy.debug("Máy khách WebSocket đã kết nối: {}", phien.getId());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession phien, CloseStatus trangThai) {
        danhSachPhien.remove(phien);
    }

    /** Phát thông điệp sự kiện tới toàn bộ trình duyệt đang mở kết nối WebSocket. */
    public void phatTinNhan(String tenSuKien, Map<String, Object> duLieu) {
        if (danhSachPhien.isEmpty()) return;
        try {
            String chuoiJson = boChuyenDoiJson.writeValueAsString(Map.of(
                    "event", tenSuKien,
                    "data", duLieu,
                    "timestamp", Instant.now().toString()
            ));
            TextMessage tinNhan = new TextMessage(chuoiJson);
            for (WebSocketSession phien : danhSachPhien) {
                if (phien.isOpen()) {
                    try {
                        synchronized (phien) {
                            phien.sendMessage(tinNhan);
                        }
                    } catch (Exception ngoaiLe) {
                        danhSachPhien.remove(phien);
                    }
                } else {
                    danhSachPhien.remove(phien);
                }
            }
        } catch (Exception ngoaiLe) {
            nhatKy.warn("Lỗi phát sự kiện WebSocket '{}': {}", tenSuKien, ngoaiLe.getMessage());
        }
    }

    public int laySoKetNoiHoatDong() {
        return danhSachPhien.size();
    }
}
