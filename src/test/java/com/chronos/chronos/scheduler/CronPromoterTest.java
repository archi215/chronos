package com.chronos.chronos.scheduler;

import com.chronos.chronos.AbstractPostgresTest;
import com.chronos.chronos.persistence.JdbcCronRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

class CronPromoterTest extends AbstractPostgresTest {

    @Autowired CronPromoter promoter;
    @Autowired JdbcCronRepository cronRepo;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach void clean() { jdbc.execute("TRUNCATE jobs, cron_schedules"); }

    private UUID dueSchedule() {
        return cronRepo.create("t1", "q", "*/10 * * * * *", "{\"a\":1}", Instant.now().minusSeconds(5));
    }

    private int jobCount() { return jdbc.queryForObject("SELECT count(*) FROM jobs", Integer.class); }

    @Test
    void dueScheduleCreatesOneJobAndAdvances() {
        UUID id = dueSchedule();

        assertThat(promoter.promoteDue()).isEqualTo(1);

        assertThat(jobCount()).isEqualTo(1);
        Boolean advanced = jdbc.queryForObject(
                "SELECT next_run_at > now() FROM cron_schedules WHERE id = ?", Boolean.class, id);
        assertThat(advanced).isTrue();

        // Not due any more, so a second pass does nothing.
        assertThat(promoter.promoteDue()).isZero();
        assertThat(jobCount()).isEqualTo(1);
    }

    @Test
    void concurrentPromotersCreateExactlyOneJob() throws Exception {
        dueSchedule();
        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CyclicBarrier barrier = new CyclicBarrier(threads);
        List<Future<Integer>> fs = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            fs.add(pool.submit(() -> { barrier.await(); return promoter.promoteDue(); }));
        }
        int handled = 0;
        for (var f : fs) handled += f.get(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(handled).isEqualTo(1);   // only one promoter got the row
        assertThat(jobCount()).isEqualTo(1);
    }

    @Test
    void replayingTheSameFireTimeNeverDuplicatesTheJob() {
        UUID id = dueSchedule();
        Instant fireTime = jdbc.queryForObject(
                "SELECT next_run_at FROM cron_schedules WHERE id = ?", java.sql.Timestamp.class, id).toInstant();

        promoter.promoteDue();
        // Simulate a crash-and-retry: put the schedule back to the same fire time.
        jdbc.update("UPDATE cron_schedules SET next_run_at = ? WHERE id = ?",
                java.sql.Timestamp.from(fireTime), id);
        promoter.promoteDue();

        assertThat(jobCount()).isEqualTo(1);   // the idempotency key blocked the duplicate
    }

    @Test
    void invalidStoredCronDisablesTheScheduleInsteadOfLoopingForever() {
        UUID id = cronRepo.create("t1", "q", "not a cron", "{}", Instant.now().minusSeconds(5));
        promoter.promoteDue();
        Boolean enabled = jdbc.queryForObject(
                "SELECT enabled FROM cron_schedules WHERE id = ?", Boolean.class, id);
        assertThat(enabled).isFalse();
    }
}