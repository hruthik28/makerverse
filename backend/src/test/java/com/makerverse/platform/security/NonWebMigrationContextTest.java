package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import com.makerverse.MakerverseApplication;
import com.makerverse.identity.AccountDataCleanup;
import com.makerverse.identity.EmailOutboxDispatcher;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class NonWebMigrationContextTest {
    @Test
    void securityConfigurationDoesNotRequireServletInfrastructureInNonWebMode() {
        assertDoesNotThrow(() -> {
            try (var context = new SpringApplicationBuilder(MakerverseApplication.class)
                    .web(WebApplicationType.NONE)
                    .properties("spring.main.banner-mode=off", "spring.main.log-startup-info=false",
                            "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/makerverse",
                            "makerverse.email.dispatch.enabled=true")
                    .run()) {
                // Non-web maintenance runners must not start account cleanup or send mail.
                org.junit.jupiter.api.Assertions.assertTrue(context.getBeansOfType(AccountDataCleanup.class).isEmpty());
                org.junit.jupiter.api.Assertions.assertTrue(context.getBeansOfType(EmailOutboxDispatcher.class).isEmpty());
            }
        });
    }
}
