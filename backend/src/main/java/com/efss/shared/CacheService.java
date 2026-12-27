package com.efss.shared;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Cache-Aside Service (Redis 7 with automatic In-Memory TTL fallback) - QAS-01 / NFR-01.
 * Includes single-flight anti-stampede locking and transactional afterCommit eviction.
 */
@Service
public class CacheService {
    private static final Logger log = LoggerFactory.getLogger(CacheService.class);

    private record LocalEntry(String json, long expiresAtMs) {}
    public record CacheResult<T>(T value, boolean hit) {}

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final boolean redisEnabled;
    private final long defaultTtlSeconds;
    private final Map<String, LocalEntry> localCache = new ConcurrentHashMap<>();
    private final Map<String, Object> keyLocks = new ConcurrentHashMap<>();
    private final AtomicLong hitCount = new AtomicLong(0);
    private final AtomicLong missCount = new AtomicLong(0);
    private final Counter hitCounter;
    private final Counter missCounter;

    public CacheService(
            ObjectProvider<StringRedisTemplate> redisProvider,
            ObjectMapper objectMapper,
            MeterRegistry meterRegistry,
            @Value("${efss.redis.enabled:false}") boolean redisEnabled,
            @Value("${efss.redis.cache-ttl-seconds:30}") long defaultTtlSeconds
    ) {
        this.redisTemplate = redisProvider.getIfAvailable();
        this.objectMapper = objectMapper;
        this.redisEnabled = redisEnabled;
        this.defaultTtlSeconds = defaultTtlSeconds;
        this.hitCounter = Counter.builder("efss.cache.hits").register(meterRegistry);
        this.missCounter = Counter.builder("efss.cache.misses").register(meterRegistry);
    }

    public <T> Optional<T> get(String key, TypeReference<T> typeRef) {
        String raw = getRaw(key);
        if (raw == null) {
            missCount.incrementAndGet();
            missCounter.increment();
            return Optional.empty();
        }
        try {
            T parsed = objectMapper.readValue(raw, typeRef);
            hitCount.incrementAndGet();
            hitCounter.increment();
            return Optional.of(parsed);
        } catch (Exception e) {
            log.warn("Cache deserialization failed for key '{}': {}", key, e.getMessage());
            evict(key);
            missCount.incrementAndGet();
            missCounter.increment();
            return Optional.empty();
        }
    }

    /**
     * Single-flight Cache-Aside loader to prevent cache stampede under concurrent Flash Sale bursts.
     */
    public <T> CacheResult<T> getOrLoad(String key, TypeReference<T> typeRef, Supplier<T> loader) {
        Optional<T> fastHit = tryRead(key, typeRef);
        if (fastHit.isPresent()) {
            hitCount.incrementAndGet();
            hitCounter.increment();
            return new CacheResult<>(fastHit.get(), true);
        }
        Object lock = keyLocks.computeIfAbsent(key, k -> new Object());
        synchronized (lock) {
            Optional<T> secondCheck = tryRead(key, typeRef);
            if (secondCheck.isPresent()) {
                hitCount.incrementAndGet();
                hitCounter.increment();
                return new CacheResult<>(secondCheck.get(), true);
            }
            missCount.incrementAndGet();
            missCounter.increment();
            T loaded = loader.get();
            put(key, loaded);
            return new CacheResult<>(loaded, false);
        }
    }

    public void put(String key, Object value) {
        put(key, value, defaultTtlSeconds);
    }

    public void put(String key, Object value, long ttlSeconds) {
        try {
            String json = objectMapper.writeValueAsString(value);
            if (redisEnabled && redisTemplate != null) {
                try {
                    redisTemplate.opsForValue().set(key, json, Duration.ofSeconds(ttlSeconds));
                    return;
                } catch (Exception ignored) {
                }
            }
            localCache.put(key, new LocalEntry(json, System.currentTimeMillis() + ttlSeconds * 1000L));
        } catch (Exception e) {
            log.warn("Cache serialization failed for key '{}': {}", key, e.getMessage());
        }
    }

    /**
     * Evicts prefixes immediately after the active DB transaction commits (or immediately if no tx is active).
     * Guarantees read-after-write freshness without stale cache re-population.
     */
    public void evictAfterCommit(String... prefixes) {
        if (prefixes == null || prefixes.length == 0) return;
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    for (String p : prefixes) {
                        evictByPrefix(p);
                    }
                }
            });
        } else {
            for (String p : prefixes) {
                evictByPrefix(p);
            }
        }
    }

    private <T> Optional<T> tryRead(String key, TypeReference<T> typeRef) {
        String raw = getRaw(key);
        if (raw == null) return Optional.empty();
        try {
            return Optional.of(objectMapper.readValue(raw, typeRef));
        } catch (Exception e) {
            log.warn("Cache deserialization failed for key '{}': {}", key, e.getMessage());
            evict(key);
            return Optional.empty();
        }
    }

    public void evict(String key) {
        localCache.remove(key);
        if (redisEnabled && redisTemplate != null) {
            try {
                redisTemplate.delete(key);
            } catch (Exception ignored) {
            }
        }
    }

    public void evictByPrefix(String prefix) {
        localCache.keySet().removeIf(k -> k.startsWith(prefix));
        if (redisEnabled && redisTemplate != null) {
            try {
                var keys = redisTemplate.keys(prefix + "*");
                if (keys != null && !keys.isEmpty()) {
                    redisTemplate.delete(keys);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public boolean isRedisHealthy() {
        if (!redisEnabled || redisTemplate == null) return false;
        try {
            String pong = redisTemplate.getConnectionFactory().getConnection().ping();
            return "PONG".equalsIgnoreCase(pong);
        } catch (Exception e) {
            return false;
        }
    }

    public Map<String, Object> getStats() {
        long hits = hitCount.get();
        long misses = missCount.get();
        long total = hits + misses;
        double hitRate = total == 0 ? 100.0 : Math.round((hits * 10000.0) / total) / 100.0;
        return Map.of(
                "backend", isRedisHealthy() ? "REDIS_7" : "IN_MEMORY_FALLBACK",
                "redisEnabled", redisEnabled,
                "redisHealthy", isRedisHealthy(),
                "hits", hits,
                "misses", misses,
                "hitRatePercent", hitRate
        );
    }

    private String getRaw(String key) {
        if (redisEnabled && redisTemplate != null) {
            try {
                return redisTemplate.opsForValue().get(key);
            } catch (Exception ignored) {
            }
        }
        LocalEntry entry = localCache.get(key);
        if (entry == null) return null;
        if (System.currentTimeMillis() > entry.expiresAtMs()) {
            localCache.remove(key);
            return null;
        }
        return entry.json();
    }
}
