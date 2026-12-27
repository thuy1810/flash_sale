package com.efss.shared;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Distributed Lock for Background Workers (prevents duplicate execution across backend replicas).
 * Uses Redis SET NX EX when enabled, with automatic local ReentrantLock fallback.
 */
@Service
public class DistributedLockService {
    private final StringRedisTemplate redisTemplate;
    private final boolean redisEnabled;
    private final Map<String, ReentrantLock> localLocks = new ConcurrentHashMap<>();

    public DistributedLockService(
            ObjectProvider<StringRedisTemplate> redisProvider,
            @Value("${efss.redis.enabled:false}") boolean redisEnabled
    ) {
        this.redisTemplate = redisProvider.getIfAvailable();
        this.redisEnabled = redisEnabled;
    }

    public boolean executeWithLock(String lockKey, Duration ttl, Runnable task) {
        if (redisEnabled && redisTemplate != null) {
            String token = UUID.randomUUID().toString();
            try {
                Boolean acquired = redisTemplate.opsForValue().setIfAbsent("lock:" + lockKey, token, ttl);
                if (Boolean.TRUE.equals(acquired)) {
                    try {
                        task.run();
                    } finally {
                        String current = redisTemplate.opsForValue().get("lock:" + lockKey);
                        if (token.equals(current)) {
                            redisTemplate.delete("lock:" + lockKey);
                        }
                    }
                    return true;
                }
                return false;
            } catch (Exception ignored) {
                // fallback to local lock
            }
        }

        ReentrantLock lock = localLocks.computeIfAbsent(lockKey, k -> new ReentrantLock());
        if (!lock.tryLock()) {
            return false;
        }
        try {
            task.run();
            return true;
        } finally {
            lock.unlock();
        }
    }
}
