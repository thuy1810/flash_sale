package com.efss.shared;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class RealtimeEventPublisher {
    private final EfssWebSocketHandler webSocketHandler;

    public RealtimeEventPublisher(EfssWebSocketHandler webSocketHandler) {
        this.webSocketHandler = webSocketHandler;
    }

    public void emitStockUpdate(Long productId, Long campaignItemId, int availableStock, int reservedStock, int soldStock) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("productId", productId);
        if (campaignItemId != null) payload.put("campaignItemId", campaignItemId);
        payload.put("availableStock", availableStock);
        payload.put("reservedStock", reservedStock);
        payload.put("soldStock", soldStock);
        payload.put("timestamp", Instant.now().toString());
        webSocketHandler.broadcast("stock_updated", payload);
    }

    public void emitEvent(String eventName, Map<String, Object> payload) {
        Map<String, Object> copy = new LinkedHashMap<>(payload);
        copy.putIfAbsent("timestamp", Instant.now().toString());
        webSocketHandler.broadcast(eventName, copy);
    }

    public int getConnectedClients() {
        return webSocketHandler.getActiveSessionCount();
    }
}
