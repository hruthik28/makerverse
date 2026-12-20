package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.projects.ProjectShellPersistence;
import com.makerverse.platform.security.ClientAddressResolver;
import static org.mockito.Mockito.mock;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CursorTokenConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(CursorTokenConfiguration.class);

    @Test
    void cursorSecurityBeansAreAbsentByDefault() {
        runner.run(context -> assertFalse(context.containsBean("cursorTokenVerifier")));
    }

    @Test
    void listingRouteRemainsAbsentUnlessDisposableProfileAndExplicitFlagAreBothEnabled() {
        runner.withUserConfiguration(com.makerverse.platform.projects.CursorProjectListingController.class)
                .withPropertyValues("spring.profiles.active=makerverse-disposable-e2e")
                .run(context -> assertFalse(context.containsBean("cursorProjectListingController")));
        runner.withUserConfiguration(com.makerverse.platform.projects.CursorProjectListingController.class)
                .withPropertyValues("makerverse.security.cursor.listing-enabled=true")
                .run(context -> assertFalse(context.containsBean("cursorProjectListingController")));
    }

    @Test
    void projectShellCreationRouteIsAbsentUnlessDisposableProfileAndExplicitFlagAreBothEnabled() {
        runner.withUserConfiguration(com.makerverse.platform.projects.ProjectShellCreationController.class)
                .withBean(ProjectShellPersistence.class, () -> mock(ProjectShellPersistence.class))
                .withBean(PersistentRateLimiter.class, () -> mock(PersistentRateLimiter.class))
                .withBean(ClientAddressResolver.class, () -> mock(ClientAddressResolver.class))
                .withPropertyValues("spring.profiles.active=makerverse-disposable-e2e",
                        "makerverse.projects.shell-creation-enabled=true")
                .run(context -> assertTrue(context.containsBean("projectShellCreationController")));
        runner.withUserConfiguration(com.makerverse.platform.projects.ProjectShellCreationController.class)
                .withBean(ProjectShellPersistence.class, () -> mock(ProjectShellPersistence.class))
                .withBean(PersistentRateLimiter.class, () -> mock(PersistentRateLimiter.class))
                .withBean(ClientAddressResolver.class, () -> mock(ClientAddressResolver.class))
                .withPropertyValues("makerverse.projects.shell-creation-enabled=true")
                .run(context -> assertFalse(context.containsBean("projectShellCreationController")));
        runner.withUserConfiguration(com.makerverse.platform.projects.ProjectShellCreationController.class)
                .withBean(ProjectShellPersistence.class, () -> mock(ProjectShellPersistence.class))
                .withBean(PersistentRateLimiter.class, () -> mock(PersistentRateLimiter.class))
                .withBean(ClientAddressResolver.class, () -> mock(ClientAddressResolver.class))
                .withPropertyValues("spring.profiles.active=makerverse-disposable-e2e")
                .run(context -> assertFalse(context.containsBean("projectShellCreationController")));
    }

    @Test
    void projectDetailRouteIsAbsentUnlessDisposableProfileAndExplicitFlagAreBothEnabled() {
        runner.withUserConfiguration(com.makerverse.platform.projects.ProjectDetailController.class)
                .withBean(com.makerverse.platform.projects.ProjectListingPersistence.class,
                        () -> mock(com.makerverse.platform.projects.ProjectListingPersistence.class))
                .withBean(PersistentRateLimiter.class, () -> mock(PersistentRateLimiter.class))
                .withBean(ClientAddressResolver.class, () -> mock(ClientAddressResolver.class))
                .withPropertyValues("spring.profiles.active=makerverse-disposable-e2e",
                        "makerverse.projects.detail-enabled=true")
                .run(context -> assertTrue(context.containsBean("projectDetailController")));
        runner.withUserConfiguration(com.makerverse.platform.projects.ProjectDetailController.class)
                .withBean(com.makerverse.platform.projects.ProjectListingPersistence.class,
                        () -> mock(com.makerverse.platform.projects.ProjectListingPersistence.class))
                .withBean(PersistentRateLimiter.class, () -> mock(PersistentRateLimiter.class))
                .withBean(ClientAddressResolver.class, () -> mock(ClientAddressResolver.class))
                .withPropertyValues("makerverse.projects.detail-enabled=true")
                .run(context -> assertFalse(context.containsBean("projectDetailController")));
        runner.withUserConfiguration(com.makerverse.platform.projects.ProjectDetailController.class)
                .withBean(com.makerverse.platform.projects.ProjectListingPersistence.class,
                        () -> mock(com.makerverse.platform.projects.ProjectListingPersistence.class))
                .withBean(PersistentRateLimiter.class, () -> mock(PersistentRateLimiter.class))
                .withBean(ClientAddressResolver.class, () -> mock(ClientAddressResolver.class))
                .withPropertyValues("spring.profiles.active=makerverse-disposable-e2e")
                .run(context -> assertFalse(context.containsBean("projectDetailController")));
    }

    @Test
    void enablingCursorWithoutKeyConfigurationFailsStartup() {
        runner.withBean("dataSource", javax.sql.DataSource.class,
                () -> new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:1/unused", "makerverse_app", "unused"))
                .withBean("jdbcTemplate", JdbcTemplate.class,
                        () -> new JdbcTemplate(new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:1/unused", "makerverse_app", "unused")))
                .withPropertyValues("makerverse.security.cursor.enabled=true",
                        "makerverse.database-clock.lineage-id=10000000-0000-4000-8000-000000000001",
                        "makerverse.database-clock.authority-epoch=10000000-0000-4000-8000-000000000002")
                .run(context -> {
                    assertTrue(context.getStartupFailure() != null);
                    assertNotNull(context.getStartupFailure());
                    assertTrue(messages(context.getStartupFailure()).contains("Cursor key configuration"));
                });
    }

    private static String messages(Throwable failure) {
        StringBuilder result = new StringBuilder();
        for (Throwable current = failure; current != null; current = current.getCause()) {
            result.append(current.getMessage()).append('\n');
        }
        return result.toString();
    }
}
