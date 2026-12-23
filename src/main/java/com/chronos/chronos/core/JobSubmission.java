package com.chronos.chronos.core;

import java.time.Instant;

public record JobSubmission(
        String tenant, String queue, String payloadJson, int priority,
        Instant runAt, Integer maxAttempts, String idempotencyKey) {}
