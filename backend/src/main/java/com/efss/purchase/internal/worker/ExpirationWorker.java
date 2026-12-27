package com.efss.purchase.internal.worker;

import com.efss.order.OrderDto;
import com.efss.order.OrderFacade;
import com.efss.purchase.internal.service.PurchaseService;
import com.efss.shared.DistributedLockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Background Worker (BR-08, NFR-21, R-03):
 * Runs every 10 seconds under Distributed Lock so expired 10-min holds are released in <= 30s
 * with zero duplicate execution across backend replicas.
 */
@Component
public class ExpirationWorker {
    private static final Logger log = LoggerFactory.getLogger(ExpirationWorker.class);

    private final OrderFacade orderFacade;
    private final PurchaseService purchaseService;
    private final DistributedLockService lockService;

    public ExpirationWorker(OrderFacade orderFacade, PurchaseService purchaseService, DistributedLockService lockService) {
        this.orderFacade = orderFacade;
        this.purchaseService = purchaseService;
        this.lockService = lockService;
    }

    @Scheduled(fixedDelayString = "${efss.reservation.expiration-poll-ms:10000}")
    public void sweepExpiredOrders() {
        sweepExpiredOrdersNow();
    }

    public int sweepExpiredOrdersNow() {
        final int[] swept = {0};
        lockService.executeWithLock("worker:order-expiration", Duration.ofSeconds(15), () -> {
            List<OrderDto> expired = orderFacade.findExpiredPendingOrders(Instant.now());
            if (expired.isEmpty()) return;
            log.info("ExpirationWorker found {} overdue PENDING_PAYMENT orders", expired.size());
            for (OrderDto order : expired) {
                try {
                    if (purchaseService.expireOrderAtomically(order.id())) {
                        swept[0]++;
                    }
                } catch (Exception ex) {
                    log.error("Failed to expire Order #{}: {}", order.id(), ex.getMessage());
                }
            }
        });
        return swept[0];
    }
}
