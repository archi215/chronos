package com.chronos.chronos.api;

import com.chronos.chronos.persistence.JdbcApiKeyRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/admin")
public class AdminController {

    public record CreateKeyRequest(@NotBlank String tenant, Integer rateLimitPerMin) {}

    private final JdbcApiKeyRepository keys;
    private final String adminKey;

    public AdminController(JdbcApiKeyRepository keys, @Value("${chronos.admin.key}") String adminKey) {
        this.keys = keys;
        this.adminKey = adminKey;
    }

    @PostMapping("/keys")
    public ResponseEntity<Map<String, Object>> create(
            @RequestHeader(value = "X-Admin-Key", required = false) String supplied,
            @Valid @RequestBody CreateKeyRequest r) {
        // Constant-time comparison avoids leaking the key through response timing.
        boolean ok = supplied != null && MessageDigest.isEqual(
                supplied.getBytes(StandardCharsets.UTF_8), adminKey.getBytes(StandardCharsets.UTF_8));
        if (!ok) return ResponseEntity.status(401).body(Map.of("error", "invalid admin key"));

        int limit = r.rateLimitPerMin() == null ? 60 : r.rateLimitPerMin();
        String apiKey = ApiKeys.generate();
        UUID id = keys.create(r.tenant(), ApiKeys.sha256Hex(apiKey), limit);
        return ResponseEntity.status(201).body(Map.of(
                "id", id, "tenant", r.tenant(), "rateLimitPerMin", limit,
                "apiKey", apiKey, "note", "store this key now, it cannot be shown again"));
    }
}