package com.makerverse.platform.brick;

import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import com.makerverse.platform.shared.ProjectCollaborationStore;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class BrickSavedRevisionExportFeatureFlagTest {
    private final ApplicationContextRunner contexts = new ApplicationContextRunner()
            .withUserConfiguration(BrickSavedRevisionExportController.class)
            .withBean(ProjectCollaborationStore.class, () -> mock(ProjectCollaborationStore.class))
            .withPropertyValues("spring.profiles.active=makerverse-disposable-e2e")
            .withBean(BrickProjectPersistence.class, () -> mock(BrickProjectPersistence.class))
            .withBean(BrickCatalogueResolver.class, () -> (id, version) -> com.makerverse.brick.BrickCatalogueRelease.t10Candidate())
            .withBean(BrickRevisionExportService.class, () -> mock(BrickRevisionExportService.class))
            .withBean(PersistentRateLimiter.class, () -> mock(PersistentRateLimiter.class))
            .withBean(ClientAddressResolver.class, () -> mock(ClientAddressResolver.class));

    @Test
    void exportRouteRequiresDisposableProfileAndExplicitPersistenceAndExportFlags() {
        contexts.run(context -> assertThat(context).doesNotHaveBean(BrickSavedRevisionExportController.class));
        contexts.withPropertyValues("makerverse.brick.persistence.enabled=true")
                .run(context -> assertThat(context).doesNotHaveBean(BrickSavedRevisionExportController.class));
        contexts.withPropertyValues("makerverse.brick.persistence.enabled=true", "makerverse.brick.export.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(BrickSavedRevisionExportController.class));
        contexts.withPropertyValues("spring.profiles.active=default", "makerverse.brick.persistence.enabled=true",
                        "makerverse.brick.export.enabled=true")
                .run(context -> assertThat(context).doesNotHaveBean(BrickSavedRevisionExportController.class));
        contexts.withPropertyValues("makerverse.brick.persistence.enabled=true", "makerverse.brick.export.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(BrickSavedRevisionExportController.class));
    }
}
