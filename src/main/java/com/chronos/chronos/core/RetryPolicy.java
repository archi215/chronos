package com.chronos.chronos.core;

import java.time.Duration;

public interface RetryPolicy {
    Duration nextDelay(int attemptsSoFar);
}
