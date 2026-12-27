package com.makerverse.platform.security;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;

/** Recovery is an explicit production-only mode. Misconfiguration stops startup. */
@Component
public final class ForwardRecoveryMode {
    private final boolean enabled;

    public ForwardRecoveryMode(Environment environment) {
        String flag = environment.getProperty("MAKERVERSE_RECOVERY_READ_ONLY", "false");
        String acknowledgement = environment.getProperty("MAKERVERSE_RECOVERY_READ_ONLY_ACK", "");
        boolean profile = Arrays.asList(environment.getActiveProfiles()).contains("forward-recovery");
        if (!Set.of("true", "false").contains(flag)) throw invalid();
        enabled = "true".equals(flag);
        if (profile != enabled || (enabled && (
                !Set.copyOf(Arrays.asList(environment.getActiveProfiles()))
                        .equals(Set.of("production", "production-studios", "forward-recovery"))
                || !"read-only-forward-recovery".equals(acknowledgement)))
                || (!enabled && !acknowledgement.isEmpty())) {
            throw invalid();
        }
    }

    public boolean enabled() { return enabled; }

    private static IllegalStateException invalid() {
        return new IllegalStateException("Forward recovery configuration is incomplete or unsafe.");
    }
}
