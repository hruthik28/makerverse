package com.makerverse.platform.health;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class HealthController {
    private final JdbcTemplate jdbc;

    public HealthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/v1/health")
    public Map<String, String> health() {
        jdbc.queryForObject("select 1", Integer.class);
        return Map.of("status", "ok", "database", "connected");
    }

    @GetMapping("/api/v1/health/live")
    public Map<String, String> liveness() {
        return Map.of("status", "alive");
    }

    @GetMapping("/api/v1/health/ready")
    public Map<String, String> readiness() {
        jdbc.queryForObject("select 1", Integer.class);
        return Map.of("status", "ready");
    }
}
