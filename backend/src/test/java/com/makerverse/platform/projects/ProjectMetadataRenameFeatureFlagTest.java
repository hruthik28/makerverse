package com.makerverse.platform.projects;

import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ProjectMetadataRenameFeatureFlagTest {
    private final ApplicationContextRunner contexts = new ApplicationContextRunner()
            .withUserConfiguration(ProjectMetadataRenameController.class)
            .withPropertyValues("spring.profiles.active=makerverse-disposable-e2e")
            .withBean(ProjectMetadataPersistence.class, () -> mock(ProjectMetadataPersistence.class))
            .withBean(PersistentRateLimiter.class, () -> mock(PersistentRateLimiter.class))
            .withBean(ClientAddressResolver.class, () -> mock(ClientAddressResolver.class));

    @Test
    void renameRouteRequiresDisposableProfileAndExplicitFlag() {
        contexts.run(context -> assertThat(context).doesNotHaveBean(ProjectMetadataRenameController.class));
        contexts.withPropertyValues("makerverse.projects.rename-enabled=true", "spring.profiles.active=default")
                .run(context -> assertThat(context).doesNotHaveBean(ProjectMetadataRenameController.class));
        contexts.withPropertyValues("makerverse.projects.rename-enabled=true")
                .run(context -> assertThat(context).hasSingleBean(ProjectMetadataRenameController.class));
    }
}
