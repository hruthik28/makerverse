package com.makerverse.platform.security;

import com.makerverse.identity.PersistentRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.net.InetAddress;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClientAddressResolverTest {
    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void directModeUsesPeerAndIgnoresForwardedHeader() {
        ClientAddressResolver resolver = new ClientAddressResolver(false, "");
        MockHttpServletRequest request = request("192.0.2.7");
        request.addHeader(ClientAddressResolver.CLIENT_ADDRESS_HEADER, "198.51.100.9");
        request.addHeader("X-Forwarded-For", "198.51.100.10");
        request.addHeader("Forwarded", "for=198.51.100.11");

        assertEquals("192.0.2.7", resolver.resolve(request));
    }

    @Test
    void allowlistedIpv4ProxySuppliesOneCanonicalClientAddress() {
        ClientAddressResolver resolver = new ClientAddressResolver(true, "10.12.0.0/16");
        MockHttpServletRequest request = request("10.12.4.8");
        request.addHeader(ClientAddressResolver.CLIENT_ADDRESS_HEADER, "198.51.100.9");

        assertEquals("198.51.100.9", resolver.resolve(request));
    }

    @Test
    void untrustedPeerCannotSpoofForwardedClientIdentity() {
        ClientAddressResolver resolver = new ClientAddressResolver(true, "10.0.0.0/8");
        MockHttpServletRequest request = request("203.0.113.25");
        request.addHeader(ClientAddressResolver.CLIENT_ADDRESS_HEADER, "198.51.100.9");
        request.addHeader("X-Forwarded-For", "198.51.100.10");
        request.addHeader("Forwarded", "for=198.51.100.11");

        assertEquals("203.0.113.25", resolver.resolve(request));
    }

    @Test
    void trustedProxyMalformedMissingOrDuplicatedValuesFailClosed() {
        ClientAddressResolver resolver = new ClientAddressResolver(true, "10.0.0.0/8");
        MockHttpServletRequest missing = request("10.0.0.2");
        assertThrows(ClientAddressResolver.InvalidForwardedClientAddress.class, () -> resolver.resolve(missing));

        for (String malformed : new String[]{"not-an-ip", "198.51.100.1, 198.51.100.2", " 198.51.100.1", "198.51.100.999",
                "198.51.100.\u0661", ":".repeat(4096)}) {
            MockHttpServletRequest request = request("10.0.0.2");
            request.addHeader(ClientAddressResolver.CLIENT_ADDRESS_HEADER, malformed);
            assertThrows(ClientAddressResolver.InvalidForwardedClientAddress.class, () -> resolver.resolve(request));
        }

        MockHttpServletRequest duplicated = request("10.0.0.2");
        duplicated.addHeader(ClientAddressResolver.CLIENT_ADDRESS_HEADER, "198.51.100.1");
        duplicated.addHeader(ClientAddressResolver.CLIENT_ADDRESS_HEADER, "198.51.100.2");
        assertThrows(ClientAddressResolver.InvalidForwardedClientAddress.class, () -> resolver.resolve(duplicated));
    }

    @Test
    void ipv6PeerAndClientAreParsedAndMatchedByCidr() throws Exception {
        ClientAddressResolver resolver = new ClientAddressResolver(true, "2001:db8:abcd::/48");
        MockHttpServletRequest request = request("2001:db8:abcd::2");
        request.addHeader(ClientAddressResolver.CLIENT_ADDRESS_HEADER, "2001:db8:ffff::7");

        assertEquals(InetAddress.getByName("2001:db8:ffff::7").getHostAddress(), resolver.resolve(request));
    }

    @Test
    void proxyCidrsAreValidatedDuringSpringBeanStartup() {
        assertStartupFails(Map.of("makerverse.security.trusted-proxy.enabled", "true"));
        assertStartupFails(Map.of("makerverse.security.trusted-proxy.enabled", "true",
                "makerverse.security.trusted-proxy.cidrs", "10.0.0.0/33"));
        assertStartupFails(Map.of("makerverse.security.trusted-proxy.enabled", "true",
                "makerverse.security.trusted-proxy.cidrs", "10.0.0.0/\u0668"));
        assertStartupFails(Map.of("makerverse.security.trusted-proxy.enabled", "false",
                "makerverse.security.trusted-proxy.cidrs", "10.0.0.0/8"));
    }

    @Test
    void universalProxyCidrsAreRejected() {
        for (String cidr : new String[]{"0.0.0.0/0", "::/0", "10.0.0.1/0", "2001:db8::1/0"}) {
            assertThrows(IllegalArgumentException.class, () -> new ClientAddressResolver(true, cidr));
        }
        assertThrows(IllegalArgumentException.class, () -> new ClientAddressResolver(true, "10.0.0.1,::/0"));
    }

    @Test
    void proxyCidrsMustNameTheirNetworkAddress() {
        for (String cidr : new String[]{"10.0.0.1/8", "192.0.2.129/25", "2001:db8::1/64",
                "::ffff:192.0.2.1"}) {
            assertThrows(IllegalArgumentException.class, () -> new ClientAddressResolver(true, cidr));
        }
        assertDoesNotThrow(() -> new ClientAddressResolver(true, "192.0.2.128/25,2001:db8::/64"));
    }

    @Test
    void resolvedAddressIsTheSourceIdentityPassedToRateLimiter() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        PersistentRateLimiter limits = mock(PersistentRateLimiter.class);
        ClientAddressResolver resolver = new ClientAddressResolver(true, "10.20.0.0/16");
        CsrfBootstrapController controller = new CsrfBootstrapController(
                jdbc, "csrf-test-v1", KEY, "", limits, resolver);
        MockHttpServletRequest request = request("10.20.1.9");
        request.addHeader(ClientAddressResolver.CLIENT_ADDRESS_HEADER, "198.51.100.44");

        controller.bootstrap(request, new MockHttpServletResponse());

        verify(limits).admit("auth:csrf-bootstrap", "198.51.100.44", null);
    }

    private static MockHttpServletRequest request(String peer) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(peer);
        return request;
    }

    private static void assertStartupFails(Map<String, Object> properties) {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", properties));
            context.register(ClientAddressResolver.class);
            assertThrows(BeanCreationException.class, context::refresh);
        }
    }
}
