package com.chronos.chronos.api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.List;

@Component
public class RateLimiter {
    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);

    public record Decision(boolean allowed, int limit, int remaining, long retryAfterSeconds) {}

    // INCR and EXPIRE run as one atomic step inside Redis, so instances cannot race.
    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>("""
            local c = redis.call('INCR', KEYS[1])
            if c == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end
            return c
            """, Long.class);

    private final StringRedisTemplate redis;
    private final Clock clock;

    @Autowired
    public RateLimiter(StringRedisTemplate redis) {
        this(redis, Clock.systemUTC());
    }

    public RateLimiter(StringRedisTemplate redis, Clock clock) {
        this.redis = redis;
        this.clock = clock;
    }

    public Decision check(String keyId, int limitPerMin) {
        long now = clock.instant().getEpochSecond();
        String key = "rl:" + keyId + ":" + (now / 60);
        long retryAfter = 60 - (now % 60);

        Long count;
        try {
            count = redis.execute(SCRIPT, List.of(key), "120");
        } catch (Exception e) {
            // Fail open: a Redis outage should not take the whole API down.
            log.warn("rate limiter unavailable, allowing request", e);
            return new Decision(true, limitPerMin, limitPerMin, 0);
        }
        long c = count == null ? 0 : count;
        boolean allowed = c <= limitPerMin;
        int remaining = (int) Math.max(0, limitPerMin - c);
        return new Decision(allowed, limitPerMin, remaining, allowed ? 0 : retryAfter);
    }
}