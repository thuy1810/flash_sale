package com.efss.purchase;

import java.util.List;

public interface PurchaseFacade {
    long countAllRequests();
    long countByStatus(String status);
    List<PurchaseRequestDto> findRecentRequests(int limit);
}
