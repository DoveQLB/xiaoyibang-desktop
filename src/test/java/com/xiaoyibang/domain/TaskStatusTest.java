package com.xiaoyibang.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TaskStatusTest {
    @Test
    void onlyAdjacentForwardTransitionsAreAllowed() {
        assertTrue(TaskStatus.WAITING.canAdvanceTo(TaskStatus.ACCEPTED));
        assertTrue(TaskStatus.ACCEPTED.canAdvanceTo(TaskStatus.PICKED_UP));
        assertTrue(TaskStatus.PICKED_UP.canAdvanceTo(TaskStatus.DELIVERED));
        assertTrue(TaskStatus.DELIVERED.canAdvanceTo(TaskStatus.COMPLETED));
        assertFalse(TaskStatus.WAITING.canAdvanceTo(TaskStatus.PICKED_UP));
        assertFalse(TaskStatus.WAITING.canAdvanceTo(TaskStatus.COMPLETED));
        assertFalse(TaskStatus.DELIVERED.canAdvanceTo(TaskStatus.ACCEPTED));
        assertFalse(TaskStatus.COMPLETED.canAdvanceTo(TaskStatus.CANCELLED));
        assertTrue(TaskStatus.ACCEPTED.canAdvanceTo(TaskStatus.CANCELLED));
    }
}
