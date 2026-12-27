package com.chronos.chronos.worker;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class ChronosMetrics {

    private final Counter claimed;
    private final Counter succeeded;
    private final Counter failed;
    private final Counter lostLease;
    private final Timer duration;

    public ChronosMetrics(MeterRegistry registry) {
        this.claimed = Counter.builder("chronos.jobs.claimed").description("Jobs claimed by this worker").register(registry);
        this.succeeded = Counter.builder("chronos.jobs.succeeded").description("Jobs that finished successfully").register(registry);
        this.failed = Counter.builder("chronos.jobs.failed").description("Job attempts that threw").register(registry);
        this.lostLease = Counter.builder("chronos.jobs.lost_lease").description("Results discarded because the lease was lost").register(registry);
        this.duration = Timer.builder("chronos.jobs.duration").description("Handler execution time").register(registry);
    }

    public void claimed(int n) { claimed.increment(n); }
    public void succeeded() { succeeded.increment(); }
    public void failed() { failed.increment(); }
    public void lostLease() { lostLease.increment(); }
    public void recordDuration(Duration d) { duration.record(d); }
}