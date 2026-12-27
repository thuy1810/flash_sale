package com.efss.inventory.internal.repository;

import com.efss.inventory.internal.model.CampaignInventoryEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CampaignInventoryRepository extends JpaRepository<CampaignInventoryEntity, Long> {
    Optional<CampaignInventoryEntity> findByCampaignItemId(Long campaignItemId);
    List<CampaignInventoryEntity> findByCampaignItemIdIn(Collection<Long> campaignItemIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM CampaignInventoryEntity i WHERE i.campaignItemId = :campaignItemId")
    Optional<CampaignInventoryEntity> findByCampaignItemIdForUpdate(Long campaignItemId);
}
