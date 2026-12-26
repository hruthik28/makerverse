package com.makerverse.platform.security;

import org.apache.catalina.util.ServerInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class EmbeddedTomcatVersionTest {
    @Test
    void usesPatchedTomcatForRewriteValveAdvisory() {
        String[] version = ServerInfo.getServerNumber().split("\\.");
        assertTrue(version.length >= 3, "Expected a released Tomcat version");
        int major = Integer.parseInt(version[0]);
        int minor = Integer.parseInt(version[1]);
        int patch = Integer.parseInt(version[2]);
        assertTrue(major == 11 && (minor > 0 || patch >= 30),
                "Review the embedded Tomcat version against CVE-2026-118028");
    }
}
