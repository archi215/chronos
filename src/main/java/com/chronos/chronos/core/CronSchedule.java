package com.chronos.chronos.core;

import java.time.Instant;
import java.util.UUID;

public record CronSchedule(
        UUID id, String tenant, String queue, String cronExpr, String payload,
        Instant nextRunAt, boolean enabled) {}