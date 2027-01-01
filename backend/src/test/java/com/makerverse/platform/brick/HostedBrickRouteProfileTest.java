package com.makerverse.platform.brick;

import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.projects.BookMutationCoordinator;
import com.makerverse.platform.security.ClientAddressResolver;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class HostedBrickRouteProfileTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(HostedBrickSavedConfigurationController.class, Dependencies.class)
            .withPropertyValues("makerverse.brick.persistence.enabled=true");

    @Configuration(proxyBeanMethods = false)
    static class Dependencies {
        @Bean BrickProjectPersistence persistence() { return mock(BrickProjectPersistence.class); }
        @Bean BrickCatalogueResolver catalogues() { return mock(BrickCatalogueResolver.class); }
        @Bean PersistentRateLimiter limits() { return mock(PersistentRateLimiter.class); }
        @Bean ClientAddressResolver addresses() { return mock(ClientAddressResolver.class); }
        @Bean BookMutationCoordinator coordinator() { return mock(BookMutationCoordinator.class); }
        @Bean ObjectMapper mapper() { return new ObjectMapper(); }
    }

    @Test void requiresSeparateAcceptanceWriteProfile() {
        context.withInitializer(c -> c.getEnvironment().setActiveProfiles("production", "acceptance"))
                .run(c -> assertThat(c).doesNotHaveBean(HostedBrickSavedConfigurationController.class));
        context.withInitializer(c -> c.getEnvironment().setActiveProfiles("production", "acceptance", "makerverse-authorized-studio-writes"))
                .run(c -> assertThat(c).hasSingleBean(HostedBrickSavedConfigurationController.class));
        context.withInitializer(c -> c.getEnvironment().setActiveProfiles("production", "makerverse-authorized-studio-writes"))
                .run(c -> assertThat(c).doesNotHaveBean(HostedBrickSavedConfigurationController.class));
    }
}
