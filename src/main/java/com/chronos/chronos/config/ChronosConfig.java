package com.chronos.chronos.config;

import com.chronos.chronos.core.ExponentialBackoffPolicy;
import com.chronos.chronos.core.RetryPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.random.RandomGenerator;

@Configuration
public class ChronosConfig {
    @Bean
    RetryPolicy retryPolicy() {
        return new ExponentialBackoffPolicy(Duration.ofSeconds(2), Duration.ofMinutes(5),
                RandomGenerator.getDefault());
    }
}