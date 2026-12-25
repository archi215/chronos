package com.chronos.chronos.persistence;

import com.chronos.chronos.core.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcJobRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcJobRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static Instant instant(java.sql.ResultSet rs, String col) throws java.sql.SQLException {
        OffsetDateTime t = rs.getObject(col, OffsetDateTime.class);
        return t == null ? null : t.toInstant();
    }

    private static final RowMapper<Job> MAPPER = (rs, i) -> new Job(
            rs.getObject("id", UUID.class), rs.getString("tenant"), rs.getString("queue"),
            rs.getString("payload"), JobStatus.valueOf(rs.getString("status")),
            rs.getInt("priority"), instant(rs, "run_at"), rs.getInt("attempts"),
            rs.getInt("max_attempts"), rs.getString("locked_by"), instant(rs, "locked_until"),
            rs.getString("idempotency_key"), rs.getString("last_error"));

    public SubmitResult submit(JobSubmission s) {
        var p = new MapSqlParameterSource()
                .addValue("tenant", s.tenant())
                .addValue("queue", s.queue())
                .addValue("payload", s.payloadJson())
                .addValue("priority", s.priority())
                .addValue("runAt", s.runAt() == null ? null : Timestamp.from(s.runAt()), Types.TIMESTAMP)
                .addValue("maxAttempts", s.maxAttempts() == null ? 5 : s.maxAttempts())
                .addValue("idem", s.idempotencyKey(), Types.VARCHAR);

        List<UUID> created = jdbc.query("""
                INSERT INTO jobs (tenant, queue, payload, priority, run_at, max_attempts, idempotency_key)
                VALUES (:tenant, :queue, CAST(:payload AS jsonb), :priority,
                        COALESCE(CAST(:runAt AS timestamptz), now()), :maxAttempts, :idem)
                ON CONFLICT (tenant, idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING
                RETURNING id
                """, p, (rs, i) -> rs.getObject("id", UUID.class));

        if (!created.isEmpty()) return new SubmitResult(created.get(0), true);

        UUID existing = jdbc.queryForObject(
                "SELECT id FROM jobs WHERE tenant = :tenant AND idempotency_key = :idem",
                p, UUID.class);
        return new SubmitResult(existing, false);
    }

    public Optional<Job> findById(UUID id) {
        return jdbc.query("SELECT * FROM jobs WHERE id = :id",
                new MapSqlParameterSource("id", id), MAPPER).stream().findFirst();
    }

    public List<Job> claim(String queue, String workerId, int batch, Duration lease) {
        return jdbc.query("""
                WITH next AS (
                  SELECT id FROM jobs
                  WHERE queue = :queue AND status = 'PENDING' AND run_at <= now()
                  ORDER BY priority DESC, run_at ASC
                  FOR UPDATE SKIP LOCKED
                  LIMIT :batch
                )
                UPDATE jobs j
                SET status = 'RUNNING', locked_by = :workerId,
                    locked_until = now() + make_interval(secs => :lease),
                    attempts = j.attempts + 1, updated_at = now()
                FROM next
                WHERE j.id = next.id
                RETURNING j.*
                """,
                new MapSqlParameterSource()
                        .addValue("queue", queue).addValue("batch", batch)
                        .addValue("workerId", workerId)
                        .addValue("lease", lease.toMillis() / 1000.0),
                MAPPER);
    }

    public boolean ack(UUID id, String workerId) {
        return jdbc.update("""
                UPDATE jobs SET status = 'SUCCEEDED', locked_by = NULL, locked_until = NULL, updated_at = now()
                WHERE id = :id AND locked_by = :workerId AND status = 'RUNNING'
                """, new MapSqlParameterSource("id", id).addValue("workerId", workerId)) == 1;
    }

    public boolean fail(UUID id, String workerId, String error, Duration retryDelay) {
        return jdbc.update("""
                UPDATE jobs
                SET status = CASE WHEN attempts >= max_attempts THEN 'DEAD' ELSE 'PENDING' END,
                    run_at = CASE WHEN attempts >= max_attempts THEN run_at
                                  ELSE now() + make_interval(secs => :delay) END,
                    locked_by = NULL, locked_until = NULL,
                    last_error = :error, updated_at = now()
                WHERE id = :id AND locked_by = :workerId AND status = 'RUNNING'
                """,
                new MapSqlParameterSource("id", id).addValue("workerId", workerId)
                        .addValue("error", error)
                        .addValue("delay", retryDelay.toMillis() / 1000.0)) == 1;
    }

    public boolean extendLease(UUID id, String workerId, Duration lease) {
        return jdbc.update("""
                UPDATE jobs SET locked_until = now() + make_interval(secs => :lease)
                WHERE id = :id AND locked_by = :workerId AND status = 'RUNNING'
                """,
                new MapSqlParameterSource("id", id).addValue("workerId", workerId)
                        .addValue("lease", lease.toMillis() / 1000.0)) == 1;
    }

    public int reapExpired() {
        return jdbc.update("""
                UPDATE jobs
                SET status = CASE WHEN attempts >= max_attempts THEN 'DEAD' ELSE 'PENDING' END,
                    locked_by = NULL, locked_until = NULL,
                    last_error = COALESCE(last_error, 'lease expired'), updated_at = now()
                WHERE status = 'RUNNING' AND locked_until < now()
                """, new MapSqlParameterSource());
    }

    public boolean cancel(UUID id) {
        return jdbc.update("""
                UPDATE jobs SET status = 'CANCELLED', updated_at = now()
                WHERE id = :id AND status = 'PENDING'
                """, new MapSqlParameterSource("id", id)) == 1;
    }
    public Optional<Job> findByIdForTenant(UUID id, String tenant) {
        return jdbc.query("SELECT * FROM jobs WHERE id = :id AND tenant = :tenant",
                        new MapSqlParameterSource("id", id).addValue("tenant", tenant), MAPPER)
                .stream().findFirst();
    }

    public boolean cancelForTenant(UUID id, String tenant) {
        return jdbc.update("""
                UPDATE jobs SET status = 'CANCELLED', updated_at = now()
                WHERE id = :id AND tenant = :tenant AND status = 'PENDING'
                """, new MapSqlParameterSource("id", id).addValue("tenant", tenant)) == 1;
    }
}