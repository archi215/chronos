package com.chronos.chronos.scheduler;

import org.springframework.scheduling.support.CronExpression;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

public final class CronSupport {
    private CronSupport() {}

    /** Next fire time strictly after {@code after}, in UTC. Throws IllegalArgumentException if invalid. */
    public static Instant nextAfter(String expr, Instant after) {
        ZonedDateTime next = CronExpression.parse(expr)
                .next(ZonedDateTime.ofInstant(after, ZoneOffset.UTC));
        if (next == null) throw new IllegalArgumentException("cron expression has no future run: " + expr);
        return next.toInstant();
    }
}