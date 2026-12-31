package com.makerverse;

import com.makerverse.platform.security.CursorKeyStatusAuthority;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/** Test-classpath launcher. Never included in the application artifact. */
public final class DisposableBrowserApplication {
    public static void main(String[] args) {
        if (!"true".equals(System.getenv("MAKERVERSE_TEST_DISPOSABLE_DATABASES"))
                || !"makerverse-disposable-e2e".equals(System.getenv("SPRING_PROFILES_ACTIVE"))
                || !"jdbc:postgresql://database:5432/makerverse".equals(System.getenv("MAKERVERSE_DATABASE_URL"))) {
            throw new IllegalStateException("Disposable browser environment required");
        }
        SpringApplication.run(new Class<?>[]{MakerverseApplication.class, CursorAuthorityFixture.class}, args);
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class CursorAuthorityFixture {
        @Bean
        CursorKeyStatusAuthority disposableCursorAuthority(Environment environment) {
            String active = environment.getRequiredProperty("makerverse.security.cursor.active-key-id");
            return key -> active.equals(key) ? CursorKeyStatusAuthority.Status.ACTIVE : CursorKeyStatusAuthority.Status.REVOKED;
        }
    }
}
