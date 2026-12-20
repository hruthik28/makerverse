package com.makerverse.platform.brick;

import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class BrickCalculationFeatureFlagTest {
    private final ApplicationContextRunner contexts = new ApplicationContextRunner()
            .withUserConfiguration(BrickCalculationController.class)
            .withPropertyValues("spring.profiles.active=makerverse-disposable-e2e")
            .withBean(PersistentRateLimiter.class, () -> mock(PersistentRateLimiter.class))
            .withBean(ClientAddressResolver.class, () -> mock(ClientAddressResolver.class));

    @Test
    void calculationAndExportBoundaryIsDisabledUnlessExplicitlyEnabled() {
        contexts.run(context -> assertThat(context).doesNotHaveBean(BrickCalculationController.class));
        contexts.withPropertyValues("makerverse.brick.calculation.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(BrickCalculationController.class));
        contexts.withPropertyValues("makerverse.brick.calculation.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(BrickCalculationController.class));
    }
}
