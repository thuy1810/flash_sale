package com.efss.purchase.internal.repository;

import com.efss.purchase.internal.model.CartItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItemEntity, Long> {
    List<CartItemEntity> findByCartIdOrderByIdAsc(Long cartId);
    Optional<CartItemEntity> findByCartIdAndCampaignItemId(Long cartId, Long campaignItemId);
    void deleteByCartId(Long cartId);
}
