package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class ForwardRecoveryModeTest {
    private MockEnvironment recoveryEnvironment() {
        var env = new MockEnvironment();
        env.setActiveProfiles("production", "production-studios", "forward-recovery");
        env.setProperty("MAKERVERSE_RECOVERY_READ_ONLY", "true");
        env.setProperty("MAKERVERSE_RECOVERY_READ_ONLY_ACK", "read-only-forward-recovery");
        return env;
    }

    @Test
    void startupRequiresExplicitMatchingProductionProfilesAndAcknowledgement() {
        assertFalse(new ForwardRecoveryMode(new MockEnvironment()).enabled());
        assertTrue(new ForwardRecoveryMode(recoveryEnvironment()).enabled());
        var env = recoveryEnvironment();
        env.setProperty("MAKERVERSE_RECOVERY_READ_ONLY_ACK", "");
        assertThrows(IllegalStateException.class, () -> new ForwardRecoveryMode(env));
        var wrong = recoveryEnvironment();
        wrong.setActiveProfiles("production", "production-studios");
        assertThrows(IllegalStateException.class, () -> new ForwardRecoveryMode(wrong));
        var unsafe = recoveryEnvironment();
        unsafe.setActiveProfiles("production", "production-studios", "forward-recovery", "makerverse-disposable-e2e");
        assertThrows(IllegalStateException.class, () -> new ForwardRecoveryMode(unsafe));
        var missingFlag = recoveryEnvironment();
        missingFlag.setProperty("MAKERVERSE_RECOVERY_READ_ONLY", "false");
        assertThrows(IllegalStateException.class, () -> new ForwardRecoveryMode(missingFlag));
    }

    @Test
    void readOnlyAllowsOnlyKnownReadsExportsAndSessionLifecycle() throws Exception {
        var filter = new ForwardRecoveryFilter(new ForwardRecoveryMode(recoveryEnvironment()));
        String id = "12345678-1234-1234-1234-123456789abc";
        for (String path : new String[] {"/api/v1/book/saved-configurations/" + id + "/revisions/1",
                "/api/v1/brick/saved-configurations/" + id + "/revisions/1",
                "/api/v1/brick/saved-configurations/" + id + "/revisions",
                "/api/v1/projects/" + id, "/api/v1/projects", "/api/v1/auth/csrf",
                "/api/v1/auth/session", "/", "/assets/main-abc.js", "/api/v1/health/ready"}) {
            check(filter, "GET", path, true);
        }
        for (String path : new String[] {"/api/v1/auth/login", "/api/v1/auth/logout",
                "/api/v1/projects/" + id + "/exports"}) check(filter, "POST", path, true);
        for (String path : new String[] {"/api/v1/project-shells", "/api/v1/book/saved-configurations",
                "/api/v1/brick/saved-configurations", "/api/v1/book/calculations",
                "/api/v1/auth/registrations", "/api/v1/auth/password/change",
                "/api/v1/projects/" + id + "/exports/extra", "/api/v1/new-write"}) {
            check(filter, "POST", path, false);
        }
        check(filter, "PATCH", "/api/v1/projects/" + id, false);
        check(filter, "DELETE", "/api/v1/projects/" + id, false);
        check(filter, "GET", "/api/v1/unknown", false);
        check(filter, "GET", "/assets/../api/v1/unknown", false);
        check(filter, "POST", "/api/v1/projects/%2fexports", false);
    }

    @Test
    void backgroundJobsAreDisabledDuringRecovery() {
        for (Class<?> job : new Class<?>[] {com.makerverse.identity.AccountDataCleanup.class,
                com.makerverse.identity.EmailOutboxDispatcher.class,
                com.makerverse.platform.projects.ProjectReceiptRetentionJob.class,
                com.makerverse.platform.projects.ProjectRevisionRetentionJob.class}) {
            var profile = job.getAnnotation(org.springframework.context.annotation.Profile.class);
            assertNotNull(profile, job.getName());
            var normal = new MockEnvironment();
            normal.setActiveProfiles("production", "production-studios");
            assertTrue(normal.acceptsProfiles(org.springframework.core.env.Profiles.of(profile.value())));
            assertFalse(recoveryEnvironment().acceptsProfiles(org.springframework.core.env.Profiles.of(profile.value())));
        }
    }

    @Test
    void recoveryWebContextDoesNotRegisterScheduledJobs() {
        new org.springframework.boot.test.context.runner.WebApplicationContextRunner()
                .withInitializer(context -> context.getEnvironment().setActiveProfiles(
                        "production", "production-studios", "forward-recovery"))
                .withPropertyValues("makerverse.email.dispatch.enabled=true")
                .withUserConfiguration(com.makerverse.identity.AccountDataCleanup.class,
                        com.makerverse.identity.EmailOutboxDispatcher.class,
                        com.makerverse.platform.projects.ProjectReceiptRetentionJob.class,
                        com.makerverse.platform.projects.ProjectRevisionRetentionJob.class)
                .run(context -> {
                    assertFalse(context.containsBean("accountDataCleanup"));
                    assertFalse(context.containsBean("emailOutboxDispatcher"));
                    assertFalse(context.containsBean("projectReceiptRetentionJob"));
                    assertFalse(context.containsBean("projectRevisionRetentionJob"));
                });
    }

    @Test
    void normalModePreservesExistingBehavior() throws Exception {
        check(new ForwardRecoveryFilter(new ForwardRecoveryMode(new MockEnvironment())),
                "POST", "/api/v1/project-shells", true);
    }

    private static void check(ForwardRecoveryFilter filter, String method, String path, boolean allowed) throws Exception {
        var request = new MockHttpServletRequest(method, path);
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        assertEquals(allowed, chain.getRequest() != null, method + " " + path);
        if (!allowed) {
            assertEquals(503, response.getStatus());
            assertTrue(response.getContentAsString().contains("RECOVERY_READ_ONLY"));
        }
    }
}
