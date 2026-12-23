package com.chronos.chronos.worker;

import com.chronos.chronos.core.Job;
import com.chronos.chronos.core.RetryPolicy;
import com.chronos.chronos.persistence.JdbcJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

@Component
@ConditionalOnProperty(name = "chronos.worker.enabled", havingValue = "true", matchIfMissing = true)
public class WorkerLoop implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(WorkerLoop.class);

    private final JdbcJobRepository repo;
    private final HandlerRegistry registry;
    private final RetryPolicy retryPolicy;
    private final LeaseHeartbeat heartbeat;
    private final String queue;
    private final Duration lease;
    private final Semaphore slots;
    private final ExecutorService pool;
    private final String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

    private volatile boolean running;
    private Thread claimThread;

    public WorkerLoop(JdbcJobRepository repo, HandlerRegistry registry, RetryPolicy retryPolicy,
                      LeaseHeartbeat heartbeat,
                      @Value("${chronos.worker.queue}") String queue,
                      @Value("${chronos.worker.slots}") int slotCount,
                      @Value("${chronos.worker.lease-seconds}") int leaseSeconds) {
        this.repo = repo;
        this.registry = registry;
        this.retryPolicy = retryPolicy;
        this.heartbeat = heartbeat;
        this.queue = queue;
        this.lease = Duration.ofSeconds(leaseSeconds);
        this.slots = new Semaphore(slotCount);
        this.pool = Executors.newFixedThreadPool(slotCount);
    }

    @Override
    public void start() {
        running = true;
        claimThread = new Thread(this::loop, "chronos-claim");
        claimThread.start();
        log.info("{} started on queue '{}'", workerId, queue);
    }

    @Override
    public void stop() {
        running = false;
        try {
            claimThread.join(5_000);
            pool.shutdown();
            if (!pool.awaitTermination(30, TimeUnit.SECONDS)) pool.shutdownNow();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        log.info("{} stopped", workerId);
    }

    @Override
    public boolean isRunning() { return running; }

    private void loop() {
        long idleMs = 100;
        while (running) {
            int free = slots.availablePermits();
            if (free == 0) { sleep(50); continue; }

            List<Job> jobs;
            try {
                jobs = repo.claim(queue, workerId, free, lease);
            } catch (Exception e) {
                log.error("claim failed", e);
                sleep(1000);
                continue;
            }

            if (jobs.isEmpty()) {
                sleep(idleMs + ThreadLocalRandom.current().nextLong(idleMs)); // jittered idle backoff
                idleMs = Math.min(idleMs * 2, 2000);
                continue;
            }
            idleMs = 100;
            for (Job j : jobs) {
                slots.acquireUninterruptibly();
                pool.submit(() -> execute(j));
            }
        }
    }

    private void execute(Job j) {
        ScheduledFuture<?> hb = heartbeat.start(j, workerId);
        try {
            registry.get(j.queue()).handle(j);
            hb.cancel(false);
            if (!repo.ack(j.id(), workerId)) log.warn("lost lease for job {}, result discarded", j.id());
        } catch (Exception e) {
            hb.cancel(false);
            Duration delay = retryPolicy.nextDelay(j.attempts());
            repo.fail(j.id(), workerId, truncate(e.toString()), delay);
            log.warn("job {} failed (attempt {}), retry in {}", j.id(), j.attempts(), delay);
        } finally {
            hb.cancel(false);
            slots.release();
        }
    }

    private static String truncate(String s) { return s.length() > 2000 ? s.substring(0, 2000) : s; }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}