package com.makerverse.platform.api;

import jakarta.servlet.http.HttpServletRequest;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.makerverse.platform.brick.BrickCatalogueReleaseException;
import com.makerverse.platform.brick.BrickSnapshotIntegrityException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiExceptionHandlerTest {
    @RestController
    static class CsvEndpoint {
        @GetMapping(value = "/test-export", produces = "text/csv")
        String export() { return "parts"; }
    }

    @Test
    void incompatibleExportAcceptHeaderReturnsNotAcceptable() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new CsvEndpoint())
                .setControllerAdvice(new ApiExceptionHandler()).build();
        mvc.perform(get("/test-export").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotAcceptable());
        mvc.perform(get("/test-export").accept("text/csv"))
                .andExpect(status().isOk());
    }

    @Test
    void unavailableBrickCatalogueAndCorruptRevisionFailClosedWithSafeDetails() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        var handler = new ApiExceptionHandler();

        var catalogue = handler.handleBrickCatalogueUnavailable(new BrickCatalogueReleaseException(), request);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), catalogue.getStatus());
        assertEquals("CATALOGUE_RELEASE_UNAVAILABLE", catalogue.getProperties().get("code"));
        assertEquals("The saved Brick catalogue release is unavailable or failed integrity verification.", catalogue.getDetail());

        var snapshot = handler.handleBrickSnapshotIntegrity(new BrickSnapshotIntegrityException(), request);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), snapshot.getStatus());
        assertEquals("REVISION_INTEGRITY_FAILURE", snapshot.getProperties().get("code"));
        assertEquals("The saved Brick revision failed integrity verification and cannot be reopened.", snapshot.getDetail());
    }

    @Test
    void databaseErrorsReturnSafeProblemDetailsWithTraceId() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getAttribute(RequestTraceFilter.TRACE_ID_ATTRIBUTE)).thenReturn("trace-test");

        var problem = new ApiExceptionHandler().handleDatabaseUnavailable(
                new DataAccessResourceFailureException("private database details"), request);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), problem.getStatus());
        assertEquals("SERVICE_UNAVAILABLE", problem.getProperties().get("code"));
        assertEquals("trace-test", problem.getProperties().get("traceId"));
        assertEquals("The application service is temporarily unavailable.", problem.getDetail());
        assertEquals(2, problem.getProperties().size());
    }

    @Test
    void databaseErrorLogsDoNotExposeExceptionMessageOrStackTrace() {
        Logger logger = (Logger) LoggerFactory.getLogger(ApiExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            HttpServletRequest request = mock(HttpServletRequest.class);
            when(request.getAttribute(RequestTraceFilter.TRACE_ID_ATTRIBUTE)).thenReturn("trace-test");
            new ApiExceptionHandler().handleDatabaseUnavailable(
                    new DataAccessResourceFailureException("private database details"), request);

            assertEquals(1, appender.list.size());
            assertFalse(appender.list.getFirst().getFormattedMessage().contains("private database details"));
            assertEquals(null, appender.list.getFirst().getThrowableProxy());
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
