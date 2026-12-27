package com.chronos.chronos.config;

import com.chronos.chronos.persistence.QueueStatsRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class QueueGaugeConfig {

    @Bean
    Object queueGauges(MeterRegistry registry, QueueStatsRepository stats) {
        for (String status : List.of("PENDING", "RUNNING", "DEAD")) {
            Gauge.builder("chronos.jobs.queue", () -> {
                        try { return stats.countByStatus(status); }
                        catch (Exception e) { return Double.NaN; }
                    })
                    .tag("status", status.toLowerCase())
                    .description("Jobs currently in this status")
                    .register(registry);
        }
        return new Object();
    }
}