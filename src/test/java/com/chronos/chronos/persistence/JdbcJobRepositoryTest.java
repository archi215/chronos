package com.chronos.chronos.persistence;

import com.chronos.chronos.AbstractPostgresTest;
import com.chronos.chronos.core.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class JdbcJobRepositoryTest extends AbstractPostgresTest {

    @Autowired JdbcJobRepository repo;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach void clean() { jdbc.execute("TRUNCATE jobs"); }

    private JobSubmission sub(String idem) {
        return new JobSubmission("t1", "q", "{}", 0, null, null, idem);
    }

    @Test
    void noJobIsExecutedTwiceUnderConcurrentClaims() throws Exception {
        for (int i = 0; i < 1000; i++) repo.submit(sub(null));

        Map<UUID, AtomicInteger> seen = new ConcurrentHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Future<?>> futures = new ArrayList<>();
        for (int w = 0; w < 10; w++) {
            String workerId = "w" + w;
            futures.add(pool.submit(() -> {
                while (true) {
                    List<Job> jobs = repo.claim("q", workerId, 5, Duration.ofSeconds(30));
                    if (jobs.isEmpty()) break;
                    for (Job j : jobs) {
                        seen.computeIfAbsent(j.id(), k -> new AtomicInteger()).incrementAndGet();
                        repo.ack(j.id(), workerId);
                    }
                }
            }));
        }
        for (Future<?> f : futures) f.get(60, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(seen).hasSize(1000);
        assertThat(seen.values()).allMatch(c -> c.get() == 1);
    }

    @Test
    void idempotentSubmitCreatesExactlyOneRow() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(20);
        List<Future<SubmitResult>> fs = new ArrayList<>();
        for (int i = 0; i < 20; i++) fs.add(pool.submit(() -> repo.submit(sub("same-key"))));
        Set<UUID> ids = new HashSet<>();
        long createdCount = 0;
        for (var f : fs) { var r = f.get(); ids.add(r.id()); if (r.created()) createdCount++; }
        pool.shutdown();

        assertThat(ids).hasSize(1);
        assertThat(createdCount).isEqualTo(1);
    }

    @Test
    void expiredLeaseIsReapedAndLateAckIsRejected() throws Exception {
        repo.submit(sub(null));
        Job j = repo.claim("q", "slow-worker", 1, Duration.ofMillis(200)).get(0);
        Thread.sleep(400);
        assertThat(repo.reapExpired()).isEqualTo(1);

        Job again = repo.claim("q", "fast-worker", 1, Duration.ofSeconds(30)).get(0);
        assertThat(again.id()).isEqualTo(j.id());
        assertThat(repo.ack(j.id(), "slow-worker")).isFalse();
        assertThat(repo.ack(j.id(), "fast-worker")).isTrue();
    }

    @Test
    void retriesThenDead() {
        repo.submit(new JobSubmission("t1", "q", "{}", 0, null, 2, null));
        for (int attempt = 1; attempt <= 2; attempt++) {
            Job j = repo.claim("q", "w", 1, Duration.ofSeconds(30)).get(0);
            repo.fail(j.id(), "w", "boom", Duration.ZERO);
        }
        String status = jdbc.queryForObject("SELECT status FROM jobs", String.class);
        assertThat(status).isEqualTo("DEAD");
    }
}