package com.chronos.chronos.config;

import com.chronos.chronos.core.ExponentialBackoffPolicy;
import com.chronos.chronos.core.RetryPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.security.SecureRandom;
import java.time.Duration;

@Configuration
public class ChronosConfig {
    @Bean
    RetryPolicy retryPolicy() {
        // SecureRandom is part of java.base, so it exists in every JRE, including slim images.
        // SecureRandom implements RandomGenerator, which the policy accepts.
        return new ExponentialBackoffPolicy(Duration.ofSeconds(2), Duration.ofMinutes(5),
                new SecureRandom());
    }
}