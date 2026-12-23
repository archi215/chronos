package com.chronos.chronos.api;

import com.chronos.chronos.core.CronSchedule;
import com.chronos.chronos.persistence.JdbcCronRepository;
import com.chronos.chronos.scheduler.CronSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/v1/schedules")
public class ScheduleController {

    public record ScheduleRequest(@NotBlank String queue, @NotBlank String cron, JsonNode payload) {}

    private final JdbcCronRepository repo;

    public ScheduleController(JdbcCronRepository repo) { this.repo = repo; }

    // PLACEHOLDER auth: the API key doubles as the tenant id (same as JobController).
    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestHeader("X-API-Key") String apiKey,
                                                      @Valid @RequestBody ScheduleRequest r) {
        Instant next;
        try {
            next = CronSupport.nextAfter(r.cron(), Instant.now());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "invalid cron: " + e.getMessage()));
        }
        UUID id = repo.create(apiKey, r.queue(), r.cron(),
                r.payload() == null ? "{}" : r.payload().toString(), next);
        return ResponseEntity.status(201).body(Map.of("id", id, "nextRunAt", next.toString()));
    }

    @GetMapping
    public List<CronSchedule> list(@RequestHeader("X-API-Key") String apiKey) {
        return repo.listByTenant(apiKey);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@RequestHeader("X-API-Key") String apiKey, @PathVariable UUID id) {
        return repo.delete(id, apiKey) ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}