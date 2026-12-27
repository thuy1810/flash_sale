package com.efss.shared;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Sliding-window Rate Limiting (NFR-08, QAS-03):
 * <= 5 req/s/user and <= 20 req/s/IP.
 * Uses Redis when enabled & healthy, otherwise falls back cleanly to In-Memory sliding window.
 */
@Service
public class RateLimitService {
    private final StringRedisTemplate redisTemplate;
    private final boolean redisEnabled;
    private final int maxPerSecondUser;
    private final int maxPerSecondIp;
    private final boolean enabled;
    private final Map<String, Deque<Long>> localWindows = new ConcurrentHashMap<>();
    private final AtomicLong blockedCount = new AtomicLong(0);
    private final Counter blockedCounter;

    public RateLimitService(
            ObjectProvider<StringRedisTemplate> redisProvider,
            MeterRegistry meterRegistry,
            @Value("${efss.redis.enabled:false}") boolean redisEnabled,
            @Value("${efss.rate-limit.enabled:true}") boolean enabled,
            @Value("${efss.rate-limit.max-per-second-user:5}") int maxPerSecondUser,
            @Value("${efss.rate-limit.max-per-second-ip:20}") int maxPerSecondIp
    ) {
        this.redisTemplate = redisProvider.getIfAvailable();
        this.redisEnabled = redisEnabled;
        this.enabled = enabled;
        this.maxPerSecondUser = maxPerSecondUser;
        this.maxPerSecondIp = maxPerSecondIp;
        this.blockedCounter = Counter.builder("efss.ratelimit.blocked").register(meterRegistry);
    }

    public boolean isAllowedForIp(String ip) {
        if (!enabled) return true;
        boolean ok = checkLimit("rl:ip:" + ip, maxPerSecondIp);
        if (!ok) recordBlocked();
        return ok;
    }

    public boolean isAllowedForUser(Long userId) {
        if (!enabled || userId == null) return true;
        boolean ok = checkLimit("rl:user:" + userId, maxPerSecondUser);
        if (!ok) recordBlocked();
        return ok;
    }

    public long getBlockedCount() {
        return blockedCount.get();
    }

    public void resetLocalForTests() {
        localWindows.clear();
    }

    private void recordBlocked() {
        blockedCount.incrementAndGet();
        blockedCounter.increment();
    }

    private boolean checkLimit(String key, int limit) {
        if (redisEnabled && redisTemplate != null) {
            try {
                long bucket = System.currentTimeMillis() / 1000L;
                String redisKey = key + ":" + bucket;
                Long count = redisTemplate.opsForValue().increment(redisKey);
                if (count != null && count == 1L) {
                    redisTemplate.expire(redisKey, Duration.ofSeconds(2));
                }
                return count == null || count <= limit;
            } catch (Exception ignored) {
                // fallback to local
            }
        }
        long now = System.currentTimeMillis();
        Deque<Long> window = localWindows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() >= 1000L) {
                window.pollFirst();
            }
            if (window.size() >= limit) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }
}
