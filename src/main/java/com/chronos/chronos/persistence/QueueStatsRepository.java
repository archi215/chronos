package com.chronos.chronos.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class QueueStatsRepository {

    private final JdbcTemplate jdbc;

    public QueueStatsRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public long countByStatus(String status) {
        Long n = jdbc.queryForObject("SELECT count(*) FROM jobs WHERE status = ?", Long.class, status);
        return n == null ? 0 : n;
    }
}