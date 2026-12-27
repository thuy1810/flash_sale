package com.efss.campaign.internal.repository;

import com.efss.campaign.internal.model.FlashSaleCampaignEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface FlashSaleCampaignRepository extends JpaRepository<FlashSaleCampaignEntity, Long> {
    Optional<FlashSaleCampaignEntity> findBySlug(String slug);
    List<FlashSaleCampaignEntity> findAllByOrderByStartAtDesc();
    List<FlashSaleCampaignEntity> findByStatusOrderByStartAtAsc(String status);
    List<FlashSaleCampaignEntity> findByStatusAndStartAtLessThanEqual(String status, Instant now);
    List<FlashSaleCampaignEntity> findByStatusAndEndAtLessThanEqual(String status, Instant now);
}
