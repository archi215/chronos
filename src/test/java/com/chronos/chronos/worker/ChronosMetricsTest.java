package com.chronos.chronos.worker;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ChronosMetricsTest {

    @Test
    void countersAndTimerRecord() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ChronosMetrics m = new ChronosMetrics(registry);

        m.claimed(5);
        m.succeeded();
        m.succeeded();
        m.failed();
        m.recordDuration(Duration.ofMillis(250));

        assertThat(registry.counter("chronos.jobs.claimed").count()).isEqualTo(5.0);
        assertThat(registry.counter("chronos.jobs.succeeded").count()).isEqualTo(2.0);
        assertThat(registry.counter("chronos.jobs.failed").count()).isEqualTo(1.0);
        assertThat(registry.timer("chronos.jobs.duration").count()).isEqualTo(1L);
    }
}