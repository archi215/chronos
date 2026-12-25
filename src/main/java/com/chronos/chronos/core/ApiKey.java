package com.chronos.chronos.core;

import java.util.UUID;

public record ApiKey(UUID id, String tenant, int rateLimitPerMin) {}