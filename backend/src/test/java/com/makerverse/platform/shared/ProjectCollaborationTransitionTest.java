package com.makerverse.platform.shared;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProjectCollaborationTransitionTest {
    @Test void transitionsRequireAnActiveWorkflowAndDoneIsTerminal() {
        assertTrue(ProjectCollaborationStore.allowedTransition("OPEN", "IN_PROGRESS"));
        assertTrue(ProjectCollaborationStore.allowedTransition("IN_PROGRESS", "DONE"));
        assertTrue(ProjectCollaborationStore.allowedTransition("IN_PROGRESS", "OPEN"));
        assertFalse(ProjectCollaborationStore.allowedTransition("OPEN", "DONE"));
        assertFalse(ProjectCollaborationStore.allowedTransition("DONE", "OPEN"));
        assertFalse(ProjectCollaborationStore.allowedTransition("IN_PROGRESS", "UNKNOWN"));
    }
}
