package com.chronos.chronos.core;

import java.time.Duration;
import java.util.random.RandomGenerator;

public final class ExponentialBackoffPolicy implements RetryPolicy {
    private final Duration base, cap;
    private final RandomGenerator rng;

    public ExponentialBackoffPolicy(Duration base, Duration cap, RandomGenerator rng) {
        this.base = base; this.cap = cap; this.rng = rng;
    }

    @Override
    public Duration nextDelay(int attempts) {
        int shift = Math.min(Math.max(attempts - 1, 0), 20);
        long exp = Math.min(cap.toMillis(), base.toMillis() * (1L << shift));
        return Duration.ofMillis(rng.nextLong(exp + 1));   // full jitter
    }
}
