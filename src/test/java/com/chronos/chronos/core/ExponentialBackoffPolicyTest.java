package com.chronos.chronos.core;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.util.Random;
import static org.assertj.core.api.Assertions.assertThat;

class ExponentialBackoffPolicyTest {
    private final ExponentialBackoffPolicy p = new ExponentialBackoffPolicy(
            Duration.ofSeconds(1), Duration.ofSeconds(60), new Random(42));

    @Test void neverExceedsCap() {
        for (int a = 1; a <= 100; a++)
            assertThat(p.nextDelay(a)).isLessThanOrEqualTo(Duration.ofSeconds(60));
    }

    @Test void boundedByExponentialCeiling() {
        for (int i = 0; i < 200; i++)
            assertThat(p.nextDelay(3)).isLessThanOrEqualTo(Duration.ofSeconds(4)); // 1s * 2^2
    }
}
