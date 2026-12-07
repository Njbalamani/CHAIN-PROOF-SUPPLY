package com.chainproof.security;

import com.chainproof.config.ChainProofProperties;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Sliding-window rate limiter. Uses an in-memory window by default and can be
 * configured to use Redis (shared across instances) via RATE_LIMIT_BACKEND=redis.
 * Falls back to the in-memory window if Redis is unavailable so the API never
 * fails open into an unhandled error.
 */
@Service
public class RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);

    private final ChainProofProperties props;
    private final StringRedisTemplate redisTemplate;
    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    public RateLimitService(ChainProofProperties props,
                            org.springframework.beans.factory.ObjectProvider<StringRedisTemplate> redisProvider) {
        this.props = props;
        this.redisTemplate = redisProvider.getIfAvailable();
    }

    public boolean tryAcquire(String key, int limitPerMinute) {
        if (!props.getRateLimit().isEnabled() || limitPerMinute <= 0) {
            return true;
        }
        boolean redis = "redis".equalsIgnoreCase(props.getRateLimit().getBackend())
                && redisTemplate != null;
        if (redis) {
            try {
                Long count = redisTemplate.opsForValue().increment("ratelimit:" + key);
                if (count != null && count == 1L) {
                    redisTemplate.expire("ratelimit:" + key, Duration.ofMinutes(1));
                }
                return count == null || count <= limitPerMinute;
            } catch (Exception ex) {
                log.debug("Redis rate limit unavailable, falling back to memory: {}", ex.getMessage());
            }
        }
        return tryAcquireInMemory(key, limitPerMinute);
    }

    private boolean tryAcquireInMemory(String key, int limitPerMinute) {
        long now = System.currentTimeMillis();
        long windowStart = now - 60_000L;
        Deque<Long> timestamps = windows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limitPerMinute) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }
}
