package com.chronos.chronos.scheduler;

import com.chronos.chronos.core.CronSchedule;
import com.chronos.chronos.core.JobSubmission;
import com.chronos.chronos.persistence.JdbcCronRepository;
import com.chronos.chronos.persistence.JdbcJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class CronPromoter {
    private static final Logger log = LoggerFactory.getLogger(CronPromoter.class);

    private final JdbcCronRepository cronRepo;
    private final JdbcJobRepository jobRepo;

    public CronPromoter(JdbcCronRepository cronRepo, JdbcJobRepository jobRepo) {
        this.cronRepo = cronRepo;
        this.jobRepo = jobRepo;
    }

    /** Creates one job per due schedule and advances each schedule. Returns how many it handled. */
    @Transactional
    public int promoteDue() {
        List<CronSchedule> due = cronRepo.lockDue(50);
        Instant now = Instant.now();
        for (CronSchedule s : due) {
            Instant fire = s.nextRunAt();
            // Same schedule + same fire time always produces the same key, so no double jobs.
            String key = s.id() + ":" + fire.toEpochMilli();
            jobRepo.submit(new JobSubmission(
                    s.tenant(), s.queue(), s.payload(), 0, fire, null, key));
            try {
                // Skip missed runs: continue from the next future time, not from the old fire time.
                cronRepo.advance(s.id(), CronSupport.nextAfter(s.cronExpr(), now));
            } catch (IllegalArgumentException e) {
                log.error("disabling schedule {}: {}", s.id(), e.getMessage());
                cronRepo.disable(s.id());
            }
        }
        return due.size();
    }
}