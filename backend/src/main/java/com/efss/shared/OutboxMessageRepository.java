package com.efss.shared;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OutboxMessageRepository extends JpaRepository<OutboxMessageEntity, Long> {
    List<OutboxMessageEntity> findByStatusInOrderByCreatedAtAsc(List<String> statuses, Pageable pageable);
    long countByStatus(String status);
}
