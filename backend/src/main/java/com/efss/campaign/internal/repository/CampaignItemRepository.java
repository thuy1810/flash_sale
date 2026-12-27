package com.efss.campaign.internal.repository;

import com.efss.campaign.internal.model.CampaignItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CampaignItemRepository extends JpaRepository<CampaignItemEntity, Long> {
    List<CampaignItemEntity> findByCampaignIdOrderByIdAsc(Long campaignId);
    List<CampaignItemEntity> findByCampaignIdInOrderByIdAsc(Collection<Long> campaignIds);
    Optional<CampaignItemEntity> findByCampaignIdAndProductId(Long campaignId, Long productId);
    List<CampaignItemEntity> findByProductId(Long productId);
    long countByCampaignId(Long campaignId);
}
