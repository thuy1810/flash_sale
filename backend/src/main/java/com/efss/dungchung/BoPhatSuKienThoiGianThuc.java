package com.efss.dungchung;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bộ phát sự kiện thời gian thực qua WebSocket cho các biến động tồn kho, chiến dịch và đơn hàng.
 */
@Service
public class BoPhatSuKienThoiGianThuc {
    private final BoXuLyWebSocketEfss boXuLyWebSocket;

    public BoPhatSuKienThoiGianThuc(BoXuLyWebSocketEfss boXuLyWebSocket) {
        this.boXuLyWebSocket = boXuLyWebSocket;
    }

    public void phatCapNhatTonKho(Long maSanPham, Long maMucChienDich, int tonKhaDung, int dangGiu, int daBan) {
        Map<String, Object> duLieu = new LinkedHashMap<>();
        duLieu.put("productId", maSanPham);
        if (maMucChienDich != null) duLieu.put("campaignItemId", maMucChienDich);
        duLieu.put("availableStock", tonKhaDung);
        duLieu.put("reservedStock", dangGiu);
        duLieu.put("soldStock", daBan);
        duLieu.put("timestamp", Instant.now().toString());
        boXuLyWebSocket.phatTinNhan("stock_updated", duLieu);
    }

    public void phatSuKien(String tenSuKien, Map<String, Object> duLieu) {
        Map<String, Object> banSao = new LinkedHashMap<>(duLieu);
        banSao.putIfAbsent("timestamp", Instant.now().toString());
        boXuLyWebSocket.phatTinNhan(tenSuKien, banSao);
    }

    public int laySoMayKhachKetNoi() {
        return boXuLyWebSocket.laySoKetNoiHoatDong();
    }
}
