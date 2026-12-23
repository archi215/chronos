package com.chronos.chronos.api;

import com.chronos.chronos.core.Job;
import com.chronos.chronos.core.JobSubmission;
import com.chronos.chronos.core.SubmitResult;
import com.chronos.chronos.persistence.JdbcJobRepository;
import tools.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/v1/jobs")
public class JobController {

    public record SubmitRequest(@NotBlank String queue, JsonNode payload, Integer priority,
                                Instant runAt, Integer maxAttempts, String idempotencyKey) {}

    private final JdbcJobRepository repo;

    public JobController(JdbcJobRepository repo) { this.repo = repo; }

    // PLACEHOLDER auth: the API key doubles as the tenant id.
    // Later you will replace this with a hashed api_keys table.
    @PostMapping
    public ResponseEntity<Map<String, Object>> submit(@RequestHeader("X-API-Key") String apiKey,
                                                      @Valid @RequestBody SubmitRequest r) {
        SubmitResult res = repo.submit(new JobSubmission(
                apiKey, r.queue(),
                r.payload() == null ? "{}" : r.payload().toString(),
                r.priority() == null ? 0 : r.priority(),
                r.runAt(), r.maxAttempts(), r.idempotencyKey()));
        return ResponseEntity.status(res.created() ? 201 : 200)
                .body(Map.of("id", res.id(), "created", res.created()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Job> get(@PathVariable UUID id) {
        return repo.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancel(@PathVariable UUID id) {
        return repo.cancel(id) ? ResponseEntity.noContent().build() : ResponseEntity.status(409).build();
    }
}