package com.makerverse.platform.security;

import com.makerverse.platform.persistence.DatabaseClockWatermark;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.UUID;

/** Cursor cryptography is opt-in and remains route-independent until separately activated. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "makerverse.security.cursor", name = "enabled", havingValue = "true")
public class CursorTokenConfiguration {
    @Bean
    @ConditionalOnProperty(prefix = "makerverse.security.cursor", name = "status-authority-url")
    CursorKeyStatusAuthority cursorKeyStatusAuthority(Environment environment) {
        return new HttpsCursorKeyStatusAuthority(
                required(environment, "makerverse.security.cursor.status-authority-url"),
                required(environment, "makerverse.security.cursor.status-authority-token"));
    }

    @Bean(destroyMethod = "close")
    ConfiguredCursorKeyProvider cursorKeyProvider(Environment environment, DatabaseCursorTrustedClock clock) {
        return ConfiguredCursorKeyProvider.load(
                required(environment, "makerverse.security.cursor.active-key-id"),
                required(environment, "makerverse.security.cursor.active-key-base64"),
                required(environment, "makerverse.security.cursor.active-key-created-at"),
                environment.getProperty("makerverse.security.cursor.previous-keys", ""), clock);
    }

    @Bean
    DatabaseCursorTrustedClock databaseCursorTrustedClock(DataSource dataSource, Environment environment) {
        UUID lineage = uuid(required(environment, "makerverse.database-clock.lineage-id"));
        UUID epoch = uuid(required(environment, "makerverse.database-clock.authority-epoch"));
        return new DatabaseCursorTrustedClock(
                new DatabaseClockWatermark(dataSource, Duration.ofSeconds(10)), lineage, epoch);
    }

    @Bean
    CursorTokenCipher.NonceProvider cursorNonceProvider(JdbcTemplate jdbcTemplate) {
        return new PostgresCursorNonceProvider(jdbcTemplate, new SecureRandom());
    }

    @Bean
    CursorTokenCipher cursorTokenCipher(ConfiguredCursorKeyProvider keys, CursorTokenCipher.NonceProvider nonces,
                                        CursorKeyStatusAuthority authority) {
        return new CursorTokenCipher(new RevocationCheckedCursorKeys(keys, authority), nonces);
    }

    @Bean CursorClaimsCodec cursorClaimsCodec() { return new CursorClaimsCodec(); }

    @Bean
    CursorTokenVerifier cursorTokenVerifier(CursorTokenCipher cipher, CursorClaimsCodec codec,
                                            DatabaseCursorTrustedClock clock) {
        return new CursorTokenVerifier(cipher, codec, clock);
    }

    private static String required(Environment environment, String property) {
        String value = environment.getProperty(property);
        if (value == null || value.isBlank()) throw new ConfiguredCursorKeyProvider.InvalidConfiguration();
        return value;
    }

    private static UUID uuid(String value) {
        try { return UUID.fromString(value); }
        catch (RuntimeException malformed) { throw new ConfiguredCursorKeyProvider.InvalidConfiguration(); }
    }
}
