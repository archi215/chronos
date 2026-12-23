package com.chronos.chronos.persistence;

import com.chronos.chronos.core.CronSchedule;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public class JdbcCronRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCronRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static final RowMapper<CronSchedule> MAPPER = (rs, i) -> new CronSchedule(
            rs.getObject("id", UUID.class), rs.getString("tenant"), rs.getString("queue"),
            rs.getString("cron_expr"), rs.getString("payload"),
            rs.getObject("next_run_at", OffsetDateTime.class).toInstant(),
            rs.getBoolean("enabled"));

    public UUID create(String tenant, String queue, String cronExpr, String payloadJson, Instant nextRunAt) {
        return jdbc.queryForObject("""
                INSERT INTO cron_schedules (tenant, queue, cron_expr, payload, next_run_at)
                VALUES (:tenant, :queue, :expr, CAST(:payload AS jsonb), :next)
                RETURNING id
                """,
                new MapSqlParameterSource()
                        .addValue("tenant", tenant).addValue("queue", queue)
                        .addValue("expr", cronExpr).addValue("payload", payloadJson)
                        .addValue("next", Timestamp.from(nextRunAt)),
                UUID.class);
    }

    /** Must be called inside a transaction: the row locks last until commit. */
    public List<CronSchedule> lockDue(int limit) {
        return jdbc.query("""
                SELECT id, tenant, queue, cron_expr, payload, next_run_at, enabled
                FROM cron_schedules
                WHERE enabled AND next_run_at <= now()
                ORDER BY next_run_at
                FOR UPDATE SKIP LOCKED
                LIMIT :limit
                """, new MapSqlParameterSource("limit", limit), MAPPER);
    }

    public void advance(UUID id, Instant nextRunAt) {
        jdbc.update("UPDATE cron_schedules SET next_run_at = :next WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("next", Timestamp.from(nextRunAt)));
    }

    public void disable(UUID id) {
        jdbc.update("UPDATE cron_schedules SET enabled = false WHERE id = :id",
                new MapSqlParameterSource("id", id));
    }

    public List<CronSchedule> listByTenant(String tenant) {
        return jdbc.query("""
                SELECT id, tenant, queue, cron_expr, payload, next_run_at, enabled
                FROM cron_schedules WHERE tenant = :tenant ORDER BY next_run_at
                """, new MapSqlParameterSource("tenant", tenant), MAPPER);
    }

    public boolean delete(UUID id, String tenant) {
        return jdbc.update("DELETE FROM cron_schedules WHERE id = :id AND tenant = :tenant",
                new MapSqlParameterSource("id", id).addValue("tenant", tenant)) == 1;
    }
}