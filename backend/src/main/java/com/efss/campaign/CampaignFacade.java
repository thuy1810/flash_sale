package com.efss.campaign;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CampaignFacade {
    List<CampaignDto> findAllCampaigns();
    Optional<CampaignDto> findCampaignById(Long id);
    Optional<CampaignItemView> findItemByCampaignItemId(Long campaignItemId);
    Optional<CampaignItemView> findActiveItemByProductId(Long productId);
    List<CampaignItemView> findAllActiveStorefrontItems();
    List<CampaignItemView> findItemsByCampaignId(Long campaignId);

    CampaignDto ensureSeedCampaign(String slug, String name, Instant startAt, Instant endAt, String status, Long createdBy);
    CampaignItemView ensureSeedCampaignItem(Long campaignId, Long productId, BigDecimal salePrice, int maxQtyPerUser, int allocatedQty, int initialSoldQty);
}
