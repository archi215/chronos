package com.chronos.chronos.worker;

import com.chronos.chronos.core.Job;
import com.chronos.chronos.persistence.JdbcJobRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "chronos.worker.enabled", havingValue = "true", matchIfMissing = true)
public class LeaseHeartbeat {
    private static final Logger log = LoggerFactory.getLogger(LeaseHeartbeat.class);

    private final JdbcJobRepository repo;
    private final Duration lease;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "chronos-heartbeat");
        t.setDaemon(true);
        return t;
    });

    @Autowired
    public LeaseHeartbeat(JdbcJobRepository repo,
                          @Value("${chronos.worker.lease-seconds}") int leaseSeconds) {
        this(repo, Duration.ofSeconds(leaseSeconds));
    }

    public LeaseHeartbeat(JdbcJobRepository repo, Duration lease) {
        this.repo = repo;
        this.lease = lease;
    }

    /** Starts extending the job's lease. Cancel the returned future when the job finishes. */
    public ScheduledFuture<?> start(Job job, String workerId) {
        long periodMs = Math.max(lease.toMillis() / 3, 100);
        return scheduler.scheduleAtFixedRate(() -> {
            boolean extended;
            try {
                extended = repo.extendLease(job.id(), workerId, lease);
            } catch (Exception e) {
                log.warn("heartbeat for job {} failed, will retry", job.id(), e);
                return;
            }
            if (!extended) {
                log.warn("lost lease for job {}, stopping heartbeat", job.id());
                throw new IllegalStateException("lease lost for " + job.id());
            }
        }, periodMs, periodMs, TimeUnit.MILLISECONDS);
    }

    @PreDestroy
    public void shutdown() { scheduler.shutdownNow(); }
}