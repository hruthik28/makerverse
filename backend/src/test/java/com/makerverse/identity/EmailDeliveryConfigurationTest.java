package com.makerverse.identity;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EmailDeliveryConfigurationTest {
    private final EmailDeliveryConfiguration configuration = new EmailDeliveryConfiguration();

    @Test
    void apiTransportRequiresBothProfilesAndDoesNotExposeCredentialsInFailure() {
        for (String profile : new String[]{"production", "acceptance"}) {
            MockEnvironment environment = new MockEnvironment();
            environment.setActiveProfiles(profile);
            IllegalStateException failure = assertThrows(IllegalStateException.class,
                    () -> configuration.emailDelivery(null, environment, "mailjet", "", "", "test-key", "test-secret"));
            assertEquals("Email API transport requires both production and acceptance profiles", failure.getMessage());
        }
    }

    @Test
    void apiTransportStartsOnlyWithBothProfiles() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("production", "acceptance");
        assertInstanceOf(MailjetEmailDelivery.class,
                configuration.emailDelivery(null, environment, "mailjet", "", "", "test-key", "test-secret"));
        assertThrows(IllegalStateException.class,
                () -> configuration.emailDelivery(null, environment, "unsupported", "", "", "test-key", "test-secret"));
    }
}
