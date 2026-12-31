package com.makerverse.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static com.makerverse.identity.MailjetSenderEvidence.Result.*;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class MailjetSenderEvidenceTest {
    private static final String SENDER = "sender@example.test";

    @Test void recognizesOnlyActiveMatchingSender() {
        assertEquals(ACTIVE, MailjetSenderEvidence.inspect(SENDER, n -> response(200,
                "{\"Data\":[{\"Email\":\"sender@example.test\",\"Status\":\"Active\"}]}")));
        assertEquals(INACTIVE, MailjetSenderEvidence.inspect(SENDER, n -> response(200,
                "{\"Data\":[{\"Email\":\"sender@example.test\",\"Status\":\"Pending\"}]}")));
        assertEquals(NOT_FOUND, MailjetSenderEvidence.inspect(SENDER, n -> response(200, "{\"Data\":[]}")));
    }

    @Test void classifiesFailuresWithoutReportingSuccess() {
        for (int status : new int[]{401, 403})
            assertEquals(AUTH_REJECTED, MailjetSenderEvidence.inspect(SENDER, n -> response(status, "")));
        for (int status : new int[]{429, 500, 503})
            assertEquals(UNAVAILABLE, MailjetSenderEvidence.inspect(SENDER, n -> response(status, "")));
        assertEquals(UNAVAILABLE, MailjetSenderEvidence.inspect(SENDER, n -> response(200, "invalid")));
        assertEquals(UNAVAILABLE, MailjetSenderEvidence.inspect(SENDER, n -> { throw new IOException(); }));
        assertEquals(CONFIG_MISSING, MailjetSenderEvidence.inspect("", n -> { throw new AssertionError(); }));
    }

    @Test void boundsPagination() {
        String fullPage = "{\"Data\":[" + String.join(",", java.util.Collections.nCopies(100,
                "{\"Email\":\"other@example.test\",\"Status\":\"Active\"}")) + "]}";
        assertEquals(ACTIVE, MailjetSenderEvidence.inspect(SENDER, n -> n == 0 ? response(200, fullPage)
                : response(200, "{\"Data\":[{\"Email\":\"sender@example.test\",\"Status\":\"Active\"}]}")));
        assertEquals(INCOMPLETE, MailjetSenderEvidence.inspect(SENDER, n -> response(200, fullPage)));
    }

    private static MailjetSenderEvidence.Response response(int status, String body) {
        return new MailjetSenderEvidence.Response(status, body);
    }
}
