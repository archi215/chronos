package com.chronos.chronos.api;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTest {

    static GenericContainer<?> redis = new GenericContainer<>("redis:7").withExposedPorts(6379);
    static LettuceConnectionFactory factory;
    static StringRedisTemplate template;

    @BeforeAll
    static void start() {
        redis.start();
        factory = new LettuceConnectionFactory(redis.getHost(), redis.getMappedPort(6379));
        factory.afterPropertiesSet();
        template = new StringRedisTemplate(factory);
        template.afterPropertiesSet();
    }

    @AfterAll
    static void stop() {
        factory.destroy();
        redis.stop();
    }

    private RateLimiter limiterAt(String isoInstant) {
        return new RateLimiter(template, Clock.fixed(Instant.parse(isoInstant), ZoneOffset.UTC));
    }

    @Test
    void allowsUpToTheLimitThenRejects() {
        RateLimiter limiter = limiterAt("2026-01-01T10:00:10Z");
        for (int i = 1; i <= 5; i++) {
            assertThat(limiter.check("key-a", 5).allowed()).as("request %d", i).isTrue();
        }
        RateLimiter.Decision sixth = limiter.check("key-a", 5);
        assertThat(sixth.allowed()).isFalse();
        assertThat(sixth.remaining()).isZero();
        assertThat(sixth.retryAfterSeconds()).isEqualTo(50);
    }

    @Test
    void keysAreLimitedIndependently() {
        RateLimiter limiter = limiterAt("2026-01-01T10:05:00Z");
        for (int i = 0; i < 3; i++) limiter.check("key-b", 3);
        assertThat(limiter.check("key-b", 3).allowed()).isFalse();
        assertThat(limiter.check("key-c", 3).allowed()).isTrue();
    }

    @Test
    void theNextMinuteStartsAFreshWindow() {
        RateLimiter first = limiterAt("2026-01-01T11:00:30Z");
        for (int i = 0; i < 2; i++) first.check("key-d", 2);
        assertThat(first.check("key-d", 2).allowed()).isFalse();

        RateLimiter nextMinute = limiterAt("2026-01-01T11:01:00Z");
        assertThat(nextMinute.check("key-d", 2).allowed()).isTrue();
    }
}