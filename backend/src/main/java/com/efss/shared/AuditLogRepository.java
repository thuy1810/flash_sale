package com.efss.shared;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, Long> {
    List<AuditLogEntity> findByOrderByCreatedAtDesc(Pageable pageable);
    List<AuditLogEntity> findByActionOrderByCreatedAtDesc(String action, Pageable pageable);
}
