package com.chronos.chronos.core;

import java.time.Instant;
import java.util.UUID;

public record Job(
        UUID id, String tenant, String queue, String payload, JobStatus status,
        int priority, Instant runAt, int attempts, int maxAttempts,
        String lockedBy, Instant lockedUntil, String idempotencyKey, String lastError) {}
