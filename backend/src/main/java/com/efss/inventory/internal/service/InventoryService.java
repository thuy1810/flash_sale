package com.efss.inventory.internal.service;

import com.efss.inventory.InventoryDto;
import com.efss.inventory.InventoryFacade;
import com.efss.inventory.InventoryHoldDto;
import com.efss.inventory.internal.model.CampaignInventoryEntity;
import com.efss.inventory.internal.model.InventoryHoldEntity;
import com.efss.inventory.internal.repository.CampaignInventoryRepository;
import com.efss.inventory.internal.repository.InventoryHoldRepository;
import com.efss.shared.AuditLogService;
import com.efss.shared.CacheService;
import com.efss.shared.EfssException;
import com.efss.shared.OutboxService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class InventoryService implements InventoryFacade {
    private final CampaignInventoryRepository inventoryRepository;
    private final InventoryHoldRepository holdRepository;
    private final AuditLogService auditLogService;
    private final OutboxService outboxService;
    private final CacheService cacheService;

    public InventoryService(
            CampaignInventoryRepository inventoryRepository,
            InventoryHoldRepository holdRepository,
            AuditLogService auditLogService,
            OutboxService outboxService,
            CacheService cacheService
    ) {
        this.inventoryRepository = inventoryRepository;
        this.holdRepository = holdRepository;
        this.auditLogService = auditLogService;
        this.outboxService = outboxService;
        this.cacheService = cacheService;
    }

    @Override
    @Transactional
    public InventoryDto initInventory(Long campaignItemId, int allocatedQty, int initialSoldQty) {
        if (allocatedQty < 0 || initialSoldQty < 0 || initialSoldQty > allocatedQty) {
            throw EfssException.badRequest("Số lượng phân bổ tồn kho không hợp lệ");
        }
        return inventoryRepository.findByCampaignItemId(campaignItemId)
                .map(this::toDto)
                .orElseGet(() -> {
                    CampaignInventoryEntity inv = new CampaignInventoryEntity();
                    inv.setCampaignItemId(campaignItemId);
                    inv.setAllocatedQty(allocatedQty);
                    inv.setRemainingQty(allocatedQty - initialSoldQty);
                    inv.setHeldQty(0);
                    inv.setSoldQty(initialSoldQty);
                    inv.setUpdatedAt(Instant.now());
                    return toDto(inventoryRepository.save(inv));
                });
    }

    @Override
    @Transactional
    public InventoryDto adjustAllocation(Long actorId, Long campaignId, Long campaignItemId, Long productId, int newAllocatedQty) {
        CampaignInventoryEntity inv = inventoryRepository.findByCampaignItemIdForUpdate(campaignItemId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy tồn kho cho mặt hàng chiến dịch #" + campaignItemId));

        // BR-03: newAllocated >= held + sold
        int committed = inv.getHeldQty() + inv.getSoldQty();
        if (newAllocatedQty < committed) {
            throw EfssException.badRequest("BR_03_VIOLATION",
                    "Số lượng phân bổ mới (" + newAllocatedQty + ") không được nhỏ hơn tổng số đang giữ + đã bán (" + committed + ")");
        }

        Map<String, Object> oldData = Map.of("allocatedQty", inv.getAllocatedQty(), "remainingQty", inv.getRemainingQty());
        inv.setAllocatedQty(newAllocatedQty);
        inv.setRemainingQty(newAllocatedQty - committed);
        inv.setUpdatedAt(Instant.now());
        CampaignInventoryEntity saved = inventoryRepository.save(inv);

        auditLogService.record(actorId, campaignId, "ADMIN_ADJUST_ALLOCATION", "CampaignInventory", String.valueOf(saved.getId()),
                oldData, Map.of("allocatedQty", saved.getAllocatedQty(), "remainingQty", saved.getRemainingQty()),
                "Điều chỉnh phân bổ tồn kho chiến dịch sang " + newAllocatedQty);

        outboxService.enqueue("Inventory", String.valueOf(saved.getId()), "stock_updated", Map.of(
                "productId", productId,
                "campaignItemId", campaignItemId,
                "availableStock", saved.getRemainingQty(),
                "reservedStock", saved.getHeldQty(),
                "soldStock", saved.getSoldQty()
        ));
        cacheService.evictAfterCommit("products:", "campaigns:");
        return toDto(saved);
    }

    @Override
    @Transactional
    public InventoryDto restock(Long actorId, Long campaignId, Long campaignItemId, Long productId, int addAmount) {
        if (addAmount <= 0) {
            throw EfssException.badRequest("Số lượng nhập thêm phải lớn hơn 0");
        }
        CampaignInventoryEntity inv = inventoryRepository.findByCampaignItemIdForUpdate(campaignItemId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy tồn kho cho mặt hàng chiến dịch #" + campaignItemId));

        Map<String, Object> oldData = Map.of("allocatedQty", inv.getAllocatedQty(), "remainingQty", inv.getRemainingQty());
        inv.setAllocatedQty(inv.getAllocatedQty() + addAmount);
        inv.setRemainingQty(inv.getRemainingQty() + addAmount);
        inv.setUpdatedAt(Instant.now());
        CampaignInventoryEntity saved = inventoryRepository.save(inv);

        auditLogService.record(actorId, campaignId, "ADMIN_RESTOCK", "CampaignInventory", String.valueOf(saved.getId()),
                oldData, Map.of("allocatedQty", saved.getAllocatedQty(), "remainingQty", saved.getRemainingQty()),
                "Nhập thêm +" + addAmount + " suất tồn kho Flash Sale (FOR UPDATE)");

        outboxService.enqueue("Inventory", String.valueOf(saved.getId()), "stock_updated", Map.of(
                "productId", productId,
                "campaignItemId", campaignItemId,
                "availableStock", saved.getRemainingQty(),
                "reservedStock", saved.getHeldQty(),
                "soldStock", saved.getSoldQty()
        ));
        cacheService.evictAfterCommit("products:", "campaigns:");
        return toDto(saved);
    }

    /**
     * Core anti-oversell atomic reservation (BR-03, BR-05, NFR-18):
     * Must be invoked inside a transaction; caller must sort items by campaignItemId ASC to avoid deadlocks.
     */
    @Override
    @Transactional
    public InventoryHoldDto reserveAtomic(
            Long userId,
            Long purchaseRequestId,
            Long campaignItemId,
            Long productId,
            String productName,
            int quantity,
            int maxQtyPerUser,
            Instant expiresAt
    ) {
        if (quantity <= 0) {
            throw EfssException.badRequest("Số lượng mua phải lớn hơn 0");
        }

        // 1. Pessimistic Write Lock (SELECT ... FOR UPDATE)
        CampaignInventoryEntity inv = inventoryRepository.findByCampaignItemIdForUpdate(campaignItemId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy tồn kho cho sản phẩm chiến dịch #" + campaignItemId));

        // 2. BR-05: Per-account purchase limit (held + sold + requested <= maxQtyPerUser)
        int alreadyClaimed = holdRepository.sumClaimedQuantityByUserAndItem(userId, campaignItemId);
        if (alreadyClaimed + quantity > maxQtyPerUser) {
            throw EfssException.badRequest("PURCHASE_LIMIT_EXCEEDED",
                    "Vượt giới hạn mua của sản phẩm '" + productName + "': tối đa " + maxQtyPerUser
                            + " suất/tài khoản (bạn đã giữ/mua " + alreadyClaimed + " suất).");
        }

        // 3. BR-03 & NFR-18: Anti-oversell check
        if (inv.getRemainingQty() < quantity) {
            throw EfssException.badRequest("OUT_OF_STOCK",
                    "Hết hàng hoặc không đủ tồn kho! '" + productName + "' chỉ còn "
                            + inv.getRemainingQty() + " suất, bạn yêu cầu " + quantity + ".");
        }

        // 4. Atomic stock update preserving remaining + held + sold = allocated
        inv.setRemainingQty(inv.getRemainingQty() - quantity);
        inv.setHeldQty(inv.getHeldQty() + quantity);
        inv.setUpdatedAt(Instant.now());
        CampaignInventoryEntity savedInv = inventoryRepository.save(inv);

        // 5. Create Inventory Hold (TTL 10 minutes)
        InventoryHoldEntity hold = new InventoryHoldEntity();
        hold.setCampaignItemId(campaignItemId);
        hold.setUserId(userId);
        hold.setPurchaseRequestId(purchaseRequestId);
        hold.setQuantity(quantity);
        hold.setStatus("ACTIVE");
        hold.setExpiresAt(expiresAt);
        hold.setCreatedAt(Instant.now());
        InventoryHoldEntity savedHold = holdRepository.save(hold);

        // 6. Enqueue Transactional Outbox event + immediate afterCommit read-cache invalidation
        outboxService.enqueue("Inventory", String.valueOf(savedInv.getId()), "stock_updated", Map.of(
                "productId", productId,
                "campaignItemId", campaignItemId,
                "availableStock", savedInv.getRemainingQty(),
                "reservedStock", savedInv.getHeldQty(),
                "soldStock", savedInv.getSoldQty()
        ));
        cacheService.evictAfterCommit("products:", "campaigns:");

        return toHoldDto(savedHold);
    }

    @Override
    @Transactional
    public void attachOrderToHolds(Long purchaseRequestId, Long orderId) {
        List<InventoryHoldEntity> holds = holdRepository.findByPurchaseRequestIdForUpdate(purchaseRequestId);
        for (InventoryHoldEntity hold : holds) {
            hold.setOrderId(orderId);
            holdRepository.save(hold);
        }
    }

    @Override
    @Transactional
    public List<InventoryDto> confirmHoldsForOrder(Long orderId) {
        List<InventoryHoldEntity> holds = holdRepository.findByOrderIdForUpdate(orderId);
        List<InventoryDto> updated = new ArrayList<>();
        for (InventoryHoldEntity hold : holds) {
            if (!"ACTIVE".equals(hold.getStatus())) {
                continue;
            }
            CampaignInventoryEntity inv = inventoryRepository.findByCampaignItemIdForUpdate(hold.getCampaignItemId())
                    .orElseThrow(() -> EfssException.notFound("Không tìm thấy tồn kho chiến dịch #" + hold.getCampaignItemId()));
            int qty = Math.min(inv.getHeldQty(), hold.getQuantity());
            inv.setHeldQty(inv.getHeldQty() - qty);
            inv.setSoldQty(inv.getSoldQty() + qty);
            inv.setUpdatedAt(Instant.now());
            CampaignInventoryEntity saved = inventoryRepository.save(inv);
            hold.setStatus("CONFIRMED");
            holdRepository.save(hold);
            updated.add(toDto(saved));
        }
        if (!updated.isEmpty()) {
            cacheService.evictAfterCommit("products:", "campaigns:");
        }
        return updated;
    }

    @Override
    @Transactional
    public List<InventoryDto> releaseHoldsForOrder(Long orderId, String targetStatus) {
        List<InventoryHoldEntity> holds = holdRepository.findByOrderIdForUpdate(orderId);
        return releaseHoldsInternal(holds, targetStatus);
    }

    @Override
    @Transactional
    public List<InventoryDto> releaseHoldsForPurchaseRequest(Long purchaseRequestId, String targetStatus) {
        List<InventoryHoldEntity> holds = holdRepository.findByPurchaseRequestIdForUpdate(purchaseRequestId);
        return releaseHoldsInternal(holds, targetStatus);
    }

    private List<InventoryDto> releaseHoldsInternal(List<InventoryHoldEntity> holds, String targetStatus) {
        List<InventoryDto> updated = new ArrayList<>();
        Instant now = Instant.now();
        for (InventoryHoldEntity hold : holds) {
            // Single-transition guard (R-03, BR-08): only ACTIVE holds can ever be released!
            if (!"ACTIVE".equals(hold.getStatus())) {
                continue;
            }
            CampaignInventoryEntity inv = inventoryRepository.findByCampaignItemIdForUpdate(hold.getCampaignItemId())
                    .orElse(null);
            if (inv != null) {
                int releaseQty = Math.min(inv.getHeldQty(), hold.getQuantity());
                inv.setHeldQty(inv.getHeldQty() - releaseQty);
                inv.setRemainingQty(inv.getRemainingQty() + releaseQty);
                inv.setUpdatedAt(now);
                updated.add(toDto(inventoryRepository.save(inv)));
            }
            hold.setStatus(targetStatus);
            hold.setReleasedAt(now);
            holdRepository.save(hold);
        }
        if (!updated.isEmpty()) {
            cacheService.evictAfterCommit("products:", "campaigns:");
        }
        return updated;
    }

    @Override
    public Optional<InventoryDto> findByCampaignItemId(Long campaignItemId) {
        return inventoryRepository.findByCampaignItemId(campaignItemId).map(this::toDto);
    }

    @Override
    public Map<Long, InventoryDto> findByCampaignItemIdsAsMap(Collection<Long> campaignItemIds) {
        if (campaignItemIds == null || campaignItemIds.isEmpty()) return Map.of();
        return inventoryRepository.findByCampaignItemIdIn(campaignItemIds).stream()
                .map(this::toDto)
                .collect(Collectors.toMap(InventoryDto::campaignItemId, Function.identity()));
    }

    @Override
    public List<InventoryDto> findAllInventories() {
        return inventoryRepository.findAll().stream().map(this::toDto).toList();
    }

    @Override
    public List<InventoryHoldDto> findHoldsByOrderId(Long orderId) {
        return holdRepository.findByOrderIdOrderByCampaignItemIdAsc(orderId).stream().map(this::toHoldDto).toList();
    }

    @Override
    public List<InventoryHoldDto> findHoldsByPurchaseRequestId(Long purchaseRequestId) {
        return holdRepository.findByPurchaseRequestIdOrderByCampaignItemIdAsc(purchaseRequestId).stream().map(this::toHoldDto).toList();
    }

    @Override
    public List<InventoryHoldDto> findHoldsByUserId(Long userId) {
        return holdRepository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toHoldDto).toList();
    }

    @Override
    public List<InventoryHoldDto> findAllHolds(String status) {
        List<InventoryHoldEntity> list = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status))
                ? holdRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase())
                : holdRepository.findAllByOrderByCreatedAtDesc();
        return list.stream().map(this::toHoldDto).toList();
    }

    @Override
    public List<InventoryHoldDto> findExpiredActiveHolds(Instant now) {
        return holdRepository.findExpiredActive(now).stream().map(this::toHoldDto).toList();
    }

    @Override
    public int getUserClaimedQty(Long userId, Long campaignItemId) {
        return holdRepository.sumClaimedQuantityByUserAndItem(userId, campaignItemId);
    }

    private InventoryDto toDto(CampaignInventoryEntity e) {
        return new InventoryDto(
                e.getId(), e.getCampaignItemId(), e.getAllocatedQty(),
                e.getRemainingQty(), e.getHeldQty(), e.getSoldQty(), e.getVersion(), e.getUpdatedAt()
        );
    }

    private InventoryHoldDto toHoldDto(InventoryHoldEntity h) {
        return new InventoryHoldDto(
                h.getId(), h.getCampaignItemId(), h.getUserId(), h.getPurchaseRequestId(),
                h.getOrderId(), h.getQuantity(), h.getStatus(), h.getExpiresAt(), h.getReleasedAt(), h.getCreatedAt()
        );
    }
}
