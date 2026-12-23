package com.chronos.chronos.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "chronos.worker.enabled", havingValue = "true", matchIfMissing = true)
public class CronPromoterJob {
    private static final Logger log = LoggerFactory.getLogger(CronPromoterJob.class);
    private final CronPromoter promoter;

    public CronPromoterJob(CronPromoter promoter) { this.promoter = promoter; }

    @Scheduled(fixedDelayString = "${chronos.cron.poll-ms:1000}")
    public void tick() {
        try {
            int n = promoter.promoteDue();
            if (n > 0) log.info("promoted {} cron schedule(s)", n);
        } catch (Exception e) {
            log.error("cron promotion failed", e);
        }
    }
}