package com.efss.shared;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class AuditLogService {
    private final AuditLogRepository repository;
    private final ObjectMapper objectMapper;

    public AuditLogService(AuditLogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void record(Long userId, Long campaignId, String action, String resourceType, String resourceId,
                       Object oldData, Object newData, String note) {
        AuditLogEntity entity = new AuditLogEntity();
        entity.setUserId(userId);
        entity.setCampaignId(campaignId);
        entity.setAction(action);
        entity.setResourceType(resourceType);
        entity.setResourceId(resourceId);
        entity.setOldData(toJson(oldData));
        entity.setNewData(toJson(newData));
        entity.setNote(note);
        entity.setCreatedAt(Instant.now());
        repository.save(entity);
    }

    public List<AuditLogEntity> getRecent(int limit, String action) {
        var page = PageRequest.of(0, Math.min(Math.max(limit, 1), 200));
        if (action != null && !action.isBlank() && !"ALL".equalsIgnoreCase(action)) {
            return repository.findByActionOrderByCreatedAtDesc(action, page);
        }
        return repository.findByOrderByCreatedAtDesc(page);
    }

    private String toJson(Object value) {
        if (value == null) return null;
        if (value instanceof String s) return s;
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }
}
