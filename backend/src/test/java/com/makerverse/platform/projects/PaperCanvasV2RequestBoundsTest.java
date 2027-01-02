package com.makerverse.platform.projects;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaperCanvasV2RequestBoundsTest {
    private final PaperProjectPersistence persistence = mock(PaperProjectPersistence.class);
    private final PaperWorkspaceController controller = new PaperWorkspaceController(persistence,
            mock(PersistentRateLimiter.class), new ClientAddressResolver(false, ""),
            new PaperProjectIntegrationConfiguration.PaperMutationAuthority(UUID.randomUUID(), UUID.randomUUID()));

    @BeforeEach void authenticate() {
        var owner = new OwnerPrincipal(UUID.randomUUID(), "test@example.invalid");
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(owner, "", owner.getAuthorities()));
        SecurityContextHolder.setContext(context);
    }

    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    private MockHttpServletRequest request(String body) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.1");
        request.setContentType("application/json");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }

    @Test void rejectsOversizedBodyAndConfigurationBeforePersistence() {
        var id = UUID.randomUUID();
        var oversized = request(" ".repeat(PaperRequestBounds.MAX_BODY_BYTES + 1));
        assertEquals(413, controller.saveCanvasV2(id, null, oversized).getStatusCode().value());
        var configuration = request("{\"configuration\":\"" + "a".repeat(PaperRequestBounds.MAX_CONFIGURATION_BYTES) + "\"}");
        assertEquals(413, controller.saveCanvasV2(id, null, configuration).getStatusCode().value());
        verifyNoInteractions(persistence);
    }

    @Test void rejectsDuplicateDecodedKeysAndNonJsonContentBeforePersistence() {
        var duplicate = request("{\"configuration\":{},\"configuration\":{}}");
        assertThrows(PaperProjectController.PaperRequestFailure.class,
                () -> controller.saveCanvasV2(UUID.randomUUID(), null, duplicate));
        var wrongType = request("{}");
        wrongType.setContentType("text/plain");
        assertThrows(PaperProjectController.PaperRequestFailure.class,
                () -> controller.saveCanvasV2(UUID.randomUUID(), null, wrongType));
        verifyNoInteractions(persistence);
    }

    @Test void boundsCalculationAndExportBodiesToo() {
        String oversized = " ".repeat(PaperRequestBounds.MAX_BODY_BYTES + 1);
        assertEquals(413, controller.assess(request(oversized)).getStatusCode().value());
        assertEquals(413, controller.derive(request(oversized)).getStatusCode().value());
        assertEquals(413, controller.export(UUID.randomUUID(), "pdf", request(oversized)).getStatusCode().value());
        assertEquals(413, controller.exportCanvasRevision(UUID.randomUUID(), 1, "pdf",
                request(oversized)).getStatusCode().value());
        verifyNoInteractions(persistence);
    }

    @Test void rejectsCoercedAndOverflowingVersionFieldsBeforeDatabaseAccess() {
        var mapper = new ObjectMapper();
        var store = new PaperProjectPersistence(
                new org.springframework.jdbc.datasource.DriverManagerDataSource("jdbc:postgresql://127.0.0.1:1/unused", "unused", "unused"),
                mapper, Duration.ofSeconds(1));
        String deadline = "2099-01-01T00:00:00.000000Z";
        for (String fields : new String[]{"\"studioSchemaVersion\":\"2\",\"expectedVersion\":1",
                "\"studioSchemaVersion\":2.0,\"expectedVersion\":1",
                "\"studioSchemaVersion\":2,\"expectedVersion\":18446744073709551617"}) {
            var body = mapper.readTree("{\"requestId\":\"" + UUID.randomUUID() + "\"," + fields
                    + ",\"derivationVersion\":\"PAPER-CANVAS-2\",\"configuration\":{\"studio\":\"PAPER\"}}");
            assertThrows(IllegalArgumentException.class, () -> store.saveCanvasV2(UUID.randomUUID(),
                    UUID.randomUUID(), body, deadline, UUID.randomUUID(), UUID.randomUUID()));
        }
    }
}
