package com.chronos.chronos.worker;

import com.chronos.chronos.AbstractPostgresTest;
import com.chronos.chronos.core.Job;
import com.chronos.chronos.core.JobSubmission;
import com.chronos.chronos.persistence.JdbcJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.concurrent.ScheduledFuture;

import static org.assertj.core.api.Assertions.assertThat;

class LeaseHeartbeatTest extends AbstractPostgresTest {

    @Autowired JdbcJobRepository repo;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach void clean() { jdbc.execute("TRUNCATE jobs"); }

    @Test
    void heartbeatKeepsLongRunningJobFromBeingReaped() throws Exception {
        repo.submit(new JobSubmission("t1", "q", "{}", 0, null, null, null));
        Duration lease = Duration.ofSeconds(2);
        Job j = repo.claim("q", "w1", 1, lease).get(0);

        LeaseHeartbeat hb = new LeaseHeartbeat(repo, lease);
        ScheduledFuture<?> f = hb.start(j, "w1");

        for (int i = 0; i < 8; i++) {
            Thread.sleep(500);
            assertThat(repo.reapExpired()).isZero();
        }
        f.cancel(false);
        assertThat(repo.ack(j.id(), "w1")).isTrue();
        hb.shutdown();
    }

    @Test
    void withoutHeartbeatTheLeaseExpires() throws Exception {
        repo.submit(new JobSubmission("t1", "q", "{}", 0, null, null, null));
        Job j = repo.claim("q", "w1", 1, Duration.ofSeconds(1)).get(0);
        Thread.sleep(1500);
        assertThat(repo.reapExpired()).isEqualTo(1);
        assertThat(repo.ack(j.id(), "w1")).isFalse();
    }
}