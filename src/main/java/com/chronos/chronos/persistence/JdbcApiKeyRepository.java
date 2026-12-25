package com.chronos.chronos.persistence;

import com.chronos.chronos.core.ApiKey;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcApiKeyRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcApiKeyRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    public UUID create(String tenant, String keyHash, int rateLimitPerMin) {
        return jdbc.queryForObject("""
                INSERT INTO api_keys (tenant, key_hash, rate_limit_per_min)
                VALUES (:tenant, :hash, :limit)
                RETURNING id
                """,
                new MapSqlParameterSource().addValue("tenant", tenant)
                        .addValue("hash", keyHash).addValue("limit", rateLimitPerMin),
                UUID.class);
    }

    public Optional<ApiKey> findActiveByHash(String keyHash) {
        return jdbc.query("""
                SELECT id, tenant, rate_limit_per_min FROM api_keys
                WHERE key_hash = :hash AND enabled
                """,
                        new MapSqlParameterSource("hash", keyHash),
                        (rs, i) -> new ApiKey(rs.getObject("id", UUID.class),
                                rs.getString("tenant"), rs.getInt("rate_limit_per_min")))
                .stream().findFirst();
    }
}