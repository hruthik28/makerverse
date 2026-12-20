package com.makerverse.platform.projects;

import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaperProjectControllerFeatureFlagTest {
    private final ApplicationContextRunner contexts = new ApplicationContextRunner()
            .withUserConfiguration(PaperProjectController.class)
            .withBean(PaperProjectPersistence.class, () -> org.mockito.Mockito.mock(PaperProjectPersistence.class))
            .withBean(PersistentRateLimiter.class, () -> org.mockito.Mockito.mock(PersistentRateLimiter.class))
            .withBean(ClientAddressResolver.class, () -> org.mockito.Mockito.mock(ClientAddressResolver.class))
            .withBean(PaperProjectIntegrationConfiguration.PaperMutationAuthority.class,
                    () -> new PaperProjectIntegrationConfiguration.PaperMutationAuthority(
                            java.util.UUID.fromString("10000000-0000-4000-8000-000000000001"),
                            java.util.UUID.fromString("10000000-0000-4000-8000-000000000002")))
            .withPropertyValues(
                    "makerverse.database-clock.lineage-id=10000000-0000-4000-8000-000000000001",
                    "makerverse.database-clock.authority-epoch=10000000-0000-4000-8000-000000000002");

    @Test
    void routeRequiresDisposableProfileAndExplicitPaperFlag() {
        assertRegistration(false, false, false);
        assertRegistration(false, true, false);
        assertRegistration(true, false, false);
        assertRegistration(true, true, true);
    }

    private void assertRegistration(boolean profile, boolean enabled, boolean expected) {
        var properties = new java.util.ArrayList<String>();
        if (profile) properties.add("spring.profiles.active=makerverse-disposable-e2e");
        if (enabled) properties.add("makerverse.paper.integration.enabled=true");
        contexts.withPropertyValues(properties.toArray(String[]::new)).run(context -> {
            assertEquals(expected, context.containsBean("paperProjectController"));
        });
    }
}
