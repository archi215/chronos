package com.chronos.chronos.scheduler;

import com.chronos.chronos.persistence.JdbcJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "chronos.worker.enabled", havingValue = "true", matchIfMissing = true)
public class Reaper {
    private static final Logger log = LoggerFactory.getLogger(Reaper.class);
    private final JdbcJobRepository repo;

    public Reaper(JdbcJobRepository repo) { this.repo = repo; }

    @Scheduled(fixedDelay = 5000)
    public void reap() {
        int n = repo.reapExpired();
        if (n > 0) log.warn("reaped {} expired job(s)", n);
    }
}