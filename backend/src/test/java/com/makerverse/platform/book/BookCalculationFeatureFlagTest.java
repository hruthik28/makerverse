package com.makerverse.platform.book;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class BookCalculationFeatureFlagTest {
    private final ApplicationContextRunner contexts = new ApplicationContextRunner()
            .withUserConfiguration(BookCalculationController.class)
            .withPropertyValues("spring.profiles.active=makerverse-disposable-e2e");

    @Test
    void calculationBoundaryIsDisabledUnlessExplicitlyEnabled() {
        contexts.run(context -> assertThat(context).doesNotHaveBean(BookCalculationController.class));
        contexts.withPropertyValues("makerverse.book.calculation.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(BookCalculationController.class));
        contexts.withPropertyValues("makerverse.book.calculation.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(BookCalculationController.class));
    }
}
